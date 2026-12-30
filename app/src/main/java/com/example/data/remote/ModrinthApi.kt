package com.example.data.remote

import com.example.data.model.GameVersionTag
import com.example.data.model.ModrinthVersion
import com.example.data.model.ProjectDetail
import com.example.data.model.SearchResponse
import com.example.data.model.VersionFilesRequest
import com.example.data.model.VersionFilesUpdateRequest
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface ModrinthApi {
    @GET("search")
    suspend fun search(
        @Query("query") query: String,
        @Query("facets") facets: String,
        @Query("index") index: String,
        @Query("offset") offset: Int,
        @Query("limit") limit: Int = 20,
    ): SearchResponse

    @GET("project/{id}")
    suspend fun getProject(
        @Path("id") idOrSlug: String,
    ): ProjectDetail

    @GET("project/{id}/version")
    suspend fun getProjectVersions(
        @Path("id") idOrSlug: String,
        @Query("loaders") loaders: String? = null,
        @Query("game_versions") gameVersions: String? = null,
    ): List<ModrinthVersion>

    @GET("version/{id}")
    suspend fun getVersion(
        @Path("id") versionId: String,
    ): ModrinthVersion

    @GET("tag/game_version")
    suspend fun getGameVersions(): List<GameVersionTag>

    @POST("version_files")
    suspend fun getVersionsFromHashes(
        @Body body: VersionFilesRequest,
    ): Map<String, ModrinthVersion>

    @POST("version_files/update")
    suspend fun getUpdatesFromHashes(
        @Body body: VersionFilesUpdateRequest,
    ): Map<String, ModrinthVersion>

    @GET("projects")
    suspend fun getProjectsBatch(
        @Query("ids") idsJsonArray: String,
    ): List<ProjectDetail>
}
