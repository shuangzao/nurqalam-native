package my.id.nurqalam.app.presentation.components

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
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
// Dipakai semua layar — tidak ada input inline lagi.
// Struktur visual di res/layout/noor_text_field.xml; Kotlin hanya
// inflate, binding, state (fokus/format), dan animasi.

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
    pill: Boolean = false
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
        LayoutInflater.from(ctx).inflate(R.layout.noor_text_field, this, true)

        if (label != null) {
            findViewById<TextView>(R.id.noor_field_label).apply {
                text = label; visibility = View.VISIBLE
            }
        }

        val radius = if (pill) 999 else 18
        fieldRow = findViewById<LinearLayout>(R.id.noor_field_row).apply {
            background = ctx.noorBg(R.color.surface2, radius, R.color.hairline)
            minimumHeight = ctx.dp(if (pill) 52 else 58)
            setPadding(
                ctx.dp(if (leadingIcon != null || prefix != null) 16 else 18), 0,
                ctx.dp(8), 0
            )
        }

        if (leadingIcon != null) {
            findViewById<ImageView>(R.id.noor_field_leading_icon).apply {
                setImageResource(leadingIcon)
                visibility = View.VISIBLE
            }
        }
        if (prefix != null) {
            findViewById<TextView>(R.id.noor_field_prefix).apply {
                text = prefix; visibility = View.VISIBLE
            }
        }

        edit = findViewById<EditText>(R.id.noor_field_edit).apply {
            this.hint = hint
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
            setOnFocusChangeListener { _, has ->
                fieldRow.background = ctx.noorBg(
                    R.color.surface2, radius,
                    if (has) R.color.accent else R.color.hairline,
                    if (has) 1 else 1
                )
            }
        }

        clearBtn = findViewById<FrameLayout>(R.id.noor_field_clear).apply {
            pressScale()
            setOnClickListener { edit.setText(""); edit.requestFocus() }
        }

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
class NoorSearchField(ctx: Context, hint: String) : NoorTextField(
    ctx, hint, leadingIcon = R.drawable.ic_lucide_search, pill = true
)

/** Field nominal rupiah: prefix Rp + pemisah ribuan otomatis. */
class NoorAmountField(ctx: Context, hint: String, label: String? = null) :
    NoorTextField(ctx, hint, label = label, amount = true, prefix = "Rp")
