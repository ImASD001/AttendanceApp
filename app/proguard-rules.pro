# Keep Kotlinx Serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.attendance.worklog.data.**$$serializer { *; }
-keepclassmembers class com.attendance.worklog.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.attendance.worklog.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
