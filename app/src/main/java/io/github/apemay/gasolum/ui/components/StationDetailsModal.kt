// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.components

import android.view.View
import android.view.Window
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberStandardBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

internal val StationDetailsPeekHeight = 220.dp
internal val StationDetailsBottomPadding = 14.dp
internal val LocalStationDetailsTopHeight = staticCompositionLocalOf<((Int) -> Unit)?> { null }

/**
 * Compact modal sheet for station details. The first section (identity, current
 * price, opening state and the main actions) is visible at the peek height;
 * dragging the sheet up reveals the remaining sections.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StationDetailsModal(
    onDismissRequest: () -> Unit,
    onPeekHeightChanged: ((Dp) -> Unit)? = null,
    content: @Composable (showDetails: Boolean) -> Unit,
) {
    val density = LocalDensity.current
    val navigationBarHeight = WindowInsets.navigationBars.getBottom(density)
    var topSectionHeightPx by remember { mutableStateOf(0) }
    val peekHeight = if (topSectionHeightPx > 0) {
        with(density) {
            (topSectionHeightPx + StationDetailsBottomPadding.toPx() + navigationBarHeight).toDp()
        }
    } else {
        StationDetailsPeekHeight
    }
    val reportTopHeight = remember {
        { height: Int -> topSectionHeightPx = height }
    }
    val currentOnPeekHeightChanged by rememberUpdatedState(onPeekHeightChanged)
    LaunchedEffect(peekHeight, topSectionHeightPx) {
        if (topSectionHeightPx > 0) currentOnPeekHeightChanged?.invoke(peekHeight)
    }
    val sheetState = rememberStandardBottomSheetState(
        initialValue = SheetValue.Hidden,
        skipHiddenState = false,
    )
    val scaffoldState = rememberBottomSheetScaffoldState(bottomSheetState = sheetState)
    val scope = rememberCoroutineScope()
    val currentOnDismissRequest by rememberUpdatedState(onDismissRequest)
    var hasOpened by remember { mutableStateOf(false) }
    var isClosing by remember { mutableStateOf(false) }

    LaunchedEffect(sheetState) {
        snapshotFlow {
            topSectionHeightPx > 0 && sheetState.hasPartiallyExpandedState
        }.first { it }
        sheetState.show()
        hasOpened = true
    }

    LaunchedEffect(sheetState.currentValue) {
        if (sheetState.currentValue == SheetValue.Hidden && hasOpened && !isClosing) {
            isClosing = true
            currentOnDismissRequest()
        }
    }

    fun dismiss() {
        if (isClosing) return
        isClosing = true
        scope.launch {
            sheetState.hide()
            currentOnDismissRequest()
        }
    }

    Dialog(
        onDismissRequest = ::dismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val view = LocalView.current
        SideEffect { view.findDialogWindow()?.setDimAmount(0f) }
        val expanded = sheetState.targetValue == SheetValue.Expanded
        BottomSheetScaffold(
            modifier = Modifier.fillMaxSize(),
            scaffoldState = scaffoldState,
            sheetPeekHeight = peekHeight,
            sheetDragHandle = null,
            sheetSwipeEnabled = true,
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            sheetContent = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .then(if (expanded) Modifier.statusBarsPadding() else Modifier),
                ) {
                    CompositionLocalProvider(
                        LocalStationDetailsTopHeight provides reportTopHeight,
                    ) {
                        content(expanded)
                    }
                }
            },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BottomSheetDefaults.ScrimColor)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = ::dismiss,
                    ),
            )
        }
    }
}

private fun View.findDialogWindow(): Window? {
    var current: View? = this
    while (current != null) {
        if (current is DialogWindowProvider) return current.window
        current = current.parent as? View
    }
    return null
}
