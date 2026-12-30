package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Downloading
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.DownloadTask
import com.example.core.Formatters
import com.example.core.TaskStatus
import com.example.data.local.DownloadRecordEntity
import com.example.data.model.ProjectType
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ProjectIconBox
import com.example.ui.components.TagChip
import com.example.ui.theme.MojoThemeExtras

@Composable
fun QueueScreen(
    tasks: List<DownloadTask>,
    history: List<DownloadRecordEntity>,
    onCancelTask: (String) -> Unit,
    onRetryTask: (String) -> Unit,
    onClearFinished: () -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val hasFinishedTasks = tasks.any {
        it.status == TaskStatus.COMPLETED || it.status == TaskStatus.FAILED || it.status == TaskStatus.CANCELLED
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
    ) {
        item(key = "queue_header") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Queue",
                        style = MaterialTheme.typography.headlineMedium,
                        color = cs.onSurface,
                    )
                    Text(
                        text = "Live downloads, auto-deps & .mrpack extraction",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
                if (hasFinishedTasks) {
                    TextButton(
                        onClick = onClearFinished,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("queue_clear_finished_btn"),
                    ) {
                        Text("Clear done", color = cs.primary)
                    }
                }
            }
        }

        if (tasks.isEmpty()) {
            item(key = "empty_queue") {
                EmptyStateView(
                    title = "Queue is quiet",
                    subtitle = "Tap Install on any mod, modpack, resource pack, or shader in Explore to track live downloads and SHA-1 verification here.",
                    icon = Icons.Rounded.Downloading,
                )
            }
        } else {
            items(tasks, key = { it.id }) { task ->
                ActiveTaskCard(
                    task = task,
                    onCancel = { onCancelTask(task.id) },
                    onRetry = { onRetryTask(task.id) },
                )
            }
        }

        if (history.isNotEmpty()) {
            item(key = "history_header") {
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Recent History",
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onClearHistory, modifier = Modifier.testTag("clear_history_btn")) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "Clear history",
                            tint = cs.onSurfaceVariant,
                        )
                    }
                }
            }

            items(history, key = { "hist_${it.id}" }) { record ->
                HistoryCard(record = record)
            }
        }
    }
}

@Composable
private fun ActiveTaskCard(
    task: DownloadTask,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val animatedProgress by animateFloatAsState(targetValue = task.progress.coerceIn(0f, 1f), label = "dl_prog")
    val isActive = task.status == TaskStatus.QUEUED ||
        task.status == TaskStatus.RESOLVING ||
        task.status == TaskStatus.DOWNLOADING ||
        task.status == TaskStatus.EXTRACTING

    val statusColor = when (task.status) {
        TaskStatus.COMPLETED -> cs.primary
        TaskStatus.FAILED -> cs.error
        TaskStatus.CANCELLED -> MojoThemeExtras.colors.textTertiary
        TaskStatus.EXTRACTING -> MojoThemeExtras.colors.modpackAccent
        else -> MojoThemeExtras.colors.shaderAccent
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (isActive) statusColor.copy(alpha = 0.55f) else MojoThemeExtras.colors.borderSubtle,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProjectIconBox(
                    iconUrl = task.iconUrl,
                    projectType = task.projectType,
                    contentDescription = task.title,
                    size = 44.dp,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "→ ${task.shortcutLabel} · ${task.version.versionNumber}",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (isActive) {
                    IconButton(onClick = onCancel) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cancel ${task.title}",
                            tint = cs.onSurfaceVariant,
                        )
                    }
                } else if (task.status == TaskStatus.FAILED || task.status == TaskStatus.CANCELLED) {
                    IconButton(onClick = onRetry) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Retry ${task.title}",
                            tint = cs.primary,
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Completed",
                        tint = cs.primary,
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .size(22.dp),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            if (isActive) {
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    color = statusColor,
                    trackColor = cs.surfaceContainerHighest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                )
                Spacer(Modifier.height(6.dp))
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = task.errorMessage ?: task.stepLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (task.status == TaskStatus.FAILED) cs.error else cs.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                val metric = when {
                    isActive && task.totalBytes > 0 -> "${Formatters.formatBytes(task.bytesDownloaded)} / ${Formatters.formatBytes(task.totalBytes)}"
                    isActive -> "${(task.progress * 100).toInt()}%"
                    else -> task.status.name
                }
                TagChip(
                    text = metric,
                    containerColor = statusColor.copy(alpha = 0.14f),
                    contentColor = statusColor,
                )
            }
        }
    }
}

@Composable
private fun HistoryCard(record: DownloadRecordEntity) {
    val cs = MaterialTheme.colorScheme
    val ok = record.status == "COMPLETED"
    val color = if (ok) cs.primary else if (record.status == "FAILED") cs.error else MojoThemeExtras.colors.textTertiary
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(0.5.dp, MojoThemeExtras.colors.borderSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp),
        ) {
            Icon(
                imageVector = if (ok) Icons.Rounded.DownloadDone else Icons.Rounded.ErrorOutline,
                contentDescription = record.status,
                tint = color,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${record.title} (${record.versionNumber})",
                    style = MaterialTheme.typography.titleSmall,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${record.summary} · ${record.shortcutLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MojoThemeExtras.colors.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = Formatters.relativeTime(record.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MojoThemeExtras.colors.textTertiary,
                )
                if (record.bytesDownloaded > 0) {
                    Text(
                        text = Formatters.formatBytes(record.bytesDownloaded),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
