// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.core.domain.FavoriteLocation
import io.github.apemay.gasolum.core.domain.FavoriteRoute
import io.github.apemay.gasolum.core.domain.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext

/**
 * One place for removing favourites with confirmation and undo. It is used by
 * the station/map screens and by the profile favourites list, so the snackbar
 * and custom-name confirmation behave the same everywhere.
 */
class FavoriteRemovalController(
    private val repository: SettingsRepository,
    private val snackbarHostState: SnackbarHostState,
    private val scope: CoroutineScope,
    private val removedMessage: String,
    private val undoMessage: String,
) {
    var pendingRemoval: (() -> Unit)? by mutableStateOf(null)
        private set

    fun cancelPending() {
        pendingRemoval = null
    }

    fun confirmPending() {
        val remove = pendingRemoval ?: return
        pendingRemoval = null
        remove()
    }

    fun removeFavoriteStation(key: String) {
        scope.launch {
            val settings = repository.current()
            if (key !in settings.favoriteStations) return@launch
            val customName = settings.favoriteStationNames[key]
            requestRemoval(
                customName = customName,
                remove = {
                    repository.update { current ->
                        current.copy(
                            favoriteStations = current.favoriteStations - key,
                            favoriteStationNames = current.favoriteStationNames - key,
                        )
                    }
                },
                undo = {
                    repository.update { current ->
                        current.copy(
                            favoriteStations = current.favoriteStations + key,
                            favoriteStationNames = if (!customName.isNullOrBlank()) {
                                current.favoriteStationNames + (key to customName)
                            } else {
                                current.favoriteStationNames
                            },
                        )
                    }
                },
            )
        }
    }

    fun removeFavoriteLocation(id: String) {
        scope.launch {
            val settings = repository.current()
            val location = settings.favoriteLocations.firstOrNull { it.id == id } ?: return@launch
            requestRemoval(
                customName = location.customName,
                remove = {
                    repository.update { current ->
                        current.copy(
                            favoriteLocations = current.favoriteLocations.filterNot { it.id == id },
                        )
                    }
                },
                undo = {
                    repository.update { current ->
                        if (current.favoriteLocations.any { it.id == location.id }) current
                        else current.copy(favoriteLocations = current.favoriteLocations + location)
                    }
                },
            )
        }
    }

    fun renameFavorite(target: FavoriteRenameTarget, name: String) {
        scope.launch {
            val cleaned = name.trim().takeIf { it.isNotEmpty() }
            repository.update { current ->
                when (target.kind) {
                    FavoriteKind.Station -> current.copy(
                        favoriteStationNames = if (cleaned == null) {
                            current.favoriteStationNames - target.id
                        } else {
                            current.favoriteStationNames + (target.id to cleaned)
                        },
                    )
                    FavoriteKind.Location -> current.copy(
                        favoriteLocations = current.favoriteLocations.map { location ->
                            if (location.id == target.id) location.copy(customName = cleaned) else location
                        },
                    )
                    FavoriteKind.Route -> current.copy(
                        favoriteRoutes = current.favoriteRoutes.map { route ->
                            if (route.id == target.id) route.copy(customName = cleaned) else route
                        },
                    )
                }
            }
        }
    }

    fun removeFavoriteRoute(id: String) {
        scope.launch {
            val settings = repository.current()
            val route = settings.favoriteRoutes.firstOrNull { it.id == id } ?: return@launch
            requestRemoval(
                customName = route.customName,
                remove = {
                    repository.update { current ->
                        current.copy(
                            favoriteRoutes = current.favoriteRoutes.filterNot { it.id == id },
                        )
                    }
                },
                undo = {
                    repository.update { current ->
                        if (current.favoriteRoutes.any { it.id == route.id }) current
                        else current.copy(favoriteRoutes = current.favoriteRoutes + route)
                    }
                },
            )
        }
    }

    private fun requestRemoval(
        customName: String?,
        remove: suspend () -> Unit,
        undo: suspend () -> Unit,
    ) {
        val execute: () -> Unit = {
            scope.launch {
                remove()
                val result = snackbarHostState.showSnackbar(
                    message = removedMessage,
                    actionLabel = undoMessage,
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) {
                    undo()
                }
            }
        }
        if (!customName.isNullOrBlank()) {
            pendingRemoval = execute
        } else {
            execute()
        }
    }
}

@Composable
fun rememberFavoriteRemovalController(
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope,
): FavoriteRemovalController {
    val repository: SettingsRepository = remember { GlobalContext.get().get() }
    val removedMessage = stringResource(R.string.profile_removed_favorite)
    val undoMessage = stringResource(R.string.profile_undo)
    return remember(repository, snackbarHostState, scope, removedMessage, undoMessage) {
        FavoriteRemovalController(
            repository = repository,
            snackbarHostState = snackbarHostState,
            scope = scope,
            removedMessage = removedMessage,
            undoMessage = undoMessage,
        )
    }
}

@Composable
fun FavoriteRemovalDialog(controller: FavoriteRemovalController) {
    if (controller.pendingRemoval != null) {
        AlertDialog(
            onDismissRequest = controller::cancelPending,
            title = {
                Text(
                    text = stringResource(R.string.profile_remove_title),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            text = { Text(stringResource(R.string.profile_remove_confirmation)) },
            confirmButton = {
                TextButton(onClick = controller::confirmPending) {
                    Text(stringResource(R.string.profile_remove_action))
                }
            },
            dismissButton = {
                TextButton(onClick = controller::cancelPending) {
                    Text(stringResource(R.string.route_cancel_pick))
                }
            },
        )
    }
}
