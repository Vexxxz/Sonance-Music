# Catatan Rilis (Changelog)

Semua pembaruan penting dan catatan rilis resmi untuk Sonance didokumentasikan di sini.

---

## Sonance v1.4

### Filter Musik Terpadu (Smart Track Matching)
* **Akurasi Pemutaran Lagu Asli:** Penyatuan filter pembobotan ketat (Kemiripan Judul 45%, Nama Artis 35%, dan Durasi Lagu 20%) untuk semua pemutaran musik (Spotify & ekstensi audio), memastikan lagu yang dimainkan selalu lagu asli yang tepat dan bukan cover atau salah lagu.

### Penyesuaian Video Canvas
* **Sinkronisasi Animasi Latar:** Peningkatan akurasi logika pencocokan artis dan judul lagu pada Video Canvas agar visual animasi latar belakang selalu tepat dan tidak pernah salah artis.

### Perbaikan Crash Pencarian di Pustaka (Library Search Fix)
* **Stabilitas Navigasi Tab Pustaka:** Perbaikan penanganan state navigasi dan input pencarian di tab Pustaka (*Library*) agar aplikasi tidak force close atau crash saat berpindah tab atau mencari lagu.

### Stabilitas Antrean & Repeat Playlist
* **Manajemen Antrean Dedicated:** Pembaruan antrean playlist mandiri agar mode *Ulangi Semua (Repeat All)*, *Ulangi Satu Lagu (Repeat One)*, dan pemutaran acak (*Mix/Shuffle*) tidak macet di playlist panjang.
* **Auto-Load Playlist Penuh:** Aplikasi kini otomatis memuat seluruh lagu saat memutar playlist berukuran besar tanpa terpotong di batas awal.

### Manajemen Notifikasi & Clean Exit
* **Pembersihan Latar Belakang Total:** Saat aplikasi dihapus dari riwayat (*Recent Apps*), service pemutar musik langsung berhenti total dan notifikasi dibersihkan tanpa meninggalkan proses hantu di latar belakang.
* **Notifikasi Aplikasi Aktif:** Notifikasi status aktif dengan ikon Sonance yang bersih saat aplikasi sedang dibuka.

### Navigasi Notifikasi Update
* **Akses Cepat Pengaturan Pembaruan:** Mengetuk notifikasi pembaruan aplikasi kini langsung membuka menu Pengaturan Pembaruan di dalam aplikasi.
