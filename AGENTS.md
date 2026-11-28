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
