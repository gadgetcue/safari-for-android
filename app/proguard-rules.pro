# Keep kotlinx.serialization serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.ios.safari.data.**$$serializer { *; }
-keepclassmembers class com.ios.safari.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.ios.safari.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep WebView JavaScript interfaces
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes JavascriptInterface

# Keep androidx.webkit and biometric
-keep class androidx.webkit.** { *; }
-dontwarn androidx.webkit.**
-keep class androidx.biometric.** { *; }

# Liquid glass (native blur bridge)
-keep class com.example.liquidglass.** { *; }
-keep class com.example.blur.** { *; }
-dontwarn android.graphics.RuntimeColorFilter
-dontwarn android.graphics.RuntimeXfermode
