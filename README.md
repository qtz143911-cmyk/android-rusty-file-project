# `rustyfiles-android`

Minimal Jetpack Compose Android project scaffold for RustyFiles with:
- **`MANAGE_EXTERNAL_STORAGE`** support (Android 11+ / API 30+) via `StoragePermissionHelper`
- **Scoped Storage / Legacy fallback** (`READ_EXTERNAL_STORAGE` / `WRITE_EXTERNAL_STORAGE`, `requestLegacyExternalStorage="true"`)
- **Rust Core Bridge contract** (`RustCoreBridge.kt`) ready to plug in UniFFI bindings from `../rustyfiles/android-core/crates/rf-android-ffi`

## Wiring the Rust UniFFI Bridge
1. Build `librf_android_ffi.so`:
   ```sh
   cargo build --release --manifest-path ../rustyfiles/android-core/Cargo.toml -p rf-android-ffi
   ```
2. Copy `librf_android_ffi.so` to `app/src/main/jniLibs/arm64-v8a/`.
3. Generate Kotlin bindings via `uniffi-bindgen` and place them under `app/src/main/java/`.
4. Uncomment `implementation("net.java.dev.jna:jna:5.17.0@aar")` in `app/build.gradle.kts`.
5. Swap `LocalFallbackBridge` in `MainActivity.kt` with a `UniFfiRustBridge` calling `Folder.open(...)`.
