# Desain Pembersihan Link Echo, About Screen, dan Redesign Updater (Anti-Slop)

## 1. Maksud dan Tujuan (Intent & Why)
Melepas seluruh ketergantungan lama ke repositori GitHub EchoMusicApp dan Aditya, membuang pengalihan iklan `echomusic.fun`, serta memperbarui versi aplikasi resmi menjadi `1.0`. Selain itu, menyelaraskan halaman Tentang (AboutScreen) dan Halaman Pembaruan (UpdateSettings) dengan repositori resmi pengguna (`Vexxxz/Sonance`) tanpa pola klise AI (anti-slop).

## 2. Rincian Perubahan

### A. Versi Aplikasi
- `app/build.gradle.kts`:
  - `versionName = "1.0"`
  - `versionCode = 1`

### B. Halaman Tentang (AboutScreen.kt)
- **Tautan GitHub**: Mengarah ke `https://github.com/Vexxxz/Sonance`.
- **Hapus Saluran Sosial Lama**: Menghapus baris Discord (`discord.gg/...`) dan Telegram (`t.me/...`).
- **Pelacak Isu / Bug**: Mengarah ke `https://github.com/Vexxxz/Sonance/issues`.
- **Kontributor**: Menambahkan profil GitHub pengguna (`Vexxxz`, avatar `https://github.com/Vexxxz.png`, link `https://github.com/Vexxxz`) sebagai kontributor utama di daftar kontributor.

### C. Halaman Pembaruan & Updater (UpdateSettings.kt & echomusicupdater.kt)
- **Copot Iklan**: Menghapus teks pengalihan iklan dan intent ke `https://echomusic.fun`.
- **Unlink Echo API**: Mengubah endpoint rilis dari `EchoMusicApp/Echo-Music` menjadi `Vexxxz/Sonance`.
- **Anti-Slop Layout**:
  - Tidak menampilkan banner besar permanen "Sudah versi terbaru" atau badge centang hijau kosong.
  - Tampilan tenang: Info versi saat ini (Sonance v1.0, arsitektur perangkat).
  - Tombol aksi: "Periksa Pembaruan" yang ringkas dengan feedback visual (loading indicator saat mengecek).
  - Jika belum ada rilis baru: Menampilkan feedback snackbar/pesan teks ringkas tanpa merusak layout.
  - Jika ada rilis baru: Menampilkan catatan rilis dari GitHub dan tombol "Unduh & Pasang" langsung di dalam aplikasi (in-app download via WorkManager/DownloadManager).
  - Switch bersih untuk toggle periksa otomatis.

### D. Changelog & Commit Screens
- Mengarahkan `commitscreen.kt` dan `changelogscreen.kt` ke repositori `Vexxxz/Sonance`.
