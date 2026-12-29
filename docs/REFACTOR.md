# Peta refactor NurQalam (bagian terkecil, reusable)

Prinsip: satu file = satu tanggung jawab, tanpa ubah perilaku, CI hijau tiap tranche.
Fitur baru wajib XML dari awal; basis rollback programmatic tidak dimigrasi paksa lagi.

## Selesai
- `HomeFragment.kt` 1309 -> 759 baris: custom view hero/kartu dipindah ke
  `presentation/components/HomeHeroViews.kt` (package sama, FQCN XML tidak berubah).

## Antrean berikutnya (urut ukuran)
1. `LibraryFragment.kt` (2334) -> per fitur: doa, hadits-link, asma, nama bayi,
   hijaiyah, kalender, kuis, tracker, radio list.
2. `QuranFragment.kt` (1380) -> daftar surah, detail ayat, tafsir, tentang surah,
   player bar, download sheet.
3. `AiChatFragment.kt` (1020) -> bubble, composer, suggestion, reference card, harness UI.
4. `RamadhanFragment.kt` (1002) -> hub, khatam, tarawih, sedekah, lock.
5. `MoreFragment.kt` (901), `HaditsFragment.kt` (857),
   `PengaturanFragment.kt` (798), `MainActivity.kt` (776) -> nav, updater UI, sheet host.
6. `Ui.kt` (678) -> per komponen Noor (button, chip, search, sheet, skeleton, toast).
7. `Repository.kt` (581), `NurQalamWidgets.kt` (478), `NoorControls.kt` (476),
   `Murottal.kt` (440), `RadioService.kt` (375).

## R2 Opus murottal
Paket siap: 289 file Opus 32kbps mono (anak 61 exact IslamDownload, fatih 114, 30juz 114),
manifest di workspace `nurqalam-murottal-r2/manifest.json`.
Terblokir: connector Cloudflare 403 `insufficient_scope`, butuh scope `workers-r2.read`
(reconnect connector) sebelum bucket `nurqalam-assets` bisa dibuat/di-upload.
Setelah scope ada: buat bucket, upload 289 file, pasang domain, verifikasi Range 206,
baru ganti `Murottal.streamUrl` ke Opus R2 (MP3 jadi fallback).
