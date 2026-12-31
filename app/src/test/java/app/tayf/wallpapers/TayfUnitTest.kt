package app.tayf.wallpapers

import app.tayf.wallpapers.data.AutoChangePicker
import app.tayf.wallpapers.data.AutoChangeSettings
import app.tayf.wallpapers.data.AutoInterval
import app.tayf.wallpapers.data.DEFAULT_CATEGORIES
import app.tayf.wallpapers.data.FeedParser
import app.tayf.wallpapers.data.MIN_HEIGHT
import app.tayf.wallpapers.data.MIN_WIDTH
import app.tayf.wallpapers.data.SOURCE_FAVORITES
import app.tayf.wallpapers.data.Wallpaper
import app.tayf.wallpapers.data.formatBytes
import app.tayf.wallpapers.data.parseHexColor
import app.tayf.wallpapers.wallpaper.CropMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TayfUnitTest {

    private fun sampleWallpaper(
        id: String = "w1",
        category: String = "abstract",
        width: Int = MIN_WIDTH,
        height: Int = MIN_HEIGHT,
        fileSize: Long = 2_516_582L,
        amoled: Boolean = false,
    ) = Wallpaper(
        id = id,
        title = "تجريبي",
        category = category,
        fullUrl = "https://w.wallhaven.cc/full/00/$id.jpg",
        thumbUrl = "https://th.wallhaven.cc/orig/00/$id.jpg",
        width = width,
        height = height,
        fileSize = fileSize,
        amoled = amoled,
    )

    @Test
    fun feedParserEnforcesPurityAndResolution() {
        val raw = """
            {
              "version": 1,
              "featured_id": "good-2",
              "categories": [{"id": "bad", "title": "مرفوض"}],
              "wallpapers": [
                {"id": "good-1", "category": "abstract", "full_url": "https://example.com/1.jpg", "thumb_url": "https://example.com/t1.jpg", "width": 1256, "height": 2808},
                {"id": "good-2", "category": "space", "full_url": "https://example.com/2.jpg", "thumb_url": "https://example.com/t2.jpg", "width": 1440, "height": 3200},
                {"id": "good-1", "category": "abstract", "full_url": "https://example.com/dup.jpg", "thumb_url": "https://example.com/tdup.jpg", "width": 1440, "height": 3200},
                {"id": "small-w", "category": "nature", "full_url": "https://example.com/sw.jpg", "thumb_url": "https://example.com/tsw.jpg", "width": 1255, "height": 2808},
                {"id": "small-h", "category": "nature", "full_url": "https://example.com/sh.jpg", "thumb_url": "https://example.com/tsh.jpg", "width": 1256, "height": 2807},
                {"id": "http-only", "category": "amoled", "full_url": "http://example.com/h.jpg", "thumb_url": "https://example.com/th.jpg", "width": 1440, "height": 3200},
                {"id": "bad-cat", "category": "anime", "full_url": "https://example.com/a.jpg", "thumb_url": "https://example.com/ta.jpg", "width": 1440, "height": 3200}
              ]
            }
        """.trimIndent()

        val feed = FeedParser.parse(raw)
        assertEquals(listOf("good-1", "good-2"), feed.wallpapers.map { it.id })
        assertEquals(DEFAULT_CATEGORIES, feed.categories)
        assertEquals("good-2", FeedParser.featured(feed, epochDay = 0)?.id)
    }

    @Test
    fun featuredFallsBackDeterministically() {
        val raw = """
            {
              "version": 1,
              "featured_id": "missing",
              "wallpapers": [
                {"id": "a", "category": "abstract", "full_url": "https://example.com/a.jpg", "thumb_url": "https://example.com/ta.jpg", "width": 1440, "height": 3200},
                {"id": "b", "category": "space", "full_url": "https://example.com/b.jpg", "thumb_url": "https://example.com/tb.jpg", "width": 1440, "height": 3200}
              ]
            }
        """.trimIndent()
        val feed = FeedParser.parse(raw)
        assertEquals("a", FeedParser.featured(feed, epochDay = 10)?.id)
        assertEquals("b", FeedParser.featured(feed, epochDay = 11)?.id)
    }

    @Test
    fun badgeFormattingAndHexColorWork() {
        val w = sampleWallpaper(width = 1440, height = 3200, fileSize = 2_516_582L)
        assertEquals("1440 × 3200 · 2.4 MB", w.badgeLabel)
        assertEquals("1440 × 3200", w.copy(fileSize = 0).badgeLabel)
        assertEquals("0 B", formatBytes(0))
        assertEquals("512 KB", formatBytes(512 * 1024L))
        assertEquals(0xFF0A1B2CL, parseHexColor("#0A1B2C"))
        assertEquals(0x80112233L, parseHexColor("80112233"))
        assertEquals(0xFF1A1F2EL, parseHexColor("invalid"))
    }

    @Test
    fun cropMathCenterCropAndSampleSize() {
        // Wide source into tall target crops horizontally and centres.
        val wide = CropMath.centerCrop(srcW = 3000, srcH = 4000, dstW = 1080, dstH = 2400)
        assertEquals(4000, wide.height)
        assertEquals(1800, wide.width)
        assertEquals(600, wide.left)
        assertEquals(0, wide.top)

        // Tall source into less-tall target crops vertically and centres.
        val tall = CropMath.centerCrop(srcW = 1440, srcH = 4000, dstW = 1080, dstH = 2000)
        assertEquals(1440, tall.width)
        assertEquals(2667, tall.height)
        assertEquals(0, tall.left)
        assertEquals(666, tall.top)

        // Sample size stays power of two and never drops below target.
        assertEquals(4, CropMath.sampleSize(cropW = 4800, cropH = 9600, targetW = 1080, targetH = 2200))
        assertEquals(1, CropMath.sampleSize(cropW = 1440, cropH = 3200, targetW = 1080, targetH = 2400))
    }

    @Test
    fun cropMathDimAndBlur() {
        val dimmed = CropMath.dimPixel(0xFFFF8040.toInt(), dim = 0.5f)
        assertEquals(0xFF, dimmed ushr 24 and 0xFF)
        assertEquals(128, dimmed shr 16 and 0xFF)
        assertEquals(64, dimmed shr 8 and 0xFF)
        assertEquals(32, dimmed and 0xFF)

        val pixels = IntArray(9) { 0xFF000000.toInt() }
        pixels[4] = 0xFFFFFFFF.toInt()
        val blurred = CropMath.boxBlur(pixels, 3, 3, radius = 1)
        val centerR = blurred[4] shr 16 and 0xFF
        assertTrue("Expected softened centre pixel, got $centerR", centerR in 1..200)
    }

    @Test
    fun autoChangePickerRespectsSourceAmoledAndLastId() {
        val fav1 = sampleWallpaper(id = "f1", category = "nature", amoled = false)
        val fav2 = sampleWallpaper(id = "f2", category = "amoled", amoled = true)
        val feedItem = sampleWallpaper(id = "c1", category = "space", amoled = false)
        val feed = listOf(fav1, fav2, feedItem)

        val favAmoled = AutoChangeSettings(
            interval = AutoInterval.DAILY,
            source = SOURCE_FAVORITES,
            preferAmoled = true,
        )
        assertEquals(listOf("f2"), AutoChangePicker.candidates(favAmoled, feed, listOf(fav1, fav2)).map { it.id })

        // When no AMOLED items match, gracefully fall back to the full category pool.
        val spaceAmoled = favAmoled.copy(source = "space")
        assertEquals(listOf("c1"), AutoChangePicker.candidates(spaceAmoled, feed, listOf(fav1)).map { it.id })

        // Avoid repeating lastId when alternatives exist.
        val picked = AutoChangePicker.pick(listOf(fav1, fav2), lastId = "f1", random = Random(42))
        assertNotNull(picked)
        assertEquals("f2", picked?.id)

        assertNull(AutoChangePicker.pick(emptyList(), lastId = null, random = Random(42)))
    }
}
