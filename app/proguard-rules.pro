# WebBrowser v103.5 — R8 / ProGuard optimization rules
-optimizationpasses 3
-allowaccessmodification
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,JavascriptInterface

# Keep Android entry points (Activities, Services, BroadcastReceivers)
-keep public class hr.hudbrowser.app.MainActivity
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver

# Keep every @JavascriptInterface bridge method intact for WebView
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class hr.hudbrowser.app.MainActivity$HudJsBridge {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep AndroidX WebKit / Chromium boundary interfaces
-keep class org.chromium.** { *; }
-keep class androidx.webkit.** { *; }
-dontwarn org.chromium.**
-dontwarn androidx.webkit.**
-dontwarn android.hardware.biometrics.**
