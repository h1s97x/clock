package com.zenkit.clock.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Draws an analog clock face into a bitmap usable with [android.widget.RemoteViews]. */
object AnalogClockRenderer {
    fun render(
        sizePx: Int,
        hands: ClockHands,
        handColor: Int,
        tickColor: Int,
        accentColor: Int,
        ringColor: Int,
        drawSeconds: Boolean = false,
    ): Bitmap {
        val size = sizePx.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val center = size / 2f
        val radius = center - size * 0.04f

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ringColor
            style = Paint.Style.STROKE
            strokeWidth = size * 0.018f
        }
        canvas.drawCircle(center, center, radius - ringPaint.strokeWidth / 2f, ringPaint)

        val minorTick = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tickColor
            style = Paint.Style.STROKE
            strokeWidth = size * 0.012f
            strokeCap = Paint.Cap.ROUND
        }
        val majorTick = Paint(minorTick).apply {
            strokeWidth = size * 0.026f
            alpha = 255
        }
        for (index in 0 until 60) {
            val angle = Math.toRadians((index * 6 - 90).toDouble())
            val major = index % 5 == 0
            val inner = radius * if (major) 0.76f else 0.86f
            val outer = radius * 0.93f
            val startX = center + (cos(angle) * inner).toFloat()
            val startY = center + (sin(angle) * inner).toFloat()
            val endX = center + (cos(angle) * outer).toFloat()
            val endY = center + (sin(angle) * outer).toFloat()
            canvas.drawLine(startX, startY, endX, endY, if (major) majorTick else minorTick)
        }

        val baseHand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = handColor
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        drawHand(canvas, center, radius * 0.48f, min(size * 0.055f, radius * 0.12f), hands.hourDegrees, baseHand)
        drawHand(canvas, center, radius * 0.72f, min(size * 0.036f, radius * 0.08f), hands.minuteDegrees, baseHand)

        if (drawSeconds) {
            val secondPaint = Paint(baseHand).apply {
                color = accentColor
                strokeWidth = min(size * 0.018f, radius * 0.05f)
            }
            drawHand(canvas, center, radius * 0.80f, min(size * 0.018f, radius * 0.05f), hands.secondDegrees, secondPaint)
        }

        val hubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.FILL
        }
        canvas.drawCircle(center, center, min(size * 0.05f, radius * 0.09f), hubPaint)
        return bitmap
    }

    private fun drawHand(
        canvas: Canvas,
        center: Float,
        length: Float,
        width: Float,
        degrees: Float,
        basePaint: Paint,
    ) {
        val paint = Paint(basePaint).apply { strokeWidth = width }
        canvas.save()
        canvas.rotate(degrees, center, center)
        canvas.drawLine(center, center, center, center - length, paint)
        canvas.restore()
    }
}
