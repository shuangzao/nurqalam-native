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

data class Doa(val judul: String, val arab: String, val latin: String, val arti: String)
val DOA_HARIAN = listOf(
    Doa("Doa Berbuka Puasa", "اللَّهُمَّ لَكَ صُمْتُ وَبِكَ آمَنْتُ وَعَلَى رِزْقِكَ أَفْطَرْتُ", "Allahumma laka shumtu wa bika aamantu wa 'alaa rizqika afthartu", "Ya Allah, untuk-Mu aku berpuasa, kepada-Mu aku beriman, dan dengan rezeki-Mu aku berbuka."),
    Doa("Niat Puasa Ramadhan", "نَوَيْتُ صَوْمَ غَدٍ عَنْ أَدَاءِ فَرْضِ شَهْرِ رَمَضَانَ هَذِهِ السَّنَةِ لِلَّهِ تَعَالَى", "Nawaitu shauma ghadin 'an adaa-i fardhi syahri ramadhaana haadzihis sanati lillaahi ta'aalaa", "Aku niat berpuasa esok hari untuk menunaikan kewajiban bulan Ramadhan tahun ini karena Allah Ta'ala."),
    Doa("Doa Lailatul Qadar", "اللَّهُمَّ إِنَّكَ عَفُوٌّ تُحِبُّ الْعَفْوَ فَاعْفُ عَنِّي", "Allahumma innaka 'afuwwun tuhibbul 'afwa fa'fu 'annii", "Ya Allah, Engkau Maha Pemaaf dan menyukai pemaafan, maka maafkanlah aku."),
    Doa("Doa Bangun Tidur", "الْحَمْدُ لِلَّهِ الَّذِي أَحْيَانَا بَعْدَ مَا أَمَاتَنَا وَإِلَيْهِ النُّشُورُ", "Alhamdu lillaahil ladzii ahyaanaa ba'da maa amaatanaa wa ilaihin nusyuur", "Segala puji bagi Allah yang menghidupkan kami setelah mematikan kami, dan kepada-Nya kami dibangkitkan."),
    Doa("Doa Sebelum Makan", "بِسْمِ اللَّهِ وَعَلَى بَرَكَةِ اللَّهِ", "Bismillaahi wa 'alaa barakatillaah", "Dengan nama Allah dan atas berkah Allah."),
    Doa("Doa Sesudah Makan", "الْحَمْدُ لِلَّهِ الَّذِي أَطْعَمَنَا وَسَقَانَا وَجَعَلَنَا مُسْلِمِينَ", "Alhamdu lillaahil ladzii ath'amanaa wa saqaanaa wa ja'alanaa muslimiin", "Segala puji bagi Allah yang memberi kami makan dan minum serta menjadikan kami muslim."),
    Doa("Doa Masuk Masjid", "اللَّهُمَّ افْتَحْ لِي أَبْوَابَ رَحْمَتِكَ", "Allahummaftah lii abwaaba rahmatik", "Ya Allah, bukakanlah untukku pintu-pintu rahmat-Mu."),
    Doa("Doa Keluar Masjid", "اللَّهُمَّ إِنِّي أَسْأَلُكَ مِنْ فَضْلِكَ", "Allahumma innii as-aluka min fadhlik", "Ya Allah, aku memohon kepada-Mu sebagian dari karunia-Mu."),
    Doa("Doa Safar", "سُبْحَانَ الَّذِي سَخَّرَ لَنَا هَذَا وَمَا كُنَّا لَهُ مُقْرِنِينَ وَإِنَّا إِلَى رَبِّنَا لَمُنْقَلِبُونَ", "Subhaanal ladzii sakhkhara lanaa haadzaa wa maa kunnaa lahu muqriniin, wa innaa ilaa rabbinaa lamunqalibuun", "Maha Suci Allah yang menundukkan kendaraan ini untuk kami, padahal kami tidak mampu menguasainya, dan sesungguhnya kami akan kembali kepada Tuhan kami."),
    Doa("Doa Kebaikan Dunia Akhirat", "رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ", "Rabbanaa aatinaa fid dunyaa hasanah wa fil aakhirati hasanah wa qinaa 'adzaaban naar", "Ya Tuhan kami, berilah kami kebaikan di dunia dan kebaikan di akhirat, dan lindungilah kami dari azab neraka.")
)
