// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import io.github.apemay.gasolum.core.domain.AppSettings
import io.github.apemay.gasolum.core.domain.SettingsRepository
import io.github.apemay.gasolum.ui.AppRoot
import io.github.apemay.gasolum.ui.components.ProvidePriceAgeClock
import io.github.apemay.gasolum.ui.theme.GasolumTheme
import org.koin.core.context.GlobalContext

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val settingsRepository: SettingsRepository = GlobalContext.get().get()
        setContent {
            val settings by settingsRepository.settings.collectAsState(initial = AppSettings())
            GasolumTheme(
                    themeMode = settings.themeMode,
                    dynamicColor = settings.useDynamicColor,
                ) {
                ProvidePriceAgeClock {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        AppRoot()
                    }
                }
            }
        }
    }
}
