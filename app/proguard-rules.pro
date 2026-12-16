# WebBrowser v102.0 — R8 / ProGuard optimization rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,JavascriptInterface

# Keep all app classes, activities, services, and JS bridges intact
-keep class hr.hudbrowser.app.** { *; }

# Keep every @JavascriptInterface method across all classes
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep AndroidX WebKit / Chromium boundary interfaces
-keep class org.chromium.** { *; }
-keep class androidx.webkit.** { *; }
-dontwarn org.chromium.**
-dontwarn androidx.webkit.**
-dontwarn android.hardware.biometrics.**
