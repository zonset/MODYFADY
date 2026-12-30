package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.Formatters
import com.example.data.local.FolderShortcutEntity
import com.example.data.model.ModLoader
import com.example.data.model.ProjectType
import com.example.data.model.SearchHit
import com.example.data.model.SortIndex
import com.example.ui.components.ActiveFolderPill
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ProjectIconBox
import com.example.ui.components.ShimmerProjectCard
import com.example.ui.components.TagChip
import com.example.ui.components.projectTypeIcon
import com.example.ui.components.projectTypeTint
import com.example.ui.state.ExploreUiState
import com.example.ui.theme.MojoThemeExtras

private enum class FilterSheetType { LOADER, VERSION, SORT }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    uiState: ExploreUiState,
    activeShortcut: FolderShortcutEntity?,
    installedProjectIds: Set<String>,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onProjectTypeChange: (ProjectType) -> Unit,
    onLoaderChange: (ModLoader) -> Unit,
    onGameVersionChange: (String) -> Unit,
    onSortChange: (SortIndex) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onOpenFolderSwitcher: () -> Unit,
    onOpenProject: (SearchHit) -> Unit,
    onQuickInstall: (SearchHit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val keyboard = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()
    var openSheet by remember { mutableStateOf<FilterSheetType?>(null) }

    val shouldLoadMore by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            uiState.canLoadMore && lastVisible >= (layoutInfo.totalItemsCount - 4).coerceAtLeast(0)
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadMore()
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
    ) {
        // Atmospheric Hero Header + Active Folder Switcher
        item(key = "hero_header") {
            ExploreHeroCard(
                activeShortcut = activeShortcut,
                onOpenFolderSwitcher = onOpenFolderSwitcher,
            )
        }

        // Search input
        item(key = "search_bar") {
            OutlinedTextField(
                value = uiState.query,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = {
                    Text(
                        text = "Search Modrinth ${uiState.projectType.label.lowercase()}…",
                        color = cs.onSurfaceVariant,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = cs.primary,
                    )
                },
                trailingIcon = {
                    if (uiState.query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = cs.onSurfaceVariant,
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    keyboard?.hide()
                    onSearchSubmit()
                }),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = cs.surfaceContainer,
                    unfocusedContainerColor = cs.surfaceContainer,
                    focusedBorderColor = cs.primary,
                    unfocusedBorderColor = MojoThemeExtras.colors.borderSubtle,
                    cursorColor = cs.primary,
                    focusedTextColor = cs.onSurface,
                    unfocusedTextColor = cs.onSurface,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("explore_search_input"),
            )
        }

        // Project type chips
        item(key = "type_chips") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                ProjectType.entries.forEach { type ->
                    val selected = uiState.projectType == type
                    val (tint, softBg) = projectTypeTint(type)
                    Surface(
                        onClick = { onProjectTypeChange(type) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) softBg else cs.surfaceContainer,
                        border = BorderStroke(
                            1.dp,
                            if (selected) tint else MojoThemeExtras.colors.borderSubtle,
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("type_chip_${type.apiValue}"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Icon(
                                imageVector = projectTypeIcon(type),
                                contentDescription = null,
                                tint = if (selected) tint else cs.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = type.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) cs.onSurface else cs.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // Compact filter pills row
        item(key = "filter_row") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                if (uiState.projectType == ProjectType.MOD || uiState.projectType == ProjectType.MODPACK) {
                    FilterDropdownPill(
                        label = uiState.loader.label,
                        leadingIcon = Icons.Rounded.FilterList,
                        highlighted = uiState.loader != ModLoader.ANY,
                        onClick = { openSheet = FilterSheetType.LOADER },
                        modifier = Modifier.testTag("filter_loader_pill"),
                    )
                }
                FilterDropdownPill(
                    label = if (uiState.gameVersion.isBlank()) "All Versions" else "MC ${uiState.gameVersion}",
                    highlighted = uiState.gameVersion.isNotBlank(),
                    onClick = { openSheet = FilterSheetType.VERSION },
                    modifier = Modifier.testTag("filter_version_pill"),
                )
                FilterDropdownPill(
                    label = uiState.sortIndex.label,
                    leadingIcon = Icons.Rounded.Sort,
                    highlighted = false,
                    onClick = { openSheet = FilterSheetType.SORT },
                    modifier = Modifier.testTag("filter_sort_pill"),
                )
            }
        }

        // Results count header
        if (!uiState.isLoading && uiState.errorMessage == null && uiState.hits.isNotEmpty()) {
            item(key = "results_count") {
                Text(
                    text = "${Formatters.formatCount(uiState.totalHits.toLong())} results on Modrinth",
                    style = MaterialTheme.typography.labelMedium,
                    color = MojoThemeExtras.colors.textTertiary,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
            }
        }

        // Loading / Error / Empty / Results
        when {
            uiState.isLoading -> {
                items(6) { ShimmerProjectCard() }
            }
            uiState.errorMessage != null && uiState.hits.isEmpty() -> {
                item(key = "error_state") {
                    EmptyStateView(
                        title = "Couldn't load Modrinth",
                        subtitle = uiState.errorMessage,
                        icon = Icons.Rounded.CloudOff,
                        actionLabel = "Retry",
                        onAction = onRetry,
                    )
                }
            }
            uiState.hits.isEmpty() -> {
                item(key = "empty_results") {
                    EmptyStateView(
                        title = "No matches found",
                        subtitle = "Try clearing your search query, switching loader, or picking another Minecraft version.",
                        icon = Icons.Rounded.Search,
                        actionLabel = "Reset Filters",
                        onAction = {
                            onQueryChange("")
                            onLoaderChange(ModLoader.ANY)
                            onGameVersionChange("")
                        },
                    )
                }
            }
            else -> {
                itemsIndexed(
                    items = uiState.hits,
                    key = { _, hit -> hit.projectId },
                ) { _, hit ->
                    val isInstalled = hit.projectId in installedProjectIds
                    val isQuickInstalling = uiState.quickInstallingId == hit.projectId
                    ProjectCard(
                        hit = hit,
                        isInstalled = isInstalled,
                        isQuickInstalling = isQuickInstalling,
                        onClick = { onOpenProject(hit) },
                        onQuickInstall = { onQuickInstall(hit) },
                    )
                }

                if (uiState.isLoadingMore) {
                    item(key = "loading_more") {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                        ) {
                            CircularProgressIndicator(
                                color = cs.primary,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                } else if (uiState.canLoadMore) {
                    item(key = "load_more_btn") {
                        Surface(
                            onClick = onLoadMore,
                            shape = RoundedCornerShape(14.dp),
                            color = cs.surfaceContainer,
                            border = BorderStroke(1.dp, MojoThemeExtras.colors.borderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(12.dp),
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Load more results", style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                            }
                        }
                    }
                }
            }
        }
    }

    // Filter Bottom Sheets
    openSheet?.let { sheet ->
        when (sheet) {
            FilterSheetType.LOADER -> SelectionSheet(
                title = "Select Mod Loader",
                options = ModLoader.entries.map { it.label to (it == uiState.loader) },
                onPickIndex = { idx -> onLoaderChange(ModLoader.entries[idx]) },
                onDismiss = { openSheet = null },
            )
            FilterSheetType.SORT -> SelectionSheet(
                title = "Sort Results By",
                options = SortIndex.entries.map { it.label to (it == uiState.sortIndex) },
                onPickIndex = { idx -> onSortChange(SortIndex.entries[idx]) },
                onDismiss = { openSheet = null },
            )
            FilterSheetType.VERSION -> {
                val options = listOf("" to "All Versions") + uiState.availableGameVersions.take(40).map { it to it }
                SelectionSheet(
                    title = "Minecraft Version",
                    options = options.map { (value, label) -> label to (value == uiState.gameVersion) },
                    onPickIndex = { idx -> onGameVersionChange(options[idx].first) },
                    onDismiss = { openSheet = null },
                )
            }
        }
    }
}

@Composable
private fun ExploreHeroCard(
    activeShortcut: FolderShortcutEntity?,
    onOpenFolderSwitcher: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_explore_banner)
    } else null

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, MojoThemeExtras.colors.borderSubtle, RoundedCornerShape(20.dp)),
    ) {
        AsyncImage(
            model = R.drawable.img_explore_banner,
            contentDescription = "MojoDrop voxel banner",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(152.dp),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        0f to cs.background.copy(alpha = 0.96f),
                        0.58f to cs.background.copy(alpha = 0.78f),
                        1f to Color.Transparent,
                    ),
                ),
        )
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .matchParentSize()
                .padding(16.dp),
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "MojoDrop",
                        style = MaterialTheme.typography.headlineMedium,
                        color = cs.onSurface,
                    )
                    Spacer(Modifier.width(8.dp))
                    TagChip(
                        text = "MODRINTH",
                        containerColor = cs.primaryContainer,
                        contentColor = cs.primary,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Mods, modpacks, packs & shaders",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
            ActiveFolderPill(
                activeShortcut = activeShortcut,
                onClick = onOpenFolderSwitcher,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun FilterDropdownPill(
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (highlighted) cs.surfaceContainerHigh else cs.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (highlighted) cs.primary.copy(alpha = 0.5f) else MojoThemeExtras.colors.borderSubtle,
        ),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (highlighted) cs.primary else cs.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (highlighted) cs.onSurface else cs.onSurfaceVariant,
                maxLines = 1,
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = cs.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun ProjectCard(
    hit: SearchHit,
    isInstalled: Boolean,
    isQuickInstalling: Boolean,
    onClick: () -> Unit,
    onQuickInstall: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val type = ProjectType.fromApi(hit.projectType)
    val (accent, accentBg) = projectTypeTint(type)
    val loaderLabels = hit.categories
        .filter { it in setOf("fabric", "forge", "neoforge", "quilt") }
        .take(2)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceContainer,
        border = BorderStroke(1.dp, MojoThemeExtras.colors.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("project_card_${hit.slug}"),
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.padding(14.dp),
        ) {
            ProjectIconBox(
                iconUrl = hit.iconUrl,
                projectType = type,
                contentDescription = "${hit.title} icon",
                size = 56.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = hit.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(6.dp))
                    if (isInstalled) {
                        TagChip(
                            text = "Installed",
                            containerColor = cs.primaryContainer,
                            contentColor = cs.primary,
                            monospace = false,
                            icon = Icons.Rounded.Check,
                        )
                    }
                }
                Text(
                    text = "by ${hit.author}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MojoThemeExtras.colors.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = hit.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(9.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = Formatters.formatCount(hit.downloads),
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurface,
                        )
                        Spacer(Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = MojoThemeExtras.colors.textTertiary,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = Formatters.formatCount(hit.follows),
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant,
                        )
                        loaderLabels.forEach { loader ->
                            TagChip(
                                text = loader.replaceFirstChar { it.uppercase() },
                                containerColor = accentBg.copy(alpha = 0.7f),
                                contentColor = accent,
                                monospace = false,
                            )
                        }
                    }

                    // Quick install button with full 48dp touch target
                    IconButton(
                        onClick = onQuickInstall,
                        enabled = !isQuickInstalling,
                        modifier = Modifier.testTag("quick_install_${hit.slug}"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (isInstalled) cs.surfaceContainerHighest else cs.primaryContainer)
                                .border(
                                    1.dp,
                                    if (isInstalled) MojoThemeExtras.colors.borderStrong else cs.primary.copy(alpha = 0.55f),
                                    RoundedCornerShape(11.dp),
                                ),
                        ) {
                            if (isQuickInstalling) {
                                CircularProgressIndicator(
                                    color = cs.primary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = "Quick install ${hit.title}",
                                    tint = if (isInstalled) cs.onSurfaceVariant else cs.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionSheet(
    title: String,
    options: List<Pair<String, Boolean>>,
    onPickIndex: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val cs = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
            Text(text = title, style = MaterialTheme.typography.headlineSmall, color = cs.onSurface)
            Spacer(Modifier.height(12.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.heightIn(max = 380.dp),
            ) {
                items(options.indices.toList()) { idx ->
                    val (label, selected) = options[idx]
                    Surface(
                        onClick = {
                            onPickIndex(idx)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) cs.primaryContainer.copy(alpha = 0.6f) else cs.surfaceContainerHigh,
                        border = BorderStroke(1.dp, if (selected) cs.primary else Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (selected) cs.primary else cs.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
