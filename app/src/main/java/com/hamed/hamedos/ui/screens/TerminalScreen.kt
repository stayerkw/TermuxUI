package com.hamed.hamedos.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamed.hamedos.R
import com.hamed.hamedos.runtime.LogEntry
import com.hamed.hamedos.runtime.Probe
import com.hamed.hamedos.runtime.RuntimeState
import com.hamed.hamedos.ui.HosTopBar
import com.hamed.hamedos.ui.theme.HosColors
import com.hamed.hamedos.ui.theme.HosDimens

/**
 * Read-only terminal view: shows the engine's log/output and offers a fixed set
 * of safe commands. Free text input is intentionally not offered in phase 1.
 */
@Composable
fun TerminalScreen(
    state: RuntimeState,
    simulated: Boolean,
    logs: List<LogEntry>,
    onProbe: (Probe) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
) {
    val running = state is RuntimeState.Running
    Column(Modifier.fillMaxSize()) {
        HosTopBar(stringResource(R.string.terminal_title), onBack)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = HosDimens.ScreenPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stateLabel(state, simulated), color = HosColors.TextSecondary, fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onClear) { Text(stringResource(R.string.terminal_clear), color = HosColors.Primary) }
        }

        Text(
            if (running) stringResource(R.string.terminal_hint) else stringResource(R.string.terminal_not_running),
            color = if (running) HosColors.TextSecondary else HosColors.Warning,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = HosDimens.ScreenPadding),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = HosDimens.ScreenPadding, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(Probe.entries) { probe ->
                AssistChip(
                    onClick = { onProbe(probe) },
                    enabled = running,
                    label = { Text(probeLabel(probe)) },
                    colors = AssistChipDefaults.assistChipColors(
                        labelColor = HosColors.TextPrimary,
                        disabledLabelColor = HosColors.TextSecondary,
                    ),
                )
            }
        }

        // Terminal output is always left-to-right, even in the Arabic UI.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            val listState = rememberLazyListState()
            LaunchedEffect(logs.size) {
                if (logs.isNotEmpty()) listState.animateScrollToItem(logs.lastIndex)
            }
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .background(HosColors.Surface.copy(alpha = 0.6f), RoundedCornerShape(HosDimens.RadiusCard)),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (logs.isEmpty()) {
                    item {
                        Text(stringResource(R.string.terminal_empty), color = HosColors.TextSecondary, fontSize = 13.sp)
                    }
                }
                itemsIndexed(logs) { _, entry ->
                    Text(
                        entry.text,
                        color = colorFor(entry.level),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                }
            }
        }
    }
}

private fun colorFor(level: LogEntry.Level) = when (level) {
    LogEntry.Level.COMMAND -> HosColors.Primary
    LogEntry.Level.OUTPUT -> HosColors.TextPrimary
    LogEntry.Level.INFO -> HosColors.TextSecondary
    LogEntry.Level.WARN -> HosColors.Warning
    LogEntry.Level.ERROR -> HosColors.Error
}

@Composable
private fun probeLabel(probe: Probe): String = stringResource(
    when (probe) {
        Probe.KERNEL -> R.string.probe_kernel
        Probe.ARCH -> R.string.probe_arch
        Probe.USER -> R.string.probe_user
        Probe.CPU -> R.string.probe_cpu
        Probe.MEMORY -> R.string.probe_memory
        Probe.STORAGE -> R.string.probe_storage
        Probe.PROCESSES -> R.string.probe_processes
        Probe.UPTIME -> R.string.probe_uptime
    }
)
