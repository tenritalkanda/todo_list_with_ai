# Project: Daftar Belanja (voice shopping list)

Android native, Kotlin + Jetpack Compose (Material 3), Room persistence.
Package `com.tenri.daftarbelanja`, `minSdk 26`, `targetSdk 36`.

## UI automation: Maestro

UI testing runs through **Maestro MCP**, registered in `.mcp.json` (project scope).
Tools: `list_devices`, `inspect_screen`, `take_screenshot`, `run`, `cheat_sheet`.

Maestro flows live in `flows/` as YAML. Call `cheat_sheet` before writing
unfamiliar commands. Prefer one full flow over many single-command `run` calls.

Neither `adb` nor `java` is on `PATH` on this machine, so export this first:

```bash
export SDK=/opt/homebrew/share/android-commandlinetools
export ANDROID_SDK_ROOT="$SDK"
export PATH="$SDK/platform-tools:$SDK/emulator:$PATH"
export JAVA_HOME=/opt/homebrew/opt/openjdk

./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Installing on the physical phone: debug vs release

The user's phone is `30261039` (23049PCD8G, Android 15, 120 Hz). Ask which
mode before installing — they are for different purposes:

- **debug** — `./gradlew installDebug`. Use while developing or hunting a bug:
  debuggable (`run-as` can inspect `databases/`, debugger attachable), faster
  builds. Warning: **first scroll after every cold start lags ~3 s in debug
  builds** — ART JIT-compiles the scroll/compose/animation code paths on first
  use. This is inherent to debuggable apps, NOT a code problem. Never judge or
  "fix" UI performance from a debug build; measure on release instead.
- **release** — the daily-use build. R8 + AOT baseline profiles make even the
  first scroll smooth (measured 2026-11-29: 118 ms → 7 ms median frame time on
  first scroll after cold start, same device). The project has no signingConfig,
  so sign manually with the debug keystore — same signature as debug builds,
  so `install -r` upgrades in place without wiping data:

```bash
./gradlew assembleRelease
ZIPALIGN=$(ls $SDK/build-tools/*/zipalign | sort -V | tail -1)
APKSIGNER=$(ls $SDK/build-tools/*/apksigner | sort -V | tail -1)
"$ZIPALIGN" -f 4 app/build/outputs/apk/release/app-release-unsigned.apk /tmp/app-release-aligned.apk
"$APKSIGNER" sign --ks ~/.android/debug.keystore --ks-pass pass:android \
  --key-pass pass:android --out /tmp/app-release-signed.apk /tmp/app-release-aligned.apk
adb -s 30261039 install -r /tmp/app-release-signed.apk
```

Rules of the road:

- Always `install -r`, never uninstall — switching modes keeps the sqlite data
  as long as the signature matches.
- Everything is currently signed with the **debug keystore**. If a proper
  upload key is introduced later (e.g. for Play Store), builds signed with it
  cannot upgrade over debug-key installs — plan backup/restore of user data
  before switching keys.
- **The manual sign chain can silently install a stale APK.** 2026-11-29 incident:
  `apksigner` needs java on PATH (`export JAVA_HOME=/opt/homebrew/opt/openjdk` first) —
  without it the sign step fails, and if stderr is suppressed the chain still runs
  `adb install` on the OLD `/tmp/app-release-signed.apk` (can be sessions old, wrong
  schema entirely). `install` still prints Success. Rules: never `2>/dev/null` the sign
  step, `rm -f` the /tmp intermediates before re-signing, and before installing verify
  the signed artifact itself — unzip `classes*.dex` and check the Room identity hash
  from `app/build/generated/ksp/release/.../AppDatabase_Impl.kt` is present:
  `strings classes*.dex | grep -c <hash>` must be > 0. After install, verify with a real
  cold start: `am force-stop`, `logcat -c`, launch, wait 5 s, `logcat -d | grep -c
  'FATAL EXCEPTION'` must be 0 AND `pidof` must return a pid — a launch behind the
  lockscreen can pass trivially without ever starting the app.

- Release installs are not debuggable: `run-as` stops working. To inspect the
  db again, reinstall the debug build (`install -r`, data preserved).
- To measure scroll/render performance: `dumpsys gfxinfo com.tenri.daftarbelanja reset`,
  perform swipes via `input swipe`, then read `dumpsys gfxinfo com.tenri.daftarbelanja framestats`.

## Emulator: always windowed

**Never boot with `-no-window`.** The user watches the device window live and
judges the automation like a manual QA would — a headless run that only returns
screenshots loses the point of the tool.

```bash
emulator -avd test36b -no-boot-anim -gpu swiftshader_indirect -no-snapshot &
```

Check it came up: `adb wait-for-device` then `sys.boot_completed` = `1`.
Device serial is `emulator-5554`. AVD `test36b` = API 36 google_apis arm64-v8a.

## Environment gotchas

- `maestro` needs Java on PATH or `JAVA_HOME`. Use `JAVA_HOME=/opt/homebrew/opt/openjdk`
  (keg-only, so `java` is not on PATH by default).
- `sdkmanager` / `avdmanager` need `JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home`.
- `brew install maestro` resolves to an unrelated **cask** (a desktop app). The CLI is
  `brew install mobile-dev-inc/tap/maestro`, and that tap needs `brew trust --formula mobile-dev-inc/tap/maestro` first.
- API 36 images use dynamic partitions, so the emulator enforces a **6 GiB userdata floor**
  and ignores `disk.dataPartition.size` / `-partition-size`. Boot fails outright if free disk
  is under ~7.2 GB.
- One emulator at a time. Multiple agents (Qoder, Command Code) share `emulator-5554` —
  do not kill or reboot it while another session's QA run is in flight.
