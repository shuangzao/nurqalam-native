package my.id.nurqalam.app.data

import android.content.Context
import my.id.nurqalam.app.domain.Content

/**
 * Harness AI: aplikasi yang membaca konten NurQalam dan menjalankan
 * navigasi, AI hanya menerima konteks hasil pencarian + membalas teks
 * dengan tag aksi/saran yang diubah aplikasi menjadi tombol/kartu.
 *
 * Tools lokal: search_quran, get_ayat, search_hadith, search_guide,
 * search_doa, open_page.
 */
object AiHarness {

    /** Referensi konten yang bisa ditampilkan sebagai kartu & dibuka. */
    data class Ref(
        val kind: String,          // ayat | hadits | panduan | doa
        val label: String,         // [QS 2:255] / [HR. Bukhari no. 1]
        val title: String,
        val snippet: String,
        val surah: Int = 0,
        val ayat: Int = 0,
        val guideId: String = "",
        val kitab: String = "",
        val nomor: Int = 0,
        val arab: String = ""
    )

    data class Result(
        val refs: List<Ref>,
        val actions: List<String>,
        val contextBlock: String
    )

    private val STOP = setOf(
        "apa", "apakah", "bagaimana", "gimana", "kenapa", "mengapa", "kapan",
        "dimana", "siapa", "yang", "dan", "atau", "di", "ke", "dari", "untuk",
        "dengan", "tentang", "dalam", "pada", "ini", "itu", "saya", "aku",
        "tolong", "jelaskan", "sebutkan", "berikan", "minta", "ingin", "mau",
        "ada", "tidak", "bisa", "dong", "ya", "yah", "kak", "ustadz",
        "dalil", "ayat", "surat", "surah", "hadits", "hadis", "alquran",
        "al-qur'an", "quran", "menurut", "islam", "hukum", "hukumnya"
    )

    fun keywords(query: String): List<String> =
        query.lowercase()
            .replace(Regex("[^a-z0-9'\\- ]"), " ")
            .split(Regex("\\s+"))
            .map { it.trim('-', '\'') }
            .filter { it.length >= 3 && it !in STOP }
            .distinct().take(8)

    /** Skor sederhana: kata kunci muncul di teks (judul berbobot). */
    fun score(keywords: List<String>, title: String, body: String): Int {
        val t = title.lowercase(); val b = body.lowercase()
        var s = 0
        for (k in keywords) {
            if (t.contains(k)) s += 6
            var idx = b.indexOf(k); var hits = 0
            while (idx >= 0 && hits < 3) { hits++; idx = b.indexOf(k, idx + k.length) }
            s += hits * 2
        }
        return s
    }

    private val PAGE_KEYWORDS = listOf(
        "kiblat" to "kiblat", "dzikir" to "dzikir", "tasbih" to "dzikir",
        "radio" to "radio", "murottal" to "radio", "kalender" to "kalender",
        "hijriah" to "kalender", "asmaul" to "asma", "zakat" to "zakat",
        "bookmark" to "bookmark", "ramadhan" to "ramadhan", "puasa" to "ramadhan",
        "hadits" to "hadits", "hadis" to "hadits"
    )

    val ACTION_LABELS = mapOf(
        "quran" to "Buka Al-Qur'an", "kiblat" to "Buka Arah Kiblat",
        "dzikir" to "Buka Dzikir", "hadits" to "Buka Hadits",
        "doa" to "Buka Doa Harian", "radio" to "Buka Radio Murottal",
        "kalender" to "Buka Kalender Hijriah", "asma" to "Buka Asmaul Husna",
        "zakat" to "Buka Kalkulator Zakat", "ramadhan" to "Buka Ramadhan",
        "sholat" to "Buka Tracker Sholat", "bookmark" to "Buka Bookmark Ayat"
    )

    /** Jalankan tools lokal untuk satu pertanyaan. Panggil dari IO thread. */
    fun retrieve(ctx: Context, repo: Repository, query: String): Result {
        val kw = keywords(query)
        val refs = mutableListOf<Ref>()
        val q = query.lowercase()

        // get_ayat: referensi langsung "2:255" / "al-baqarah 255"
        directAyat(repo, q)?.let { refs += it }

        if (kw.isNotEmpty()) {
            refs += searchQuran(repo, kw)
            refs += searchHadith(repo, kw)
            refs += searchGuides(ctx, kw)
            refs += searchDoa(ctx, kw)
        }

        val picked = refs.distinctBy { it.label }.take(5)
        val actions = PAGE_KEYWORDS.filter { (word, _) -> q.contains(word) }
            .map { it.second }.distinct().take(3)

        val block = buildString {
            if (picked.isEmpty()) {
                append("KONTEKS: tidak ditemukan konten NurQalam yang cocok. ")
                append("Gunakan pengetahuanmu sendiri tentang Islam untuk menjawab " +
                    "dengan benar dan membantu; jangan menolak hanya karena konteks kosong. " +
                    "Hati-hati dalil: jangan mengarang nomor ayat/hadits, bila tidak yakin " +
                    "sebutkan maknanya tanpa nomor.\n")
            } else {
                append("KONTEKS dari konten NurQalam (kutip labelnya persis):\n")
                picked.forEach { r ->
                    append("${r.label} ${r.title}: ${r.snippet.take(420)}\n")
                }
            }
            append("Tag aksi tersedia: ")
            append(ACTION_LABELS.keys.joinToString(", ") { "[[buka:$it]]" })
            append("\nSaran lanjutan: [[saran:pertanyaan]] maksimal 3.\n")
        }
        return Result(picked, actions, block)
    }

    private fun directAyat(repo: Repository, q: String): Ref? {
        if (!repo.hasOfflineQuran()) return null
        val m = Regex("""(\d{1,3})\s*[:.]\s*(\d{1,3})""").find(q)
        val surahs = runCatching { repo.surahList() }.getOrNull() ?: return null
        val (sn, an) = if (m != null) {
            m.groupValues[1].toInt() to m.groupValues[2].toInt()
        } else {
            val s = surahs.firstOrNull {
                q.contains(it.latin.lowercase()) ||
                    q.contains(it.latin.lowercase().replace("-", " "))
            } ?: return null
            val num = Regex("""\b(\d{1,3})\b""").findAll(q)
                .map { it.groupValues[1].toInt() }
                .firstOrNull { it in 1..s.ayat } ?: return null
            s.nomor to num
        }
        val surah = surahs.firstOrNull { it.nomor == sn } ?: return null
        if (an !in 1..surah.ayat) return null
        val ayat = repo.ayatSatu(sn, an) ?: return null
        return Ref(
            "ayat", "[QS $sn:$an]",
            "QS. ${surah.latin} ayat $an",
            ayat.arti, sn, an
        )
    }

    // Cache terjemahan semua ayat sekali per proses (scan pertama saja).
    @Volatile private var ayatCache: List<Triple<Int, Int, String>>? = null
    @Volatile private var surahNames: Map<Int, String> = emptyMap()

    private fun searchQuran(repo: Repository, kw: List<String>): List<Ref> {
        if (!repo.hasOfflineQuran()) return emptyList()
        val all = ayatCache ?: runCatching {
            val list = mutableListOf<Triple<Int, Int, String>>()
            val names = mutableMapOf<Int, String>()
            repo.surahList().forEach { s ->
                names[s.nomor] = s.latin
                repo.ayatList(s.nomor).second.forEach { a ->
                    list += Triple(s.nomor, a.nomor, a.arti)
                }
            }
            surahNames = names
            list.also { ayatCache = it }
        }.getOrNull() ?: return emptyList()
        return all.map { (sn, an, teks) -> Triple(sn, an, score(kw, "", teks)) }
            .filter { it.third >= 4 }
            .sortedByDescending { it.third }.take(3)
            .map { (sn, an, _) ->
                val teks = all.first { it.first == sn && it.second == an }.third
                Ref(
                    "ayat", "[QS $sn:$an]",
                    "QS. ${surahNames[sn] ?: sn} ayat $an",
                    teks, sn, an
                )
            }
    }

    private fun searchHadith(repo: Repository, kw: List<String>): List<Ref> {
        if (!repo.hasOfflineHadith()) return emptyList()
        val list = runCatching { repo.hadithList() }.getOrNull() ?: return emptyList()
        return list.map { it to score(kw, it.kitab, it.arti) }
            .filter { it.second >= 6 }
            .sortedByDescending { it.second }.take(2)
            .map { (h, _) ->
                Ref(
                    "hadits", "[HR. ${h.kitab} no. ${h.nomor}]",
                    "HR. ${h.kitab} no. ${h.nomor}", h.arti,
                    kitab = h.kitab, nomor = h.nomor, arab = h.arab
                )
            }
    }

    private fun searchGuides(ctx: Context, kw: List<String>): List<Ref> {
        val guides = runCatching { Content.guides(ctx) }.getOrNull() ?: return emptyList()
        return guides.map { g ->
            g to score(kw, g.judul, g.desc + " " + g.isi.joinToString(" ").take(3000))
        }.filter { it.second >= 8 }
            .sortedByDescending { it.second }.take(2)
            .map { (g, _) ->
                Ref(
                    "panduan", "[Panduan: ${g.judul}]", g.judul,
                    g.desc + " " + (g.isi.firstOrNull() ?: ""), guideId = g.id
                )
            }
    }

    private fun searchDoa(ctx: Context, kw: List<String>): List<Ref> =
        Content.doa(ctx).map { d -> d to score(kw, d.judul, d.arti) }
            .filter { it.second >= 6 }
            .sortedByDescending { it.second }.take(1)
            .map { (d, _) ->
                Ref("doa", "[Doa: ${d.judul}]", d.judul, "${d.arab} — ${d.arti}")
            }

    /** Pisahkan tag aksi/saran dari teks jawaban AI. */
    data class Parsed(val text: String, val actions: List<String>, val suggestions: List<String>)

    fun parseReply(raw: String): Parsed {
        val actions = Regex("""\[\[buka:([a-z_]+)]]""").findAll(raw)
            .map { it.groupValues[1] }.filter { it in ACTION_LABELS }
            .distinct().take(3).toList()
        val suggestions = Regex("""\[\[saran:([^\]]+)]]""").findAll(raw)
            .map { it.groupValues[1].trim() }.filter { it.isNotBlank() }
            .distinct().take(3).toList()
        val text = raw
            .replace(Regex("""\[\[(buka|saran):[^\]]*]]"""), "")
            .replace(Regex("\n{3,}"), "\n\n").trim()
        return Parsed(text, actions, suggestions)
    }

    /** Label sitasi [QS n:m] yang benar-benar disebut AI di jawaban. */
    fun citedAyat(text: String): List<Pair<Int, Int>> =
        Regex("""\[QS\s*(\d{1,3}):(\d{1,3})]""").findAll(text)
            .map { it.groupValues[1].toInt() to it.groupValues[2].toInt() }
            .distinct().take(4).toList()
}
