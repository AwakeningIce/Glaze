# Glaze ProGuard / R8 规则

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.snuff.glaze.**$$serializer { *; }
-keepclassmembers class com.snuff.glaze.** {
    *** Companion;
}
-keepclasseswithmembers class com.snuff.glaze.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# AndroidX / Compose / SoftGlass / NexioUI 反射保留
-keepclassmembers class * extends android.view.View {
    *** set*(***);
    *** get*();
}
-dontwarn com.haooz.**
-dontwarn org.jetbrains.kotlin.**
