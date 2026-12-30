package my.id.nurqalam.app.presentation

import android.content.Context
import my.id.nurqalam.app.R

/** Color scheme NurQalam: dipilih di Pengaturan, tersimpan, berlaku
 *  ke seluruh app (header, kartu, tombol, segmented, bottom nav,
 *  player, sheet). Desain bersih tanpa ornamen/siluet. */
object NoorTheme {
    data class Palette(
        val id: String, val name: String, val desc: String,
        val bg: Int, val surface: Int, val surface2: Int,
        val text: Int, val muted: Int,
        val accent: Int, val accentLight: Int, val accentDark: Int,
        val onAccent: Int, val hairline: Int, val accentSoft: Int,
        val styleRes: Int, val light: Boolean = false
    )

    val palettes = listOf(
        Palette("threads", "Threads Hitam", "Hitam netral + putih",
            0xFF000000.toInt(), 0xFF0A0A0A.toInt(), 0xFF1A1A1A.toInt(),
            0xFFF5F5F5.toInt(), 0xFFA8A8A8.toInt(),
            0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0xFFD9D9D9.toInt(),
            0xFF000000.toInt(), 0xFF262626.toInt(), 0xFF1F1F1F.toInt(),
            R.style.Theme_NurQalam_Threads),
        Palette("threads_terang", "Threads Putih", "Putih bersih + hitam",
            0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0xFFF5F5F5.toInt(),
            0xFF000000.toInt(), 0xFF737373.toInt(),
            0xFF000000.toInt(), 0xFF262626.toInt(), 0xFF000000.toInt(),
            0xFFFFFFFF.toInt(), 0xFFDBDBDB.toInt(), 0xFFF0F0F0.toInt(),
            R.style.Theme_NurQalam_ThreadsTerang, light = true),
        Palette("zamrud", "Emerald", "Zamrud hijau gelap + emas (default)",
            0xFF07130E.toInt(), 0xFF0E211A.toInt(), 0xFF163026.toInt(),
            0xFFF4F7F5.toInt(), 0xFFA7BDB1.toInt(),
            0xFFE3B95C.toInt(), 0xFFF6DC9A.toInt(), 0xFFC99B3F.toInt(),
            0xFF1A1405.toInt(), 0xFF244034.toInt(), 0xFF2B2110.toInt(),
            R.style.Theme_NurQalam_Zamrud),
        Palette("malam", "Malam Netral", "Hitam lembut + biru",
            0xFF0B0D10.toInt(), 0xFF15181D.toInt(), 0xFF1E2229.toInt(),
            0xFFF5F7FA.toInt(), 0xFF9AA3AF.toInt(),
            0xFF8AB4F8.toInt(), 0xFFC3D9FC.toInt(), 0xFF5B8DEF.toInt(),
            0xFF0B1220.toInt(), 0xFF2A3038.toInt(), 0xFF16233C.toInt(),
            R.style.Theme_NurQalam_Malam),
        Palette("terang", "Terang", "Krem terang + hijau",
            0xFFF7F5F0.toInt(), 0xFFFFFFFF.toInt(), 0xFFEFEBE2.toInt(),
            0xFF1C2420.toInt(), 0xFF5F6B64.toInt(),
            0xFF0E7A5F.toInt(), 0xFF35A184.toInt(), 0xFF095C47.toInt(),
            0xFFFFFFFF.toInt(), 0xFFDDD8CC.toInt(), 0xFFDDEEE7.toInt(),
            R.style.Theme_NurQalam_Terang, light = true),
        Palette("navy", "Navy", "Biru malam + emas",
            0xFF070D1A.toInt(), 0xFF0E1729.toInt(), 0xFF16233C.toInt(),
            0xFFEEF3FF.toInt(), 0xFF9FB0CC.toInt(),
            0xFFF2C14E.toInt(), 0xFFF9DC8F.toInt(), 0xFFD9A42E.toInt(),
            0xFF1A1405.toInt(), 0xFF24365A.toInt(), 0xFF2B2110.toInt(),
            R.style.Theme_NurQalam_Navy),
        Palette("ungu", "Ungu Lembut", "Ungu gelap + lavender",
            0xFF120E1E.toInt(), 0xFF1D1730.toInt(), 0xFF292040.toInt(),
            0xFFF3EFFF.toInt(), 0xFFB4A8D8.toInt(),
            0xFFC4A7FD.toInt(), 0xFFE2D4FF.toInt(), 0xFF9D7BEA.toInt(),
            0xFF1D1033.toInt(), 0xFF3A2E5C.toInt(), 0xFF2A1E4A.toInt(),
            R.style.Theme_NurQalam_Ungu),
        Palette("cokelat", "Cokelat Hangat", "Cokelat gelap + amber",
            0xFF171008.toInt(), 0xFF241809.toInt(), 0xFF32220E.toInt(),
            0xFFFFF6E8.toInt(), 0xFFCBB59A.toInt(),
            0xFFE8A33D.toInt(), 0xFFF6C87E.toInt(), 0xFFC97F22.toInt(),
            0xFF241503.toInt(), 0xFF4A3418.toInt(), 0xFF3A2708.toInt(),
            R.style.Theme_NurQalam_Cokelat)
    )

    // Default Emerald (Zamrud) untuk pengguna baru.
    var current: Palette = palettes.first { it.id == "zamrud" }
        private set

    fun load(ctx: Context): Palette {
        val prefs = ctx.getSharedPreferences("nurqalam", Context.MODE_PRIVATE)
        var id = prefs.getString("theme_id", "zamrud")
        // Migrasi sekali ke default Emerald: pengguna di default lama
        // Threads Hitam dipindah ke Emerald; pilihan theme lain yang
        // dipilih manual tetap dipertahankan.
        if (!prefs.getBoolean("theme_emerald_migrated", false)) {
            if (id == "threads" || id == null) id = "zamrud"
            prefs.edit().putBoolean("theme_emerald_migrated", true)
                .putString("theme_id", id).apply()
        }
        current = palettes.firstOrNull { it.id == id }
            ?: palettes.first { it.id == "zamrud" }
        return current
    }

    fun save(ctx: Context, palette: Palette) {
        current = palette
        ctx.getSharedPreferences("nurqalam", Context.MODE_PRIVATE)
            .edit().putString("theme_id", palette.id).apply()
    }

    fun withAlpha(color: Int, alpha: Int): Int =
        (alpha shl 24) or (color and 0x00FFFFFF)

    /** Petakan R.color lama ke palette aktif. */
    fun mapColor(id: Int): Int? = when (id) {
        R.color.bg, R.color.emerald_deep -> current.bg
        R.color.surface -> current.surface
        R.color.surface2 -> current.surface2
        R.color.text -> current.text
        R.color.muted -> current.muted
        R.color.accent -> current.accent
        R.color.on_accent -> current.onAccent
        R.color.hairline -> current.hairline
        R.color.accent_soft -> current.accentSoft
        R.color.pill -> current.text
        R.color.on_pill -> current.bg
        R.color.emerald -> current.surface2
        else -> null
    }
}
