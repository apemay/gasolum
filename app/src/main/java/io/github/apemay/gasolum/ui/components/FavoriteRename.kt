// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.apemay.gasolum.R

enum class FavoriteKind { Station, Location, Route }

data class FavoriteRenameTarget(
    val kind: FavoriteKind,
    val id: String,
    val officialName: String,
    val currentName: String,
)

@Composable
fun FavoriteRenameDialog(
    target: FavoriteRenameTarget?,
    onDismiss: () -> Unit,
    onSave: (FavoriteRenameTarget, String) -> Unit,
) {
    if (target == null) return
    var text by remember(target) { mutableStateOf(target.currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.profile_rename_title)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.profile_rename_official, target.officialName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(stringResource(R.string.profile_rename_label)) },
                    singleLine = true,
                    supportingText = {
                        Text(stringResource(R.string.profile_rename_helper))
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(target, text) }) {
                Text(stringResource(R.string.profile_rename_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.profile_rename_cancel))
            }
        },
    )
}
