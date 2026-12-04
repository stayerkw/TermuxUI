package com.hamed.hamedos.runtime

import android.content.Context
import android.os.Build
import com.hamed.hamedos.runtime.proot.HosPaths
import com.hamed.hamedos.runtime.proot.OverlaySync
import com.hamed.hamedos.runtime.proot.ProcessKiller
import com.hamed.hamedos.runtime.proot.ProotLauncher
import com.hamed.hamedos.runtime.proot.RootfsInstaller
import com.hamed.hamedos.runtime.proot.RootfsSpec
import com.hamed.hamedos.service.SessionService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom

/**
 * The real HamedOS engine: Debian 13 (arm64) under PRoot, no root needed.
 *
 * - install(): download + verify (SHA-256 pinned in the APK) + extract Debian.
 * - start():   starts the web terminal (ttyd + tmux) on 127.0.0.1:7681.
 * - startDesktop(): XFCE on TigerVNC, shown through noVNC on 127.0.0.1:6080.
 * Both local pages are protected by random per-session passwords, so other
 * apps on the phone cannot use them.
 */
class DebianProotRuntime(
    private val context: Context,
    private val paths: HosPaths,
    private val spec: RootfsSpec,
) : LinuxRuntime {

    override val kind = RuntimeKind.DEBIAN_PROOT
    override val isSimulated = false
    override val supportsDesktop = true

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val log = LogBuffer()
    private val launcher = ProotLauncher(paths)
    private val random = SecureRandom()

    private val _status = MutableStateFlow(initialState())
    private val _terminal = MutableStateFlow<WebEndpoint?>(null)
    private val _desktop = MutableStateFlow<DesktopState>(DesktopState.Stopped)

    override val status: StateFlow<RuntimeState> = _status.asStateFlow()
    override val logs: StateFlow<List<LogEntry>> = log.lines
    override val terminal: StateFlow<WebEndpoint?> = _terminal.asStateFlow()
    override val desktop: StateFlow<DesktopState> = _desktop.asStateFlow()

    private val _urlRequests = MutableSharedFlow<String>(extraBufferCapacity = 8)
    override val urlRequests: Flow<String> = _urlRequests.asSharedFlow()
    private var urlWatcher: Job? = null

    private var session: Launched? = null
    private var desktopProc: Launched? = null
    private var xserverProc: Launched? = null
    private val windowProcs = java.util.concurrent.CopyOnWriteArrayList<Launched>()

    private class Launched(val process: Process, @Volatile var pid: Int = -1)

    private fun initialState(): RuntimeState =
        if (paths.isInstalled()) RuntimeState.Stopped else RuntimeState.NotInstalled

    private fun deviceProblem(): ErrorCode? = when {
        "arm64-v8a" !in Build.SUPPORTED_ABIS -> ErrorCode.UNSUPPORTED_DEVICE
        !paths.hasProot() -> ErrorCode.PROOT_MISSING
        else -> null
    }

    // ---------------------------------------------------------------- install

    override suspend fun install(): Result<Unit> = mutex.withLock {
        if (paths.isInstalled()) {
            if (_status.value !is RuntimeState.Running) _status.value = RuntimeState.Stopped
            return@withLock Result.success(Unit)
        }
        deviceProblem()?.let { return@withLock fail(it) }
        _status.value = RuntimeState.Installing(0f, InstallStage.DOWNLOAD)
        log.add(LogEntry.Level.INFO, "installing Debian rootfs v${spec.version}")
        val result = withContext(Dispatchers.IO) {
            runCatching {
                RootfsInstaller(paths, spec) { log.add(LogEntry.Level.INFO, it) }
                    .install { stage, fraction -> _status.value = RuntimeState.Installing(overall(stage, fraction), stage) }
            }
        }
        result.exceptionOrNull()?.let { e ->
            val code = (e as? RuntimeFailure)?.code ?: ErrorCode.INSTALL_FAILED
            log.add(LogEntry.Level.ERROR, "install failed: ${e.message}")
            return@withLock fail(code, e.message)
        }
        log.add(LogEntry.Level.INFO, "Debian is installed")
        _status.value = RuntimeState.Stopped
        Result.success(Unit)
    }

    private fun overall(stage: InstallStage, f: Float): Float = when (stage) {
        InstallStage.DOWNLOAD -> 0.55f * f
        InstallStage.VERIFY -> 0.55f + 0.05f * f
        InstallStage.EXTRACT -> 0.60f + 0.37f * f
        InstallStage.CONFIGURE -> 0.97f + 0.03f * f
    }.coerceIn(0f, 1f)

    // ------------------------------------------------------------ start / stop

    override suspend fun start(): Result<Unit> = mutex.withLock {
        if (session?.process?.isAlive == true && _status.value is RuntimeState.Running) {
            return@withLock Result.success(Unit)
        }
        if (!paths.isInstalled()) return@withLock Result.failure(RuntimeFailure(ErrorCode.NOT_INSTALLED))
        deviceProblem()?.let { return@withLock fail(it) }

        _status.value = RuntimeState.Starting
        withContext(Dispatchers.IO) {
            cleanupLeftovers()
            runCatching { OverlaySync(context.assets, paths.rootfs).sync() }
                .onSuccess { r ->
                    when {
                        r.disabled -> log.add(LogEntry.Level.INFO, "HamedOS file sync is off (/etc/hamedos/no-sync)")
                        else -> log.add(LogEntry.Level.INFO, "updated ${r.updated} HamedOS files in Debian")
                    }
                    if (r.keptLocal.isNotEmpty()) {
                        log.add(LogEntry.Level.INFO, "kept your changes: ${r.keptLocal.joinToString()}")
                    }
                }
                .onFailure { log.add(LogEntry.Level.WARN, "could not update HamedOS files: ${it.message}") }
        }
        val token = randomToken(24)
        val launched = withContext(Dispatchers.IO) {
            runCatching {
                launch(
                    "exec /usr/local/bin/hamedos-terminal-service",
                    mapOf(
                        "HOS_TOKEN" to token,
                        // Lets the desktop (real app user) join the root tmux session.
                        "HOS_REAL_UID" to android.system.Os.getuid().toString(),
                        "HOS_REAL_GID" to android.system.Os.getgid().toString(),
                    ),
                    "terminal",
                )
            }
        }.getOrElse { e ->
            log.add(LogEntry.Level.ERROR, "proot did not start: ${e.message}")
            return@withLock fail(ErrorCode.START_FAILED, e.message)
        }
        session = launched

        val up = waitForPort(TERMINAL_PORT, 45_000) { launched.process.isAlive }
        if (!up) {
            withContext(Dispatchers.IO) { killTree(launched) }
            session = null
            return@withLock fail(ErrorCode.START_FAILED, "terminal service did not answer")
        }
        withContext(Dispatchers.IO) { selfCheck(TERMINAL_PORT, "/", "hamedos", token) }
        _terminal.value = WebEndpoint("http://127.0.0.1:$TERMINAL_PORT/?rendererType=dom", "hamedos", token)
        _desktop.value = DesktopState.Stopped
        SessionService.start(context)
        startUrlWatcher()
        log.add(LogEntry.Level.INFO, "Debian is running")
        _status.value = RuntimeState.Running(System.currentTimeMillis())
        Result.success(Unit)
    }

    override suspend fun stop(): Result<Unit> = mutex.withLock {
        if (session == null && desktopProc == null) {
            if (_status.value is RuntimeState.Running) _status.value = RuntimeState.Stopped
            return@withLock Result.success(Unit)
        }
        _status.value = RuntimeState.Stopping
        urlWatcher?.cancel()
        urlWatcher = null
        _terminal.value = null
        _desktop.value = DesktopState.Stopped
        val left = withContext(Dispatchers.IO) {
            desktopProc = null
            xserverProc = null
            windowProcs.clear()
            session = null
            // Everything running as this app's Linux user, except the app itself.
            ProcessKiller.terminate(ProcessKiller.allOwnExceptApp())
        }
        SessionService.stop(context)
        if (left > 0) {
            log.add(LogEntry.Level.WARN, "$left processes did not exit")
            return@withLock fail(ErrorCode.STOP_FAILED, "$left processes still alive")
        }
        log.add(LogEntry.Level.INFO, "Debian stopped")
        _status.value = RuntimeState.Stopped
        Result.success(Unit)
    }

    override suspend fun getStatus(): RuntimeState = mutex.withLock {
        val s = session
        val truth = when {
            !paths.isInstalled() && _status.value !is RuntimeState.Installing -> RuntimeState.NotInstalled
            s != null && !s.process.isAlive -> {
                session = null
                _terminal.value = null
                _desktop.value = DesktopState.Stopped
                SessionService.stop(context)
                RuntimeState.Error(ErrorCode.PROCESS_DIED)
            }
            s == null && _status.value is RuntimeState.Running -> RuntimeState.Stopped
            else -> _status.value
        }
        _status.value = truth
        if (desktopProc?.process?.isAlive == false && _desktop.value is DesktopState.Running) {
            desktopProc = null
            _desktop.value = DesktopState.Error("desktop exited")
        }
        truth
    }

    // ----------------------------------------------------------------- desktop

    override suspend fun startDesktop(): Result<Unit> = mutex.withLock {
        if (_status.value !is RuntimeState.Running) {
            return@withLock Result.failure(RuntimeFailure(ErrorCode.NOT_INSTALLED, "start Linux first"))
        }
        if (desktopProc?.process?.isAlive == true && _desktop.value is DesktopState.Running) {
            return@withLock Result.success(Unit)
        }
        _desktop.value = DesktopState.Starting
        val pass = randomToken(8)
        // 1) X server as fake root (needs -nolock), 2) XFCE as the real app user
        //    (D-Bus/GLib must be able to prove who they are to the kernel).
        val xSocket = File(paths.rootfs, "tmp/.X11-unix/X1")
        val launched = withContext(Dispatchers.IO) {
            runCatching {
                xSocket.delete()
                xserverProc = launch("exec /usr/local/bin/hamedos-xserver", mapOf("HOS_VNC_PASS" to pass), "xserver")
                val deadline = System.currentTimeMillis() + 20_000
                while (!xSocket.exists() && xserverProc?.process?.isAlive == true && System.currentTimeMillis() < deadline) {
                    Thread.sleep(200)
                }
                if (!xSocket.exists()) throw IOException("X server did not start")
                launch("exec /usr/local/bin/hamedos-desktop", emptyMap(), "desktop", fakeRoot = false)
            }
        }.getOrElse { e ->
            withContext(Dispatchers.IO) { xserverProc?.let { killTree(it) } }
            xserverProc = null
            _desktop.value = DesktopState.Error(e.message)
            return@withLock Result.failure(e)
        }
        desktopProc = launched
        val up = waitForPort(DESKTOP_PORT, 90_000) { launched.process.isAlive }
        if (!up) {
            withContext(Dispatchers.IO) { killDesktop(launched) }
            desktopProc = null
            _desktop.value = DesktopState.Error("desktop did not start")
            return@withLock Result.failure(RuntimeFailure(ErrorCode.START_FAILED, "desktop"))
        }
        withContext(Dispatchers.IO) { selfCheck(DESKTOP_PORT, "/vnc.html", null, null) }
        val url = "http://127.0.0.1:$DESKTOP_PORT/vnc.html?autoconnect=true&reconnect=true" +
            "&resize=remote&show_dot=true&password=$pass"
        _desktop.value = DesktopState.Running(WebEndpoint(url))
        log.add(LogEntry.Level.INFO, "desktop is running")
        openTerminalWindow()
        Result.success(Unit)
    }

    override suspend fun stopDesktop(): Result<Unit> = mutex.withLock {
        val d = desktopProc ?: run {
            _desktop.value = DesktopState.Stopped
            return@withLock Result.success(Unit)
        }
        _desktop.value = DesktopState.Stopping
        withContext(Dispatchers.IO) { killDesktop(d) }
        desktopProc = null
        _desktop.value = DesktopState.Stopped
        log.add(LogEntry.Level.INFO, "desktop stopped")
        Result.success(Unit)
    }

    // ------------------------------------------------------------------ probes

    override suspend fun runProbe(probe: Probe): Result<Unit> {
        if (_status.value !is RuntimeState.Running) {
            return Result.failure(RuntimeFailure(ErrorCode.NOT_INSTALLED, "not running"))
        }
        log.add(LogEntry.Level.COMMAND, "$ ${probe.command}")
        return withContext(Dispatchers.IO) {
            runCatching {
                val p = launcher.start("cd /root && ${probe.command} 2>&1")
                p.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach { if (!it.startsWith("HOSPID=")) log.add(LogEntry.Level.OUTPUT, it) }
                }
                p.waitFor()
                Unit
            }
        }
    }

    override fun clearLogs() = log.clear()

    override fun addLog(level: LogEntry.Level, text: String) = log.add(level, text)

    // ------------------------------------------------------------ diagnostics

    override fun diagnostics(): String = buildString {
        appendLine("== device")
        appendLine("android ${Build.VERSION.RELEASE} (sdk ${Build.VERSION.SDK_INT}) ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("abis ${Build.SUPPORTED_ABIS.joinToString()}")
        appendLine("proot present=${paths.hasProot()} installed=${paths.isInstalled()}")
        appendLine("free space ${paths.base.usableSpace / 1_048_576} MB")
        appendLine("child processes of this app: ${runCatching { ProcessKiller.allOwnExceptApp().size }.getOrDefault(-1)}")
        for (name in listOf("xvnc.log", "xfce.log", "websockify.log", "tmux.err")) {
            val f = File(paths.guestRunDir, name)
            if (f.isFile) {
                appendLine("== /tmp/hamedos/$name")
                runCatching { f.readLines().takeLast(40).forEach { appendLine(it) } }
            }
        }
    }

    /** Asks the local page like the WebView will, and logs what came back. */
    private fun selfCheck(port: Int, path: String, user: String?, password: String?) {
        try {
            val conn = (java.net.URL("http://127.0.0.1:$port$path").openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 2000
                readTimeout = 4000
                if (user != null && password != null) {
                    val raw = "$user:$password".toByteArray()
                    setRequestProperty("Authorization", "Basic " + android.util.Base64.encodeToString(raw, android.util.Base64.NO_WRAP))
                }
            }
            val code = conn.responseCode
            val size = runCatching { conn.inputStream.use { it.readBytes().size } }.getOrDefault(-1)
            log.add(LogEntry.Level.INFO, "check http://127.0.0.1:$port$path -> HTTP $code, $size bytes")
            conn.disconnect()
        } catch (e: IOException) {
            log.add(LogEntry.Level.WARN, "check port $port failed: ${e.message}")
        }
    }

    /**
     * Linux's `xdg-open` / `$BROWSER` (hamedos-open) drops links into
     * .url files in /tmp/hamedos/open; we pass them to the phone browser.
     */
    private fun startUrlWatcher() {
        urlWatcher?.cancel()
        val dir = File(paths.guestRunDir, "open")
        urlWatcher = scope.launch {
            while (true) {
                dir.listFiles { f -> f.isFile && (f.name.endsWith(".url") || f.name.endsWith(".action")) }
                    ?.sortedBy { it.name }
                    ?.forEach { f ->
                        val text = runCatching { f.readText().trim() }.getOrDefault("")
                        val isAction = f.name.endsWith(".action")
                        f.delete()
                        when {
                            isAction && text == "terminal-window" -> {
                                log.add(LogEntry.Level.INFO, "action from Linux: $text")
                                openTerminalWindow()
                            }
                            isAction && text in ALLOWED_ACTIONS -> {
                                log.add(LogEntry.Level.INFO, "action from Linux: $text")
                                _urlRequests.tryEmit("hamedos://$text")
                            }
                            !isAction && (text.startsWith("https://") || text.startsWith("http://")) && text.length < 8192 -> {
                                log.add(LogEntry.Level.INFO, "opening link in browser: ${text.substringBefore('?')}")
                                _urlRequests.tryEmit(text)
                            }
                        }
                    }
                delay(700)
            }
        }
    }

    /**
     * Root terminal window on the desktop (xfce4-terminal: Arabic shown
     * correctly), attached to the same tmux session as the web terminal.
     * Runs as fake root so Claude Code and apt keep full rights.
     */
    private fun openTerminalWindow() {
        if (_desktop.value !is DesktopState.Running) return
        scope.launch {
            runCatching { launch("exec /usr/local/bin/hamedos-terminal-window", emptyMap(), "terminal-window") }
                .onSuccess { windowProcs += it }
                .onFailure { log.add(LogEntry.Level.WARN, "terminal window: ${it.message}") }
        }
    }

    // ----------------------------------------------------------------- helpers

    /** Starts a proot process and streams its output into the log. */
    private fun launch(command: String, env: Map<String, String>, tag: String, fakeRoot: Boolean = true): Launched {
        val process = launcher.start(command, env, fakeRoot)
        val launched = Launched(process)
        scope.launch {
            try {
                process.inputStream.bufferedReader().forEachLine { line ->
                    if (line.startsWith("HOSPID=")) {
                        launched.pid = line.removePrefix("HOSPID=").trim().toIntOrNull() ?: -1
                    } else if (!line.contains("credential:")) { // keep session passwords out of the log
                        log.add(LogEntry.Level.OUTPUT, "[$tag] $line")
                    }
                }
            } catch (_: IOException) {
            }
            val code = runCatching { process.waitFor() }.getOrNull()
            log.add(LogEntry.Level.INFO, "[$tag] exited (code ${code ?: "?"})")
        }
        return launched
    }

    private fun killTree(l: Launched) {
        val roots = if (l.pid > 0) listOf(l.pid) else emptyList()
        ProcessKiller.terminate(ProcessKiller.treeOf(roots))
        l.process.destroy()
    }

    /** Desktop programs (dbus, Xvnc…) may detach; their PIDs are listed by the script. */
    private fun killDesktop(l: Launched) {
        val listed = File(paths.guestRunDir, "desktop.pids").takeIf { it.isFile }
            ?.readLines()?.mapNotNull { it.trim().toIntOrNull() }.orEmpty()
        val x = xserverProc
        val windows = windowProcs.toList().also { windowProcs.clear() }
        val roots = listed + (listOf(l.pid, x?.pid ?: -1) + windows.map { it.pid }).filter { it > 0 }
        ProcessKiller.terminate(ProcessKiller.treeOf(roots))
        l.process.destroy()
        x?.process?.destroy()
        windows.forEach { it.process.destroy() }
        xserverProc = null
    }

    /** After a crash or force-stop, old Linux processes may still hold the ports. */
    private fun cleanupLeftovers() {
        val left = ProcessKiller.allOwnExceptApp()
        if (left.isNotEmpty()) {
            log.add(LogEntry.Level.WARN, "cleaning ${left.size} old processes")
            ProcessKiller.terminate(left)
        }
    }

    private suspend fun waitForPort(port: Int, timeoutMillis: Long, stillAlive: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (System.currentTimeMillis() < deadline) {
            if (!stillAlive()) return false
            val open = withContext(Dispatchers.IO) {
                try {
                    Socket().use { it.connect(InetSocketAddress("127.0.0.1", port), 300) }
                    true
                } catch (_: IOException) {
                    false
                }
            }
            if (open) return true
            delay(300)
        }
        return false
    }

    private fun randomToken(length: Int): String {
        val alphabet = "abcdefghijkmnopqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString { repeat(length) { append(alphabet[random.nextInt(alphabet.length)]) } }
    }

    private fun fail(code: ErrorCode, detail: String? = null): Result<Unit> {
        _status.value = RuntimeState.Error(code, detail)
        return Result.failure(RuntimeFailure(code, detail))
    }

    companion object {
        /** Requests Linux may send to the app (see hamedos-update-app). */
        val ALLOWED_ACTIONS = setOf("update-app", "terminal-window")
        const val TERMINAL_PORT = 7681
        const val DESKTOP_PORT = 6080
    }
}
