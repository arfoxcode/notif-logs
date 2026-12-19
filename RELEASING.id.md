# Panduan rilis Notif Logs

[English](RELEASING.md) · **Bahasa Indonesia**

## 1. Sekali saja: buat keystore rilis

Keystore (kunci tanda tangan) menentukan identitas aplikasi **selamanya**. APK yang ditandatangani kunci berbeda
tidak bisa menimpa APK lama; pengguna harus uninstall dan datanya hilang. Karena itu kunci dibuat di perangkat Anda,
bukan di chat atau CI.

Di Termux:

```bash
pkg install openjdk-17 coreutils      # keytool dan base64
pkg install gh && gh auth login       # opsional, agar secret terkirim otomatis
bash scripts/create-keystore.sh
```

Skrip membuat `~/notif-logs-keystore/` berisi keystore, sandi acak, dan `keystore.properties`, lalu (bila `gh` siap)
mengirim empat secret ke repo: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
Tanpa `gh`, skrip menunjukkan cara menambahkannya manual di Settings > Secrets and variables > Actions.

**Cadangkan folder itu di minimal dua tempat aman.** GitHub Secrets tidak bisa dibaca kembali, jadi cadangan Anda
adalah satu-satunya salinan. Jangan commit atau tempel isinya di mana pun.

## 2. Menerbitkan versi baru

1. Naikkan `versionCode` dan `versionName` di `app/build.gradle`.
2. Perbarui changelog di `README.md`, `fastlane/metadata/android/*/changelogs/<versionCode>.txt` (maks. 500 byte),
   dan `metadata/com.arfoxcode.notiflogs.yml`.
3. Buka PR; workflow **Build Check** memeriksa kompilasi dan jalur penandatanganan (dengan kunci sekali pakai).
4. Setelah merge, terbitkan GitHub Release dengan tag `vX.Y.Z`. Workflow **Android Release Build** membangun APK
   yang ditandatangani dan mengunggahnya ke rilis. Sidik jari sertifikat tampil di ringkasan job.

Bila secret belum diatur, workflow tetap berjalan tetapi menghasilkan APK **debug** dengan peringatan.

## 3. Build rilis lokal (JStudio/Termux)

Salin `~/notif-logs-keystore/keystore.properties` ke root repo (berkas ini sudah ada di `.gitignore`), lalu:

```bash
./gradlew assembleRelease
```

Tanpa `keystore.properties` dan tanpa variabel lingkungan, hasilnya APK **tanpa tanda tangan**
(`app-release-unsigned.apk`). Itu perilaku yang diharapkan F-Droid.

## 4. Peralihan dari rilis debug (v2.7.0)

APK v2.7.0 ditandatangani kunci debug acak. Rilis pertama yang memakai keystore tetap tidak bisa memperbarui v2.7.0:
pengguna harus uninstall lalu memasang ulang. Makin cepat peralihan ini dilakukan, makin sedikit yang terdampak.
Setelah itu, semua rilis berikutnya bisa saling memperbarui.

## 5. F-Droid dan GitHub

F-Droid menandatangani aplikasi dengan kuncinya sendiri, sehingga APK F-Droid dan APK GitHub tidak bisa saling
memperbarui. Pilih satu saluran per perangkat, kecuali nanti memakai reproducible build.

## 6. Bila kunci bocor atau hilang

Kunci yang hilang tidak bisa dipulihkan; satu-satunya jalan adalah ID paket baru. Kunci yang bocor: segera hapus
secret di GitHub dan umumkan. Karena itu cadangan dan kerahasiaan sama pentingnya.
