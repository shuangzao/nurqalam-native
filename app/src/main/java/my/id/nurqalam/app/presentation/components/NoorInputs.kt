package my.id.nurqalam.app.presentation.components

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import my.id.nurqalam.app.R
import my.id.nurqalam.app.presentation.color
import my.id.nurqalam.app.presentation.dp
import my.id.nurqalam.app.presentation.pressScale

// ── Komponen input custom NurQalam "Noor" ────────────────────────────────
// Terpisah & reusable. Gaya Threads: pill tunggal bersih, surface gelap,
// hairline tipis, tanpa underline/floating-label bawaan Material.
// Dipakai semua layar — tidak ada EditText/SearchBar inline lagi.

fun Context.noorBg(
    fill: Int, radiusDp: Int, stroke: Int? = null, strokeDp: Int = 1
): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.RECTANGLE
    cornerRadius = dp(radiusDp).toFloat()
    // fill/stroke boleh resource R.color (0x7f…) atau warna mentah ARGB
    // (0xFF…) — warna mentah jangan dilempar ke getColor (crash NotFound).
    fun resolve(c: Int) = if ((c ushr 24) == 0x7f) color(c) else c
    setColor(resolve(fill))
    if (stroke != null) setStroke(dp(strokeDp), resolve(stroke))
}

/**
 * Field teks custom: label kecil di atas (opsional), baris pill/rounded
 * dengan ikon kiri opsional, prefix (mis. "Rp"), dan tombol hapus (×)
 * yang muncul saat ada isi. Fokus: ring emas tipis.
 */
open class NoorTextField(
    ctx: Context,
    hint: String,
    label: String? = null,
    number: Boolean = false,
    amount: Boolean = false,
    multiline: Boolean = false,
    leadingIcon: Int? = null,
    prefix: String? = null,
    pill: Boolean = false,
    trailingIcon: Int? = null,
    onTrailingClick: (() -> Unit)? = null
) : LinearLayout(ctx) {

    private val fieldRow: LinearLayout
    private val edit: EditText
    private val clearBtn: FrameLayout
    private val isAmount = amount
    private var formatting = false

    var onTextChanged: ((String) -> Unit)? = null

    var text: String
        get() = edit.text.toString()
        set(v) { edit.setText(v) }

    fun digits(): Long = text.filter { it.isDigit() }.toLongOrNull() ?: 0L
    fun addTextChangedListener(w: TextWatcher) = edit.addTextChangedListener(w)
    fun focusInput() { edit.requestFocus() }

    init {
        orientation = VERTICAL
        layoutParams = LayoutParams(-1, -2).apply { bottomMargin = ctx.dp(12) }

        if (label != null) addView(TextView(ctx).apply {
            text = label; textSize = 13f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.muted))
            layoutParams = LayoutParams(-1, -2).apply {
                bottomMargin = ctx.dp(8); leftMargin = ctx.dp(4)
            }
        })

        val radius = if (pill) 999 else 18
        fieldRow = LinearLayout(ctx).apply {
            orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = ctx.noorBg(R.color.surface2, radius, R.color.hairline)
            minimumHeight = ctx.dp(if (pill) 52 else 58)
            setPadding(
                ctx.dp(if (leadingIcon != null || prefix != null) 16 else 18), 0,
                ctx.dp(8), 0
            )
            layoutParams = LayoutParams(-1, -2)
        }

        if (leadingIcon != null) fieldRow.addView(ImageView(ctx).apply {
            setImageResource(leadingIcon)
            setColorFilter(ctx.color(R.color.muted))
            layoutParams = LayoutParams(ctx.dp(20), ctx.dp(20)).apply {
                rightMargin = ctx.dp(10)
            }
        })
        if (prefix != null) fieldRow.addView(TextView(ctx).apply {
            text = prefix; textSize = 15f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ctx.color(R.color.accent))
            layoutParams = LayoutParams(-2, -2).apply { rightMargin = ctx.dp(8) }
        })

        edit = EditText(ctx).apply {
            this.hint = hint
            background = null
            textSize = 16f
            setTextColor(ctx.color(R.color.text))
            setHintTextColor(ctx.color(R.color.muted))
            highlightColor = ctx.color(R.color.accent_soft)
            if (Build.VERSION.SDK_INT >= 29) {
                textCursorDrawable = ContextCompat.getDrawable(ctx, R.drawable.bg_cursor)
            }
            imeOptions = EditorInfo.IME_ACTION_DONE
            inputType = when {
                number || amount -> InputType.TYPE_CLASS_NUMBER
                multiline -> InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                    InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                else -> InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            }
            if (!multiline) setSingleLine()
            minLines = if (multiline) 3 else 1
            gravity = if (multiline) Gravity.TOP else Gravity.CENTER_VERTICAL
            setPadding(0, ctx.dp(14), ctx.dp(6), ctx.dp(14))
            layoutParams = LayoutParams(0, -2, 1f)
            setOnFocusChangeListener { _, has ->
                fieldRow.background = ctx.noorBg(
                    R.color.surface2, radius,
                    if (has) R.color.accent else R.color.hairline,
                    if (has) 1 else 1
                )
            }
        }
        fieldRow.addView(edit)

        clearBtn = FrameLayout(ctx).apply {
            setBackgroundResource(R.drawable.bg_circle)
            isClickable = true; isFocusable = true; pressScale()
            contentDescription = "Hapus isi"
            visibility = View.GONE
            layoutParams = LayoutParams(ctx.dp(34), ctx.dp(34)).apply {
                rightMargin = ctx.dp(4)
            }
            addView(ImageView(ctx).apply {
                setImageResource(R.drawable.ic_lucide_x)
                setColorFilter(ctx.color(R.color.text))
                layoutParams = FrameLayout.LayoutParams(
                    ctx.dp(16), ctx.dp(16), Gravity.CENTER
                )
            })
            setOnClickListener { edit.setText(""); edit.requestFocus() }
        }
        fieldRow.addView(clearBtn)
        if (trailingIcon != null) {
            fieldRow.addView(View(ctx).apply {
                setBackgroundColor(ctx.color(R.color.hairline))
                layoutParams = LayoutParams(maxOf(1, ctx.dp(1)), ctx.dp(26)).apply {
                    leftMargin = ctx.dp(4); rightMargin = ctx.dp(2)
                }
            })
            fieldRow.addView(FrameLayout(ctx).apply {
                isClickable = true; isFocusable = true; pressScale()
                contentDescription = "Pengaturan tampilan"
                layoutParams = LayoutParams(ctx.dp(44), ctx.dp(44))
                addView(ImageView(ctx).apply {
                    setImageResource(trailingIcon)
                    setColorFilter(ctx.color(R.color.muted))
                    layoutParams = FrameLayout.LayoutParams(
                        ctx.dp(21), ctx.dp(21), Gravity.CENTER)
                })
                setOnClickListener { onTrailingClick?.invoke() }
            })
        }
        addView(fieldRow)

        edit.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(e: Editable?) {
                val raw = e?.toString() ?: ""
                clearBtn.visibility = if (raw.isEmpty()) View.GONE else View.VISIBLE
                if (isAmount && !formatting) {
                    val digits = raw.filter { it.isDigit() }.trimStart('0')
                    val formatted = if (digits.isEmpty()) "" else
                        digits.reversed().chunked(3).joinToString(".").reversed()
                    if (formatted != raw) {
                        formatting = true
                        edit.setText(formatted)
                        edit.setSelection(formatted.length)
                        formatting = false
                        return
                    }
                }
                onTextChanged?.invoke(text)
            }
        })
    }
}

/** Search pill gaya Threads: ikon cari kiri, × untuk bersih, live filter. */
class NoorSearchField(
    ctx: Context, hint: String,
    onSliders: (() -> Unit)? = null
) : NoorTextField(
    ctx, hint, leadingIcon = R.drawable.ic_lucide_search, pill = true,
    trailingIcon = if (onSliders != null)
        R.drawable.ic_lucide_sliders_horizontal else null,
    onTrailingClick = onSliders
)

/** Field nominal rupiah: prefix Rp + pemisah ribuan otomatis. */
class NoorAmountField(ctx: Context, hint: String, label: String? = null) :
    NoorTextField(ctx, hint, label = label, amount = true, prefix = "Rp")
