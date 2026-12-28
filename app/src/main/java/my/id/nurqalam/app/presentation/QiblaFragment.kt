package my.id.nurqalam.app.presentation

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationManager
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import my.id.nurqalam.app.R
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

class QiblaFragment : Fragment(), SensorEventListener {
    private var sensorManager: SensorManager? = null
    private var arrow: TextView? = null
    private var label: TextView? = null
    private var qiblaBearing = 295.0 // Sumedang bawaan

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_more, container, false)
        val root = view.findViewById<LinearLayout>(R.id.root)
        val ctx = requireContext()
        root.addView(Button(ctx).apply { text = "‹ Kembali"; setOnClickListener { parentFragmentManager.popBackStack() } })
        root.addView(ctx.title("Arah Kiblat"))
        // Hitung bearing ke Ka'bah dari lokasi terakhir / bawaan Sumedang
        var lat = -6.85; var lon = 107.92; var place = "Sumedang (bawaan)"
        try {
            val lm = ctx.getSystemService(LocationManager::class.java)
            val loc = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                .firstNotNullOfOrNull { p -> try { lm.getLastKnownLocation(p) } catch (_: Exception) { null } }
            if (loc != null) { lat = loc.latitude; lon = loc.longitude; place = "Lokasi kamu" }
        } catch (_: SecurityException) { }
        qiblaBearing = bearingToKaaba(lat, lon)
        root.addView(ctx.sub("$place • kiblat ${qiblaBearing.toInt()}° dari utara. Putar HP sampai panah lurus ke atas."))
        arrow = TextView(ctx).apply {
            text = "➤"; textSize = 110f; gravity = Gravity.CENTER
            setTextColor(ContextCompat.getColor(ctx, R.color.accent))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(32); bottomMargin = ctx.dp(16) }
        }
        root.addView(arrow)
        label = TextView(ctx).apply {
            textSize = 17f; gravity = Gravity.CENTER
            setTextColor(ContextCompat.getColor(ctx, R.color.text))
        }
        root.addView(label)
        root.addView(ctx.sub("Jauhkan dari benda logam/magnet. Kalibrasi: gerakkan HP membentuk angka 8."))
        sensorManager = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        return view
    }

    private fun bearingToKaaba(lat: Double, lon: Double): Double {
        val kaabaLat = Math.toRadians(21.4225); val kaabaLon = Math.toRadians(39.8262)
        val phi = Math.toRadians(lat); val dLon = kaabaLon - Math.toRadians(lon)
        val y = sin(dLon) * cos(kaabaLat)
        val x = cos(phi) * sin(kaabaLat) - sin(phi) * cos(kaabaLat) * cos(dLon)
        return (Math.toDegrees(atan2(y, x)) + 360) % 360
    }

    override fun onResume() {
        super.onResume()
        sensorManager?.getDefaultSensor(Sensor.TYPE_ORIENTATION)?.also {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }
    override fun onPause() { super.onPause(); sensorManager?.unregisterListener(this) }

    override fun onSensorChanged(event: SensorEvent) {
        val azimuth = event.values[0].toDouble() // 0 = utara
        val rotate = (qiblaBearing - azimuth).toFloat()
        arrow?.animate()?.rotation(rotate - 90f)?.setDuration(120)?.start()
        val diff = ((rotate + 540) % 360) - 180
        label?.text = if (kotlin.math.abs(diff) < 5) "Sudah menghadap kiblat"
            else "Putar ${if (diff > 0) "kanan" else "kiri"} ${kotlin.math.abs(diff).toInt()}°"
    }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
