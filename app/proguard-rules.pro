# NexoWeb Release R8 / ProGuard Rules
-keepattributes *Annotation*
-keepclassmembers class com.ilyapslabs.nexoweb.MainActivity$NexoBridge {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.ilyapslabs.nexoweb.engine.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn org.mozilla.geckoview.**
