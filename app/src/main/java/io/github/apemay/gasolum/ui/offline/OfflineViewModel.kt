// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.offline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.apemay.gasolum.core.domain.InstalledRegion
import io.github.apemay.gasolum.core.domain.OfflineRegion
import io.github.apemay.gasolum.core.domain.OfflineRegionCatalog
import io.github.apemay.gasolum.core.domain.OfflineRegionStore
import io.github.apemay.gasolum.data.osm.OsmRegionInstaller
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OfflineUiState(
    val regions: List<OfflineRegion> = OfflineRegionCatalog.regions,
    val installed: List<InstalledRegion> = emptyList(),
    val installingRegionId: String? = null,
    val progress: Int = 0,
    val downloadedBytes: Long = 0,
    val totalBytes: Long = 0,
    val errorMessage: String? = null,
)

class OfflineViewModel(
    private val installer: OsmRegionInstaller,
    private val store: OfflineRegionStore,
) : ViewModel() {

    private val _state = MutableStateFlow(OfflineUiState())
    val state: StateFlow<OfflineUiState> = _state.asStateFlow()

    private var installJob: Job? = null

    init {
        refreshInstalled()
    }

    fun install(region: OfflineRegion) {
        if (_state.value.installingRegionId != null) return
        _state.update {
            it.copy(
                installingRegionId = region.id,
                progress = 0,
                downloadedBytes = 0,
                totalBytes = 0,
                errorMessage = null,
            )
        }
        installJob = viewModelScope.launch {
            val result = installer.install(
                region = region,
                onProgress = { percent -> _state.update { it.copy(progress = percent) } },
                onBytes = { downloaded, total ->
                    _state.update { it.copy(downloadedBytes = downloaded, totalBytes = total) }
                },
            )
            result.fold(
                onSuccess = {
                    _state.update { it.copy(installingRegionId = null, progress = 0) }
                    refreshInstalled()
                },
                onFailure = { error ->
                    _state.update {
                        it.copy(
                            installingRegionId = null,
                            progress = 0,
                            errorMessage = error.message ?: error::class.java.simpleName,
                        )
                    }
                },
            )
        }
    }

    fun cancel() {
        installJob?.cancel()
        installJob = null
        _state.update { it.copy(installingRegionId = null, progress = 0, errorMessage = "cancelled") }
    }

    fun delete(region: InstalledRegion) {
        viewModelScope.launch {
            runCatching { installer.remove(region.regionId) }
            refreshInstalled()
        }
    }

    fun deleteAll() {
        viewModelScope.launch {
            _state.value.installed.forEach { runCatching { installer.remove(it.regionId) } }
            refreshInstalled()
        }
    }

    fun dismissError() {
        _state.update { it.copy(errorMessage = null) }
    }

    private fun refreshInstalled() {
        viewModelScope.launch {
            _state.update { it.copy(installed = store.installed()) }
        }
    }
}
