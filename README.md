# RustyFiles — Android port workspace

The Android application is in `android/`. The complete original RustyFiles source (`upstream/` in the supplied zip, ~7,800 files / 87 MB including binaries) is not vendored in this repository because it exceeds the upload route's limits and is not needed to build the APK; see [UPSTREAM.md](UPSTREAM.md). and is built as a native APK with Jetpack Compose.

See [README-ANDROID.md](README-ANDROID.md) for Android build instructions, implemented functionality and porting status.

**Important:** Android's app is a substantial native port of file-management workflows, not yet a binary-compatible build of the Windows GPUI application. Desktop-only components are preserved upstream but require platform-specific adaptation before they can run on Android.
