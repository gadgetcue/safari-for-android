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

# WireGuard calls into its native library by name
-keep class com.wireguard.** { *; }
-dontwarn com.wireguard.**

# Keep WebView JavaScript interfaces
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes JavascriptInterface

# Keep androidx.webkit and biometric
-keep class androidx.webkit.** { *; }
-dontwarn androidx.webkit.**
-keep class androidx.biometric.** { *; }


# Claude SDK (Describe Extension): it reads its model classes by reflection
-keep class com.anthropic.** { *; }
-keepattributes Signature,*Annotation*
-dontwarn com.anthropic.**
-dontwarn com.fasterxml.jackson.**
-dontwarn org.slf4j.**
-dontwarn java.beans.**
# Parts of the SDK's schema helpers that Android lacks; the app never calls them
-dontwarn com.google.auto.value.**
-dontwarn java.lang.reflect.AnnotatedType
-dontwarn java.lang.reflect.AnnotatedParameterizedType
-dontwarn com.github.victools.**
-dontwarn io.swagger.**
