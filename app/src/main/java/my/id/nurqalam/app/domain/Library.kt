package my.id.nurqalam.app.domain

import android.content.Context
import org.json.JSONObject

data class Guide(
    val id: String, val judul: String, val desc: String,
    val kategori: String, val isi: List<String>
)

data class Kuis(val soal: String, val pilihan: List<String>, val benar: Int)

/**
 * Konten panduan/kuis/nama bayi/hijaiyah TIDAK hardcoded di kode:
 * semua dimuat dari assets/content.json (di-cache sekali per proses).
 */
object Content {
    private var cache: JSONObject? = null

    private fun root(ctx: Context): JSONObject {
        cache?.let { return it }
        val raw = ctx.assets.open("content.json")
            .bufferedReader().use { it.readText() }
        return JSONObject(raw).also { cache = it }
    }

    fun guides(ctx: Context): List<Guide> {
        val arr = root(ctx).getJSONArray("guides")
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            val isi = o.getJSONArray("isi")
            Guide(
                o.getString("id"), o.getString("judul"),
                o.getString("desc"), o.getString("kategori"),
                (0 until isi.length()).map { i -> isi.getString(i) }
            )
        }
    }

    fun namaBayi(ctx: Context): List<String> {
        val arr = root(ctx).getJSONArray("namaBayi")
        return (0 until arr.length()).map { arr.getString(it) }
    }

    fun hijaiyah(ctx: Context): List<Pair<String, String>> {
        val arr = root(ctx).getJSONArray("hijaiyah")
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            o.getString("huruf") to o.getString("nama")
        }
    }

    fun kuis(ctx: Context): List<Kuis> {
        val arr = root(ctx).getJSONArray("kuis")
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            val p = o.getJSONArray("pilihan")
            Kuis(
                o.getString("soal"),
                (0 until p.length()).map { i -> p.getString(i) },
                o.getInt("benar")
            )
        }
    }
}
