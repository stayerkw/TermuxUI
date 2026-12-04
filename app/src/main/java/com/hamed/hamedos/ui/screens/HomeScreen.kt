package com.hamed.hamedos.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamed.hamedos.R
import com.hamed.hamedos.runtime.RuntimeKind
import com.hamed.hamedos.runtime.RuntimeState
import com.hamed.hamedos.ui.HosCard
import com.hamed.hamedos.ui.QuickTile
import com.hamed.hamedos.ui.theme.HosColors
import com.hamed.hamedos.ui.theme.HosDimens
import com.hamed.hamedos.update.AppUpdater

@Composable
fun HomeScreen(
    state: RuntimeState,
    engine: RuntimeKind,
    simulated: Boolean,
    onPrimaryAction: () -> Unit,
    onToggleLanguage: () -> Unit,
    onOpenTerminal: () -> Unit,
    onOpenDesktop: () -> Unit,
    onOpenFiles: () -> Unit,
    onOpenSettings: () -> Unit,
    updateState: AppUpdater.State,
    onInstallUpdate: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = HosDimens.ScreenPadding, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Header(onToggleLanguage)
        UpdateBanner(updateState, onInstallUpdate)
        StatusCard(state, engine, simulated, onPrimaryAction)

        Text(
            stringResource(R.string.quick_access),
            color = HosColors.TextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickTile(R.drawable.ic_terminal, stringResource(R.string.tile_terminal), onOpenTerminal, Modifier.weight(1f))
            QuickTile(R.drawable.ic_desktop, stringResource(R.string.tile_desktop), onOpenDesktop, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickTile(R.drawable.ic_files, stringResource(R.string.tile_files), onOpenFiles, Modifier.weight(1f))
            QuickTile(R.drawable.ic_settings, stringResource(R.string.tile_settings), onOpenSettings, Modifier.weight(1f))
        }

        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.credit),
            color = HosColors.TextSecondary,
            fontSize = 11.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}

@Composable
private fun Header(onToggleLanguage: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(R.drawable.ic_logo_mark),
            contentDescription = null,
            modifier = Modifier.size(44.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                stringResource(R.string.app_name),
                color = HosColors.TextPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                stringResource(R.string.eyebrow),
                color = HosColors.TextSecondary,
                fontSize = 10.sp,
                letterSpacing = 1.6.sp,
            )
        }
        val desc = stringResource(R.string.lang_switch_desc)
        OutlinedButton(
            onClick = onToggleLanguage,
            modifier = Modifier
                .heightIn(min = HosDimens.TouchMin)
                .semantics { contentDescription = desc },
            shape = RoundedCornerShape(HosDimens.RadiusPill),
        ) {
            Text(stringResource(R.string.lang_switch_label), color = HosColors.Primary, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun StatusCard(
    state: RuntimeState,
    engine: RuntimeKind,
    simulated: Boolean,
    onPrimaryAction: () -> Unit,
) {
    HosCard {
        Text(
            stringResource(R.string.home_title),
            color = HosColors.TextPrimary,
            fontSize = 21.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(stringResource(R.string.home_subtitle), color = HosColors.TextSecondary, fontSize = 13.sp)

        StatePill(state, simulated)
        Text(
            stringResource(R.string.engine_label, engineName(engine)),
            color = HosColors.TextSecondary,
            fontSize = 12.sp,
        )

        if (state is RuntimeState.Installing) {
            LinearProgressIndicator(
                progress = { state.progress },
                modifier = Modifier.fillMaxWidth(),
                color = HosColors.Primary,
                trackColor = HosColors.SurfaceElevated,
            )
        }

        if (state is RuntimeState.Error) {
            Surface(color = Color(0x26F16D72), shape = RoundedCornerShape(HosDimens.RadiusPill)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.error_title), color = HosColors.Error, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(errorLabel(state.code), color = HosColors.TextPrimary, fontSize = 13.sp)
                    state.detail?.let {
                        Text(stringResource(R.string.error_detail, it), color = HosColors.TextSecondary, fontSize = 11.sp)
                    }
                }
            }
        }

        Button(
            onClick = onPrimaryAction,
            enabled = !state.isBusy,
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
            if (state.isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = HosColors.TextSecondary,
                )
                Spacer(Modifier.width(10.dp))
            }
            Text(primaryActionLabel(state), fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }

        Text(engineNote(engine), color = HosColors.TextSecondary, fontSize = 11.sp, lineHeight = 18.sp)
    }
}

@Composable
private fun StatePill(state: RuntimeState, simulated: Boolean) {
    val (bg, fg) = when (state) {
        is RuntimeState.Running -> HosColors.PrimaryMuted to HosColors.Primary
        is RuntimeState.Error -> Color(0x26F16D72) to HosColors.Error
        else -> HosColors.SurfaceElevated to HosColors.TextSecondary
    }
    Surface(color = bg, shape = RoundedCornerShape(50)) {
        Text(
            stateLabel(state, simulated),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            color = fg,
            fontSize = 12.sp,
        )
    }
}

/** Shown only when a newer build is available or being installed. */
@Composable
private fun UpdateBanner(state: AppUpdater.State, onInstall: () -> Unit) {
    val text = when (state) {
        is AppUpdater.State.Available -> stringResource(R.string.update_available, state.info.versionName)
        is AppUpdater.State.Downloading -> stringResource(R.string.update_downloading, (state.progress * 100).toInt())
        is AppUpdater.State.ReadyToInstall -> stringResource(R.string.update_ready)
        else -> return
    }
    Surface(
        onClick = onInstall,
        color = HosColors.PrimaryMuted,
        shape = RoundedCornerShape(HosDimens.RadiusCard),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text,
            color = HosColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(16.dp),
        )
    }
}
