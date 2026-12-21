# Notif Logs v2.7.2

**English** · [Bahasa Indonesia](README.id.md)

Notif Logs is a local-only Android app that records your notifications and organizes them as chat-style threads.
It uses Android's Notification Listener Service and keeps everything on your device.

**Privacy:** the app does not request the INTERNET permission. All notification data is stored locally in SQLite.
No ads, no tracking, no external server.

**Language:** the app follows your device language (English or Indonesian; every other language falls back to English).
On Android 13 and later you can pick a language per app in system Settings > Apps > Notif Logs > Language.

## What's new in v2.7.2

- Diagnostics has a new "Capture health" section that appears immediately, without waiting for the database: notifications received by the listener vs saved, when the app process started, the state of the database thread (idle or busy, queue length), the last database error, and the device manufacturer.
- Runtime log write errors are no longer swallowed silently; they are kept for Diagnostics and Logcat.
- The watchdog records when the database thread has been busy for more than 60 seconds.
- Diagnostics has a shortcut to the manufacturer's autostart / battery screen (Xiaomi, Huawei, Oppo, Vivo), with a fallback to the app details page. Many phones kill background apps even when Android's battery optimization exemption is granted.
- This release is signed with the same key as v2.7.1, so it updates v2.7.1 normally.

## What's new in v2.7.1

- More robust listener recovery: the self-heal now backs off (2, 4, 8, then at most 15 minutes), re-toggles the listener component after repeated failures (or when you tap Self-heal), and only logs the first attempts plus a recovery message.
- The main screen shows the real listener state instead of just "access granted", and checks both the listener callback and the system binding, so a working listener no longer triggers false alarms.
- Diagnostics shows the callback state, the system binding, consecutive self-heal attempts, and the last component toggle.
- English is the default language; Indonesian is used on Indonesian devices. Untitled threads and log messages now follow the language too, and Android 13+ can pick a language per app in system settings.
- Fixed the broken source-code link in the F-Droid listing.

## What's new in v2.7

- New sky-blue and white look with a deep-navy night theme. Choose Follow system, Light, or Dark in Settings, or use the moon/sun button on the main card. An explicit dark-mode choice from older versions is kept.
- 36 new icons (Material Symbols, Apache 2.0), a new adaptive app icon, and a bell-silhouette status bar icon.
- Main screen: gradient status card, quick-action tiles, icon stat cards, a search field with a clear button, and an icon bottom navigation.
- The source app's logo is shown in the thread list, the rules list, and the chat screen (first letter if the logo is unavailable).
- Every inner screen uses a header with a back arrow. Settings uses real switches and segmented controls for dedup, window, retention, and app rules.
- The package ID is now `com.arfoxcode.notiflogs` (F-Droid preparation) and the project uses the Gradle wrapper.

### Upgrade notes for v2.7

- Because the package ID changed, v2.7 installs as a separate app from older versions (`com.navre.notiflogs`). Data is not migrated automatically; you can remove the old app once you no longer need it.
- Notification access has to be granted again for the new app.
- Version 2.6 was never released on its own; its changes (below) are part of v2.7.

## What's new in v2.6

- The watchdog only rebinds when the listener is really disconnected, with a 60-second startup grace period and a cooldown. Previously a healthy listener was treated as stale after 6 minutes, causing a rebind and a WARN log every 30 seconds.
- Dedup no longer drops identical messages sent at different times in the same conversation (the notification key is now always paired with the notification time). AGGRESSIVE mode now really differs from NORMAL, and the Clean button no longer deletes repeated messages.
- All database access runs on a separate thread; the search boxes are debounced by 250 ms.
- The thread list is loaded with one query instead of one query per thread.
- Database v5: the unused search index was removed, the `raw` column is only filled while debug logging is on, and VACUUM runs once after the migration. Search is now safe for the `%` and `_` characters.
- Frequently changing runtime status is written to SharedPreferences in batches (at most every 5 seconds).
- A new "Build Check" workflow verifies that every pull request compiles.

### Upgrade notes for v2.6

- Database migration v5 permanently clears the `raw` column of all existing records. Back up `notif_logs.db` first if you need it.
- An update over an installed version only works if the new APK is signed with the same key. Otherwise Android rejects the update, and uninstalling the app removes its data.

## v2.4 highlights

- Threads/records now use the combination of **title + app name**.
- The package name is still stored for internal rules/debugging but is no longer the primary identity of a UI record.
- Group-summary filter to reduce duplicate notifications from chat apps.
- MessagingStyle parser to read message text from modern chat notifications.
- Dedup modes: SAFE, NORMAL, AGGRESSIVE.
- Configurable dedup window: 5s, 30s, 60s, 120s.
- New settings for ongoing capture, retention, hide preview, and debug logging.
- New Diagnostics screen: listener, battery, last capture, last saved, last skip, and the last skip reason.
- Leaner runtime logging; detailed INFO logs are only stored while debug logging is on.
- `gradle.properties` tuned for builds on low-RAM phones/JStudio.

## Package

`com.arfoxcode.notiflogs`

## Build

Use the Gradle Wrapper so the Gradle version stays consistent:

```bash
./gradlew assembleDebug
```

The project uses Kotlin and the Android Gradle Plugin, and targets JStudio/Android Studio.

The recommended `gradle.properties` is tuned for low RAM:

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

## Translations

User-visible text lives in `res/values/strings.xml` (English, the default) with Indonesian in `res/values-in/strings.xml`, and
in the code as `L.t("Indonesian", "English")` pairs (`util/LocaleText.kt`). Any language other than Indonesian shows English.
Adding more languages is welcome; it will need those pairs to move into string resources first.

## Releasing

See [RELEASING.md](RELEASING.md) for how to create the keystore, set the secrets, and publish a new version.

## Third-party licenses

The interface icons come from [Material Symbols](https://github.com/google/material-design-icons) by Google, licensed under the Apache License 2.0.
