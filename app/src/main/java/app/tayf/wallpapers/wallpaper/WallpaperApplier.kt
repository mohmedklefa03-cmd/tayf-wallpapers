package app.tayf.wallpapers.wallpaper

import android.app.WallpaperManager
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.DisplayMetrics
import android.view.WindowManager
import app.tayf.wallpapers.data.FeedRepository
import app.tayf.wallpapers.data.Wallpaper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.IOException

enum class ApplyTarget(val label: String) {
    HOME("الشاشة الرئيسية"),
    LOCK("شاشة القفل"),
    BOTH("الاثنان معًا"),
}

/** Home-screen readability tweaks chosen in Preview (0..1 each). */
data class HomeTweaks(val blur: Float = 0f, val dim: Float = 0f, val keepLockSharp: Boolean = true) {
    val isIdentity: Boolean get() = blur <= 0.01f && dim <= 0.01f
}

/**
 * Downloads the FULL original file (never the thumbnail), smart centre-crops it
 * to the exact device screen ratio and applies it with WallpaperManager flags.
 */
class WallpaperApplier(private val context: Context) {

    private val http get() = FeedRepository.sharedHttp(context)
    private val originals = File(context.cacheDir, "originals").apply { mkdirs() }

    /** Full-resolution original, cached on disk so re-applying / saving is instant. */
    suspend fun downloadOriginal(w: Wallpaper): File = withContext(Dispatchers.IO) {
        val ext = if (w.mime.contains("png")) "png" else "jpg"
        val file = File(originals, "${w.id}.$ext")
        if (file.exists() && file.length() > 0) return@withContext file
        val tmp = File(originals, "${w.id}.part")
        http.newCall(Request.Builder().url(w.fullUrl).build()).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            val body = resp.body ?: throw IOException("empty body")
            tmp.outputStream().use { out -> body.byteStream().copyTo(out) }
        }
        if (!tmp.renameTo(file)) throw IOException("cache write failed")
        trimCache()
        file
    }

    suspend fun apply(w: Wallpaper, target: ApplyTarget, tweaks: HomeTweaks = HomeTweaks()) =
        withContext(Dispatchers.IO) {
            val file = downloadOriginal(w)
            val (screenW, screenH) = screenSize()
            val sharp = decodeCropped(file, screenW, screenH)
            val wm = WallpaperManager.getInstance(context)
            try {
                when (target) {
                    ApplyTarget.HOME -> {
                        val home = processed(sharp, tweaks)
                        wm.setBitmap(home, null, true, WallpaperManager.FLAG_SYSTEM)
                        if (home !== sharp) home.recycle()
                    }
                    ApplyTarget.LOCK -> {
                        val lock = if (tweaks.keepLockSharp) sharp else processed(sharp, tweaks)
                        wm.setBitmap(lock, null, true, WallpaperManager.FLAG_LOCK)
                        if (lock !== sharp) lock.recycle()
                    }
                    ApplyTarget.BOTH -> {
                        if (tweaks.isIdentity || !tweaks.keepLockSharp) {
                            val both = processed(sharp, tweaks)
                            wm.setBitmap(both, null, true, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
                            if (both !== sharp) both.recycle()
                        } else {
                            // Home gets the readability tweaks, lock stays razor-sharp.
                            val home = processed(sharp, tweaks)
                            wm.setBitmap(home, null, true, WallpaperManager.FLAG_SYSTEM)
                            wm.setBitmap(sharp, null, true, WallpaperManager.FLAG_LOCK)
                            if (home !== sharp) home.recycle()
                        }
                    }
                }
            } finally {
                sharp.recycle()
            }
        }

    /** Saves the untouched full-resolution original into the gallery (Pictures/Tayf). */
    suspend fun saveToGallery(w: Wallpaper): String = withContext(Dispatchers.IO) {
        val file = downloadOriginal(w)
        val isPng = w.mime.contains("png")
        val name = "Tayf_${w.id}_${w.width}x${w.height}.${if (isPng) "png" else "jpg"}"
        val mime = if (isPng) "image/png" else "image/jpeg"
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, mime)
            put(MediaStore.Images.Media.WIDTH, w.width)
            put(MediaStore.Images.Media.HEIGHT, w.height)
            put(MediaStore.Images.Media.DESCRIPTION, "${w.author} · ${w.source} · ${w.sourceUrl ?: ""}")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Tayf")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Tayf")
                dir.mkdirs()
                @Suppress("DEPRECATION")
                put(MediaStore.Images.Media.DATA, File(dir, name).absolutePath)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("MediaStore insert failed")
        try {
            resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
                ?: throw IOException("open stream failed")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            }
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
        name
    }

    /** Physical screen size in portrait, via WindowMetrics on Android 11+. */
    fun screenSize(): Pair<Int, Int> {
        val wm = context.getSystemService(WindowManager::class.java)
        val (w, h) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = wm.maximumWindowMetrics.bounds
            b.width() to b.height()
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(dm)
            dm.widthPixels to dm.heightPixels
        }
        return minOf(w, h) to maxOf(w, h)
    }

    private fun decodeCropped(file: File, screenW: Int, screenH: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val srcW = bounds.outWidth
        val srcH = bounds.outHeight
        if (srcW <= 0 || srcH <= 0) throw IOException("invalid image")
        val crop = CropMath.centerCrop(srcW, srcH, screenW, screenH)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = CropMath.sampleSize(crop.width, crop.height, screenW, screenH)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val region = Rect(crop.left, crop.top, crop.left + crop.width, crop.top + crop.height)
        val decoded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            BitmapRegionDecoder.newInstance(file.absolutePath).decodeRegion(region, opts)
        } else {
            @Suppress("DEPRECATION")
            BitmapRegionDecoder.newInstance(file.absolutePath, false)!!.decodeRegion(region, opts)
        } ?: throw IOException("decode failed")
        if (decoded.width == screenW && decoded.height == screenH) return decoded
        val scaled = Bitmap.createScaledBitmap(decoded, screenW, screenH, true)
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }

    /** Applies optional dim + blur for home-screen icon readability. */
    private fun processed(src: Bitmap, t: HomeTweaks): Bitmap {
        if (t.isIdentity) return src
        val w = src.width
        val h = src.height
        var out: Bitmap = src.copy(Bitmap.Config.ARGB_8888, true)
        if (t.blur > 0.01f) {
            // Blur a downscaled copy then upscale: fast and smooth on any device.
            val factor = 6
            val sw = (w / factor).coerceAtLeast(1)
            val sh = (h / factor).coerceAtLeast(1)
            val small = Bitmap.createScaledBitmap(out, sw, sh, true)
            val px = IntArray(sw * sh)
            small.getPixels(px, 0, sw, 0, 0, sw, sh)
            val radius = (1 + t.blur * 7).toInt()
            var blurred = px
            repeat(3) { blurred = CropMath.boxBlur(blurred, sw, sh, radius) }
            small.setPixels(blurred, 0, sw, 0, 0, sw, sh)
            out.recycle()
            out = Bitmap.createScaledBitmap(small, w, h, true).copy(Bitmap.Config.ARGB_8888, true)
            small.recycle()
        }
        if (t.dim > 0.01f) {
            val canvas = android.graphics.Canvas(out)
            canvas.drawColor(((t.dim.coerceIn(0f, 0.8f) * 255).toInt() shl 24))
        }
        return out
    }

    private fun trimCache(maxBytes: Long = 400L * 1024 * 1024) {
        val files = originals.listFiles()?.sortedBy { it.lastModified() } ?: return
        var total = files.sumOf { it.length() }
        for (f in files) {
            if (total <= maxBytes) break
            total -= f.length()
            f.delete()
        }
    }
}
