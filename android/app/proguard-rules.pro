# Keep API model classes: Gson reads their fields by reflection.
-keep class com.yojanasathi.app.data.** { *; }
-keepattributes Signature, *Annotation*
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
