package com.hamed.hamedos.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.Surface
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import kotlinx.coroutines.delay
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
import com.hamed.hamedos.runtime.WebEndpoint
import com.hamed.hamedos.ui.HosTopBar
import com.hamed.hamedos.ui.LocalHostContext
import com.hamed.hamedos.ui.LocalWebPage
import com.hamed.hamedos.ui.WebViewHolder
import com.hamed.hamedos.ui.clipboardText
import com.hamed.hamedos.ui.theme.HosColors
import com.hamed.hamedos.ui.theme.HosDimens

/**
 * Terminal screen. With the Debian engine it is a real interactive terminal
 * (ttyd + tmux inside Linux) plus a row of keys phones lack (Esc, Tab, Ctrl+C,
 * arrows). Other engines get the simple read-only view with fixed commands.
 */
@Composable
fun TerminalScreen(
    state: RuntimeState,
    simulated: Boolean,
    logs: List<LogEntry>,
    endpoint: WebEndpoint?,
    holder: WebViewHolder,
    onProbe: (Probe) -> Unit,
    onClear: () -> Unit,
    onOpenLogs: () -> Unit,
    onBack: () -> Unit,
) {
    val host = LocalHostContext.current
    if (endpoint != null && host != null && state is RuntimeState.Running) {
        WebTerminal(endpoint, holder, host, onOpenLogs, onBack)
    } else {
        ProbeTerminal(state, simulated, logs, onProbe, onClear, onBack)
    }
}

@Composable
private fun WebTerminal(
    endpoint: WebEndpoint,
    holder: WebViewHolder,
    host: Context,
    onOpenLogs: () -> Unit,
    onBack: () -> Unit,
) {
    var reading by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { HosTopBar(stringResource(R.string.terminal_title), onBack) }
            TextButton(onClick = { reading = !reading }) {
                Text(
                    stringResource(if (reading) R.string.terminal_back_to_terminal else R.string.terminal_read),
                    color = HosColors.Primary,
                )
            }
            TextButton(onClick = onOpenLogs) {
                Text(stringResource(R.string.logs_title), color = HosColors.TextSecondary)
            }
            TextButton(onClick = { holder.reload() }) {
                Text(stringResource(R.string.terminal_reload), color = HosColors.Primary)
            }
        }
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LocalWebPage(
                endpoint = endpoint,
                holder = holder,
                hostContext = host,
                modifier = Modifier.fillMaxSize(),
            )
            if (reading) ReadingPane(holder)
        }
        // Keys that phone keyboards don't have. Always left-to-right.
        val keys = terminalKeys()
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(HosColors.Surface),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(keys) { key ->
                    Surface(
                        onClick = {
                            if (key.paste) {
                                clipboardText(host)?.takeIf { it.isNotEmpty() }?.let { holder.sendToTerminal(it) }
                            } else {
                                holder.sendToTerminal(key.data)
                            }
                        },
                        shape = RoundedCornerShape(HosDimens.RadiusPill),
                        color = HosColors.SurfaceElevated,
                        modifier = Modifier.heightIn(min = HosDimens.TouchMin),
                    ) {
                        Box(Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                            Text(
                                key.label,
                                color = if (key.accent) HosColors.Primary else HosColors.TextPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 14.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

private class TermKey(
    val label: String,
    val data: String,
    val accent: Boolean = false,
    val paste: Boolean = false,
)

@Composable
private fun terminalKeys(): List<TermKey> = listOf(
    TermKey(stringResource(R.string.terminal_paste), "", accent = true, paste = true),
    TermKey("ESC", "\u001b"),
    TermKey("TAB", "\t"),
    TermKey("CTRL+C", "\u0003"),
    TermKey("↑", "\u001b[A"),
    TermKey("↓", "\u001b[B"),
    TermKey("←", "\u001b[D"),
    TermKey("→", "\u001b[C"),
    TermKey("⏎", "\r"),
    TermKey("claude", "claude\r", accent = true),
    TermKey(stringResource(R.string.terminal_install_claude), "hamedos-install-claude\r", accent = true),
)

/** Read-only view with fixed safe commands (demo and Android-shell engines). */
@Composable
private fun ProbeTerminal(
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

/**
 * Easy-reading view of the terminal: Android draws the text, so Arabic is joined
 * and right-to-left (xterm.js shows it reversed). Follows new output live.
 */
@Composable
private fun ReadingPane(holder: WebViewHolder) {
    var lines by remember { mutableStateOf(emptyList<String>()) }
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) {
        while (true) {
            holder.readScreen { text ->
                lines = text.trimEnd().split('\n').dropLastWhile { it.isBlank() }
            }
            delay(1200)
        }
    }
    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) listState.scrollToItem(lines.lastIndex)
    }
    SelectionContainer(
        Modifier
            .fillMaxSize()
            .background(HosColors.Background)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        ) {
            items(lines.size) { i ->
                val line = lines[i]
                val arabic = line.any { it in '\u0600'..'\u06FF' || it in '\uFB50'..'\uFEFF' }
                Text(
                    text = if (line.isEmpty()) " " else line,
                    color = HosColors.TextPrimary,
                    fontSize = if (arabic) 16.sp else 13.sp,
                    lineHeight = if (arabic) 26.sp else 18.sp,
                    fontFamily = if (arabic) FontFamily.Default else FontFamily.Monospace,
                    style = TextStyle(textDirection = TextDirection.Content),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
