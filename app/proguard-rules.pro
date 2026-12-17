# DayGrid release R8/ProGuard rules.
# Conservative: prefer keeping reachable code over aggressive shrinking,
# because serialization/Room rely on generated implementations.

# Room — database implementation + entities are accessed reflectively by
# Room's generated code paths.
-keep class com.daygrid.app.data.** { *; }

# Kotlin Coroutines
-keep class kotlinx.coroutines.** { *; }

# DataStore
-keep class androidx.datastore.** { *; }

# kotlinx.serialization (backup format). Generated serializers are reached
# via explicit .serializer() calls in code, but keep the standard rules so
# enum serializers and companion lookups survive shrinking/obfuscation.
-if @kotlinx.serialization.Serializable class * {
    public static kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class <1> {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.daygrid.app.data.** {
    *** Companion;
}
-keepclassmembers class com.daygrid.app.data.** {
    public static ** INSTANCE;
}
-dontnote kotlinx.serialization.**

# Keep attributes useful for Room/schema tooling at runtime.
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations
