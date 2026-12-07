# Rawi keeps everything on-device. Nothing is obfuscated away that the native
# speech recognizer (Vosk/JNA) needs, so this file is intentionally minimal.
-keep class org.vosk.** { *; }
-keep class com.sun.jna.** { *; }
-dontwarn org.vosk.**
-dontwarn com.sun.jna.**
