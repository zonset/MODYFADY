package com.example.data.remote

import com.example.data.model.GameVersionTag
import com.example.data.model.ModLoader
import com.example.data.model.ModrinthVersion
import com.example.data.model.ProjectDetail
import com.example.data.model.ProjectType
import com.example.data.model.SearchResponse
import com.example.data.model.SortIndex
import com.example.data.model.VersionFilesRequest
import com.example.data.model.VersionFilesUpdateRequest
import kotlinx.coroutines.CancellationException
import org.json.JSONArray

class ModrinthRepository(private val api: ModrinthApi) {

    @Volatile
    private var cachedGameVersions: List<GameVersionTag>? = null

    private inline fun <T> safeCall(block: () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }

    suspend fun searchProjects(
        query: String,
        projectType: ProjectType,
        loader: ModLoader,
        gameVersion: String?,
        sortIndex: SortIndex,
        offset: Int = 0,
        limit: Int = 20,
    ): Result<SearchResponse> = safeCall {
        val facets = buildList {
            add(listOf("project_type:${projectType.apiValue}"))
            if ((projectType == ProjectType.MOD || projectType == ProjectType.MODPACK) && loader != ModLoader.ANY) {
                add(listOf("categories:${loader.apiValue}"))
            }
            if (!gameVersion.isNullOrBlank()) {
                add(listOf("versions:$gameVersion"))
            }
        }
        val facetsJson = JSONArray(facets.map { JSONArray(it) }).toString()
        api.search(
            query = query.trim(),
            facets = facetsJson,
            index = sortIndex.apiValue,
            offset = offset,
            limit = limit,
        )
    }

    suspend fun getProject(idOrSlug: String): Result<ProjectDetail> = safeCall {
        api.getProject(idOrSlug)
    }

    suspend fun getProjectVersions(
        idOrSlug: String,
        loader: ModLoader? = null,
        gameVersion: String? = null,
    ): Result<List<ModrinthVersion>> = safeCall {
        val loadersParam = loader?.takeIf { it != ModLoader.ANY }?.let {
            JSONArray(listOf(it.apiValue)).toString()
        }
        val versionsParam = gameVersion?.takeIf { it.isNotBlank() }?.let {
            JSONArray(listOf(it)).toString()
        }
        api.getProjectVersions(
            idOrSlug = idOrSlug,
            loaders = loadersParam,
            gameVersions = versionsParam,
        )
    }

    suspend fun getVersion(versionId: String): Result<ModrinthVersion> = safeCall {
        api.getVersion(versionId)
    }

    suspend fun getProjectsBatch(ids: List<String>): Result<List<ProjectDetail>> = safeCall {
        if (ids.isEmpty()) return@safeCall emptyList()
        val distinct = ids.distinct().take(100)
        api.getProjectsBatch(JSONArray(distinct).toString())
    }

    suspend fun getReleaseGameVersions(): Result<List<String>> = safeCall {
        val tags = cachedGameVersions ?: api.getGameVersions().also { cachedGameVersions = it }
        tags.filter { it.versionType == "release" }
            .map { it.version }
            .ifEmpty { FALLBACK_GAME_VERSIONS }
    }

    suspend fun identifyFilesByHash(hashes: List<String>): Result<Map<String, ModrinthVersion>> = safeCall {
        if (hashes.isEmpty()) return@safeCall emptyMap()
        val merged = mutableMapOf<String, ModrinthVersion>()
        hashes.distinct().chunked(100).forEach { chunk ->
            merged.putAll(api.getVersionsFromHashes(VersionFilesRequest(hashes = chunk, algorithm = "sha1")))
        }
        merged
    }

    suspend fun checkUpdatesByHash(
        hashes: List<String>,
        loaders: List<String>,
        gameVersions: List<String>,
    ): Result<Map<String, ModrinthVersion>> = safeCall {
        if (hashes.isEmpty()) return@safeCall emptyMap()
        val merged = mutableMapOf<String, ModrinthVersion>()
        hashes.distinct().chunked(100).forEach { chunk ->
            merged.putAll(
                api.getUpdatesFromHashes(
                    VersionFilesUpdateRequest(
                        hashes = chunk,
                        algorithm = "sha1",
                        loaders = loaders,
                        gameVersions = gameVersions,
                    ),
                ),
            )
        }
        merged
    }

    companion object {
        val FALLBACK_GAME_VERSIONS = listOf(
            "1.21.4", "1.21.3", "1.21.1", "1.21", "1.20.6", "1.20.4", "1.20.1", "1.19.4", "1.19.2", "1.18.2", "1.16.5",
        )
    }
}
