# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# ===== Project Specific Rules =====

# Keep AIDL interfaces
-keep interface dev.starsend.demo.player.IPlayerService { *; }
-keep interface dev.starsend.demo.player.IPlayerCallback { *; }
-keep class dev.starsend.demo.player.IPlayerService$** { *; }
-keep class dev.starsend.demo.player.IPlayerCallback$** { *; }

# Keep Media3/ExoPlayer classes
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Keep performance monitoring classes
-keep class dev.starsend.demo.surfaceplayer.PerformanceMetrics { *; }
-keep class dev.starsend.demo.surfaceplayer.core.SystemMetricsCollector { *; }

# Keep data classes used for metrics
-keepclassmembers class dev.starsend.demo.surfaceplayer.** {
    public <fields>;
    public <methods>;
}
