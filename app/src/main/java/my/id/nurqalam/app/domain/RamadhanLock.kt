package my.id.nurqalam.app.domain

import java.util.Calendar

/**
 * Ramadhan otomatis: fitur Ramadhan hanya tampil saat bulan puasa
 * (9 Hijriah), dihitung lokal kalender Hijriah tabular — tanpa server.
 * Di luar Ramadhan semua fitur Ramadhan hilang dari menu & layar.
 * Toggle uji coba hanya untuk tes, default mati (sistem otomatis).
 */
object RamadhanLock {

    /** Konversi Gregorian -> Hijriah tabular (aritmetik, offline). */
    fun hijri(cal: Calendar = Calendar.getInstance()): Triple<Int, Int, Int> {
        var y = cal.get(Calendar.YEAR)
        var m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        if (m <= 2) { y -= 1; m += 12 }
        val a = y / 100
        val b = 2 - a + a / 4
        val jd = (365.25 * (y + 4716)).toInt() +
            (30.6001 * (m + 1)).toInt() + d + b - 1524
        val l = jd - 1948440 + 10632
        val n = (l - 1) / 10631
        var l2 = l - 10631 * n + 354
        val j = ((10985 - l2) / 5316) * ((50 * l2) / 17719) +
            (l2 / 5670) * ((43 * l2) / 15238)
        l2 = l2 - ((30 - j) / 15) * ((17719 * j) / 50) -
            (j / 16) * ((15238 * j) / 43) + 29
        val month = (24 * l2) / 709
        val day = l2 - (709 * month) / 24
        val year = 30 * n + j - 30
        return Triple(year, month, day)
    }

    fun isRamadhan(cal: Calendar = Calendar.getInstance()): Boolean =
        hijri(cal).second == 9

    /** Hari Ramadhan ke-berapa (1-30), 0 bila bukan Ramadhan. */
    fun ramadhanDay(cal: Calendar = Calendar.getInstance()): Int {
        val (_, month, day) = hijri(cal)
        return if (month == 9) day.coerceIn(1, 30) else 0
    }

    /** Fitur Ramadhan tampil bila bulan puasa ATAU uji coba (tes) menyala. */
    fun isVisible(trialMode: Boolean, cal: Calendar = Calendar.getInstance()): Boolean =
        trialMode || isRamadhan(cal)

    /** Lock hiburan hanya saat Ramadhan sungguhan, bukan mode uji coba. */
    fun isActive(cal: Calendar = Calendar.getInstance()): Boolean = isRamadhan(cal)
}
