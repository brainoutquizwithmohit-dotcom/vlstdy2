# Build vlstdy

1. Open this folder in Android Studio (Hedgehog or newer) and let Gradle sync.
2. Run on a real Android 8+ phone.

## Command-line builds (Gradle wrapper)
`gradle-wrapper.jar` and `gradlew` are not included. Create them once, with Gradle 8.7+ installed:

    gradle wrapper --gradle-version 8.7

After that `./gradlew assembleDebug` works. Output: app/build/outputs/apk/debug/app-debug.apk

## Get an APK without installing anything (GitHub Actions)
1. Create a new GitHub repository and upload everything inside this folder (including the hidden `.github` folder) to its root.
2. Open the repo's Actions tab, pick "Build APK", and run it (it also runs on every push).
3. When it finishes, download `vlstdy-debug-apk` from the run page, unzip it, and install `app-debug.apk` on your phone (allow "Install unknown apps").
