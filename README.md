
# Jarvis Advanced (Android starter)

This is a starter Android app using Kotlin + Jetpack Compose. It includes:
- Hindi voice input via Android speech recognition
- Gemini text responses
- Hindi text-to-speech output

## Build
Open this folder in Android Studio (Giraffe or newer), allow Gradle sync, then choose **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

The APK is normally created at `app/build/outputs/apk/debug/app-debug.apk`.

## API key safety
For this personal-use starter, the key is entered in the app at runtime and is not committed to source code. A key embedded in or used directly by a distributed APK can still be extracted. For public distribution, route Gemini requests through a secured backend and restrict/rotate the key.

## Current limitations
This starter does not yet implement background wake-word listening, arbitrary phone control, contacts/SMS access, or automatic app launching. Those require additional Android permissions, explicit user consent, and device-specific testing.
# advance-Jarvis-