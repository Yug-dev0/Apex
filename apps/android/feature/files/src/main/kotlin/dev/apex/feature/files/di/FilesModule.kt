package dev.apex.feature.files.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.apex.api.ApexHttp
import dev.apex.api.di.LoopbackClient
import dev.apex.api.generated.ApexEndpoints
import dev.apex.data.DriveRepository
import dev.apex.data.Invalidations
import dev.apex.data.UiCache
import dev.apex.data.upload.UploadCoordinator
import dev.apex.data.upload.UploadFailures
import dev.apex.engine.ApexEngine
import dev.apex.engine.bridge.AndroidDeviceConditions
import dev.apex.feature.files.AndroidPdfSource
import dev.apex.feature.files.AudioControls
import dev.apex.feature.files.AudioPlayer
import dev.apex.feature.files.Connectivity
import dev.apex.feature.files.ContentFiles
import dev.apex.feature.files.DocumentTreeReader
import dev.apex.feature.files.FilesPreferences
import dev.apex.feature.files.FilesRepository
import dev.apex.feature.files.ImportFailureLog
import dev.apex.feature.files.PdfOpener
import dev.apex.feature.files.SharedFilesPreferences
import dev.apex.feature.files.TreeReader
import dev.apex.feature.files.revokeSharedFile
import java.io.File
import javax.inject.Singleton
import okhttp3.OkHttpClient

@Module
@InstallIn(SingletonComponent::class)
object FilesModule {
    @Provides
    @Singleton
    fun preferences(@ApplicationContext context: Context): FilesPreferences = SharedFilesPreferences.create(context)

    @Provides
    @Singleton
    fun repository(
        api: ApexEndpoints,
        http: ApexHttp,
        drive: DriveRepository,
        invalidations: Invalidations,
        uiCache: UiCache
    ): FilesRepository =
        FilesRepository(api, http, drive, invalidations, uiCache)

    @Provides
    @Singleton
    fun connectivity(conditions: AndroidDeviceConditions): Connectivity = Connectivity { conditions.current().online }

    @Provides
    @Singleton
    fun contentFiles(@ApplicationContext context: Context, http: ApexHttp): ContentFiles =
        ContentFiles(http, File(context.cacheDir, "share"), onExpired = { file -> revokeSharedFile(context, file) })
            .also { it.prune(everything = true) }

    @Provides
    @Singleton
    fun failures(@ApplicationContext context: Context): ImportFailureLog = ImportFailureLog(File(context.filesDir, "apex/imports"))

    /** The shared [UploadCoordinator] (core/data) reports failures to Archivos' persisted log. */
    @Provides
    @Singleton
    fun uploadFailures(log: ImportFailureLog): UploadFailures = log

    @Provides
    fun pdfOpener(): PdfOpener = PdfOpener { file, onClose -> AndroidPdfSource(file, onClose) }

    @Provides
    fun treeReader(@ApplicationContext context: Context): TreeReader = DocumentTreeReader(context.contentResolver)

    @Provides
    @Singleton
    fun audio(@ApplicationContext context: Context, @LoopbackClient client: OkHttpClient, engine: ApexEngine): AudioControls =
        AudioPlayer(context, client, engine)
}
