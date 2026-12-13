# DualTone ProGuard / R8 Keep Rules

# Keep DualTone application classes, methods, and fields
-keep class com.example.dualtone.** { *; }
-keepclassmembers class com.example.dualtone.** { *; }

# Keep Compose runtime, foundation, material3, and UI internals
-keep class androidx.compose.** { *; }
-keepclassmembers class androidx.compose.** { *; }

# Keep Activity, Lifecycle, and Core classes
-keep class androidx.activity.** { *; }
-keepclassmembers class androidx.activity.** { *; }
-keep class androidx.lifecycle.** { *; }
-keepclassmembers class androidx.lifecycle.** { *; }
-keep class androidx.core.** { *; }
-keepclassmembers class androidx.core.** { *; }

# Keep AndroidManifest components
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.telecom.CallScreeningService

# Keep Kotlin reflect and coroutine intrinsics
-keep class kotlin.reflect.** { *; }
-keep class kotlinx.coroutines.** { *; }

# Preserve Compose compiler attributes and metadata
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod, SourceFile, LineNumberTable
-dontwarn androidx.compose.**
