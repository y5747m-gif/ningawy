# ---- Kotlin / Coroutines ----
-keepclassmembers class kotlinx.coroutines.** { volatile <fields>; }
-dontwarn kotlinx.coroutines.**

# ---- TensorFlow Lite ----
-keep class org.tensorflow.lite.** { *; }
-dontwarn org.tensorflow.lite.**
-keep class com.faresblur.app.ai.** { *; }

# ---- Room ----
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep @androidx.room.Entity class * { *; }
-dontwarn androidx.room.paging.**

# ---- Kotlinx serialization models (settings / stats export) ----
-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class com.faresblur.app.**$$serializer { *; }
-keepclassmembers class com.faresblur.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.faresblur.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# ---- Android components referenced from the manifest only ----
-keep class com.faresblur.app.services.** { *; }
