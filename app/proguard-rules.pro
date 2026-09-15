# Default ProGuard rules for HamDars.
# Keep Room-generated implementations and Gson model fields (backup JSON export/import).
-keep class com.hamdars.app.data.** { *; }
-keepattributes *Annotation*
