// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.apemay.gasolum.core.domain.RefuelEntry
import io.github.apemay.gasolum.data.refuel.RefuelRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext

class RefuelViewModel(
    private val repository: RefuelRepository,
) : ViewModel() {
    val entries: StateFlow<List<RefuelEntry>> = repository.entries.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    fun add(entry: RefuelEntry) {
        viewModelScope.launch { repository.add(entry) }
    }

    fun update(entry: RefuelEntry) {
        viewModelScope.launch { repository.update(entry) }
    }

    fun delete(entry: RefuelEntry) {
        viewModelScope.launch { repository.delete(entry) }
    }
}

fun refuelViewModelFactory(): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return RefuelViewModel(GlobalContext.get().get()) as T
    }
}
