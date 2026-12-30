package my.id.nurqalam.app.presentation.components

import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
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
// Terpisah & reusable, pengganti AlertDialog bawaan: handle, judul besar,
// isi, tombol pill custom. Gaya Threads dark.

class NoorSheet(ctx: Context, title: String, body: String? = null) {
    private val dialog = BottomSheetDialog(ctx)
    private val content = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(ctx.dp(20), ctx.dp(12), ctx.dp(20), ctx.dp(28))
        addView(View(ctx).apply {
            background = ctx.noorBg(R.color.surface2, 999)
            layoutParams = LinearLayout.LayoutParams(ctx.dp(44), ctx.dp(5)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = ctx.dp(22)
            }
        })
        addView(TextView(ctx).apply {
            text = title; textSize = 24f; letterSpacing = -0.02f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.text))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = ctx.dp(8)
            }
        })
        if (body != null) addView(TextView(ctx).apply {
            text = body; textSize = 15f; setLineSpacing(0f, 1.38f)
            setTextColor(ctx.color(R.color.muted))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = ctx.dp(20)
            }
        })
    }

    val isShowing: Boolean get() = dialog.isShowing

    fun onDismiss(action: () -> Unit): NoorSheet = apply {
        dialog.setOnDismissListener { action() }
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
    fun show(): NoorSheet = apply {
        // Konten panjang (mis. daftar suara adzan) harus bisa di-scroll:
        // bungkus NestedScrollView dengan tinggi maks 86% layar, sheet
        // langsung expanded supaya drag tidak menelan gesture scroll.
        val ctx = content.context
        val maxH = (ctx.resources.displayMetrics.heightPixels * 0.86f).toInt()
        val scroll = object : NestedScrollView(ctx) {
            override fun onMeasure(w: Int, h: Int) {
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST))
            }
        }.apply {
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
            clipToOutline = true
            isFillViewport = true
            isNestedScrollingEnabled = true
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            addView(content, LinearLayout.LayoutParams(-1, -2))
        }
        dialog.window?.setBackgroundDrawable(
            android.graphics.drawable.ColorDrawable(
                android.graphics.Color.TRANSPARENT))
        // Safe area: isi sheet tidak nabrak gesture/navigation bar.
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, insets ->
            val bars = insets.getInsets(
                androidx.core.view.WindowInsetsCompat.Type.systemBars())
            content.setPadding(ctx.dp(20), ctx.dp(12), ctx.dp(20),
                ctx.dp(28) + bars.bottom)
            insets
        }
        dialog.setContentView(scroll)
        dialog.behavior.apply {
            state = BottomSheetBehavior.STATE_EXPANDED
            skipCollapsed = true
            isFitToContents = true
            // Swipe close interaktif seperti dulu (gaya Vaul/Threads):
            // sheet bisa di-drag turun mengikuti jari, lepas di bawah
            // ambang = tertutup, lepas di atas = memantul kembali.
            // Isi tetap bisa di-scroll: NestedScrollView + nested
            // scrolling membuat drag hanya mengambil alih saat isi
            // sudah mentok di atas.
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
}
