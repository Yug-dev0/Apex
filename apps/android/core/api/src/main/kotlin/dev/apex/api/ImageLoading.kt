package dev.apex.api

import android.content.Context
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.key.Keyer
import coil3.memory.MemoryCache
import coil3.network.NetworkFetcher
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.Options
import coil3.size.pxOrElse
import coil3.toUri

/**
 * Coil model for Apex images. Use it directly in `AsyncImage(model = ApexImage.thumbnail(id))`.
 * [etag] (`thumbnail_etag` from the timeline) is part of the cache key, so a regenerated thumbnail is
 * fetched again while unchanged ones are served from cache across engine restarts (the port changes).
 */
data class ApexImage(val assetId: String, val kind: Kind, val etag: String? = null) {
    enum class Kind { THUMBNAIL, PREVIEW, ORIGINAL }

    companion object {
        fun thumbnail(assetId: String, etag: String? = null) = ApexImage(assetId, Kind.THUMBNAIL, etag)

        fun preview(assetId: String) = ApexImage(assetId, Kind.PREVIEW)

        /** Full-resolution bytes (`/content`): the viewer's last progressive step; Telephoto subsamples it from disk cache. */
        fun original(assetId: String, etag: String? = null) = ApexImage(assetId, Kind.ORIGINAL, etag)
    }
}

/** Requested pixel size → `?size=` hint (thumbnails only). */
internal fun sizeHint(options: Options): ThumbnailSize {
    val width = options.size.width.pxOrElse { 0 }
    val height = options.size.height.pxOrElse { 0 }
    val longest = maxOf(width, height).takeIf { it > 0 } ?: ThumbnailSize.SMALL.px
    return ThumbnailSize.atLeast(longest)
}

internal fun cacheKey(image: ApexImage, size: ThumbnailSize?): String =
    listOfNotNull("apex", image.kind.name.lowercase(), image.assetId, size?.px?.toString(), image.etag).joinToString(":")

class ApexImageKeyer : Keyer<ApexImage> {
    override fun key(data: ApexImage, options: Options): String =
        cacheKey(data, if (data.kind == ApexImage.Kind.THUMBNAIL) sizeHint(options) else null)
}

/**
 * Resolves [ApexImage] to the loopback URL at fetch time (awaiting the engine) and delegates to Coil's
 * OkHttp network fetcher with a port-independent disk cache key. Thumbnails with an etag are immutable (the etag is
 * the stored thumbnail's id), so a disk-cache hit is served without waiting for the engine: on a cold start the cached
 * Fotos grid shows pixels before Python is up (§13 "cached Fotos grid with thumbnails").
 */
class ApexImageFetcher(
    private val image: ApexImage,
    private val options: Options,
    private val loader: ImageLoader,
    private val http: ApexHttp,
    private val network: NetworkFetcher.Factory
) : Fetcher {
    override suspend fun fetch() = run {
        val size = if (image.kind == ApexImage.Kind.THUMBNAIL) sizeHint(options) else null
        val key = cacheKey(image, size)
        if (image.kind == ApexImage.Kind.THUMBNAIL && image.etag != null) cached(key)?.let { return@run it }
        val path = when (image.kind) {
            ApexImage.Kind.THUMBNAIL -> AssetPaths.thumbnail(image.assetId)
            ApexImage.Kind.PREVIEW -> AssetPaths.preview(image.assetId)
            ApexImage.Kind.ORIGINAL -> AssetPaths.content(image.assetId)
        }
        val url = http.url(path, listOfNotNull(size?.let { "size" to it.px.toString() })).toString()
        val keyed = options.copy(diskCacheKey = key)
        val delegate = network.create(url.toUri(), keyed, loader) ?: error("network fetcher unavailable")
        delegate.fetch()
    }

    private fun cached(key: String): FetchResult? {
        if (!options.diskCachePolicy.readEnabled) return null
        val cache = loader.diskCache ?: return null
        val snapshot = cache.openSnapshot(key) ?: return null
        return SourceFetchResult(
            source = ImageSource(file = snapshot.data, fileSystem = cache.fileSystem, diskCacheKey = key, closeable = snapshot),
            mimeType = null,
            dataSource = DataSource.DISK
        )
    }

    class Factory(private val http: ApexHttp, private val network: NetworkFetcher.Factory) : Fetcher.Factory<ApexImage> {
        override fun create(data: ApexImage, options: Options, imageLoader: ImageLoader): Fetcher =
            ApexImageFetcher(data, options, imageLoader, http, network)
    }
}

/** App image loader: memory cache 20 % of the app heap, disk cache in `cacheDir/images`. */
fun apexImageLoader(context: Context, http: ApexHttp, client: okhttp3.OkHttpClient): ImageLoader {
    val network = OkHttpNetworkFetcherFactory(callFactory = { client })
    return ImageLoader.Builder(context)
        .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.20).build() }
        .diskCache { DiskCache.Builder().directory(context.cacheDir.resolve("images")).maxSizePercent(0.02).build() }
        .components {
            add(ApexImageKeyer())
            add(ApexImageFetcher.Factory(http, network))
        }
        .build()
}
