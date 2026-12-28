package my.id.nurqalam.app

import my.id.nurqalam.app.domain.RamadhanLock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class RamadhanLockTest {
    @Test fun hijriKnownDate() {
        // 28 Des 2026 ≈ 18 Rajab 1448 H (tabular, toleransi 1 hari)
        val cal = Calendar.getInstance().apply { set(2026, 11, 28) }
        val (y, m, d) = RamadhanLock.hijri(cal)
        assertEquals(1448, y); assertEquals(7, m); assertTrue(d in 17..19)
    }

    @Test fun diLuarRamadhanFiturHilangDefaultOtomatis() {
        val rajab = Calendar.getInstance().apply { set(2026, 11, 28) }
        // Default otomatis (uji coba mati): tidak tampil, lock hiburan mati
        assertFalse(RamadhanLock.isVisible(trialMode = false, cal = rajab))
        assertFalse(RamadhanLock.isActive(rajab))
        // Uji coba hanya untuk tes: tampil, tapi lock hiburan tetap mati
        assertTrue(RamadhanLock.isVisible(trialMode = true, cal = rajab))
    }

    @Test fun countdownMunculSebulanSebelumHilangSaatRamadhan() {
        // 28 Des 2026 = 18 Rajab: 42 hari lagi, countdown belum muncul
        val rajab = Calendar.getInstance().apply { set(2026, 11, 28) }
        assertEquals(42, RamadhanLock.daysUntilRamadhan(rajab))
        assertFalse(RamadhanLock.showCountdown(rajab))
        // 9 Jan 2027 = tepat 30 hari sebelum 1 Ramadhan (8 Feb 2027): muncul
        val sebulanSebelum = Calendar.getInstance().apply { set(2027, 0, 9) }
        assertEquals(30, RamadhanLock.daysUntilRamadhan(sebulanSebelum))
        assertTrue(RamadhanLock.showCountdown(sebulanSebelum))
        // Sehari sebelum: tetap muncul
        val sehariSebelum = Calendar.getInstance().apply { set(2027, 1, 7) }
        assertEquals(1, RamadhanLock.daysUntilRamadhan(sehariSebelum))
        assertTrue(RamadhanLock.showCountdown(sehariSebelum))
        // 1 Ramadhan: countdown hilang
        val ramadhan = Calendar.getInstance().apply { set(2027, 1, 8) }
        assertEquals(0, RamadhanLock.daysUntilRamadhan(ramadhan))
        assertFalse(RamadhanLock.showCountdown(ramadhan))
    }

    @Test fun saatRamadhanTampilOtomatis() {
        // 18 Feb 2027 = Ramadhan 1448 H (tabular)
        val ramadhan = Calendar.getInstance().apply { set(2027, 1, 18) }
        assertTrue(RamadhanLock.isRamadhan(ramadhan))
        assertTrue(RamadhanLock.isVisible(trialMode = false, cal = ramadhan))
        assertTrue(RamadhanLock.isActive(ramadhan))
    }
}
