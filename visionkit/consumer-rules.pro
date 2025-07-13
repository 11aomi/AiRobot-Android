# AI Vision Library ProGuard Rules

# Keep MediaPipe classes
-keep class com.google.mediapipe.** { *; }
-keep class com.google.mediapipe.tasks.** { *; }

# Keep our public API
-keep class com.airobot.aivision.core.** { *; }
-keep class com.airobot.aivision.detectors.** { *; }
-keep class com.airobot.aivision.viewmodel.** { *; }

# Keep Compose classes
-keep class androidx.compose.** { *; }

# Keep Parcelable implementations
-keep class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}

# Keep Kotlin coroutines
-keep class kotlinx.coroutines.** { *; } 