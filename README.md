# f-istraction

On-device app blocker for Android. You choose which apps are off-limits and for how long;
f-istraction interrupts those apps when you open them. Everything runs locally: no network
permission, no accounts, no analytics.

## Status

| Milestone | State |
|---|---|
| 1. Foundation: project, architecture, Compose UI, app discovery, block list persistence | Done (build + unit tests; device check pending) |
| 2. Sessions: countdown, schedules, persistence, reboot recovery | Not started |
| 3. Enforcement: accessibility-based detection and blocking overlay | Not started |
| 4. Attempt escalation | Not started |
| 5. Reliability testing and documentation | Not started |

Nothing is blocked yet. See [docs/ENFORCEMENT.md](docs/ENFORCEMENT.md) for how blocking will
work, [docs/LIMITATIONS.md](docs/LIMITATIONS.md) for what it cannot guarantee, and
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for the module layout.

## Build

Requires JDK 17–21 and an Android SDK with platform 36.

```sh
export ANDROID_HOME=/path/to/android-sdk   # or create local.properties with sdk.dir=...
./gradlew :core:test :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Release build

```sh
./build-release.sh                          # signed APK in dist/
./build-release.sh --install                # build and install on the connected phone, keeping its data
./build-release.sh --install --replace-debug   # first time only: removes a debug install (deletes its data)
```

The script finds a JDK 17–21 and an Android SDK (installing one into `~/Android/Sdk` if needed),
runs the unit tests, and stamps each build with a date-based version so it always installs as an
update. On the first run it creates a signing key at `~/.f-istraction/release.jks` and
`keystore.properties` here. Both are git-ignored. **Back them up**: without the same key,
Android won't install an update over the app, and you'd have to uninstall and lose your data.
