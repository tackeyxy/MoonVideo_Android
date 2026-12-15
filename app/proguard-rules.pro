# Kotlin Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.moontv.app.**$$serializer { *; }
-keepclassmembers class com.moontv.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.moontv.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.moontv.app.data.** { *; }

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**

# Media3
-dontwarn androidx.media3.**
-keep class androidx.media3.** { *; }
