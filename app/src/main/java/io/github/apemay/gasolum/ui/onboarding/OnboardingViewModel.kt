// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.onboarding

import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.apemay.gasolum.core.domain.AppSettings
import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.PriceProgress
import io.github.apemay.gasolum.core.domain.RefreshPricesUseCase
import io.github.apemay.gasolum.core.domain.RefreshReport
import io.github.apemay.gasolum.core.domain.SettingsRepository
import io.github.apemay.gasolum.data.backup.BackupManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class OnboardingStep { Welcome, Fuel, Permissions, Support, Download, Ready }

private fun regionalCountry(): Country? {
    val region = java.util.Locale.getDefault().country
    return Country.entries.firstOrNull { it.isoCode.equals(region, ignoreCase = true) }
}

data class OnboardingUiState(
    val step: OnboardingStep = OnboardingStep.Welcome,
    val countries: Set<Country> = regionalCountry()?.let(::setOf) ?: emptySet(),
    val fuels: List<FuelType> = emptyList(),
    val locationAsked: Boolean = false,
    val downloading: Boolean = false,
    val downloaded: Boolean = false,
    val downloadError: Boolean = false,
    val downloadingCountry: Country? = null,
    val downloadBytes: Long? = null,
    val downloadTotal: Long? = null,
    val downloadProcessing: Boolean = false,
    val downloadCountryIndex: Int = 0,
    val downloadCountryCount: Int = 0,
    val downloadProcessedItems: Int? = null,
    val downloadProcessedTotal: Int? = null,
    val restoringBackup: Boolean = false,
    val restoreError: Boolean = false,
    val restoredFromBackup: Boolean = false,
    val restoredLanguageTag: String? = null,
)

class OnboardingViewModel(
    private val settingsRepository: SettingsRepository,
    private val refreshPrices: RefreshPricesUseCase,
    private val backupManager: BackupManager,
) : ViewModel() {

    private var downloadJob: Job? = null

    private val _state = MutableStateFlow(OnboardingUiState())
    val state: StateFlow<OnboardingUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val stored = settingsRepository.current()
            _state.update {
                it.copy(
                    countries = stored.countries.ifEmpty { it.countries },
                    fuels = stored.fuels,
                )
            }
        }
    }

    fun restoreBackup(uri: Uri) {
        if (_state.value.restoringBackup) return
        viewModelScope.launch {
            _state.update { it.copy(restoringBackup = true, restoreError = false) }
            val restored = backupManager.restore(uri, onboardingDoneOverride = false).getOrNull()
            if (restored == null || restored.countries.isEmpty() || restored.fuels.isEmpty()) {
                _state.update { it.copy(restoringBackup = false, restoreError = true) }
                return@launch
            }
            _state.update {
                it.copy(
                    countries = restored.countries,
                    fuels = restored.fuels,
                    step = OnboardingStep.Download,
                    restoringBackup = false,
                    restoreError = false,
                    restoredFromBackup = true,
                    restoredLanguageTag = restored.languageTag,
                    downloading = false,
                    downloaded = false,
                    downloadError = false,
                    downloadingCountry = null,
                    downloadBytes = null,
                    downloadTotal = null,
                    downloadProcessing = false,
                    downloadCountryIndex = 0,
                    downloadCountryCount = 0,
                    downloadProcessedItems = null,
                    downloadProcessedTotal = null,
                )
            }
            startDownload()
        }
    }

    fun toggleCountry(country: Country) {
        val current = _state.value.countries
        val updated = when {
            country in current && current.size > 1 -> current - country
            country !in current -> current + country
            else -> current
        }
        _state.update { it.copy(countries = updated) }
        viewModelScope.launch { settingsRepository.update { it.copy(countries = updated) } }
    }

    fun toggleFuel(fuel: FuelType) {
        val current = _state.value.fuels
        val updated = when {
            fuel in current -> current - fuel
            current.size >= AppSettings.MAX_FUELS -> current
            else -> current + fuel
        }
        _state.update { it.copy(fuels = updated) }
        viewModelScope.launch { settingsRepository.update { it.copy(fuels = updated) } }
    }

    fun next() {
        val current = _state.value
        if (current.step == OnboardingStep.Welcome && current.countries.isEmpty()) return
        if (current.step == OnboardingStep.Fuel && current.fuels.isEmpty()) return
        if (current.step == OnboardingStep.Welcome || current.step == OnboardingStep.Fuel) {
            viewModelScope.launch {
                settingsRepository.update {
                    it.copy(countries = current.countries, fuels = current.fuels)
                }
            }
        }
        val next = OnboardingStep.entries.getOrNull(current.step.ordinal + 1) ?: return
        _state.update { it.copy(step = next) }
        if (next == OnboardingStep.Download) startDownload()
    }

    fun back() {
        if (_state.value.downloading || _state.value.restoredFromBackup) return
        val step = _state.value.step
        val previous = OnboardingStep.entries.getOrNull(step.ordinal - 1) ?: return
        _state.update { it.copy(step = previous) }
    }

    fun startDownload() {
        if (_state.value.downloading || _state.value.downloaded) return
        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            _state.update {
                it.copy(downloading = true, downloadError = false, downloaded = false)
            }
            val countryList = _state.value.countries.toList()
            if (countryList.size > 1) {
                _state.update {
                    it.copy(
                        downloadingCountry = null,
                        downloadBytes = null,
                        downloadTotal = null,
                        downloadProcessing = false,
                        downloadCountryIndex = 0,
                        downloadCountryCount = countryList.size,
                        downloadProcessedItems = null,
                        downloadProcessedTotal = null,
                    )
                }
                val progressByCountry = mutableMapOf<Country, PriceProgress>()
                val reports = refreshPrices.refreshAll(
                    countries = countryList,
                    concurrency = 2,
                    onProgress = { country, progress ->
                        val snapshot = synchronized(progressByCountry) {
                            progressByCountry[country] = progress
                            progressByCountry.values.toList()
                        }
                        val bytes = snapshot.sumOf { it.bytesRead }
                        val total = snapshot
                            .takeIf { list -> list.isNotEmpty() && list.all { it.totalBytes != null } }
                            ?.sumOf { it.totalBytes ?: 0L }
                        _state.update {
                            it.copy(
                                downloadBytes = bytes,
                                downloadTotal = total,
                                downloadProcessing = snapshot.any { it.processing },
                            )
                        }
                    },
                )
                if (reports.values.any { it is RefreshReport.Failed }) {
                    _state.update {
                        it.copy(
                            downloading = false,
                            downloadingCountry = null,
                            downloadError = true,
                        )
                    }
                    return@launch
                }
            } else {
                val country = countryList.firstOrNull()
                if (country != null) {
                    _state.update {
                        it.copy(
                            downloadingCountry = country,
                            downloadBytes = null,
                            downloadTotal = null,
                            downloadProcessing = false,
                            downloadCountryIndex = 1,
                            downloadCountryCount = 1,
                            downloadProcessedItems = null,
                            downloadProcessedTotal = null,
                        )
                    }
                    val report = runCatching {
                        refreshPrices.refresh(country) { progress ->
                            _state.update {
                                it.copy(
                                    downloadBytes = progress.bytesRead,
                                    downloadTotal = progress.totalBytes,
                                    downloadProcessing = progress.processing,
                                    downloadProcessedItems = progress.processedItems,
                                    downloadProcessedTotal = progress.totalItems,
                                )
                            }
                        }
                    }.getOrElse { RefreshReport.Failed(it.message.orEmpty()) }
                    if (report is RefreshReport.Failed) {
                        _state.update {
                            it.copy(
                                downloading = false,
                                downloadingCountry = null,
                                downloadError = true,
                            )
                        }
                        return@launch
                    }
                }
            }
            _state.update {
                it.copy(
                    step = OnboardingStep.Ready,
                    downloading = false,
                    downloadingCountry = null,
                    downloadCountryIndex = 0,
                    downloadCountryCount = 0,
                    downloadProcessedItems = null,
                    downloadProcessedTotal = null,
                    downloaded = true,
                )
            }
        }
    }

    fun skipDownload() {
        downloadJob?.cancel()
        _state.update {
            it.copy(
                step = OnboardingStep.Ready,
                downloading = false,
                downloadingCountry = null,
                downloadError = false,
            )
        }
    }

    fun onPermissionResult() {
        _state.update { it.copy(locationAsked = true) }
        next()
    }

    fun finish() {
        val current = _state.value
        val countries = current.countries
        val fuels = current.fuels
        if (countries.isEmpty() || fuels.isEmpty()) return
        viewModelScope.launch {
            settingsRepository.update {
                it.copy(countries = countries, fuels = fuels, onboardingDone = true)
            }
            if (current.restoredFromBackup) {
                val languageTag = current.restoredLanguageTag
                AppCompatDelegate.setApplicationLocales(
                    if (languageTag == null) {
                        LocaleListCompat.getEmptyLocaleList()
                    } else {
                        LocaleListCompat.forLanguageTags(languageTag)
                    },
                )
            }
        }
    }
}
