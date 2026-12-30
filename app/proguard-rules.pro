# Keep entry points and Android framework subclasses intact under R8.
-keep class org.unishiasy.vehiclelog.VehicleLedgerApplication { *; }
-keep class org.unishiasy.vehiclelog.MainActivity { *; }
-keep class org.unishiasy.vehiclelog.reminders.ReminderWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class org.unishiasy.vehiclelog.reminders.ReminderActionReceiver { *; }
-keep class org.unishiasy.vehiclelog.widget.FarmoonSummaryWidgetProvider { *; }

# Room generated implementations and migrations.
-keep class * extends androidx.room.RoomDatabase
-keep class org.unishiasy.vehiclelog.data.local.** { *; }
-dontwarn androidx.room.paging.**

# Keep backup codec, rescue codec, and snapshot data classes intact.
-keep class org.unishiasy.vehiclelog.data.backup.** { *; }

# Keep kotlinx.serialization runtime and generated serializers if used.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Strip verbose/debug/info/warn Android Log calls from release builds.
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
}
