package com.example.core

import android.content.Context
import android.net.Uri
import com.example.data.local.DownloadRecordEntity
import com.example.data.local.FolderShortcutEntity
import com.example.data.local.InstalledEntryEntity
import com.example.data.local.LocalRepository
import com.example.data.model.FolderRole
import com.example.data.model.ModLoader
import com.example.data.model.ModrinthVersion
import com.example.data.model.MrpackManifest
import com.example.data.model.ProjectType
import com.example.data.remote.ModrinthRepository
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipFile
import kotlin.coroutines.coroutineContext

enum class TaskStatus {
    QUEUED,
    RESOLVING,
    DOWNLOADING,
    EXTRACTING,
    COMPLETED,
    FAILED,
    CANCELLED,
}

data class DownloadTask(
    val id: String = UUID.randomUUID().toString(),
    val shortcutId: Long,
    val shortcutLabel: String,
    val projectId: String,
    val title: String,
    val iconUrl: String?,
    val projectType: ProjectType,
    val version: ModrinthVersion,
    val loaderHint: ModLoader,
    val replaceEntry: InstalledEntryEntity? = null,
    val status: TaskStatus = TaskStatus.QUEUED,
    val stepLabel: String = "Waiting in queue…",
    val progress: Float = 0f,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val subItemsCount: Int = 1,
    val subItemsDone: Int = 0,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

data class ResolvedDependency(
    val projectId: String,
    val title: String,
    val iconUrl: String?,
    val version: ModrinthVersion,
    val alreadyInstalled: Boolean,
)

class InstallerEngine(
    private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val moshi: Moshi,
    private val modrinthRepo: ModrinthRepository,
    private val localRepo: LocalRepository,
    private val safManager: SafFolderManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = mutableMapOf<String, Job>()

    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events.asSharedFlow()

    fun enqueueInstall(
        shortcut: FolderShortcutEntity,
        projectId: String,
        title: String,
        iconUrl: String?,
        projectType: ProjectType,
        version: ModrinthVersion,
        loaderHint: ModLoader,
        replaceEntry: InstalledEntryEntity? = null,
    ): DownloadTask {
        val task = DownloadTask(
            shortcutId = shortcut.id,
            shortcutLabel = shortcut.label,
            projectId = projectId,
            title = title,
            iconUrl = iconUrl,
            projectType = projectType,
            version = version,
            loaderHint = loaderHint,
            replaceEntry = replaceEntry,
        )
        _tasks.update { listOf(task) + it }
        val job = scope.launch { executeTask(task, shortcut) }
        activeJobs[task.id] = job
        return task
    }

    fun cancelTask(taskId: String) {
        activeJobs[taskId]?.cancel()
        activeJobs.remove(taskId)
        updateTask(taskId) {
            if (it.status == TaskStatus.COMPLETED) it
            else it.copy(status = TaskStatus.CANCELLED, stepLabel = "Cancelled")
        }
    }

    fun retryTask(taskId: String) {
        val existing = _tasks.value.firstOrNull { it.id == taskId } ?: return
        scope.launch {
            val shortcut = localRepo.getShortcutById(existing.shortcutId)
            if (shortcut == null) {
                updateTask(taskId) {
                    it.copy(
                        status = TaskStatus.FAILED,
                        errorMessage = "Target folder shortcut was removed.",
                    )
                }
                return@launch
            }
            val reset = existing.copy(
                status = TaskStatus.QUEUED,
                stepLabel = "Retrying…",
                progress = 0f,
                bytesDownloaded = 0L,
                subItemsDone = 0,
                errorMessage = null,
            )
            updateTask(taskId) { reset }
            val job = launch { executeTask(reset, shortcut) }
            activeJobs[taskId] = job
        }
    }

    fun clearFinished() {
        _tasks.update { list ->
            list.filter {
                it.status == TaskStatus.QUEUED ||
                    it.status == TaskStatus.RESOLVING ||
                    it.status == TaskStatus.DOWNLOADING ||
                    it.status == TaskStatus.EXTRACTING
            }
        }
    }

    suspend fun previewRequiredDependencies(
        shortcutId: Long?,
        rootVersion: ModrinthVersion,
        loaderHint: ModLoader,
    ): List<ResolvedDependency> = withContext(Dispatchers.IO) {
        val required = rootVersion.dependencies.filter { it.dependencyType == "required" }
        if (required.isEmpty()) return@withContext emptyList()
        val gameVersion = rootVersion.gameVersions.firstOrNull()
        val installedIds = shortcutId?.let { id ->
            localRepo.getInstalledOnce(id).mapNotNull { it.projectId }.toSet()
        }.orEmpty()

        val result = mutableListOf<ResolvedDependency>()
        val seenProjects = mutableSetOf(rootVersion.projectId)
        for (dep in required) {
            val resolvedVersion = resolveDepVersion(dep.versionId, dep.projectId, loaderHint, gameVersion) ?: continue
            if (!seenProjects.add(resolvedVersion.projectId)) continue
            val detail = modrinthRepo.getProject(resolvedVersion.projectId).getOrNull()
            result.add(
                ResolvedDependency(
                    projectId = resolvedVersion.projectId,
                    title = detail?.title ?: resolvedVersion.name.ifBlank { resolvedVersion.projectId },
                    iconUrl = detail?.iconUrl,
                    version = resolvedVersion,
                    alreadyInstalled = installedIds.contains(resolvedVersion.projectId),
                ),
            )
        }
        result
    }

    private suspend fun executeTask(task: DownloadTask, shortcut: FolderShortcutEntity) {
        try {
            if (!safManager.hasPersistedPermission(shortcut.treeUri)) {
                throw IllegalStateException("Folder access lost. Re-select '${shortcut.label}' in Folders.")
            }
            val treeUri = Uri.parse(shortcut.treeUri)
            if (task.projectType == ProjectType.MODPACK) {
                executeModpackTask(task, shortcut, treeUri)
            } else {
                executeSingleAndDepsTask(task, shortcut, treeUri)
            }
        } catch (ce: CancellationException) {
            updateTask(task.id) { it.copy(status = TaskStatus.CANCELLED, stepLabel = "Cancelled") }
            logRecord(task, "CANCELLED", "Cancelled by user", 0L)
        } catch (t: Throwable) {
            val message = t.message?.take(220) ?: "Installation failed"
            updateTask(task.id) {
                it.copy(
                    status = TaskStatus.FAILED,
                    stepLabel = "Failed",
                    errorMessage = message,
                )
            }
            logRecord(task, "FAILED", message, 0L)
            _events.tryEmit("Failed: ${task.title}")
        } finally {
            activeJobs.remove(task.id)
        }
    }

    private suspend fun executeSingleAndDepsTask(
        task: DownloadTask,
        shortcut: FolderShortcutEntity,
        treeUri: Uri,
    ) {
        updateTask(task.id) {
            it.copy(status = TaskStatus.RESOLVING, stepLabel = "Resolving required dependencies…")
        }

        val queue = ArrayDeque<InstallTarget>()
        val installedIds = localRepo.getInstalledOnce(shortcut.id).mapNotNull { it.projectId }.toSet()
        val seenProjects = mutableSetOf(task.projectId)

        queue.add(
            InstallTarget(
                projectId = task.projectId,
                title = task.title,
                iconUrl = task.iconUrl,
                projectType = task.projectType,
                version = task.version,
                replaceEntry = task.replaceEntry,
            ),
        )

        // BFS to pull required dependencies (only for mods; packs/shaders usually don't have jar deps)
        if (task.projectType == ProjectType.MOD && task.replaceEntry == null) {
            val bfs = ArrayDeque<ModrinthVersion>()
            bfs.add(task.version)
            val gameVersion = task.version.gameVersions.firstOrNull() ?: shortcut.preferredMcVersion
            var safetyLimit = 0
            while (bfs.isNotEmpty() && safetyLimit < 40) {
                coroutineContext.ensureActive()
                val currentVer = bfs.removeFirst()
                for (dep in currentVer.dependencies) {
                    if (dep.dependencyType != "required") continue
                    val depVer = resolveDepVersion(dep.versionId, dep.projectId, task.loaderHint, gameVersion)
                        ?: continue
                    if (!seenProjects.add(depVer.projectId)) continue
                    if (installedIds.contains(depVer.projectId)) continue
                    val meta = modrinthRepo.getProject(depVer.projectId).getOrNull()
                    queue.add(
                        InstallTarget(
                            projectId = depVer.projectId,
                            title = meta?.title ?: depVer.name.ifBlank { depVer.projectId },
                            iconUrl = meta?.iconUrl,
                            projectType = ProjectType.fromApi(meta?.projectType ?: "mod"),
                            version = depVer,
                            replaceEntry = null,
                        ),
                    )
                    bfs.add(depVer)
                    safetyLimit++
                }
            }
        }

        val targets = queue.toList()
        val totalCount = targets.size
        var totalBytesWritten = 0L

        updateTask(task.id) {
            it.copy(
                status = TaskStatus.DOWNLOADING,
                subItemsCount = totalCount,
                subItemsDone = 0,
                stepLabel = if (totalCount > 1) "Installing ${task.title} + ${totalCount - 1} dependencies" else "Downloading ${task.title}…",
            )
        }

        val role = FolderRole.fromName(shortcut.role)
        val rootDoc = safManager.getRootDocumentUri(treeUri)
        val dirCache = mutableMapOf<String, Uri>()

        targets.forEachIndexed { idx, target ->
            coroutineContext.ensureActive()
            val file = target.version.primaryFile()
                ?: throw IllegalStateException("No downloadable file found for ${target.title}")
            val targetSubfolder = resolveTargetSubfolder(role, target.projectType)
            val parentDirUri = if (targetSubfolder.isEmpty()) {
                rootDoc
            } else {
                dirCache.getOrPut(targetSubfolder) {
                    safManager.getOrCreateSubdirectory(treeUri, rootDoc, targetSubfolder)
                }
            }

            val safeName = SafFolderManager.sanitizeSegment(file.filename)
                ?: throw IllegalStateException("Unsafe filename: ${file.filename}")
            val tmpFile = File(context.cacheDir, "dl_${UUID.randomUUID()}_$safeName")
            try {
                updateTask(task.id) {
                    it.copy(
                        stepLabel = "Downloading ${target.title} (${idx + 1}/$totalCount)…",
                        totalBytes = file.size,
                        bytesDownloaded = 0L,
                        subItemsDone = idx,
                        progress = idx.toFloat() / totalCount.toFloat(),
                    )
                }
                val sha1 = downloadToFileWithProgress(
                    url = file.url,
                    dest = tmpFile,
                    expectedSha1 = file.hashes.sha1,
                    expectedSize = file.size,
                ) { downloaded, total ->
                    val itemFraction = if (total > 0) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0.5f
                    updateTask(task.id) {
                        it.copy(
                            bytesDownloaded = downloaded,
                            totalBytes = total,
                            progress = ((idx + itemFraction) / totalCount.toFloat()).coerceIn(0f, 1f),
                        )
                    }
                }

                // Write to SAF destination
                val docUri = safManager.createOrReplaceFile(
                    treeUri = treeUri,
                    parentDocUri = parentDirUri,
                    fileName = safeName,
                    mimeType = SafFolderManager.guessMimeType(safeName),
                )
                tmpFile.inputStream().use { input ->
                    safManager.openOutputStream(docUri).use { output ->
                        input.copyTo(output, bufferSize = 32 * 1024)
                    }
                }
                val finalSize = tmpFile.length()
                totalBytesWritten += finalSize

                // If replacing an old version on update, remove old file only AFTER new file wrote cleanly
                val old = target.replaceEntry
                if (old != null && !old.fileName.equals(safeName, ignoreCase = true)) {
                    runCatching { safManager.deleteDocument(Uri.parse(old.documentUri)) }
                    localRepo.deleteInstalled(old.id)
                }

                localRepo.upsertInstalled(
                    InstalledEntryEntity(
                        shortcutId = shortcut.id,
                        subfolder = targetSubfolder.ifEmpty { target.projectType.subfolder },
                        fileName = safeName,
                        documentUri = docUri.toString(),
                        sizeBytes = finalSize,
                        sha1 = sha1,
                        enabled = true,
                        projectId = target.projectId,
                        versionId = target.version.id,
                        versionNumber = target.version.versionNumber,
                        title = target.title,
                        iconUrl = target.iconUrl,
                        projectType = target.projectType.apiValue,
                        installedAt = System.currentTimeMillis(),
                    ),
                )
            } finally {
                tmpFile.delete()
            }
        }

        val summary = if (totalCount > 1) {
            "Installed with ${totalCount - 1} required dep${if (totalCount - 1 == 1) "" else "s"}"
        } else if (task.replaceEntry != null) {
            "Updated to ${task.version.versionNumber}"
        } else {
            "Installed ${task.version.versionNumber}"
        }

        updateTask(task.id) {
            it.copy(
                status = TaskStatus.COMPLETED,
                stepLabel = summary,
                progress = 1f,
                subItemsDone = totalCount,
            )
        }
        logRecord(task, "COMPLETED", summary, totalBytesWritten)
        _events.tryEmit("${task.title}: $summary")
    }

    private suspend fun executeModpackTask(
        task: DownloadTask,
        shortcut: FolderShortcutEntity,
        treeUri: Uri,
    ) {
        val role = FolderRole.fromName(shortcut.role)
        if (role != FolderRole.INSTANCE_ROOT) {
            throw IllegalStateException("Modpacks need a .minecraft Instance Root folder shortcut.")
        }

        val packFile = task.version.primaryFile()
            ?: throw IllegalStateException("No .mrpack file found for ${task.title}")
        val tmpPack = File(context.cacheDir, "mrpack_${UUID.randomUUID()}.mrpack")
        try {
            updateTask(task.id) {
                it.copy(status = TaskStatus.DOWNLOADING, stepLabel = "Downloading modpack manifest…")
            }
            downloadToFileWithProgress(
                url = packFile.url,
                dest = tmpPack,
                expectedSha1 = packFile.hashes.sha1,
                expectedSize = packFile.size,
            ) { downloaded, total ->
                val frac = if (total > 0) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0.1f
                updateTask(task.id) {
                    it.copy(bytesDownloaded = downloaded, totalBytes = total, progress = frac * 0.1f)
                }
            }

            updateTask(task.id) {
                it.copy(status = TaskStatus.RESOLVING, stepLabel = "Reading modrinth.index.json…", progress = 0.1f)
            }

            val manifest: MrpackManifest
            val overrideEntriesCount: Int
            ZipFile(tmpPack).use { zip ->
                val indexEntry = zip.getEntry("modrinth.index.json")
                    ?: throw IllegalStateException("Invalid .mrpack: missing modrinth.index.json")
                val jsonText = zip.getInputStream(indexEntry).bufferedReader().use { it.readText() }
                manifest = moshi.adapter(MrpackManifest::class.java).fromJson(jsonText)
                    ?: throw IllegalStateException("Could not parse modrinth.index.json")

                val clientFiles = manifest.files.filter { file ->
                    val env = file.env
                    env == null || !env.client.equals("unsupported", ignoreCase = true)
                }
                val dirCache = mutableMapOf<String, Uri>()
                val totalFiles = clientFiles.size.coerceAtLeast(1)
                var totalBytes = tmpPack.length()
                val newEntries = mutableListOf<InstalledEntryEntity>()

                updateTask(task.id) {
                    it.copy(
                        status = TaskStatus.DOWNLOADING,
                        subItemsCount = clientFiles.size,
                        subItemsDone = 0,
                        stepLabel = "Downloading ${clientFiles.size} modpack files…",
                    )
                }

                clientFiles.forEachIndexed { idx, mrFile ->
                    coroutineContext.ensureActive()
                    val url = mrFile.downloads.firstOrNull()
                        ?: throw IllegalStateException("Missing download URL for ${mrFile.path}")
                    val segments = SafFolderManager.sanitizeRelativePath(mrFile.path)
                        ?: throw IllegalStateException("Unsafe modpack path rejected: ${mrFile.path}")
                    val fileName = segments.last()
                    val folderSegments = segments.dropLast(1)
                    val parentUri = safManager.ensureDirectoryPath(treeUri, folderSegments, dirCache)

                    updateTask(task.id) {
                        it.copy(
                            stepLabel = "File ${idx + 1}/${clientFiles.size}: $fileName",
                            subItemsDone = idx,
                            progress = 0.1f + (idx.toFloat() / totalFiles.toFloat()) * 0.72f,
                        )
                    }

                    val itemTmp = File(context.cacheDir, "mp_${UUID.randomUUID()}_$fileName")
                    try {
                        val sha1 = downloadToFileWithProgress(
                            url = url,
                            dest = itemTmp,
                            expectedSha1 = mrFile.hashes.sha1,
                            expectedSize = mrFile.fileSize,
                        ) { _, _ -> }

                        val docUri = safManager.createOrReplaceFile(
                            treeUri = treeUri,
                            parentDocUri = parentUri,
                            fileName = fileName,
                            mimeType = SafFolderManager.guessMimeType(fileName),
                        )
                        itemTmp.inputStream().use { input ->
                            safManager.openOutputStream(docUri).use { output ->
                                input.copyTo(output, bufferSize = 32 * 1024)
                            }
                        }
                        val size = itemTmp.length()
                        totalBytes += size

                        val subfolderName = folderSegments.firstOrNull()?.lowercase().orEmpty()
                        if (subfolderName in setOf("mods", "resourcepacks", "shaderpacks")) {
                            newEntries.add(
                                InstalledEntryEntity(
                                    shortcutId = shortcut.id,
                                    subfolder = subfolderName,
                                    fileName = fileName,
                                    documentUri = docUri.toString(),
                                    sizeBytes = size,
                                    sha1 = sha1,
                                    enabled = !fileName.endsWith(".disabled", ignoreCase = true),
                                    title = fileName.substringBeforeLast('.'),
                                    projectType = when (subfolderName) {
                                        "resourcepacks" -> ProjectType.RESOURCEPACK.apiValue
                                        "shaderpacks" -> ProjectType.SHADER.apiValue
                                        else -> ProjectType.MOD.apiValue
                                    },
                                    installedAt = System.currentTimeMillis(),
                                ),
                            )
                        }
                    } finally {
                        itemTmp.delete()
                    }
                }

                if (newEntries.isNotEmpty()) {
                    localRepo.upsertInstalledAll(newEntries)
                }

                // Extract overrides/ and client-overrides/ safely
                val overrideEntries = zip.entries().toList().filter { entry ->
                    !entry.isDirectory &&
                        (entry.name.startsWith("overrides/") || entry.name.startsWith("client-overrides/"))
                }
                overrideEntriesCount = overrideEntries.size

                if (overrideEntries.isNotEmpty()) {
                    updateTask(task.id) {
                        it.copy(
                            status = TaskStatus.EXTRACTING,
                            stepLabel = "Extracting ${overrideEntries.size} override files…",
                            progress = 0.84f,
                        )
                    }
                    overrideEntries.forEachIndexed { idx, entry ->
                        coroutineContext.ensureActive()
                        val relPath = when {
                            entry.name.startsWith("client-overrides/") -> entry.name.removePrefix("client-overrides/")
                            else -> entry.name.removePrefix("overrides/")
                        }
                        val segments = SafFolderManager.sanitizeRelativePath(relPath) ?: return@forEachIndexed
                        val fileName = segments.last()
                        val folderSegments = segments.dropLast(1)
                        val parentUri = safManager.ensureDirectoryPath(treeUri, folderSegments, dirCache)
                        val docUri = safManager.createOrReplaceFile(
                            treeUri = treeUri,
                            parentDocUri = parentUri,
                            fileName = fileName,
                            mimeType = SafFolderManager.guessMimeType(fileName),
                        )
                        zip.getInputStream(entry).use { input ->
                            safManager.openOutputStream(docUri).use { output ->
                                input.copyTo(output, bufferSize = 32 * 1024)
                            }
                        }
                        if (idx % 5 == 0 || idx == overrideEntries.lastIndex) {
                            updateTask(task.id) {
                                val frac = (idx + 1).toFloat() / overrideEntries.size.toFloat()
                                it.copy(
                                    stepLabel = "Override ${idx + 1}/${overrideEntries.size}: $fileName",
                                    progress = 0.84f + frac * 0.16f,
                                )
                            }
                        }
                    }
                }

                val summary = "Extracted ${clientFiles.size} files & $overrideEntriesCount overrides"
                updateTask(task.id) {
                    it.copy(
                        status = TaskStatus.COMPLETED,
                        stepLabel = summary,
                        progress = 1f,
                        subItemsDone = clientFiles.size,
                    )
                }
                logRecord(task, "COMPLETED", summary, totalBytes)
                _events.tryEmit("${task.title}: $summary")
            }
        } finally {
            tmpPack.delete()
        }
    }

    private suspend fun downloadToFileWithProgress(
        url: String,
        dest: File,
        expectedSha1: String?,
        expectedSize: Long,
        onProgress: (downloaded: Long, total: Long) -> Unit,
    ): String = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).get().build()
        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code} downloading ${dest.name}")
            }
            val body = response.body ?: throw IllegalStateException("Empty response body for ${dest.name}")
            val contentLength = body.contentLength().takeIf { it > 0 } ?: expectedSize
            val digest = MessageDigest.getInstance("SHA-1")
            var totalRead = 0L
            var lastEmit = 0L
            val buffer = ByteArray(16 * 1024)
            FileOutputStream(dest).use { out ->
                body.byteStream().use { input ->
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        totalRead += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmit > 120L) {
                            lastEmit = now
                            onProgress(totalRead, contentLength)
                        }
                    }
                }
            }
            onProgress(totalRead, contentLength)
            val actualSha1 = digest.digest().joinToString("") { "%02x".format(it) }
            if (!expectedSha1.isNullOrBlank() && !actualSha1.equals(expectedSha1, ignoreCase = true)) {
                dest.delete()
                throw IllegalStateException("SHA-1 mismatch for ${dest.name} — download corrupted.")
            }
            actualSha1
        }
    }

    private suspend fun resolveDepVersion(
        versionId: String?,
        projectId: String?,
        loader: ModLoader,
        gameVersion: String?,
    ): ModrinthVersion? {
        if (!versionId.isNullOrBlank()) {
            modrinthRepo.getVersion(versionId).getOrNull()?.let { return it }
        }
        if (!projectId.isNullOrBlank()) {
            val versions = modrinthRepo.getProjectVersions(projectId, loader, gameVersion).getOrNull().orEmpty()
            if (versions.isNotEmpty()) {
                return versions.firstOrNull { it.versionType == "release" } ?: versions.first()
            }
            // Fallback without game version constraint
            val byLoader = modrinthRepo.getProjectVersions(projectId, loader, null).getOrNull().orEmpty()
            if (byLoader.isNotEmpty()) {
                return byLoader.firstOrNull { it.versionType == "release" } ?: byLoader.first()
            }
        }
        return null
    }

    private fun resolveTargetSubfolder(role: FolderRole, type: ProjectType): String =
        when (role) {
            FolderRole.INSTANCE_ROOT -> type.subfolder
            FolderRole.MODS_ONLY, FolderRole.RESOURCEPACKS_ONLY, FolderRole.SHADERPACKS_ONLY -> ""
        }

    private fun updateTask(id: String, transform: (DownloadTask) -> DownloadTask) {
        _tasks.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }

    private suspend fun logRecord(task: DownloadTask, status: String, summary: String, bytes: Long) {
        localRepo.logDownload(
            DownloadRecordEntity(
                shortcutId = task.shortcutId,
                shortcutLabel = task.shortcutLabel,
                title = task.title,
                projectType = task.projectType.apiValue,
                versionNumber = task.version.versionNumber,
                status = status,
                summary = summary,
                bytesDownloaded = bytes,
            ),
        )
    }

    private data class InstallTarget(
        val projectId: String,
        val title: String,
        val iconUrl: String?,
        val projectType: ProjectType,
        val version: ModrinthVersion,
        val replaceEntry: InstalledEntryEntity?,
    )
}
