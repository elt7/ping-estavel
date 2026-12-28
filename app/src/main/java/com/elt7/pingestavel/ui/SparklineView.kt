package com.elt7.pingestavel.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.elt7.pingestavel.R
import kotlin.math.max

class SparklineView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = resources.displayMetrics.density * 2f
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        color = ContextCompat.getColor(context, R.color.accent)
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.sparkline_fill)
    }
    private val lossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.loss)
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = resources.displayMetrics.density
        color = ContextCompat.getColor(context, R.color.sparkline_grid)
    }

    private val linePath = Path()
    private val fillPath = Path()
    private var history: List<Int?> = emptyList()

    fun setHistory(samples: List<Int?>) {
        history = samples
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val pad = resources.displayMetrics.density * 4f
        canvas.drawLine(pad, h / 2f, w - pad, h / 2f, gridPaint)

        if (history.isEmpty()) return

        val successes = history.filterNotNull()
        val maxValue = max(successes.maxOrNull() ?: 1, 1)
        val count = history.size
        val step = if (count <= 1) 0f else (w - pad * 2f) / (count - 1).toFloat()

        linePath.reset()
        fillPath.reset()
        var started = false
        var firstX = pad
        var lastX = pad

        history.forEachIndexed { index, sample ->
            val x = pad + step * index
            if (sample == null) {
                canvas.drawCircle(x, h - pad * 2f, resources.displayMetrics.density * 2.2f, lossPaint)
                started = false
                if (!fillPath.isEmpty) {
                    fillPath.lineTo(lastX, h - pad)
                    fillPath.close()
                    canvas.drawPath(fillPath, fillPaint)
                    fillPath.reset()
                }
                return@forEachIndexed
            }
            val ratio = (sample.toFloat() / maxValue.toFloat()).coerceIn(0f, 1f)
            val y = pad + (1f - ratio) * (h - pad * 2f)
            if (!started) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, h - pad)
                fillPath.lineTo(x, y)
                firstX = x
                started = true
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            lastX = x
        }

        if (!fillPath.isEmpty) {
            fillPath.lineTo(lastX, h - pad)
            fillPath.lineTo(firstX, h - pad)
            fillPath.close()
            canvas.drawPath(fillPath, fillPaint)
        }
        canvas.drawPath(linePath, linePaint)
    }
}
