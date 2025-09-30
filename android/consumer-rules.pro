# JNA core classes
-keep class com.sun.jna.** { *; }
-dontwarn com.sun.jna.**

# Anything extending/using JNA
-keep class ** extends com.sun.jna.* { *; }
-keep class ** implements com.sun.jna.* { *; }

# Prevent stripping of referenced fields/methods
-keepclassmembers class com.sun.jna.** { *; }
