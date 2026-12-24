# Native Libraries (`arm64-v8a`)

Place the compiled Rust UniFFI library here:

- `librf_android_ffi.so`

Expected Kotlin loading name: `rf_android_ffi` (`System.loadLibrary("rf_android_ffi")` in `RustCoreBridge.kt` and `uniffi/rf_android_ffi/rf_android_ffi.kt`).

When built via GitHub Actions with `rust/rf-android-ffi/Cargo.toml`, the workflow automatically compiles `librf_android_ffi.so` with `cargo-ndk` for `arm64-v8a` and copies it into this directory before `./gradlew assembleDebug`.
