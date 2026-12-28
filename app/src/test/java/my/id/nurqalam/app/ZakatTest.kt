package my.id.nurqalam.app

import my.id.nurqalam.app.domain.JUZ_START
import my.id.nurqalam.app.domain.Zakat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZakatTest {
    @Test fun malDiAtasNisab() {
        // emas 1jt/g -> nisab 85jt; harta 100jt -> 2,5jt
        assertEquals(2_500_000L, Zakat.mal(100_000_000L, 1_000_000L))
    }
    @Test fun malDiBawahNisabNol() {
        assertEquals(0L, Zakat.mal(50_000_000L, 1_000_000L))
    }
    @Test fun fitrah() {
        assertEquals(75_000L, Zakat.fitrah(2, 15_000L)) // 2 jiwa x 2,5kg x 15rb
    }
    @Test fun juz30() {
        assertEquals(30, JUZ_START.size)
        assertTrue(JUZ_START.all { it.first in 1..114 })
    }
}
