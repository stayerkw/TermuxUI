package com.hamed.hamedos.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamed.hamedos.BuildConfig
import com.hamed.hamedos.R
import com.hamed.hamedos.runtime.LogEntry
import com.hamed.hamedos.ui.HosTopBar
import com.hamed.hamedos.ui.LocalHostContext
import com.hamed.hamedos.ui.theme.HosColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Everything needed to diagnose a problem in one copyable text:
 * app log, web page errors and the Linux-side log files.
 */
@Composable
fun LogsScreen(
    logs: List<LogEntry>,
    diagnostics: () -> String,
    onBack: () -> Unit,
) {
    val host = LocalHostContext.current
    var extra by remember { mutableStateOf("") }
    LaunchedEffect(logs.size) { extra = diagnostics() }
    val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
    val text = buildString {
        appendLine("HamedOS ${BuildConfig.VERSION_NAME}")
        logs.forEach { appendLine("${fmt.format(Date(it.timeMillis))} ${it.level.name.take(4)} ${it.text}") }
        if (extra.isNotBlank()) append(extra)
    }
    val copiedMsg = stringResource(R.string.logs_copied)

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { HosTopBar(stringResource(R.string.logs_title), onBack) }
            TextButton(onClick = {
                host?.let { copy(it, text) }
                host?.let { Toast.makeText(it, copiedMsg, Toast.LENGTH_SHORT).show() }
            }) {
                Text(stringResource(R.string.logs_copy), color = HosColors.Primary)
            }
        }
        Text(
            stringResource(R.string.logs_hint),
            color = HosColors.TextSecondary,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            SelectionContainer {
                Text(
                    text,
                    color = HosColors.TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                        .verticalScroll(rememberScrollState(Int.MAX_VALUE))
                        .horizontalScroll(rememberScrollState()),
                )
            }
        }
    }
}

private fun copy(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("HamedOS log", text))
}
