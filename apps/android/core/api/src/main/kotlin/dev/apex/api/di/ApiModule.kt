package dev.apex.api.di

import android.content.Context
import coil3.ImageLoader
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.apex.api.ApexHttp
import dev.apex.api.BinaryEndpoints
import dev.apex.api.EngineEndpointProvider
import dev.apex.api.EventsClient
import dev.apex.api.apexImageLoader
import dev.apex.api.generated.ApexEndpoints
import dev.apex.api.loopbackOkHttp
import dev.apex.engine.ApexEngine
import javax.inject.Qualifier
import javax.inject.Singleton
import okhttp3.OkHttpClient

/** The OkHttp client bound to the loopback API (bearer token attached for the engine origin only). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class LoopbackClient

@Module
@InstallIn(SingletonComponent::class)
object ApiModule {
    @Provides
    @Singleton
    @LoopbackClient
    fun loopbackClient(engine: ApexEngine): OkHttpClient = loopbackOkHttp(engine)

    @Provides
    @Singleton
    fun apexHttp(@LoopbackClient client: OkHttpClient, engine: ApexEngine): ApexHttp = ApexHttp(client, EngineEndpointProvider(engine))

    @Provides
    @Singleton
    fun endpoints(http: ApexHttp): ApexEndpoints = ApexEndpoints(http)

    @Provides
    @Singleton
    fun binaryEndpoints(http: ApexHttp): BinaryEndpoints = BinaryEndpoints(http)

    @Provides
    @Singleton
    fun events(http: ApexHttp): EventsClient = EventsClient(http)

    @Provides
    @Singleton
    fun imageLoader(@ApplicationContext context: Context, http: ApexHttp, @LoopbackClient client: OkHttpClient): ImageLoader =
        apexImageLoader(context, http, client)
}
