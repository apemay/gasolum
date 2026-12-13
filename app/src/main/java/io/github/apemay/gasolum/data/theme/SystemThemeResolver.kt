// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.data.theme

import android.content.Context
import android.content.res.Configuration

/** Reads whether the system is currently in dark mode. */
class SystemThemeResolver(private val context: Context) {
    fun isSystemDark(): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
}
