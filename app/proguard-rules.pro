# Room
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-dontwarn androidx.room.paging.**

# Media3
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Keep domain models / metadata guards safe
-keepclassmembers class com.localbeat.app.data.local.db.entity.** { *; }
-keepclassmembers class com.localbeat.app.domain.model.** { *; }

# Coroutines
-dontwarn java.lang.instrument.**
