package ro.jobsro.timer

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max

class OverlayView(
    context: Context,
    private val lp: WindowManager.LayoutParams,
    private val wm: WindowManager,
    private val onClose: () -> Unit,
    private val onMoved: (Int, Int) -> Unit
) : View(context) {

    // ---------------- CONFIG ----------------
    private val nameSp = 14f        // marimea numelui eventului
    private val timeSp = 12f        // marimea orei + countdown
    private val padXmm = 1.5f       // distanta margine -> scris, stanga/dreapta (mm)
    private val padYmm = 1.2f       // distanta margine -> scris, sus/jos (mm)
    private val gapMm = 1.5f        // distanta intre numele eventului si timer (mm)
    private val btnMm = 7f          // marimea butonului X (mm)
    private val bgOpacity = 0.75f   // transparenta FUNDALULUI (scrisul ramane opac)
    // ----------------------------------------

    private fun mm(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_MM, v, resources.displayMetrics)
    private fun sp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics)

    private val padX = mm(padXmm)
    private val padY = mm(padYmm)
    private val gap = mm(gapMm)
    private val btn = mm(btnMm)

    private fun textPaint(size: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = size
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
        setShadowLayer(2f, 0f, 1f, Color.argb(160, 0, 0, 0))
    }

    private val namePaint = textPaint(sp(nameSp))
    private val timePaint = textPaint(sp(timeSp))
    private val bgPaint = Paint()
    private val btnPaint = Paint().apply { color = Color.rgb(179, 38, 30) }
    private val xPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        strokeWidth = 2f * resources.displayMetrics.density
        strokeCap = Paint.Cap.ROUND
    }

    // Layout calculat dupa literele propriu-zise (inaltimea literelor mari), nu dupa "inaltimea liniei"
    private fun capHeight(p: Paint): Float {
        val r = Rect()
        p.getTextBounds("H", 0, 1, r)
        return r.height().toFloat()
    }

    private val capName = capHeight(namePaint)
    private val capTime = capHeight(timePaint)
    private val baseline1 = padY + capName
    private val baseline2 = baseline1 + gap + capTime
    private val contentH = baseline2 + 0.2f * timePaint.textSize + padY   // 0.2*em = coada barei "|"
    private val baseW = timePaint.measureText("00:00 | 00m 00s") + 2 * padX

    private var nameText = ""
    private var timeText = ""
    private var bgRgb = Color.rgb(28, 120, 58)
    private var showClose = false

    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var startX = 0
    private var startY = 0
    private var dragging = false
    private val hideClose = Runnable { showClose = false; invalidate() }

    // latimea se mareste doar daca scrisul chiar nu incape (ex: "Battle Arena Score")
    private fun neededW(): Float {
        val text = max(namePaint.measureText(nameText), timePaint.measureText(timeText)) + 2 * padX
        return ceil(max(baseW, text) / 4f) * 4f
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(neededW().toInt(), ceil(contentH).toInt())
    }

    fun setState(name: String, time: String, color: Int) {
        val oldW = neededW()
        nameText = name
        timeText = time
        bgRgb = color
        if (neededW() != oldW) {
            requestLayout()
            if (isAttachedToWindow) wm.updateViewLayout(this, lp)
        }
        invalidate()
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        bgPaint.color = Color.argb((bgOpacity * 255).toInt(), Color.red(bgRgb), Color.green(bgRgb), Color.blue(bgRgb))
        c.drawRect(0f, 0f, w, h, bgPaint)
        c.drawText(nameText, w / 2, baseline1, namePaint)
        c.drawText(timeText, w / 2, baseline2, timePaint)
        if (showClose) {
            c.drawRect(w - btn, 0f, w, btn, btnPaint)
            val m = btn * 0.3f
            c.drawLine(w - btn + m, m, w - m, btn - m, xPaint)
            c.drawLine(w - btn + m, btn - m, w - m, m, xPaint)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.rawX; downY = e.rawY
                startX = lp.x; startY = lp.y
                dragging = false
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = e.rawX - downX
                val dy = e.rawY - downY
                if (!dragging && (abs(dx) > slop || abs(dy) > slop)) dragging = true
                if (dragging) {
                    lp.x = startX + dx.toInt()
                    lp.y = startY + dy.toInt()
                    wm.updateViewLayout(this, lp)
                }
            }
            MotionEvent.ACTION_UP -> {
                if (dragging) {
                    onMoved(lp.x, lp.y)
                } else if (showClose && e.x >= width - btn && e.y <= btn) {
                    onClose()
                } else {
                    showClose = true                       // o atingere arata butonul X pentru 3 secunde
                    invalidate()
                    removeCallbacks(hideClose)
                    postDelayed(hideClose, 3000)
                }
            }
        }
        return true
    }
}
