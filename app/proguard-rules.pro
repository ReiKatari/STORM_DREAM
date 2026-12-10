-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keepclassmembers enum * { *; }

# Keep JNI bridge and native DTOs intact
-keep class ru.stormgames.dream.NativeCore { *; }
-keep class ru.stormgames.dream.RomInfo { *; }
-keep class ru.stormgames.dream.** { *; }

# Keep app models, preferences, RetroAchievements, and Dual-Mirror Updater DTOs
-keep class com.stormdream.emulator.model.** { *; }
-keep class com.stormdream.emulator.data.** { *; }
-keep class com.stormdream.emulator.update.** { *; }
-keep class com.stormdream.emulator.vulkandriver.** { *; }
-keep class com.stormdream.emulator.sgw.** { *; }

# Keep Parcelables & standard JSON/Coil integrations
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}
-keep class org.json.** { *; }
-keep class coil.** { *; }
-keep class * implements coil.fetch.Fetcher { *; }
-keep class * implements coil.fetch.Fetcher$Factory { *; }
