package my.id.nurqalam.app.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import my.id.nurqalam.app.R
import my.id.nurqalam.app.domain.Surah
import my.id.nurqalam.app.presentation.MainActivity
import java.util.concurrent.Executors

/** Keadaan radio yang dibaca UI (player tetap hidup di service). */
object RadioState {
    @Volatile var surahNomor: Int = 0
    @Volatile var surahLatin: String = ""
    @Volatile var surahArab: String = ""
    @Volatile var surahArti: String = ""
    @Volatile var surahTurun: String = ""
    @Volatile var ayat: Int = 0
    @Volatile var totalAyat: Int = 0
    @Volatile var playing: Boolean = false
    @Volatile var loading: Boolean = false
    @Volatile var error: String? = null
    @Volatile var positionMs: Int = 0
    @Volatile var durationMs: Int = 0
    /** 0 mati, 1 ulang surah. */
    @Volatile var repeatMode: Int = 0
    @Volatile var qari: String = ""
    @Volatile var versionSlug: String = ""
    val active: Boolean get() = surahNomor > 0
}

/**
 * Radio Murottal: foreground service + MediaSession, notifikasi player
 * kayak Spotify (prev/play/next, judul surah & ayat). Memutar murottal
 * per ayat Al-Afasi untuk semua 114 surah, otomatis lanjut ayat dan
 * surah berikutnya; audio tercache offline sesudah pernah diputar.
 */
class RadioService : Service() {
    private var player: MediaPlayer? = null
    private var session: MediaSessionCompat? = null
    private val io = Executors.newSingleThreadExecutor()
    private var surah: Surah? = null
    private var paused: Boolean = false
    @Volatile private var prepared: Boolean = false
    @Volatile private var pendingPlay: Boolean = true
    private var playGen = 0 // anti loncat: callback player lama diabaikan
    private val ticker = android.os.Handler(android.os.Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            val p = player
            if (p != null) runCatching {
                RadioState.positionMs = p.currentPosition.coerceAtLeast(0)
                RadioState.durationMs = p.duration.coerceAtLeast(0)
            }
            ticker.postDelayed(this, 350)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Radio Murottal", NotificationManager.IMPORTANCE_LOW)
        )
        ticker.post(tick)
        session = MediaSessionCompat(this, "NurQalamRadio").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() = toggle(play = true)
                override fun onPause() = toggle(play = false)
                override fun onSkipToNext() = step(1)
                override fun onSkipToPrevious() = step(-1)
                override fun onStop() = stopRadio()
                override fun onSeekTo(pos: Long) = seekTo(pos.toInt())
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Wajib: startForegroundService harus dibalas startForeground segera
        // untuk SEMUA aksi, bukan hanya PLAY — aksi toggle/next/stop/seek
        // saat service belum jalan memicu ForegroundServiceDidNotStartInTime.
        startForegroundCompat(buildNotification(
            if (RadioState.active) "Radio Murottal" else "Memuat murottal…"))
        if (intent == null || (intent.action != ACTION_PLAY_SURAH && !RadioState.active)) {
            stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
            return START_NOT_STICKY
        }
        when (intent.action) {
            ACTION_PLAY_SURAH -> playSurah(intent.getIntExtra(EXTRA_SURAH, 1))
            ACTION_TOGGLE -> toggle()
            ACTION_NEXT -> step(1)
            ACTION_PREV -> step(-1)
            ACTION_STOP -> stopRadio()
            ACTION_SEEK -> seekTo(intent.getIntExtra(EXTRA_POSITION, 0))
            ACTION_REPEAT -> {
                RadioState.repeatMode = (RadioState.repeatMode + 1) % 2
                updateNotification()
            }
        }
        return START_STICKY
    }

    private fun playSurah(nomor: Int) {
        val gen = ++playGen
        RadioState.loading = true; RadioState.error = null
        startForegroundCompat(buildNotification("Memuat murottal…"))
        io.execute {
            try {
                val s = Repository(this).surahList().first { it.nomor == nomor }
                if (gen != playGen) return@execute
                surah = s
                val v = Murottal.selected(this)
                if (!Murottal.available(v, nomor)) {
                    RadioState.apply {
                        surahNomor = s.nomor; surahLatin = s.latin; surahArab = s.nama
                        surahArti = s.arti; surahTurun = s.turun
                        totalAyat = s.ayat; loading = false; playing = false
                        qari = v.qari; versionSlug = v.slug
                        error = "Surah ini tidak ada di versi Anak (61 file). " +
                            "Pilih surah lain atau ganti versi."
                    }
                    surah = s; updateSession(); updateNotification(); return@execute
                }
                val local = Murottal.localFile(this, v, nomor)
                val sources = if (local.exists() && local.length() > 10_000)
                    listOf(local.absolutePath) else Murottal.streamUrls(v, nomor)
                RadioState.apply {
                    surahNomor = s.nomor; surahLatin = s.latin; surahArab = s.nama
                    surahArti = s.arti; surahTurun = s.turun
                    ayat = 0; totalAyat = s.ayat; loading = true; playing = false
                    positionMs = 0; durationMs = 0
                    qari = v.qari; versionSlug = v.slug
                }
                updateSession(); updateNotification()
                fun attempt(index: Int) {
                    if (gen != playGen) return
                    if (index >= sources.size) {
                        RadioState.loading = false; RadioState.playing = false
                        RadioState.error = "Audio belum bisa dimuat. " +
                            "Periksa koneksi, lalu ketuk putar lagi."
                        updateNotification(); return
                    }
                    player?.release(); prepared = false; pendingPlay = true
                    val mp = MediaPlayer(); player = mp
                    runCatching {
                        mp.setAudioAttributes(
                            android.media.AudioAttributes.Builder()
                                .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                                .setContentType(
                                    android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build())
                        mp.setDataSource(sources[index])
                    }.onFailure { attempt(index + 1); return }
                    mp.setOnPreparedListener {
                        if (gen != playGen || player !== mp) return@setOnPreparedListener
                        RadioState.durationMs = runCatching { it.duration }
                            .getOrDefault(0).coerceAtLeast(0)
                        prepared = true
                        if (pendingPlay) {
                            runCatching { it.start() }
                            RadioState.playing = true; paused = false
                        } else { RadioState.playing = false; paused = true }
                        RadioState.loading = false
                        RadioState.error = null
                        updateSession(); updateNotification()
                    }
                    mp.setOnCompletionListener {
                        if (player !== mp || gen != playGen) return@setOnCompletionListener
                        val vv = Murottal.selected(this@RadioService)
                        playSurah(if (RadioState.repeatMode == 1) nomor
                            else Murottal.nextAvailable(vv, nomor, 1))
                    }
                    mp.setOnErrorListener { _, _, _ ->
                        if (player === mp && gen == playGen) attempt(index + 1)
                        true
                    }
                    runCatching { mp.prepareAsync() }
                        .onFailure { attempt(index + 1) }
                }
                attempt(0)
            } catch (e: Exception) {
                RadioState.loading = false
                RadioState.error = "Audio belum bisa dimuat. Periksa koneksi, lalu ketuk putar lagi."
                updateNotification()
            }
        }
    }

    private fun seekTo(position: Int) {
        val p = player ?: return
        runCatching {
            val duration = p.duration.coerceAtLeast(0)
            val target = if (duration > 0) position.coerceIn(0, duration) else position.coerceAtLeast(0)
            p.seekTo(target)
            RadioState.positionMs = target
            if (duration > 0) RadioState.durationMs = duration
        }
        updateSession(); updateNotification()
    }

    private fun toggle(play: Boolean? = null) {
        val p = player ?: run {
            if (RadioState.active) playSurah(RadioState.surahNomor)
            return
        }
        // Guard IllegalState: start/pause/isPlaying ilegal saat preparing.
        if (!prepared) {
            pendingPlay = play ?: !pendingPlay
            RadioState.loading = pendingPlay; RadioState.playing = false
            updateSession(); updateNotification(); return
        }
        val playingNow = runCatching { p.isPlaying }.getOrDefault(false)
        val wantPlay = play ?: !playingNow
        runCatching {
            if (wantPlay && !playingNow) {
                p.start(); paused = false; RadioState.playing = true
            } else if (!wantPlay && playingNow) {
                p.pause(); paused = true; RadioState.playing = false
            }
        }.onFailure { RadioState.playing = runCatching { p.isPlaying }.getOrDefault(false) }
        updateSession(); updateNotification()
    }

    private fun step(delta: Int) {
        val cur = RadioState.surahNomor
        if (cur <= 0) return
        playSurah(Murottal.nextAvailable(Murottal.selected(this), cur, delta))
    }

    private fun stopRadio() {
        playGen++; prepared = false
        player?.release(); player = null
        RadioState.apply {
            surahNomor = 0; ayat = 0; playing = false; loading = false
            positionMs = 0; durationMs = 0
        }
        session?.isActive = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        ticker.removeCallbacks(tick)
        player?.release(); player = null
        session?.release()
        io.shutdown()
        super.onDestroy()
    }

    private fun updateSession() {
        val s = surah ?: return
        session?.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, s.latin)
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, RadioState.qari)
                .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, "NurQalam Radio Murottal")
                .build()
        )
        val state = if (RadioState.playing) PlaybackStateCompat.STATE_PLAYING
            else PlaybackStateCompat.STATE_PAUSED
        session?.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or
                        PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                        PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                        PlaybackStateCompat.ACTION_STOP or
                        PlaybackStateCompat.ACTION_SEEK_TO
                )
                .setState(state, RadioState.positionMs.toLong(), 1f)
                .build()
        )
    }

    private fun pending(action: String, code: Int): PendingIntent {
        val intent = Intent(this, RadioService::class.java).setAction(action)
        return PendingIntent.getService(
            this, code, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildNotification(statusOverride: String? = null): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = if (RadioState.active)
            RadioState.surahLatin
        else "Radio Murottal"
        val text = statusOverride ?: when {
            RadioState.loading -> "Memuat audio…"
            RadioState.playing -> "${RadioState.qari} • memutar"
            else -> "${RadioState.qari} • jeda"
        }
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_lucide_moon_star)
            .setContentTitle(title)
            .setContentText(text)
            .setSubText("NurQalam")
            .setContentIntent(open)
            .setOngoing(RadioState.playing)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(R.drawable.ic_lucide_chevron_left, "Sebelumnya",
                pending(ACTION_PREV, 1))
            .addAction(
                if (RadioState.playing) R.drawable.ic_lucide_pause
                else R.drawable.ic_lucide_play,
                if (RadioState.playing) "Jeda" else "Putar",
                pending(ACTION_TOGGLE, 2)
            )
            .addAction(R.drawable.ic_lucide_chevron_right, "Berikutnya",
                pending(ACTION_NEXT, 3))
            .addAction(R.drawable.ic_lucide_x, "Berhenti", pending(ACTION_STOP, 4))
            .setStyle(
                androidx.media.app.NotificationCompat.MediaStyle()
                    .setMediaSession(session?.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .build()
    }

    private fun updateNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIF_ID, buildNotification())
    }

    private fun startForegroundCompat(notif: Notification) {
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(
                NOTIF_ID, notif,
                if (Build.VERSION.SDK_INT >= 34)
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
            )
        } else startForeground(NOTIF_ID, notif)
    }

    companion object {
        private const val CHANNEL = "radio_murottal"
        private const val NOTIF_ID = 77
        const val ACTION_PLAY_SURAH = "my.id.nurqalam.RADIO_PLAY_SURAH"
        const val ACTION_TOGGLE = "my.id.nurqalam.RADIO_TOGGLE"
        const val ACTION_NEXT = "my.id.nurqalam.RADIO_NEXT"
        const val ACTION_PREV = "my.id.nurqalam.RADIO_PREV"
        const val ACTION_STOP = "my.id.nurqalam.RADIO_STOP"
        const val ACTION_SEEK = "my.id.nurqalam.RADIO_SEEK"
        const val ACTION_REPEAT = "my.id.nurqalam.RADIO_REPEAT"
        const val EXTRA_SURAH = "surah"
        const val EXTRA_POSITION = "position"

        fun playSurah(ctx: Context, nomor: Int) {
            val intent = Intent(ctx, RadioService::class.java)
                .setAction(ACTION_PLAY_SURAH).putExtra(EXTRA_SURAH, nomor)
            runCatching { if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(intent) else ctx.startService(intent) }
        }

        fun seek(ctx: Context, positionMs: Int) {
            val intent = Intent(ctx, RadioService::class.java)
                .setAction(ACTION_SEEK).putExtra(EXTRA_POSITION, positionMs)
            runCatching { if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(intent) else ctx.startService(intent) }
        }

        fun send(ctx: Context, action: String) {
            val intent = Intent(ctx, RadioService::class.java).setAction(action)
            runCatching { if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(intent) else ctx.startService(intent) }
        }
    }
}

