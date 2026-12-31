package app.tayf.wallpapers.data

import android.content.Context
import app.tayf.wallpapers.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Result of a feed load: the feed plus whether it came from the network or a local cache. */
data class FeedResult(val feed: Feed, val fromNetwork: Boolean)

/**
 * Reads ONLY the single static JSON feed curated by the GitHub Action.
 * Network → disk cache (filesDir/feed.json) → bundled asset fallback.
 * No API keys, no third-party APIs, no accounts.
 */
class FeedRepository(private val context: Context) {

    private val cacheFile = File(context.filesDir, "feed.json")

    val http: OkHttpClient by lazy { sharedHttp(context) }

    suspend fun load(forceNetwork: Boolean = true): FeedResult = withContext(Dispatchers.IO) {
        if (forceNetwork) {
            for (url in listOf(BuildConfig.FEED_URL, BuildConfig.FEED_MIRROR_URL)) {
                try {
                    val raw = fetch(url)
                    val feed = FeedParser.parse(raw)
                    if (feed.wallpapers.isNotEmpty()) {
                        cacheFile.writeText(raw)
                        return@withContext FeedResult(feed, fromNetwork = true)
                    }
                } catch (_: Exception) {
                    // try next source
                }
            }
        }
        FeedResult(loadLocal(), fromNetwork = false)
    }

    /** Last cached feed, or the feed bundled in the APK at build time. */
    fun loadLocal(): Feed {
        runCatching {
            if (cacheFile.exists()) return FeedParser.parse(cacheFile.readText())
        }
        return runCatching {
            context.assets.open("wallpapers.json").bufferedReader().use { FeedParser.parse(it.readText()) }
        }.getOrElse { Feed(categories = DEFAULT_CATEGORIES) }
    }

    private fun fetch(url: String): String {
        val req = Request.Builder().url(url).header("Cache-Control", "no-cache").build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            return resp.body?.string() ?: throw IOException("empty body")
        }
    }

    companion object {
        @Volatile private var client: OkHttpClient? = null

        fun sharedHttp(context: Context): OkHttpClient = client ?: synchronized(this) {
            client ?: OkHttpClient.Builder()
                .cache(Cache(File(context.cacheDir, "http"), 64L * 1024 * 1024))
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    chain.proceed(
                        chain.request().newBuilder()
                            .header("User-Agent", "Tayf/${BuildConfig.VERSION_NAME} (Android)")
                            .build()
                    )
                }
                .build()
                .also { client = it }
        }
    }
}
