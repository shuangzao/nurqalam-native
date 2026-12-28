package my.id.nurqalam.app.data

import com.google.gson.JsonObject
import retrofit2.Call
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/** API jadwal sholat Aladhan via Retrofit. */
interface PrayerApi {
    @GET("v1/timings/{date}")
    fun timings(
        @Path("date") date: String,
        @Query("latitude") lat: Double,
        @Query("longitude") lon: Double,
        @Query("method") method: Int = 20
    ): Call<JsonObject>

    companion object {
        val service: PrayerApi by lazy {
            Retrofit.Builder()
                .baseUrl("https://api.aladhan.com/")
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(PrayerApi::class.java)
        }
    }
}
