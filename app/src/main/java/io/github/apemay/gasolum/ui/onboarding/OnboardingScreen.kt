// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.onboarding

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.core.domain.AppSettings
import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.ui.fuelLabel
import io.github.apemay.gasolum.ui.PrimaryFuelBadge
import io.github.apemay.gasolum.ui.components.AnimatedGasolumLogo
import io.github.apemay.gasolum.ui.components.SupportLinkCard
import io.github.apemay.gasolum.core.domain.SettingsRepository
import java.util.Locale
import org.koin.core.context.GlobalContext
import io.github.apemay.gasolum.ui.CountryFlag
import io.github.apemay.gasolum.ui.countryLabel
import androidx.core.net.toUri

private const val SOURCE_URL = "https://github.com/apemay/gasolum"
private const val ISSUES_URL = "https://github.com/apemay/gasolum/issues"

@Composable
fun OnboardingScreen() {
    val viewModel: OnboardingViewModel = viewModel(factory = onboardingFactory())
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { viewModel.onPermissionResult() }
    val restoreBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(viewModel::restoreBackup) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(24.dp),
    ) {
        LinearProgressIndicator(
            progress = { (state.step.ordinal + 1) / OnboardingStep.entries.size.toFloat() },
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
        Spacer(modifier = Modifier.height(28.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 8.dp),
        ) {
            when (state.step) {
                OnboardingStep.Welcome -> WelcomeStep(
                    countries = state.countries,
                    onCountry = viewModel::toggleCountry,
                    restoringBackup = state.restoringBackup,
                    restoreError = state.restoreError,
                    onRestoreBackup = {
                        restoreBackupLauncher.launch(arrayOf("application/json", "text/plain"))
                    },
                )
                OnboardingStep.Fuel -> FuelStep(
                    fuels = state.fuels,
                    onToggle = viewModel::toggleFuel,
                )
                OnboardingStep.Permissions -> PermissionsStep()
                OnboardingStep.Support -> SupportStep()
                OnboardingStep.Download -> DownloadStep(state)
                OnboardingStep.Ready -> ReadyStep()
            }
        }

        HorizontalDivider()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state.step.ordinal > 0 && !state.downloading && !state.restoredFromBackup) {
                TextButton(onClick = viewModel::back) {
                    Text(stringResource(R.string.common_back))
                }
            } else {
                Spacer(modifier = Modifier.width(8.dp))
            }
            when (state.step) {
                OnboardingStep.Download -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    when {
                        state.downloading -> Button(onClick = {}, enabled = false) {
                            Text(stringResource(R.string.onboarding_downloading))
                        }
                        state.downloadError -> {
                            OutlinedButton(onClick = viewModel::skipDownload) {
                                Text(stringResource(R.string.onboarding_download_skip))
                            }
                            Button(onClick = viewModel::startDownload) {
                                Text(stringResource(R.string.onboarding_download_retry))
                            }
                        }
                        else -> Button(onClick = viewModel::next) {
                            Text(stringResource(R.string.onboarding_next))
                        }
                    }
                }
                OnboardingStep.Ready -> Button(onClick = viewModel::finish) {
                    Text(stringResource(R.string.onboarding_start))
                }
                OnboardingStep.Permissions -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = viewModel::next) {
                        Text(stringResource(R.string.onboarding_skip))
                    }
                    Button(onClick = {
                        permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }) {
                        Text(stringResource(R.string.onboarding_allow_location))
                    }
                }
                else -> Button(
                    onClick = viewModel::next,
                    enabled = when (state.step) {
                        OnboardingStep.Welcome -> state.countries.isNotEmpty()
                        OnboardingStep.Fuel -> state.fuels.isNotEmpty()
                        else -> true
                    },
                ) {
                    Text(stringResource(R.string.onboarding_next))
                }
            }
        }
    }
}

@Composable
private fun WelcomeStep(
    countries: Set<Country>,
    onCountry: (Country) -> Unit,
    restoringBackup: Boolean,
    restoreError: Boolean,
    onRestoreBackup: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedGasolumLogo(
            modifier = Modifier.size(84.dp),
            cornerRadius = 20.dp,
        )
    }
    Spacer(modifier = Modifier.height(16.dp))
    Text(
        text = stringResource(R.string.onboarding_welcome_title),
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = stringResource(R.string.onboarding_welcome_body),
        style = MaterialTheme.typography.bodyLarge,
    )
    Spacer(modifier = Modifier.height(24.dp))
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.onboarding_restore_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.onboarding_restore_body),
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedButton(
                onClick = onRestoreBackup,
                enabled = !restoringBackup,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(
                        if (restoringBackup) {
                            R.string.onboarding_restore_busy
                        } else {
                            R.string.onboarding_restore_action
                        },
                    ),
                )
            }
            if (restoreError) {
                Text(
                    text = stringResource(R.string.onboarding_restore_error),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
    Spacer(modifier = Modifier.height(24.dp))
    Text(
        text = stringResource(R.string.onboarding_country_title),
        style = MaterialTheme.typography.titleMedium,
    )
    Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Country.entries.forEach { option ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onCountry(option) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 44.dp) {
                    Checkbox(
                        checked = option in countries,
                        onCheckedChange = { onCountry(option) },
                    )
                }
                CountryFlag(option)
                Text(
                    text = countryLabel(option),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            HorizontalDivider()
        }
    }
    if (countries.isEmpty()) {
        Text(
            text = stringResource(R.string.onboarding_country_required),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = stringResource(R.string.onboarding_country_hint),
        style = MaterialTheme.typography.bodySmall,
    )
}

private data class FuelCategory(val titleRes: Int, val fuels: List<FuelType>)

private val FUEL_CATEGORIES = listOf(
    FuelCategory(
        R.string.fuel_section_gasoline,
        listOf(
            FuelType.GASOLINE_95_E5,
            FuelType.GASOLINE_95_E10,
            FuelType.GASOLINE_95_PREMIUM,
            FuelType.GASOLINE_98,
            FuelType.GASOLINE_95_E85,
            FuelType.GASOLINE_95_E25,
            FuelType.GASOLINE_98_E10,
            FuelType.GASOLINE_100,
            FuelType.GASOLINE_RENEWABLE,
        ),
    ),
    FuelCategory(
        R.string.fuel_section_diesel,
        listOf(FuelType.DIESEL_A, FuelType.DIESEL_PREMIUM, FuelType.DIESEL_RENEWABLE),
    ),
    FuelCategory(
        R.string.fuel_section_gas,
        listOf(
            FuelType.LPG,
            FuelType.CNG,
            FuelType.CNG_M3,
            FuelType.LNG,
            FuelType.BIOGAS_CNG,
            FuelType.BIOGAS_LNG,
        ),
    ),
    FuelCategory(
        R.string.fuel_section_other,
        listOf(FuelType.HYDROGEN),
    ),
)

@Composable
private fun FuelStep(
    fuels: List<FuelType>,
    onToggle: (FuelType) -> Unit,
) {
    Text(
        text = stringResource(R.string.onboarding_fuel_title),
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = stringResource(R.string.onboarding_fuel_hint, AppSettings.MAX_FUELS),
        style = MaterialTheme.typography.bodySmall,
    )
    Spacer(modifier = Modifier.height(8.dp))
    FUEL_CATEGORIES.forEachIndexed { categoryIndex, category ->
        Text(
            text = stringResource(category.titleRes).uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
        )
        category.fuels.forEach { fuel ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle(fuel) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 44.dp) {
                    Checkbox(
                        checked = fuel in fuels,
                        onCheckedChange = { onToggle(fuel) },
                    )
                }
                Text(
                    text = fuelLabel(fuel),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                )
                if (fuel == fuels.firstOrNull()) {
                    PrimaryFuelBadge(modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
        if (categoryIndex < FUEL_CATEGORIES.lastIndex) {
            HorizontalDivider()
        }
    }
    if (fuels.isEmpty()) {
        Text(
            text = stringResource(R.string.onboarding_fuel_required),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun PermissionsStep() {
    Text(
        text = stringResource(R.string.onboarding_permissions_title),
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = stringResource(R.string.onboarding_permissions_body),
        style = MaterialTheme.typography.bodyLarge,
    )
    Spacer(modifier = Modifier.height(16.dp))
    Card(shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Icon(
                imageVector = Icons.Filled.LocationOn,
                contentDescription = null,
            )
            Text(
                text = stringResource(R.string.onboarding_permissions_note),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
    }
}

@Composable
private fun SupportStep() {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_favorite_filled),
            contentDescription = null,
            modifier = Modifier.size(28.dp),
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
    Spacer(modifier = Modifier.height(12.dp))
    Text(
        text = stringResource(R.string.onboarding_support_title),
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = stringResource(R.string.onboarding_support_body),
        style = MaterialTheme.typography.bodyLarge,
    )
    Spacer(modifier = Modifier.height(14.dp))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SupportLinkCard(
            title = stringResource(R.string.support_source_title),
            subtitle = stringResource(R.string.support_source_subtitle),
            iconRes = R.drawable.ic_code,
            onClick = { openUrl(context, SOURCE_URL) },
            modifier = Modifier.fillMaxWidth(),
        )
        SupportLinkCard(
            title = stringResource(R.string.support_bug_title),
            subtitle = stringResource(R.string.support_bug_subtitle),
            iconRes = R.drawable.ic_bug,
            onClick = { openUrl(context, ISSUES_URL) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun DownloadStep(state: OnboardingUiState) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.onboarding_download_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.onboarding_download_body),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(28.dp))
        if (state.downloading) {
            androidx.compose.material3.CircularProgressIndicator()
            Spacer(modifier = Modifier.height(16.dp))
            if (state.downloadingCountry != null) {
                val country = state.downloadingCountry
                Text(
                    text = if (state.downloadCountryCount > 1) {
                        stringResource(
                            R.string.onboarding_download_country_progress,
                            countryLabel(country),
                            state.downloadCountryIndex,
                            state.downloadCountryCount,
                        )
                    } else {
                        stringResource(R.string.onboarding_download_country, countryLabel(country))
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            } else if (state.downloadCountryCount > 1) {
                Text(
                    text = stringResource(
                        R.string.onboarding_download_countries,
                        state.downloadCountryCount,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }
            if (state.downloadProcessing) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.onboarding_download_processing),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                state.downloadProcessedItems?.let { processed ->
                    Text(
                        text = if (state.downloadProcessedTotal != null) {
                            stringResource(
                                R.string.onboarding_processing_items,
                                processed,
                                state.downloadProcessedTotal,
                            )
                        } else {
                            stringResource(
                                R.string.onboarding_processing_items_unknown,
                                processed,
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            state.downloadBytes?.let { bytesRead ->
                val downloaded = String.format(Locale.getDefault(), "%.1f", bytesRead / 1_048_576.0)
                val total = state.downloadTotal?.let {
                    String.format(Locale.getDefault(), "%.1f", it / 1_048_576.0)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = when {
                        state.downloadProcessing && total != null -> stringResource(
                            R.string.onboarding_download_downloaded,
                            downloaded,
                            total,
                        )
                        state.downloadProcessing -> stringResource(
                            R.string.onboarding_download_downloaded_unknown,
                            downloaded,
                        )
                        total != null -> stringResource(
                            R.string.onboarding_download_progress,
                            downloaded,
                            total,
                        )
                        else -> stringResource(
                            R.string.onboarding_download_progress_unknown,
                            downloaded,
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            val processingTotal = state.downloadProcessedTotal
            val processingDone = state.downloadProcessedItems
            val totalBytes = state.downloadTotal
            if (processingTotal != null && processingTotal > 0 && processingDone != null) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { processingDone.toFloat() / processingTotal.toFloat() },
                    modifier = Modifier.width(220.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            } else if (totalBytes != null && totalBytes > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { (state.downloadBytes ?: 0L).toFloat() / totalBytes.toFloat() },
                    modifier = Modifier.width(220.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
        } else if (state.downloadError) {
            Text(
                text = stringResource(R.string.onboarding_download_error),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ReadyStep() {
    Text(
        text = stringResource(R.string.onboarding_ready_title),
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = stringResource(R.string.onboarding_ready_body),
        style = MaterialTheme.typography.bodyLarge,
    )
}

private fun openUrl(context: Context, url: String) {
    ContextCompat.startActivity(context, Intent(Intent.ACTION_VIEW, url.toUri()), null)
}

@Composable
private fun onboardingFactory(): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val koin = GlobalContext.get()
        return OnboardingViewModel(koin.get(), koin.get(), koin.get()) as T
    }
}
