# LiteRT-LM is loaded through JNI and reflection-free Kotlin APIs.
-keep class com.google.ai.edge.litertlm.** { *; }
-dontwarn com.google.ai.edge.litertlm.**

# PDFBox uses reflection for font and resource loading.
-keep class com.tom_roush.pdfbox.** { *; }
-dontwarn com.tom_roush.pdfbox.**

# Keep Room generated implementations.
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }

# Bundled SQLite JNI bridge (FTS5-capable SQLite on every device).
-keep class androidx.sqlite.driver.bundled.** { *; }
-dontwarn androidx.sqlite.driver.bundled.**

# Tink / security-crypto annotation-only references.
-dontwarn javax.annotation.**
-dontwarn javax.annotation.concurrent.**

