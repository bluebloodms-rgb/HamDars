# Default ProGuard rules for HamDars.
# Keep Room-generated implementations and Gson model fields (backup JSON export/import).
-keep class com.hamdars.app.data.** { *; }
-keepattributes *Annotation*
# MediaPipe tasks-genai references the compile-only AutoValue annotations
# (AudioModelOptions + 5); they are never needed at runtime — silence R8.
-dontwarn com.google.auto.value.**
# Release hygiene (§7): the app logs no AI/key content by construction (verified by
# the key-leak grep in TEST_REPORT), and this strips any android.util.Log call that
# ever slips in, so release builds cannot leak through logs.
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
}
