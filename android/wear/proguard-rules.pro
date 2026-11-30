# Wear OS ProGuard rules
-keep class com.franvi.gymlog.wear.** { *; }
-keep class androidx.wear.** { *; }
-keep class com.google.horologist.** { *; }

# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao class *

# DataStore
-keep class androidx.datastore.** { *; }

# Coroutines
-keep class kotlinx.coroutines.** { *; }