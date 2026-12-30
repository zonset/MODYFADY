package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Downloading
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.rounded.Downloading
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.FolderSwitcherSheet
import com.example.ui.components.OpenMojoDocumentTree
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.FoldersScreen
import com.example.ui.screens.InstalledScreen
import com.example.ui.screens.ProjectDetailScreen
import com.example.ui.screens.QueueScreen
import com.example.ui.state.DetailViewModel
import com.example.ui.state.ExploreViewModel
import com.example.ui.state.FoldersViewModel
import com.example.ui.state.InstalledViewModel
import com.example.ui.state.QueueViewModel
import com.example.ui.theme.MojoDropTheme
import com.example.ui.theme.MojoThemeExtras
import kotlinx.coroutines.launch

enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    EXPLORE("Explore", Icons.Rounded.Explore, Icons.Outlined.Explore, "nav_explore"),
    INSTALLED("Installed", Icons.Rounded.Inventory2, Icons.Outlined.Inventory2, "nav_installed"),
    QUEUE("Queue", Icons.Rounded.Downloading, Icons.Outlined.Downloading, "nav_queue"),
    FOLDERS("Folders", Icons.Rounded.Folder, Icons.Outlined.Folder, "nav_folders"),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        val container = (application as MojoDropApp).container
        setContent {
            MojoDropTheme {
                MojoDropRoot(container = container)
            }
        }
    }
}

@Composable
private fun MojoDropRoot(container: AppContainer) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val exploreVm: ExploreViewModel = viewModel(
        factory = ExploreViewModel.Factory(
            container.modrinthRepository,
            container.localRepository,
            container.installerEngine,
        ),
    )
    val installedVm: InstalledViewModel = viewModel(
        factory = InstalledViewModel.Factory(
            container.localRepository,
            container.modrinthRepository,
            container.safFolderManager,
            container.installerEngine,
        ),
    )
    val queueVm: QueueViewModel = viewModel(
        factory = QueueViewModel.Factory(
            container.installerEngine,
            container.localRepository,
        ),
    )
    val foldersVm: FoldersViewModel = viewModel(
        factory = FoldersViewModel.Factory(
            container.localRepository,
            container.safFolderManager,
        ),
    )

    val exploreState by exploreVm.uiState.collectAsStateWithLifecycle()
    val installedProjectIds by exploreVm.installedProjectIds.collectAsStateWithLifecycle()
    val installedState by installedVm.uiState.collectAsStateWithLifecycle()
    val installedItems by installedVm.filteredItems.collectAsStateWithLifecycle()
    val updatesCount by installedVm.totalUpdatesCount.collectAsStateWithLifecycle()
    val tasks by queueVm.tasks.collectAsStateWithLifecycle()
    val activeQueueCount by queueVm.activeCount.collectAsStateWithLifecycle()
    val history by queueVm.history.collectAsStateWithLifecycle()
    val shortcuts by foldersVm.shortcuts.collectAsStateWithLifecycle()
    val activeShortcut by foldersVm.activeShortcut.collectAsStateWithLifecycle()
    val foldersMessage by foldersVm.message.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.EXPLORE) }
    var selectedProjectId by remember { mutableStateOf<String?>(null) }
    var showFolderSwitcher by remember { mutableStateOf(false) }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = OpenMojoDocumentTree(),
    ) { uri ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, flags)
            }
            foldersVm.addFolderFromUri(uri)
        }
    }

    // Collect installer toast events & VM messages
    LaunchedEffect(Unit) {
        container.installerEngine.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }
    LaunchedEffect(installedState.lastMessage) {
        installedState.lastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            installedVm.clearMessage()
        }
    }
    LaunchedEffect(foldersMessage) {
        foldersMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            foldersVm.clearMessage()
        }
    }

    fun showToast(msg: String) {
        coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to cs.primaryContainer.copy(alpha = 0.22f),
                    0.28f to cs.background,
                    1f to cs.background,
                ),
            ),
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail && selectedProjectId == null) {
                    ColumnNavBar(
                        currentTab = currentTab,
                        activeQueueCount = activeQueueCount,
                        updatesCount = updatesCount,
                        onSelectTab = { currentTab = it },
                    )
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail && selectedProjectId == null) {
                    NavigationRail(
                        containerColor = cs.surfaceContainer,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        activeQueueCount = activeQueueCount,
                                        updatesCount = updatesCount,
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = cs.primary,
                                    selectedTextColor = cs.primary,
                                    indicatorColor = cs.primaryContainer,
                                    unselectedIconColor = cs.onSurfaceVariant,
                                    unselectedTextColor = cs.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                    VerticalDivider(color = MojoThemeExtras.colors.borderSubtle, thickness = 1.dp)
                }

                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    AnimatedContent(
                        targetState = currentTab,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "tab_content",
                    ) { tab ->
                        when (tab) {
                            AppTab.EXPLORE -> ExploreScreen(
                                uiState = exploreState,
                                activeShortcut = activeShortcut,
                                installedProjectIds = installedProjectIds,
                                onQueryChange = exploreVm::onQueryChange,
                                onSearchSubmit = exploreVm::onSearchSubmit,
                                onProjectTypeChange = exploreVm::onProjectTypeChange,
                                onLoaderChange = exploreVm::onLoaderChange,
                                onGameVersionChange = exploreVm::onGameVersionChange,
                                onSortChange = exploreVm::onSortChange,
                                onLoadMore = exploreVm::loadMore,
                                onRetry = exploreVm::retry,
                                onOpenFolderSwitcher = { showFolderSwitcher = true },
                                onOpenProject = { hit -> selectedProjectId = hit.projectId },
                                onQuickInstall = { hit ->
                                    exploreVm.quickInstall(
                                        hit = hit,
                                        onNeedFolder = {
                                            showToast("Pick a MojoLauncher or custom folder first")
                                            showFolderSwitcher = true
                                        },
                                        onMessage = ::showToast,
                                    )
                                },
                            )

                            AppTab.INSTALLED -> InstalledScreen(
                                uiState = installedState,
                                activeShortcut = activeShortcut,
                                items = installedItems,
                                totalUpdatesCount = updatesCount,
                                onOpenFolderSwitcher = { showFolderSwitcher = true },
                                onPickFolder = { folderPickerLauncher.launch(null) },
                                onFilterChange = installedVm::setFilter,
                                onRescan = installedVm::scanActiveFolder,
                                onCheckUpdates = installedVm::checkForUpdates,
                                onToggleEnabled = installedVm::toggleEnabled,
                                onDeleteEntry = installedVm::deleteEntry,
                                onUpdateSingle = installedVm::updateSingle,
                                onUpdateAll = installedVm::updateAll,
                            )

                            AppTab.QUEUE -> QueueScreen(
                                tasks = tasks,
                                history = history,
                                onCancelTask = queueVm::cancelTask,
                                onRetryTask = queueVm::retryTask,
                                onClearFinished = queueVm::clearFinished,
                                onClearHistory = queueVm::clearHistory,
                            )

                            AppTab.FOLDERS -> FoldersScreen(
                                shortcuts = shortcuts,
                                readablePathProvider = foldersVm::readablePath,
                                hasPermissionProvider = foldersVm::hasPermission,
                                onAddFolder = { folderPickerLauncher.launch(null) },
                                onSelectShortcut = foldersVm::selectShortcut,
                                onUpdateShortcut = foldersVm::updateShortcutConfig,
                                onDeleteShortcut = foldersVm::deleteShortcut,
                            )
                        }
                    }
                }
            }
        }

        // Full-screen Project Detail overlay (retains BackHandler & edge-to-edge)
        selectedProjectId?.let { projectId ->
            val detailVm: DetailViewModel = viewModel(
                key = "detail_$projectId",
                factory = DetailViewModel.Factory(
                    projectId = projectId,
                    modrinthRepo = container.modrinthRepository,
                    localRepo = container.localRepository,
                    installerEngine = container.installerEngine,
                ),
            )
            val detailState by detailVm.uiState.collectAsStateWithLifecycle()
            ProjectDetailScreen(
                uiState = detailState,
                activeShortcut = activeShortcut,
                onBack = { selectedProjectId = null },
                onRetry = detailVm::loadProject,
                onSelectVersion = detailVm::selectVersion,
                onToggleShowAllVersions = detailVm::toggleShowAllVersions,
                onInstall = {
                    detailVm.installSelected(
                        onNeedFolder = {
                            showToast("Pick a MojoLauncher or custom folder first")
                            showFolderSwitcher = true
                        },
                        onQueued = { msg ->
                            showToast(msg)
                            selectedProjectId = null
                            currentTab = AppTab.QUEUE
                        },
                    )
                },
                onSwitchFolder = { showFolderSwitcher = true },
            )
        }
    }

    if (showFolderSwitcher) {
        FolderSwitcherSheet(
            shortcuts = shortcuts,
            activeId = activeShortcut?.id,
            onSelect = foldersVm::selectShortcut,
            onAddNewFolder = { folderPickerLauncher.launch(null) },
            onManageFolders = {
                selectedProjectId = null
                currentTab = AppTab.FOLDERS
            },
            onDismiss = { showFolderSwitcher = false },
        )
    }
}

@Composable
private fun ColumnNavBar(
    currentTab: AppTab,
    activeQueueCount: Int,
    updatesCount: Int,
    onSelectTab: (AppTab) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    androidx.compose.foundation.layout.Column {
        HorizontalDivider(color = MojoThemeExtras.colors.borderSubtle, thickness = 0.5.dp)
        NavigationBar(
            containerColor = cs.surfaceContainer,
            tonalElevation = 0.dp,
            modifier = Modifier.windowInsetsPadding(WindowInsets(0, 0, 0, 0)),
        ) {
            AppTab.entries.forEach { tab ->
                val selected = currentTab == tab
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelectTab(tab) },
                    icon = {
                        TabIconWithBadge(
                            tab = tab,
                            selected = selected,
                            activeQueueCount = activeQueueCount,
                            updatesCount = updatesCount,
                        )
                    },
                    label = {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = cs.primary,
                        selectedTextColor = cs.primary,
                        indicatorColor = cs.primaryContainer,
                        unselectedIconColor = cs.onSurfaceVariant,
                        unselectedTextColor = cs.onSurfaceVariant,
                    ),
                    modifier = Modifier.testTag(tab.testTag),
                )
            }
        }
    }
}

@Composable
private fun TabIconWithBadge(
    tab: AppTab,
    selected: Boolean,
    activeQueueCount: Int,
    updatesCount: Int,
) {
    val cs = MaterialTheme.colorScheme
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    when {
        tab == AppTab.QUEUE && activeQueueCount > 0 -> {
            BadgedBox(
                badge = {
                    Badge(containerColor = cs.primary, contentColor = cs.onPrimary) {
                        Text(activeQueueCount.toString())
                    }
                },
            ) {
                Icon(imageVector = icon, contentDescription = tab.label)
            }
        }
        tab == AppTab.INSTALLED && updatesCount > 0 -> {
            BadgedBox(
                badge = {
                    Badge(containerColor = MojoThemeExtras.colors.updateAccent, contentColor = cs.onTertiary) {
                        Text(updatesCount.toString())
                    }
                },
            ) {
                Icon(imageVector = icon, contentDescription = tab.label)
            }
        }
        else -> Icon(imageVector = icon, contentDescription = tab.label)
    }
}
