package com.hamed.hamedos.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.hamed.hamedos.MainViewModel
import com.hamed.hamedos.R
import com.hamed.hamedos.runtime.DesktopState
import com.hamed.hamedos.runtime.RuntimeState
import com.hamed.hamedos.ui.screens.AppsScreen
import com.hamed.hamedos.ui.screens.DesktopScreen
import com.hamed.hamedos.ui.screens.FilesScreen
import com.hamed.hamedos.ui.screens.HomeScreen
import com.hamed.hamedos.ui.screens.LogsScreen
import com.hamed.hamedos.ui.screens.SettingsScreen
import com.hamed.hamedos.ui.screens.TerminalScreen
import com.hamed.hamedos.ui.theme.HamedOSTheme
import com.hamed.hamedos.ui.theme.HosColors

/** Bottom navigation tabs (design: Home, Apps, Files, Settings). */
enum class Tab(@StringRes val label: Int, @DrawableRes val icon: Int) {
    HOME(R.string.nav_home, R.drawable.ic_home),
    APPS(R.string.nav_apps, R.drawable.ic_apps),
    FILES(R.string.nav_files, R.drawable.ic_files),
    SETTINGS(R.string.nav_settings, R.drawable.ic_settings),
}

/** Full-screen pages opened from Home, with a back arrow. */
enum class Detail { TERMINAL, DESKTOP, LOGS }

/**
 * Basic navigation without a navigation library: one selected tab plus an
 * optional detail page. Both survive rotation (rememberSaveable).
 */
@Composable
fun HamedOSApp(vm: MainViewModel) {
    val language by vm.language.collectAsState()
    val runtime by vm.runtime.collectAsState()
    val state by runtime.status.collectAsState()
    val logs by runtime.logs.collectAsState()
    val simulateFailure by vm.simulateFailure.collectAsState()
    val terminalEndpoint by runtime.terminal.collectAsState()
    val desktop by runtime.desktop.collectAsState()
    val resumeCount by vm.resumeCount.collectAsState()
    val updateState by vm.updater.state.collectAsState()

    // The Activity context, captured before the language wrapper replaces it.
    val hostContext = LocalContext.current
    val terminalHolder = remember { WebViewHolder("terminal", vm::addUiLog) }
    val desktopHolder = remember { WebViewHolder("desktop", vm::addUiLog) }
    // Links from Linux (Claude Code sign-in, xdg-open) open in the phone's browser.
    LaunchedEffect(Unit) {
        vm.urlRequests.collect { url ->
            if (url.startsWith("hamedos://")) vm.handleLinuxAction(url.removePrefix("hamedos://"))
            else openInBrowser(hostContext, url)
        }
    }
    // Drop the web pages when their Linux session ends.
    LaunchedEffect(terminalEndpoint) { if (terminalEndpoint == null) terminalHolder.destroy() }
    LaunchedEffect(desktop) { if (desktop !is DesktopState.Running) desktopHolder.destroy() }
    val desktopOnStart by vm.desktopOnStart.collectAsState()

    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var detail by rememberSaveable { mutableStateOf<Detail?>(null) }
    // Desktop-first: show the desktop as soon as it is ready after starting.
    LaunchedEffect(desktop) {
        if (desktop is DesktopState.Running && vm.consumeOpenDesktop()) detail = Detail.DESKTOP
    }

    BackHandler(enabled = detail != null || tab != Tab.HOME) {
        if (detail != null) detail = null else tab = Tab.HOME
    }

    HamedOSTheme {
        CompositionLocalProvider(LocalHostContext provides hostContext) {
            ProvideAppLanguage(language) {
                Scaffold(
                    containerColor = HosColors.Background,
                    bottomBar = {
                        if (detail == null) {
                            BottomBar(selected = tab, onSelect = { tab = it })
                        }
                    },
                ) { padding ->
                    Box(
                        Modifier
                            .padding(padding)
                            .fillMaxSize()
                    ) {
                        when (detail) {
                            Detail.TERMINAL -> TerminalScreen(
                                state = state,
                                simulated = runtime.isSimulated,
                                logs = logs,
                                endpoint = terminalEndpoint,
                                holder = terminalHolder,
                                onProbe = vm::runProbe,
                                onClear = vm::clearLogs,
                                onOpenLogs = { detail = Detail.LOGS },
                                onBack = { detail = null },
                            )
                            Detail.DESKTOP -> DesktopScreen(
                                runtimeState = state,
                                desktop = desktop,
                                holder = desktopHolder,
                                onStart = vm::startDesktop,
                                onStop = vm::stopDesktop,
                                onOpenLogs = { detail = Detail.LOGS },
                                onBack = { detail = null },
                            )
                            Detail.LOGS -> LogsScreen(
                                logs = logs,
                                diagnostics = vm::diagnostics,
                                onBack = { detail = null },
                            )
                            null -> when (tab) {
                                Tab.HOME -> HomeScreen(
                                    state = state,
                                    engine = runtime.kind,
                                    simulated = runtime.isSimulated,
                                    onPrimaryAction = vm::onPrimaryAction,
                                    onToggleLanguage = vm::toggleLanguage,
                                    onOpenTerminal = { detail = Detail.TERMINAL },
                                    onOpenDesktop = { detail = Detail.DESKTOP },
                                    onOpenFiles = { tab = Tab.FILES },
                                    onOpenSettings = { tab = Tab.SETTINGS },
                                    updateState = updateState,
                                    onInstallUpdate = vm::installUpdate,
                                )
                                Tab.APPS -> AppsScreen()
                                Tab.FILES -> FilesScreen(vm.linuxHomePath, vm.rootfsPath)
                                Tab.SETTINGS -> SettingsScreen(
                                    language = language,
                                    engine = runtime.kind,
                                    canSwitchEngine = state !is RuntimeState.Running && !state.isBusy,
                                    simulateFailure = simulateFailure,
                                    onLanguage = vm::setLanguage,
                                    onEngine = vm::selectEngine,
                                    onSimulateFailure = vm::setSimulateFailure,
                                    resumeCount = resumeCount,
                                    desktopOnStart = desktopOnStart,
                                    onDesktopOnStart = vm::setDesktopOnStart,
                                    onOpenLogs = { detail = Detail.LOGS },
                                    updateState = updateState,
                                    onCheckUpdate = { vm.checkForUpdate(force = true) },
                                    onInstallUpdate = vm::installUpdate,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomBar(selected: Tab, onSelect: (Tab) -> Unit) {
    NavigationBar(containerColor = HosColors.Surface) {
        Tab.entries.forEach { item ->
            NavigationBarItem(
                selected = item == selected,
                onClick = { onSelect(item) },
                icon = { Icon(painterResource(item.icon), contentDescription = null) },
                label = { Text(stringResource(item.label)) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = HosColors.Primary,
                    selectedTextColor = HosColors.Primary,
                    indicatorColor = HosColors.PrimaryMuted,
                    unselectedIconColor = HosColors.TextSecondary,
                    unselectedTextColor = HosColors.TextSecondary,
                ),
            )
        }
    }
}
