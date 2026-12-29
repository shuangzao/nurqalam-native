package my.id.nurqalam.app

import my.id.nurqalam.app.presentation.contentParagraphs
import my.id.nurqalam.app.presentation.normalizeContentText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentTypographyTest {
    @Test fun kapitalDanMarkerDibersihkan() {
        assertEquals(
            "Ruqyah adalah doa kesembuhan.",
            normalizeContentText("- ruqyah adalah doa kesembuhan .")
        )
    }

    @Test fun semicolonTidakMemotongFragmen() {
        val p = contentParagraphs(
            "Ruqyah adalah doa; dibaca dengan tartil. Mohon kesembuhan hanya kepada Allah."
        )
        assertEquals(1, p.size)
        assertTrue(p.single().contains("doa; dibaca"))
    }

    @Test fun paragrafPanjangDikelompokkanRingkas() {
        val teks = (1..8).joinToString(" ") {
            "Kalimat nomor $it menjelaskan inti panduan secara singkat dan jelas."
        }
        val p = contentParagraphs(teks)
        assertTrue(p.size in 2..3)
        assertTrue(p.all { it.length <= 300 })
    }
}
