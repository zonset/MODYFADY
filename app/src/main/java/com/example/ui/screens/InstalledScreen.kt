package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.data.local.FolderShortcutEntity
import com.example.data.local.InstalledEntryEntity
import com.example.data.model.ProjectType
import com.example.ui.components.ActiveFolderPill
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ProjectIconBox
import com.example.ui.components.TagChip
import com.example.ui.state.InstalledFilter
import com.example.ui.state.InstalledItemUi
import com.example.ui.state.InstalledUiState
import com.example.ui.theme.MojoThemeExtras

@Composable
fun InstalledScreen(
    uiState: InstalledUiState,
    activeShortcut: FolderShortcutEntity?,
    items: List<InstalledItemUi>,
    totalUpdatesCount: Int,
    onOpenFolderSwitcher: () -> Unit,
    onPickFolder: () -> Unit,
    onFilterChange: (InstalledFilter) -> Unit,
    onRescan: () -> Unit,
    onCheckUpdates: () -> Unit,
    onToggleEnabled: (InstalledEntryEntity) -> Unit,
    onDeleteEntry: (InstalledEntryEntity) -> Unit,
    onUpdateSingle: (InstalledItemUi) -> Unit,
    onUpdateAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    var pendingDelete by remember { mutableStateOf<InstalledEntryEntity?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
    ) {
        item(key = "installed_header") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Installed",
                        style = MaterialTheme.typography.headlineMedium,
                        color = cs.onSurface,
                    )
                    Text(
                        text = if (activeShortcut != null) {
                            "${items.size} file${if (items.size == 1) "" else "s"} · Last scanned ${Formatters.relativeTime(activeShortcut.lastScannedAt)}"
                        } else {
                            "Manage mods, resource packs & shaders"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
                if (activeShortcut != null) {
                    IconButton(
                        onClick = onRescan,
                        enabled = !uiState.isScanning,
                        modifier = Modifier.testTag("installed_rescan_btn"),
                    ) {
                        if (uiState.isScanning) {
                            CircularProgressIndicator(
                                color = cs.primary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Rescan folder",
                                tint = cs.onSurface,
                            )
                        }
                    }
                }
            }
        }

        item(key = "folder_pill") {
            ActiveFolderPill(
                activeShortcut = activeShortcut,
                onClick = onOpenFolderSwitcher,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (activeShortcut == null) {
            item(key = "no_folder") {
                EmptyStateView(
                    title = "Link a MojoLauncher Folder",
                    subtitle = "Select your .minecraft folder (or mods/ folder) so MojoDrop can scan, toggle, delete, and update your installed files.",
                    showFolderIllustration = true,
                    actionLabel = "Pick Folder",
                    onAction = onPickFolder,
                )
            }
        } else {
            // Actions & filter chips
            item(key = "actions_row") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Button(
                        onClick = onCheckUpdates,
                        enabled = !uiState.isCheckingUpdates && !uiState.isScanning,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = cs.primaryContainer,
                            contentColor = cs.primary,
                        ),
                        border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("check_updates_btn"),
                    ) {
                        if (uiState.isCheckingUpdates) {
                            CircularProgressIndicator(
                                color = cs.primary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Checking Modrinth…")
                        } else {
                            Icon(Icons.Rounded.Update, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Check Updates")
                        }
                    }
                }
            }

            // Update all banner
            item(key = "updates_banner") {
                AnimatedVisibility(visible = totalUpdatesCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MojoThemeExtras.colors.updateContainer,
                        border = BorderStroke(1.dp, MojoThemeExtras.colors.updateAccent.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp),
                        ) {
                            Icon(
                                Icons.Rounded.SystemUpdateAlt,
                                contentDescription = null,
                                tint = MojoThemeExtras.colors.updateAccent,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$totalUpdatesCount update${if (totalUpdatesCount == 1) "" else "s"} ready",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = cs.onSurface,
                                )
                                Text(
                                    text = "Verified against MC ${activeShortcut.preferredMcVersion}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                            Button(
                                onClick = onUpdateAll,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MojoThemeExtras.colors.updateAccent,
                                    contentColor = cs.onTertiary,
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("update_all_btn"),
                            ) {
                                Text("Update All", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                            }
                        }
                    }
                }
            }

            // Filter tabs
            item(key = "filter_tabs") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    InstalledFilter.entries.forEach { filter ->
                        val selected = uiState.filter == filter
                        Surface(
                            onClick = { onFilterChange(filter) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) cs.primaryContainer else cs.surfaceContainer,
                            border = BorderStroke(
                                1.dp,
                                if (selected) cs.primary else MojoThemeExtras.colors.borderSubtle,
                            ),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) cs.primary else cs.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            if (items.isEmpty()) {
                item(key = "empty_installed") {
                    EmptyStateView(
                        title = "No files found here",
                        subtitle = "Install mods, resource packs, or shaders from Explore—or tap refresh if you copied files into MojoLauncher manually.",
                        icon = Icons.Rounded.Inventory2,
                        actionLabel = "Rescan Folder",
                        onAction = onRescan,
                    )
                }
            } else {
                items(items, key = { it.entry.id }) { itemUi ->
                    InstalledItemCard(
                        item = itemUi,
                        onToggle = { onToggleEnabled(itemUi.entry) },
                        onDelete = { pendingDelete = itemUi.entry },
                        onUpdate = { onUpdateSingle(itemUi) },
                    )
                }
            }
        }
    }

    pendingDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = cs.surfaceContainerHigh,
            title = { Text("Delete file?", color = cs.onSurface) },
            text = {
                Text(
                    "This will permanently remove '${entry.fileName}' from ${activeShortcut?.label ?: "your folder"}.",
                    color = cs.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteEntry(entry)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.error, contentColor = cs.onError),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel", color = cs.onSurfaceVariant)
                }
            },
        )
    }
}

@Composable
private fun InstalledItemCard(
    item: InstalledItemUi,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onUpdate: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val entry = item.entry
    val type = ProjectType.fromApi(entry.projectType)
    val dimAlpha = if (entry.enabled) 1f else 0.58f

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (item.availableUpdate != null) MojoThemeExtras.colors.updateAccent.copy(alpha = 0.55f)
            else MojoThemeExtras.colors.borderSubtle,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                ProjectIconBox(
                    iconUrl = entry.iconUrl,
                    projectType = type,
                    contentDescription = entry.title ?: entry.fileName,
                    size = 46.dp,
                    modifier = Modifier.alpha(dimAlpha),
                )
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .alpha(dimAlpha),
                ) {
                    Text(
                        text = entry.title ?: entry.fileName,
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = entry.fileName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MojoThemeExtras.colors.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TagChip(text = "${entry.subfolder}/")
                        entry.versionNumber?.let { ver ->
                            TagChip(
                                text = ver,
                                containerColor = cs.primaryContainer.copy(alpha = 0.55f),
                                contentColor = cs.primary,
                            )
                        }
                        if (entry.sizeBytes > 0) {
                            TagChip(text = Formatters.formatBytes(entry.sizeBytes))
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Switch(
                        checked = entry.enabled,
                        onCheckedChange = { onToggle() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = cs.onPrimary,
                            checkedTrackColor = cs.primary,
                        ),
                    )
                    Text(
                        text = if (entry.enabled) "Enabled" else "Disabled",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (entry.enabled) cs.primary else MojoThemeExtras.colors.textTertiary,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (item.availableUpdate != null) {
                        Button(
                            onClick = onUpdate,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MojoThemeExtras.colors.updateAccent,
                                contentColor = cs.onTertiary,
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Rounded.SystemUpdateAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = item.availableUpdate.versionNumber,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                            )
                        }
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete ${entry.fileName}",
                            tint = cs.error,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}
