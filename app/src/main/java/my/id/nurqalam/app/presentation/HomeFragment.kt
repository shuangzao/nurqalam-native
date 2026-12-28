package my.id.nurqalam.app.presentation

import android.Manifest
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.google.android.material.button.MaterialButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import my.id.nurqalam.app.NurQalamApp
import my.id.nurqalam.app.R
import my.id.nurqalam.app.data.AdhanScheduler
import my.id.nurqalam.app.data.Repository
import my.id.nurqalam.app.data.SahurAlarm
import com.google.android.material.materialswitch.MaterialSwitch
import java.util.Calendar

class HomeFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_home, container, false)
        val root = view.findViewById<LinearLayout>(R.id.root)
        val ctx = requireContext()
        val act = requireActivity() as MainActivity
        NurQalamApp.checkCrash(act)
        root.addView(ctx.heroIcon(R.drawable.ic3d_masjid))
        root.addView(ctx.title("NurQalam"))
        root.addView(ctx.sub("Ahlan wa Sahlan — menemani ibadah harian & belajar Al-Qur'an"))
        val repoHome = Repository(ctx)
        val streakCard = ctx.card()
        streakCard.addView(ctx.title("Streak Ibadah", 19f))
        streakCard.addView(ctx.sub("Ayat dibaca hari ini: ${repoHome.intGet("ayat_hari_ini")} dari 10 • mulai streak dengan satu ayat saja."))
        streakCard.addView(MaterialButton(ctx).apply { text = "Mulai Membaca Al-Qur'an"; setOnClickListener { act.push(QuranFragment()) } })
        root.addView(streakCard)
        val hadits = ctx.card()
        hadits.addView(ctx.title("Hadits Hari Ini · Arbain 24", 19f))
        hadits.addView(ctx.sub("Janganlah kalian saling menzhalimi — hadits qudsi dari Abu Dzar Al-Ghifary (HR. Muslim)."))
        hadits.addView(MaterialButton(ctx).apply { text = "Baca 42 Hadits Arbain"; setOnClickListener { act.push(GuideFragment.newInstance("hadits")) } })
        root.addView(hadits)
        root.addView(ctx.sectionHeader("Menu Utama"))
        root.addView(ctx.featureGrid(listOf(
            Feature(R.drawable.ic3d_quran, "Al-Qur'an") { act.push(QuranFragment()) },
            Feature(R.drawable.ic3d_qibla, "Kiblat") { act.push(QiblaFragment()) },
            Feature(R.drawable.ic3d_tasbih, "Dzikir") { act.push(DzikirFragment()) },
            Feature(R.drawable.ic3d_calendar, "Semua Fitur") { act.push(LibraryFragment()) },
            Feature(R.drawable.ic3d_moon, "Ramadhan") { act.push(RamadhanFragment()) },
            Feature(R.drawable.ic3d_sedekah, "Zakat") { act.push(MoreFragment()) },
            Feature(R.drawable.ic3d_masjid, "Sholat Tracker") { act.push(TrackerFragment.newInstance("sholat")) },
            Feature(R.drawable.ic3d_alarm, "Radio Murottal") { act.push(RadioFragment()) }
        )))
        val status = ctx.sub("Memuat jadwal…"); root.addView(status)
        repeat(3) { root.addView(ctx.skeleton()) }
        act.loading(true)

        var lat = -6.85; var lon = 107.92; var place = "Sumedang (bawaan)"
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION)
            == PackageManager.PERMISSION_GRANTED) {
            val lm = ctx.getSystemService(LocationManager::class.java)
            val loc = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                .firstNotNullOfOrNull { p -> try { lm.getLastKnownLocation(p) } catch (_: Exception) { null } }
            if (loc != null) { lat = loc.latitude; lon = loc.longitude; place = "Lokasi kamu" }
        } else requestPermissions(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION), 2)

        lifecycleScope.launch {
            try {
                val day = withContext(Dispatchers.IO) { Repository(ctx).prayerDay(lat, lon) }
                AdhanScheduler.schedule(ctx, day.times)
                while (root.childCount > 8) root.removeViewAt(8)
                status.text = "$place • ${day.gregorian} • ${day.hijri}"
                val now = Calendar.getInstance()
                val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
                val next = day.times.firstOrNull {
                    val p = it.second.split(":"); p[0].toInt() * 60 + p[1].toInt() > nowMin
                }
                val hero = ctx.card()
                hero.addView(ctx.sub(if (next != null) "Berikutnya: ${next.first}" else "Jadwal hari ini selesai"))
                hero.addView(ctx.title(next?.second ?: "—", 44f))
                val countdown = TextView(ctx).apply {
                    textSize = 15f; setTextColor(ContextCompat.getColor(ctx, R.color.accent))
                }
                hero.addView(countdown)
                root.addView(hero)
                if (next != null) lifecycleScope.launch {
                    val p = next.second.split(":")
                    while (isAdded) {
                        val target = Calendar.getInstance().apply {
                            set(Calendar.HOUR_OF_DAY, p[0].toInt()); set(Calendar.MINUTE, p[1].toInt()); set(Calendar.SECOND, 0)
                        }.timeInMillis
                        val diff = (target - System.currentTimeMillis()) / 1000
                        if (diff < 0) break
                        countdown.text = "dalam %d jam %02d menit %02d detik".format(diff / 3600, diff % 3600 / 60, diff % 60)
                        delay(1000)
                    }
                }
                val card = ctx.card()
                card.addView(ctx.title("Imsakiyah hari ini", 19f))
                day.times.forEachIndexed { i, (name, hm) ->
                    if (i > 0) card.addView(ctx.hairline())
                    card.addView(ctx.row(name, hm, bold = next?.first == name))
                }
                root.addView(card)
                // Countdown buka puasa (Maghrib) + alarm sahur
                val maghrib = day.times.firstOrNull { it.first == "Maghrib" }?.second
                val imsak = day.times.firstOrNull { it.first == "Imsak" }?.second
                if (maghrib != null) {
                    val buka = ctx.card()
                    buka.addView(ctx.sub("Countdown buka puasa (Maghrib $maghrib)"))
                    val bukaText = ctx.title("—", 32f); buka.addView(bukaText)
                    root.addView(buka)
                    lifecycleScope.launch {
                        val mp = maghrib.split(":")
                        while (isAdded) {
                            val target = Calendar.getInstance().apply {
                                set(Calendar.HOUR_OF_DAY, mp[0].toInt()); set(Calendar.MINUTE, mp[1].toInt()); set(Calendar.SECOND, 0)
                            }.timeInMillis
                            val diff = (target - System.currentTimeMillis()) / 1000
                            bukaText.text = if (diff <= 0) "Sudah waktu berbuka" else
                                "%d jam %02d menit %02d detik".format(diff / 3600, diff % 3600 / 60, diff % 60)
                            if (diff <= 0) break
                            delay(1000)
                        }
                    }
                }
                if (imsak != null) {
                    val repo = Repository(ctx)
                    val sahurCard = ctx.card()
                    sahurCard.addView(ctx.title("Alarm Sahur", 19f))
                    sahurCard.addView(ctx.sub("Berbunyi 30 menit sebelum imsak ($imsak)"))
                    sahurCard.addView(MaterialSwitch(ctx).apply {
                        text = "Aktifkan alarm sahur"; textSize = 16f
                        setTextColor(ContextCompat.getColor(ctx, R.color.text))
                        isChecked = repo.trackerGet("alarm_sahur")
                        setOnCheckedChangeListener { _, v ->
                            repo.trackerSet("alarm_sahur", v); SahurAlarm.schedule(ctx, imsak, v)
                        }
                    })
                    if (repo.trackerGet("alarm_sahur")) SahurAlarm.schedule(ctx, imsak, true)
                    root.addView(sahurCard)
                }
                root.addView(MaterialButton(ctx).apply {
                    text = "Muat ulang jadwal"
                    setOnClickListener { act.show(HomeFragment()) }
                })
                root.addView(ctx.sub("Sumber: Aladhan API, metode 20 (Kemenag RI). Notifikasi adzan aktif untuk 5 waktu."))
            } catch (e: Exception) {
                while (root.childCount > 8) root.removeViewAt(8)
                status.text = "Gagal memuat jadwal: ${e.message}"
                root.addView(MaterialButton(ctx).apply {
                    text = "Coba lagi"; setOnClickListener { act.show(HomeFragment()) }
                })
            } finally { act.loading(false) }
        }
        return view
    }
}
