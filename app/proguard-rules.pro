# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.kts.

# Keep ARCore classes
-keep class com.google.ar.** { *; }
-dontwarn com.google.ar.**

# Keep Kotlin classes
-keep class kotlin.** { *; }
-dontwarn kotlin.**

# General ProGuard rules
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
