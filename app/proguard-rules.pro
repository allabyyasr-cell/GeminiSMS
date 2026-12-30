-optimizationpasses 5
-allowaccessmodification
-repackageclasses 'o'
-overloadaggressively

-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
}

-keep class com.saeed.simplesms.receiver.** { *; }
-keep class com.saeed.simplesms.service.** { *; }
-keep class com.saeed.simplesms.security.NativeGuard {
    private native boolean verifyIntegrity(java.lang.String);
}
