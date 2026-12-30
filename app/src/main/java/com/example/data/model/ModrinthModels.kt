package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

enum class ProjectType(
    val apiValue: String,
    val label: String,
    val subfolder: String,
) {
    MOD("mod", "Mods", "mods"),
    MODPACK("modpack", "Modpacks", ""),
    RESOURCEPACK("resourcepack", "Resource Packs", "resourcepacks"),
    SHADER("shader", "Shaders", "shaderpacks");

    companion object {
        fun fromApi(value: String?): ProjectType =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) } ?: MOD
    }
}

enum class ModLoader(val apiValue: String, val label: String) {
    ANY("", "All Loaders"),
    FABRIC("fabric", "Fabric"),
    FORGE("forge", "Forge"),
    NEOFORGE("neoforge", "NeoForge"),
    QUILT("quilt", "Quilt");

    companion object {
        fun fromApi(value: String?): ModLoader =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) && it != ANY } ?: FABRIC
    }
}

enum class SortIndex(val apiValue: String, val label: String) {
    RELEVANCE("relevance", "Relevance"),
    DOWNLOADS("downloads", "Downloads"),
    UPDATED("updated", "Updated"),
    NEWEST("newest", "Newest"),
    FOLLOWS("follows", "Follows"),
}

enum class FolderRole(val label: String, val description: String) {
    INSTANCE_ROOT(".minecraft Root", "Routes mods, packs & shaders automatically"),
    MODS_ONLY("mods/ Folder", "Installs all mods directly here"),
    RESOURCEPACKS_ONLY("resourcepacks/ Folder", "Installs resource packs directly here"),
    SHADERPACKS_ONLY("shaderpacks/ Folder", "Installs shaders directly here");

    companion object {
        fun fromName(name: String?): FolderRole =
            entries.firstOrNull { it.name == name } ?: INSTANCE_ROOT
    }
}

@JsonClass(generateAdapter = true)
data class SearchResponse(
    val hits: List<SearchHit> = emptyList(),
    val offset: Int = 0,
    val limit: Int = 20,
    @Json(name = "total_hits") val totalHits: Int = 0,
)

@JsonClass(generateAdapter = true)
data class SearchHit(
    @Json(name = "project_id") val projectId: String = "",
    @Json(name = "project_type") val projectType: String = "mod",
    val slug: String = "",
    val author: String = "",
    val title: String = "",
    val description: String = "",
    val categories: List<String> = emptyList(),
    @Json(name = "display_categories") val displayCategories: List<String> = emptyList(),
    val versions: List<String> = emptyList(),
    val downloads: Long = 0,
    val follows: Long = 0,
    @Json(name = "icon_url") val iconUrl: String? = null,
    @Json(name = "date_modified") val dateModified: String = "",
    @Json(name = "latest_version") val latestVersion: String? = null,
    @Json(name = "client_side") val clientSide: String? = null,
    @Json(name = "server_side") val serverSide: String? = null,
    val gallery: List<String> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class ProjectDetail(
    val id: String = "",
    val slug: String = "",
    @Json(name = "project_type") val projectType: String = "mod",
    val title: String = "",
    val description: String = "",
    val body: String = "",
    val categories: List<String> = emptyList(),
    val loaders: List<String> = emptyList(),
    @Json(name = "game_versions") val gameVersions: List<String> = emptyList(),
    val downloads: Long = 0,
    val followers: Long = 0,
    @Json(name = "icon_url") val iconUrl: String? = null,
    @Json(name = "client_side") val clientSide: String? = null,
    @Json(name = "server_side") val serverSide: String? = null,
    val license: ProjectLicense? = null,
    val gallery: List<ProjectGalleryItem> = emptyList(),
    val updated: String = "",
    @Json(name = "source_url") val sourceUrl: String? = null,
    @Json(name = "wiki_url") val wikiUrl: String? = null,
    @Json(name = "issues_url") val issuesUrl: String? = null,
)

@JsonClass(generateAdapter = true)
data class ProjectLicense(
    val id: String? = null,
    val name: String? = null,
    val url: String? = null,
)

@JsonClass(generateAdapter = true)
data class ProjectGalleryItem(
    val url: String = "",
    val featured: Boolean = false,
    val title: String? = null,
    val description: String? = null,
)

@JsonClass(generateAdapter = true)
data class ModrinthVersion(
    val id: String = "",
    @Json(name = "project_id") val projectId: String = "",
    val name: String = "",
    @Json(name = "version_number") val versionNumber: String = "",
    val changelog: String? = null,
    @Json(name = "date_published") val datePublished: String = "",
    val downloads: Long = 0,
    @Json(name = "version_type") val versionType: String = "release",
    @Json(name = "game_versions") val gameVersions: List<String> = emptyList(),
    val loaders: List<String> = emptyList(),
    val files: List<VersionFile> = emptyList(),
    val dependencies: List<VersionDependency> = emptyList(),
) {
    fun primaryFile(): VersionFile? = files.firstOrNull { it.primary } ?: files.firstOrNull()
}

@JsonClass(generateAdapter = true)
data class VersionFile(
    val hashes: FileHashes = FileHashes(),
    val url: String = "",
    val filename: String = "",
    val primary: Boolean = false,
    val size: Long = 0,
)

@JsonClass(generateAdapter = true)
data class FileHashes(
    val sha1: String? = null,
    val sha512: String? = null,
)

@JsonClass(generateAdapter = true)
data class VersionDependency(
    @Json(name = "version_id") val versionId: String? = null,
    @Json(name = "project_id") val projectId: String? = null,
    @Json(name = "file_name") val fileName: String? = null,
    @Json(name = "dependency_type") val dependencyType: String = "required",
)

@JsonClass(generateAdapter = true)
data class GameVersionTag(
    val version: String = "",
    @Json(name = "version_type") val versionType: String = "release",
    val date: String = "",
    val major: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class VersionFilesRequest(
    val hashes: List<String>,
    val algorithm: String = "sha1",
)

@JsonClass(generateAdapter = true)
data class VersionFilesUpdateRequest(
    val hashes: List<String>,
    val algorithm: String = "sha1",
    val loaders: List<String>,
    @Json(name = "game_versions") val gameVersions: List<String>,
)

@JsonClass(generateAdapter = true)
data class MrpackManifest(
    val formatVersion: Int = 1,
    val game: String = "minecraft",
    val versionId: String = "",
    val name: String = "",
    val summary: String? = null,
    val files: List<MrpackFile> = emptyList(),
    val dependencies: Map<String, String> = emptyMap(),
)

@JsonClass(generateAdapter = true)
data class MrpackFile(
    val path: String = "",
    val hashes: FileHashes = FileHashes(),
    val env: MrpackEnv? = null,
    val downloads: List<String> = emptyList(),
    val fileSize: Long = 0,
)

@JsonClass(generateAdapter = true)
data class MrpackEnv(
    val client: String = "required",
    val server: String = "required",
)
