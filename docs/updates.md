# In-app updates

Brume ships as two builds of the same app (`productFlavors` in `app/build.gradle.kts`):

- **`github`**: the APKs attached to GitHub Releases. It carries the in-app updater, and with it the only network access Brume has: `INTERNET` and `REQUEST_INSTALL_PACKAGES`, used only to check and download Brume's own releases from GitHub. Nothing about the person, their journal, levels or settings is ever sent; the request is the whole conversation.
- **`fdroid`**: no updater and no network at all. F-Droid (later, reproducible) updates it.

`src/main` stays network-free. `checkNoNetwork<Variant>` reads every merged manifest before it assembles or lints: an `fdroid` variant fails on any network permission, a `github` variant on anything beyond the updater's two. `GuardsTest` scans `src/main` and `src/fdroid` for `java.net`/HTTP code, and allows it in `src/github` only under `update/`.

## How it works

Copied from pastille's updater (kud/pastille, `app/src/github`, at 49975a8; its ADR is `docs/adr/0001-in-app-updates.md`):

- **When:** 3 s after Brume opens, at most every 15 minutes on a dev build and daily on a final one; and whenever Check is touched in Settings › Update.
- **What:** GitHub's `/repos/kud/brume/releases`, newest release above the installed version. A dev install (`-dev.N`) is offered dev pre-releases; a final install only finals. There is no channel switch yet: developer mode will carry it (atelier, `knowledge/projects/android-kit`).
- **Which file — each variant follows its own variant:** the `.debug` install takes `brume-<version>-debug.apk`, the release install `brume-<version>.apk`. An `-fdroid.apk` is never taken. CI names the assets this way (`.github/workflows/android.yml`); renaming them strands every install.
- **Safety:** HTTPS only, to `api.github.com`, `github.com` and GitHub's two asset hosts, redirects followed by hand and each hop checked; the asset must sit under `/kud/brume/releases/download/`, carry GitHub's SHA-256 digest and match it once downloaded; the APK must be this very package at the version named, with a versionCode no lower than the installed one. Then `PackageInstaller`, which always asks the person to confirm.
- **When GitHub says no** (2026-11-15, as tutti and pastille): a rate limit (429, or a 403 with `retry-after` or `x-ratelimit-remaining: 0`) reads "GitHub asks to wait", any other non-2xx "GitHub answered with an error", instead of "GitHub is unreachable" (`ApiRefusal` in `Updates.kt`). "See the versions on GitHub" opens github.com/kud/brume/releases in the browser, in every state; the app fetches nothing more.
- **Always a next step** (`UpdaterRetryTest`): no state may end where a tap does nothing.
  - A check or a download can be cancelled at once. It belongs to the updater, not to the page: leaving the page changes nothing.
  - **Download again** deletes the kept file and fetches it afresh. With nothing newer it fetches the installed version over itself: the only case where a build that isn't newer is accepted, and only that exact version. An older one stays refused.
  - Android's question turned down or left, or no answer within 60 s, leaves the build ready to install. Only the newest install session is listened to; older ones are given up.
  - A file already downloaded is checked again and used, also after a restart. One Android turned down is deleted, so the next try downloads afresh.
  - After a failed download GitHub is asked anew, in case the release was replaced. After a failed check, Try again only checks.
- **UI:** Settings › Update. Its row says where things stand; its page offers the next step in every state, and the releases page in the browser. A build found marks the Settings tab with a dot, which TalkBack says, until Later. Nothing opens by itself and nothing downloads until asked.

## versionCode

`(major·1 000 000 + minor·1 000 + patch)·100 + N` for `-dev.N` (N ≤ 98), `+ 99` for the final, derived in CI from the tag. `v0.1.0-dev.20` shipped as 100020, so dev.21 is 100021 and installs over it. **Never change the formula**: an install only updates in place to a higher code.

## Signing

The debug build, which every dev release ships, is signed with `app/debug.keystore`, committed and public by design: every CI run signs with the same key, so a newer debug APK installs over the last (`v0.1.0-dev.20` is signed by SHA-256 `ef2449e1…b74e`, that key). The release build will carry Erwann's release key: moving from the `.debug` app to the release one is a separate app (`app.beansontoast.brume` beside `app.beansontoast.brume.debug`), so it is one install by hand, carrying data over through the sync folder or an export, then the `.debug` app uninstalled.

## Trying a build before it is released

A pull request's `debug-apk` artifact is not a release: it has no version code of its own, and it installs as `app.beansontoast.brume.trial`, named "Brume (essai)", beside the Brume in use. It has its own empty journal and can't replace the other or read its data. Its updater sees the releases but refuses to install one, since they are another app. Choosing the same sync folder in both would mix their journals.

## Drift from pastille, until Gamme's `kit/updates`

`update/Updates.kt` is pastille's file unchanged but for its header and package; the rest is meant to move to `kit/updates` as one piece. Where Brume differs today:

- **Debug builds update.** Pastille's debug build never self-updates (`isAvailable = !DEBUG`, its CI debug key changes every run); Brume's does, from the `-debug.apk`, since every dev release so far is a debug build and its key is stable. `Updater.isAvailable` is always true and `brumeSource(debug)` picks the asset.
- **No snackbar or ⋮ menu.** Pastille announces with a snackbar over its list and keeps a ⋮ item; Brume marks its Settings tab.
- **No Test builds switch.** The channel follows the installed build (dev → dev pre-releases).
- **The next steps above**, cancel, download again and the 60 s limit included, are all in `Updater.kt`, and are Brume's; pastille's updater, which this was copied from, may need them too. `Updates.kt` is not touched by them.
- **Strings are resources** (EN and FR), where pastille's are inline English.
