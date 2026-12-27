# To do

A compact, local-only Android to-do list. One list, dense rows, no accounts, no internet permission. Optionally keeps a one-way copy in a file you pick, such as in Google Drive (Settings).

- Design: [docs/DESIGN.md](docs/DESIGN.md)
- Mockup: https://claude.ai/artifact/4z6h26CWQjMB9JNMZPyv1t (page "Chosen design")

APKs are built locally on Hardy's machine, not in GitHub Actions (Actions minutes are metered on private repos).

## Building

- **GitHub Actions** (`.github/workflows/android.yml`): builds on every push to app code and publishes the APK as a GitHub release `v<version>`; open the release page on the phone and tap the .apk. Every build is signed with one key kept in the Actions cache, so updates install over the old app. Needs Actions to run on this repo (private repos use metered minutes).
- **On your own machine**: install Android Studio (it brings the Android SDK), open this folder, then Build › Build APK(s). Or from a terminal with the SDK installed: `./gradlew assembleDebug`, APK at `app/build/outputs/apk/debug/app-debug.apk`. A local build uses a different key from CI, so switching between them needs one uninstall.
