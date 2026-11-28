# Rules for the release (R8 full mode) build of Aster Agent.
# Keep this file focused: dependencies already ship consumer rules; these cover
# reflection, serialization, and app entry points that R8 cannot see.

# Preserve annotations and metadata read at runtime by serializers and Room.
-keepattributes *Annotation*,AnnotationDefault,InnerClasses,EnclosingMethod,Signature,Exceptions
-keepattributes SourceFile,LineNumberTable

# ---------------------------------------------------------------------------
# kotlinx.serialization
# ---------------------------------------------------------------------------
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# The chat adapter's wire models live in com.example.agent.adapter.llm.http.
# Serializer lookups are reflective, so keep the generated serializers and the
# companion accessors that expose them.
-keep @kotlinx.serialization.Serializable class com.example.agent.** { *; }
-keep,includedescriptorclasses class com.example.agent.**$$serializer { *; }
-keepclassmembers class com.example.agent.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.agent.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# ---------------------------------------------------------------------------
# OkHttp / Okio / SSE
# ---------------------------------------------------------------------------
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
-keepclassmembers class okhttp3.internal.platform.** {
    *;
}

# ---------------------------------------------------------------------------
# Room
# ---------------------------------------------------------------------------
# Room resolves <Database>_Impl by name and instantiates it reflectively.
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keepclassmembers class * {
    @androidx.room.* <methods>;
}
-dontwarn androidx.room.paging.**

# ---------------------------------------------------------------------------
# Kotlin coroutines
# ---------------------------------------------------------------------------
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}
-dontwarn kotlinx.coroutines.**

# ---------------------------------------------------------------------------
# App entry points
# ---------------------------------------------------------------------------
-keep class com.example.agent.app.MainActivity { *; }
