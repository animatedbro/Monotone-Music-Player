-keepattributes *Annotation*
-keepclassmembers class * {
    @androidx.room.* <fields>;
    @androidx.room.* <methods>;
}
-keep class com.nothing.music.data.lyrics.** { *; }
-keep class com.nothing.music.data.backup.** { *; }
-dontwarn org.jaudiotagger.**
-keep class org.jaudiotagger.** { *; }
-dontwarn javax.imageio.**
-dontwarn java.awt.**
