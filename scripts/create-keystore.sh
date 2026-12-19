#!/usr/bin/env bash
# Creates the Notif Logs release keystore ON YOUR OWN DEVICE.
# The private key is deliberately not created in a chat or in CI: it defines the app's identity forever.
#
# Requirements (Termux):  pkg install openjdk-17 coreutils
# Optional (uploads GitHub Secrets for you):  pkg install gh   then   gh auth login
#
# Usage:  bash scripts/create-keystore.sh
set -euo pipefail

REPO="${REPO:-arfoxcode/notif-logs}"
DIR="${KEYSTORE_DIR:-$HOME/notif-logs-keystore}"
ALIAS="${KEY_ALIAS:-notiflogs}"
JKS="$DIR/notif-logs-release.jks"

need() {
  command -v "$1" >/dev/null 2>&1 || { echo "'$1' is required. $2" >&2; exit 1; }
}
need keytool "Termux: pkg install openjdk-17"
need base64 "Termux: pkg install coreutils"

if [ -e "$JKS" ]; then
  echo "A keystore already exists at: $JKS" >&2
  echo "Not overwritten. A new key means the app can no longer be updated from the old key." >&2
  echo "Move or delete it manually only if you are absolutely sure." >&2
  exit 1
fi

umask 077
mkdir -p "$DIR"
chmod 700 "$DIR"

# Random 28-character password. PKCS12 uses one password for both the keystore and the key.
PASS="$(head -c 48 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | head -c 28)"
if [ "${#PASS}" -lt 28 ]; then echo "Could not generate a random password." >&2; exit 1; fi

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

# For local builds (JStudio/Termux): copy to the repo root as keystore.properties (already in .gitignore).
cat > "$DIR/keystore.properties" <<PROPS
storeFile=$JKS
storePassword=$PASS
keyAlias=$ALIAS
keyPassword=$PASS
PROPS

echo
echo "== Certificate fingerprint (write it down; used to verify the APK) =="
keytool -list -v -keystore "$JKS" -storepass "$PASS" 2>/dev/null | grep -E "SHA256:|Alias name|Valid from" || true

echo
if command -v gh >/dev/null 2>&1 && gh auth status >/dev/null 2>&1; then
  printf '%s' "$(cat "$B64_FILE")" | gh secret set KEYSTORE_BASE64 --repo "$REPO"
  printf '%s' "$PASS" | gh secret set KEYSTORE_PASSWORD --repo "$REPO"
  printf '%s' "$ALIAS" | gh secret set KEY_ALIAS --repo "$REPO"
  printf '%s' "$PASS" | gh secret set KEY_PASSWORD --repo "$REPO"
  echo "Four secrets were uploaded to $REPO."
else
  echo "gh is not installed or not logged in, so the secrets were not uploaded."
  echo "Add them manually on GitHub: $REPO > Settings > Secrets and variables > Actions > New repository secret"
  echo "  KEYSTORE_BASE64    = contents of $B64_FILE"
  echo "  KEYSTORE_PASSWORD  = (see $DIR/credentials.txt)"
  echo "  KEY_ALIAS          = $ALIAS"
  echo "  KEY_PASSWORD       = (same as KEYSTORE_PASSWORD)"
fi

echo
echo "================ IMPORTANT ================"
echo "1. BACK UP this folder in at least TWO safe places (e.g. a password manager + offline storage):"
echo "     $DIR"
echo "   Losing the keystore or its password = the app can never be updated with the same identity again."
echo "2. Do NOT commit, share, or paste the contents of that folder into a chat or issue."
echo "3. GitHub Secrets cannot be read back, so this backup is your only copy."
