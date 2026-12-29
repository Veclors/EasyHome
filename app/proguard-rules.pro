# Easy Home aggressive R8 release optimization rules
-repackageclasses ''
-allowaccessmodification

# Strip verbose debug logging calls in release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
