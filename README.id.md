# Notif Logs v2.7.2

[English](README.md) · **Bahasa Indonesia**

Notif Logs adalah aplikasi Android lokal untuk mencatat dan mengelola notifikasi dalam bentuk thread/chat.

**Bahasa:** aplikasi mengikuti bahasa perangkat (Indonesia atau Inggris; bahasa lain memakai Inggris). Di Android 13 ke atas, bahasa bisa dipilih per aplikasi di Pengaturan sistem > Aplikasi > Notif Logs > Bahasa.

## Perubahan v2.7.2

- Diagnostics punya bagian baru "Kesehatan pencatatan" yang tampil seketika tanpa menunggu database: notifikasi yang diterima listener dibanding yang tersimpan, kapan proses aplikasi dimulai, keadaan thread database (siaga atau sibuk, panjang antrean), error database terakhir, dan pabrikan perangkat.
- Error saat menulis log runtime tidak lagi ditelan diam-diam; disimpan untuk Diagnostics dan Logcat.
- Watchdog mencatat bila thread database sibuk lebih dari 60 detik.
- Diagnostics punya pintasan ke layar autostart / baterai pabrikan (Xiaomi, Huawei, Oppo, Vivo), dengan cadangan ke halaman detail aplikasi. Banyak ponsel mematikan aplikasi latar belakang walau pengecualian optimasi baterai Android sudah diberikan.
- Rilis ini ditandatangani dengan kunci yang sama seperti v2.7.1, sehingga bisa memperbarui v2.7.1 seperti biasa.

## Perubahan v2.7.1

- Pemulihan listener lebih tangguh: self-heal kini menunda percobaan berikutnya (2, 4, 8, lalu maksimal 15 menit), mematikan lalu menyalakan komponen listener setelah gagal berulang (atau saat Self-heal diketuk), dan hanya mencatat percobaan awal serta pesan pemulihan.
- Layar utama menampilkan keadaan listener yang sebenarnya, bukan sekadar "akses diberikan", dan memeriksa callback listener serta ikatan sistem, sehingga listener yang berfungsi tidak lagi memicu alarm palsu.
- Diagnostics menampilkan status callback, ikatan sistem, jumlah percobaan self-heal berturut-turut, dan toggle komponen terakhir.
- Bahasa Inggris menjadi default; Indonesia dipakai di perangkat berbahasa Indonesia. Thread tanpa judul dan pesan log kini juga mengikuti bahasa, dan Android 13+ bisa memilih bahasa per aplikasi di pengaturan sistem.
- Memperbaiki tautan kode sumber yang rusak di listing F-Droid.

## Perubahan v2.7

- Tampilan baru bertema biru langit dan putih, dengan mode malam berwarna navy. Tema bisa diatur: Ikuti sistem, Terang, atau Gelap (Pengaturan, atau tombol bulan/matahari di kartu utama). Pilihan dark mode dari versi lama tetap dihormati.
- 36 ikon baru (Material Symbols, Apache 2.0), ikon aplikasi adaptive baru, dan ikon status bar berupa siluet lonceng.
- Layar utama: kartu status bergradien, ubin aksi cepat, kartu statistik berikon, kolom cari dengan tombol hapus, dan navigasi bawah berikon.
- Logo aplikasi sumber notifikasi tampil di daftar thread, daftar aturan, dan layar chat (huruf pertama bila logo tidak tersedia).
- Setiap layar dalam memakai header dengan tombol kembali; tombol "Kembali" di bawah dihapus. Pengaturan memakai saklar sungguhan dan kontrol kapsul untuk pilihan dedup, window, retensi, dan aturan aplikasi.
- ID paket berubah menjadi `com.arfoxcode.notiflogs` (persiapan F-Droid), dan proyek kini memakai Gradle wrapper.

### Catatan upgrade ke v2.7

- Karena ID paket berubah, v2.7 terpasang sebagai aplikasi terpisah dari versi lama (`com.navre.notiflogs`). Data tidak otomatis pindah, dan versi lama bisa dihapus setelah Anda yakin tidak membutuhkannya lagi.
- Versi 2.6 tidak pernah dirilis terpisah; perubahannya (di bawah) ikut masuk ke v2.7.

## Perubahan v2.6

- Watchdog hanya melakukan rebind saat listener benar-benar terputus, dengan masa tenggang awal 60 detik dan cooldown 2 menit. Sebelumnya listener sehat dianggap stale setelah 6 menit sehingga rebind dan log WARN muncul tiap 30 detik.
- Dedup tidak lagi membuang pesan identik yang dikirim di waktu berbeda pada percakapan yang sama (kunci notifikasi kini selalu dipasangkan dengan waktu notifikasi). Mode AGGRESSIVE kini benar-benar berbeda dari NORMAL, dan tombol Bersihkan tidak lagi menghapus pesan berulang.
- Semua akses database berjalan di thread terpisah; kotak pencarian di-debounce 250 ms.
- Daftar thread dimuat dengan satu query, bukan satu query per thread.
- Database v5: index pencarian yang tidak terpakai dihapus, kolom `raw` hanya terisi saat debug logging aktif, dan VACUUM dijalankan sekali setelah migrasi. Pencarian kini aman untuk karakter `%` dan `_`.
- Status runtime yang sering berubah ditulis ke SharedPreferences secara berkelompok (maksimal tiap 5 detik).
- Workflow baru "Build Check" memeriksa kompilasi pada setiap pull request.

### Catatan upgrade ke v2.6

- Migrasi database v5 mengosongkan kolom `raw` pada semua catatan lama secara permanen. Cadangkan `notif_logs.db` lebih dulu bila perlu.
- Pembaruan di atas versi yang sudah terpasang hanya berhasil bila APK baru ditandatangani dengan kunci yang sama. Jika tidak, Android menolak update dan menghapus aplikasi berarti menghapus datanya.

## Fokus update v2.4

- Thread/catatan notifikasi sekarang memakai kombinasi **judul + nama aplikasi**.
- Nama package tetap disimpan untuk rules/debug internal, tetapi tidak lagi menjadi identitas utama catatan UI.
- Filter group summary untuk mengurangi notifikasi dobel dari aplikasi chat.
- Parser MessagingStyle untuk mengambil isi pesan dari notifikasi chat modern.
- Dedup mode: SAFE, NORMAL, AGGRESSIVE.
- Dedup window bisa diatur: 5s, 30s, 60s, 120s.
- Settings baru untuk capture ongoing, retention, hide preview, debug logging.
- Diagnostics baru untuk melihat listener, battery, last capture, last saved, last skip, dan alasan skip terakhir.
- Runtime logging lebih hemat, INFO detail hanya disimpan saat debug logging aktif.
- gradle.properties diringankan untuk build di HP RAM kecil/JStudio.

## Package

`com.arfoxcode.notiflogs`

## Build

Gunakan Gradle Wrapper agar versi Gradle konsisten:

```bash
./gradlew assembleDebug
```

Project ini memakai Kotlin + Android Gradle Plugin dan ditargetkan untuk JStudio/Android Studio.

Rekomendasi `gradle.properties` sudah disetel untuk RAM kecil:

```properties
org.gradle.jvmargs=-Xmx1024m -XX:MaxMetaspaceSize=384m -Dfile.encoding=UTF-8
android.useAndroidX=true
kotlin.code.style=official
kotlin.jvm.target.validation.mode=warning
org.gradle.daemon=true
org.gradle.parallel=false
org.gradle.workers.max=1
kotlin.incremental=true
android.nonTransitiveRClass=true
```

## Catatan

Aplikasi tidak memakai permission INTERNET. Semua data notifikasi disimpan lokal di SQLite.

## Rilis

Lihat [RELEASING.id.md](RELEASING.id.md) untuk cara membuat keystore, mengatur secret, dan menerbitkan versi baru.

## Lisensi pihak ketiga

Ikon antarmuka berasal dari [Material Symbols](https://github.com/google/material-design-icons) oleh Google, berlisensi Apache License 2.0.
