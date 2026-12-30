package com.example

import android.app.Application
import com.example.core.InstallerEngine
import com.example.core.SafFolderManager
import com.example.data.local.LocalRepository
import com.example.data.local.MojoDatabase
import com.example.data.remote.ModrinthApi
import com.example.data.remote.ModrinthRepository
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class AppContainer(app: Application) {
    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val userAgentInterceptor = Interceptor { chain ->
        val req = chain.request().newBuilder()
            .header("User-Agent", "MojoDrop/1.0 (android; modrinth-companion)")
            .build()
        chain.proceed(req)
    }

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(userAgentInterceptor)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val modrinthApi: ModrinthApi = Retrofit.Builder()
        .baseUrl("https://api.modrinth.com/v2/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(ModrinthApi::class.java)

    val modrinthRepository = ModrinthRepository(modrinthApi)

    private val database = MojoDatabase.getInstance(app)
    val localRepository = LocalRepository(
        shortcutDao = database.folderShortcutDao(),
        installedDao = database.installedEntryDao(),
        recordDao = database.downloadRecordDao(),
    )

    val safFolderManager = SafFolderManager(app)

    val installerEngine = InstallerEngine(
        context = app,
        okHttpClient = okHttpClient,
        moshi = moshi,
        modrinthRepo = modrinthRepository,
        localRepo = localRepository,
        safManager = safFolderManager,
    )
}

class MojoDropApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
