package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.Formatters
import com.example.data.local.FolderShortcutEntity
import com.example.data.model.ModrinthVersion
import com.example.data.model.ProjectType
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ProjectIconBox
import com.example.ui.components.TagChip
import com.example.ui.components.projectTypeTint
import com.example.ui.state.DetailUiState
import com.example.ui.theme.MojoThemeExtras

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectDetailScreen(
    uiState: DetailUiState,
    activeShortcut: FolderShortcutEntity?,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onSelectVersion: (ModrinthVersion) -> Unit,
    onToggleShowAllVersions: () -> Unit,
    onInstall: () -> Unit,
    onSwitchFolder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    var showVersionPicker by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(cs.background),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar
            Surface(
                color = cs.surfaceContainer,
                border = BorderStroke(0.5.dp, MojoThemeExtras.colors.borderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                        .heightIn(min = 56.dp),
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_btn")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = cs.onSurface,
                        )
                    }
                    Text(
                        text = uiState.project?.title ?: "Project Details",
                        style = MaterialTheme.typography.titleLarge,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    uiState.project?.let { project ->
                        IconButton(
                            onClick = {
                                val url = "https://modrinth.com/${project.projectType}/${project.slug}"
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "Open on Modrinth",
                                tint = cs.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            when {
                uiState.isLoading -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                    ) {
                        CircularProgressIndicator(color = cs.primary)
                    }
                }
                uiState.errorMessage != null || uiState.project == null -> {
                    EmptyStateView(
                        title = "Couldn't load details",
                        subtitle = uiState.errorMessage ?: "Please check your connection and try again.",
                        icon = Icons.Rounded.CloudOff,
                        actionLabel = "Retry",
                        onAction = onRetry,
                        modifier = Modifier.weight(1f),
                    )
                }
                else -> {
                    val project = uiState.project
                    val type = ProjectType.fromApi(project.projectType)
                    val (accent, accentBg) = projectTypeTint(type)

                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 110.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(max = 840.dp)
                            .align(Alignment.CenterHorizontally),
                    ) {
                        // Header card
                        item {
                            Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
                                ProjectIconBox(
                                    iconUrl = project.iconUrl,
                                    projectType = type,
                                    contentDescription = "${project.title} icon",
                                    size = 76.dp,
                                )
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        TagChip(
                                            text = type.label.removeSuffix("s"),
                                            containerColor = accentBg,
                                            contentColor = accent,
                                            monospace = false,
                                        )
                                        if (uiState.isAlreadyInstalled) {
                                            TagChip(
                                                text = "Installed",
                                                containerColor = cs.primaryContainer,
                                                contentColor = cs.primary,
                                                monospace = false,
                                                icon = Icons.Rounded.Check,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = project.title,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = cs.onSurface,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = project.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = cs.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        // Compact stats strip
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = cs.surfaceContainer,
                                border = BorderStroke(1.dp, MojoThemeExtras.colors.borderSubtle),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                                ) {
                                    StatCell(Icons.Rounded.Download, Formatters.formatCount(project.downloads), "Downloads", cs.primary)
                                    StatCell(Icons.Rounded.Favorite, Formatters.formatCount(project.followers), "Follows", MojoThemeExtras.colors.shaderAccent)
                                    StatCell(Icons.Rounded.Layers, project.license?.id ?: "Custom", "License", cs.onSurface)
                                }
                            }
                        }

                        // Gallery carousel
                        if (project.gallery.isNotEmpty()) {
                            item {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    items(project.gallery.take(8), key = { it.url }) { shot ->
                                        AsyncImage(
                                            model = shot.url,
                                            contentDescription = shot.title ?: "Project screenshot",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .width(260.dp)
                                                .aspectRatio(16f / 9f)
                                                .clip(RoundedCornerShape(14.dp))
                                                .border(1.dp, MojoThemeExtras.colors.borderSubtle, RoundedCornerShape(14.dp)),
                                        )
                                    }
                                }
                            }
                        }

                        // Version Picker Card
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = cs.surfaceContainer,
                                border = BorderStroke(1.dp, MojoThemeExtras.colors.borderSubtle),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = "Version to Install",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = cs.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = "All versions",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onSurfaceVariant,
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Switch(
                                            checked = uiState.showAllVersions,
                                            onCheckedChange = { onToggleShowAllVersions() },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = cs.onPrimary,
                                                checkedTrackColor = cs.primary,
                                            ),
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    val selected = uiState.selectedVersion
                                    Surface(
                                        onClick = { showVersionPicker = true },
                                        shape = RoundedCornerShape(12.dp),
                                        color = cs.surfaceContainerHigh,
                                        border = BorderStroke(1.dp, MojoThemeExtras.colors.borderStrong),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 52.dp)
                                            .testTag("version_picker_btn"),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = selected?.versionNumber ?: "No version available",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = cs.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (selected != null) {
                                                    val file = selected.primaryFile()
                                                    val meta = buildString {
                                                        append(selected.loaders.joinToString("/") { it.replaceFirstChar { c -> c.uppercase() } })
                                                        if (selected.gameVersions.isNotEmpty()) {
                                                            append(" · MC ${selected.gameVersions.take(2).joinToString(", ")}")
                                                        }
                                                        if (file != null && file.size > 0) {
                                                            append(" · ${Formatters.formatBytes(file.size)}")
                                                        }
                                                    }
                                                    Text(
                                                        text = meta,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = cs.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                            Icon(
                                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                                contentDescription = "Choose version",
                                                tint = cs.primary,
                                            )
                                        }
                                    }
                                    if (type == ProjectType.MODPACK) {
                                        Spacer(Modifier.height(10.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MojoThemeExtras.colors.modpackContainer.copy(alpha = 0.65f))
                                                .padding(10.dp),
                                        ) {
                                            Icon(
                                                Icons.Rounded.AutoAwesome,
                                                contentDescription = null,
                                                tint = MojoThemeExtras.colors.modpackAccent,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "Auto-extracts modrinth.index.json files & overrides into your .minecraft root folder.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = cs.onSurface,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Required dependencies preview
                        if (uiState.isResolvingDeps || uiState.dependencies.isNotEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = cs.surfaceContainer,
                                    border = BorderStroke(1.dp, MojoThemeExtras.colors.borderSubtle),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Rounded.Extension,
                                                contentDescription = null,
                                                tint = cs.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "Required Dependencies",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = cs.onSurface,
                                            )
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        if (uiState.isResolvingDeps) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                CircularProgressIndicator(
                                                    color = cs.primary,
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Spacer(Modifier.width(10.dp))
                                                Text(
                                                    text = "Checking required libraries…",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = cs.onSurfaceVariant,
                                                )
                                            }
                                        } else {
                                            uiState.dependencies.forEachIndexed { idx, dep ->
                                                if (idx > 0) {
                                                    HorizontalDivider(
                                                        color = MojoThemeExtras.colors.borderSubtle,
                                                        modifier = Modifier.padding(vertical = 8.dp),
                                                    )
                                                }
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    ProjectIconBox(
                                                        iconUrl = dep.iconUrl,
                                                        projectType = ProjectType.MOD,
                                                        contentDescription = dep.title,
                                                        size = 34.dp,
                                                    )
                                                    Spacer(Modifier.width(10.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = dep.title,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            color = cs.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                        Text(
                                                            text = dep.version.versionNumber,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = cs.onSurfaceVariant,
                                                        )
                                                    }
                                                    TagChip(
                                                        text = if (dep.alreadyInstalled) "Installed" else "Auto-add",
                                                        containerColor = if (dep.alreadyInstalled) cs.surfaceContainerHighest else cs.primaryContainer,
                                                        contentColor = if (dep.alreadyInstalled) cs.onSurfaceVariant else cs.primary,
                                                        monospace = false,
                                                        icon = if (dep.alreadyInstalled) Icons.Rounded.CheckCircle else Icons.Rounded.Download,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Overview body
                        if (project.body.isNotBlank()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = cs.surfaceContainer,
                                    border = BorderStroke(1.dp, MojoThemeExtras.colors.borderSubtle),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text(
                                            text = "Overview",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = cs.onSurface,
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = remember(project.body) { Formatters.stripMarkdown(project.body) },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = cs.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Pinned bottom install bar
                    Surface(
                        color = cs.surfaceContainer,
                        border = BorderStroke(1.dp, MojoThemeExtras.colors.borderSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Surface(
                                    onClick = onSwitchFolder,
                                    shape = RoundedCornerShape(12.dp),
                                    color = cs.surfaceContainerHigh,
                                    border = BorderStroke(1.dp, MojoThemeExtras.colors.borderSubtle),
                                    modifier = Modifier
                                        .weight(0.45f)
                                        .heightIn(min = 50.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.FolderOpen,
                                            contentDescription = null,
                                            tint = cs.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = activeShortcut?.label ?: "Pick Folder",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = cs.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Button(
                                    onClick = onInstall,
                                    enabled = uiState.selectedVersion != null,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = cs.primary,
                                        contentColor = cs.onPrimary,
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(0.55f)
                                        .heightIn(min = 50.dp)
                                        .testTag("detail_install_btn"),
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (type == ProjectType.MODPACK) "Extract Pack" else "Install",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showVersionPicker && uiState.project != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showVersionPicker = false },
            sheetState = sheetState,
            containerColor = cs.surfaceContainer,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp),
            ) {
                Text(
                    text = if (uiState.showAllVersions) "All Versions" else "Compatible Versions",
                    style = MaterialTheme.typography.headlineSmall,
                    color = cs.onSurface,
                )
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 420.dp),
                ) {
                    items(uiState.visibleVersions, key = { it.id }) { ver ->
                        val isSelected = ver.id == uiState.selectedVersion?.id
                        val verColor = when (ver.versionType) {
                            "release" -> cs.primary
                            "beta" -> MojoThemeExtras.colors.updateAccent
                            else -> cs.error
                        }
                        Surface(
                            onClick = {
                                onSelectVersion(ver)
                                showVersionPicker = false
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) cs.primaryContainer.copy(alpha = 0.5f) else cs.surfaceContainerHigh,
                            border = BorderStroke(1.dp, if (isSelected) cs.primary else MojoThemeExtras.colors.borderSubtle),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = ver.versionNumber,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = cs.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TagChip(
                                        text = ver.versionType.uppercase(),
                                        containerColor = verColor.copy(alpha = 0.16f),
                                        contentColor = verColor,
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = buildString {
                                        append(ver.loaders.joinToString(", ") { it.replaceFirstChar { c -> c.uppercase() } })
                                        if (ver.gameVersions.isNotEmpty()) {
                                            append(" · ${ver.gameVersions.take(4).joinToString(", ")}")
                                        }
                                        ver.primaryFile()?.size?.takeIf { it > 0 }?.let {
                                            append(" · ${Formatters.formatBytes(it)}")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCell(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String,
    tint: androidx.compose.ui.graphics.Color,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(3.dp))
        Text(text = value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MojoThemeExtras.colors.textTertiary)
    }
}
