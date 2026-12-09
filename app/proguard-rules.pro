# kotlinx.serialization (FullText / Block stored as JSON in Room, sources.json)
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions
-keepclassmembers @kotlinx.serialization.Serializable class com.haberfinans.core.** {
    *** Companion;
    *** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.haberfinans.core.**$$serializer { *; }
-keepclassmembers class com.haberfinans.core.** { *** Companion; }

# WorkManager / Room create database classes by reflection
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class androidx.work.impl.WorkDatabase_Impl { <init>(); }

# Retrofit interface used with suspend functions
-keep,allowobfuscation,allowshrinking interface com.haberfinans.app.data.HttpApi
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation

# Readability4J / jsoup optional deps
-dontwarn org.slf4j.**
-dontwarn org.jspecify.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn com.google.re2j.**
