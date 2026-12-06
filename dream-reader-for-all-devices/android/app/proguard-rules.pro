# PageLoft (ReadMaster Engine) R8 / ProGuard Rules

# Preserve Room entities, DAOs, Database, and migrations
-keep class com.readmaster.app.data.model.** { *; }
-keep class com.readmaster.app.data.db.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }

# Preserve engine models and custom views
-keep class com.readmaster.app.engine.** { *; }
-keep class com.readmaster.app.data.dictionary.** { *; }
-keep class com.readmaster.app.data.translation.** { *; }
-keep class com.readmaster.app.data.storage.** { *; }

# KotlinX Serialization & Coroutines
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *; }

# Google ML Kit Text Recognition & Ink
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.slf4j.**
