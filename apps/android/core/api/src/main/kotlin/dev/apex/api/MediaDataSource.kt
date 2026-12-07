package dev.apex.api

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import dev.apex.engine.EngineState
import okhttp3.OkHttpClient

/**
 * Media3 data source for `apex://asset/<id>` URIs: resolved to the loopback `/content` route (Range
 * requests) at open time, with the token added by [LoopbackAuthInterceptor]. Use
 * `MediaItem.fromUri(ApexMediaUris.asset(id))` with `DefaultMediaSourceFactory(apexDataSourceFactory(...))`.
 */
object ApexMediaUris {
    const val SCHEME = "apex"

    fun asset(assetId: String): Uri = Uri.Builder().scheme(SCHEME).authority("asset").appendPath(assetId).build()
}

/** Pure resolution (JVM tested): returns the loopback URL or null when the URI is not ours. */
fun resolveApexMediaUri(uri: String, ready: EngineState.Ready?): String? {
    val prefix = "${ApexMediaUris.SCHEME}://asset/"
    if (!uri.startsWith(prefix)) return null
    val id = uri.removePrefix(prefix).substringBefore('?').substringBefore('#')
    val state = ready ?: throw ApiException.EngineUnavailable()
    return state.baseUrl + AssetPaths.content(id)
}

@OptIn(UnstableApi::class)
fun apexDataSourceFactory(client: OkHttpClient, current: () -> EngineState.Ready?): DataSource.Factory =
    ResolvingDataSource.Factory(OkHttpDataSource.Factory(client)) { spec: DataSpec ->
        resolveApexMediaUri(spec.uri.toString(), current())?.let { spec.withUri(Uri.parse(it)) } ?: spec
    }
