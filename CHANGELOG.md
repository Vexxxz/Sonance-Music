# Catatan Rilis Sonance

## Sonance v1.7

Sonance v1.7 akhirnya mendarat! Update kali ini beneran gede, intip dulu highlight utamanya kalau mau ringkasnya:

### Highlight Utama
* **Rombak Total UI**: Tampilan aplikasi dirombak habis biar makin nyaman dilihat, plus efek Liquid Glass bisa nyala di mana-mana.
* **Miaw Room**: Kucing piksel peliharaan yang nemenin dengerin lagu, lengkap sama widget & api yang bisa berevolusi 6 tahap.
* **Share Video Lirik MP4**: Bikin video lirik buat story langsung dari dalam aplikasi sampai 1080p 60fps.
* **Mesin Lossless Instan**: Streaming FLAC sekarang jalan langsung dari dalam aplikasi dengan loading super cepat tanpa tunggu lama.
* **Ekspor FLAC**: Simpan lagu FLAC asli lengkap sama metadata dan cover-nya, udah langsung aktif tanpa ribet.
* **Akun & Backup Otomatis**: Login Google untuk backup ke Google Drive, plus cadangan lokal otomatis yang langsung aktif ke `Documents/Sonance` untuk playlist, riwayat, pengaturan, sampai progres Miaw Room.

### Tampilan Baru, Navigasi, dan Miaw Room
* Tampilan aplikasi dirombak total biar ukuran huruf, jarak, dan tombolnya lebih pas di mata, sementara ciri khas halaman Tema, Tentang, dan Equalizer tetap dipertahanin.
* Navigasi bawah sekarang langsung pakai gaya mengambang yang bisa nyatu satu baris sama Mini Player waktu kamu scroll layar.
* Semua tema terang maupun gelap sekarang nempel konsisten sampai ke warna tombol dan kontrol pemutar, lengkap sama preview ilustrasi di menu Pilih Tema.
* Liquid Glass sekarang otomatis nyala ke semua kartu (termasuk Speed Dial dan Sorotan di Beranda), pengaturan, kolom search, sampai tombol kontrol begitu diaktifin tanpa perlu atur Tampilan Kartu terpisah lagi, plus efek blur saat scroll dibikin jauh lebih enteng biar geser layar tetap mulus.
* Kenalan sama Miaw Room! Kucing piksel lucu yang bakal nemenin kamu dengerin lagu, lengkap sama level rumah, aksesori, widget homescreen, dan api yang bisa berevolusi sampai 6 tahap kalau kamu rajin aktif, bikin sekitar rumahnya makin hidup dari taman sampai aurora. Jangan kelamaan ditinggal ya, soalnya rumahnya bisa rusak sampai roboh dan harus jalanin misi bangun ulang, untungnya ada 5 Restore Points per bulan.

### Beranda, Discovery, Pustaka, dan Lagu Lokal
* Tata letak Beranda dibikin lebih dinamis dengan ukuran kartu yang bervariasi per bagian biar nggak monoton, dan bagian Tetap Mendengarkan dipindah ke bawah Speed Dial.
* Speed Dial makin pinter: lagu yang di-pin, lagu paling sering diputar, dan riwayat lokal disatuin di situ, bahkan otomatis ngisi lagu viral kalau riwayat masih kosong.
* Bagian atas Beranda dibikin simpel tinggal tombol cepat Tangga Lagu (Indonesia dan Global) sama tombol Acak yang muter lagu sesuai selera atau lagu populer kamu.
* Halaman Discovery makin rapi dengan kartu genre senada, playlist ASMR di kategori Tidur, dan feed rekomendasi Spotify di bagian Mirip Dengan.
* Scan lagu lokal Di Ponsel sekarang fokus ke folder musik utama aja, dan menu Diekspor langsung ngebaca hasil ekspor lagu lengkap sama metadata dan cover-nya buat diputar offline.
* Tiap lagu di playlist Spotify sekarang punya menu titik tiga, lagu yang udah masuk playlist ditandai di dialog Tambah ke Playlist, foto artis di Pustaka tampil bulat penuh, dan ikon unduh diseragamin.

### Pemutar Utama, Lirik, dan Canvas
* Layout Pemutar Utama dirapihin: tombol suka dan lirik sejajar di kanan judul, tombol unduh cepat pindah ke bar antrean bawah, dan nama album di kiri atas bisa langsung diketuk buat buka albumnya.
* Pangkas Sampul Album otomatis nyala bawaan biar thumbnail yang lebar langsung ngepas ke bingkai kotak tanpa garis kosong.
* Info Lagu dan Info Kualitas Audio sekarang dipisah biar gampang dicek lewat menu titik tiga atau ketuk label kualitas di pemutar.
* Lirik di Pemutar Utama nyatu langsung di atas latar tanpa bingkai, dengan cahaya karaoke per kata yang lebih pas di pemutar maupun Dynamic Island (sekarang ikut ngikutin offset lirik lagu juga).
* Lingkaran progres di Mini Player melayang dibikin lebih presisi, teks judul lagu panjang sekarang terus jalan berulang biar kebaca, dan efek Liquid Glass ikutan nempel rapi.
* Bikin video lirik langsung dari aplikasi! Lewat Bagikan sebagai Video di editor Sonance Stage Studio, kamu bisa atur gaya Fokus, Lirik, atau Kartu Pemutar di 4 rasio layar dengan preview yang sinkron sama suara lagu.
* Tambahan seru di editor video: bisa pilih bar pemutar Lurus atau Wave, perpindahan & cahaya liriknya mulus sebaris rapi (kalimat panjang otomatis ngepas atau geser halus tanpa numpuk), boleh pakai foto kustom, bisa geser awal klip sekaligus atur durasi musik (-5s/+5s), durasi maksimal diperpanjang sampai 5 menit, dan bisa pilih resolusi sekaligus perkiraan ukuran file (480p, 720p, 1080p 30/60fps).
* Video Canvas tampil penuh di tema terang maupun gelap, support Canvas vertikal langsung dari Spotify kalau login, plus bisa pilih prioritas sumber Apple Music atau Spotify.
* Mode Video di Pemutar Utama bakal nyari dari channel resmi penyanyinya dulu (Music Video, Visualizer, baru Lyric Video) biar nggak gampang nyasar.

### Audio Lossless, Ekspor, dan Antrean
* Mesin audio Lossless FLAC sekarang jalan langsung dari dalam aplikasi lintas beberapa sumber dengan loading super cepat, otomatis pindah server kalau lagi gangguan, dan pencocokan lagu makin akurat.
* Semua detail berkas FLAC kayak format, sample rate, bit depth, bitrate, sampai ukuran file kebaca langsung di Info Kualitas Audio beserta status sumbernya di Ekstensi Audio.
* Fitur Ekspor Audio langsung aktif bawaan! Tinggal simpan lagu dalam format FLAC asli lengkap sama tag judul, artis, album, tahun, dan cover-nya tanpa ribet FFmpegKit.
* Playlist dan podcast Spotify ke-load penuh dengan notif pas turun ke kualitas standar yang lebih ringkas.
* Sumber lirik di-upgrade biar makin banyak lagu yang dapet lirik sinkron & per kata: YouLyPlus otomatis lewatin server yang lagi error, BetterLyrics (termasuk sumber Binimum baru), YouLyPlus, dan Unison sekarang otomatis nyari ulang pakai judul bersih plus /search kalau metadata kotor, batas timeout diperpanjang, dan lirik gagal sementara nggak lagi kekunci permanen.

### Akun Sonance, Pengaturan, dan Update
* Baru nih! Ada bagian Akun Sonance di halaman Pengaturan buat login Google dan backup otomatis ke Google Drive, plus cadangan lokal otomatis ke `Documents/Sonance/sonance_auto_backup.backup` sekarang langsung aktif bawaan tanpa perlu pilih folder manual (aman saat Hapus Data / uninstall, dan otomatis dilewati jika data masih kosong).
* Kartu Keluaran Audio di Pengaturan sekarang langsung nunjukin format lagu yang lagi muter (16-bit/24-bit Lossless, AAC, atau Opus) secara live.
* Warna tombol Pemutar Utama dan Mini Player dijadiin satu pengaturan biar serasi, Dynamic Island dibikin mati bawaannya, dan Discord RPC dirapihin preview-nya lengkap sama Resume sesi plus pembatas rate biar makin aman.
* Musik nggak ikut mati lagi waktu aplikasi ditutup dari Recents kayak Spotify, tapi tenang aja, masih bisa dimatiin lewat opsi Hentikan musik saat menghapus tugas di Pengaturan Pemutar.
* Mode Penghemat Data resmi lepas dari Beta! Kuota jauh lebih irit karena cover dikecilin sementara video, Canvas, pramuat, unduhan otomatis, Discord RPC, dan sinkronisasi latar dijeda. Wi-Fi tetap bebas Lossless, Paket Data tetap bisa naik sampai Opus Standar, dan ada popup peringatan kuota kalau pilih Lossless di paket data.
* Pemakaian RAM, CPU, dan baterai dibuat jauh lebih enteng tanpa motong fitur maupun efek visual: buffer RAM pemutar diringkas, memory cache gambar otomatis dilepas waktu aplikasi di latar, widget nggak lagi bikin bitmap baru tiap detik, plus animasi latar pemutar, lirik, slider, SponsorBlock, dan update widget otomatis berhenti pas ketutup, dijeda, atau layar HP mati.
* Ukuran Data dan Cache aplikasi pas dipakai harian juga lebih irit: cache streaming lagu, Canvas, dan AutoEQ pindah ke folder Cache biar nggak bikin Data Aplikasi bengkak, batas bawaan cache lagu dan gambar dibikin lebih pas (128 MB dan 32 MB), file sisa video lirik, ekspor, serta backup disapu otomatis, plus database dan WAL ikut dirapihin pas buka aplikasi.
* Catatan Rilis sekarang otomatis nyimpen riwayat tiap update secara offline di HP biar bisa dilihat kapan aja, dan ukuran APK universal berhasil dipangkas biar makin enteng.

### Perbaikan Bug
* Bug lagu yang suka loading lama terus ngulang-ngulang dari awal di kualitas apa pun udah beres, termasuk saat link stream kedaluwarsa, cache error, atau koneksi sempat putus.
* Streaming Lossless nggak nyangkut loading lama lagi, sekarang FLAC langsung keputar begitu ketemu dan turun mulus ke Opus kalau memang nggak tersedia.
* Episode podcast Spotify yang nggak ketemu di YouTube otomatis dilewatin tanpa bikin antrean berhenti, dan pencocokan judul, artis, plus durasi lagu dibuat lebih ketat biar nggak ketukar.
* Posisi tombol acak melayang sekarang ngikutin ruang Mini Player biar nggak ketutupan, dan tombol kontrol di atas Video Canvas tetap kebaca jelas di tema terang maupun gelap.
* Daftar Top Songs di halaman artis sekarang berurutan pakai nomor ranking, tombol titik tiga di hasil search maupun Top Songs menyatu rapi dalam satu baris, tombol panah di hasil teratas artis langsung bisa diketuk, dan status Discord Rich Presence kembali otomatis muncul sejak buka aplikasi serta langsung berganti tiap pindah lagu sambil tetap menjaga pembatas rate anti-ban.
* Perbaikan skala AutoEq, perapian tampilan durasi lagu, sinkronisasi cahaya lirik per baris, penutupan kebocoran audio processor dan polling latar, pembersihan otomatis bekas APK update, file sementara, dan cache lama, serta reset ikon aplikasi setelah Hapus Data biar nggak bikin aplikasi nutup sendiri pas dibuka.

---

## Sonance v1.5 Stable

Sonance v1.5 akhirnya masuk versi stable! Update kali ini bawa banyak perubahan yang langsung kerasa pas dipakai: hadirnya fitur baru Dynamic Island dengan efek Liquid Glass, animasi splash per tema, Beranda full Spotify dengan sapaan namamu, navigasi tab yang lebih nyaman, pemutar utama & MiniPlayer yang lebih hidup, ukuran APK lebih ringan yang bisa dipakai di semua HP Android 8.0+ (64-bit & 32-bit), serta Discord RPC yang lebih stabil pas ganti jaringan.

### Dynamic Island
* **Dynamic Island** dengan efek Liquid Glass otomatis muncul di atas layar waktu kamu pakai aplikasi lain, dan tampil sebentar tiap kali ganti lagu.
* Bisa di-tap atau di-swipe buat buka kontrol cepat dan geser progress bar langsung, lihat lirik sebaris, atur acak/ulang dan sleep timer, pantau progres download, sampai cek info output DAC atau Bluetooth.
* Sisi kanannya bisa diganti dengan **4 pilihan visualizer** yang beda-beda: *Batang*, *Aliran Air*, *Ombak*, dan *Riak*.
* Posisi dan ukurannya bebas diatur langsung di menu Tampilan sambil lihat **live preview**-nya, dan otomatis menyesuaikan batas layar biar tetap pas di berbagai HP.

### Tema, Ikon, dan Tampilan
* Di Android 12+, buka aplikasi langsung disambut animasi logo "S" lewat System Splash Screen, dan di Android versi lebih lama ikonnya tetap tampil tajam.
* Menu Ikon Aplikasi sekarang digabung ke menu Tema. Semua **8 pilihan tema** (*Obsidian Prism, Oceanic Tide, Cosmic Amethyst, Acoustic Timber, Alpine Peak, Matcha Mist, Terracotta Dawn, Sakura Petal*) masing-masing punya warna, ilustrasi, ikon, sampai animasi splash-nya sendiri.
* Efek **Liquid Glass** keluar dari beta dan semua pengaturannya di menu Tampilan sudah jalan normal.
* Ukuran APK jauh lebih ringan berkat aset yang lebih hemat, dan sekarang sudah bisa di-install di semua HP Android 8.0 ke atas (baik 64-bit maupun 32-bit) lewat satu file APK. Cache audio juga dibersihkan otomatis secara berkala tanpa nyentuh lagu offline.
* Buka halaman Beranda sekarang kerasa jauh lebih cepat, ditambah sapaan personal (*"Selamat Pagi/Siang/Sore/Malam, <Namamu>"*) yang otomatis ambil nama dari akun dan bisa di-tap kalau mau ganti nama panggilan sendiri.

### Pemutar Utama dan Kualitas Audio
* Tampilan pemutar utama makin rapi: jarak antar tombol kontrol serta jarak antara info lagu, progress bar, dan baris kontrol dibuat lebih rapat dan proporsional, ditambah garis tarik di bagian atas biar makin jelas.
* Tombol **Unduh** dan **Suka** sekarang tampil serasi pakai gaya *squircle* khas Sonance dengan highlight aksen saat aktif, dan ukuran tombol kontrol maupun dock bawah tetap konsisten pas mode **+10s/-10s** dinyalakan (Shuffle & Repeat otomatis pindah ke deretan bawah).
* Cover album bulat di **MiniPlayer** sekarang berputar halus waktu lagu diputar dan berhenti mulus di posisinya saat dijeda.
* **Track matching & Video Canvas** makin akurat lewat cek judul, artis, dan durasi, sekaligus ngeblokir video AMV, anime, OST, lyric video, atau upload fan-made biar lagu remix, *speed up*, dan *nightcore* nggak gampang nyasar ke lagu lain.
* Pilihan kualitas audio sekarang lebih simpel dan jelas: **Lossless**, **Standard**, dan **Low** (Lossless otomatis dibatasi waktu mode Hemat Kuota aktif).

### Beranda, Pustaka, dan Integrasi Akun
* Beranda dan Android Auto (termasuk Podcast) sekarang sepenuhnya pakai katalog, rekomendasi, dan tangga lagu dari Spotify tanpa feed YouTube Music.
* **Top 50 - Indonesia** dan **Top 50 - Global** hadir di Beranda lengkap dengan nomor ranking asli Spotify, sementara playlist kosong atau yang sudah dihapus otomatis disembunyikan.
* Tap tab bawah waktu lagi di sub-halaman cukup **1x** buat balik ke awal tab itu saja tanpa ngereset halaman di tab lain.
* Semua tampilan halaman playlist (Lokal, Online, Auto, dan Spotify) termasuk dialog Tambah ke Playlist sekarang seragam, ditambah search bar di Pustaka dan badge pembeda buat playlist Spotify.
* Scrollbar di halaman daftar playlist (termasuk *Teratas Saya 50*) sekarang jauh lebih halus dan presisi ngikutin tinggi tiap lagu tanpa loncat pas digeser.
* Login YouTube Music bisa langsung lewat browser di dalam aplikasi tanpa repot copy-paste token manual, dan kartu akun YouTube Music maupun Spotify tampil jelas di halaman Akun.
* **Discord Rich Presence** tampil lebih rapi dengan tombol *Go to Sonance*, lebih hemat kuota, dan otomatis nyambung ulang kalau koneksi sempat putus atau pindah antara Wi-Fi dan data seluler.
* Sisa menu dan fitur *Music Flow* yang sudah nggak dipakai dibersihkan total.

### Pengaturan, Catatan Rilis, dan Keamanan
* Halaman Pengaturan dirapikan ke 4 grup utama (*Tata Suara & Audio*, *Tampilan & Pengalaman*, *Konektivitas*, *Sistem*) lengkap dengan search bar yang cepat, menu Pengaturan Lanjutan, dan menu **Tentang** yang sekarang pindah langsung ke grup *Sistem*.
* Halaman **Tentang** dirombak total dengan tampilan baru yang lebih hidup: animasi spektrum audio, cek pembaruan & catatan rilis langsung di tempat, kartu pengembang, Discord, Website, GitHub, Lapor Bug, Riwayat Commit, kontributor, dan kredit *EchoMusic*.
* Pop-up Catatan Rilis sekarang otomatis muncul lebih rapi tiap kali selesai update, scrollbar-nya bisa langsung digeser dengan mulus, dan tetap bisa dibaca meski lagi offline.
* Peningkatan keamanan buat data login dan sesi akun, pembatasan sertifikat khusus mode debug, serta proteksi halaman login Discord dan Spotify yang lebih ketat.

### Perbaikan Bug
* Nama playlist Spotify yang dibuka dari Beranda atau Pencarian nggak lagi muncul pakai tanda '+', cover-nya langsung ke-load, dan jumlah lagu di Pustaka maupun dialog Tambah ke Playlist nunjukin angka aslinya.
* Klik playlist tangga lagu di Discovery sekarang langsung buka isi playlist, bukan malah pindah ke kolom search.
* Lagu speed up, nightcore, atau mashup yang judulnya mirip sekarang keputar sesuai lagunya, nggak ketukar versi reguler atau lagu lain.
* Sesi tangga lagu Spotify yang kedaluwarsa dan sesi Apple Music lama sekarang diperbarui atau dibersihkan otomatis.
* Bar mood di Beranda yang sebelumnya nggak bisa diklik, menu tema ganda, dan opsi kualitas AAC 320 kbps (Aura) yang sering muter lagu keliru sudah dibereskan dan dihapus.
* Cache format audio lama (misal OPUS waktu pindah ke FLAC) otomatis dibersihkan pas ganti kualitas supaya FLAC beneran keputar dan label codec-nya sesuai.
* Tombol pause MiniPlayer pas Liquid Glass aktif, garis tarik ganda di menu titik tiga, layar otomatis miring paksa di tab Video, foto artis di Rewind pas offline, MiniPlayer yang sempat hilang setelah selesai nonton Sonance Rewind, serta kendala koneksi Discord RPC semuanya sudah diperbaiki.
