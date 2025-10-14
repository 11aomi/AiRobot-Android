# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# WebView JavaScript接口保护
-keepclassmembers class app.web.drjackycv.presentation.auth.AuthJSInterface {
   public *;
}

# 用户认证相关数据模型
-keep class app.web.drjackycv.presentation.auth.User { *; }
-keep class app.web.drjackycv.presentation.auth.AuthState { *; }
-keep class app.web.drjackycv.presentation.auth.AuthState$** { *; }

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Serializers
-keep,includedescriptorclasses class app.web.drjackycv.presentation.auth.**$$serializer { *; }
-keepclassmembers class app.web.drjackycv.presentation.auth.** {
    *** Companion;
}
-keepclasseswithmembers class app.web.drjackycv.presentation.auth.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile
