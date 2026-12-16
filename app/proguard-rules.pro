-dontwarn kotlin.reflect.**

-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
}
-keepattributes !SourceFile,!LineNumberTable