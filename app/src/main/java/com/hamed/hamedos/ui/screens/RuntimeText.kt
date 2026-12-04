package com.hamed.hamedos.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.hamed.hamedos.R
import com.hamed.hamedos.runtime.ErrorCode
import com.hamed.hamedos.runtime.RuntimeKind
import com.hamed.hamedos.runtime.RuntimeState
import kotlin.math.roundToInt

/** Localised labels for runtime states, errors and engines. */

@Composable
fun stateLabel(state: RuntimeState, simulated: Boolean): String {
    val base = when (state) {
        RuntimeState.NotInstalled -> stringResource(R.string.state_not_installed)
        is RuntimeState.Installing ->
            stringResource(R.string.state_installing, (state.progress * 100).roundToInt())
        RuntimeState.Stopped -> stringResource(R.string.state_stopped)
        RuntimeState.Starting -> stringResource(R.string.state_starting)
        is RuntimeState.Running -> stringResource(R.string.state_running)
        RuntimeState.Stopping -> stringResource(R.string.state_stopping)
        is RuntimeState.Error -> stringResource(R.string.state_error)
    }
    return if (simulated) base + stringResource(R.string.demo_suffix) else base
}

@Composable
fun errorLabel(code: ErrorCode): String = stringResource(
    when (code) {
        ErrorCode.NOT_INSTALLED -> R.string.error_not_installed
        ErrorCode.INSTALL_FAILED -> R.string.error_install_failed
        ErrorCode.START_FAILED -> R.string.error_start_failed
        ErrorCode.STOP_FAILED -> R.string.error_stop_failed
        ErrorCode.PROCESS_DIED -> R.string.error_process_died
        ErrorCode.SHELL_MISSING -> R.string.error_shell_missing
        ErrorCode.SIMULATED -> R.string.error_simulated
    }
)

@Composable
fun engineName(kind: RuntimeKind): String = stringResource(
    when (kind) {
        RuntimeKind.MOCK -> R.string.engine_mock
        RuntimeKind.ANDROID_SHELL -> R.string.engine_shell
    }
)

@Composable
fun engineNote(kind: RuntimeKind): String = stringResource(
    when (kind) {
        RuntimeKind.MOCK -> R.string.engine_mock_note
        RuntimeKind.ANDROID_SHELL -> R.string.engine_shell_note
    }
)

@Composable
fun primaryActionLabel(state: RuntimeState): String = stringResource(
    when (state) {
        RuntimeState.NotInstalled -> R.string.action_install
        RuntimeState.Stopped -> R.string.action_start
        is RuntimeState.Running -> R.string.action_stop
        is RuntimeState.Error -> R.string.action_retry
        else -> R.string.action_wait
    }
)
