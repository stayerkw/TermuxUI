package com.hamed.hamedos.runtime

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The only door between the UI and any Linux engine.
 *
 * The UI never runs shell commands itself. It talks to this interface, and each
 * engine (demo, Android's built-in shell today, Debian/PRoot in phase 2) is a
 * separate implementation that can be swapped without touching the screens.
 *
 * All operations are idempotent: calling [start] while running, or [stop] while
 * stopped, succeeds without doing anything twice.
 */
interface LinuxRuntime {

    /** Which engine this is. */
    val kind: RuntimeKind

    /** True when nothing real runs (demo engine). The UI must label it as demo. */
    val isSimulated: Boolean

    /** Live state for the UI. */
    val status: StateFlow<RuntimeState>

    /** Live log / terminal output, newest last, capped in size. */
    val logs: StateFlow<List<LogEntry>>

    /** Prepare the environment (for Debian later: download + verify + extract). */
    suspend fun install(): Result<Unit>

    /** Start the environment. */
    suspend fun start(): Result<Unit>

    /** Stop the environment and clean up its processes. */
    suspend fun stop(): Result<Unit>

    /**
     * Re-check the real state (process alive? files present?) instead of trusting
     * what the app remembers, then publish and return it.
     */
    suspend fun getStatus(): RuntimeState

    /** Snapshot of the current logs. */
    fun getLogs(): List<LogEntry> = logs.value

    /**
     * Run one command from a fixed, safe list. There is deliberately no way to
     * pass free text from the UI to a shell.
     */
    suspend fun runProbe(probe: Probe): Result<Unit>

    /** Clear the visible log buffer. */
    fun clearLogs()

    /** Lets the UI add what it sees (web page errors) to the same log. */
    fun addLog(level: LogEntry.Level, text: String)

    /** Extra details for the log screen (e.g. Linux-side log files). */
    fun diagnostics(): String = ""

    // ---- Optional capabilities (only the Debian engine has them) ----

    /** Address of the real interactive terminal while running, else null. */
    val terminal: StateFlow<WebEndpoint?>
        get() = NoEndpoint

    /** Links Linux asks to open in the phone's browser (http/https only). */
    val urlRequests: Flow<String>
        get() = emptyFlow()

    val supportsDesktop: Boolean
        get() = false

    val desktop: StateFlow<DesktopState>
        get() = NoDesktop

    /** Engines without a desktop return [ErrorCode.UNSUPPORTED]. */
    suspend fun startDesktop(): Result<Unit>

    suspend fun stopDesktop(): Result<Unit>
}

/** Result for engines that have no desktop. */
internal fun unsupportedDesktop(): Result<Unit> =
    Result.failure(RuntimeFailure(ErrorCode.UNSUPPORTED, "desktop"))

private val NoEndpoint: StateFlow<WebEndpoint?> = MutableStateFlow(null)
private val NoDesktop: StateFlow<DesktopState> = MutableStateFlow(DesktopState.Unsupported)

enum class RuntimeKind { DEBIAN_PROOT, ANDROID_SHELL, MOCK }

/** A local web page served from inside Linux (terminal or desktop). */
data class WebEndpoint(
    val url: String,
    val user: String? = null,
    val password: String? = null,
)

sealed interface DesktopState {
    data object Unsupported : DesktopState
    data object Stopped : DesktopState
    data object Starting : DesktopState
    data class Running(val endpoint: WebEndpoint) : DesktopState
    data object Stopping : DesktopState
    data class Error(val detail: String?) : DesktopState
}

enum class InstallStage { DOWNLOAD, VERIFY, EXTRACT, CONFIGURE }

sealed interface RuntimeState {
    data object NotInstalled : RuntimeState
    data class Installing(val progress: Float, val stage: InstallStage? = null) : RuntimeState
    data object Stopped : RuntimeState
    data object Starting : RuntimeState
    data class Running(val sinceMillis: Long) : RuntimeState
    data object Stopping : RuntimeState
    data class Error(val code: ErrorCode, val detail: String? = null) : RuntimeState

    /** An operation is in progress; actions must be disabled. */
    val isBusy: Boolean
        get() = this is Installing || this == Starting || this == Stopping
}

enum class ErrorCode {
    NOT_INSTALLED,
    INSTALL_FAILED,
    START_FAILED,
    STOP_FAILED,
    PROCESS_DIED,
    SHELL_MISSING,
    SIMULATED,
    UNSUPPORTED,
    UNSUPPORTED_DEVICE,
    PROOT_MISSING,
    ROOTFS_UNAVAILABLE,
    DOWNLOAD_FAILED,
    CHECKSUM_MISMATCH,
    NO_SPACE,
}

data class LogEntry(
    val timeMillis: Long,
    val level: Level,
    val text: String,
) {
    enum class Level { INFO, COMMAND, OUTPUT, WARN, ERROR }
}

/** Fixed, read-only commands. Each engine maps them to its own command line. */
enum class Probe(val command: String) {
    KERNEL("uname -a"),
    ARCH("uname -m"),
    USER("id"),
    CPU("grep -c ^processor /proc/cpuinfo"),
    MEMORY("head -n 3 /proc/meminfo"),
    STORAGE("df -h ."),
    PROCESSES("ps"),
    UPTIME("uptime"),
}

/** Thrown inside Result failures so callers can read the error code. */
class RuntimeFailure(val code: ErrorCode, detail: String? = null) : Exception(detail ?: code.name)
