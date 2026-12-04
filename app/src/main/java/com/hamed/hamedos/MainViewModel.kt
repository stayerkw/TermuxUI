package com.hamed.hamedos

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hamed.hamedos.runtime.ErrorCode
import com.hamed.hamedos.runtime.LinuxRuntime
import com.hamed.hamedos.runtime.Probe
import com.hamed.hamedos.runtime.RuntimeKind
import com.hamed.hamedos.runtime.RuntimeState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch

/**
 * Holds UI state and forwards user actions to the selected [LinuxRuntime].
 * It never runs commands itself.
 */
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as HamedOSApplication).container

    private val _language = MutableStateFlow(container.settings.language)
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _runtime = MutableStateFlow(container.runtimeFor(container.settings.engine))
    val runtime: StateFlow<LinuxRuntime> = _runtime.asStateFlow()

    /** Links from Linux to open in the phone's browser (follows the active engine). */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val urlRequests: kotlinx.coroutines.flow.Flow<String> =
        _runtime.flatMapLatest { it.urlRequests }

    private val _simulateFailure = MutableStateFlow(container.mockRuntime.simulateStartFailure)
    val simulateFailure: StateFlow<Boolean> = _simulateFailure.asStateFlow()

    val linuxHomePath: String = container.paths.home.absolutePath
    val rootfsPath: String = container.paths.rootfs.absolutePath

    private val _resumeCount = MutableStateFlow(0)
    /** Changes each time the app returns to the foreground (re-check settings). */
    val resumeCount: StateFlow<Int> = _resumeCount.asStateFlow()

    val updater = com.hamed.hamedos.update.AppUpdater(application)
    private var lastUpdateCheck = 0L

    init {
        refreshStatus()
    }

    /** Checks GitHub for a newer build (at most every 15 minutes unless forced). */
    fun checkForUpdate(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastUpdateCheck < 15 * 60_000) return
        lastUpdateCheck = now
        viewModelScope.launch { updater.check() }
    }

    fun installUpdate() {
        val s = updater.state.value
        viewModelScope.launch {
            when (s) {
                is com.hamed.hamedos.update.AppUpdater.State.Available -> updater.downloadAndInstall(s.info)
                is com.hamed.hamedos.update.AppUpdater.State.ReadyToInstall -> updater.installDownloaded()
                else -> {
                    val r = updater.check()
                    if (r is com.hamed.hamedos.update.AppUpdater.State.Available) updater.downloadAndInstall(r.info)
                }
            }
        }
    }

    /** Requests from Linux (hamedos-update-app). */
    fun handleLinuxAction(action: String) {
        when (action) {
            "update-app" -> {
                lastUpdateCheck = System.currentTimeMillis()
                viewModelScope.launch {
                    val r = updater.check()
                    if (r is com.hamed.hamedos.update.AppUpdater.State.Available) updater.downloadAndInstall(r.info)
                }
            }
        }
    }

    /** Re-read the real state (e.g. when the app comes back to the foreground). */
    fun refreshStatus() {
        _resumeCount.value++
        if (_resumeCount.value > 1) checkForUpdate()
        viewModelScope.launch { _runtime.value.getStatus() }
    }

    /** The single big button on Home: prepare → start → stop → retry. */
    fun onPrimaryAction() {
        val rt = _runtime.value
        val state = rt.status.value
        if (state.isBusy) return
        viewModelScope.launch {
            when (state) {
                RuntimeState.NotInstalled -> rt.install()
                RuntimeState.Stopped -> startThenDesktop(rt)
                is RuntimeState.Running -> rt.stop()
                is RuntimeState.Error ->
                    if (state.code in INSTALL_ERRORS) rt.install() else startThenDesktop(rt)
                else -> Unit
            }
        }
    }

    private val _desktopOnStart = MutableStateFlow(container.settings.desktopOnStart)
    val desktopOnStart: StateFlow<Boolean> = _desktopOnStart.asStateFlow()

    fun setDesktopOnStart(enabled: Boolean) {
        container.settings.desktopOnStart = enabled
        _desktopOnStart.value = enabled
    }

    /** Set when the desktop was started for the user; the UI then opens it once. */
    private var openDesktopWhenReady = false

    fun consumeOpenDesktop(): Boolean = openDesktopWhenReady.also { openDesktopWhenReady = false }

    /** Desktop-first: start Linux, then the desktop, then show it. */
    private suspend fun startThenDesktop(rt: LinuxRuntime) {
        val ok = rt.start().isSuccess
        if (ok && rt.supportsDesktop && _desktopOnStart.value) {
            openDesktopWhenReady = true
            if (rt.startDesktop().isFailure) openDesktopWhenReady = false
        }
    }

    fun startDesktop() {
        openDesktopWhenReady = true
        viewModelScope.launch { _runtime.value.startDesktop() }
    }

    fun stopDesktop() {
        viewModelScope.launch { _runtime.value.stopDesktop() }
    }

    fun runProbe(probe: Probe) {
        viewModelScope.launch { _runtime.value.runProbe(probe) }
    }

    fun clearLogs() = _runtime.value.clearLogs()

    /** Web page events (errors, console messages) go to the same log. */
    fun addUiLog(text: String) = _runtime.value.addLog(com.hamed.hamedos.runtime.LogEntry.Level.INFO, text)

    fun diagnostics(): String = _runtime.value.diagnostics()

    fun setLanguage(language: AppLanguage) {
        container.settings.language = language
        _language.value = language
    }

    fun toggleLanguage() {
        setLanguage(if (_language.value == AppLanguage.AR) AppLanguage.EN else AppLanguage.AR)
    }

    /** Engines can only be switched while the current one is idle. */
    fun canSwitchEngine(): Boolean {
        val s = _runtime.value.status.value
        return s !is RuntimeState.Running && !s.isBusy
    }

    fun selectEngine(kind: RuntimeKind) {
        if (kind == _runtime.value.kind || !canSwitchEngine()) return
        container.settings.engine = kind
        _runtime.value = container.runtimeFor(kind)
        refreshStatus()
    }

    fun setSimulateFailure(enabled: Boolean) {
        container.mockRuntime.simulateStartFailure = enabled
        _simulateFailure.value = enabled
    }

    private companion object {
        val INSTALL_ERRORS = setOf(
            ErrorCode.NOT_INSTALLED,
            ErrorCode.INSTALL_FAILED,
            ErrorCode.SHELL_MISSING,
            ErrorCode.ROOTFS_UNAVAILABLE,
            ErrorCode.DOWNLOAD_FAILED,
            ErrorCode.CHECKSUM_MISMATCH,
            ErrorCode.NO_SPACE,
            ErrorCode.PROOT_MISSING,
            ErrorCode.UNSUPPORTED_DEVICE,
        )
    }
}
