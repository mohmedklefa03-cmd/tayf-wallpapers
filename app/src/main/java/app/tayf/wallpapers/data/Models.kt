package app.tayf.wallpapers.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Locale

/** Minimum accepted resolution (tall flagship portrait). */
const val MIN_WIDTH = 1256
const val MIN_HEIGHT = 2808

@Serializable
data class Feed(
    val version: Int = 1,
    @SerialName("generated_at") val generatedAt: String = "",
    @SerialName("featured_id") val featuredId: String? = null,
    val categories: List<Category> = emptyList(),
    val wallpapers: List<Wallpaper> = emptyList(),
)

@Serializable
data class Category(
    val id: String,
    val title: String,
)

@Serializable
data class Wallpaper(
    val id: String,
    val title: String = "",
    val category: String = "",
    @SerialName("full_url") val fullUrl: String,
    @SerialName("thumb_url") val thumbUrl: String,
    val width: Int,
    val height: Int,
    @SerialName("file_size") val fileSize: Long = 0,
    val mime: String = "image/jpeg",
    @SerialName("dominant_color") val dominantColor: String = "#1A1F2E",
    val amoled: Boolean = false,
    val source: String = "",
    @SerialName("source_url") val sourceUrl: String? = null,
    val author: String = "",
    val license: String = "",
    val tags: List<String> = emptyList(),
    @SerialName("date_added") val dateAdded: String = "",
) {
    /** e.g. `1440 × 3200` (always Western digits so tabular numerals line up). */
    val resolutionLabel: String get() = "$width × $height"

    /** e.g. `1440 × 3200 · 2.4 MB`. */
    val badgeLabel: String
        get() = if (fileSize > 0) "$resolutionLabel · ${formatBytes(fileSize)}" else resolutionLabel

    val aspectRatio: Float get() = if (height > 0) width.toFloat() / height else 0.5f

    val dominantArgb: Long get() = parseHexColor(dominantColor)
}

/** Shared lenient JSON configuration for the feed. */
val FeedJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    explicitNulls = false
    coerceInputValues = true
}

object FeedParser {
    /**
     * Parses the feed and enforces the purity/quality contract on the client too:
     * only https URLs, only approved categories, only >= 1256×2808, no duplicate ids.
     */
    fun parse(raw: String): Feed {
        val feed = FeedJson.decodeFromString(Feed.serializer(), raw)
        val seen = HashSet<String>()
        val clean = feed.wallpapers.filter { w ->
            w.width >= MIN_WIDTH && w.height >= MIN_HEIGHT &&
                w.fullUrl.startsWith("https://") && w.thumbUrl.startsWith("https://") &&
                w.category in APPROVED_CATEGORIES &&
                seen.add(w.id)
        }
        return feed.copy(
            categories = feed.categories.filter { it.id in APPROVED_CATEGORIES }
                .ifEmpty { DEFAULT_CATEGORIES },
            wallpapers = clean,
        )
    }

    /** Featured "خلفية اليوم": the curated featured id, falling back to a stable daily rotation. */
    fun featured(feed: Feed, epochDay: Long): Wallpaper? {
        val list = feed.wallpapers
        if (list.isEmpty()) return null
        feed.featuredId?.let { id -> list.firstOrNull { it.id == id }?.let { return it } }
        val window = minOf(list.size, 30)
        return list[(epochDay % window).toInt()]
    }
}

val APPROVED_CATEGORIES = setOf("abstract", "amoled", "nature", "space", "cars")

val DEFAULT_CATEGORIES = listOf(
    Category("abstract", "تجريدي ومصنعي"),
    Category("amoled", "ألوان و AMOLED"),
    Category("nature", "طبيعة صامتة"),
    Category("space", "الفضاء والكون"),
    Category("cars", "سيارات"),
)

fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1 -> String.format(Locale.US, "%.0f KB", kb)
        else -> "$bytes B"
    }
}

/** Parses `#RRGGBB` / `#AARRGGBB` to an ARGB long; falls back to a neutral deep slate. */
fun parseHexColor(hex: String): Long {
    val h = hex.trim().removePrefix("#")
    return try {
        when (h.length) {
            6 -> 0xFF000000L or h.toLong(16)
            8 -> h.toLong(16)
            else -> 0xFF1A1F2EL
        }
    } catch (_: NumberFormatException) {
        0xFF1A1F2EL
    }
}
