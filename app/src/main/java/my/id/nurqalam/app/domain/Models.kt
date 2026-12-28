package my.id.nurqalam.app.domain

data class PrayerDay(val hijri: String, val gregorian: String, val times: List<Pair<String, String>>)
data class Surah(val nomor: Int, val nama: String, val latin: String, val ayat: Int, val arti: String, val turun: String, val deskripsi: String = "")
data class Ayat(val nomor: Int, val arab: String, val latin: String, val arti: String, val audio: String = "")

object Zakat {
    // Nisab emas 85 gram; zakat mal 2,5% bila mencapai nisab.
    fun mal(harta: Long, hargaEmasPerGram: Long): Long {
        val nisab = 85 * hargaEmasPerGram
        return if (harta >= nisab) (harta * 25) / 1000 else 0
    }
    // Zakat profesi 2,5% dari penghasilan bila mencapai nisab bulanan (85g emas/tahun).
    fun profesi(gajiBulanan: Long, hargaEmasPerGram: Long): Long {
        val nisabBulanan = (85 * hargaEmasPerGram) / 12
        return if (gajiBulanan >= nisabBulanan) (gajiBulanan * 25) / 1000 else 0
    }
    fun fitrah(jiwa: Int, hargaBerasPerKg: Long): Long = (jiwa * 25L * hargaBerasPerKg) / 10 // 2,5 kg/jiwa
}

// Awal tiap juz (surah:ayat) — data mushaf standar.
val JUZ_START = listOf(
    1 to 1, 2 to 142, 2 to 253, 3 to 93, 4 to 24, 4 to 148, 5 to 82, 6 to 111, 7 to 88, 8 to 41,
    9 to 93, 11 to 6, 12 to 53, 15 to 1, 17 to 1, 18 to 75, 21 to 1, 23 to 1, 25 to 21, 27 to 56,
    29 to 46, 33 to 31, 36 to 28, 39 to 32, 41 to 47, 46 to 1, 51 to 31, 58 to 1, 67 to 1, 78 to 1
)

