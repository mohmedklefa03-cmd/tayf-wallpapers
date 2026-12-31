package app.tayf.wallpapers.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * 100% custom monoline icon set (1.7px stroke on a 24 grid, round caps/joins).
 * No system emojis, no Material icon font.
 */
object TayfIcons {

    private fun icon(name: String, filled: Boolean = false, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = if (filled) SolidColor(Color.White) else null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = block,
            )
        }.build()

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx - r, cy)
        arcToRelative(r, r, 0f, true, true, 2 * r, 0f)
        arcToRelative(r, r, 0f, true, true, -2 * r, 0f)
        close()
    }

    private fun PathBuilder.roundRect(l: Float, t: Float, r: Float, b: Float, rad: Float) {
        moveTo(l + rad, t)
        lineTo(r - rad, t)
        arcTo(rad, rad, 0f, false, true, r, t + rad)
        lineTo(r, b - rad)
        arcTo(rad, rad, 0f, false, true, r - rad, b)
        lineTo(l + rad, b)
        arcTo(rad, rad, 0f, false, true, l, b - rad)
        lineTo(l, t + rad)
        arcTo(rad, rad, 0f, false, true, l + rad, t)
        close()
    }

    private fun PathBuilder.heartShape() {
        moveTo(12f, 20.3f)
        curveTo(7f, 16.6f, 3.5f, 13.4f, 3.5f, 9.3f)
        curveTo(3.5f, 6.6f, 5.6f, 4.6f, 8.1f, 4.6f)
        curveTo(9.7f, 4.6f, 11.1f, 5.4f, 12f, 6.7f)
        curveTo(12.9f, 5.4f, 14.3f, 4.6f, 15.9f, 4.6f)
        curveTo(18.4f, 4.6f, 20.5f, 6.6f, 20.5f, 9.3f)
        curveTo(20.5f, 13.4f, 17f, 16.6f, 12f, 20.3f)
        close()
    }

    /** اليوم — a rising sun over the horizon. */
    val Today = icon("Today") {
        moveTo(7f, 16f)
        arcTo(5f, 5f, 0f, false, true, 17f, 16f)
        moveTo(3f, 19.5f); lineTo(21f, 19.5f)
        moveTo(12f, 4f); lineTo(12f, 6.5f)
        moveTo(5.2f, 8.2f); lineTo(6.9f, 9.9f)
        moveTo(18.8f, 8.2f); lineTo(17.1f, 9.9f)
        moveTo(2.8f, 15f); lineTo(4.6f, 15f)
        moveTo(19.4f, 15f); lineTo(21.2f, 15f)
    }

    /** المجموعات — staggered masonry tiles. */
    val Collections = icon("Collections") {
        roundRect(4f, 4f, 11f, 13f, 2f)
        roundRect(13f, 4f, 20f, 9f, 2f)
        roundRect(4f, 15f, 11f, 20f, 2f)
        roundRect(13f, 11f, 20f, 20f, 2f)
    }

    val Heart = icon("Heart") { heartShape() }
    val HeartFilled = icon("HeartFilled", filled = true) { heartShape() }

    /** الإعدادات — tuning sliders. */
    val Settings = icon("Settings") {
        moveTo(4f, 7f); lineTo(20f, 7f)
        moveTo(4f, 12f); lineTo(20f, 12f)
        moveTo(4f, 17f); lineTo(20f, 17f)
        circle(15f, 7f, 2f)
        circle(9f, 12f, 2f)
        circle(16f, 17f, 2f)
    }

    /** Back arrow, pointing right for RTL. */
    val Back = icon("Back") {
        moveTo(5f, 12f); lineTo(19f, 12f)
        moveTo(13f, 6f); lineTo(19f, 12f); lineTo(13f, 18f)
    }

    val Download = icon("Download") {
        moveTo(12f, 4f); lineTo(12f, 15f)
        moveTo(7.5f, 10.5f); lineTo(12f, 15f); lineTo(16.5f, 10.5f)
        moveTo(4.5f, 16.5f); lineTo(4.5f, 18f)
        arcTo(2f, 2f, 0f, false, false, 6.5f, 20f)
        lineTo(17.5f, 20f)
        arcTo(2f, 2f, 0f, false, false, 19.5f, 18f)
        lineTo(19.5f, 16.5f)
    }

    /** Apply — a phone outline with a landscape inside. */
    val Apply = icon("Apply") {
        roundRect(6f, 2.5f, 18f, 21.5f, 3f)
        moveTo(6.5f, 16f); lineTo(10f, 12f); lineTo(12.5f, 14.5f); lineTo(14.5f, 12.5f); lineTo(17.5f, 15.5f)
        circle(14.5f, 7.5f, 1.3f)
    }

    val Info = icon("Info") {
        circle(12f, 12f, 8.5f)
        moveTo(12f, 11f); lineTo(12f, 16.5f)
        moveTo(12f, 7.6f); lineTo(12f, 7.7f)
    }

    val Lock = icon("Lock") {
        roundRect(5f, 10.5f, 19f, 20.5f, 2.5f)
        moveTo(8f, 10.5f); lineTo(8f, 8f)
        arcTo(4f, 4f, 0f, false, true, 16f, 8f)
        lineTo(16f, 10.5f)
        moveTo(12f, 14.5f); lineTo(12f, 16.5f)
    }

    val Home = icon("Home") {
        moveTo(4f, 11f); lineTo(12f, 4f); lineTo(20f, 11f)
        moveTo(6f, 9.5f); lineTo(6f, 19f)
        arcTo(1f, 1f, 0f, false, false, 7f, 20f)
        lineTo(17f, 20f)
        arcTo(1f, 1f, 0f, false, false, 18f, 19f)
        lineTo(18f, 9.5f)
        moveTo(10f, 20f); lineTo(10f, 15f); lineTo(14f, 15f); lineTo(14f, 20f)
    }

    /** Both screens — two overlapping phones. */
    val Both = icon("Both") {
        roundRect(3.5f, 5f, 12.5f, 20f, 2.5f)
        moveTo(12.5f, 4f); lineTo(18f, 4f)
        arcTo(2.5f, 2.5f, 0f, false, true, 20.5f, 6.5f)
        lineTo(20.5f, 16.5f)
        arcTo(2.5f, 2.5f, 0f, false, true, 18f, 19f)
        lineTo(15.5f, 19f)
    }

    val Eye = icon("Eye") {
        moveTo(2.5f, 12f)
        curveTo(5f, 7f, 8.5f, 5f, 12f, 5f)
        curveTo(15.5f, 5f, 19f, 7f, 21.5f, 12f)
        curveTo(19f, 17f, 15.5f, 19f, 12f, 19f)
        curveTo(8.5f, 19f, 5f, 17f, 2.5f, 12f)
        close()
        circle(12f, 12f, 3f)
    }

    val Close = icon("Close") {
        moveTo(6f, 6f); lineTo(18f, 18f)
        moveTo(18f, 6f); lineTo(6f, 18f)
    }

    val Refresh = icon("Refresh") {
        moveTo(19.5f, 12f)
        arcTo(7.5f, 7.5f, 0f, true, true, 17.3f, 6.7f)
        moveTo(19.5f, 3.5f); lineTo(19.5f, 7.5f); lineTo(15.5f, 7.5f)
    }

    val WifiOff = icon("WifiOff") {
        moveTo(2.5f, 9f)
        curveTo(7.5f, 4.5f, 16.5f, 4.5f, 21.5f, 9f)
        moveTo(5.5f, 12.5f)
        curveTo(9f, 9.5f, 15f, 9.5f, 18.5f, 12.5f)
        moveTo(8.8f, 15.8f)
        curveTo(10.6f, 14.4f, 13.4f, 14.4f, 15.2f, 15.8f)
        moveTo(12f, 19.2f); lineTo(12f, 19.3f)
        moveTo(4f, 3.5f); lineTo(20f, 20.5f)
    }

    val Check = icon("Check") {
        moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7f)
    }

    /** AMOLED — crescent moon. */
    val Moon = icon("Moon") {
        moveTo(19.5f, 14.5f)
        arcTo(8f, 8f, 0f, true, true, 9.5f, 4.5f)
        arcTo(6.2f, 6.2f, 0f, false, false, 19.5f, 14.5f)
        close()
    }

    val ExternalLink = icon("ExternalLink") {
        moveTo(14f, 4f); lineTo(20f, 4f); lineTo(20f, 10f)
        moveTo(20f, 4f); lineTo(11f, 13f)
        moveTo(18f, 14f); lineTo(18f, 18f)
        arcTo(2f, 2f, 0f, false, true, 16f, 20f)
        lineTo(6f, 20f)
        arcTo(2f, 2f, 0f, false, true, 4f, 18f)
        lineTo(4f, 8f)
        arcTo(2f, 2f, 0f, false, true, 6f, 6f)
        lineTo(10f, 6f)
    }

    val Sparkle = icon("Sparkle") {
        moveTo(12f, 3f)
        curveTo(12.6f, 8.4f, 15.6f, 11.4f, 21f, 12f)
        curveTo(15.6f, 12.6f, 12.6f, 15.6f, 12f, 21f)
        curveTo(11.4f, 15.6f, 8.4f, 12.6f, 3f, 12f)
        curveTo(8.4f, 11.4f, 11.4f, 8.4f, 12f, 3f)
        close()
    }

    val Trash = icon("Trash") {
        moveTo(4.5f, 7f); lineTo(19.5f, 7f)
        moveTo(9.5f, 7f); lineTo(9.5f, 4.5f); lineTo(14.5f, 4.5f); lineTo(14.5f, 7f)
        moveTo(6.5f, 7f); lineTo(7.5f, 19f)
        arcTo(1.5f, 1.5f, 0f, false, false, 9f, 20.5f)
        lineTo(15f, 20.5f)
        arcTo(1.5f, 1.5f, 0f, false, false, 16.5f, 19f)
        lineTo(17.5f, 7f)
    }

    val Shuffle = icon("Shuffle") {
        moveTo(3.5f, 7f); lineTo(7f, 7f)
        curveTo(12f, 7f, 12f, 17f, 17f, 17f)
        lineTo(20.5f, 17f)
        moveTo(3.5f, 17f); lineTo(7f, 17f)
        curveTo(12f, 17f, 12f, 7f, 17f, 7f)
        lineTo(20.5f, 7f)
        moveTo(18f, 4.5f); lineTo(20.5f, 7f); lineTo(18f, 9.5f)
        moveTo(18f, 14.5f); lineTo(20.5f, 17f); lineTo(18f, 19.5f)
    }
}
