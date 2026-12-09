package hr.hudbrowser.app;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Message;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends AppCompatActivity {

    private static final String PREFS_NAME = "hud_browser_prefs";
    private static final String KEY_CHROME_MODE_HOSTS = "default_chrome_hosts";
    private static final String KEY_ADBLOCK_ENABLED = "adblock_enabled";
    private static final String KEY_DARKEN_ENABLED = "darken_enabled";
    private static final String KEY_CONSENT_ENABLED = "consent_enabled";

    private FrameLayout rootContainer;
    private FrameLayout webContainer;
    private FrameLayout fullscreenVideoContainer;
    private WebView uiWebView;
    private WebView contentWebView;
    private View customVideoView;
    private WebChromeClient.CustomViewCallback customViewCallback;

    private SharedPreferences prefs;
    private String lastStablePageUrl = "https://www.google.com";
    private String lastInjectScript = "";
    private ValueCallback<Uri[]> filePathCallback;

    private static final Set<String> AD_HOSTS = new HashSet<>(Arrays.asList(
            "doubleclick.net", "googlesyndication.com", "googleadservices.com",
            "adservice.google.com", "adnxs.com", "rubiconproject.com",
            "pubmatic.com", "openx.net", "criteo.com", "taboola.com",
            "outbrain.com", "gemius.pl", "hit.gemius.pl", "adocean.pl",
            "midas-network.com", "linker.hr", "revcontent.com", "mgid.com",
            "scorecardresearch.com", "quantserve.com", "hotjar.com"
    ));

    private final ActivityResultLauncher<Intent> fileChooserLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (filePathCallback != null) {
                    Uri[] results = null;
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                        String dataString = result.getData().getDataString();
                        if (dataString != null) {
                            results = new Uri[]{Uri.parse(dataString)};
                        }
                    }
                    filePathCallback.onReceiveValue(results);
                    filePathCallback = null;
                }
            });

    private final BroadcastReceiver downloadCompleteReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            long id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L);
            if (id != -1L && uiWebView != null) {
                uiWebView.post(() -> uiWebView.evaluateJavascript(
                        "window.onNativeDownloadComplete && window.onNativeDownloadComplete(" + id + ");",
                        null
                ));
            }
        }
    };

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        lastInjectScript = loadAssetText("hud-inject.js");

        // Ensure hardware acceleration is active for HTML5 video surfaces
        getWindow().setFlags(
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        );

        WindowCompat.setDecorFitsSystemWindows(getWindow(), true);
        int darkBg = Color.parseColor("#0B0E11");
        getWindow().setStatusBarColor(darkBg);
        getWindow().setNavigationBarColor(darkBg);

        WindowInsetsControllerCompat insetsController =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (insetsController != null) {
            insetsController.setAppearanceLightStatusBars(false);
            insetsController.setAppearanceLightNavigationBars(false);
        }

        rootContainer = new FrameLayout(this);
        rootContainer.setBackgroundColor(darkBg);

        // Layer 1: Content WebView (top area above bottom HUD toolbar)
        webContainer = new FrameLayout(this);
        webContainer.setBackgroundColor(darkBg);
        rootContainer.addView(webContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        // Layer 2: Browser Chrome / HUD Overlay (bottom bar + settings sheet + download toast)
        uiWebView = new WebView(this);
        uiWebView.setBackgroundColor(Color.TRANSPARENT);
        rootContainer.addView(uiWebView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        // Layer 3: Fullscreen HTML5 Video Surface Container
        fullscreenVideoContainer = new FrameLayout(this);
        fullscreenVideoContainer.setBackgroundColor(Color.BLACK);
        fullscreenVideoContainer.setVisibility(View.GONE);
        rootContainer.addView(fullscreenVideoContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        ViewCompat.setOnApplyWindowInsetsListener(rootContainer, (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        setContentView(rootContainer);

        setupContentWebView();
        setupUiWebView();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(downloadCompleteReceiver,
                    new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
                    Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(downloadCompleteReceiver,
                    new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE));
        }

        contentWebView.loadUrl(lastStablePageUrl);
    }

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    private void setupContentWebView() {
        contentWebView = new WebView(this);
        contentWebView.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        contentWebView.setBackgroundColor(Color.parseColor("#121518"));
        // Leave bottom margin for the HUD toolbar (74dp)
        int bottomBarPx = Math.round(74 * getResources().getDisplayMetrics().density);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        );
        lp.bottomMargin = bottomBarPx;
        webContainer.addView(contentWebView, lp);

        WebSettings ws = contentWebView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(true);
        ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setSupportMultipleWindows(true);
        ws.setJavaScriptCanOpenWindowsAutomatically(true);
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        ws.setUseWideViewPort(true);
        ws.setLoadWithOverviewMode(true);
        ws.setBuiltInZoomControls(true);
        ws.setDisplayZoomControls(false);

        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(contentWebView, true);

        contentWebView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (uri == null) return false;
                String url = uri.toString();
                String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";

                if (!scheme.equals("http") && !scheme.equals("https") && !scheme.equals("about") && !scheme.equals("javascript")) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, uri));
                    } catch (Exception ignored) {}
                    return true;
                }

                // If URL looks like a direct binary download, trigger DownloadManager without navigating to a blank page
                if (isDirectDownloadUrl(url)) {
                    enqueueDownload(url, ws.getUserAgentString(), null, null);
                    return true;
                }
                return false;
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                if (url != null && !url.equals("about:blank") && !isDirectDownloadUrl(url)) {
                    lastStablePageUrl = url;
                }
                notifyUiUrlChanged(url);
                injectHudScript(view, url);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                if (url != null && !url.equals("about:blank") && !isDirectDownloadUrl(url)) {
                    lastStablePageUrl = url;
                }
                notifyUiUrlChanged(url);
                injectHudScript(view, url);
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (uri == null) return super.shouldInterceptRequest(view, request);

                String pageHost = normalizeHost(lastStablePageUrl);
                // FIX #2: If Default Chrome Mode is active for this site, bypass adblocker completely!
                if (isDefaultChromeHost(pageHost) || !prefs.getBoolean(KEY_ADBLOCK_ENABLED, true)) {
                    return super.shouldInterceptRequest(view, request);
                }

                String reqHost = uri.getHost();
                if (reqHost != null && !request.isForMainFrame() && isAdDomain(reqHost)) {
                    return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
                }
                return super.shouldInterceptRequest(view, request);
            }
        });

        // FIX #1: DownloadListener handles download without leaving WebView on a blank black page
        contentWebView.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent, String contentDisposition, String mimetype, long contentLength) {
                enqueueDownload(url, userAgent, contentDisposition, mimetype);
                // Prevent blank black screen after download link click
                contentWebView.post(() -> {
                    String current = contentWebView.getUrl();
                    if (current == null || current.equals("about:blank") || current.equals(url) || isDirectDownloadUrl(current)) {
                        if (contentWebView.canGoBack()) {
                            contentWebView.goBack();
                        } else if (lastStablePageUrl != null && !lastStablePageUrl.equals(url)) {
                            contentWebView.loadUrl(lastStablePageUrl);
                        }
                    }
                });
            }
        });

        // FIX #1 & #4: Handle target="_blank" downloads cleanly + HTML5 fullscreen video surface
        contentWebView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
                WebView tempWebView = new WebView(MainActivity.this);
                tempWebView.getSettings().setJavaScriptEnabled(true);
                tempWebView.setDownloadListener((dlUrl, ua, cd, mime, len) -> {
                    enqueueDownload(dlUrl, ua, cd, mime);
                    tempWebView.destroy();
                });
                tempWebView.setWebViewClient(new WebViewClient() {
                    @Override
                    public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                        String targetUrl = req.getUrl().toString();
                        if (isDirectDownloadUrl(targetUrl)) {
                            enqueueDownload(targetUrl, ws.getUserAgentString(), null, null);
                        } else {
                            contentWebView.loadUrl(targetUrl);
                        }
                        tempWebView.destroy();
                        return true;
                    }
                });
                WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
                transport.setWebView(tempWebView);
                resultMsg.sendToTarget();
                return true;
            }

            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (customVideoView != null) {
                    callback.onCustomViewHidden();
                    return;
                }
                customVideoView = view;
                customViewCallback = callback;
                fullscreenVideoContainer.removeAllViews();
                fullscreenVideoContainer.addView(view, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                ));
                fullscreenVideoContainer.setVisibility(View.VISIBLE);
                webContainer.setVisibility(View.INVISIBLE);
            }

            @Override
            public void onHideCustomView() {
                if (customVideoView == null) return;
                fullscreenVideoContainer.setVisibility(View.GONE);
                fullscreenVideoContainer.removeAllViews();
                customVideoView = null;
                if (customViewCallback != null) {
                    customViewCallback.onCustomViewHidden();
                    customViewCallback = null;
                }
                webContainer.setVisibility(View.VISIBLE);
            }

            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> cb, FileChooserParams params) {
                if (filePathCallback != null) filePathCallback.onReceiveValue(null);
                filePathCallback = cb;
                try {
                    fileChooserLauncher.launch(params.createIntent());
                } catch (Exception e) {
                    filePathCallback = null;
                    return false;
                }
                return true;
            }
        });
    }

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    private void setupUiWebView() {
        WebSettings uws = uiWebView.getSettings();
        uws.setJavaScriptEnabled(true);
        uws.setDomStorageEnabled(true);
        uws.setAllowFileAccess(true);

        uiWebView.addJavascriptInterface(new HudBridge(), "HudBridge");
        uiWebView.setWebViewClient(new WebViewClient());
        uiWebView.loadUrl("file:///android_asset/browser.html");
    }

    private void injectHudScript(WebView view, String url) {
        if (view == null || url == null || url.startsWith("file://")) return;
        String host = normalizeHost(url);
        boolean chromeMode = isDefaultChromeHost(host);
        boolean darken = !chromeMode && prefs.getBoolean(KEY_DARKEN_ENABLED, true);
        boolean consent = !chromeMode && prefs.getBoolean(KEY_CONSENT_ENABLED, true);
        boolean adblock = !chromeMode && prefs.getBoolean(KEY_ADBLOCK_ENABLED, true);

        String configJs = String.format(
                Locale.US,
                "window.__HUD_CFG__ = { chromeMode: %b, darken: %b, consent: %b, adblock: %b, host: '%s' };\n",
                chromeMode, darken, consent, adblock, host.replace("'", "")
        );
        view.evaluateJavascript(configJs + lastInjectScript, null);
    }

    private void notifyUiUrlChanged(String url) {
        if (uiWebView == null || url == null) return;
        String host = normalizeHost(url);
        boolean chromeMode = isDefaultChromeHost(host);
        String safeUrl = url.replace("\\", "\\\\").replace("'", "\\'");
        String safeHost = host.replace("'", "\\'");
        uiWebView.post(() -> uiWebView.evaluateJavascript(
                "window.onPageStateUpdated && window.onPageStateUpdated('" + safeUrl + "', '" + safeHost + "', " + chromeMode + ");",
                null
        ));
    }

    private void enqueueDownload(String url, String userAgent, String contentDisposition, String mimetype) {
        try {
            String fileName = URLUtil.guessFileName(url, contentDisposition, mimetype);
            DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url));
            if (mimetype != null && !mimetype.isEmpty()) {
                req.setMimeType(mimetype);
            }
            String cookies = CookieManager.getInstance().getCookie(url);
            if (cookies != null) req.addRequestHeader("Cookie", cookies);
            if (userAgent != null) req.addRequestHeader("User-Agent", userAgent);
            req.setTitle(fileName);
            req.setDescription("Preuzimanje datoteke...");
            req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName);

            DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            if (dm != null) {
                dm.enqueue(req);
            }
            if (uiWebView != null) {
                String safeName = fileName.replace("'", "\\'");
                uiWebView.post(() -> uiWebView.evaluateJavascript(
                        "window.onNativeDownloadStarted && window.onNativeDownloadStarted('" + safeName + "');",
                        null
                ));
            }
        } catch (Exception ignored) {}
    }

    private boolean isDirectDownloadUrl(String url) {
        if (url == null) return false;
        String lower = url.toLowerCase(Locale.ROOT);
        int qIdx = lower.indexOf('?');
        String path = qIdx >= 0 ? lower.substring(0, qIdx) : lower;
        return path.endsWith(".apk") || path.endsWith(".zip") || path.endsWith(".pdf")
                || path.endsWith(".rar") || path.endsWith(".7z") || path.endsWith(".exe")
                || path.endsWith(".dmg") || path.endsWith(".csv") || path.endsWith(".xlsx");
    }

    private boolean isAdDomain(String host) {
        String h = host.toLowerCase(Locale.ROOT);
        for (String ad : AD_HOSTS) {
            if (h.equals(ad) || h.endsWith("." + ad)) return true;
        }
        return false;
    }

    private String normalizeHost(String url) {
        try {
            Uri u = Uri.parse(url);
            String h = u.getHost();
            if (h == null) return "";
            h = h.toLowerCase(Locale.ROOT);
            if (h.startsWith("www.")) h = h.substring(4);
            return h;
        } catch (Exception e) {
            return "";
        }
    }

    private Set<String> getChromeModeHosts() {
        return new HashSet<>(prefs.getStringSet(KEY_CHROME_MODE_HOSTS, new HashSet<>()));
    }

    private boolean isDefaultChromeHost(String host) {
        if (host == null || host.isEmpty()) return false;
        Set<String> set = getChromeModeHosts();
        for (String item : set) {
            if (host.equals(item) || host.endsWith("." + item)) return true;
        }
        return false;
    }

    private String loadAssetText(String filename) {
        try (InputStream is = getAssets().open(filename);
             BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    public class HudBridge {
        @JavascriptInterface
        public void navigate(String input) {
            runOnUiThread(() -> {
                String q = input == null ? "" : input.trim();
                if (q.isEmpty()) return;
                String target;
                if (q.startsWith("http://") || q.startsWith("https://")) {
                    target = q;
                } else if (q.contains(".") && !q.contains(" ")) {
                    target = "https://" + q;
                } else {
                    target = "https://www.google.com/search?q=" + Uri.encode(q);
                }
                contentWebView.loadUrl(target);
            });
        }

        @JavascriptInterface
        public void goBack() {
            runOnUiThread(() -> {
                if (contentWebView.canGoBack()) contentWebView.goBack();
            });
        }

        @JavascriptInterface
        public void goHome() {
            runOnUiThread(() -> contentWebView.loadUrl("https://www.google.com"));
        }

        @JavascriptInterface
        public void reload() {
            runOnUiThread(() -> contentWebView.reload());
        }

        @JavascriptInterface
        public void openDownloadsManager() {
            runOnUiThread(() -> {
                try {
                    startActivity(new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS));
                } catch (Exception ignored) {}
            });
        }

        @JavascriptInterface
        public String getSettingsJson() {
            try {
                JSONObject obj = new JSONObject();
                String currentHost = normalizeHost(lastStablePageUrl);
                obj.put("currentHost", currentHost);
                obj.put("currentHostChromeMode", isDefaultChromeHost(currentHost));
                obj.put("adblock", prefs.getBoolean(KEY_ADBLOCK_ENABLED, true));
                obj.put("darken", prefs.getBoolean(KEY_DARKEN_ENABLED, true));
                obj.put("consent", prefs.getBoolean(KEY_CONSENT_ENABLED, true));
                JSONArray arr = new JSONArray();
                for (String h : getChromeModeHosts()) arr.put(h);
                obj.put("chromeHosts", arr);
                return obj.toString();
            } catch (Exception e) {
                return "{}";
            }
        }

        @JavascriptInterface
        public void setCurrentSiteChromeMode(boolean enabled) {
            runOnUiThread(() -> {
                String host = normalizeHost(lastStablePageUrl);
                if (host.isEmpty()) return;
                Set<String> set = getChromeModeHosts();
                if (enabled) set.add(host);
                else set.remove(host);
                prefs.edit().putStringSet(KEY_CHROME_MODE_HOSTS, set).apply();
                contentWebView.reload();
                notifyUiUrlChanged(lastStablePageUrl);
            });
        }

        @JavascriptInterface
        public void removeChromeModeHost(String host) {
            runOnUiThread(() -> {
                Set<String> set = getChromeModeHosts();
                set.remove(host);
                prefs.edit().putStringSet(KEY_CHROME_MODE_HOSTS, set).apply();
                if (host.equals(normalizeHost(lastStablePageUrl))) {
                    contentWebView.reload();
                }
                notifyUiUrlChanged(lastStablePageUrl);
            });
        }

        @JavascriptInterface
        public void setGlobalFlag(String key, boolean enabled) {
            runOnUiThread(() -> {
                prefs.edit().putBoolean(key, enabled).apply();
                contentWebView.reload();
            });
        }
    }

    @Override
    public void onBackPressed() {
        if (customVideoView != null) {
            if (customViewCallback != null) customViewCallback.onCustomViewHidden();
            return;
        }
        if (contentWebView != null && contentWebView.canGoBack()) {
            contentWebView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        try {
            unregisterReceiver(downloadCompleteReceiver);
        } catch (Exception ignored) {}
        super.onDestroy();
    }
}
