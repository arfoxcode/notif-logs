# Notif Logs release guide

**English** · [Bahasa Indonesia](RELEASING.id.md)

## 1. One time only: create the release keystore

The keystore (signing key) defines the app's identity **forever**. An APK signed with a different key cannot update an
older one: users have to uninstall, and their data is lost. That is why the key is created on your own device, not in a
chat session or in CI.

In Termux:

```bash
pkg install openjdk-17 coreutils      # keytool and base64
pkg install gh && gh auth login       # optional, uploads the secrets for you
bash scripts/create-keystore.sh
```

The script creates `~/notif-logs-keystore/` containing the keystore, a random password, and a `keystore.properties` file.
If `gh` is ready it then uploads four secrets to the repository: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`,
and `KEY_PASSWORD`. Without `gh` it tells you how to add them manually under
Settings > Secrets and variables > Actions.

**Back that folder up in at least two safe places.** GitHub Secrets cannot be read back, so your backup is the only
copy. Never commit it or paste its contents anywhere.

## 2. Publishing a new version

1. Raise `versionCode` and `versionName` in `app/build.gradle`.
2. Update the changelog in `README.md` and `README.id.md`, the F-Droid changelog in
   `fastlane/metadata/android/*/changelogs/<versionCode>.txt` (500 bytes max), and `metadata/com.arfoxcode.notiflogs.yml`.
3. Open a PR. The **Build Check** workflow verifies that it compiles and that the release signing path works
   (with a throwaway key).
4. After merging, publish a GitHub Release with the tag `vX.Y.Z`. The **Android Release Build** workflow builds the signed
   APK and uploads it to the release. The certificate fingerprint appears in the job summary.

If the secrets are not set the workflow still runs, but it produces a **debug** APK and prints a warning.

## 3. Local release build (JStudio/Termux)

Copy `~/notif-logs-keystore/keystore.properties` to the repository root (it is already in `.gitignore`), then run:

```bash
./gradlew assembleRelease
```

Without `keystore.properties` and without the environment variables the result is an **unsigned** APK
(`app-release-unsigned.apk`). This is what F-Droid expects.

## 4. Moving on from the debug release (v2.7.0)

The v2.7.0 APK is signed with a random debug key. The first release signed with the permanent keystore cannot update it:
users must uninstall and reinstall. The sooner the switch happens, the fewer people are affected. After that, every
later release can update the previous one.

## 5. F-Droid and GitHub

F-Droid signs apps with its own key, so an F-Droid APK and a GitHub APK cannot update each other. Pick one channel per
device, unless you later adopt reproducible builds.

## 6. If the key is leaked or lost

A lost key cannot be recovered; the only way forward is a new package ID. For a leaked key, delete the secrets on GitHub
immediately and announce it. Backups and secrecy are equally important.
