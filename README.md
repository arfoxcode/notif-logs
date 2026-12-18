# Notif Logs v2.6

Notif Logs adalah aplikasi Android lokal untuk mencatat dan mengelola notifikasi dalam bentuk thread/chat.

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

## Lisensi pihak ketiga

Ikon antarmuka berasal dari [Material Symbols](https://github.com/google/material-design-icons) oleh Google, berlisensi Apache License 2.0.
