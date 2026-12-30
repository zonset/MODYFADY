package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.SafFolderManager
import com.example.data.local.FolderShortcutEntity
import com.example.data.model.FolderRole
import com.example.data.model.ModLoader
import com.example.data.model.ProjectType
import com.example.ui.theme.MojoThemeExtras

class OpenMojoDocumentTree : ActivityResultContracts.OpenDocumentTree() {
    override fun createIntent(context: Context, input: Uri?): Intent {
        val intent = super.createIntent(context, input ?: SafFolderManager.MOJO_DEFAULT_INITIAL_URI)
        intent.addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                Intent.FLAG_GRANT_PREFIX_URI_PERMISSION,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            (input ?: SafFolderManager.MOJO_DEFAULT_INITIAL_URI)?.let {
                intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, it)
            }
        }
        return intent
    }
}

fun projectTypeIcon(type: ProjectType): ImageVector = when (type) {
    ProjectType.MOD -> Icons.Rounded.Extension
    ProjectType.MODPACK -> Icons.Rounded.Inventory2
    ProjectType.RESOURCEPACK -> Icons.Rounded.Palette
    ProjectType.SHADER -> Icons.Rounded.WbSunny
}

@Composable
fun projectTypeTint(type: ProjectType): Pair<Color, Color> {
    val cs = MaterialTheme.colorScheme
    val extras = MojoThemeExtras.colors
    return when (type) {
        ProjectType.MOD -> cs.primary to cs.primaryContainer
        ProjectType.MODPACK -> extras.modpackAccent to extras.modpackContainer
        ProjectType.RESOURCEPACK -> extras.updateAccent to extras.updateContainer
        ProjectType.SHADER -> extras.shaderAccent to extras.shaderContainer
    }
}

@Composable
fun ProjectIconBox(
    iconUrl: String?,
    projectType: ProjectType,
    contentDescription: String,
    size: Dp = 54.dp,
    modifier: Modifier = Modifier,
) {
    val (tint, bg) = projectTypeTint(projectType)
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(bg)
            .border(1.dp, MojoThemeExtras.colors.borderSubtle, shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = projectTypeIcon(projectType),
            contentDescription = null,
            tint = tint.copy(alpha = 0.7f),
            modifier = Modifier.size(size * 0.48f),
        )
        if (!iconUrl.isNullOrBlank()) {
            AsyncImage(
                model = iconUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(shape),
            )
        }
    }
}

@Composable
fun TagChip(
    text: String,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    monospace: Boolean = true,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(0.5.dp, MojoThemeExtras.colors.borderSubtle.copy(alpha = 0.7f)),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(12.dp),
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = text,
                style = if (monospace) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodySmall,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun ActiveFolderPill(
    activeShortcut: FolderShortcutEntity?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val isLinked = activeShortcut != null
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (isLinked) cs.surfaceContainerHigh.copy(alpha = 0.92f) else cs.primaryContainer.copy(alpha = 0.92f),
        border = BorderStroke(
            1.dp,
            if (isLinked) MojoThemeExtras.colors.borderStrong else cs.primary.copy(alpha = 0.65f),
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag("active_folder_pill"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isLinked) cs.primaryContainer else cs.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isLinked) Icons.Rounded.FolderOpen else Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = if (isLinked) cs.primary else cs.onPrimary,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = activeShortcut?.label ?: "Link MojoLauncher Folder",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isLinked) cs.onSurface else cs.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (activeShortcut != null) {
                        val role = FolderRole.fromName(activeShortcut.role).label
                        val loader = ModLoader.fromApi(activeShortcut.preferredLoader).label
                        "$role · $loader ${activeShortcut.preferredMcVersion}"
                    } else {
                        "Tap to pick .minecraft or any folder"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isLinked) cs.onSurfaceVariant else cs.primary.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.UnfoldMore,
                contentDescription = "Switch folder",
                tint = if (isLinked) cs.onSurfaceVariant else cs.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderSwitcherSheet(
    shortcuts: List<FolderShortcutEntity>,
    activeId: Long?,
    onSelect: (FolderShortcutEntity) -> Unit,
    onAddNewFolder: () -> Unit,
    onManageFolders: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val cs = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = cs.surfaceContainer,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MojoThemeExtras.colors.borderStrong),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
        ) {
            Text(
                text = "Target Install Folder",
                style = MaterialTheme.typography.headlineSmall,
                color = cs.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Choose where mods, modpacks, resource packs & shaders drop.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))

            if (shortcuts.isEmpty()) {
                EmptyStateView(
                    title = "No folders linked yet",
                    subtitle = "Pick your MojoLauncher .minecraft folder or any custom folder on your device.",
                    showFolderIllustration = true,
                    actionLabel = "Pick Folder",
                    onAction = {
                        onDismiss()
                        onAddNewFolder()
                    },
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 320.dp),
                ) {
                    items(shortcuts, key = { it.id }) { shortcut ->
                        val isActive = shortcut.id == activeId
                        Surface(
                            onClick = {
                                onSelect(shortcut)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isActive) cs.primaryContainer.copy(alpha = 0.55f) else cs.surfaceContainerHigh,
                            border = BorderStroke(
                                1.dp,
                                if (isActive) cs.primary else MojoThemeExtras.colors.borderSubtle,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(14.dp),
                            ) {
                                Icon(
                                    imageVector = if (isActive) Icons.Rounded.CheckCircle else Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = if (isActive) cs.primary else cs.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = shortcut.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = cs.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${FolderRole.fromName(shortcut.role).label} · ${ModLoader.fromApi(shortcut.preferredLoader).label} ${shortcut.preferredMcVersion}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Button(
                        onClick = {
                            onDismiss()
                            onAddNewFolder()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("sheet_add_folder_btn"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pick Folder")
                    }
                    Surface(
                        onClick = {
                            onDismiss()
                            onManageFolders()
                        },
                        shape = CircleShape,
                        color = cs.surfaceContainerHighest,
                        border = BorderStroke(1.dp, MojoThemeExtras.colors.borderSubtle),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 18.dp),
                        ) {
                            Text("Manage", style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ShimmerProjectCard(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val shift by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer_shift",
    )
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest
    val brush = Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(shift, 0f),
        end = Offset(shift + 300f, 120f),
    )
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MojoThemeExtras.colors.borderSubtle),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(brush),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .height(16.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(brush),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(brush),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.45f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(brush),
                )
            }
        }
    }
}

@Composable
fun EmptyStateView(
    title: String,
    subtitle: String,
    icon: ImageVector = Icons.Rounded.FolderOpen,
    showFolderIllustration: Boolean = false,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 28.dp),
    ) {
        if (showFolderIllustration) {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_empty_folder)
            } else null
            AsyncImage(
                model = R.drawable.img_empty_folder,
                contentDescription = "Folder illustration",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(136.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, MojoThemeExtras.colors.borderSubtle, RoundedCornerShape(24.dp)),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(cs.primaryContainer.copy(alpha = 0.45f))
                    .border(1.dp, cs.primary.copy(alpha = 0.35f), RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = cs.primary,
                    modifier = Modifier.size(30.dp),
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = cs.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("empty_state_action_btn"),
            ) {
                Text(actionLabel)
            }
        }
    }
}
