package my.id.nurqalam.app.presentation

import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import my.id.nurqalam.app.R

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

fun Context.title(text: String, size: Float = 26f): TextView = TextView(this).apply {
    this.text = text; textSize = size; setTextColor(ContextCompat.getColor(context, R.color.text))
    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(4) }
}
fun Context.sub(text: String): TextView = TextView(this).apply {
    this.text = text; textSize = 14f; setTextColor(ContextCompat.getColor(context, R.color.muted))
    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) }
}
fun Context.card(): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL; setBackgroundResource(R.drawable.bg_card)
    alpha = 0f; translationY = dp(14).toFloat()
    post { animate().alpha(1f).translationY(0f).setDuration(280).setInterpolator(android.view.animation.DecelerateInterpolator()).start() }
    setPadding(dp(18), dp(16), dp(18), dp(16))
    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) }
}
fun Context.row(left: String, right: String, bold: Boolean = false): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(10), 0, dp(10))
        addView(TextView(context).apply {
            text = left; textSize = 16f
            setTextColor(ContextCompat.getColor(context, if (bold) R.color.accent else R.color.text))
            if (bold) typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        addView(TextView(context).apply {
            text = right; textSize = 16f; gravity = Gravity.END
            setTextColor(ContextCompat.getColor(context, if (bold) R.color.accent else R.color.text))
            if (bold) typeface = Typeface.DEFAULT_BOLD
            fontFeatureSettings = "tnum"
        })
    }
fun Context.hairline(): View = View(this).apply {
    setBackgroundColor(ContextCompat.getColor(context, R.color.hairline))
    layoutParams = LinearLayout.LayoutParams(-1, 1)
}
fun Context.skeleton(heightDp: Int = 72): View = View(this).apply {
    setBackgroundResource(R.drawable.bg_skeleton)
    layoutParams = LinearLayout.LayoutParams(-1, dp(heightDp)).apply { bottomMargin = dp(12) }
    alpha = 0.6f
    animate().alpha(1f).setDuration(700).withEndAction {
        animate().alpha(0.6f).setDuration(700).start()
    }.start()
}
fun ViewGroup.clear() = removeAllViews()
fun rupiah(v: Long): String = "Rp" + "%,d".format(v).replace(',', '.')

fun Context.heroIcon(resId: Int, sizeDp: Int = 84): android.widget.ImageView =
    android.widget.ImageView(this).apply {
        setImageResource(resId)
        layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)).apply { bottomMargin = dp(10) }
        scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
    }
