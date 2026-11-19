# Desain Redesign Welcome Dialog Sonance (Anti-Slop)

## 1. Maksud dan Tujuan (Intent & Why)
Menata ulang dan merombak total tampilan `WelcomeDialog.kt` di aplikasi Sonance agar tampil bersih, modern, dan bebas dari pola klise AI (anti-slop). Dialog lama terasa seperti formulir template panjang dengan 4 kotak bertumpuk dan tautan yang sudah tidak relevan (Instagram, X, dan sistem donasi lama milik pengembang sebelumnya).

Tujuan perombakan:
- Menghapus seluruh tautan lama (Instagram, X, BuyMeACoffee, Patreon, UPI).
- Memperbarui tautan pengembang ke profil GitHub pengguna (`Vexxxz`) dan repositori resmi (`https://github.com/Vexxxz/Sonance`).
- Mengganti opsi donasi ke platform lokal: Tako (`https://tako.id/Vexxx`) dan Trakteer (`https://trakteer.id/Vexxxx`).
- Membangun kembali komposisi visual menjadi satu kesatuan dialog yang ringkas, proporsional di layar ponsel, dan nyaman digunakan.

## 2. Sasaran (Goals, Non-Goals, Anti-Goals)
* **Goals**:
  - Dialog muat dalam satu layar tanpa scroll vertikal yang melelahkan di sebagian besar layar smartphone modern.
  - Memakai kartu monolitik elegan dengan latar belakang bertema gelap (`surfaceContainerLow` / obsidian) selaras dengan tema Sonance.
  - Header aplikasi menampilkan logo Squircle Sonance 64dp yang proporsional beserta label versi.
  - Baris ringkas pengembang GitHub terintegrasi langsung dengan tombol pill "Star Repo".
  - Kartu donasi kembar 2 kolom berdampingan untuk Tako dan Trakteer dengan target sentuh ergonomis (tinggi minimal 48dp).
  - Satu tombol penutup utama yang kontras ("Lanjutkan") di bagian bawah.
* **Non-Goals**:
  - Tidak menambahkan animasi berlebihan atau efek glow neon yang tidak fungsional.
  - Tidak menambahkan pop-up atau tab navigasi tambahan di dalam dialog.
* **Anti-Goals**:
  - Dilarang memakai pola AI slop: dilarang memakai em dash, dilarang menumpuk kotak di dalam kotak secara berlebihan, dan dilarang membuat tombol tanpa fungsi nyata.

## 3. Pendekatan Desain (Approaches)
1. **Opsi 1: Studio Pass (Kartu Tunggal Kompak) [Dipilih]**:
   - Menyatukan semua elemen ke dalam satu kartu elegan tanpa nested boxes bertumpuk.
   - Header aplikasi di atas, profil pengembang dan tombol bintang di tengah, grid donasi 2 kolom berdampingan, dan satu tombol aksi di bawah.
   - Kelebihan: Paling bersih, proporsional di layar HP, dan bebas scroll.
2. **Opsi 2: Header Horizontal & Split Action**:
   - Header horizontal dengan logo di kiri dan nama di kanan.
   - Trade-off: Kurang menonjolkan logo Frequency Matrix Sonance yang baru dirancang.
3. **Opsi 3: Minimalist Divider List**:
   - Menggunakan baris vertikal dengan garis pembatas tanpa kartu.
   - Trade-off: Tombol dukungan donasi Tako dan Trakteer menjadi kurang terlihat menarik.

## 4. Rincian Teknis Implementasi
* **File Target**: `app/src/main/kotlin/com/music/echo/ui/screens/WelcomeDialog.kt`
* **Elemen Visual**:
  - **Header**: Ikon squircle 64dp (`R.drawable.ic_launcher_preview`), teks judul aplikasi "Sonance" (`titleLarge`, `FontWeight.Bold`), serta chip versi compact.
  - **Baris Creator & Star**: Kontainer ramping berlatar lembut berisi ikon GitHub + username `@Vexxxz` (membuka profil GitHub), berdampingan dengan tombol chip "Star Repo" (ikon bintang + teks, membuka repo).
  - **Grid Dukungan (2 Kolom)**:
    - Kolom kiri: Kartu Tako (`https://tako.id/Vexxx`) dengan label "Tako" dan sub-label "Dukung kreator".
    - Kolom kanan: Kartu Trakteer (`https://trakteer.id/Vexxxx`) dengan label "Trakteer" dan sub-label "Traktir kopi".
    - Keduanya memiliki feedback sentuhan ripple yang nyaman dan target sentuh minimal 48dp.
  - **Aksi Bawah**: Tombol `Continue` lebar penuh beraksen `primary` dengan sudut melengkung 16dp.
