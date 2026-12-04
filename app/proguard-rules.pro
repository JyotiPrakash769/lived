# Keep serializable model classes (kotlinx.serialization ships its own rules; this is belt-and-braces).
-keep,includedescriptorclasses class app.lived.data.**$$serializer { *; }
-keepclassmembers class app.lived.data.** { *** Companion; }
-keepclasseswithmembers class app.lived.data.** { kotlinx.serialization.KSerializer serializer(...); }
