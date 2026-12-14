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

# Play Console's edge-to-edge check scans the release DEX for the
# androidx.activity.EdgeToEdge.enable call site. R8 full mode otherwise inlines and renames it
# (and its parameter types), which makes Play report "Edge-to-edge may not display for all users"
# even though MainActivity and QuickOverlayActivity call enableEdgeToEdge().
# Keep the entry point and its signature types unrenamed so the static scan can find them.
# The sibling "deprecated APIs for edge-to-edge" warning comes from androidx.activity's
# EdgeToEdgeApi* fallbacks (setStatusBarColor / setNavigationBarColor /
# LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES) and cannot be removed while using the
# AndroidX API Play asks for; our own theme uses transparent system bars (see themes.xml).
-keep class androidx.activity.EdgeToEdge {
    public static void enable*(...);
}
-keepnames class androidx.activity.ComponentActivity
-keepnames class androidx.activity.SystemBarStyle

# Shizuku instantiates this UserService by class name in a separate process and binds it
# through AIDL. Keep the class, its constructors and all referenced AIDL members.
-keep class io.github.host4ideas.localwarmedge.core.ShizukuShellService { *; }
-keep class io.github.host4ideas.localwarmedge.core.IShizukuShellService$Stub { *; }
-keep class io.github.host4ideas.localwarmedge.core.IShizukuShellService$Stub$Proxy { *; }
-keep interface io.github.host4ideas.localwarmedge.core.IShizukuShellService { *; }

