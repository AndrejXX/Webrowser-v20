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

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends AppCompatActivity {

    private static final String PREFS_NAME = "hud_browser_prefs";
    private static final String KEY_ADBLOCK = "adblock_enabled";
    private static final String KEY_DARKEN = "darken_enabled";
    private static final String KEY_CONSENT = "consent_enabled";
    private static final String KEY_DESKTOP = "desktop_mode";
    private static final String HOME_ASSET_URL = "file:///android_asset/home.html";
    private static final String DOWNLOADS_ASSET_URL = "file:///android_asset/downloads.html";

    private FrameLayout rootContainer;
    private FrameLayout webContainer;
    private FrameLayout fullscreenVideoContainer;
    private WebView uiWebView;
    private WebView contentWebView;
    private View customVideoView;
    private WebChromeClient.CustomViewCallback customViewCallback;

    private SharedPreferences prefs;
    private String lastStableUrl = HOME_ASSET_URL;
    private String injectScript = "";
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
        injectScript = loadAssetText("hud_inject.js");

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

        webContainer = new FrameLayout(this);
        webContainer.setBackgroundColor(darkBg);
        rootContainer.addView(webContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        uiWebView = new WebView(this);
        uiWebView.setBackgroundColor(Color.TRANSPARENT);
        rootContainer.addView(uiWebView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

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

        contentWebView.loadUrl(HOME_ASSET_URL);
    }

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    private void setupContentWebView() {
        contentWebView = new WebView(this);
        contentWebView.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        contentWebView.setBackgroundColor(Color.parseColor("#0F1317"));

        int bottomBarPx = Math.round(64 * getResources().getDisplayMetrics().density);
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
        ws.setAllowFileAccess(true);
        ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setSupportMultipleWindows(true);
        ws.setJavaScriptCanOpenWindowsAutomatically(true);
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        ws.setUseWideViewPort(true);
        ws.setLoadWithOverviewMode(true);
        ws.setBuiltInZoomControls(true);
        ws.setDisplayZoomControls(false);

        applyDesktopMode(prefs.getBoolean(KEY_DESKTOP, false));

        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(contentWebView, true);

        contentWebView.addJavascriptInterface(new ContentBridge(), "ContentBridge");

        contentWebView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (uri == null) return false;
                String url = uri.toString();
                String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";

                if (!scheme.equals("http") && !scheme.equals("https") && !scheme.equals("file") && !scheme.equals("about") && !scheme.equals("javascript")) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, uri));
                    } catch (Exception ignored) {}
                    return true;
                }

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
                    lastStableUrl = url;
                }
                notifyUiUrl(url);
                injectPageScript(view, url);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                if (url != null && !url.equals("about:blank") && !isDirectDownloadUrl(url)) {
                    lastStableUrl = url;
                }
                notifyUiUrl(url);
                injectPageScript(view, url);
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (uri == null || !prefs.getBoolean(KEY_ADBLOCK, true)) {
                    return super.shouldInterceptRequest(view, request);
                }
                String reqHost = uri.getHost();
                if (reqHost != null && !request.isForMainFrame() && isAdDomain(reqHost)) {
                    return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
                }
                return super.shouldInterceptRequest(view, request);
            }
        });

        // FIX #1: Download starts cleanly via DownloadManager without leaving WebView on a blank black page
        contentWebView.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent, String contentDisposition, String mimetype, long contentLength) {
                enqueueDownload(url, userAgent, contentDisposition, mimetype);
                contentWebView.post(() -> {
                    String current = contentWebView.getUrl();
                    if (current == null || current.equals("about:blank") || current.equals(url) || isDirectDownloadUrl(current)) {
                        if (contentWebView.canGoBack()) {
                            contentWebView.goBack();
                        } else if (lastStableUrl != null && !lastStableUrl.equals(url)) {
                            contentWebView.loadUrl(lastStableUrl);
                        } else {
                            contentWebView.loadUrl(HOME_ASSET_URL);
                        }
                    }
                });
            }
        });

        // FIX #1 & #3: Clean handling for target="_blank" downloads + HTML5 fullscreen video surface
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
        uiWebView.loadDataWithBaseURL("file:///android_asset/", buildHudDockHtml(), "text/html", "UTF-8", null);
    }

    private void applyDesktopMode(boolean desktop) {
        if (contentWebView == null) return;
        WebSettings ws = contentWebView.getSettings();
        if (desktop) {
            ws.setUserAgentString("Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36");
        } else {
            ws.setUserAgentString(null);
        }
    }

    private void injectPageScript(WebView view, String url) {
        if (view == null || url == null || url.startsWith("file://")) return;
        boolean darken = prefs.getBoolean(KEY_DARKEN, true);
        boolean consent = prefs.getBoolean(KEY_CONSENT, true);
        boolean adblock = prefs.getBoolean(KEY_ADBLOCK, true);
        String configJs = String.format(
                Locale.US,
                "window.__HUD_CFG__ = { darken: %b, consent: %b, adblock: %b };\n",
                darken, consent, adblock
        );
        view.evaluateJavascript(configJs + injectScript, null);
    }

    private void notifyUiUrl(String url) {
        if (uiWebView == null || url == null) return;
        String displayUrl = (url.equals(HOME_ASSET_URL) || url.equals(DOWNLOADS_ASSET_URL)) ? "" : url;
        String safeUrl = displayUrl.replace("\\", "\\\\").replace("'", "\\'");
        uiWebView.post(() -> uiWebView.evaluateJavascript(
                "window.onPageUrlChanged && window.onPageUrlChanged('" + safeUrl + "');",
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

    public class ContentBridge {
        @JavascriptInterface
        public void openUrl(String url) {
            runOnUiThread(() -> {
                if (url != null && !url.trim().isEmpty()) {
                    contentWebView.loadUrl(url.trim());
                }
            });
        }
    }

    public class HudBridge {
        @JavascriptInterface
        public void navigate(String input) {
            runOnUiThread(() -> {
                String q = input == null ? "" : input.trim();
                if (q.isEmpty()) return;
                String target;
                if (q.startsWith("http://") || q.startsWith("https://") || q.startsWith("file://")) {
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
                if (contentWebView.canGoBack()) {
                    contentWebView.goBack();
                } else {
                    contentWebView.loadUrl(HOME_ASSET_URL);
                }
            });
        }

        @JavascriptInterface
        public void goHome() {
            runOnUiThread(() -> contentWebView.loadUrl(HOME_ASSET_URL));
        }

        @JavascriptInterface
        public void reload() {
            runOnUiThread(() -> contentWebView.reload());
        }

        @JavascriptInterface
        public void openDownloadsPage() {
            runOnUiThread(() -> contentWebView.loadUrl(DOWNLOADS_ASSET_URL));
        }

        @JavascriptInterface
        public void openAndroidDownloads() {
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
                obj.put("adblock", prefs.getBoolean(KEY_ADBLOCK, true));
                obj.put("darken", prefs.getBoolean(KEY_DARKEN, true));
                obj.put("consent", prefs.getBoolean(KEY_CONSENT, true));
                obj.put("desktop", prefs.getBoolean(KEY_DESKTOP, false));
                return obj.toString();
            } catch (Exception e) {
                return "{}";
            }
        }

        @JavascriptInterface
        public void setFlag(String key, boolean enabled) {
            runOnUiThread(() -> {
                prefs.edit().putBoolean(key, enabled).apply();
                if (KEY_DESKTOP.equals(key)) {
                    applyDesktopMode(enabled);
                }
                String cur = contentWebView.getUrl();
                if (cur != null && !cur.startsWith("file://")) {
                    contentWebView.reload();
                }
            });
        }

        @JavascriptInterface
        public void clearCacheAndCookies() {
            runOnUiThread(() -> {
                contentWebView.clearCache(true);
                CookieManager.getInstance().removeAllCookies(null);
                CookieManager.getInstance().flush();
            });
        }
    }

    private String buildHudDockHtml() {
        return "<!DOCTYPE html><html lang=\"hr\"><head><meta charset=\"UTF-8\"/>"
                + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no\"/>"
                + "<style>"
                + "*{box-sizing:border-box;-webkit-tap-highlight-color:transparent;}"
                + "html,body{margin:0;padding:0;width:100%;height:100%;background:transparent;color:#f1f5f9;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;pointer-events:none;}"
                + ".dock{position:fixed;left:0;right:0;bottom:0;background:#14171a;border-top:1px solid #262b31;padding:7px 10px 9px;display:flex;flex-direction:column;gap:6px;pointer-events:auto;z-index:20;}"
                + ".dl-bar{display:none;align-items:center;justify-content:space-between;gap:8px;background:#1c2126;border:1px solid #2f3740;border-radius:12px;padding:6px 10px;font-size:12.5px;}"
                + ".dl-bar.show{display:flex;}"
                + ".dl-msg{flex:1;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;font-weight:600;}"
                + ".dl-btn{background:#283038;color:#f8fafc;border:1px solid #3a444f;border-radius:999px;padding:4px 10px;font-size:12px;font-weight:700;cursor:pointer;}"
                + ".row{display:flex;align-items:center;gap:7px;}"
                + ".ibtn{width:34px;height:34px;border-radius:10px;border:none;background:transparent;color:#e2e8f0;font-size:18px;font-weight:700;display:inline-flex;align-items:center;justify-content:center;cursor:pointer;flex-shrink:0;}"
                + ".ibtn:active{background:#23282e;}"
                + ".uform{flex:1;display:flex;align-items:center;background:#1e2328;border:1px solid #323942;border-radius:999px;padding:0 12px;height:38px;}"
                + ".uinput{width:100%;background:transparent;border:none;outline:none;color:#f8fafc;font-size:14px;}"
                + ".backdrop{position:fixed;inset:0;background:rgba(0,0,0,0.65);display:none;align-items:flex-end;justify-content:center;pointer-events:auto;z-index:50;}"
                + ".backdrop.open{display:flex;}"
                + ".sheet{width:100%;max-width:520px;background:#161a1e;border-top:1px solid #2d343d;border-radius:22px 22px 0 0;padding:18px 16px 24px;display:flex;flex-direction:column;gap:12px;}"
                + ".shead{display:flex;align-items:center;justify-content:space-between;}"
                + ".stitle{margin:0;font-size:18px;font-weight:800;}"
                + ".cbtn{background:#232930;color:#e2e8f0;border:1px solid #353e48;border-radius:999px;padding:6px 13px;font-size:13px;font-weight:700;cursor:pointer;}"
                + ".card{background:#1d2228;border:1px solid #2c333d;border-radius:16px;padding:12px 14px;display:flex;flex-direction:column;gap:12px;}"
                + ".srow{display:flex;align-items:center;justify-content:space-between;gap:12px;}"
                + ".sname{font-size:14.5px;font-weight:700;color:#f8fafc;}"
                + ".sdesc{font-size:12px;color:#94a3b8;margin-top:2px;}"
                + ".sw{position:relative;width:50px;height:28px;border-radius:999px;background:#2b323b;border:1px solid #3e4754;cursor:pointer;flex:0 0 50px;}"
                + ".sw.on{background:#10b981;border-color:#10b981;}"
                + ".sw::after{content:'';position:absolute;top:3px;left:3px;width:20px;height:20px;border-radius:50%;background:#fff;transition:transform .18s;}"
                + ".sw.on::after{transform:translateX(22px);}"
                + "</style></head><body>"
                + "<div class=\"dock\">"
                + "<div class=\"dl-bar\" id=\"dlBar\"><span class=\"dl-msg\" id=\"dlMsg\">Download</span>"
                + "<div style=\"display:flex;gap:6px;\"><button class=\"dl-btn\" id=\"dlMgr\" type=\"button\">Manager</button>"
                + "<button class=\"dl-btn\" id=\"dlCls\" type=\"button\">✕</button></div></div>"
                + "<div class=\"row\">"
                + "<button class=\"ibtn\" id=\"bBack\" type=\"button\">‹</button>"
                + "<button class=\"ibtn\" id=\"bHome\" type=\"button\">⌂</button>"
                + "<form class=\"uform\" id=\"uForm\"><input class=\"uinput\" id=\"uIn\" type=\"text\" placeholder=\"Search or enter URL...\" autocomplete=\"off\"/></form>"
                + "<button class=\"ibtn\" id=\"bDl\" type=\"button\">↓</button>"
                + "<button class=\"ibtn\" id=\"bSet\" type=\"button\">⋮</button>"
                + "</div></div>"
                + "<div class=\"backdrop\" id=\"sMod\"><div class=\"sheet\">"
                + "<div class=\"shead\"><h3 class=\"stitle\">Postavke</h3><button class=\"cbtn\" id=\"sCls\" type=\"button\">Zatvori</button></div>"
                + "<div class=\"card\">"
                + "<div class=\"srow\"><div><div class=\"sname\">AdBlocker</div><div class=\"sdesc\">Blokiranje oglasa i trackera</div></div><button class=\"sw on\" id=\"swAd\" type=\"button\"></button></div>"
                + "<div class=\"srow\"><div><div class=\"sname\">Darken (Tamni prikaz)</div><div class=\"sdesc\">Tamna pozadina uz zaštitu video playera</div></div><button class=\"sw on\" id=\"swDk\" type=\"button\"></button></div>"
                + "<div class=\"srow\"><div><div class=\"sname\">Auto Consent</div><div class=\"sdesc\">Automatsko zatvaranje kolačića i CMP bannera</div></div><button class=\"sw on\" id=\"swCs\" type=\"button\"></button></div>"
                + "<div class=\"srow\"><div><div class=\"sname\">Desktop mode</div><div class=\"sdesc\">Prikaz stolne verzije stranice</div></div><button class=\"sw\" id=\"swDt\" type=\"button\"></button></div>"
                + "</div>"
                + "<div style=\"display:flex;gap:8px;justify-content:flex-end;\">"
                + "<button class=\"cbtn\" id=\"bClr\" type=\"button\">Očisti cache</button>"
                + "<button class=\"cbtn\" id=\"bSysDl\" type=\"button\">Preuzimanja</button>"
                + "</div></div></div>"
                + "<script>"
                + "(function(){const B=window.HudBridge,uF=document.getElementById('uForm'),uI=document.getElementById('uIn'),sM=document.getElementById('sMod'),dlB=document.getElementById('dlBar'),dlT=document.getElementById('dlMsg');"
                + "uF.addEventListener('submit',e=>{e.preventDefault();uI.blur();B&&B.navigate(uI.value);});"
                + "document.getElementById('bBack').onclick=()=>B&&B.goBack();"
                + "document.getElementById('bHome').onclick=()=>B&&B.goHome();"
                + "document.getElementById('bDl').onclick=()=>B&&B.openDownloadsPage();"
                + "document.getElementById('dlMgr').onclick=()=>B&&B.openAndroidDownloads();"
                + "document.getElementById('dlCls').onclick=()=>dlB.classList.remove('show');"
                + "document.getElementById('bSysDl').onclick=()=>{sM.classList.remove('open');B&&B.openAndroidDownloads();};"
                + "document.getElementById('bClr').onclick=()=>{B&&B.clearCacheAndCookies();sM.classList.remove('open');};"
                + "function sync(){if(!B)return;try{const d=JSON.parse(B.getSettingsJson()||'{}');"
                + "document.getElementById('swAd').classList.toggle('on',d.adblock!==false);"
                + "document.getElementById('swDk').classList.toggle('on',d.darken!==false);"
                + "document.getElementById('swCs').classList.toggle('on',d.consent!==false);"
                + "document.getElementById('swDt').classList.toggle('on',Boolean(d.desktop));}catch(e){}}"
                + "document.getElementById('bSet').onclick=()=>{sync();sM.classList.add('open');};"
                + "document.getElementById('sCls').onclick=()=>sM.classList.remove('open');"
                + "sM.onclick=e=>{if(e.target===sM)sM.classList.remove('open');};"
                + "function bindSw(id,key){const el=document.getElementById(id);el.onclick=()=>{const n=!el.classList.contains('on');el.classList.toggle('on',n);B&&B.setFlag(key,n);};}"
                + "bindSw('swAd','adblock_enabled');bindSw('swDk','darken_enabled');bindSw('swCs','consent_enabled');bindSw('swDt','desktop_mode');"
                + "window.onPageUrlChanged=u=>{if(document.activeElement!==uI)uI.value=u||'';};"
                + "window.onNativeDownloadStarted=f=>{dlT.textContent='⬇ Preuzimanje: '+f;dlB.classList.add('show');};"
                + "window.onNativeDownloadComplete=()=>{dlT.textContent=dlT.textContent.replace('⬇ Preuzimanje:','✓ Preuzeto:');dlB.classList.add('show');};"
                + "})();</script></body></html>";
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
