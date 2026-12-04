package com.hamed.hamedos.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamed.hamedos.AppLanguage
import com.hamed.hamedos.BuildConfig
import com.hamed.hamedos.R
import com.hamed.hamedos.runtime.RuntimeKind
import com.hamed.hamedos.ui.HosCard
import com.hamed.hamedos.ui.LocalHostContext
import com.hamed.hamedos.ui.theme.HosColors
import com.hamed.hamedos.ui.theme.HosDimens
import com.hamed.hamedos.update.AppUpdater

@Composable
fun SettingsScreen(
    language: AppLanguage,
    engine: RuntimeKind,
    canSwitchEngine: Boolean,
    simulateFailure: Boolean,
    onLanguage: (AppLanguage) -> Unit,
    onEngine: (RuntimeKind) -> Unit,
    onSimulateFailure: (Boolean) -> Unit,
    resumeCount: Int,
    desktopOnStart: Boolean,
    onDesktopOnStart: (Boolean) -> Unit,
    onOpenLogs: () -> Unit,
    updateState: AppUpdater.State,
    onCheckUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(HosDimens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            stringResource(R.string.settings_title),
            color = HosColors.TextPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
        )

        PhoneReadinessCard(resumeCount)

        HosCard {
            SectionTitle(stringResource(R.string.settings_language))
            ChoiceRow(stringResource(R.string.settings_language_ar), language == AppLanguage.AR, true) {
                onLanguage(AppLanguage.AR)
            }
            ChoiceRow(stringResource(R.string.settings_language_en), language == AppLanguage.EN, true) {
                onLanguage(AppLanguage.EN)
            }
        }

        HosCard {
            SectionTitle(stringResource(R.string.settings_engine))
            RuntimeKind.entries.forEach { kind ->
                ChoiceRow(engineName(kind), engine == kind, canSwitchEngine) { onEngine(kind) }
            }
            if (!canSwitchEngine) {
                Text(stringResource(R.string.settings_engine_locked), color = HosColors.Warning, fontSize = 12.sp)
            }
            Text(engineNote(engine), color = HosColors.TextSecondary, fontSize = 12.sp, lineHeight = 18.sp)

            if (engine == RuntimeKind.DEBIAN_PROOT) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = HosDimens.TouchMin)
                        .toggleable(value = desktopOnStart, role = Role.Switch, onValueChange = onDesktopOnStart),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.settings_desktop_on_start),
                        color = HosColors.TextPrimary,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = desktopOnStart,
                        onCheckedChange = null,
                        colors = SwitchDefaults.colors(checkedThumbColor = HosColors.Background, checkedTrackColor = HosColors.Primary),
                    )
                }
            }

            val switchEnabled = engine == RuntimeKind.MOCK
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = HosDimens.TouchMin)
                    .toggleable(
                        value = simulateFailure,
                        enabled = switchEnabled,
                        role = Role.Switch,
                        onValueChange = onSimulateFailure,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.settings_simulate_failure),
                    color = if (switchEnabled) HosColors.TextPrimary else HosColors.TextSecondary,
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = simulateFailure,
                    onCheckedChange = null,
                    enabled = switchEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = HosColors.Background,
                        checkedTrackColor = HosColors.Primary,
                    ),
                )
            }
        }

        HosCard {
            SectionTitle(stringResource(R.string.update_title))
            Text(
                stringResource(R.string.settings_version, BuildConfig.VERSION_NAME) + " (" + BuildConfig.VERSION_CODE + ")",
                color = HosColors.TextSecondary,
                fontSize = 13.sp,
            )
            val (line, color) = when (updateState) {
                AppUpdater.State.Idle -> stringResource(R.string.update_idle) to HosColors.TextSecondary
                AppUpdater.State.Checking -> stringResource(R.string.update_checking) to HosColors.TextSecondary
                AppUpdater.State.UpToDate -> stringResource(R.string.update_latest) to HosColors.Success
                is AppUpdater.State.Available -> stringResource(R.string.update_available, updateState.info.versionName) to HosColors.Primary
                is AppUpdater.State.Downloading -> stringResource(R.string.update_downloading, (updateState.progress * 100).toInt()) to HosColors.Primary
                is AppUpdater.State.ReadyToInstall -> stringResource(R.string.update_ready) to HosColors.Primary
                is AppUpdater.State.Failed -> stringResource(R.string.update_failed, updateState.message) to HosColors.Error
            }
            Text(line, color = color, fontSize = 13.sp)
            Row {
                TextButton(onClick = onCheckUpdate, modifier = Modifier.heightIn(min = HosDimens.TouchMin)) {
                    Text(stringResource(R.string.update_check), color = HosColors.Primary)
                }
                if (updateState is AppUpdater.State.Available || updateState is AppUpdater.State.ReadyToInstall) {
                    TextButton(onClick = onInstallUpdate, modifier = Modifier.heightIn(min = HosDimens.TouchMin)) {
                        Text(stringResource(R.string.update_install), color = HosColors.Primary)
                    }
                }
            }
            Text(stringResource(R.string.update_hint), color = HosColors.TextSecondary, fontSize = 12.sp, lineHeight = 18.sp)
        }

        HosCard {
            SectionTitle(stringResource(R.string.settings_about))
            Text(stringResource(R.string.app_name), color = HosColors.TextPrimary, fontSize = 15.sp)
            Text(
                stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                color = HosColors.TextSecondary,
                fontSize = 13.sp,
            )
            Text(stringResource(R.string.credit), color = HosColors.TextSecondary, fontSize = 13.sp)
            TextButton(onClick = onOpenLogs, modifier = Modifier.heightIn(min = HosDimens.TouchMin)) {
                Text(stringResource(R.string.logs_title), color = HosColors.Primary)
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = HosColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, enabled: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = HosDimens.TouchMin)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            enabled = enabled,
            colors = RadioButtonDefaults.colors(selectedColor = HosColors.Primary),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            label,
            color = if (enabled) HosColors.TextPrimary else HosColors.TextSecondary,
            fontSize = 14.sp,
        )
    }
}

/**
 * Samsung / Android settings that decide whether Linux keeps running:
 * battery "Unrestricted", and the developer option that stops Android from
 * killing apps with many child processes (XFCE + Claude Code need that).
 */
@Composable
private fun PhoneReadinessCard(resumeCount: Int) {
    val ctx = LocalHostContext.current ?: return
    val batteryOk = remember(resumeCount) {
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
        pm.isIgnoringBatteryOptimizations(ctx.packageName)
    }
    HosCard {
        SectionTitle(stringResource(R.string.ready_title))
        Text(stringResource(R.string.ready_intro), color = HosColors.TextSecondary, fontSize = 12.sp, lineHeight = 18.sp)

        ReadinessItem(
            title = stringResource(R.string.ready_battery),
            ok = batteryOk,
            body = stringResource(R.string.ready_battery_body),
            action = stringResource(R.string.ready_battery_action),
        ) {
            @SuppressLint("BatteryLife")
            val i = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))
            open(ctx, i, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
        ReadinessItem(
            title = stringResource(R.string.ready_sleep),
            ok = null,
            body = stringResource(R.string.ready_sleep_body),
            action = stringResource(R.string.ready_sleep_action),
        ) {
            open(
                ctx,
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")),
                null,
            )
        }
        ReadinessItem(
            title = stringResource(R.string.ready_children),
            ok = null,
            body = stringResource(R.string.ready_children_body),
            action = stringResource(R.string.ready_children_action),
        ) {
            open(ctx, Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS), Intent(Settings.ACTION_DEVICE_INFO_SETTINGS))
        }
    }
}

@Composable
private fun ReadinessItem(title: String, ok: Boolean?, body: String, action: String, onAction: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = HosColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            when (ok) {
                true -> Text(stringResource(R.string.ready_ok), color = HosColors.Success, fontSize = 12.sp)
                false -> Text(stringResource(R.string.ready_needed), color = HosColors.Warning, fontSize = 12.sp)
                null -> Unit
            }
        }
        Text(body, color = HosColors.TextSecondary, fontSize = 12.sp, lineHeight = 18.sp)
        if (ok != true) {
            TextButton(onClick = onAction, modifier = Modifier.heightIn(min = HosDimens.TouchMin)) {
                Text(action, color = HosColors.Primary)
            }
        }
    }
}

private fun open(ctx: Context, intent: Intent, fallback: Intent?) {
    try {
        ctx.startActivity(intent)
    } catch (_: Exception) {
        if (fallback != null) runCatching { ctx.startActivity(fallback) }
    }
}
