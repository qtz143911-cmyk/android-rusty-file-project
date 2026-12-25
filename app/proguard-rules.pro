# R8 / ProGuard obfuscation & hardening rules for AS FILE EXPLORER (Ver 11.2)
# Obfuscates app Kotlin/Java code to deter casual decompilation & copy-pasting
# while preserving required reflection/JNI boundaries for JNA, UniFFI, and FFmpegKit.

# Repackage obfuscated classes into a flat package and remove source file names
-repackageclasses ''
-allowaccessmodification
-renamesourcefileattribute SourceFile
-keepattributes *Annotation*,Exceptions,Signature,InnerClasses,EnclosingMethod

# Keep Android entry point referenced by AndroidManifest.xml
-keep public class com.rustyfiles.android.MainActivity { *; }

# Keep JNA runtime used by UniFFI Kotlin bindings
-keep class com.sun.jna.** { *; }
-keepclassmembers class * extends com.sun.jna.Structure { *; }
-keepclassmembers class * extends com.sun.jna.PointerType { *; }
-dontwarn com.sun.jna.**
-dontwarn java.awt.**

# Keep UniFFI generated bindings & native library bridge
-keep class uniffi.rf_android_ffi.** { *; }

# Keep FFmpegKit native/JNI classes
-keep class com.arthenica.ffmpegkit.** { *; }
-dontwarn com.arthenica.ffmpegkit.**

# Strip verbose/debug logging from release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
