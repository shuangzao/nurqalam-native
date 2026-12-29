package my.id.nurqalam.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.TimeUnit
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Fitur AI adalah MODUL TERPISAH: paket modul (konfigurasi, saran
 * pertanyaan, instruksi harness) diunduh sekali dari repo release,
 * disimpan di folder app-private, bisa dihapus kapan saja.
 * Token AI tidak pernah ada di APK — chat lewat Cloudflare Worker.
 */
object AiModule {
    private const val MODULE_URL =
        "https://raw.githubusercontent.com/shuangzao/nurqalam-releases/main/modules/ai/module.json"
    private const val WORKER_URL = "https://nurqalam-ai.dadanhidayt0.workers.dev/v1/chat"
    private const val HEALTH_URL = "https://nurqalam-ai.dadanhidayt0.workers.dev/health"

    /**
     * Client bersama khusus Worker. OkHttp fast-fallback mencoba alamat
     * DNS lain bila jalur pertama macet (kasus HP/jaringan lain timeout),
     * connection pool membuat warmup benar-benar dipakai request chat.
     */
    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(75, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .fastFallback(true)
        .connectionPool(ConnectionPool(5, 5, TimeUnit.MINUTES))
        .pingInterval(20, TimeUnit.SECONDS)
        .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
        .build()

    data class Pack(
        val version: Int,
        val greeting: String,
        val suggestions: List<String>,
        val harnessInstruction: String
    )

    private fun dir(ctx: Context) =
        File(ctx.filesDir, "modules/ai").apply { mkdirs() }
    private fun file(ctx: Context) = File(dir(ctx), "module.json")

    fun installed(ctx: Context): Boolean =
        file(ctx).exists() && file(ctx).length() > 200

    fun pack(ctx: Context): Pack? {
        if (!installed(ctx)) return null
        return runCatching {
            val o = JSONObject(file(ctx).readText())
            val sug = o.optJSONArray("suggestions") ?: JSONArray()
            Pack(
                version = o.optInt("version", 1),
                greeting = o.optString("greeting"),
                suggestions = (0 until sug.length()).map { sug.getString(it) },
                harnessInstruction = o.optString("harnessInstruction")
            )
        }.getOrNull()
    }

    /** Unduh modul dengan progres byte real; verifikasi isi sebelum simpan. */
    fun download(ctx: Context, onProgress: (done: Long, total: Long) -> Unit) {
        val tmp = File(dir(ctx), "module.json.tmp")
        val c = URL(MODULE_URL).openConnection() as HttpURLConnection
        c.connectTimeout = 20000; c.readTimeout = 30000
        c.setRequestProperty("User-Agent", "NurQalam/2.4")
        check(c.responseCode in 200..299) { "Server menjawab ${c.responseCode}" }
        val total = c.contentLengthLong
        var done = 0L
        onProgress(0, total)
        c.inputStream.use { input ->
            tmp.outputStream().use { output ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val n = input.read(buf); if (n < 0) break
                    output.write(buf, 0, n); done += n
                    onProgress(done, total)
                }
            }
        }
        val o = JSONObject(tmp.readText())
        check(o.optString("id") == "ai" && o.optInt("version") >= 1) {
            "Paket modul tidak valid"
        }
        val dest = file(ctx)
        if (dest.exists()) dest.delete()
        check(tmp.renameTo(dest)) { "Gagal menyimpan modul" }
        onProgress(done, if (total > 0) total else done)
    }

    fun remove(ctx: Context) {
        // Riwayat chat TIDAK ikut hilang saat modul dihapus/diperbarui.
        dir(ctx).listFiles()?.forEach { it.delete() }
    }

    private fun deviceId(ctx: Context): String {
        val prefs = ctx.getSharedPreferences("nurqalam", Context.MODE_PRIVATE)
        return prefs.getString("ai_device_id", null) ?: UUID.randomUUID()
            .toString().also { prefs.edit().putString("ai_device_id", it).apply() }
    }

    /**
     * Kirim chat ke Worker (token hanya di secret Worker).
     * Body minimal model+messages di sisi Worker: gateway SubQ menolak
     * parameter tambahan seperti max_tokens/stream.
     */
    /** Cache jawaban: pertanyaan sama = kilat, hemat token. */
    fun cachedReply(ctx: Context, key: String): String? =
        ctx.getSharedPreferences("ai_cache", Context.MODE_PRIVATE)
            .getString(key, null)

    fun cacheReply(ctx: Context, key: String, reply: String) {
        val prefs = ctx.getSharedPreferences("ai_cache", Context.MODE_PRIVATE)
        val e = prefs.edit().putString(key, reply)
        if (prefs.all.size > 60) prefs.all.keys.take(20)
            .forEach { e.remove(it) }
        e.apply()
    }

    /** Panaskan koneksi Worker saat chat dibuka: request pertama cepat. */
    fun warmup() {
        runCatching {
            val request = Request.Builder().url(HEALTH_URL)
                .header("User-Agent", "NurQalam/2.5").build()
            http.newCall(request).execute().use { it.body?.string() }
        }
    }

    /** Pesan error aman untuk user: tanpa IP, port, host, atau exception mentah. */
    fun humanError(error: Throwable, online: Boolean = true): String {
        if (!online) return "Kamu sedang offline. Sambungkan internet, lalu coba lagi."
        val safe = error.message.orEmpty()
        if (safe.startsWith("Terlalu banyak pertanyaan") ||
            safe.startsWith("Layanan AI") ||
            safe.startsWith("AI belum bisa menjawab") ||
            safe.startsWith("Jawaban AI kosong")
        ) return safe
        return when (error) {
            is java.net.SocketTimeoutException ->
                "Koneksi ke Nura terlalu lama. Periksa internet, lalu coba lagi."
            is java.net.UnknownHostException,
            is java.net.ConnectException,
            is java.net.NoRouteToHostException,
            is javax.net.ssl.SSLException,
            is java.io.IOException ->
                "Koneksi ke Nura terputus. Periksa internet, lalu coba lagi."
            else -> "Nura belum bisa menjawab. Coba lagi sebentar."
        }
    }

    fun chat(ctx: Context, messages: List<Pair<String, String>>): String {
        val body = JSONObject().put("messages", JSONArray().apply {
            messages.forEach { (role, content) ->
                put(JSONObject().put("role", role).put("content", content))
            }
        }).toString()
        // Idempotency key sama untuk retry otomatis satu pertanyaan.
        val requestId = UUID.randomUUID().toString()
        var lastError: Exception? = null
        for (attempt in 0 until 3) {
            try {
                val request = Request.Builder().url(WORKER_URL)
                    .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .header("X-Device-Id", deviceId(ctx))
                    .header("X-Request-Id", requestId)
                    .header("User-Agent", "NurQalam/2.5")
                    .build()
                val (code, raw) = http.newCall(request).execute().use { response ->
                    response.code to (response.body?.string() ?: "")
                }
                if (code !in 200..299) {
                    val failure = IllegalStateException(
                        when (code) {
                            429 -> "Terlalu banyak pertanyaan. Tunggu sebentar, lalu coba lagi."
                            503 -> "Layanan AI sedang sibuk. Coba lagi sebentar."
                            else -> "AI belum bisa menjawab. Coba lagi sebentar."
                        }
                    )
                    if (code in listOf(502, 503, 504) && attempt < 2) {
                        lastError = failure
                        Thread.sleep(if (attempt == 0) 600 else 1400)
                        continue
                    }
                    throw failure
                }
                val content = JSONObject(raw).optJSONArray("choices")
                    ?.optJSONObject(0)?.optJSONObject("message")?.optString("content")
                    ?.trim().orEmpty()
                check(content.isNotBlank()) { "Jawaban AI kosong. Coba lagi." }
                return content
            } catch (e: java.io.IOException) {
                lastError = e
                if (attempt >= 2) throw e
                Thread.sleep(if (attempt == 0) 600 else 1400)
            }
        }
        throw lastError ?: IllegalStateException("AI belum bisa menjawab. Coba lagi sebentar.")
    }

    // ── Riwayat chat tersimpan lokal ────────────────────────────────────
    data class SavedMessage(val json: JSONObject)

    fun saveHistory(ctx: Context, items: List<JSONObject>) {
        val arr = JSONArray()
        items.takeLast(100).forEach { arr.put(it) }
        ctx.getSharedPreferences("nurqalam", Context.MODE_PRIVATE)
            .edit().putString("ai_history", arr.toString()).commit()
    }

    fun loadHistory(ctx: Context): List<JSONObject> {
        val raw = ctx.getSharedPreferences("nurqalam", Context.MODE_PRIVATE)
            .getString("ai_history", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.getJSONObject(it) }
        }.getOrDefault(emptyList())
    }

    fun clearHistory(ctx: Context) {
        ctx.getSharedPreferences("nurqalam", Context.MODE_PRIVATE)
            .edit().remove("ai_history").commit()
    }
}
