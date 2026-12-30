package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.FolderShortcutEntity
import com.example.data.model.FolderRole
import com.example.data.model.ModLoader
import com.example.ui.components.EmptyStateView
import com.example.ui.components.TagChip
import com.example.ui.theme.MojoThemeExtras

@Composable
fun FoldersScreen(
    shortcuts: List<FolderShortcutEntity>,
    readablePathProvider: (String) -> String,
    hasPermissionProvider: (String) -> Boolean,
    onAddFolder: () -> Unit,
    onSelectShortcut: (FolderShortcutEntity) -> Unit,
    onUpdateShortcut: (FolderShortcutEntity, String, FolderRole, String, ModLoader) -> Unit,
    onDeleteShortcut: (FolderShortcutEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    var editingShortcut by remember { mutableStateOf<FolderShortcutEntity?>(null) }
    var deletingShortcut by remember { mutableStateOf<FolderShortcutEntity?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
    ) {
        item(key = "folders_header") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Folders",
                        style = MaterialTheme.typography.headlineMedium,
                        color = cs.onSurface,
                    )
                    Text(
                        text = "Save MojoLauncher & custom install destinations",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
                Button(
                    onClick = onAddFolder,
                    colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("add_folder_btn"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pick Folder")
                }
            }
        }

        // MojoLauncher path guide card
        item(key = "mojo_guide_card") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cs.surfaceContainer,
                border = BorderStroke(1.dp, MojoThemeExtras.colors.borderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MojoThemeExtras.colors.shaderAccent,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Where MojoLauncher Stores Mods",
                            style = MaterialTheme.typography.titleSmall,
                            color = cs.onSurface,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(cs.background)
                            .padding(10.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Android/data/git.artdeell.mjlaunch/files/.minecraft",
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.primary,
                            )
                            Text(
                                text = "Legacy: Android/data/git.artdeell.mojo/files/.minecraft",
                                style = MaterialTheme.typography.labelSmall,
                                color = MojoThemeExtras.colors.textTertiary,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Tip: Launch your profile once in MojoLauncher to generate .minecraft, or pick any custom accessible folder. On Android 13+, the system picker may restrict Android/data unless your file provider allows it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }

        if (shortcuts.isEmpty()) {
            item(key = "empty_folders") {
                EmptyStateView(
                    title = "No folder shortcuts yet",
                    subtitle = "Add your MojoLauncher .minecraft directory, a specific mods/ folder, or a custom staging folder.",
                    showFolderIllustration = true,
                    actionLabel = "Select First Folder",
                    onAction = onAddFolder,
                )
            }
        } else {
            items(shortcuts, key = { it.id }) { shortcut ->
                val readablePath = readablePathProvider(shortcut.treeUri)
                val hasPerm = hasPermissionProvider(shortcut.treeUri)
                FolderShortcutCard(
                    shortcut = shortcut,
                    readablePath = readablePath,
                    hasPermission = hasPerm,
                    onSelect = { onSelectShortcut(shortcut) },
                    onEdit = { editingShortcut = shortcut },
                    onDelete = { deletingShortcut = shortcut },
                )
            }
        }
    }

    editingShortcut?.let { shortcut ->
        EditShortcutSheet(
            shortcut = shortcut,
            onSave = { label, role, mcVer, loader ->
                onUpdateShortcut(shortcut, label, role, mcVer, loader)
                editingShortcut = null
            },
            onDismiss = { editingShortcut = null },
        )
    }

    deletingShortcut?.let { shortcut ->
        AlertDialog(
            onDismissRequest = { deletingShortcut = null },
            containerColor = cs.surfaceContainerHigh,
            title = { Text("Remove shortcut?", color = cs.onSurface) },
            text = {
                Text(
                    "Removing '${shortcut.label}' only forgets the shortcut inside MojoDrop. Your actual Minecraft files will stay untouched.",
                    color = cs.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteShortcut(shortcut)
                        deletingShortcut = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.error, contentColor = cs.onError),
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingShortcut = null }) {
                    Text("Cancel", color = cs.onSurfaceVariant)
                }
            },
        )
    }
}

@Composable
private fun FolderShortcutCard(
    shortcut: FolderShortcutEntity,
    readablePath: String,
    hasPermission: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val role = FolderRole.fromName(shortcut.role)
    val loader = ModLoader.fromApi(shortcut.preferredLoader)

    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(16.dp),
        color = if (shortcut.isActive) cs.primaryContainer.copy(alpha = 0.28f) else cs.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (shortcut.isActive) cs.primary else MojoThemeExtras.colors.borderSubtle,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("folder_card_${shortcut.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (shortcut.isActive) cs.primaryContainer else cs.surfaceContainerHighest),
                ) {
                    Icon(
                        imageVector = if (shortcut.isActive) Icons.Rounded.FolderOpen else Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = if (shortcut.isActive) cs.primary else cs.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = shortcut.label,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (shortcut.isActive) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Active folder",
                                tint = cs.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Text(
                        text = readablePath,
                        style = MaterialTheme.typography.labelSmall,
                        color = MojoThemeExtras.colors.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit ${shortcut.label}", tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove ${shortcut.label}", tint = cs.error, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                TagChip(text = role.label, containerColor = cs.surfaceContainerHighest, contentColor = cs.onSurface)
                TagChip(text = "${loader.label} ${shortcut.preferredMcVersion}", containerColor = cs.primaryContainer.copy(alpha = 0.55f), contentColor = cs.primary)
                if (!hasPermission) {
                    TagChip(
                        text = "Access Expired",
                        containerColor = cs.errorContainer,
                        contentColor = cs.error,
                        monospace = false,
                        icon = Icons.Rounded.WarningAmber,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditShortcutSheet(
    shortcut: FolderShortcutEntity,
    onSave: (String, FolderRole, String, ModLoader) -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var label by remember { mutableStateOf(shortcut.label) }
    var role by remember { mutableStateOf(FolderRole.fromName(shortcut.role)) }
    var mcVersion by remember { mutableStateOf(shortcut.preferredMcVersion) }
    var loader by remember { mutableStateOf(ModLoader.fromApi(shortcut.preferredLoader)) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = cs.surfaceContainer,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(text = "Edit Folder Shortcut", style = MaterialTheme.typography.headlineSmall, color = cs.onSurface)

            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text("Shortcut Name") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = cs.primary,
                    unfocusedBorderColor = MojoThemeExtras.colors.borderSubtle,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = mcVersion,
                onValueChange = { mcVersion = it },
                label = { Text("Default Minecraft Version (e.g. 1.21.4)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = cs.primary,
                    unfocusedBorderColor = MojoThemeExtras.colors.borderSubtle,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Text(text = "Default Loader", style = MaterialTheme.typography.titleSmall, color = cs.onSurfaceVariant)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                listOf(ModLoader.FABRIC, ModLoader.FORGE, ModLoader.NEOFORGE, ModLoader.QUILT).forEach { opt ->
                    val selected = loader == opt
                    Surface(
                        onClick = { loader = opt },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) cs.primaryContainer else cs.surfaceContainerHigh,
                        border = BorderStroke(1.dp, if (selected) cs.primary else MojoThemeExtras.colors.borderSubtle),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                            Text(opt.label, style = MaterialTheme.typography.labelLarge, color = if (selected) cs.primary else cs.onSurfaceVariant)
                        }
                    }
                }
            }

            Text(text = "Folder Role", style = MaterialTheme.typography.titleSmall, color = cs.onSurfaceVariant)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FolderRole.entries.forEach { opt ->
                    val selected = role == opt
                    Surface(
                        onClick = { role = opt },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) cs.primaryContainer.copy(alpha = 0.55f) else cs.surfaceContainerHigh,
                        border = BorderStroke(1.dp, if (selected) cs.primary else MojoThemeExtras.colors.borderSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(opt.label, style = MaterialTheme.typography.titleSmall, color = if (selected) cs.primary else cs.onSurface)
                            Text(opt.description, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = { onSave(label, role, mcVersion, loader) },
                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp),
            ) {
                Text("Save Changes", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}
