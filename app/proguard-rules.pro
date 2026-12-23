# Munin ProGuard rules
-keepattributes *Annotation*
-keepattributes SourceFile,LineNumberTable

# Keep Compose
-keep class androidx.compose.** { *; }
-dontwarn androidx.compose.**

-keep class dev.projectcro.munin.MainActivity { *; }
