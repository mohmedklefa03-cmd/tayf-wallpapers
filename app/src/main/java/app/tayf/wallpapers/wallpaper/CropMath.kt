package app.tayf.wallpapers.wallpaper

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Pure geometry + pixel helpers (JVM unit-tested, no Android types). */
object CropMath {

    data class Rect(val left: Int, val top: Int, val width: Int, val height: Int)

    /**
     * Largest centred rectangle inside [srcW]×[srcH] that has exactly the
     * [dstW]:[dstH] aspect ratio (smart centre-crop to the device screen ratio).
     */
    fun centerCrop(srcW: Int, srcH: Int, dstW: Int, dstH: Int): Rect {
        require(srcW > 0 && srcH > 0 && dstW > 0 && dstH > 0)
        val srcRatio = srcW.toDouble() / srcH
        val dstRatio = dstW.toDouble() / dstH
        return if (srcRatio > dstRatio) {
            val w = (srcH * dstRatio).roundToInt().coerceIn(1, srcW)
            Rect((srcW - w) / 2, 0, w, srcH)
        } else {
            val h = (srcW / dstRatio).roundToInt().coerceIn(1, srcH)
            Rect(0, (srcH - h) / 2, srcW, h)
        }
    }

    /**
     * Power-of-two sample size so the decoded crop is still >= the target
     * dimensions (never decode below screen resolution, but avoid OOM on 8K files).
     */
    fun sampleSize(cropW: Int, cropH: Int, targetW: Int, targetH: Int): Int {
        var sample = 1
        while (cropW / (sample * 2) >= targetW && cropH / (sample * 2) >= targetH) sample *= 2
        return sample
    }

    /** Multiplies RGB by (1 - dim) keeping alpha. [dim] in 0..1. */
    fun dimPixel(argb: Int, dim: Float): Int {
        val k = 1f - dim.coerceIn(0f, 1f)
        val a = argb ushr 24 and 0xFF
        val r = ((argb shr 16 and 0xFF) * k).roundToInt()
        val g = ((argb shr 8 and 0xFF) * k).roundToInt()
        val b = ((argb and 0xFF) * k).roundToInt()
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    /**
     * Separable box blur over an ARGB pixel buffer (run 3× ≈ gaussian).
     * Used on a downscaled copy so it is fast on any Android 8+ device.
     */
    fun boxBlur(pixels: IntArray, w: Int, h: Int, radius: Int): IntArray {
        if (radius < 1) return pixels
        val tmp = IntArray(pixels.size)
        val out = IntArray(pixels.size)
        blurPass(pixels, tmp, w, h, radius, horizontal = true)
        blurPass(tmp, out, w, h, radius, horizontal = false)
        return out
    }

    private fun blurPass(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val lines = if (horizontal) h else w
        val len = if (horizontal) w else h
        for (line in 0 until lines) {
            var sa = 0; var sr = 0; var sg = 0; var sb = 0
            fun idx(i: Int): Int {
                val c = min(max(i, 0), len - 1)
                return if (horizontal) line * w + c else c * w + line
            }
            for (i in -r..r) {
                val p = src[idx(i)]
                sa += p ushr 24 and 0xFF; sr += p shr 16 and 0xFF; sg += p shr 8 and 0xFF; sb += p and 0xFF
            }
            val div = 2 * r + 1
            for (i in 0 until len) {
                dst[idx(i)] = ((sa / div) shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                val pOut = src[idx(i - r)]
                val pIn = src[idx(i + r + 1)]
                sa += (pIn ushr 24 and 0xFF) - (pOut ushr 24 and 0xFF)
                sr += (pIn shr 16 and 0xFF) - (pOut shr 16 and 0xFF)
                sg += (pIn shr 8 and 0xFF) - (pOut shr 8 and 0xFF)
                sb += (pIn and 0xFF) - (pOut and 0xFF)
            }
        }
    }
}
