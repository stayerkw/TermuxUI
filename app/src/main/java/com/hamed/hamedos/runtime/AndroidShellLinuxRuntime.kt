package com.hamed.hamedos.runtime

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedWriter
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * A small, REAL Linux engine with nothing to install: it starts Android's own
 * Linux shell (/system/bin/sh, toybox) as a child process of the app.
 *
 * Purpose in phase 1: prove the whole path UI → LinuxRuntime → real Linux
 * process → logs → clean stop works on the phone, before Debian/PRoot exists.
 *
 * Safety:
 * - Runs as the app's own unprivileged user; no root, no system changes.
 * - Works only inside the app's private folder [workDir].
 * - Only the fixed [Probe] commands can be sent; no free text from the UI.
 */
class AndroidShellLinuxRuntime(
    private val workDir: File,
    private val shellPath: String = "/system/bin/sh",
    private val clock: () -> Long = System::currentTimeMillis,
) : LinuxRuntime {

    override val kind = RuntimeKind.ANDROID_SHELL
    override val isSimulated = false

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val log = LogBuffer(clock = clock)
    private val _status = MutableStateFlow(initialState())

    private var process: Process? = null
    private var writer: BufferedWriter? = null
    private var readerJob: Job? = null

    @Volatile
    private var stopping = false

    override val status: StateFlow<RuntimeState> = _status.asStateFlow()
    override val logs: StateFlow<List<LogEntry>> = log.lines

    private fun isInstalled(): Boolean = workDir.isDirectory

    private fun initialState(): RuntimeState =
        if (isInstalled()) RuntimeState.Stopped else RuntimeState.NotInstalled

    override suspend fun install(): Result<Unit> = mutex.withLock {
        if (isInstalled()) {
            if (_status.value == RuntimeState.NotInstalled) _status.value = RuntimeState.Stopped
            return@withLock Result.success(Unit)
        }
        _status.value = RuntimeState.Installing(0.3f)
        val shell = File(shellPath)
        val ok = withContext(Dispatchers.IO) { shell.exists() && shell.canExecute() }
        if (!ok) {
            log.add(LogEntry.Level.ERROR, "shell not found or not executable: $shellPath")
            return@withLock fail(ErrorCode.SHELL_MISSING, shellPath)
        }
        _status.value = RuntimeState.Installing(0.7f)
        val created = withContext(Dispatchers.IO) {
            workDir.mkdirs() && File(workDir, "tmp").let { it.isDirectory || it.mkdirs() }
        }
        if (!created) return@withLock fail(ErrorCode.INSTALL_FAILED, "cannot create ${workDir.path}")
        log.add(LogEntry.Level.INFO, "prepared private folder: ${workDir.path}")
        _status.value = RuntimeState.Stopped
        Result.success(Unit)
    }

    override suspend fun start(): Result<Unit> = mutex.withLock {
        if (process?.isAlive == true) return@withLock Result.success(Unit)
        if (!isInstalled()) return@withLock Result.failure(RuntimeFailure(ErrorCode.NOT_INSTALLED))

        _status.value = RuntimeState.Starting
        val started = withContext(Dispatchers.IO) {
            runCatching {
                ProcessBuilder(shellPath)
                    .directory(workDir)
                    .redirectErrorStream(true)
                    .apply {
                        environment()["HOME"] = workDir.absolutePath
                        environment()["TMPDIR"] = File(workDir, "tmp").absolutePath
                    }
                    .start()
            }
        }
        val p = started.getOrElse { e ->
            log.add(LogEntry.Level.ERROR, "start failed: ${e.message}")
            return@withLock fail(ErrorCode.START_FAILED, e.message)
        }

        stopping = false
        process = p
        writer = p.outputStream.bufferedWriter()
        readerJob = scope.launch { readOutput(p) }

        // Prove a real Linux process answers before calling it "Running".
        val greeted = send("echo \"[hamedos] shell ready: \$(uname -sm)\"")
        delay(150)
        if (!greeted || !p.isAlive) {
            cleanup(p)
            return@withLock fail(ErrorCode.START_FAILED, "shell exited immediately")
        }
        log.add(LogEntry.Level.INFO, "started $shellPath in ${workDir.path}")
        _status.value = RuntimeState.Running(clock())
        Result.success(Unit)
    }

    override suspend fun stop(): Result<Unit> = mutex.withLock {
        val p = process
        if (p == null) {
            if (_status.value is RuntimeState.Running) _status.value = RuntimeState.Stopped
            return@withLock Result.success(Unit)
        }
        stopping = true
        _status.value = RuntimeState.Stopping
        val exitCode = withContext(Dispatchers.IO) {
            send("exit")
            if (!p.waitFor(1500, TimeUnit.MILLISECONDS)) {
                p.destroy()
                if (!p.waitFor(500, TimeUnit.MILLISECONDS)) {
                    p.destroyForcibly()
                    p.waitFor(1000, TimeUnit.MILLISECONDS)
                }
            }
            runCatching { p.exitValue() }.getOrNull()
        }
        val stillAlive = p.isAlive
        cleanup(p)
        stopping = false
        if (stillAlive) {
            return@withLock fail(ErrorCode.STOP_FAILED, "process still alive")
        }
        log.add(LogEntry.Level.INFO, "stopped (exit code ${exitCode ?: "?"})")
        _status.value = RuntimeState.Stopped
        Result.success(Unit)
    }

    override suspend fun getStatus(): RuntimeState = mutex.withLock {
        val p = process
        val truth = when {
            p != null && p.isAlive -> _status.value
            p != null && !stopping -> {
                cleanup(p)
                RuntimeState.Error(ErrorCode.PROCESS_DIED)
            }
            !isInstalled() -> RuntimeState.NotInstalled
            _status.value is RuntimeState.Running -> RuntimeState.Stopped
            else -> _status.value
        }
        _status.value = truth
        truth
    }

    override suspend fun runProbe(probe: Probe): Result<Unit> = mutex.withLock {
        if (process?.isAlive != true) {
            return@withLock Result.failure(RuntimeFailure(ErrorCode.NOT_INSTALLED, "not running"))
        }
        log.add(LogEntry.Level.COMMAND, "$ ${probe.command}")
        if (send(probe.command)) Result.success(Unit)
        else Result.failure(RuntimeFailure(ErrorCode.PROCESS_DIED))
    }

    override fun clearLogs() = log.clear()

    override fun addLog(level: LogEntry.Level, text: String) = log.add(level, text)

    override suspend fun startDesktop(): Result<Unit> = unsupportedDesktop()

    override suspend fun stopDesktop(): Result<Unit> = Result.success(Unit)

    /** Writes one line to the shell. Only called with fixed, internal strings. */
    private suspend fun send(line: String): Boolean = withContext(Dispatchers.IO) {
        val w = writer ?: return@withContext false
        try {
            w.write(line)
            w.newLine()
            w.flush()
            true
        } catch (e: IOException) {
            false
        }
    }

    private fun readOutput(p: Process) {
        try {
            p.inputStream.bufferedReader().forEachLine { line ->
                log.add(LogEntry.Level.OUTPUT, line)
            }
        } catch (_: IOException) {
            // Stream closed during stop; nothing to report.
        }
        if (!stopping && process === p) {
            log.add(LogEntry.Level.ERROR, "shell exited unexpectedly")
            _status.value = RuntimeState.Error(ErrorCode.PROCESS_DIED)
        }
    }

    private suspend fun cleanup(p: Process) {
        runCatching { writer?.close() }
        writer = null
        if (p.isAlive) p.destroyForcibly()
        withTimeoutOrNull(1000) { readerJob?.join() }
        readerJob = null
        if (process === p) process = null
    }

    private fun fail(code: ErrorCode, detail: String? = null): Result<Unit> {
        _status.value = RuntimeState.Error(code, detail)
        return Result.failure(RuntimeFailure(code, detail))
    }
}
