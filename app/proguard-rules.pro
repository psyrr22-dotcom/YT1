# Keep MainActivity and JS bridge intact
-keep class com.smarttv.youtubetvpro.MainActivity { *; }
-keep class com.smarttv.youtubetvpro.MainActivity$JsBridge { *; }
-keepattributes JavascriptInterface

# WebView
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
