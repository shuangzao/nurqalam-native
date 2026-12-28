# NurQalam — Mobile Native (XML + Kotlin)

Edisi Ramadhan: imsakiyah/adzan (Aladhan API metode Kemenag) + notifikasi,
tracker puasa & tarawih 30 hari + amal harian, dzikir counter,
Al-Qur'an 114 surah per surah/juz (equran.id: Arab, latin, terjemahan Kemenag),
kalkulator zakat (mal, profesi, fitrah), doa harian, auto-update dalam app.

- Stack: Android native XML + ViewBinding + Material 3, MVVM (ViewModel + StateFlow)
  + Clean Architecture (domain/data/presentation), coroutines. Tanpa library berat: APK kecil.
- Universal armeabi-v7a + arm64-v8a, minSdk 26, release R8.
- Data asli dari API terverifikasi + cache lokal untuk offline. Bukan dummy.
- Auto-update: cek version.json di repo nurqalam-releases, unduh APK + installer.
