# Room
-keep class * extends androidx.room.RoomDatabase
-keepclassmembers class com.example.voiceassistant.db.** { *; }
-dontwarn androidx.room.paging.**

# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses, RuntimeVisibleAnnotations
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep class com.example.voiceassistant.ChatTurn { *; }
-keepclasseswithmembers class com.example.voiceassistant.ChatTurn { kotlinx.serialization.KSerializer serializer(...); }

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Porcupine
-keep class ai.picovoice.** { *; }
-dontwarn ai.picovoice.**
