# F-Droid submission

Everything needed to open the merge request to [`fdroid/fdroiddata`](https://gitlab.com/fdroid/fdroiddata) from your GitLab account once `v0.1.0` (the first final release) is published.

## Before the merge request

0. **Wait until 2027-04-30** (or until another app by the same author, such as Pastille or tutti, is accepted on F-Droid). Brume went public on **2026-10-31**; F-Droid's Quality Control point 6 requires 6 months of active public development without an exception.
1. **Tag `v0.1.0`** on `main` (with release keystore secrets set). Verify that the release workflow passes `Check the fdroid APK reproduces` (`apksigcopier compare --unsigned`) and attaches `brume-0.1.0-fdroid.apk`.
2. **Read the release certificate SHA-256 and full commit hash:**
   ```sh
   apksigner verify --print-certs brume-0.1.0-fdroid.apk | grep 'SHA-256'
   git fetch --tags && git rev-parse 'v0.1.0^{commit}'
   ```
3. **Copy `docs/fdroid/app.beansontoast.brume.yml`** into `metadata/app.beansontoast.brume.yml` in your `fdroiddata` fork and replace `V010_FULL_COMMIT_HASH` and `RELEASE_KEY_SHA256`.
4. **Validate locally** with `fdroidserver`:
   ```sh
   fdroid readmeta
   fdroid rewritemeta app.beansontoast.brume
   fdroid lint app.beansontoast.brume
   fdroid build -v -l app.beansontoast.brume
   ```

## Merge request template (`New app: Brume`)

````markdown
### Description

Brume is a fully offline Android wellbeing and soundscape companion (GPL-3.0-or-later): layered synthesised noises and CC0 field recordings, guided breathing, timed meditation, pitch finder and tone patterns, a private daily journal, and plain-language learning cards.

The `fdroid` build has zero network permissions (enforced at build time by `checkNoNetwork*` and `GuardsTest`). Two optional author-generated ambient music loops are declared transparently under `NonFreeAssets` and can be toggled off in Settings › Activities › Music.

Screenshots (rendered from invented fixtures, also in the fastlane folder):

![home](https://raw.githubusercontent.com/kud/brume/main/fastlane/metadata/android/en-US/images/phoneScreenshots/1.png)
![soundscape](https://raw.githubusercontent.com/kud/brume/main/fastlane/metadata/android/en-US/images/phoneScreenshots/2.png)
![breathe](https://raw.githubusercontent.com/kud/brume/main/fastlane/metadata/android/en-US/images/phoneScreenshots/3.png)

## Checklist

### Policy

* [x] The app complies with the [inclusion policy](https://f-droid.org/docs/Inclusion_Policy). _Pay special attention to Quality point 6._
* [x] The original app author has been notified (and does not oppose the inclusion).
  I am the author.
* [x] The upstream app source code repo contains the app metadata in a Fastlane folder structure (`en-US` and `fr-FR`).

### Docs

* [x] Please read the guide first if this is your first contribution.
* [x] Please make sure your metadata follows the best practice in our templates.
* [x] Please read the Build Metadata Reference and make sure your metadata is valid.
* [x] Please read the Quick Start Guide.

### Merge Request Setup

* [x] The title of this merge request should follow "New app: app name" format.
* [x] Please make sure your fdroiddata fork is public and your branch is not protected.
* [x] All related fdroiddata and RFP issues have been referenced (none).
* [x] Please only submit one app in one MR.

### Metadata

* [x] Metadata must be put in `metadata/<applicationId>.yml`.
* [x] Metadata must be a valid YAML file with LF line endings.
* [x] Don't add summary/description/changelog/images in the MR (all live in `fastlane/metadata/android/` upstream).
* [ ] Releases are tagged and auto update is enabled unless there is a special reason.
  Releases are tagged (`vMAJOR.MINOR.PATCH`; `-dev.N` tags are pre-releases), and versionName/versionCode are derived from the tag in CI and passed via `gradleprops:`. Each release updates the `Builds` entry by hand.
* [x] There is an issue tracker and contact info of the author.
* [x] An AuthorName is added.
* [x] No external git submodules or srclibs are used.
* [x] Reproducible Builds enabled (`Binaries` + `AllowedAPKSigningKeys`, JDK 21, `dependenciesInfo` off, `vcsInfo` off, `keepDebugSymbols` on `**/*.so`, verified with `apksigcopier compare --unsigned` in CI).
* [x] Universal APK (no large native binaries).
* [x] Only the latest version is kept in the metadata, with full commit hash.

### Pipeline

* [ ] All pipelines should pass.
* [ ] All warnings and errors in the Reports tab should be fixed or explained.
* [x] F-Droid CI runners are under GitLab's FOSS program.

/label ~"New App"
````
