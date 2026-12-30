# Keep kotlinx.serialization serializers
-keepattributes *Annotation*, InnerClasses, Signature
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

# Glasmio's icon pack (Apple's SF Symbols) is left out; only screens the app never shows ask for it
-dontwarn io.github.neoruaa.glasmio.icons.**

# The media downloader maps yt-dlp's answers by reflection
-keep class com.yausername.** { *; }
-keep class org.apache.commons.compress.archivers.zip.** { *; }
-dontwarn com.fasterxml.jackson.**
-dontwarn org.apache.commons.compress.**
