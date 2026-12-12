# Releasing and updates

## How a release is made

1. Change the number in [`VERSION`](../VERSION) following [semantic versioning](https://semver.org/):
   `MAJOR.MINOR.PATCH`. Bug fixes bump PATCH, new features bump MINOR, breaking changes bump MAJOR.
2. Add a section to [`CHANGELOG.md`](../CHANGELOG.md) titled `## [x.y.z] - YYYY-MM-DD` with the same number.
   Use the headings Added, Changed, Fixed, Removed, Security. These lines become the release notes and appear
   in the update pop-up.
3. Push to `main`. The workflow `.github/workflows/build.yml` runs the unit tests, builds a signed APK and
   publishes a GitHub Release `vX.Y.Z` with `Artha.apk` attached.

If `VERSION` was not changed, the build still runs but no release is published. If the changelog section is
missing, the build fails on purpose.

Put `[optional]` anywhere in a release's notes to let users dismiss that update with "Later". Without it,
the update pop-up is required.

## One-time setup: signing key and GitHub secrets

Android only installs an update if it is signed with the same key as the installed app, so the key must be
created once, kept private, and never committed.

1. Create a key (needs a JDK):
   ```
   keytool -genkeypair -alias artha -keyalg RSA -keysize 4096 -validity 36500 \
           -keystore artha-release.jks -storetype PKCS12
   ```
   Use one password for both the keystore and the key.
2. Turn it into one line of text: `base64 -w0 artha-release.jks` (on macOS: `base64 -i artha-release.jks`).
3. On GitHub open the repository, then **Settings → Secrets and variables → Actions → New repository secret**, and add:
   - `KEYSTORE_BASE64`: the one line from step 2
   - `KEYSTORE_PASSWORD`: the password you chose
4. Back up `artha-release.jks` and its password in a password manager. If they are lost, installed copies
   can never be updated and everyone has to reinstall.

Forks and contributors do not need the secrets: without them the workflow builds with the debug key and
publishes nothing.

## How the app finds updates

- Each time the app opens (at most hourly) `Updater` calls `https://api.github.com/repos/<owner>/Artha/releases/latest`.
  No account or token is needed, so the repository must be public.
- The release tag is compared with the installed `versionName` as semantic versions.
- If newer, the pop-up shows the release notes. "Update now" downloads the `.apk` asset inside the app and hands it
  to Android's installer, which installs over the old version and keeps all data.
- `versionCode` is set by the workflow from the run number, so it always increases.

## Limits

- The check happens when the app is opened, not in the background.
- Android may show its own confirm button, and asks the user once to allow installs from Artha.
- GitHub limits anonymous API requests per IP address. An hourly check is far below that.
