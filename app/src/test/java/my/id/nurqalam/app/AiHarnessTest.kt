package my.id.nurqalam.app

import my.id.nurqalam.app.data.AiHarness
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiHarnessTest {
    @Test fun keywordsBuangStopword() {
        assertEquals(
            listOf("sabar", "shalat"),
            AiHarness.keywords("Apa dalil tentang sabar dan shalat?")
        )
    }

    @Test fun parseReplyPisahTag() {
        val p = AiHarness.parseReply(
            "Sabar itu indah [QS 2:153].\n[[buka:kiblat]]\n" +
                "[[saran:Apa itu ikhlas?]] [[saran:Doa agar sabar?]]"
        )
        assertEquals(listOf("kiblat"), p.actions)
        assertEquals(listOf("Apa itu ikhlas?", "Doa agar sabar?"), p.suggestions)
        assertTrue(p.text.contains("[QS 2:153]"))
        assertTrue(!p.text.contains("[["))
    }

    @Test fun parseReplyTolakAksiAsing() {
        val p = AiHarness.parseReply("Halo [[buka:hapus_semua]]")
        assertTrue(p.actions.isEmpty())
    }

    @Test fun citedAyatTerdeteksi() {
        assertEquals(
            listOf(2 to 255, 94 to 6),
            AiHarness.citedAyat("Lihat [QS 2:255] dan [QS 94:6], ulangi [QS 2:255]")
        )
    }

    @Test fun scoreJudulLebihBerbobot() {
        val kw = listOf("wudhu")
        assertTrue(
            AiHarness.score(kw, "Panduan Wudhu", "isi") >
                AiHarness.score(kw, "Lainnya", "wudhu wudhu")
        )
    }
}
