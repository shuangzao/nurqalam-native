package my.id.nurqalam.app.presentation.components

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.widget.NestedScrollView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import my.id.nurqalam.app.R
import my.id.nurqalam.app.presentation.color
import my.id.nurqalam.app.presentation.dp

// ── Bottom sheet custom NurQalam "Noor" ──────────────────────────────────
// Terpisah & reusable, pengganti dialog bawaan: handle, judul besar,
// isi, tombol pill custom. Gaya Threads dark.
// Struktur visual di res/layout/noor_sheet.xml; Kotlin hanya inflate,
// binding, state, dan animasi.

/** Scroll sheet dengan tinggi maks (86% layar) agar isi panjang bisa
 *  di-scroll tanpa sheet menelan seluruh layar. */
class NoorSheetScrollView(ctx: Context, attrs: AttributeSet?) :
    NestedScrollView(ctx, attrs) {
    var maxHeightPx: Int = 0
    override fun onMeasure(w: Int, h: Int) {
        if (maxHeightPx > 0) {
            super.onMeasure(
                w, MeasureSpec.makeMeasureSpec(maxHeightPx, MeasureSpec.AT_MOST))
        } else super.onMeasure(w, h)
    }
}

class NoorSheet(ctx: Context, title: String, body: String? = null) {
    private val dialog = BottomSheetDialog(ctx)
    private val scroll: NoorSheetScrollView
    private val content: LinearLayout

    init {
        val root = LayoutInflater.from(ctx)
            .inflate(R.layout.noor_sheet, null, false)
        scroll = root as NoorSheetScrollView
        // JANGAN android:nestedScrollingEnabled di XML: View.<init>
        // memanggil NestedScrollView.setNestedScrollingEnabled sebelum
        // helper-nya terinisialisasi -> NPE InflateException
        // (Sentry NURQALAM-ANDROID-A, v2.6.1). Set di sini aman.
        scroll.isNestedScrollingEnabled = true
        content = root.findViewById(R.id.noor_sheet_content)
        root.findViewById<View>(R.id.noor_sheet_handle).background =
            ctx.noorBg(R.color.surface2, 999)
        root.findViewById<TextView>(R.id.noor_sheet_title).text = title
        if (body != null) {
            root.findViewById<TextView>(R.id.noor_sheet_body).apply {
                text = body; visibility = View.VISIBLE
            }
        }
    }

    fun add(view: View): NoorSheet = apply {
        (view.parent as? android.view.ViewGroup)?.removeView(view)
        content.addView(view)
    }

    fun primary(label: String, onClick: () -> Unit): NoorSheet = apply {
        content.addView(NoorButton(content.context, label) {
            dialog.dismiss(); onClick()
        })
    }

    fun tonal(label: String, onClick: () -> Unit = {}): NoorSheet = apply {
        content.addView(
            NoorButton(content.context, label, NoorButtonStyle.TONAL) {
                dialog.dismiss(); onClick()
            }
        )
    }

    fun cancelable(v: Boolean): NoorSheet = apply { dialog.setCancelable(v) }
    fun onDismiss(cb: () -> Unit): NoorSheet = apply {
        dialog.setOnDismissListener { cb() }
    }
    fun show(): NoorSheet = apply {
        // Konten panjang (mis. daftar suara adzan) harus bisa di-scroll:
        // tinggi maks 86% layar, sheet langsung expanded supaya drag
        // tidak menelan gesture scroll.
        val ctx = content.context
        scroll.maxHeightPx =
            (ctx.resources.displayMetrics.heightPixels * 0.86f).toInt()
        scroll.apply {
            // Border atas gaya Threads: sudut atas membulat besar,
            // garis hairline, permukaan lebih terang dari latar —
            // sheet tidak menyatu dengan background.
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                cornerRadii = floatArrayOf(
                    ctx.dp(28).toFloat(), ctx.dp(28).toFloat(),
                    ctx.dp(28).toFloat(), ctx.dp(28).toFloat(),
                    0f, 0f, 0f, 0f)
                setColor(ctx.color(R.color.surface))
                setStroke(ctx.dp(1), ctx.color(R.color.hairline))
            }
        }
        dialog.window?.setBackgroundDrawable(
            android.graphics.drawable.ColorDrawable(
                android.graphics.Color.TRANSPARENT))
        dialog.setContentView(scroll)
        dialog.behavior.apply {
            state = BottomSheetBehavior.STATE_EXPANDED
            skipCollapsed = true
            isFitToContents = true
            // Swipe close interaktif seperti dulu (gaya Vaul/Threads):
            // sheet bisa di-drag turun mengikuti jari, lepas di bawah
            // ambang = tertutup, lepas di atas = memantul kembali.
            // Isi tetap bisa di-scroll: nested scrolling membuat drag
            // hanya mengambil alih saat isi sudah mentok di atas.
            isDraggable = true
            isHideable = true
            addBottomSheetCallback(object :
                BottomSheetBehavior.BottomSheetCallback() {
                override fun onStateChanged(sheet: View, newState: Int) {
                    if (newState == BottomSheetBehavior.STATE_HIDDEN)
                        dialog.dismiss()
                }
                override fun onSlide(sheet: View, slideOffset: Float) {
                    // Latar gelap memudar mengikuti drag turun.
                    val dim = dialog.window?.attributes?.dimAmount ?: 0.6f
                    val target = 0.6f * ((slideOffset + 1f) / 2f)
                        .coerceIn(0f, 1f)
                    if (kotlin.math.abs(dim - target) > 0.01f) {
                        dialog.window?.attributes =
                            dialog.window?.attributes?.apply {
                                dimAmount = target
                            }
                    }
                }
            })
        }
        // Animasi gaya Threads: sheet naik + fade, isi stagger halus
        content.alpha = 0f
        content.translationY = content.context.dp(48).toFloat()
        dialog.show()
        content.animate().alpha(1f).translationY(0f)
            .setDuration(380)
            .setInterpolator(android.view.animation.DecelerateInterpolator())
            .start()
        for (i in 0 until content.childCount) {
            val child = content.getChildAt(i)
            child.alpha = 0f; child.translationY = content.context.dp(14).toFloat()
            child.animate().alpha(1f).translationY(0f)
                .setStartDelay(60L + i * 45L).setDuration(340)
                .setInterpolator(android.view.animation.DecelerateInterpolator())
                .start()
        }
    }
    fun dismiss() = dialog.dismiss()
    val isShowing: Boolean get() = dialog.isShowing
}
