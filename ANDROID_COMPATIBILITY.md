# MIZZX PRIME compatibility

- Minimum Android version: Android 9 (API 28).
- Compile SDK: Android 16 (API 36).
- Target SDK: API 35 to retain stable runtime behavior while supporting newer Android releases.
- Android 17 (API 37) devices can install and run the app through Android platform compatibility behavior; API 37-specific behavior must be validated before raising targetSdk.
- Build toolchain: Android Gradle Plugin 8.13.2, Gradle 8.13, JDK 17.

Overlay, notification, usage-access, and write-settings capabilities remain permission-gated. OEM background restrictions can still affect foreground services and overlay persistence.
