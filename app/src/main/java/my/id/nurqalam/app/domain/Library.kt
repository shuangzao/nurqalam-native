package my.id.nurqalam.app.domain

import android.content.Context
import org.json.JSONObject

data class Guide(
    val id: String, val judul: String, val desc: String,
    val kategori: String, val isi: List<String>
)

data class Doa(val judul: String, val kategori: String, val arab: String, val latin: String, val arti: String)

data class Kuis(val soal: String, val pilihan: List<String>, val benar: Int)

/**
 * Konten panduan/kuis/nama bayi/hijaiyah TIDAK hardcoded di kode:
 * semua dimuat dari assets/content.json (di-cache sekali per proses).
 */
object Content {
    @Volatile private var cache: JSONObject? = null
    @Volatile private var guidesCache: List<Guide>? = null
    @Volatile private var doaCache: List<Doa>? = null
    @Volatile private var kuisCache: List<Kuis>? = null
    @Volatile private var namaCache: List<String>? = null
    @Volatile private var hijaiyahCache: List<Pair<String, String>>? = null
    @Volatile var doaIndex: List<String> = emptyList(); private set
    @Volatile var namaIndex: List<String> = emptyList(); private set
    @Volatile var guideIndex: List<String> = emptyList(); private set
    private val lock = Any()
    @Volatile private var warming = false

    /** Parse + index semua konten di thread latar saat app idle. */
    fun prewarm(ctx: Context) {
        if (warming || doaCache != null) return
        warming = true
        val app = ctx.applicationContext
        Thread({
            runCatching {
                guides(app); doa(app); kuis(app); namaBayi(app); hijaiyah(app)
            }
            warming = false
        }, "nurqalam-content-prewarm").apply { isDaemon = true }.start()
    }

    private fun root(ctx: Context): JSONObject {
        cache?.let { return it }
        return synchronized(lock) {
            cache ?: JSONObject(
                ctx.assets.open("content.json").bufferedReader().use { it.readText() }
            ).also { cache = it }
        }
    }

    fun guides(ctx: Context): List<Guide> {
        guidesCache?.let { return it }
        val arr = root(ctx).getJSONArray("guides")
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            val isi = o.getJSONArray("isi")
            Guide(
                o.getString("id"), o.getString("judul"),
                o.getString("desc"), o.getString("kategori"),
                (0 until isi.length()).map { i -> isi.getString(i) }
            )
        }.also {
            guidesCache = it
            guideIndex = it.map { g -> "${g.judul} ${g.desc} ${g.kategori}".lowercase() }
        }
    }

    fun namaBayi(ctx: Context): List<String> {
        namaCache?.let { return it }
        val arr = root(ctx).getJSONArray("namaBayi")
        return (0 until arr.length()).map { arr.getString(it) }.also {
            namaCache = it; namaIndex = it.map { n -> n.lowercase() }
        }
    }

    fun hijaiyah(ctx: Context): List<Pair<String, String>> {
        hijaiyahCache?.let { return it }
        val arr = root(ctx).getJSONArray("hijaiyah")
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            o.getString("huruf") to o.getString("nama")
        }.also { hijaiyahCache = it }
    }

    fun doa(ctx: Context): List<Doa> {
        doaCache?.let { return it }
        val arr = root(ctx).getJSONArray("doa")
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Doa(o.getString("judul"), o.optString("kategori", "Doa Harian"),
                o.getString("arab"), o.getString("latin"), o.getString("arti"))
        }.also {
            doaCache = it
            doaIndex = it.map { d ->
                "${d.judul} ${d.kategori} ${d.latin} ${d.arti}".lowercase()
            }
        }
    }

    fun kuis(ctx: Context): List<Kuis> {
        kuisCache?.let { return it }
        val arr = root(ctx).getJSONArray("kuis")
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            val p = o.getJSONArray("pilihan")
            Kuis(
                o.getString("soal"),
                (0 until p.length()).map { i -> p.getString(i) },
                o.getInt("benar")
            )
        }.also { kuisCache = it }
    }
}
