# Daftar Belanja

Voice-controlled shopping list for Android, in Bahasa Indonesia. Native Kotlin +
Jetpack Compose (Material 3), Room persistence. Speak or type commands to
add/edit/delete items, scan receipts, and search places in Google Maps.

A second tab, **Tugas**, holds to-do lists: multiple named lists (with optional
cover photos), each containing tasks with a title, optional photo, and done
state. Voice/text commands there are interpreted as task operations — the AI
context follows the screen you're on (list overview vs. inside a list), never
guesswork. Shopping items can carry reference photos too. All photos are
compressed on-device into app-private storage and travel inside the ZIP
backup, so they survive moving to a new phone. Backups are a single `.zip`
(manifest + photo files); legacy JSON backups still restore.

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
