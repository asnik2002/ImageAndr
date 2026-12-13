# Build / установка APK

Prerequisites: Android Studio with Android SDK platform 35, build-tools 35.0.0, JDK 17, Gradle 8.9. First build needs network access for Gradle dependencies; runtime does not. No paid API or credentials required.

Open the root folder in Android Studio. Choose Gradle 8.9 locally (wrapper binary is intentionally not supplied). Or run from a terminal:

```sh
gradle --version
gradle :core:test :app:lintDebug :app:assembleDebug :app:bundleRelease
gradle :app:connectedDebugAndroidTest
```

APK path: `app/build/outputs/apk/debug/app-debug.apk` (only after successful build). AAB path: `app/build/outputs/bundle/release/` (unsigned candidate; production signing not configured). A debug APK can be installed via Android Studio Run, or `adb install -r app/build/outputs/apk/debug/app-debug.apk` on a test device with USB debugging, or manually transfer it to the phone and open it, granting install permission only to the trusted source. Do not distribute debug APK as a production release.

GitHub Actions `.github/workflows/android-ci.yml` builds and tests the candidate; on successful build, open Actions -> corresponding run -> Artifacts -> candidate-debug-apk. Release Gate intentionally blocks release while manual evidence is missing. No upload to store, signing keys, or release tags.

Host-only checks (Linux, Kotlin CLI, Python 3; Pillow/Tesseract for optional OCR fixture): `bash tools/host_test.sh`, `python3 tools/sqlite_test.py`, `python3 tools/ocr_host_test.py`, `python3 tools/verify.py`. Results are not Android build or device results.
