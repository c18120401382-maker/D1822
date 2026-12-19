# D18 Audio Bridge (Diagnostic 0.1)

This is a diagnostic Android app for inspecting USB audio output capabilities.

## Build without Android Studio
Upload the contents of this project to the root of your GitHub repository. The workflow at `.github/workflows/build-apk.yml` builds a debug APK on every push to `main`.

After the workflow succeeds, open the Actions run and download the `D18-Audio-Bridge-debug` artifact. Extract `app-debug.apk` and install it on the Android device.

## Scope
The app enumerates USB audio outputs and queries supported mixer attributes on Android 14+. It does not take exclusive control of the DAC and cannot configure Apple Music's audio stream from another app.
