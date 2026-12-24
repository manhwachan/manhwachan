# Contributing to Manhwa Chan

Issues and pull requests are welcome. For bigger changes, open an issue first so we can agree on the direction.

If something is wrong in the reader, downloads, trackers or library, check whether it also happens in
[Mihon](https://github.com/mihonapp/mihon). If it does, the fix belongs there, following
[their guide](https://github.com/mihonapp/mihon/blob/main/CONTRIBUTING.md), and reaches this app with their next version.

## Code

You need JDK 21 and the Android SDK. Before sending a change:

```
./gradlew spotlessApply
./gradlew :app:testDebugUnitTest
```

Changes to accounts, profiles, friends or messages also need the tests that run against the Firebase emulator, which
check the security rules. [ACCOUNTS.md](./ACCOUNTS.md) shows how.

What this project added lives in `app/src/main/java/mihon/feature`: `recap`, `social`, `sync` and `together`. Keeping
changes to Mihon's own files small makes it easier to take over their updates.

## Forks

Forks are allowed under the [license](./LICENSE). Please give yours another name, icon and `applicationId`, connect it to
a Firebase project of your own, and keep the credits to Mihon and Tachiyomi.

## Releasing a new version

The app finds new versions by itself in this repository's latest release. For that to work:

1. Raise both `versionCode` and `versionName` in `app/build.gradle.kts`, and add the version to `CHANGELOG.md`.
2. Build with `./gradlew :app:assembleRelease -Penable-updater`, signed with the same key as before. Android turns down
   an update signed with another one.
3. Publish a release tagged `v` and the version name, such as `v1.0.1`, with the APKs attached. Their names have to end
   in the architecture, such as `-arm64-v8a.apk`. The one without an architecture is for every other phone.
