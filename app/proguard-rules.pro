# Default ProGuard rules for HamDars.
# Keep Room-generated implementations and Gson model fields.
-keep class com.hamdars.app.data.** { *; }
# Keep the ipwho.is JSON model so Gson reflection survives minification (release).
-keep class com.hamdars.app.ui.ip.IpWhoResponse** { *; }
-keepattributes *Annotation*
