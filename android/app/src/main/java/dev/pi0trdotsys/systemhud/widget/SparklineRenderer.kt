package dev.pi0trdotsys.systemhud.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path

/**
 * Renders the same line+fill sparkline as src/components/hud/Sparkline.tsx
 * (normalize by min/max, optional 15%-opacity fill under the line) as a bitmap,
 * since RemoteViews can't run arbitrary SVG/Canvas drawing — only set an
 * ImageView to a pre-rendered Bitmap.
 */
object SparklineRenderer {

    fun render(
        data: List<Float>,
        widthPx: Int,
        heightPx: Int,
        color: Int,
        fill: Boolean = true,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (data.size < 2) return bitmap

        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        val min = data.min()
        val max = data.max()
        val range = if (max - min == 0f) 1f else max - min
        val step = w / (data.size - 1)

        val points = data.mapIndexed { i, v ->
            val x = i * step
            val y = h - ((v - min) / range) * (h - 2) - 1
            x to y
        }

        val linePath = Path().apply {
            points.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x, y) else lineTo(x, y) }
        }

        if (fill) {
            val areaPath = Path(linePath).apply {
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                this.color = color
                alpha = (255 * 0.15f).toInt()
            }
            canvas.drawPath(areaPath, fillPaint)
        }

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.color = color
            strokeWidth = heightPx / 14f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawPath(linePath, strokePaint)

        return bitmap
    }

    fun transparent(widthPx: Int, heightPx: Int): Bitmap =
        Bitmap.createBitmap(widthPx.coerceAtLeast(1), heightPx.coerceAtLeast(1), Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.TRANSPARENT)
        }
}
