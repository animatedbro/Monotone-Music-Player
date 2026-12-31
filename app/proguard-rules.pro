-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable
-keepclassmembers class * {
    @androidx.room.* <fields>;
    @androidx.room.* <methods>;
}
-keep class com.nothing.music.data.db.** { *; }
-keep class com.nothing.music.data.lyrics.** { *; }
-keep class com.nothing.music.data.artwork.** { *; }
-keep class com.nothing.music.data.backup.** { *; }
-keep class com.nothing.music.data.update.** { *; }
-keep class com.nothing.music.data.prefs.** { *; }
-keep class com.nothing.music.widget.** { *; }
-keep class com.google.gson.** { *; }
-keepattributes *Annotation*
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-dontwarn retrofit2.**
-keep class retrofit2.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.jaudiotagger.**
-keep class org.jaudiotagger.** { *; }
-dontwarn javax.imageio.**
-dontwarn java.awt.**
-dontwarn androidx.media3.**
-keep class com.kyant.taglib.** { *; }
-dontwarn com.kyant.taglib.**
