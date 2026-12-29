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
    private var compass: CompassView? = null
    private var label: TextView? = null
    private var qiblaBearing = 295.0 // Sumedang bawaan
    private var wasAligned = false

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_more, container, false)
        val root = view.findViewById<LinearLayout>(R.id.root)
        val ctx = requireContext()
        root.addView(android.widget.ImageView(ctx).apply {
            setImageResource(R.drawable.hero_isya); scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
            alpha = 0.85f
            layoutParams = LinearLayout.LayoutParams(-1, ctx.dp(190)).apply { bottomMargin = ctx.dp(14) }
        })
        root.addView(ctx.backBar("KEMBALI", { parentFragmentManager.popBackStack() }))
        root.addView(ctx.pageHeader("Kompas", "Arah Kiblat", null, R.drawable.ic3d2_kiblat))
        // Hitung bearing ke Ka'bah dari lokasi terakhir / bawaan Sumedang
        var lat = -6.85; var lon = 107.92; var place = "Sumedang (bawaan)"
        try {
            val lm = ctx.getSystemService(LocationManager::class.java)
            val loc = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                .firstNotNullOfOrNull { p -> try { lm.getLastKnownLocation(p) } catch (_: Exception) { null } }
            if (loc != null) { lat = loc.latitude; lon = loc.longitude; place = "Lokasi kamu" }
        } catch (_: SecurityException) { }
        qiblaBearing = bearingToKaaba(lat, lon)
        val distKm = haversineKm(lat, lon, 21.4225, 39.8262)
        root.addView(ctx.sub("$place • kiblat ${qiblaBearing.toInt()}° ${cardinal(qiblaBearing)} dari utara • jarak ke Ka'bah ${"%,d".format(distKm.toInt()).replace(',', '.')} km"))
        
        compass = CompassView(ctx).apply {
            qiblaBearing = this@QiblaFragment.qiblaBearing.toFloat()
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                gravity = Gravity.CENTER_HORIZONTAL; topMargin = ctx.dp(16); bottomMargin = ctx.dp(16)
            }
        }
        root.addView(compass)
        label = TextView(ctx).apply {
            textSize = 15f; gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.bg_chip_pill)
            setPadding(ctx.dp(18), ctx.dp(13), ctx.dp(18), ctx.dp(13))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(4) }
            setTextColor(ContextCompat.getColor(ctx, R.color.text))
        }
        root.addView(label)
        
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
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ORIENTATION)
        sensor?.also { sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
    }
    override fun onPause() { super.onPause(); sensorManager?.unregisterListener(this) }

    override fun onSensorChanged(event: SensorEvent) {
        val azimuth = if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
            val matrix = FloatArray(9); val orientation = FloatArray(3)
            SensorManager.getRotationMatrixFromVector(matrix, event.values)
            SensorManager.getOrientation(matrix, orientation)
            (Math.toDegrees(orientation[0].toDouble()) + 360) % 360
        } else event.values[0].toDouble()
        val rotate = qiblaBearing - azimuth
        val diff = ((rotate + 540) % 360) - 180
        val aligned = kotlin.math.abs(diff) < 5
        compass?.azimuth = azimuth.toFloat()
        compass?.aligned = aligned
        if (aligned && !wasAligned) {
            try { requireContext().getSystemService(android.os.Vibrator::class.java)
                ?.vibrate(android.os.VibrationEffect.createOneShot(120, android.os.VibrationEffect.DEFAULT_AMPLITUDE)) } catch (_: Exception) {}
        }
        wasAligned = aligned
        label?.text = if (aligned) "Sudah menghadap kiblat"
            else "Putar ${if (diff > 0) "kanan" else "kiri"} ${kotlin.math.abs(diff).toInt()}° • arah HP ${azimuth.toInt()}°"
    }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun cardinal(deg: Double): String = when (((deg + 11.25) / 22.5).toInt() % 16) {
        0 -> "U"; 1 -> "UTL"; 2 -> "TL"; 3 -> "TTL"; 4 -> "T"; 5 -> "Tenggara"; 6 -> "TG"; 7 -> "STG"
        8 -> "S"; 9 -> "SBD"; 10 -> "BD"; 11 -> "BBD"; 12 -> "B"; 13 -> "BBL"; 14 -> "BL"; else -> "UBL"
    }
    private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1); val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * r * kotlin.math.asin(kotlin.math.sqrt(a))
    }
}
