# Gasolum — R8 rules
# Ktor/CIO use ServiceLoader for engines and plugins.
-keep class io.ktor.client.engine.cio.** { *; }
-keepclassmembers class * implements io.ktor.client.HttpClientEngineContainer { <init>(...); }

# MapLibre
-keep class org.maplibre.android.** { *; }
-dontwarn org.maplibre.**

# Room generates implementations at compile time (KSP)
-keep class * extends androidx.room.RoomDatabase
