package my.id.nurqalam.app

import my.id.nurqalam.app.domain.RamadhanLock
import org.junit.Assert.assertEquals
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
    @Test fun trialModeActive() {
        assertTrue(RamadhanLock.isActive(trialMode = true))
    }
}
