# Хүслийн самбар — Android

Native Android project for the Husliin Sambar app.

## Build
GitHub Actions builds a debug APK on each push to `main` or via **Actions → Build Android APK → Run workflow**.

## Current foundation
- Native Android launcher and mipmap icon (emerald + gold heart motif).
- Wish list add/remove.
- One-time exact alarm scheduling and full-screen alarm notification.
- Android 13+ notification permission and Android 12+ exact-alarm permission flow.

## Development notes
The original full HTML source and its 16 Mongolian lessons still need to be ported into the native screens. Alarm recurrence by selected weekdays, multiple independently managed alarms, image attachment/gallery, goal/action tracking, gratitude generation, and JSON backup/restore are not yet implemented in this initial native foundation. Full-screen alarm presentation also depends on Android/OEM notification and lock-screen settings; a powered-off phone cannot sound alarms.
