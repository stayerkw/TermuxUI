package com.hamed.hamedos.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.hamed.hamedos.R
import com.hamed.hamedos.ui.HosTopBar
import com.hamed.hamedos.ui.PlaceholderBody
import com.hamed.hamedos.ui.theme.HosColors

@Composable
fun DesktopScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        HosTopBar(stringResource(R.string.desktop_title), onBack)
        PlaceholderBody(
            icon = R.drawable.ic_desktop,
            title = stringResource(R.string.desktop_title),
            body = stringResource(R.string.desktop_body),
        )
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
fun FilesScreen(privateFolderPath: String) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        PlaceholderBody(
            icon = R.drawable.ic_files,
            title = stringResource(R.string.files_title),
            body = stringResource(R.string.files_body),
        ) {
            Text(stringResource(R.string.files_private_dir), color = HosColors.TextSecondary, fontSize = 12.sp)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(privateFolderPath, color = HosColors.TextPrimary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            }
        }
    }
}
