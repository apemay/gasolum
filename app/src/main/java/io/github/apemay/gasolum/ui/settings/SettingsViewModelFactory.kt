// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import org.koin.core.context.GlobalContext

/** Shared factory so Settings and Fuels screens talk to the same ViewModel. */
internal fun settingsViewModelFactory(): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val koin = GlobalContext.get()
        return SettingsViewModel(koin.get(), koin.get(), koin.get(), koin.get(), koin.get(), koin.get(), koin.get(), koin.get(), koin.get(), koin.get(), koin.get(), koin.get(), koin.get(), koin.get()) as T
    }
}
