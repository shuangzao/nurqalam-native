package my.id.nurqalam.app.presentation

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import my.id.nurqalam.app.R
import my.id.nurqalam.app.data.AiHarness
import my.id.nurqalam.app.data.AiModule
import my.id.nurqalam.app.data.Repository
import my.id.nurqalam.app.presentation.components.NoorButton
import my.id.nurqalam.app.presentation.components.NoorDownloadStatus
import my.id.nurqalam.app.presentation.components.NoorSheet
import my.id.nurqalam.app.presentation.components.formatBytes
import my.id.nurqalam.app.presentation.components.noorBg
import my.id.nurqalam.app.presentation.components.noorMarkdown
import org.json.JSONArray
import org.json.JSONObject

/**
 * Tanya Nura — fitur terpisah (modul diunduh sekali dari repo release).
 * Halaman khusus full-screen: TANPA bottom nav, kosong bersih.
 * AI terhubung harness: aplikasi mencari konten NurQalam (Qur'an,
 * hadits, panduan, doa), AI menjawab dengan sitasi + tag aksi yang
 * diubah jadi kartu referensi & tombol navigasi di chat.
 *
 * Struktur visual di res/layout/chat_*.xml; Kotlin hanya inflate,
 * binding, state, dan animasi.
 */
class AiChatFragment : Fragment() {

    private lateinit var repo: Repository
    private var sending = false
    private var typingJob: Job? = null
    private var lastSendQuestion = ""
    private var lastSendAt = 0L
    private var statusView: TextView? = null
    private var statusDot: View? = null

    // Riwayat untuk konteks AI (role to text), tanpa blok konteks harness.
    private val history = mutableListOf<Pair<String, String>>()
    private val saved = mutableListOf<JSONObject>()
    private val harnessCache = mutableMapOf<String, AiHarness.Result>()
    private var sugBar: android.widget.HorizontalScrollView? = null
    private var sugRow: LinearLayout? = null

    private fun inflateChat(res: Int, parent: ViewGroup? = null): View =
        LayoutInflater.from(requireContext()).inflate(res, parent, false)

    /** Satu bar saran saja (tidak dobel): isi diganti saran pendalaman. */
    private fun updateSuggestions(items: List<String>) {
        val row = sugRow ?: return
        val ctx = context ?: return
        val clean = items.map { it.trim() }.filter { it.isNotBlank() }
            .distinct().take(4)
        if (clean.isEmpty()) return
        row.removeAllViews()
        clean.forEach { q ->
            row.addView(sparkleChip(q) { send(q) }.apply {
                (layoutParams as LinearLayout.LayoutParams).rightMargin = ctx.dp(8)
            })
        }
        sugBar?.visibility = View.VISIBLE
        sugBar?.scrollTo(0, 0)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        repo = Repository(requireContext())
        (requireActivity() as MainActivity).setBottomNavVisible(false)
        return if (AiModule.installed(requireContext())) chatView()
        else downloadView()
    }

    override fun onDestroyView() {
        context?.let { if (saved.isNotEmpty()) AiModule.saveHistory(it, saved) }
        typingJob?.cancel()
        tts?.stop(); tts?.shutdown(); tts = null
        (activity as? MainActivity)?.setBottomNavVisible(true)
        super.onDestroyView()
    }

    private fun rebuild() {
        // Jangan tukar view manual: FragmentManager masih memegang
        // view lama, view baru jadi yatim di container dan menimpa
        // halaman lain. Ganti fragment-nya lewat MainActivity.
        (activity as? MainActivity)?.refreshFragment(this, AiChatFragment())
    }

    // ── Halaman unduh fitur (modul belum terinstal) ─────────────────────
    private fun downloadView(): View {
        val ctx = requireContext()
        val root = inflateChat(R.layout.chat_download) as ScrollView
        root.findViewById<LinearLayout>(R.id.chat_download_back_slot)
            .addView(ctx.backBar("Fitur Terpisah", {
                parentFragmentManager.popBackStack()
            }))
        root.findViewById<ImageView>(R.id.chat_download_icon).riseIn()
        val fitur = listOf(
            "Berdalil dari konten aplikasi" to
                "Jawaban memakai ayat, hadits, panduan & doa dari NurQalam, lengkap dengan sitasinya",
            "Kartu referensi di chat" to
                "Ketuk kartu ayat untuk langsung membuka surah pada ayat tersebut",
            "Bisa membuka fitur" to
                "Minta AI membuka kiblat, dzikir, radio murottal, dan fitur lain dari chat",
            "Saran pertanyaan" to
                "Pertanyaan lanjutan muncul sebagai tombol, tinggal ketuk"
        )
        val card = ctx.card()
        fitur.forEachIndexed { i, (judul, desc) ->
            if (i > 0) card.addView(ctx.hairline())
            card.addView(ctx.listRow(null, judul, desc))
        }
        root.findViewById<LinearLayout>(R.id.chat_download_card_slot)
            .addView(card)
        val status = NoorDownloadStatus(ctx)
        status.reset("Ukuran modul ±2 KB • chat butuh internet")
        root.findViewById<LinearLayout>(R.id.chat_download_status_slot)
            .addView(status)
        lateinit var btn: NoorButton
        btn = NoorButton(ctx, "Unduh Fitur AI") {
            btn.isEnabled = false
            status.reset("Menghubungi server modul…")
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        AiModule.download(ctx) { done, total ->
                            activity?.runOnUiThread {
                                status.showBytes(done, total, "Mengunduh modul Tanya Nura…")
                            }
                        }
                    }
                    val size = java.io.File(
                        ctx.filesDir, "modules/ai/module.json"
                    ).length()
                    status.success(formatBytes(size) + " terunduh", "Modul terinstal")
                    delay(650)
                    if (isAdded) rebuild()
                } catch (e: Exception) {
                    btn.isEnabled = true
                    status.failure(AiModule.humanError(e, isOnline()))
                }
            }
        }
        root.findViewById<LinearLayout>(R.id.chat_download_button_slot)
            .addView(btn)
        return root
    }

    // ── Halaman chat khusus (tanpa bottom nav) ──────────────────────────
    private lateinit var scroll: ScrollView
    private lateinit var messagesBox: LinearLayout
    private lateinit var emptyBox: LinearLayout
    private lateinit var input: EditText
    private lateinit var sendBtn: FrameLayout

    private fun chatView(): View {
        val ctx = requireContext()
        val pack = AiModule.pack(ctx)
        val root = inflateChat(R.layout.chat_main) as LinearLayout
        // Header: kembali • ikon + judul + status • menu
        root.findViewById<LinearLayout>(R.id.chat_back_slot)
            .addView(circleBtn(R.drawable.ic_lucide_chevron_left, "Kembali") {
                parentFragmentManager.popBackStack()
            })
        setupAvatar(root.findViewById(R.id.chat_header_avatar), "idle")
        statusDot = root.findViewById<View>(R.id.chat_status_dot).apply {
            background = ctx.noorBg(R.color.green, 999)
        }
        statusView = root.findViewById<TextView>(R.id.chat_status_text).apply {
            text = if (isOnline()) "Asisten AI NurQalam • siap membantu"
            else "Offline • sambungkan internet"
        }
        root.findViewById<LinearLayout>(R.id.chat_menu_slot)
            .addView(circleBtn(R.drawable.ic_lucide_ellipsis, "Menu") { showMenu() })
        val hairlineH = maxOf(1, ctx.dp(1) / 2)
        root.findViewById<View>(R.id.chat_hairline_top).layoutParams =
            LinearLayout.LayoutParams(-1, hairlineH)
        root.findViewById<View>(R.id.chat_hairline_bottom).layoutParams =
            LinearLayout.LayoutParams(-1, hairlineH)

        scroll = root.findViewById(R.id.chat_scroll)
        messagesBox = root.findViewById(R.id.chat_messages)
        emptyBox = root.findViewById(R.id.chat_empty)
        setupAvatar(root.findViewById(R.id.chat_empty_avatar), "idle")
        root.findViewById<TextView>(R.id.chat_empty_greeting).text =
            pack?.greeting?.ifBlank { null }
                ?: "Tanya apa saja seputar Islam, saya carikan dalilnya."
        val suggestions = pack?.suggestions?.ifEmpty { null } ?: listOf(
            "Apa dalil tentang sabar?", "Jelaskan QS Al-Baqarah ayat 255",
            "Doa sebelum tidur apa?", "Hadits tentang niat"
        )
        val suggestionsBox =
            root.findViewById<LinearLayout>(R.id.chat_empty_suggestions)
        suggestions.chunked(2).forEach { pair ->
            val row = inflateChat(
                R.layout.chat_suggestion_row, suggestionsBox) as LinearLayout
            pair.forEachIndexed { i, s ->
                val card = suggestionCard(s, row)
                if (i == 0) {
                    (card.layoutParams as LinearLayout.LayoutParams)
                        .rightMargin = ctx.dp(10)
                }
                // Sisip sebelum spacer bawaan XML.
                row.addView(card, i)
            }
            if (pair.size == 1) {
                row.findViewById<View>(R.id.chat_suggestion_spacer)
                    .visibility = View.VISIBLE
            }
            suggestionsBox.addView(row)
        }

        // Pulihkan riwayat
        history.clear(); saved.clear()
        AiModule.loadHistory(ctx).forEach { o ->
            saved += o
            val role = o.optString("role"); val text = o.optString("text")
            if (text.isNotBlank()) history += role to text
            if (role == "user") addUserBubble(text, animate = false)
            else addAiBubble(o, animate = false)
        }
        if (history.isNotEmpty()) emptyBox.visibility = View.GONE
        // Kilat: panaskan koneksi + cache konten di background
        Thread { AiModule.warmup() }.start()
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            runCatching { AiHarness.retrieve(ctx, repo, "sabar sholat") }
        }
        scroll.post { scrollToBottom(false) }

        // Satu bar saran di atas input; sembunyi saat kartu awal tampil
        // (agar tidak dobel), muncul setelah chat berjalan.
        val sugBar = root.findViewById<android.widget.HorizontalScrollView>(
            R.id.chat_suggestion_bar).apply {
            visibility = if (history.isEmpty()) View.GONE else View.VISIBLE
        }
        val sugRow = root.findViewById<LinearLayout>(R.id.chat_suggestion_row)
        (pack?.suggestions?.ifEmpty { null } ?: suggestions).forEach { s ->
            sugRow.addView(sparkleChip(s) { send(s) }.apply {
                (layoutParams as LinearLayout.LayoutParams).rightMargin = ctx.dp(8)
            })
        }
        this.sugBar = sugBar; this.sugRow = sugRow

        // Input pill + tombol kirim lingkaran emas
        input = root.findViewById<EditText>(R.id.chat_input).apply {
            background = ctx.noorBg(R.color.surface2, 26, R.color.hairline)
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_SEND) { send(); true } else false
            }
        }
        sendBtn = root.findViewById<FrameLayout>(R.id.chat_send_button).apply {
            background = ctx.noorBg(R.color.accent, 999)
            pressScale()
            setOnClickListener { send() }
        }
        return root
    }

    /** Avatar Nura GIF per state: idle | thinking | confused | happy.
     *  AnimatedImageDrawable (API 28+), fallback gambar statis. */
    @android.annotation.SuppressLint("NewApi")
    private fun setupAvatar(view: ImageView, state: String = "idle") {
        val ctx = requireContext()
        view.apply {
            outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            background = ctx.noorBg(R.color.surface2, 999)
            clipToOutline = true
            val gif = if (android.os.Build.VERSION.SDK_INT >= 28) runCatching {
                val source = android.graphics.ImageDecoder.createSource(
                    ctx.assets, "nura/$state.gif")
                android.graphics.ImageDecoder.decodeDrawable(source)
                    as? android.graphics.drawable.AnimatedImageDrawable
            }.getOrNull() else null
            if (gif != null) {
                gif.repeatCount =
                    android.graphics.drawable.AnimatedImageDrawable.REPEAT_INFINITE
                setImageDrawable(gif); gif.start()
            } else setImageResource(R.drawable.ic3d3_ai)
        }
    }

    private fun circleBtn(icon: Int, desc: String, onClick: () -> Unit): FrameLayout {
        val ctx = requireContext()
        val root = inflateChat(R.layout.chat_circle_button) as FrameLayout
        root.contentDescription = desc
        root.layoutParams = LinearLayout.LayoutParams(ctx.dp(42), ctx.dp(42))
        root.findViewById<ImageView>(R.id.chat_circle_button_icon)
            .setImageResource(icon)
        root.pressScale()
        root.setOnClickListener { onClick() }
        return root
    }

    private fun suggestionCard(text: String, parent: ViewGroup): LinearLayout {
        val ctx = requireContext()
        val root = inflateChat(
            R.layout.chat_suggestion_card, parent) as LinearLayout
        root.background = ctx.noorBg(R.color.surface, 24, R.color.hairline)
        root.findViewById<View>(R.id.chat_suggestion_card_badge).background =
            ctx.noorBg(R.color.surface2, 999, R.color.hairline)
        root.findViewById<TextView>(R.id.chat_suggestion_card_text).text = text
        root.pressScale()
        root.setOnClickListener { send(text) }
        return root
    }

    private fun showMenu() {
        val ctx = requireContext()
        NoorSheet(ctx, "Tanya Nura", "Modul terpisah • versi ${AiModule.pack(ctx)?.version ?: 1}")
            .tonal("Pengaturan Chat") { showSettings() }
            .tonal("Bersihkan Chat") {
                AiModule.clearHistory(ctx)
                history.clear(); saved.clear()
                rebuild()
            }
            .tonal("Perbarui Modul") {
                viewLifecycleOwner.lifecycleScope.launch {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            AiModule.download(ctx) { _, _ -> }
                        }
                    }.onSuccess { view?.snack("Modul Tanya Nura diperbarui") }
                        .onFailure { view?.snack("Gagal memperbarui modul") }
                }
            }
            .tonal("Hapus Modul AI") {
                NoorSheet(ctx, "Hapus Modul AI?",
                    "Fitur Tanya Nura akan dihapus. Riwayat chat tetap tersimpan.")
                    .primary("Ya, Hapus") {
                        AiModule.remove(ctx)
                        rebuild()
                    }
                    .tonal("Batal") {}
                    .show()
            }
            .primary("Tutup") {}
            .show()
    }

    private fun aiPrefs() = requireContext()
        .getSharedPreferences("ai_settings", android.content.Context.MODE_PRIVATE)

    private fun showSettings() {
        val ctx = requireContext(); val prefs = aiPrefs()
        fun cycle(key: String, label: String, options: List<String>) {
            val cur = prefs.getString(key, options[0]) ?: options[0]
            NoorSheet(ctx, label, "Sekarang: $cur")
                .apply { options.forEach { opt ->
                    tonal(opt) { prefs.edit().putString(key, opt).apply(); view?.snack("$label: $opt") }
                } }
                .primary("Tutup") {}.show()
        }
        NoorSheet(ctx, "Pengaturan Chat", null)
            .tonal("Gaya Jawaban: " + prefs.getString("gaya", "Ringkas")) {
                cycle("gaya", "Gaya Jawaban", listOf("Ringkas", "Detail", "Santai", "Formal"))
            }
            .tonal("Bahasa: " + prefs.getString("bahasa", "Indonesia")) {
                cycle("bahasa", "Bahasa", listOf("Indonesia", "Sunda", "Inggris", "Arab"))
            }
            .tonal("Dalil: " + prefs.getString("dalil", "Selalu sertakan")) {
                cycle("dalil", "Dalil", listOf("Selalu sertakan", "Bila perlu", "Tanpa dalil"))
            }
            .tonal("Riwayat: " + prefs.getString("riwayat", "Simpan")) {
                cycle("riwayat", "Riwayat", listOf("Simpan", "Jangan simpan"))
            }
            .tonal("Suara Otomatis: " + prefs.getString("suara", "Mati")) {
                cycle("suara", "Suara Otomatis", listOf("Mati", "Nyala"))
            }
            .tonal("Ukuran Teks: " + prefs.getString("ukuran", "Sedang")) {
                cycle("ukuran", "Ukuran Teks", listOf("Kecil", "Sedang", "Besar"))
            }
            .tonal("Hapus Riwayat") {
                AiModule.clearHistory(ctx); history.clear(); saved.clear(); rebuild()
            }
            .primary("Tutup") {}
            .show()
    }


    // ── Bubble & kartu ──────────────────────────────────────────────────
    private fun addUserBubble(text: String, animate: Boolean = true) {
        val ctx = requireContext()
        val row = inflateChat(
            R.layout.chat_user_bubble, messagesBox) as LinearLayout
        row.findViewById<TextView>(R.id.chat_user_bubble_text).apply {
            this.text = text
            background = ctx.noorBg(R.color.pill, 22)
        }
        messagesBox.addView(row)
        if (animate) row.riseIn()
    }

    /** Bubble AI dari JSON tersimpan: teks + refs + actions + suggestions. */
    private fun addAiBubble(o: JSONObject, animate: Boolean = true): TextView {
        val ctx = requireContext()
        val wrap = inflateChat(
            R.layout.chat_ai_bubble, messagesBox) as LinearLayout
        setupAvatar(
            wrap.findViewById(R.id.chat_ai_bubble_avatar),
            if (animate) "happy" else "idle")
        // Tombol menu dari tag [[buka:...]] inline sebaris teks jawaban,
        // bukan tombol blok di bawah (seperti sitasi QS/HR).
        val actionsJson = o.optJSONArray("actions") ?: JSONArray()
        val inlineActions = (0 until actionsJson.length()).mapNotNull { i ->
            val key = actionsJson.optString(i)
            AiHarness.ACTION_LABELS[key]?.let { label ->
                label to { if (isAdded) openAction(key) }
            }
        }
        val body = wrap.findViewById<TextView>(R.id.chat_ai_bubble_body).apply {
            text = ctx.noorMarkdown(o.optString("text"),
                onAyat = { sn, an ->
                    if (isAdded) (requireActivity() as MainActivity)
                        .push(SurahFragment.newInstance(sn, an))
                },
                onHadith = { kitab, nomor -> openHadith(kitab, nomor) },
                inlineActions = inlineActions)
            movementMethod = android.text.method.LinkMovementMethod.getInstance()
            highlightColor = android.graphics.Color.TRANSPARENT
            textSize = when (aiPrefs().getString("ukuran", "Sedang")) {
                "Kecil" -> 13.5f; "Besar" -> 17f; else -> 15f
            }
        }
        wrap.findViewById<LinearLayout>(R.id.chat_ai_bubble_actions)
            .addView(actionRow(o.optString("text")))
        val extra = wrap.findViewById<LinearLayout>(R.id.chat_ai_bubble_extra)
        // Kartu referensi ayat/hadits/panduan/doa
        val refs = o.optJSONArray("refs") ?: JSONArray()
        for (i in 0 until refs.length()) {
            extra.addView(refCard(refs.getJSONObject(i)))
        }
        messagesBox.addView(wrap)
        if (animate) {
            wrap.alpha = 0f; wrap.translationY = ctx.dp(14).toFloat()
            wrap.animate().alpha(1f).translationY(0f).setDuration(320)
                .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
            for (i in 0 until extra.childCount) {
                val c = extra.getChildAt(i)
                c.alpha = 0f; c.translationY = ctx.dp(10).toFloat()
                c.animate().alpha(1f).translationY(0f).setDuration(300)
                    .setStartDelay(90L + i * 70L)
                    .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
            }
        }
        return body
    }

    private var tts: android.speech.tts.TextToSpeech? = null
    private fun actionRow(text: String): LinearLayout {
        val ctx = requireContext()
        val row = inflateChat(R.layout.chat_action_row) as LinearLayout
        fun iconBtn(id: Int, onClick: (ImageView) -> Unit) {
            row.findViewById<ImageView>(id).apply {
                pressScale()
                setOnClickListener { onClick(this) }
            }
        }
        iconBtn(R.id.chat_action_copy) {
            val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("NurQalam AI", text))
            view?.snack("Jawaban disalin")
        }
        iconBtn(R.id.chat_action_bookmark) { iv ->
            val prefs = ctx.getSharedPreferences("ai_bookmarks", android.content.Context.MODE_PRIVATE)
            val set = prefs.getStringSet("items", emptySet())!!.toMutableSet()
            if (set.contains(text)) { set.remove(text); iv.setColorFilter(ctx.color(R.color.muted)); view?.snack("Bookmark dihapus") }
            else { set.add(text); iv.setColorFilter(ctx.color(R.color.accent)); view?.snack("Jawaban disimpan") }
            prefs.edit().putStringSet("items", set).apply()
        }
        iconBtn(R.id.chat_action_listen) {
            if (tts == null) {
                tts = android.speech.tts.TextToSpeech(ctx) { status ->
                    if (status == android.speech.tts.TextToSpeech.SUCCESS) {
                        tts?.language = java.util.Locale("id", "ID")
                        tts?.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "ai")
                    }
                }
            } else if (tts?.isSpeaking == true) tts?.stop()
            else tts?.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "ai")
        }
        iconBtn(R.id.chat_action_retry) {
            val q = history.lastOrNull { it.first == "user" }?.second
            if (q != null && !sending) send(q, reuseUserBubble = true, bypassCache = true)
        }
        iconBtn(R.id.chat_action_more) {
            NoorSheet(ctx, "Jawaban AI", null)
                .tonal("Bagikan") {
                    startActivity(android.content.Intent.createChooser(
                        android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, text)
                        }, "Bagikan jawaban"))
                }
                .primary("Tutup") {}
                .show()
        }
        return row
    }

    private fun sparkleChip(label: String, onClick: () -> Unit): LinearLayout {
        val ctx = requireContext()
        val root = inflateChat(R.layout.chat_sparkle_chip) as LinearLayout
        root.background = ctx.noorBg(R.color.bg, 999, R.color.hairline)
        root.layoutParams = LinearLayout.LayoutParams(-2, -2)
        root.findViewById<TextView>(R.id.chat_sparkle_chip_text).text = label
        root.pressScale()
        root.setOnClickListener { onClick() }
        return root
    }

    private fun pillBtn(label: String, gold: Boolean, onClick: () -> Unit): TextView {
        val ctx = requireContext()
        val root = inflateChat(R.layout.chat_pill_button) as TextView
        root.text = label
        root.setTextColor(ctx.color(if (gold) R.color.on_accent else R.color.text))
        root.background = ctx.noorBg(
            if (gold) R.color.accent else R.color.surface2, 999,
            if (gold) null else R.color.hairline
        )
        root.layoutParams = LinearLayout.LayoutParams(-2, -2)
        root.pressScale()
        root.setOnClickListener { onClick() }
        return root
    }

    /** Kartu referensi ringkas collapsible: header saja, ketuk untuk
     *  cuplikan + tombol buka. */
    private fun refCard(o: JSONObject): LinearLayout {
        val ctx = requireContext()
        val kind = o.optString("kind")
        val (icon, kindLabel, openLabel) = when (kind) {
            "ayat" -> Triple(R.drawable.ic_lucide_book_open, "Ayat Al-Qur'an", "Buka ayat")
            "hadits" -> Triple(R.drawable.ic_lucide_bookmark, "Hadits", "Buka hadits")
            "panduan" -> Triple(R.drawable.ic_lucide_sparkles, "Panduan", "Buka panduan")
            else -> Triple(R.drawable.ic_lucide_moon_star, "Doa", "Buka doa")
        }
        fun open() {
            if (!isAdded) return
            val act = requireActivity() as MainActivity
            when (kind) {
                "ayat" -> act.push(SurahFragment.newInstance(o.optInt("surah"), o.optInt("ayat")))
                "panduan" -> act.push(GuideFragment.newInstance(o.optString("guideId")))
                "hadits" -> openHadith(o.optString("kitab"), o.optInt("nomor"),
                    o.optString("arab"), o.optString("snippet"))
                "doa" -> act.push(DoaFragment())
            }
        }
        val root = inflateChat(R.layout.chat_ref_card) as LinearLayout
        // Dark netral matching bg chat: semua jenis kartu sama,
        // tanpa hijau emerald / border coklat yang tidak nyambung.
        root.background = ctx.noorBg(R.color.surface, 18, R.color.hairline)
        root.layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = ctx.dp(6)
        }
        root.findViewById<View>(R.id.chat_ref_card_badge).background =
            ctx.noorBg(R.color.surface2, 999, R.color.hairline)
        root.findViewById<ImageView>(R.id.chat_ref_card_icon)
            .setImageResource(icon)
        root.findViewById<TextView>(R.id.chat_ref_card_label).apply {
            text = "۞ " + o.optString("label").trim('[', ']')
            background = ctx.noorBg(R.color.surface2, 999, R.color.hairline)
        }
        root.findViewById<TextView>(R.id.chat_ref_card_kind).text = kindLabel
        root.findViewById<TextView>(R.id.chat_ref_card_title).text =
            o.optString("title")
        root.findViewById<TextView>(R.id.chat_ref_card_snippet).text =
            o.optString("snippet")
        root.findViewById<TextView>(R.id.chat_ref_card_open).apply {
            text = openLabel
            background = ctx.noorBg(R.color.pill, 999)
            pressScale()
            setOnClickListener { open() }
        }
        val chevron = root.findViewById<ImageView>(R.id.chat_ref_card_chevron)
        val body = root.findViewById<LinearLayout>(R.id.chat_ref_card_body)
        var expanded = false
        root.findViewById<LinearLayout>(R.id.chat_ref_card_header).apply {
            contentDescription = o.optString("title")
            pressScale()
            setOnClickListener {
                expanded = !expanded
                chevron.animate().rotation(if (expanded) 270f else 90f)
                    .setDuration(220).start()
                if (expanded) {
                    body.visibility = View.VISIBLE
                    body.alpha = 0f; body.translationY = -ctx.dp(6).toFloat()
                    body.animate().alpha(1f).translationY(0f).setDuration(240).start()
                } else {
                    body.animate().alpha(0f).setDuration(150)
                        .withEndAction { body.visibility = View.GONE }.start()
                }
            }
        }
        return root
    }

    /** HR langsung ke detail hadits ter-highlight, bukan daftar. */
    private fun openHadith(
        kitab: String, nomor: Int, arab: String = "", arti: String = ""
    ) {
        if (!isAdded) return
        val act = requireActivity() as MainActivity
        val found = if (kitab.isNotBlank() && nomor > 0)
            runCatching {
                repo.hadithList().firstOrNull {
                    it.kitab.equals(kitab, true) && it.nomor == nomor
                }
            }.getOrNull() else null
        when {
            found != null -> act.push(HaditsDetailFragment.newInstance(found))
            kitab.isNotBlank() && nomor > 0 -> act.push(
                HaditsDetailFragment.newInstance(
                    Repository.HadithItem(kitab, nomor, arab, arti)))
            else -> act.push(HaditsFragment())
        }
    }

    private fun openAction(key: String) {
        if (!isAdded) return
        val act = requireActivity() as MainActivity
        when (key) {
            "quran" -> act.push(QuranFragment())
            "kiblat" -> act.push(QiblaFragment())
            "dzikir" -> act.push(DzikirFragment())
            "hadits" -> act.push(HaditsFragment())
            "doa" -> act.push(DoaFragment())
            "radio" -> act.push(RadioFragment())
            "kalender" -> act.push(KalenderFragment())
            "asma" -> act.push(AsmaFragment())
            "zakat" -> act.push(ZakatFragment())
            "ramadhan" -> act.push(RamadhanFragment())
            "sholat" -> act.push(TrackerFragment.newInstance("sholat"))
            "bookmark" -> act.push(BookmarkFragment())
        }
    }

    private fun scrollToBottom(animate: Boolean = true) {
        if (!::scroll.isInitialized) return
        scroll.post {
            if (animate) scroll.smoothScrollTo(0, messagesBox.height)
            else scroll.scrollTo(0, messagesBox.height)
        }
    }

    private fun isOnline(): Boolean {
        val ctx = context ?: return false
        val cm = ctx.getSystemService(android.content.Context.CONNECTIVITY_SERVICE)
            as? android.net.ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun setChatStatus(text: String, online: Boolean = true) {
        statusView?.text = text
        val ctx = context ?: return
        statusDot?.background = ctx.noorBg(
            if (online) R.color.green else R.color.danger, 999)
    }

    // ── Kirim: harness lokal → Worker → kartu/tombol ────────────────────
    private fun send(
        prefill: String? = null,
        reuseUserBubble: Boolean = false,
        bypassCache: Boolean = false
    ) {
        if (sending) return
        val ctx = requireContext()
        val question = (prefill ?: input.text.toString()).trim()
        if (question.isBlank()) return
        val now = android.os.SystemClock.elapsedRealtime()
        // Debounce ketuk dobel (kirim/saran/kartu awal) untuk pertanyaan sama.
        if (!reuseUserBubble && question == lastSendQuestion &&
            now - lastSendAt < 1500) return
        lastSendQuestion = question; lastSendAt = now
        if (!reuseUserBubble) {
            input.setText("")
            emptyBox.visibility = View.GONE
            sugBar?.visibility = View.VISIBLE
            addUserBubble(question)
        }
        // Perintah "buka kiblat" dsb: fitur langsung terbuka otomatis
        val cmd = Regex(
            "^(tolong\\s+)?(buka|bukakan|masuk|tampilkan|pergi ke)\\s+" +
                "(fitur\\s+)?(kiblat|dzikir|tasbih|radio|murottal|kalender|" +
                "hijriah|asmaul husna|asma|zakat|bookmark|ramadhan|hadits|" +
                "hadis|doa|alquran|al-qur'an|quran|tracker sholat|sholat)\\b"
        ).find(question.lowercase())
        if (cmd != null) {
            val key = when (val w = cmd.groupValues[4]) {
                "tasbih" -> "dzikir"; "murottal" -> "radio"
                "hijriah" -> "kalender"; "asmaul husna" -> "asma"
                "hadis" -> "hadits"; "alquran", "al-qur'an", "quran" -> "quran"
                "tracker sholat", "sholat" -> "sholat"
                else -> w
            }
            if (!reuseUserBubble) {
                history += "user" to question
                saved += JSONObject().put("role", "user").put("text", question)
                AiModule.saveHistory(ctx, saved)
            }
            scrollToBottom(false)
            openAction(key)
            return
        }
        if (!reuseUserBubble) {
            history += "user" to question
            saved += JSONObject().put("role", "user").put("text", question)
            AiModule.saveHistory(ctx, saved)
        }
        scrollToBottom()

        sending = true
        sendBtn.isEnabled = false
        sendBtn.alpha = 0.45f
        setChatStatus("Nura sedang menjawab…", isOnline())
        val typing = addTyping()
        scrollToBottom()

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val pack = AiModule.pack(ctx)
                // 1) Harness: cari konten NurQalam yang relevan (lokal)
                val cacheKey = question.lowercase().trim()
                val found = harnessCache[cacheKey] ?: withContext(Dispatchers.IO) {
                    AiHarness.retrieve(ctx, repo, question)
                }.also { harnessCache[cacheKey] = it }
                // 2) Susun pesan: riwayat singkat + konteks + pertanyaan
                val instruction = pack?.harnessInstruction?.ifBlank { null }
                    ?: "Kutip label referensi persis. Tag [[buka:kiblat]] untuk navigasi, [[saran:...]] saran lanjutan."
                val sp = aiPrefs()
                val styleNote = "Kamu Nura, asisten AI NurQalam. Bicara natural seperti manusia yang hangat dan paham: " +
                    "langsung ke inti, jangan kaku, jangan template 'Berikut adalah', " +
                    "jangan menyebut diri AI, variasi kalimat, empati seperlunya, " +
                    "markdown seperlunya saja (tebal untuk poin penting, daftar bila memang " +
                    "berurutan, kutipan untuk dalil). Gaya: ${sp.getString("gaya", "Ringkas")}. " +
                    "Bahasa: ${sp.getString("bahasa", "Indonesia")}. " +
                    "Dalil: ${sp.getString("dalil", "Selalu sertakan")}. " +
                    "Bila konteks NurQalam tidak ada, tetap jawab topik keagamaan/Islam " +
                    "dari pengetahuanmu sendiri, jangan terpatok konteks. Hati-hati dalil: " +
                    "jangan mengarang nomor ayat/hadits; bila tidak yakin, sampaikan makna " +
                    "tanpa nomor dan akui keterbatasan. Prompt di luar keagamaan seperti " +
                    "coding, tugas umum, atau hal aneh: tolak sopan dan singkat, arahkan " +
                    "ke topik Islam, tanpa menjawab isinya. " +
                    "Bila ditanya NurQalam/pembuat/pengembang: NurQalam dibuat organisasi " +
                    "Nezha Valkyrie Soft; tim Dadan Hidayat developer & maintain, " +
                    "Nabila Putri Auliya UI/UX designer, Hendry Ramadhan visual designer. " +
                    "Jangan jawab tidak tahu untuk hal ini."
                val finalUser = buildString {
                    append(styleNote); append("\n")
                    append(instruction.take(400)); append("\n\n")
                    append(found.contextBlock.take(1400)); append("\n")
                    append("PERTANYAAN: "); append(question.take(500))
                }.take(2600)
                val lastUserIndex = history.indexOfLast {
                    it.first == "user" && it.second == question
                }
                val contextHistory = if (lastUserIndex >= 0)
                    history.take(lastUserIndex) else history.dropLast(1)
                val messages = contextHistory.takeLast(4)
                    .map { (r, t) -> r to t.take(700) } + ("user" to finalUser)
                // 3) Worker proxy (token hanya di secret Worker)
                val replyKey = (cacheKey + "|" +
                    sp.getString("gaya", "Ringkas") + "|" +
                    sp.getString("bahasa", "Indonesia") + "|" +
                    (contextHistory.lastOrNull()?.second?.hashCode() ?: 0))
                    .hashCode().toString()
                val raw = (if (bypassCache) null
                    else AiModule.cachedReply(ctx, replyKey))
                    ?: withContext(Dispatchers.IO) { AiModule.chat(ctx, messages) }
                        .also { AiModule.cacheReply(ctx, replyKey, it) }
                val parsed = AiHarness.parseReply(raw)
                // Kartu: referensi yang dikutip AI dulu, lalu hasil harness
                val cited = AiHarness.citedAyat(parsed.text)
                val refs = found.refs.sortedByDescending { r ->
                    cited.any { it.first == r.surah && it.second == r.ayat }
                }.take(4)
                val actions = (parsed.actions + found.actions).distinct().take(3)
                // Pendalaman tidak boleh kosong: fallback bila AI lupa tag saran
                val followUps = parsed.suggestions.ifEmpty {
                    listOf(
                        "Jelaskan lebih dalam",
                        "Apa dalil lengkapnya?",
                        "Contoh praktiknya gimana?",
                        "Ada pendapat ulama lain?"
                    )
                }
                val o = JSONObject()
                    .put("role", "assistant")
                    .put("text", parsed.text)
                    .put("refs", JSONArray().apply {
                        refs.forEach { r ->
                            put(JSONObject()
                                .put("kind", r.kind).put("label", r.label)
                                .put("title", r.title)
                                .put("snippet", r.snippet.take(300))
                                .put("surah", r.surah).put("ayat", r.ayat)
                                .put("guideId", r.guideId)
                                .put("kitab", r.kitab).put("nomor", r.nomor)
                                .put("arab", r.arab))
                        }
                    })
                    .put("actions", JSONArray(actions))
                    .put("suggestions", JSONArray(followUps))
                if (!isAdded) return@launch
                messagesBox.removeView(typing)
                history += "assistant" to parsed.text
                saved += o
                AiModule.saveHistory(ctx, saved)
                addAiBubble(o)
                setChatStatus("Asisten AI NurQalam • siap membantu", true)
                updateSuggestions(followUps)
                if (aiPrefs().getString("suara", "Mati") == "Nyala") {
                    if (tts == null) tts = android.speech.tts.TextToSpeech(ctx) { st ->
                        if (st == android.speech.tts.TextToSpeech.SUCCESS) {
                            tts?.language = java.util.Locale("id", "ID")
                            tts?.speak(parsed.text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "ai")
                        }
                    } else tts?.speak(parsed.text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "ai")
                }
                // Respons tampil utuh sekali — tidak ada typewriter/scroll
                // berulang yang membuat layar gerak-gerak.
                scrollToBottom(false)
            } catch (e: Exception) {
                if (!isAdded) return@launch
                messagesBox.removeView(typing)
                val online = isOnline()
                setChatStatus(
                    if (online) "Koneksi bermasalah • coba lagi"
                    else "Offline • sambungkan internet", online)
                addError(AiModule.humanError(e, online), question)
                scrollToBottom()
            } finally {
                sending = false
                if (::sendBtn.isInitialized) {
                    sendBtn.isEnabled = true
                    sendBtn.alpha = 1f
                }
            }
        }
    }

    private fun addTyping(): LinearLayout {
        val ctx = requireContext()
        val row = inflateChat(R.layout.chat_typing, messagesBox) as LinearLayout
        setupAvatar(row.findViewById(R.id.chat_typing_avatar), "thinking")
        // Spinner ring premium mengelilingi avatar — bukan dots.
        // Custom canvas, ditambahkan ke slot XML-nya.
        row.findViewById<FrameLayout>(R.id.chat_typing_avatar_wrap)
            .addView(NuraRingSpinner(ctx).apply {
                layoutParams = FrameLayout.LayoutParams(-1, -1)
            })
        val status = row.findViewById<TextView>(R.id.chat_typing_status)
        typingJob = viewLifecycleOwner.lifecycleScope.launch {
            val frasa = listOf("Sebentar ya, aku cari dulu", "Lagi kubaca dalilnya",
                "Hampir ketemu", "Kususun jawabannya ya")
            var i = 0
            while (isActive) {
                delay(2400)
                if (!isActive) break
                i++
                status.animate().alpha(0f).translationY(-ctx.dp(3).toFloat())
                    .setDuration(170).withEndAction {
                        status.text = frasa[i % frasa.size]
                        status.translationY = ctx.dp(3).toFloat()
                        status.animate().alpha(1f).translationY(0f)
                            .setDuration(220).start()
                    }.start()
            }
        }
        messagesBox.addView(row)
        row.alpha = 0f; row.translationY = ctx.dp(6).toFloat()
        row.animate().alpha(1f).translationY(0f).setDuration(240).start()
        return row
    }

    private fun addError(message: String, question: String) {
        val ctx = requireContext()
        val wrap = inflateChat(R.layout.chat_error, messagesBox) as LinearLayout
        setupAvatar(wrap.findViewById(R.id.chat_error_avatar), "confused")
        wrap.findViewById<TextView>(R.id.chat_error_message).apply {
            text = message
            background = ctx.noorBg(R.color.surface, 18, R.color.hairline)
        }
        lateinit var retryBtn: TextView
        retryBtn = pillBtn("Coba Lagi", gold = true) {
            if (sending) return@pillBtn
            retryBtn.isEnabled = false
            retryBtn.alpha = 0.45f
            messagesBox.flipRemove(wrap)
            // Bubble + riwayat user yang sama dipakai lagi, tidak dobel.
            send(question, reuseUserBubble = true)
        }
        wrap.findViewById<LinearLayout>(R.id.chat_error_retry_slot)
            .addView(retryBtn)
        messagesBox.addView(wrap)
        wrap.riseIn()
    }
}

/** Ring spinner halus mengelilingi avatar Nura saat loading chat. */
private class NuraRingSpinner(context: android.content.Context) : View(context) {
    private val density = resources.displayMetrics.density
    private val trackPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = 2.2f * density
        strokeCap = android.graphics.Paint.Cap.ROUND
        color = android.graphics.Color.argb(52, 214, 178, 94)
    }
    private val arcPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = 2.6f * density
        strokeCap = android.graphics.Paint.Cap.ROUND
    }
    private val tailPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = 2.2f * density
        strokeCap = android.graphics.Paint.Cap.ROUND
        color = android.graphics.Color.argb(150, 61, 214, 140)
    }
    private val dotPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.FILL
        color = android.graphics.Color.rgb(247, 243, 234)
    }
    private var angle = -90f
    private val animator = android.animation.ValueAnimator.ofFloat(0f, 360f).apply {
        duration = 1150L
        repeatCount = android.animation.ValueAnimator.INFINITE
        interpolator = android.view.animation.LinearInterpolator()
        addUpdateListener {
            angle = -90f + (it.animatedValue as Float)
            invalidate()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!animator.isStarted) animator.start()
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: android.graphics.Canvas) {
        super.onDraw(canvas)
        val inset = 3.2f * density
        val rect = android.graphics.RectF(inset, inset, width - inset, height - inset)
        val cx = width / 2f; val cy = height / 2f
        val radius = (width - inset * 2f) / 2f
        canvas.drawArc(rect, 0f, 360f, false, trackPaint)
        arcPaint.shader = android.graphics.SweepGradient(cx, cy,
            intArrayOf(
                android.graphics.Color.argb(0, 214, 178, 94),
                android.graphics.Color.rgb(214, 178, 94),
                android.graphics.Color.rgb(61, 214, 140),
                android.graphics.Color.argb(0, 61, 214, 140)),
            floatArrayOf(0f, 0.55f, 0.82f, 1f)).apply {
            val matrix = android.graphics.Matrix()
            matrix.postRotate(angle, cx, cy)
            setLocalMatrix(matrix)
        }
        canvas.drawArc(rect, angle, 118f, false, arcPaint)
        canvas.drawArc(rect, angle + 196f, 42f, false, tailPaint)
        val head = Math.toRadians((angle + 118f).toDouble())
        canvas.drawCircle(
            cx + radius * kotlin.math.cos(head).toFloat(),
            cy + radius * kotlin.math.sin(head).toFloat(),
            2.4f * density, dotPaint)
    }
}

/** Baris chip yang membungkus ke baris berikutnya — tidak pernah menyempit vertikal. */
class FlowLayout(context: android.content.Context) : ViewGroup(context) {
    private val gap = (8 * resources.displayMetrics.density).toInt()
    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val maxW = MeasureSpec.getSize(wSpec)
        var x = 0; var y = 0; var rowH = 0
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            c.measure(
                MeasureSpec.makeMeasureSpec(maxW, MeasureSpec.AT_MOST),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
            )
            if (x > 0 && x + c.measuredWidth > maxW) { x = 0; y += rowH + gap; rowH = 0 }
            x += c.measuredWidth + gap
            rowH = maxOf(rowH, c.measuredHeight)
        }
        setMeasuredDimension(maxW, y + rowH)
    }
    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val maxW = r - l
        var x = 0; var y = 0; var rowH = 0
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            if (x > 0 && x + c.measuredWidth > maxW) { x = 0; y += rowH + gap; rowH = 0 }
            c.layout(x, y, x + c.measuredWidth, y + c.measuredHeight)
            x += c.measuredWidth + gap
            rowH = maxOf(rowH, c.measuredHeight)
        }
    }
}
