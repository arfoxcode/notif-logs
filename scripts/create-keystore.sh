#!/usr/bin/env bash
# Membuat keystore rilis Notif Logs DI PERANGKAT ANDA.
# Kunci privat sengaja tidak dibuat di chat/CI: kunci ini menentukan identitas aplikasi selamanya.
#
# Kebutuhan (Termux):  pkg install openjdk-17 coreutils
# Opsional (kirim otomatis ke GitHub Secrets):  pkg install gh   lalu   gh auth login
#
# Pemakaian:  bash scripts/create-keystore.sh
set -euo pipefail

REPO="${REPO:-arfoxcode/notif-logs}"
DIR="${KEYSTORE_DIR:-$HOME/notif-logs-keystore}"
ALIAS="${KEY_ALIAS:-notiflogs}"
JKS="$DIR/notif-logs-release.jks"

need() {
  command -v "$1" >/dev/null 2>&1 || { echo "Perlu '$1'. $2" >&2; exit 1; }
}
need keytool "Termux: pkg install openjdk-17"
need base64 "Termux: pkg install coreutils"

if [ -e "$JKS" ]; then
  echo "Keystore sudah ada di: $JKS" >&2
  echo "Tidak ditimpa. Kunci baru berarti aplikasi tidak bisa diperbarui dari kunci lama." >&2
  echo "Pindahkan/hapus manual hanya jika Anda benar-benar yakin." >&2
  exit 1
fi

umask 077
mkdir -p "$DIR"
chmod 700 "$DIR"

# Sandi acak 28 karakter. PKCS12 memakai satu sandi yang sama untuk keystore dan kunci.
PASS="$(head -c 48 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | head -c 28)"
if [ "${#PASS}" -lt 28 ]; then echo "Gagal membuat sandi acak." >&2; exit 1; fi

keytool -genkeypair \
  -keystore "$JKS" -storetype PKCS12 \
  -alias "$ALIAS" -keyalg RSA -keysize 4096 -validity 36500 \
  -storepass "$PASS" -keypass "$PASS" \
  -dname "CN=arfoxcode, O=arfoxcode, C=ID"
chmod 600 "$JKS"

B64_FILE="$DIR/keystore.base64.txt"
if base64 -w0 "$JKS" >/dev/null 2>&1; then base64 -w0 "$JKS" > "$B64_FILE"; else base64 "$JKS" | tr -d '\n' > "$B64_FILE"; fi

cat > "$DIR/credentials.txt" <<CRED
KEYSTORE_FILE=$JKS
KEY_ALIAS=$ALIAS
KEYSTORE_PASSWORD=$PASS
KEY_PASSWORD=$PASS
CRED

# Untuk build lokal (JStudio/Termux): salin ke root repo sebagai keystore.properties (sudah di .gitignore).
cat > "$DIR/keystore.properties" <<PROPS
storeFile=$JKS
storePassword=$PASS
keyAlias=$ALIAS
keyPassword=$PASS
PROPS

echo
echo "== Sidik jari sertifikat (catat; dipakai untuk memverifikasi APK) =="
keytool -list -v -keystore "$JKS" -storepass "$PASS" 2>/dev/null | grep -E "SHA256:|Alias name|Valid from" || true

echo
if command -v gh >/dev/null 2>&1 && gh auth status >/dev/null 2>&1; then
  printf '%s' "$(cat "$B64_FILE")" | gh secret set KEYSTORE_BASE64 --repo "$REPO"
  printf '%s' "$PASS" | gh secret set KEYSTORE_PASSWORD --repo "$REPO"
  printf '%s' "$ALIAS" | gh secret set KEY_ALIAS --repo "$REPO"
  printf '%s' "$PASS" | gh secret set KEY_PASSWORD --repo "$REPO"
  echo "Empat secret sudah dikirim ke $REPO."
else
  echo "gh belum terpasang/login, jadi secret belum dikirim."
  echo "Tambahkan manual di GitHub: $REPO > Settings > Secrets and variables > Actions > New repository secret"
  echo "  KEYSTORE_BASE64    = isi berkas $B64_FILE"
  echo "  KEYSTORE_PASSWORD  = (lihat $DIR/credentials.txt)"
  echo "  KEY_ALIAS          = $ALIAS"
  echo "  KEY_PASSWORD       = (sama dengan KEYSTORE_PASSWORD)"
fi

echo
echo "================ PENTING ================"
echo "1. CADANGKAN folder ini di minimal DUA tempat aman (mis. pengelola sandi + penyimpanan offline):"
echo "     $DIR"
echo "   Kehilangan keystore atau sandi = aplikasi tidak bisa diperbarui lagi dengan identitas yang sama."
echo "2. JANGAN commit, bagikan, atau tempel isi folder itu di chat/issue."
echo "3. GitHub Secrets tidak bisa dibaca kembali, jadi cadangan ini satu-satunya salinan Anda."
