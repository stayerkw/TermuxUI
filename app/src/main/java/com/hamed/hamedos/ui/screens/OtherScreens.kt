package com.hamed.hamedos.ui.screens

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamed.hamedos.R
import com.hamed.hamedos.runtime.DesktopState
import com.hamed.hamedos.runtime.RuntimeState
import com.hamed.hamedos.ui.HosCard
import com.hamed.hamedos.ui.HosTopBar
import com.hamed.hamedos.ui.LocalHostContext
import com.hamed.hamedos.ui.LocalWebPage
import com.hamed.hamedos.ui.PlaceholderBody
import com.hamed.hamedos.ui.WebViewHolder
import com.hamed.hamedos.ui.theme.HosColors
import com.hamed.hamedos.ui.theme.HosDimens

/**
 * Desktop screen. With Debian: XFCE through noVNC in a WebView. Works in
 * portrait, landscape and Samsung DeX; the desktop resizes to the window.
 */
@Composable
fun DesktopScreen(
    runtimeState: RuntimeState,
    desktop: DesktopState,
    holder: WebViewHolder,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onOpenLogs: () -> Unit,
    onBack: () -> Unit,
) {
    val host = LocalHostContext.current
    if (desktop is DesktopState.Running && host != null) {
        ImmersiveWhileShown(host)
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { HosTopBar(stringResource(R.string.desktop_title), onBack) }
                TextButton(onClick = onOpenLogs) { Text(stringResource(R.string.logs_title), color = HosColors.TextSecondary) }
                TextButton(onClick = onStop) { Text(stringResource(R.string.desktop_stop), color = HosColors.Error) }
            }
            LocalWebPage(
                endpoint = desktop.endpoint,
                holder = holder,
                hostContext = host,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        }
        return
    }

    Column(Modifier.fillMaxSize()) {
        HosTopBar(stringResource(R.string.desktop_title), onBack)
        if (desktop == DesktopState.Unsupported) {
            PlaceholderBody(
                icon = R.drawable.ic_desktop,
                title = stringResource(R.string.desktop_title),
                body = stringResource(R.string.desktop_needs_debian),
            )
            return@Column
        }
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(HosDimens.ScreenPadding),
        ) {
            HosCard {
                Text(stringResource(R.string.desktop_title), color = HosColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.desktop_body_ready), color = HosColors.TextSecondary, fontSize = 14.sp, lineHeight = 22.sp)
                if (desktop is DesktopState.Error) {
                    Text(stringResource(R.string.desktop_failed, desktop.detail ?: ""), color = HosColors.Error, fontSize = 13.sp)
                }
                val running = runtimeState is RuntimeState.Running
                val busy = desktop == DesktopState.Starting || desktop == DesktopState.Stopping
                Button(
                    onClick = onStart,
                    enabled = running && !busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(HosDimens.RadiusPill),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HosColors.Primary,
                        contentColor = HosColors.Background,
                        disabledContainerColor = HosColors.PrimaryMuted,
                        disabledContentColor = HosColors.TextSecondary,
                    ),
                ) {
                    if (busy) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = HosColors.TextSecondary)
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.desktop_starting), fontWeight = FontWeight.Bold)
                    } else {
                        Text(stringResource(R.string.desktop_start), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
                if (!running) {
                    Text(stringResource(R.string.terminal_not_running), color = HosColors.Warning, fontSize = 12.sp)
                }
                Text(stringResource(R.string.desktop_tips), color = HosColors.TextSecondary, fontSize = 12.sp, lineHeight = 19.sp)
                TextButton(onClick = onOpenLogs) { Text(stringResource(R.string.logs_title), color = HosColors.Primary) }
            }
        }
    }
}

@Composable
fun AppsScreen() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        PlaceholderBody(
            icon = R.drawable.ic_apps,
            title = stringResource(R.string.apps_title),
            body = stringResource(R.string.apps_body),
        )
    }
}

@Composable
fun FilesScreen(homePath: String, rootfsPath: String) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(HosDimens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        HosCard {
            Text(stringResource(R.string.files_title), color = HosColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.files_body), color = HosColors.TextSecondary, fontSize = 14.sp, lineHeight = 22.sp)
            PathRow(stringResource(R.string.files_home), "/root", homePath)
            PathRow(stringResource(R.string.files_system), "/", rootfsPath)
        }
    }
}

@Composable
private fun PathRow(label: String, guest: String, host: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, color = HosColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column {
                Text("Linux: $guest", color = HosColors.Primary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                Text("Android: $host", color = HosColors.TextSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

/** Full screen for the Linux desktop (swipe from the edge shows the bars). */
@Composable
private fun ImmersiveWhileShown(host: Context) {
    val activity = host as? Activity ?: return
    DisposableEffect(activity) {
        val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { controller.show(WindowInsetsCompat.Type.systemBars()) }
    }
}
