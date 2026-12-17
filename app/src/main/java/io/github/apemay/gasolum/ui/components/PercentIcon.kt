// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Lightweight percent icon matching the app's Material outline style. */
val PercentIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Percent",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        fun addStroke(path: String) {
            addPath(
                pathData = PathParser().parsePathString(path).toNodes(),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
            )
        }
        addStroke(
            "M7.5 5.3C8.715 5.3 9.7 6.285 9.7 7.5C9.7 8.715 8.715 9.7 7.5 9.7" +
                "C6.285 9.7 5.3 8.715 5.3 7.5C5.3 6.285 6.285 5.3 7.5 5.3Z",
        )
        addStroke(
            "M16.5 14.3C17.715 14.3 18.7 15.285 18.7 16.5C18.7 17.715 17.715 18.7 16.5 18.7" +
                "C15.285 18.7 14.3 17.715 14.3 16.5C14.3 15.285 15.285 14.3 16.5 14.3Z",
        )
        addStroke("M19 5L5 19")
    }.build()
}
