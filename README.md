# E-MCQ Android (Phase 1 starter)

This is the first Android Studio project for the E-MCQ hybrid app.

## Current implementation
- Native Android student sign-in using the existing `emcq-api` Edge Function.
- Encrypted local token storage.
- Native live-exam list and results list.
- Teacher panel hand-off placeholder; teacher management remains on the existing website.
- Existing Supabase project and database are reused; no schema or website changes are made.

## Important status
This is a starter implementation, not a finished exam app or installable APK yet. The Attend Exam action is intentionally a placeholder until the native exam screen (attempt start/resume, one-time answer locking, timer, submission and review) is implemented and tested against the live API. Registration and profile editing currently remain on the website.

## Build
Open this folder in Android Studio (Hedgehog or newer), allow Gradle sync, then choose **Build > Build Bundle(s) / APK(s) > Build APK(s)**. The debug APK is produced at `app/build/outputs/apk/debug/app-debug.apk`.

## Configuration
The Supabase URL and publishable key are currently configured in `MainActivity.kt`. The publishable key is intended for public clients; never place a Supabase secret/service-role key in an Android app.
