# Rawi release rules.
#
# The speech recognizer (Vosk) calls into libvosk through JNA, which resolves
# everything reflectively - so both sides of that bridge must survive R8.

-keep class org.vosk.** { *; }
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
-keepclassmembers class * extends com.sun.jna.** { public *; }

-dontwarn org.vosk.**
-dontwarn com.sun.jna.**
-dontwarn java.awt.**

# ML Kit ships its own consumer rules; Room/Compose/WorkManager do too.
