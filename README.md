# Alarm Hikari

Alarm dengan jam yang bisa diatur sendiri dan nada dari file suara milikmu. Ada dua versi dengan desain yang sama.

## Web
Buka `index.html` di browser. Alarm hanya bunyi selama tab terbuka dan perangkat tidak tidur. Tampilan sama dengan versi Android, termasuk pilihan jam 12/24 dan istilah Jepang.

## Android (native)
Folder `android/`, ditulis dengan Kotlin dan Jetpack Compose.

Cara build:
1. Buka folder `android/` di Android Studio, lalu tunggu Gradle sync.
2. Jalankan ke HP atau emulator (Android 8.0 ke atas), atau Build > Build APK.

Fitur:
- Atur jam, nama, dan hari ulang (Sen sampai Min). Tanpa hari dipilih, alarm bunyi sekali.
- Nada dari file suara sendiri (mp3, wav, ogg, m4a) per alarm, ada tombol coba bunyikan.
- Tetap bunyi saat aplikasi ditutup, saat HP idle, dan setelah restart.
- Layar Matikan/Tunda muncul di lock screen. Tunda 5, 10, atau 15 menit.
- Volume naik perlahan dan getar, bisa dimatikan per alarm.
- Tema terang dan gelap mengikuti sistem.
- Pilihan format jam 24 jam atau 12 jam (午前/午後).
- Tiga tab: Alarm, Dashboard (hari beruntun, statistik 7 hari, alarm berikutnya, riwayat), dan Setelan (tema, format jam, lama tunda, berhenti otomatis, nada bawaan, izin, hapus riwayat).
- Banyak istilah Jepang: label bagian, hari (月火水木金土日), sapaan menurut jam, kata hari ini, dan kamus mini.

Aplikasi ini tidak menyertakan suara anime. Pakai file milikmu sendiri.

## Build lewat GitHub Actions
Setiap push ke `main` yang mengubah folder `android/` otomatis membangun APK debug dan memperbarui Release bernama "Build terbaru" (tag `latest`) dengan APK-nya. Unduh dari tab Releases. APK juga ada di Actions > run terbaru > Artifacts. Untuk Release versi tetap, buat tag, misalnya `git tag v1.0 && git push origin v1.0`. Bisa juga dijalankan manual lewat Actions > Build Android APK > Run workflow.

## Fitur tambahan

- **Tantangan bangun**: pilih untuk tiap alarm, なし (tanpa), タップ (ketuk 10 kali), atau 計算 (jawab 3 soal perkalian). Dengan tantangan aktif, tombol matikan dan tunda disembunyikan.
- **Nada acak**: simpan beberapa file suara di Setelan, lalu nyalakan "Nada acak dari daftar" di alarm.
- **おやすみ**: pengingat tidur harian dengan jam yang bisa diatur, dan ringkasan jam bangun berikutnya.
- **Batas tunda**: di Setelan pilih tanpa batas, 3 kali, atau 5 kali tunda per kali bunyi. Setelah batas tercapai, tombol tunda hilang.
- **Tantangan default**: tantangan yang dipakai otomatis untuk alarm baru.
- **Label cepat**: pilihan Kuliah, Kerja, Jalan, dan Bangun pagi saat membuat atau mengedit alarm.
