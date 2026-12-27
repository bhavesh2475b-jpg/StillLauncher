# Keep Kotlin serialization metadata and generated serializers
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.still.launcher.data.**$$serializer { *; }
-keepclassmembers class com.still.launcher.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.still.launcher.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keep class com.still.launcher.data.** { *; }

# Keep Android entry points and services instantiated by the OS
-keep class com.still.launcher.StillApplication { *; }
-keep class com.still.launcher.MainActivity { *; }
-keep class com.still.launcher.BlockedAppActivity { *; }
-keep class com.still.launcher.service.** { *; }
