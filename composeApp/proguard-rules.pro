# ════════════════════════════════════════════════════════════════════════════
# TiK-Market — Anti-Reverse Engineering & Heavy Code Obfuscation Rules (R8)
# ════════════════════════════════════════════════════════════════════════════

# Optimization & Obfuscation Flags
-optimizationpasses 5
-allowaccessmodification
-repackageclasses 'a'

# Ignore JVM management warnings in Ktor
-dontwarn java.lang.management.**
-dontwarn io.ktor.**

# Strip Debug & Line Number Metadata (Decompilers won't show line numbers or original variable names)
-renamesourcefileattribute 'SourceFile'
-keepattributes SourceFile,LineNumberTable

# Obfuscate internal app logic, ViewModels, Helpers, and UI code
-keepclassmembers class * {
    @androidx.compose.runtime.Composable *;
}

# Preserve Kotlinx Serialization DTOs so JSON parsing works
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keepclassmembers class * {
    @kotlinx.serialization.Serializable *;
}
-keepclassmembers class * {
    *** Companion;
}
-keepclassmembers class * {
    @kotlinx.serialization.SerialName *;
}
-keep class kotlinx.serialization.** { *; }

# Preserve Android Components (Activity, Service, Receiver, Provider)
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Application
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.content.ContentProvider
-keep public class * extends android.view.View { *; }

# Keep FileProvider for PDF & Image exports
-keep class androidx.core.content.FileProvider { *; }

# Keep Ktor HTTP & WebSockets
-keep class io.ktor.** { *; }
