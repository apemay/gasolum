// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import io.github.apemay.gasolum.core.domain.AppSettings
import io.github.apemay.gasolum.core.domain.SettingsRepository
import io.github.apemay.gasolum.ui.onboarding.OnboardingScreen
import org.koin.core.context.GlobalContext
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.apemay.gasolum.ui.about.AboutScreen
import io.github.apemay.gasolum.ui.fuels.FuelScreen
import io.github.apemay.gasolum.ui.settings.CountriesScreen
import io.github.apemay.gasolum.ui.settings.ModeConditionsScreen
import io.github.apemay.gasolum.ui.profile.UserScreen
import io.github.apemay.gasolum.ui.offline.OfflineScreen
import io.github.apemay.gasolum.ui.settings.DownloadedDataScreen
import io.github.apemay.gasolum.ui.settings.SettingsScreen
import io.github.apemay.gasolum.ui.settings.VehiclesScreen
import io.github.apemay.gasolum.data.backup.BackupManager
import kotlinx.coroutines.launch

private enum class Screen { Home, Fuels, Countries, ModeConditions, Settings, DownloadedData, Offline, About, User, Vehicles }

@Composable
fun AppRoot() {
    val settingsRepository: SettingsRepository = remember { GlobalContext.get().get() }
    val backupManager: BackupManager = remember { GlobalContext.get().get() }
    val settings by settingsRepository.settings.collectAsState(initial = AppSettings())
    LaunchedEffect(settings.onboardingDone) {
        if (settings.onboardingDone) {
            runCatching { backupManager.autoBackupIfNeeded() }
        }
    }
    if (!settings.onboardingDone || settings.countries.isEmpty() || settings.fuels.isEmpty()) {
        OnboardingScreen()
        return
    }

    var screen by remember { mutableStateOf(Screen.Home) }
    var fuelsReturn by remember { mutableStateOf(Screen.Home) }
    var countriesReturn by remember { mutableStateOf(Screen.Home) }
    var userStartInRefuelings by remember { mutableStateOf(false) }
    var userStartInDiscounts by remember { mutableStateOf(false) }
    var homeTourTrigger by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    fun back(): Boolean = when (screen) {
        Screen.Home -> false
        Screen.Fuels -> { screen = fuelsReturn; true }
        Screen.Countries -> { screen = countriesReturn; true }
        Screen.ModeConditions -> { screen = Screen.Settings; true }
        Screen.Settings, Screen.User -> { screen = Screen.Home; true }
        Screen.DownloadedData -> { screen = Screen.Settings; true }
        Screen.Offline, Screen.About -> { screen = Screen.Settings; true }
        Screen.Vehicles -> { screen = Screen.User; true }
    }

    BackHandler(enabled = screen != Screen.Home) { back() }

    when (screen) {
        Screen.Home -> HomeScreen(
            onOpenSettings = { screen = Screen.Settings },
            onOpenFuels = { fuelsReturn = Screen.Home; screen = Screen.Fuels },
            onOpenUser = {
                userStartInRefuelings = false
                userStartInDiscounts = false
                screen = Screen.User
            },
            onOpenDiscounts = {
                userStartInRefuelings = false
                userStartInDiscounts = true
                screen = Screen.User
            },
            appTourCompleted = settings.appTourCompleted,
            tourTrigger = homeTourTrigger,
            onTourCompleted = {
                scope.launch {
                    settingsRepository.update { it.copy(appTourCompleted = true) }
                }
            },
            onTourTriggerConsumed = { homeTourTrigger = 0 },
        )
        Screen.Fuels -> FuelScreen(
            onBack = { back() },
            modifier = Modifier.safeDrawingPadding(),
        )
        Screen.Countries -> CountriesScreen(
            onBack = { back() },
            modifier = Modifier.safeDrawingPadding(),
        )
        Screen.ModeConditions -> ModeConditionsScreen(
            onBack = { back() },
            modifier = Modifier.safeDrawingPadding(),
        )
        Screen.Settings -> SettingsScreen(
            onBack = { back() },
            onOpenOffline = { screen = Screen.Offline },
            onOpenAbout = { screen = Screen.About },
            onOpenFuels = { fuelsReturn = Screen.Settings; screen = Screen.Fuels },
            onOpenCountries = { countriesReturn = Screen.Settings; screen = Screen.Countries },
            onOpenModeConditions = { screen = Screen.ModeConditions },
            onOpenDownloadedData = { screen = Screen.DownloadedData },
            onStartTour = {
                homeTourTrigger += 1
                screen = Screen.Home
            },
            modifier = Modifier.safeDrawingPadding(),
        )
        Screen.DownloadedData -> DownloadedDataScreen(
            onBack = { back() },
            modifier = Modifier.safeDrawingPadding(),
        )
        Screen.Offline -> OfflineScreen(
            onBack = { back() },
            modifier = Modifier.safeDrawingPadding(),
        )
        Screen.About -> AboutScreen(
            onBack = { back() },
            modifier = Modifier.safeDrawingPadding(),
        )
        Screen.User -> UserScreen(
            onBack = { back() },
            startInRefuelings = userStartInRefuelings,
            startInDiscounts = userStartInDiscounts,
            onOpenVehicles = {
                userStartInRefuelings = true
                screen = Screen.Vehicles
            },
            modifier = Modifier.safeDrawingPadding(),
        )
        Screen.Vehicles -> VehiclesScreen(
            onBack = { back() },
            modifier = Modifier.safeDrawingPadding(),
        )
    }
}
