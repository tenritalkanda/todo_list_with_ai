# Daftar Belanja

Voice-first Android app in Bahasa Indonesia. Native Kotlin + Jetpack Compose
(Material 3), Room persistence. The name stuck, but the app has outgrown it:
besides the shopping list it manages task lists, scans receipts, and looks up
places in Google Maps.

## Features

Three tabs, each with its own command input:

- **Daftar Belanja** — add, edit, delete, and query shopping items ("tambahkan
  beras lima kilo", "apa saja yang belum dibeli?"). Several items per command,
  natural quantities/units, contextual follow-ups ("ubah jadi tiga kilo"),
  optional reference photo per item, bought/pending grouping.
- **Tugas** — multiple named task lists with optional cover photos, each task
  with a title, optional photo, and done state. The AI context follows the
  screen you're on (list overview vs. inside a list).
- **Cari di Maps** — directions ("ke Monas", "rute tercepat ke ...") and place
  searches ("SPBU terdekat", "apotek yang buka sekarang"). Parsed on-device
  with regex — no API key needed, works offline — then opened in Google Maps.

Shopping and task commands run through the Coding Portal API with your own API
key, stored encrypted on-device. The receipt button on the shopping tab scans a
receipt from camera or gallery: the AI extracts store, date, items, prices,
discounts, and totals into a receipt history, and scans are saved as history
only — they do not alter the shopping list.

A home-screen widget offers three shortcuts: **Ask Anything** (focus the
command field), **Search Map**, and **Voice Belanja** (start listening).

Settings holds the API key, theme (system/light/dark), the last AI
request/response for debugging, and backup/restore. Photos are compressed
on-device into app-private storage. Backups are a single `.zip` (manifest +
photo files) containing shopping items, receipts, task lists, photos, theme,
and API key, so they survive moving to a new phone; restore replaces all
current data, and legacy JSON backups still restore. The ZIP contains your API
key — keep it private.

## Building and installing

Prerequisites: Android SDK command-line tools and OpenJDK — see `AGENTS.md`
for the exact paths on this machine.

There are two install modes, pick per purpose:

### Debug — while developing or hunting bugs

```bash
./gradlew installDebug
```

Debuggable: attach a debugger, inspect the database with `run-as`. Faster
builds. One caveat: **first scroll after every cold start lags ~3 s in debug
builds** — ART JIT-compiles the scroll/compose code paths on first use. That is
inherent to debuggable apps, not a bug in this app. Never judge UI performance
from a debug build.

### Release — ready for actual daily use

```bash
./gradlew assembleRelease
ZIPALIGN=$(ls $SDK/build-tools/*/zipalign | sort -V | tail -1)
APKSIGNER=$(ls $SDK/build-tools/*/apksigner | sort -V | tail -1)
"$ZIPALIGN" -f 4 app/build/outputs/apk/release/app-release-unsigned.apk /tmp/app-release-aligned.apk
"$APKSIGNER" sign --ks ~/.android/debug.keystore --ks-pass pass:android \
  --key-pass pass:android --out /tmp/app-release-signed.apk /tmp/app-release-aligned.apk
adb install -r /tmp/app-release-signed.apk
```

R8 + AOT baseline profiles: smooth even on the first scroll after a cold start.
Signed with the debug keystore on purpose — same signature as debug builds, so
`install -r` switches modes in place and **never wipes your data**. Do not
uninstall to switch modes; just install over.

## Development

- Unit tests: `./gradlew testDebugUnitTest`
- UI automation: Maestro flows in `flows/` — details in `AGENTS.md`
- Emulator setup and machine-specific gotchas: `AGENTS.md`
