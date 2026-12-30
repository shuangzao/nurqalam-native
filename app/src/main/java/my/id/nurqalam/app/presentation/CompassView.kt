package my.id.nurqalam.app.presentation

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class CompassView @JvmOverloads constructor(ctx: Context, attrs: AttributeSet? = null) : View(ctx, attrs) {
    var azimuth = 0f
        set(v) { field = smooth(field, v); invalidate() }
    var qiblaBearing = 295f
    var aligned = false
    private fun smooth(old: Float, new: Float): Float {
        var diff = (new - old) % 360f
        if (diff > 180) diff -= 360; if (diff < -180) diff += 360
        return old + diff * 0.18f
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onMeasure(w: Int, h: Int) {
        val size = min(MeasureSpec.getSize(w), (resources.displayMetrics.density * 340).toInt())
        setMeasuredDimension(size, size)
    }
    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f; val cy = height / 2f
        val r = min(cx, cy) - 8f
        // bezel realistis
        paint.shader = RadialGradient(cx, cy, r, intArrayOf(0xFF0E2E22.toInt(), NoorTheme.current.bg), null, Shader.TileMode.CLAMP)
        paint.style = Paint.Style.FILL; canvas.drawCircle(cx, cy, r, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE; paint.strokeWidth = r * 0.035f; paint.color = NoorTheme.current.accent
        canvas.drawCircle(cx, cy, r - paint.strokeWidth / 2, paint)
        paint.strokeWidth = 1.5f; paint.color = NoorTheme.current.hairline
        canvas.drawCircle(cx, cy, r * 0.88f, paint)

        canvas.save(); canvas.rotate(-azimuth, cx, cy)
        // derajat + mata angin
        for (deg in 0 until 360 step 5) {
            val rad = Math.toRadians(deg.toDouble())
            val major = deg % 30 == 0
            val inner = r * if (major) 0.78f else 0.83f
            paint.style = Paint.Style.STROKE; paint.strokeWidth = if (major) 3f else 1.5f
            paint.color = if (deg == 0) NoorTheme.current.accent else 0xFF8FA89A.toInt()
            canvas.drawLine(cx + inner * sin(rad).toFloat(), cy - inner * cos(rad).toFloat(),
                cx + r * 0.88f * sin(rad).toFloat(), cy - r * 0.88f * cos(rad).toFloat(), paint)
            if (major) {
                paint.style = Paint.Style.FILL; paint.textAlign = Paint.Align.CENTER
                paint.textSize = r * 0.075f
                paint.color = if (deg == 0) NoorTheme.current.accent else NoorTheme.current.text
                val label = when (deg) { 0 -> "N"; 90 -> "E"; 180 -> "S"; 270 -> "W"; else -> "$deg" }
                canvas.save()
                canvas.translate(cx + r * 0.68f * sin(rad).toFloat(), cy - r * 0.68f * cos(rad).toFloat())
                canvas.rotate(deg.toFloat())
                canvas.drawText(label, 0f, paint.textSize / 3, paint)
                canvas.restore()
            }
        }
        // mawar kompas emas
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 1.5f; paint.color = NoorTheme.withAlpha(NoorTheme.current.accent, 0x66)
        for (k in 0 until 8) { val a = Math.toRadians(k * 45.0); val len = r * if (k % 2 == 0) 0.52f else 0.34f
            canvas.drawLine(cx, cy, cx + len * sin(a).toFloat(), cy - len * cos(a).toFloat(), paint) }
        canvas.drawCircle(cx, cy, r * 0.34f, paint)
        // jarum utara putih, selatan merah
        val needle = Path().apply {
            moveTo(cx, cy - r * 0.60f); lineTo(cx + r * 0.055f, cy); lineTo(cx - r * 0.055f, cy); close()
        }
        paint.style = Paint.Style.FILL; paint.color = 0xFFFFFFFF.toInt(); canvas.drawPath(needle, paint)
        val tail = Path().apply {
            moveTo(cx, cy + r * 0.60f); lineTo(cx + r * 0.055f, cy); lineTo(cx - r * 0.055f, cy); close()
        }
        paint.color = 0xFFFF3B30.toInt(); canvas.drawPath(tail, paint)
        // penanda Ka'bah di bearing kiblat
        val qRad = Math.toRadians(qiblaBearing.toDouble())
        val qx = cx + r * 0.88f * sin(qRad).toFloat(); val qy = cy - r * 0.88f * cos(qRad).toFloat()
        paint.color = if (aligned) 0xFF3DD68C.toInt() else NoorTheme.current.accent
        canvas.drawCircle(qx, qy, r * 0.075f, paint)
        // kubus Ka'bah hitam + pita emas
        val ks = r * 0.045f
        paint.color = Color.BLACK
        canvas.drawRect(qx - ks, qy - ks, qx + ks, qy + ks, paint)
        paint.color = NoorTheme.current.accent
        canvas.drawRect(qx - ks, qy - ks * 0.55f, qx + ks, qy - ks * 0.15f, paint)
        canvas.restore()

        // garis bidik atas + pusat
        paint.style = Paint.Style.FILL; paint.color = if (aligned) 0xFF3DD68C.toInt() else 0xFFF5F5F5.toInt()
        val sight = Path().apply {
            moveTo(cx, cy - r * 0.99f); lineTo(cx + r * 0.045f, cy - r * 0.90f); lineTo(cx - r * 0.045f, cy - r * 0.90f); close()
        }
        canvas.drawPath(sight, paint)
        paint.color = NoorTheme.current.accent; canvas.drawCircle(cx, cy, r * 0.055f, paint)
        paint.color = Color.BLACK; canvas.drawCircle(cx, cy, r * 0.022f, paint)
    }
}
