package com.smarttv.youtubetvpro;

import android.app.Activity;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.RelativeLayout;
import android.widget.TextView;

import java.io.ByteArrayInputStream;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class MainActivity extends Activity {

    private static final String TAG = "YoutubeTVPro";
    private static final String YOUTUBE_TV_URL = "https://www.youtube.com/tv";

    private WebView webView;
    private ProgressBar progressBar;
    private RelativeLayout loadingLayout;
    private Handler handler = new Handler();

    // ─── AD BLOCK: Blocked domains ───────────────────────────────────────────
    private static final Set<String> BLOCKED_DOMAINS = new HashSet<>(Arrays.asList(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "google-analytics.com",
        "googletagmanager.com",
        "googletagservices.com",
        "adservice.google.com",
        "adservice.google.co",
        "ads.youtube.com",
        "pagead2.googlesyndication.com",
        "static.doubleclick.net",
        "ad.doubleclick.net",
        "securepubads.g.doubleclick.net",
        "pubads.g.doubleclick.net",
        "adx.g.doubleclick.net",
        "stats.g.doubleclick.net",
        "cm.g.doubleclick.net",
        "tpc.googlesyndication.com",
        "fundingchoicesmessages.google.com",
        "imasdk.googleapis.com",
        "yt3.ggpht.com",
        "ade.googlesyndication.com"
    ));

    // ─── AD BLOCK: Blocked URL patterns ──────────────────────────────────────
    private static final String[] BLOCKED_PATTERNS = {
        "/pagead/",
        "/ads/",
        "ad_type=",
        "adformat=",
        "/ptracking",
        "/api/stats/ads",
        "get_video_info",
        "/videogoodput",
        "log_event",
        "youtubei/v1/log_event",
        "s.youtube.com/api/stats",
        "/api/stats/watchtime",
        "www.youtube.com/api/stats",
        "yt-ad-",
        "youtube.com/pagead",
        "/generate_204",
        "manifest.googlevideo.com/api/manifest/ads"
    };

    // ─── Smart TV User-Agent ──────────────────────────────────────────────────
    private static final String TV_USER_AGENT =
        "Mozilla/5.0 (SMART-TV; Linux; Tizen 5.0) " +
        "AppleWebKit/537.36 (KHTML, like Gecko) " +
        "SamsungBrowser/2.1 Chrome/56.0.2924.0 TV Safari/537.36";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Keep screen on
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        // Full screen immersive
        setFullScreen();

        setContentView(buildLayout());
        setupWebView();

        if (isNetworkAvailable()) {
            loadYoutube();
        } else {
            showNoNetwork();
        }
    }

    // ─── Layout ───────────────────────────────────────────────────────────────

    private View buildLayout() {
        RelativeLayout root = new RelativeLayout(this);
        root.setBackgroundColor(0xFF0F0F0F);
        root.setLayoutParams(new RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.MATCH_PARENT,
            RelativeLayout.LayoutParams.MATCH_PARENT));

        // WebView
        webView = new WebView(this);
        RelativeLayout.LayoutParams wvParams = new RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.MATCH_PARENT,
            RelativeLayout.LayoutParams.MATCH_PARENT);
        root.addView(webView, wvParams);

        // Loading overlay
        loadingLayout = new RelativeLayout(this);
        loadingLayout.setBackgroundColor(0xFF0F0F0F);
        RelativeLayout.LayoutParams llParams = new RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.MATCH_PARENT,
            RelativeLayout.LayoutParams.MATCH_PARENT);
        root.addView(loadingLayout, llParams);

        progressBar = new ProgressBar(this);
        progressBar.setIndeterminate(true);
        RelativeLayout.LayoutParams pbParams = new RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.WRAP_CONTENT,
            RelativeLayout.LayoutParams.WRAP_CONTENT);
        pbParams.addRule(RelativeLayout.CENTER_IN_PARENT);
        loadingLayout.addView(progressBar, pbParams);

        return root;
    }

    // ─── WebView Setup ────────────────────────────────────────────────────────

    private void setupWebView() {
        WebSettings settings = webView.getSettings();

        // Core settings
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setAllowFileAccess(false);
        settings.setGeolocationEnabled(false);
        settings.setAllowContentAccess(false);
        settings.setSaveFormData(false);
        settings.setSavePassword(false);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);

        // TV User-Agent so YouTube loads the TV interface
        settings.setUserAgentString(TV_USER_AGENT);

        // Hardware acceleration
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        webView.setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);
        webView.setHorizontalScrollBarEnabled(false);
        webView.setVerticalScrollBarEnabled(false);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);

        // Cookies
        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(webView, true);

        // Add JS bridge
        webView.addJavascriptInterface(new JsBridge(), "AndroidTV");

        // WebViewClient — ad blocking + page events
        webView.setWebViewClient(new WebViewClient() {

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                String host = request.getUrl().getHost();

                if (isAdRequest(url, host)) {
                    Log.d(TAG, "BLOCKED: " + url);
                    return emptyResponse();
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                hideLoading();
                injectAdBlockCSS();
                injectAdBlockJS();
                injectTVNavigationFix();
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                // Keep everything inside the WebView
                if (url.startsWith("https://www.youtube.com") ||
                    url.startsWith("https://youtube.com") ||
                    url.startsWith("https://accounts.google.com")) {
                    return false;
                }
                return true; // Block external URLs
            }

            @Override
            public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                super.onReceivedError(view, errorCode, description, failingUrl);
                Log.e(TAG, "WebView error: " + description + " on " + failingUrl);
            }
        });

        // WebChromeClient — fullscreen video support
        webView.setWebChromeClient(new WebChromeClient() {
            private View customView;
            private CustomViewCallback customViewCallback;

            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                customView = view;
                customViewCallback = callback;
                FrameLayout decorView = (FrameLayout) getWindow().getDecorView();
                decorView.addView(customView, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT));
                webView.setVisibility(View.GONE);
                setFullScreen();
            }

            @Override
            public void onHideCustomView() {
                if (customView != null) {
                    FrameLayout decorView = (FrameLayout) getWindow().getDecorView();
                    decorView.removeView(customView);
                    customView = null;
                    webView.setVisibility(View.VISIBLE);
                }
                if (customViewCallback != null) {
                    customViewCallback.onCustomViewHidden();
                }
                setFullScreen();
            }

            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (newProgress == 100) {
                    hideLoading();
                }
            }
        });
    }

    // ─── Ad Blocking Logic ────────────────────────────────────────────────────

    private boolean isAdRequest(String url, String host) {
        if (host != null) {
            for (String domain : BLOCKED_DOMAINS) {
                if (host.endsWith(domain) || host.equals(domain)) {
                    return true;
                }
            }
        }
        for (String pattern : BLOCKED_PATTERNS) {
            if (url.contains(pattern)) {
                return true;
            }
        }
        return false;
    }

    private WebResourceResponse emptyResponse() {
        return new WebResourceResponse(
            "text/plain", "utf-8",
            new ByteArrayInputStream(new byte[0])
        );
    }

    // ─── Injected Scripts ─────────────────────────────────────────────────────

    private void injectAdBlockCSS() {
        String css =
            ".ad-showing .video-ads { display:none!important; }" +
            ".ytp-ad-module { display:none!important; }" +
            ".ytp-ad-overlay-container { display:none!important; }" +
            ".ytp-ad-image-overlay { display:none!important; }" +
            ".ytp-ad-text-overlay { display:none!important; }" +
            ".ytp-ad-skip-button-container { display:none!important; }" +
            ".ytp-ad-progress { display:none!important; }" +
            ".ytp-ad-progress-list { display:none!important; }" +
            ".ytp-ad-action-interactives { display:none!important; }" +
            ".ytp-ad-persistent-progress-bar-container { display:none!important; }" +
            "#player-ads { display:none!important; }" +
            "#masthead-ad { display:none!important; }" +
            ".ytd-display-ad-renderer { display:none!important; }" +
            ".ytd-promoted-sparkles-web-renderer { display:none!important; }" +
            "ytd-promoted-video-renderer { display:none!important; }" +
            "ytd-compact-promoted-video-renderer { display:none!important; }" +
            ".ytd-ad-slot-renderer { display:none!important; }" +
            "tp-yt-paper-dialog:has([id='mealbar-promo-renderer']) { display:none!important; }";

        String js = "javascript:(function(){" +
            "var s=document.createElement('style');" +
            "s.type='text/css';" +
            "s.appendChild(document.createTextNode('" + css + "'));" +
            "document.head.appendChild(s);" +
            "})();";
        webView.evaluateJavascript(js, null);
    }

    private void injectAdBlockJS() {
        String js = "javascript:(function(){" +

            // Skip ad button auto-clicker
            "function skipAds(){" +
            "  try{" +
            "    var skipBtns=document.querySelectorAll('.ytp-ad-skip-button,.ytp-skip-ad-button,.ytp-ad-skip-button-modern');" +
            "    skipBtns.forEach(function(b){b.click();});" +

            // Fast-forward through ads
            "    var video=document.querySelector('video');" +
            "    if(video&&document.querySelector('.ad-showing')){" +
            "      video.muted=true;" +
            "      video.playbackRate=16;" +
            "      if(video.duration&&!isNaN(video.duration)){" +
            "        video.currentTime=video.duration;" +
            "      }" +
            "    } else if(video){" +
            "      video.playbackRate=1;" +
            "    }" +

            // Remove overlay ads
            "    var overlays=document.querySelectorAll('.ytp-ad-overlay-container,.ytp-ad-image-overlay');" +
            "    overlays.forEach(function(o){o.remove();});" +
            "  }catch(e){}" +
            "}" +

            // Block XMLHttpRequest to ad endpoints
            "var origOpen=XMLHttpRequest.prototype.open;" +
            "XMLHttpRequest.prototype.open=function(method,url){" +
            "  var blocked=['doubleclick.net','googlesyndication.com','adservice','imasdk','pagead','/ads/','/ptracking','log_event'];" +
            "  for(var i=0;i<blocked.length;i++){" +
            "    if(url&&url.indexOf(blocked[i])>-1){" +
            "      this._blocked=true;" +
            "      return;" +
            "    }" +
            "  }" +
            "  return origOpen.apply(this,arguments);" +
            "};" +
            "var origSend=XMLHttpRequest.prototype.send;" +
            "XMLHttpRequest.prototype.send=function(){" +
            "  if(this._blocked)return;" +
            "  return origSend.apply(this,arguments);" +
            "};" +

            // Block fetch to ad endpoints
            "var origFetch=window.fetch;" +
            "window.fetch=function(url,opts){" +
            "  var blocked=['doubleclick.net','googlesyndication.com','adservice','imasdk','pagead','/ads/','/ptracking','log_event'];" +
            "  var u=typeof url==='string'?url:(url&&url.url?url.url:'');" +
            "  for(var i=0;i<blocked.length;i++){" +
            "    if(u.indexOf(blocked[i])>-1){" +
            "      return Promise.resolve(new Response('',{status:200}));" +
            "    }" +
            "  }" +
            "  return origFetch.apply(this,arguments);" +
            "};" +

            // Run ad skipper repeatedly
            "setInterval(skipAds,300);" +

            // MutationObserver to catch dynamically injected ads
            "var observer=new MutationObserver(function(mutations){" +
            "  skipAds();" +
            "  var adEls=document.querySelectorAll('[id*=\"ad-\"],[class*=\"ad-showing\"],[class*=\"ytp-ad\"]');" +
            "  adEls.forEach(function(el){" +
            "    if(el.style)el.style.display='none';" +
            "  });" +
            "});" +
            "observer.observe(document.body||document.documentElement,{childList:true,subtree:true});" +

            "})();";
        webView.evaluateJavascript(js, null);
    }

    private void injectTVNavigationFix() {
        // Fix D-pad focus behavior for TV remotes
        String js = "javascript:(function(){" +
            "document.body.setAttribute('data-tv-mode','1');" +

            // Ensure spatial navigation is enabled
            "if(window.SpatialNavigation){" +
            "  window.SpatialNavigation.enable();" +
            "}" +

            // Add focus outline for TV navigation
            "var style=document.createElement('style');" +
            "style.textContent=':focus{outline:3px solid #fff!important;outline-offset:2px!important;}';" +
            "document.head.appendChild(style);" +

            "})();";
        webView.evaluateJavascript(js, null);
    }

    // ─── JS Bridge (called from JavaScript) ──────────────────────────────────

    private class JsBridge {
        @JavascriptInterface
        public void log(String message) {
            Log.d(TAG, "JS: " + message);
        }

        @JavascriptInterface
        public String getDeviceType() {
            return "smarttv";
        }
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

    private void loadYoutube() {
        webView.loadUrl(YOUTUBE_TV_URL);
    }

    private void showNoNetwork() {
        loadingLayout.setVisibility(View.VISIBLE);
        progressBar.setVisibility(View.GONE);
        TextView tv = new TextView(this);
        tv.setText("No internet connection.\nPlease check your network and restart the app.");
        tv.setTextColor(0xFFFFFFFF);
        tv.setTextSize(20);
        tv.setGravity(android.view.Gravity.CENTER);
        RelativeLayout.LayoutParams p = new RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.WRAP_CONTENT,
            RelativeLayout.LayoutParams.WRAP_CONTENT);
        p.addRule(RelativeLayout.CENTER_IN_PARENT);
        loadingLayout.addView(tv, p);
    }

    private void hideLoading() {
        handler.postDelayed(() -> {
            if (loadingLayout != null) {
                loadingLayout.setVisibility(View.GONE);
            }
        }, 500);
    }

    private boolean isNetworkAvailable() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        NetworkInfo info = cm.getActiveNetworkInfo();
        return info != null && info.isConnected();
    }

    private void setFullScreen() {
        int flags = View.SYSTEM_UI_FLAG_FULLSCREEN |
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY |
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION |
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE;
        getWindow().getDecorView().setSystemUiVisibility(flags);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            getWindow().getAttributes().layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
    }

    // ─── Key Events (TV Remote) ───────────────────────────────────────────────

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_BACK:
                if (webView.canGoBack()) {
                    webView.goBack();
                    return true;
                }
                break;

            case KeyEvent.KEYCODE_MENU:
                webView.evaluateJavascript(
                    "javascript:document.dispatchEvent(new KeyboardEvent('keydown',{key:'m',keyCode:77}));",
                    null);
                return true;

            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
            case KeyEvent.KEYCODE_HEADSETHOOK:
                webView.evaluateJavascript(
                    "javascript:var v=document.querySelector('video');if(v){v.paused?v.play():v.pause();}",
                    null);
                return true;

            case KeyEvent.KEYCODE_MEDIA_NEXT:
                webView.evaluateJavascript(
                    "javascript:document.dispatchEvent(new KeyboardEvent('keydown',{keyCode:78}));",
                    null);
                return true;

            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                webView.evaluateJavascript(
                    "javascript:document.dispatchEvent(new KeyboardEvent('keydown',{keyCode:80}));",
                    null);
                return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    // ─── Lifecycle ────────────────────────────────────────────────────────────

    @Override
    protected void onResume() {
        super.onResume();
        webView.onResume();
        webView.resumeTimers();
        setFullScreen();
    }

    @Override
    protected void onPause() {
        super.onPause();
        webView.onPause();
        webView.pauseTimers();
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.stopLoading();
            webView.clearHistory();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
