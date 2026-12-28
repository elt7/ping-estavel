# Keep app entry points used by the framework.
-keep class com.elt7.pingestavel.MainActivity { *; }
-keep class com.elt7.pingestavel.service.PingKeepAliveService { *; }
-keep class com.elt7.pingestavel.tile.PingTileService { *; }
-keep class com.elt7.pingestavel.ui.SparklineView { *; }

# ViewBinding
-keep class com.elt7.pingestavel.databinding.** { *; }

# Keep notification / tile action receivers implied by manifest components.
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
