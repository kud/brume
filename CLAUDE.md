# brume

Native Android app: sounds for comfort and sleep, and a daily journal, for living with tinnitus. v1 is for its maintainer's own use; data stays on the phone. Wellness app, not a medical device.

The name lives only in `gradle.properties` (`app.name`, `app.label`, `app.applicationId` = `app.beansontoast.brume`). Kotlin packages are `app.beansontoast.brume.*`.

## Modules

- `:core`: pure Kotlin/JVM, no Android. Every number the app makes: `rng/` (own SplitMix64 + PCG32, golden vectors; never `kotlin.random`), `dsp/` (biquads), `sound/` (noise colours, generated ambiences, `SoundEngine`, `LevelRules`), `journal/`, `export/` (versioned JSON), `NightHours`. New sound behaviour comes with a test here.
- `:design` (`app.beansontoast.design`): only what other apps could share: `TextStyle.tabular()`, `LocalReducedMotion`, `rememberReducedMotion()`. The look itself (colours, type, patterns, controls, moves) is `:app`'s `ui/kit/`.
- `:app`: Android. `playback/` (Player, foreground `PlaybackService` with AudioTrack and platform MediaSession), `data/` (Room), `ui/` (Compose). DI by hand in `AppGraph`. Two flavours (`docs/updates.md`): `github` adds `src/github` (the in-app updater, `update/`, and its row and page in Settings), `fdroid` adds `src/fdroid` (stand-ins that draw nothing).

## Working here

- Full check: `export ANDROID_HOME=/root/android-sdk; ./gradlew -q :core:test :app:testGithubDebugUnitTest :app:testFdroidDebugUnitTest :app:lintGithubDebug :app:assembleGithubDebug :app:assembleFdroidDebug`, then `grep -c 'severity="Error"' app/build/reports/lint-results-githubDebug.xml` must print 0. Run it before every commit you'd push.
- Versions move together, in `gradle/libs.versions.toml`: AGP 9 with its built-in Kotlin (no `org.jetbrains.kotlin.android`; `kotlin-jvm` in the root build sets the Kotlin version for every module), Gradle 9, KSP, Room, the Compose BOM and Robolectric. `compileSdk` follows what AndroidX asks for (37.2); `targetSdk` stays 35 until its behaviour changes are tested on a phone. Dependabot proposes updates weekly.
- The release build shrinks resources it sees no use of. Anything found by name (`getIdentifier`) must have its prefix in `res/raw/keep.xml`; `GuardsTest` checks.
- **Playback** uses the platform `MediaSession` and `Notification.MediaStyle`, not Media3. Media3 resolves now; the swap is a change of its own.
- Room schemas are exported to `app/schemas` and committed; CI fails if they drift. Any schema change bumps the version and adds a migration test (`DatabaseTest`): stored data survives upgrades.
- Renders: `BRUME_RENDERS=<dir> ./gradlew :app:testGithubDebugUnitTest --tests '*MotifsRenders*'` writes PNGs of each screen on invented data, day and night, in both languages, at text sizes 1.0, 1.3 and 2.0; `BRUME_SHOTS=<regex>` keeps some of them. The screens are listed in `renders/Shots.kt`, which `ReachTest` walks too.
- **Sync** (ADR `docs/adr/0001-folder-sync.md`): a user-chosen SAF folder holding `brume-sync.json`, merged by `:core` `sync/SyncMerge` (per-day later save wins, sessions union, settings per group). Levels never sync. The storage app uploads; sync never touches the network.
- Strings in English `values/` and French `values-fr/`, always both, in `src/main/res` and `src/github/res` (`GuardsTest` checks).
- **Updater** (`docs/updates.md`): pastille's, copied until Gamme's `kit/updates` exists; `update/Updates.kt` stays identical to pastille's but for its header, its package and one word in a comment, and the drift is listed in the doc. Each install follows its own variant: `.debug` takes `brume-<v>-debug.apk`, release `brume-<v>.apk`, so CI must keep those asset names. Never change the versionCode formula in `.github/workflows/android.yml`.

## Never

- Put health data in the repo, fixtures, tests or screenshots: a user's readings live only on their phone and in their exports. Fixtures are invented.
- Make a claim: no treats, cures, relieves, therapy, "reduces tinnitus", "clinically proven", in any string, the README or a commit. Use comfort, calm, sleep, cover, blend, track. `GuardsTest` scans the strings.
- Add network access outside the updater. Only the `github` flavour may use the network, and only to check and download its own releases from GitHub (`update/`, through `Hosts.ALLOWED`); `fdroid` and `src/main` stay network-free. `checkNoNetwork*` fails any `fdroid` variant asking for a network permission, and any `github` variant asking for more than `INTERNET` and `REQUEST_INSTALL_PACKAGES`; `GuardsTest` fails on `java.net`/HTTP code in `src/main` or `src/fdroid`, or in `src/github` outside `update/`.
- Raise the system volume or a level without a user action. Every start fades in; "Too loud" cuts to silence.
- Give a build that is not a release the identity of the installed app. A dev release is `app.beansontoast.brume.debug`; any other debug build is `.trial`, "Brume (essai)", beside it (`app/build.gradle.kts`, checked by `UpdatesTest`).
- Rest anything on colour alone. Selection is a check glyph and weight; values are written out.
- Add AI attribution: no `Co-Authored-By`, no session trailer or link, no "Generated by" footer.

## Commits

`<gitmoji> <type>(<scope>): <lowercase imperative summary>`, closed mapping: feat ✨, fix 🐛, docs 📝, refactor ♻️, chore 🧹, revert ⏪️, test ✅, build 🏗️, ci 👷, perf ⚡️, style 🎨. Author and committer `Erwann Mest <m@kud.io>`.

## Releases

A `vMAJOR.MINOR.PATCH-dev.N` tag (or the Android workflow run on `main` with that tag) publishes a pre-release of the `github` build: always `brume-<v>-debug.apk` (committed debug key, stable across runs), plus `brume-<v>.apk` and its mapping when the signing secrets exist; without them a dev release ships the debug APK alone. A final release waits for Erwann's word.
