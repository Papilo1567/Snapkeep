# ProGuard/R8 rules for SnapKeep Release Builds

# Keep all SnapKeep app package classes
-keep class com.snapkeep.app.** { *; }

# Keep WorkManager Workers
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends androidx.work.Worker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.snapkeep.app.ScreenshotDeletionWorker { *; }

# Keep BroadcastReceivers
-keep class * extends android.content.BroadcastReceiver {
    public <init>();
}
-keep class com.snapkeep.app.ScreenshotActionReceiver { *; }
-keep class com.snapkeep.app.ExactDeleteReceiver { *; }

# Keep Capacitor Plugins & Methods
-keep @com.getcapacitor.annotation.CapacitorPlugin class * { *; }
-keepclassmembers class * {
    @com.getcapacitor.PluginMethod public *;
}
