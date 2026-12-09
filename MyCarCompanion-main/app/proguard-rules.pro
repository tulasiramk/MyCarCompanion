# My Car Companion - R8 rules for release builds.
# ML Kit text recognition and the Car App Library ship their own consumer rules; these are extra safety nets.
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
-keep class androidx.car.app.** { *; }
-dontwarn androidx.car.app.**
# Brand logos are looked up by name at runtime (brand_<make>.png), so resource shrinking must keep them.
-keepclassmembers class **.R$drawable { public static final int brand_*; }
# Stack traces from the in-app crash dialog stay readable
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
