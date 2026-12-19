# Preserve line numbers and file names for crash stack trace deobfuscation with mapping.txt
-keepattributes SourceFile,LineNumberTable

# Room / WorkManager internal database instantiated via Class.getDeclaredConstructor()
# work-runtime 2.10.x bundles older room-runtime rules that omit <init>() under AGP 9 R8 full mode
-keep class * extends androidx.room.RoomDatabase {
    public <init>();
}
-keep class androidx.work.impl.WorkDatabase_Impl {
    public <init>();
}

# Keep App Startup initializers instantiated via reflection
-keep class * extends androidx.startup.Initializer {
    public <init>();
}

# Keep WorkManager CoroutineWorker / ListenableWorker and InputMerger subclasses and constructors
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends androidx.work.InputMerger {
    public <init>();
}

# Keep reflection-instantiated Lifecycle ViewModel / AndroidViewModel constructors
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    <init>(android.app.Application, ...);
}

# Keep Credential Manager Play Services provider constructor invoked via reflection
-keep class androidx.credentials.playservices.CredentialProviderPlayServicesImpl {
    public <init>(android.content.Context);
}

# Keep ML Kit / Firebase ComponentRegistrar implementations instantiated via reflection
# (CommonComponentRegistrar, VisionCommonRegistrar, TextRegistrar lose <init>() under AGP 9 R8 full mode)
-keep class * implements com.google.firebase.components.ComponentRegistrar {
    public <init>();
    public java.util.List getComponents();
}
-keep class com.google.mlkit.common.internal.MlKitInitProvider {
    public <init>();
}
-keep class com.google.mlkit.common.internal.MlKitComponentDiscoveryService {
    public <init>();
}
-keep class com.google.android.datatransport.runtime.backends.BackendFactory
-keep class * implements com.google.android.datatransport.runtime.backends.BackendFactory {
    public <init>();
}

# Keep Google Play Services Dynamite descriptors and KeepName annotations
-keep class com.google.android.gms.dynamite.descriptors.** { *; }
-keep @com.google.android.gms.common.annotation.KeepName class * {
    <init>(...);
}
-keep @com.google.android.gms.common.util.DynamiteApi public class * {
    public <init>();
    public <methods>;
}

# Keep AppWidgetProvider receivers declared in AndroidManifest.xml
-keep class com.example.widget.** extends android.appwidget.AppWidgetProvider {
    public <init>();
}

# Keep FileProvider used for sharing downloaded update APKs to the system installer
-keep class androidx.core.content.FileProvider {
    public <init>();
}

# OkHttp optional JVM TLS providers (unused on Android runtime)
-dontwarn org.bouncycastle.jsse.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
