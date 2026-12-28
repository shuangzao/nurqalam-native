package my.id.nurqalam.app.presentation

import android.content.Context
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import my.id.nurqalam.app.R

/**
 * Pengaturan visual baca Qur'an GLOBAL: satu pengaturan berlaku sama
 * di semua surat (font arab/latin/arti, tampil latin/arti, warna
 * tajwid). Tersimpan di prefs, dibaca tiap halaman surat dibuka.
 */
object ReadingSettings {
    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences("nurqalam_reading", Context.MODE_PRIVATE)

    fun arabSize(ctx: Context) = prefs(ctx).getFloat("arab", 29f)
    fun latinSize(ctx: Context) = prefs(ctx).getFloat("latin", 14.5f)
    fun artiSize(ctx: Context) = prefs(ctx).getFloat("arti", 14.5f)
    fun showLatin(ctx: Context) = prefs(ctx).getBoolean("latin_on", true)
    fun showArti(ctx: Context) = prefs(ctx).getBoolean("arti_on", true)
    fun tajwid(ctx: Context) = prefs(ctx).getBoolean("tajwid_on", false)

    fun save(ctx: Context, arab: Float, latin: Float, arti: Float,
             latinOn: Boolean, artiOn: Boolean, tajwidOn: Boolean) {
        prefs(ctx).edit()
            .putFloat("arab", arab).putFloat("latin", latin)
            .putFloat("arti", arti).putBoolean("latin_on", latinOn)
            .putBoolean("arti_on", artiOn)
            .putBoolean("tajwid_on", tajwidOn).apply()
    }

    /**
     * Warna tajwid dasar dari teks Utsmani:
     * hijau = ghunnah (ن/م bertasydid), merah = qalqalah
     * (ق ط ب ج د bersukun), emas = mad (آ/ٰ), biru = tanda waqaf.
     */
    fun tajwidColorize(ctx: Context, arab: String): CharSequence {
        val sp = SpannableString(arab)
        val ghunnah = ctx.color(R.color.green)
        val qalqalah = 0xFFE57373.toInt()
        val mad = ctx.color(R.color.accent)
        val waqaf = 0xFF64B5F6.toInt()
        fun paint(i: Int, end: Int, c: Int) {
            if (i in 0 until arab.length)
                sp.setSpan(ForegroundColorSpan(c), i,
                    end.coerceAtMost(arab.length),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        for (i in arab.indices) {
            val ch = arab[i]
            val next = arab.getOrNull(i + 1)
            when {
                (ch == 'ن' || ch == 'م') && next == 'ّ' ->
                    paint(i, i + 2, ghunnah)
                ch in "قطبجد" && next == 'ْ' -> paint(i, i + 2, qalqalah)
                ch == 'آ' || ch == 'ٰ' -> paint(i, i + 1, mad)
                ch in "ۣۖۗۘۙۚۛۜ۟۠ۡۢۤۥۦۧۨ۩۪ۭ۫۬" ->
                    paint(i, i + 1, waqaf)
            }
        }
        return sp
    }
}
