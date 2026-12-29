package com.livekeys.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View

/** Volumen vertical. Se mueve de forma relativa al dedo: tocarlo nunca lo hace saltar. */
class VolumeFader(context: Context) : View(context) {
    var value = 0
        set(v) { field = v.coerceIn(0, 100); contentDescription = "Volumen $field"; invalidate() }
    var onChange: (Int) -> Unit = {}
    var onRelease: () -> Unit = {}

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private var startY = 0f
    private var startValue = 0
    private val knob get() = width * 0.34f
    private val travel get() = height - 2 * knob - width * 0.4f

    override fun onDraw(canvas: Canvas) {
        paint.color = Colors.PANEL
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), 24f, 24f, paint)
        val x = width / 2f
        val top = knob + width * 0.1f
        val y = top + travel * (1 - value / 100f)
        paint.color = Colors.TRACK
        canvas.drawRoundRect(x - width * 0.12f, top, x + width * 0.12f, top + travel, 20f, 20f, paint)
        paint.color = Colors.ACCENT
        canvas.drawRoundRect(x - width * 0.12f, y, x + width * 0.12f, top + travel, 20f, 20f, paint)
        canvas.drawCircle(x, y, knob, paint)
        paint.color = Colors.ON_ACCENT
        paint.textSize = knob * 0.8f
        canvas.drawText(value.toString(), x, y + paint.textSize * 0.36f, paint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> { startY = event.y; startValue = value }
            MotionEvent.ACTION_MOVE -> {
                val next = (startValue + (startY - event.y) / travel * 100).toInt().coerceIn(0, 100)
                if (next != value) { value = next; onChange(next) }
            }
            MotionEvent.ACTION_UP -> { performClick(); onRelease() }
            MotionEvent.ACTION_CANCEL -> onRelease()
        }
        return true
    }

    override fun performClick(): Boolean { super.performClick(); return true }
}
