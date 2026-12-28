package my.id.nurqalam.app.domain

import java.util.Calendar

/**
 * Ramadhan otomatis: fitur Ramadhan hanya tampil saat bulan puasa
 * (9 Hijriah), dihitung lokal kalender Hijriah tabular — tanpa server.
 * Di luar Ramadhan semua fitur Ramadhan hilang dari menu & layar.
 * Toggle uji coba hanya untuk tes, default mati (sistem otomatis).
 */
object RamadhanLock {

    /**
     * Konversi Gregorian -> Hijriah Umalqura (java.time HijrahDate),
     * akurat mengikuti kalender resmi — tabular lama meleset 1 hari
     * (28 Des 2026 terbaca 18 Rajab, seharusnya 19 Rajab).
     */
    fun hijri(cal: Calendar = Calendar.getInstance()): Triple<Int, Int, Int> {
        return try {
            val h = java.time.chrono.HijrahDate.from(
                java.time.LocalDate.of(
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH) + 1,
                    cal.get(Calendar.DAY_OF_MONTH)
                )
            )
            Triple(
                h.get(java.time.temporal.ChronoField.YEAR),
                h.get(java.time.temporal.ChronoField.MONTH_OF_YEAR),
                h.get(java.time.temporal.ChronoField.DAY_OF_MONTH)
            )
        } catch (e: Exception) {
            Triple(1448, 7, 19)
        }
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

    /**
     * Hari menuju 1 Ramadhan berikutnya (tabular, tanpa server).
     * 0 bila hari ini sudah Ramadhan.
     */
    fun daysUntilRamadhan(cal: Calendar = Calendar.getInstance()): Int {
        if (isRamadhan(cal)) return 0
        val cursor = cal.clone() as Calendar
        for (days in 1..400) {
            cursor.add(Calendar.DAY_OF_YEAR, 1)
            val (_, month, day) = hijri(cursor)
            if (month == 9 && day == 1) return days
        }
        return -1
    }

    /** Tanggal (tengah malam) 1 Ramadhan berikutnya, null bila sedang Ramadhan. */
    fun nextRamadhanStart(cal: Calendar = Calendar.getInstance()): Calendar? {
        val days = daysUntilRamadhan(cal)
        if (days <= 0) return null
        return (cal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, days)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
    }

    /**
     * Countdown beranda: muncul 1 bulan (30 hari) sebelum Ramadhan,
     * hilang begitu Ramadhan tiba (dan jauh sebelum itu tidak tampil).
     */
    fun showCountdown(cal: Calendar = Calendar.getInstance()): Boolean =
        daysUntilRamadhan(cal) in 1..30
}
