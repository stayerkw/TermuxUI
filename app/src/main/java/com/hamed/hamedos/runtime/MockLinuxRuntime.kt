package com.hamed.hamedos.runtime

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Demo engine: walks through every state (install → start → stop, plus errors)
 * with short delays so the UI can be tested without any Linux at all.
 * Nothing is executed and nothing is written to disk.
 */
class MockLinuxRuntime(
    private val stepDelayMillis: Long = 350L,
    private val clock: () -> Long = System::currentTimeMillis,
) : LinuxRuntime {

    override val kind = RuntimeKind.MOCK
    override val isSimulated = true

    /** While true, every start fails with [ErrorCode.SIMULATED] (Settings toggle). */
    @Volatile
    var simulateStartFailure: Boolean = false

    private val mutex = Mutex()
    private var installed = false
    private val log = LogBuffer(clock = clock)
    private val _status = MutableStateFlow<RuntimeState>(RuntimeState.NotInstalled)

    override val status: StateFlow<RuntimeState> = _status.asStateFlow()
    override val logs: StateFlow<List<LogEntry>> = log.lines

    override suspend fun install(): Result<Unit> = mutex.withLock {
        if (installed) return@withLock Result.success(Unit) // already prepared
        log.add(LogEntry.Level.INFO, "[demo] preparing environment")
        for (step in 1..5) {
            _status.value = RuntimeState.Installing(step / 5f)
            delay(stepDelayMillis)
        }
        installed = true
        _status.value = RuntimeState.Stopped
        log.add(LogEntry.Level.INFO, "[demo] environment ready")
        Result.success(Unit)
    }

    override suspend fun start(): Result<Unit> = mutex.withLock {
        if (_status.value is RuntimeState.Running) return@withLock Result.success(Unit)
        if (!installed) {
            return@withLock Result.failure(RuntimeFailure(ErrorCode.NOT_INSTALLED))
        }
        _status.value = RuntimeState.Starting
        log.add(LogEntry.Level.INFO, "[demo] starting")
        delay(stepDelayMillis * 2)
        if (simulateStartFailure) {
            log.add(LogEntry.Level.ERROR, "[demo] simulated start failure")
            return@withLock fail(ErrorCode.SIMULATED)
        }
        _status.value = RuntimeState.Running(clock())
        log.add(LogEntry.Level.INFO, "[demo] running (nothing real is executed)")
        Result.success(Unit)
    }

    override suspend fun stop(): Result<Unit> = mutex.withLock {
        if (_status.value !is RuntimeState.Running) return@withLock Result.success(Unit)
        _status.value = RuntimeState.Stopping
        delay(stepDelayMillis)
        _status.value = RuntimeState.Stopped
        log.add(LogEntry.Level.INFO, "[demo] stopped")
        Result.success(Unit)
    }

    override suspend fun getStatus(): RuntimeState = _status.value

    override suspend fun runProbe(probe: Probe): Result<Unit> = mutex.withLock {
        if (_status.value !is RuntimeState.Running) {
            return@withLock Result.failure(RuntimeFailure(ErrorCode.NOT_INSTALLED, "not running"))
        }
        log.add(LogEntry.Level.COMMAND, "$ ${probe.command}")
        log.add(LogEntry.Level.OUTPUT, "[demo] ${cannedOutput(probe)}")
        Result.success(Unit)
    }

    override fun clearLogs() = log.clear()

    override fun addLog(level: LogEntry.Level, text: String) = log.add(level, text)

    override suspend fun startDesktop(): Result<Unit> = unsupportedDesktop()

    override suspend fun stopDesktop(): Result<Unit> = Result.success(Unit)

    private fun fail(code: ErrorCode): Result<Unit> {
        _status.value = RuntimeState.Error(code)
        return Result.failure(RuntimeFailure(code))
    }

    private fun cannedOutput(probe: Probe): String = when (probe) {
        Probe.KERNEL -> "Linux demo 6.6.0 aarch64"
        Probe.ARCH -> "aarch64"
        Probe.USER -> "uid=10000(demo) gid=10000(demo)"
        Probe.CPU -> "8"
        Probe.MEMORY -> "MemTotal: 12000000 kB"
        Probe.STORAGE -> "demo 256G 100G 156G 40% /"
        Probe.PROCESSES -> "PID NAME\n1 demo-init"
        Probe.UPTIME -> "up 1 min"
    }
}
