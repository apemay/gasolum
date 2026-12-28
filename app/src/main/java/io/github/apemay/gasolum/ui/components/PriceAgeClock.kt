// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.delay

/** Shared clock for relative price-age labels, updated at a low frequency. */
internal val LocalNowMillis = staticCompositionLocalOf<State<Long>> {
    mutableLongStateOf(System.currentTimeMillis())
}

@Composable
internal fun ProvidePriceAgeClock(content: @Composable () -> Unit) {
    val now = remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            now.longValue = System.currentTimeMillis()
        }
    }
    CompositionLocalProvider(LocalNowMillis provides now, content = content)
}
