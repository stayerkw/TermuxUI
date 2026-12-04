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
import androidx.compose.runtime.Composable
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
import com.hamed.hamedos.ui.theme.HosColors
import com.hamed.hamedos.ui.theme.HosDimens

@Composable
fun SettingsScreen(
    language: AppLanguage,
    engine: RuntimeKind,
    canSwitchEngine: Boolean,
    simulateFailure: Boolean,
    onLanguage: (AppLanguage) -> Unit,
    onEngine: (RuntimeKind) -> Unit,
    onSimulateFailure: (Boolean) -> Unit,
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
            SectionTitle(stringResource(R.string.settings_about))
            Text(stringResource(R.string.app_name), color = HosColors.TextPrimary, fontSize = 15.sp)
            Text(
                stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                color = HosColors.TextSecondary,
                fontSize = 13.sp,
            )
            Text(stringResource(R.string.credit), color = HosColors.TextSecondary, fontSize = 13.sp)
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
