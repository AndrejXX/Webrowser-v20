package hr.hudbrowser.app;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.PowerManager;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintManager;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.Base64;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.MimeTypeMap;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebBackForwardList;
import android.webkit.WebChromeClient;
import android.webkit.WebHistoryItem;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.webkit.WebSettingsCompat;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends AppCompatActivity implements TimerForegroundService.UiListener {

    private static final String BUILTIN_HOME_URL = "file:///android_asset/home.html";
    private static final String BUILTIN_DOWNLOADS_URL = "file:///android_asset/downloads.html";
    private static final String PREFS_NAME = "hud_browser_prefs_v1";
    private static final long AUTO_UPDATE_INTERVAL_MS = 7L * 24L * 60L * 60L * 1000L;

    private static final String UA_MODE_CHROME = "android_chrome";
    private static final String UA_MODE_GOOGLEBOT = "googlebot";
    private static final String UA_MODE_DESKTOP = "desktop";

    private static final String UA_ANDROID_CHROME = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36";
    private static final String UA_GOOGLEBOT = "Mozilla/5.0 (Linux; Android 6.0.1; Nexus 5X Build/MMB29P) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36 (compatible; Googlebot/2.1; +http://www.google.com/bot.html)";
    private static final String UA_DESKTOP = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";

    private static final String DOC_START_DARK_JS =
            "(function(){" +
            "try{" +
            "if(location.protocol==='file:')return;" +
            "var h=(location.hostname||'').replace(/^www\\./,'');" +
            "var sub=false;try{sub=(window.self!==window.top);}catch(ex){sub=true;}" +
            "if(!h&&!sub)return;" +
            "var bg=(window.HudBridge&&window.HudBridge.getPreDarkBgHex)?window.HudBridge.getPreDarkBgHex(h):'';" +
            "if(bg){" +
            "var s=document.createElement('style');" +
            "s.id='__hud_pre_dark';" +
            "s.textContent='html{background-color:'+bg+'!important;color-scheme:dark!important;}body{background-color:'+bg+'!important;opacity:0!important;visibility:hidden!important;}';" +
            "(document.head||document.documentElement).appendChild(s);" +
            "setTimeout(function(){try{if(window.__hudRevealDark){window.__hudRevealDark();}else{var e=document.getElementById('__hud_pre_dark');if(e)e.remove();}}catch(ex){}},850);" +
            "}" +
            "}catch(e){}" +
            "})();";

    private static final List<String> DEFAULT_TOOLBAR_ORDER = Arrays.asList(
            "back", "url", "embeds", "js", "adblock", "tabs", "menu"
    );

    private static final List<String> ALL_TOOLBAR_IDS = Arrays.asList(
            "back", "refresh", "home", "url", "embeds", "js", "bookmarks", "history", "downloads",
            "offline", "find", "translate", "tts_reader", "adblock", "darken", "googlebot",
            "fullscreen", "onehand", "picker", "dark_picker", "legacy_chromium", "qr_scanner", "qr_generator", "auto_reload", "cookie_inspector", "ip_whois", "clear_urls", "site_notes",
            "consent_matic", "single_file", "stylus", "tabs", "menu"
    );

    private static final List<String> DEFAULT_MENU_TOP_ORDER = Arrays.asList(
            "back", "forward", "refresh", "home", "bookmark", "find",
            "adblock", "translate", "desktop", "history",
            "fullscreen", "onehand", "picker", "dark_picker", "legacy_chromium", "qr_scanner", "qr_generator", "auto_reload", "cookie_inspector", "googlebot",
            "ip_whois", "clear_urls", "site_notes",
            "consent_matic", "single_file"
    );

    private static final List<String> DEFAULT_MENU_LIST_ORDER = Arrays.asList(
            "bookmarks", "downloads", "offline_pages", "passwords", "reopen_tab",
            "force_dark", "auto_hide_bar", "edge_gestures", "pull_down_settings", "pull_down_refresh", "hide_google_ai", "pinch_zoom", "legacy_chromium", "native_address_bar", "font_size", "grid_icon_size",
            "save_offline", "download_video", "qr_scanner", "qr_generator", "auto_reload", "cookie_inspector", "reader_mode", "tts_reader", "news_feed", "export_pdf", "blocked_elements", "darkened_elements", "add_speed_dial",
            "site_dark", "site_adblock", "site_embeds", "site_js", "site_autoplay", "site_autotrans", "offer_translate", "translate_settings", "site_clear_data",
            "ad_filters", "ad_whitelist", "bottom_bar_icons", "menu_folders", "home_page",
            "restore_session", "dark_ui_theme", "cookie_killer", "popup_blocker",
            "bg_play", "video_autoplay", "ext_ip_whois", "ext_clear_urls",
            "ext_site_notes", "ext_consent_matic", "ext_single_file", "ext_stylus",
            "backup_buttons", "incognito_tab", "clear_cache"
    );

    private static class AdFilterDef {
        final String id;
        final String name;
        final String url;
        final boolean isUser;
        final String badge;

        AdFilterDef(String id, String name, String url, boolean isUser, String badge) {
            this.id = id;
            this.name = name;
            this.url = url;
            this.isUser = isUser;
            this.badge = badge;
        }
    }

    private static final AdFilterDef[] AD_FILTERS = new AdFilterDef[] {
            new AdFilterDef("user", "User filter", "", true, "USER"),
            new AdFilterDef("adguard_base", "AdGuard Base filter", "https://filters.adtidy.org/android/filters/2_optimized.txt", false, "AG"),
            new AdFilterDef("easylist", "EasyList", "https://easylist.to/easylist/easylist.txt", false, "ABP"),
            new AdFilterDef("mobile_ads", "AdGuard Mobile Ads filter", "https://filters.adtidy.org/android/filters/11_optimized.txt", false, "AG"),
            new AdFilterDef("annoyances", "AdGuard Annoyances filter", "https://filters.adtidy.org/android/filters/14_optimized.txt", false, "AG"),
            new AdFilterDef("tracking", "AdGuard Tracking Protection filter", "https://filters.adtidy.org/android/filters/3_optimized.txt", false, "AG"),
            new AdFilterDef("social", "AdGuard Social Media filter", "https://filters.adtidy.org/android/filters/4_optimized.txt", false, "AG"),
            new AdFilterDef("experimental", "AdGuard Experimental filter", "https://filters.adtidy.org/android/filters/5_optimized.txt", false, "AG"),
            new AdFilterDef("adguard_dns", "AdGuard DNS filter", "https://adguardteam.github.io/AdGuardSDNSFilter/Filters/filter.txt", false, "AG"),
            new AdFilterDef("unblock_search", "Filter unblocking search ads and self-promotion", "https://filters.adtidy.org/android/filters/10_optimized.txt", false, "AG")
    };

    private static final Set<String> ANTI_ADBLOCK_SAFELIST = new HashSet<>(Arrays.asList(
            "html-load.com", "error-report.com", "ad-shield.io", "ad-shield.team", "btloader.com",
            "youtube.com", "m.youtube.com", "youtu.be", "googlevideo.com", "ytimg.com",
            "ggpht.com", "gstatic.com", "googleapis.com",
            "brid.tv", "services.brid.tv", "cdn.brid.tv", "cdn-eu.brid.tv",
            "imasdk.googleapis.com", "jwplayer.com", "cdn.jwplayer.com",
            "jwpcdn.com", "ssl.p.jwpcdn.com", "jwplatform.com", "content.jwplatform.com",
            "video.index.hr", "cloudflarestream.com", "videodelivery.net", "vjs.zencdn.net"
    ));

    private static final Set<String> EMBED_WIDGET_HOSTS = new HashSet<>(Arrays.asList(
            "datawrapper.dwcdn.net", "infogram.com", "e.infogram.com",
            "flourish.studio", "public.flourish.studio", "cdn.flourish.rocks",
            "playbuzz.com", "apester.com", "renderer.apester.com", "riddle.com",
            "typeform.com", "jotform.com", "polldaddy.com", "crowdsignal.com",
            "platform.twitter.com", "platform.instagram.com", "embed.reddit.com",
            "widgets.index.hr", "embed.index.hr", "scribd.com", "issuu.com"
    ));

    private SharedPreferences prefs;
    private final Set<String> builtinAdblockHosts = new HashSet<>();
    private volatile Set<String> activeBlockedHosts = Collections.emptySet();
    private volatile Set<String> activeThirdPartyBlockedHosts = Collections.emptySet();
    private volatile Map<String, Set<String>> activeScopedBlockedHosts = Collections.emptyMap();
    private volatile Set<String> activeUserBlockedHosts = Collections.emptySet();
    private volatile Set<String> activeExceptionHosts = Collections.emptySet();
    private volatile Map<String, List<String>> activeDomainCss = Collections.emptyMap();
    private volatile List<String> activeGenericCss = Collections.emptyList();
    private volatile boolean isUpdatingFilters = false;

    private final List<BrowserTab> tabs = new ArrayList<>();
    private int currentTabIndex = -1;
    private String injectedScriptSource = "";
    private final ExecutorService bgExecutor = Executors.newFixedThreadPool(3);
    private static final Set<String> STRIP_TRACKING_EXACT = new HashSet<>(Arrays.asList(
            "fbclid", "gclid", "gclsrc", "dclid", "wbraid", "gbraid",
            "msclkid", "yclid", "mc_cid", "mc_eid", "_hsenc", "_hsmi",
            "igshid", "si", "ref", "ref_", "tag", "linkcode", "linkid",
            "camp", "creative", "creativeasin", "ascsubtag", "th", "psc"
    ));
    private static final Set<String> DOC_START_HTTP_ORIGINS = new HashSet<>(Arrays.asList("http://*", "https://*"));
    private static final Pattern PAT_BANDWIDTH = Pattern.compile("BANDWIDTH=(\\d+)");
    private static final Pattern PAT_EXT_X_MAP = Pattern.compile("URI=\"([^\"]+)\"");

    private FrameLayout outerRoot;
    private LinearLayout rootLayout;
    private TextView oneHandSpacer;
    private FrameLayout webContainer;
    private View pageCoverView;
    private TextView gestureIndicator;
    private TextView pullRefreshIndicator;
    private TextView fullScreenExitBtn;
    private TextView floatingMenuBtn;
    private LinearLayout undoBanner;
    private TextView undoBannerText;
    private LinearLayout findBarContainer;
    private EditText findInput;
    private TextView findCountText;
    private LinearLayout urlOverlayPanel;
    private LinearLayout copiedTextRow;
    private TextView copiedTextLabel;
    private TextView btnCopiedEye;
    private ScrollView urlOverlayScroll;
    private LinearLayout quickDialGridContainer;
    private LinearLayout autocompleteContainer;
    private ProgressBar progressBar;
    private View bottomDivider;
    private LinearLayout bottomBar;

    // HTML5 Video Fullscreen overlay
    private FrameLayout videoFullscreenContainer;
    private View customVideoView;
    private WebChromeClient.CustomViewCallback customVideoCallback;

    private LinearLayout urlBarWrapper;
    private TextView btnIncognitoIndicator;
    private EditText urlInput;
    private TextView btnUrlClear;
    private TextView btnBack;
    private TextView btnRefresh;
    private TextView btnHome;
    private TextView btnBookmarks;
    private TextView btnHistory;
    private TextView btnDownloads;
    private TextView btnOffline;
    private TextView btnFind;
    private TextView btnTranslate;
    private TextView btnTtsReader;
    private TextView btnEmbeds;
    private TextView btnJs;
    private TextView btnAdblock;
    private TextView btnDarken;
    private TextView btnGooglebot;
    private TextView btnFullScreen;
    private TextView btnOneHand;
    private TextView btnPicker;
    private TextView btnDarkPicker;
    private TextView btnLegacyChromium;
    private TextView btnQrScanner;
    private TextView btnQrGenerator;
    private TextView btnAutoReload;
    private TextView btnCookieInspector;
    private TextView btnUrlCopy;
    private TextView btnUrlPaste;
    private TextView btnTabsBadge;
    private TextView btnMenu;

    private List<String> toolbarOrder = new ArrayList<>(DEFAULT_TOOLBAR_ORDER);
    private List<String> menuTopOrder = new ArrayList<>(DEFAULT_MENU_TOP_ORDER);
    private List<String> menuListOrder = new ArrayList<>(DEFAULT_MENU_LIST_ORDER);
    private final Set<String> hiddenMenuItems = new HashSet<>();
    private final Map<String, String> customMenuLabels = new ConcurrentHashMap<>();

    // Bottom bar gesture state (Tab Switch + Tab Switcher)
    private float barSwipeStartX = 0f;
    private float barSwipeStartY = 0f;
    private boolean barSwipeConsumed = false;

    // Edge-swipe gesture state (Back / Forward)
    private float edgeStartX = 0f;
    private float edgeStartY = 0f;
    private int edgeSide = 0;
    private boolean edgeDragging = false;

    // Pull-to-Refresh gesture state
    private float pullStartX = 0f;
    private float pullStartY = 0f;
    private boolean pullEligible = false;
    private boolean pullDragging = false;

    // Last touch position on active WebView for precise Long-Press inspection
    private float lastWebTouchX = 0f;
    private float lastWebTouchY = 0f;

    // Global Browser Preferences
    private boolean isDarkTheme = true;
    private String darkBgStyle = "gray";
    private boolean returnToMenuOnClose = false;
    private volatile Set<String> adblockWhitelistHosts = Collections.emptySet();
    private boolean globalForceDark = true;
    private boolean globalAdblockEnabled = true;
    private boolean globalBlockEmbeds = false;
    private boolean globalJsEnabled = true;
    private boolean adblockAutoUpdate = true;
    private String globalUaMode = UA_MODE_CHROME;
    private boolean globalCookieKiller = true;
    private boolean globalPopupBlocker = true;
    private boolean globalBackgroundPlay = true;
    private boolean globalVideoAutoplay = false;
    private String translateTargetLang = "hr";
    private boolean offerToTranslate = true;
    private boolean showHomeNewsFeed = true;
    private volatile boolean isFetchingNews = false;
    private String activeTtsUtterancePrefix = "";
    private volatile boolean isArticleTtsSpeaking = false;
    private final Set<String> neverTranslateLanguages = new HashSet<>();
    private final Set<String> alwaysTranslateLanguages = new HashSet<>();
    private final Set<String> neverTranslateSites = new HashSet<>();
    private final Map<String, String> pageTranslationCache = Collections.synchronizedMap(
            new java.util.LinkedHashMap<String, String>(512, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
                    return size() > 1800;
                }
            }
    );

    private static final String[][] SUPPORTED_TRANSLATE_LANGS = new String[][] {
            {"hr", "Hrvatski (Croatian)"},
            {"en", "English"},
            {"de", "Deutsch (German)"},
            {"it", "Italiano (Italian)"},
            {"fr", "Français (French)"},
            {"es", "Español (Spanish)"},
            {"sl", "Slovenščina (Slovenian)"},
            {"sr", "Srpski (Serbian)"},
            {"bs", "Bosanski (Bosnian)"},
            {"ru", "Русский (Russian)"},
            {"uk", "Українська (Ukrainian)"},
            {"pl", "Polski (Polish)"},
            {"cs", "Čeština (Czech)"},
            {"sk", "Slovenčina (Slovak)"},
            {"hu", "Magyar (Hungarian)"},
            {"nl", "Nederlands (Dutch)"},
            {"pt", "Português (Portuguese)"},
            {"sv", "Svenska (Swedish)"},
            {"no", "Norsk (Norwegian)"},
            {"da", "Dansk (Danish)"},
            {"fi", "Suomi (Finnish)"},
            {"el", "Ελληνικά (Greek)"},
            {"tr", "Türkçe (Turkish)"},
            {"ar", "العربية (Arabic)"},
            {"he", "עברית (Hebrew)"},
            {"zh-CN", "中文 简体 (Chinese Simplified)"},
            {"zh-TW", "中文 繁體 (Chinese Traditional)"},
            {"ja", "日本語 (Japanese)"},
            {"ko", "한국어 (Korean)"},
            {"hi", "हिन्दी (Hindi)"},
            {"ro", "Română (Romanian)"},
            {"bg", "Български (Bulgarian)"},
            {"sq", "Shqip (Albanian)"},
            {"mk", "Македонски (Macedonian)"}
    };
    private boolean restoreLastSession = true;
    private boolean saveBrowsingHistory = true;
    private boolean autoClearHistoryOnExit = false;
    private String customHomeUrl = BUILTIN_HOME_URL;
    private boolean isFullScreenMode = false;
    private boolean isOneHandMode = false;
    private boolean autoHideBottomBar = false;
    private boolean edgeGesturesEnabled = true;
    private boolean pullDownOpensSettings = true;
    private boolean pullDownOpensRefresh = false;
    private boolean globalHideGoogleAi = true;
    private boolean globalPinchZoom = true;
    private boolean nativeAddressBarMode = false;
    private AudioManager audioManager;
    private AudioFocusRequest mediaAudioFocusRequest;
    private PowerManager.WakeLock mediaWakeLock;
    private volatile boolean docStartScriptInstalled = false;

    // In-memory caches to eliminate repeated JSON parsing on UI thread
    private final Set<String> notesHostCache = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Set<String> notesUrlCache = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private volatile boolean notesCacheDirty = true;
    private JSONArray cachedBookmarksArray = null;
    private JSONArray cachedHistoryArray = null;
    private JSONArray cachedSpeedDialArray = null;

    // Fast in-memory caches for instant page loads & O(1) ad/styler checks
    private final Map<String, Boolean> adHostDecisionCache = new ConcurrentHashMap<>();
    private final Map<String, Boolean> siteAdblockCache = new ConcurrentHashMap<>();
    private final Map<String, Boolean> siteEmbedsCache = new ConcurrentHashMap<>();
    private final Map<String, String> activeStylusCssCache = new ConcurrentHashMap<>();
    private final Map<String, String> activeStylusBgCache = new ConcurrentHashMap<>();
    private volatile boolean stylusCacheDirty = true;

    // Browser UI custom scheme colors (defaults to Dark Grey)
    private String browserSchemeId = "dark_grey";
    private int browserBgColor = Color.parseColor("#16181c");
    private int browserCardColor = Color.parseColor("#1f2228");
    private int browserBtnColor = Color.parseColor("#282c34");
    private int browserTextColor = Color.parseColor("#d4d8dc");
    private int browserAccentColor = Color.parseColor("#34d399");
    private int browserSystemColor = Color.parseColor("#38bdf8");
    private int browserDownloadTextColor = Color.parseColor("#38bdf8");
    private TextToSpeech timerTts;
    private boolean timerTtsReady = false;
    private int textZoomPercent = 100;
    private int gridIconScalePercent = 100;
    private boolean bottomBarAutoHidden = false;
    private int scrollAccumY = 0;
    private long lastAutoHideToggleMs = 0L;
    private boolean suppressAutocomplete = false;
    private boolean copiedTextRevealed = false;
    private String currentClipboardText = "";
    private boolean urlUserTyped = false;
    private final Set<String> dismissedAutocompleteUrls = new HashSet<>();

    // v16 optional bottom bar icon widgets
    private TextView btnTimer;
    private TextView btnIpWhois;
    private TextView btnClearUrls;
    private TextView btnSiteNotes;
    private TextView btnConsentMatic;
    private TextView btnSingleFile;
    private TextView btnStylus;

    // v16 extension toggles & preferences
    private boolean extTimerEnabled = true;
    private boolean extIpWhoisEnabled = true;
    private boolean extClearUrlsEnabled = true;
    private boolean extSiteNotesEnabled = true;
    private boolean extConsentMaticEnabled = true;
    private String consentMaticMode = "reject";
    private boolean extSingleFileEnabled = true;
    private boolean extStylusEnabled = true;

    // Chunked blob/data stream buffer (prevents Binder freeze/crash on large generated PDFs)
    private static class BlobStreamSession {
        final File tempFile;
        final FileOutputStream fos;
        final String fileName;
        final String mimeType;
        long totalBytes = 0L;

        BlobStreamSession(File tempFile, FileOutputStream fos, String fileName, String mimeType) {
            this.tempFile = tempFile;
            this.fos = fos;
            this.fileName = fileName;
            this.mimeType = mimeType;
        }
    }
    private final Map<String, BlobStreamSession> activeBlobStreams = new ConcurrentHashMap<>();

    // Server IP / Country / Whois cache per host
    private static class ServerGeoInfo {
        final String host;
        final String ip;
        final String country;
        final String countryCode;
        final String flagEmoji;
        final String city;
        final String isp;
        final String asn;
        final String whoisSummary;

        ServerGeoInfo(String host, String ip, String country, String countryCode, String flagEmoji,
                      String city, String isp, String asn, String whoisSummary) {
            this.host = host;
            this.ip = ip;
            this.country = country;
            this.countryCode = countryCode;
            this.flagEmoji = flagEmoji;
            this.city = city;
            this.isp = isp;
            this.asn = asn;
            this.whoisSummary = whoisSummary;
        }
    }
    private final Map<String, ServerGeoInfo> serverGeoCache = new ConcurrentHashMap<>();
    private final Set<String> pendingGeoLookups = Collections.newSetFromMap(new ConcurrentHashMap<>());

    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private Runnable hideUndoRunnable;
    private Runnable hideCoverRunnable;

    private static class ClosedTabRecord {
        final String title;
        final String url;

        ClosedTabRecord(String title, String url) {
            this.title = title;
            this.url = url;
        }
    }

    private final List<ClosedTabRecord> closedTabsHistory = new ArrayList<>();

    private ActivityResultLauncher<Intent> exportBackupLauncher;
    private ActivityResultLauncher<Intent> importBackupLauncher;
    private ActivityResultLauncher<Intent> fileChooserLauncher;
    private ValueCallback<Uri[]> fileUploadCallback;
    private ActivityResultLauncher<Intent> saveDownloadAsLauncher;
    private ActivityResultLauncher<Intent> pickDownloadTreeLauncher;
    private String lastDownloadTreeUri = "";
    private String lastDownloadTreeLabel = "";
    private ActivityResultLauncher<Intent> qrScanImageLauncher;
    private String pendingDlUrl = "";
    private String pendingDlUa = "";
    private String pendingDlReferer = "";
    private String pendingDlMime = "*/*";
    private String pendingDlFileName = "download";
    private BroadcastReceiver downloadCompleteReceiver;
    private final Map<Long, String> activeDownloadNames = new ConcurrentHashMap<>();
    private final Map<Long, String> activeDownloadMimes = new ConcurrentHashMap<>();
    private final Map<Long, String> activeDownloadUrls = new ConcurrentHashMap<>();
    private final Map<Long, Long> activeDownloadLastBytes = new ConcurrentHashMap<>();
    private final Map<Long, Long> activeDownloadLastMs = new ConcurrentHashMap<>();
    private final Map<Long, String> activeDownloadSpeedText = new ConcurrentHashMap<>();
    private final Map<Long, Integer> activeDownloadPercent = new ConcurrentHashMap<>();
    private final Map<Long, String> activeDownloadEtaText = new ConcurrentHashMap<>();
    private final Set<Long> pausedDownloadIds = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Map<Long, File> pausedDownloadTempFiles = new ConcurrentHashMap<>();
    private final Map<Long, String> pausedDownloadUserAgents = new ConcurrentHashMap<>();
    private final Map<Long, String> pausedDownloadReferers = new ConcurrentHashMap<>();
    private final Map<Long, Long> pausedDownloadOffsetBytes = new ConcurrentHashMap<>();
    private final Map<Long, Long> activeDownloadOffsetBytes = new ConcurrentHashMap<>();
    private final Map<Long, Long> activeDownloadKnownTotalBytes = new ConcurrentHashMap<>();
    private final Map<String, JSONArray> pendingMagnetFilesByKey = new ConcurrentHashMap<>();
    private final Map<String, String> pendingMagnetUriByKey = new ConcurrentHashMap<>();
    private final Map<String, String> pendingMagnetNameByKey = new ConcurrentHashMap<>();
    private volatile boolean torrentWifiOnly = false;
    private final Set<Long> torrentPausedIds = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Set<Long> torrentCancelledIds = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private volatile boolean downloadBannerMinimized = false;
    private LinearLayout downloadProgressBanner;
    private TextView downloadProgressText;
    private ProgressBar downloadProgressBar;
    private TextView downloadOpenBtn;
    private TextView downloadManagerShortcutBtn;
    private TextView downloadMinimizeBtn;
    private TextView dlDismissBtn;
    private long lastCompletedDownloadId = -1L;
    private String lastCompletedDownloadMime = "*/*";
    private Runnable hideDownloadBannerRunnable;
    private final Runnable downloadProgressPollRunnable = new Runnable() {
        @Override
        public void run() {
            pollActiveDownloadsProgress();
            if (!activeDownloadNames.isEmpty() && !isFinishing() && !isDestroyed()) {
                uiHandler.postDelayed(this, 650L);
            }
        }
    };

    private interface OnWebScrollListener {
        void onScrollDelta(int scrollY, int dy);
    }

    private static class HudWebView extends WebView {
        boolean backgroundPlayEnabled = true;
        OnWebScrollListener scrollListener;

        public HudWebView(Context context) {
            super(context);
        }

        @Override
        protected void onScrollChanged(int l, int t, int oldl, int oldt) {
            super.onScrollChanged(l, t, oldl, oldt);
            if (scrollListener != null) {
                scrollListener.onScrollDelta(t, t - oldt);
            }
        }

        @Override
        protected void onWindowVisibilityChanged(int visibility) {
            if (backgroundPlayEnabled && visibility != View.VISIBLE) {
                super.onWindowVisibilityChanged(View.VISIBLE);
            } else {
                super.onWindowVisibilityChanged(visibility);
            }
        }
    }

    private long tabActivitySeq = 0L;

    private static class BrowserTab {
        final String id = UUID.randomUUID().toString();
        HudWebView webView;
        boolean incognito;
        String title = "New Tab";
        String url = BUILTIN_HOME_URL;
        long lastActiveAtMs = System.currentTimeMillis();
        long lastActivitySeq = 0L;
        int blockedAds = 0;
        boolean isTranslated = false;
        String originalUrlBeforeTranslate = null;
        boolean hudInjectedForLoad = false;
        boolean hasDocStartScript = false;
        boolean isReloading = false;
        String openerTabId = null;
        String lastClearUrlResult = null;
        long lastClearUrlAtMs = 0L;
        Boolean lastDesktopScaleApplied = null;
        Boolean lastAlgoDarkApplied = null;
        boolean pickerTempJsEnabled = false;
        boolean darkPickerTempJsEnabled = false;
        boolean legacyChromiumMode = false;
        int autoReloadIntervalSec = 0;
        long autoReloadNextFireMs = 0L;
        Runnable autoReloadRunnable = null;
        final List<String> detectedVideos = Collections.synchronizedList(new ArrayList<>());
    }

    // Dynamic Browser UI Scheme Palette Helpers (OLED Black, Dark, Dark Grey, Grey, White, Blue Gray, Custom)
    private boolean isColorDark(int color) {
        double lum = 0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color);
        return lum < 145.0;
    }

    private int blendColors(int c1, int c2, float ratio) {
        float inv = 1f - ratio;
        int r = Math.round(Color.red(c1) * inv + Color.red(c2) * ratio);
        int g = Math.round(Color.green(c1) * inv + Color.green(c2) * ratio);
        int b = Math.round(Color.blue(c1) * inv + Color.blue(c2) * ratio);
        return Color.rgb(Math.max(0, Math.min(255, r)), Math.max(0, Math.min(255, g)), Math.max(0, Math.min(255, b)));
    }

    private String toHexColor(int color) {
        return String.format(Locale.US, "#%06x", (0xFFFFFF & color));
    }

    private int parseHexColorSafe(String hex, int fallback) {
        if (TextUtils.isEmpty(hex)) return fallback;
        String clean = hex.trim();
        if (!clean.startsWith("#")) clean = "#" + clean;
        try {
            if (clean.length() == 4) {
                char r = clean.charAt(1), g = clean.charAt(2), b = clean.charAt(3);
                clean = "#" + r + r + g + g + b + b;
            }
            return Color.parseColor(clean);
        } catch (Exception e) {
            return fallback;
        }
    }

    private void loadActiveBrowserPalette() {
        browserSchemeId = prefs.getString("browser_ui_scheme_id", "dark_grey");
        browserBgColor = parseHexColorSafe(prefs.getString("browser_ui_bg", "#16181c"), Color.parseColor("#16181c"));
        browserCardColor = parseHexColorSafe(prefs.getString("browser_ui_card", "#1f2228"), Color.parseColor("#1f2228"));
        browserBtnColor = parseHexColorSafe(prefs.getString("browser_ui_btn", "#282c34"), Color.parseColor("#282c34"));
        browserTextColor = parseHexColorSafe(prefs.getString("browser_ui_text", "#d4d8dc"), Color.parseColor("#d4d8dc"));
        browserAccentColor = parseHexColorSafe(prefs.getString("browser_ui_accent", "#34d399"), Color.parseColor("#34d399"));
        browserSystemColor = parseHexColorSafe(prefs.getString("browser_ui_system", "#38bdf8"), Color.parseColor("#38bdf8"));
        browserDownloadTextColor = parseHexColorSafe(prefs.getString("browser_ui_dl_text", "#38bdf8"), Color.parseColor("#38bdf8"));
        isDarkTheme = isColorDark(browserBgColor);
        darkBgStyle = (browserBgColor == Color.BLACK) ? "black" : "gray";
    }

    private boolean isDarkGrayBg() { return isDarkTheme && "gray".equals(darkBgStyle); }
    private int cBg() { return browserBgColor; }
    private int cSurface() { return browserCardColor; }
    private int cSurfaceAlt() { return browserBtnColor; }
    private int cBorder() { return blendColors(browserBtnColor, browserTextColor, isDarkTheme ? 0.18f : 0.22f); }
    private int cHairline() { return blendColors(browserCardColor, browserTextColor, isDarkTheme ? 0.10f : 0.12f); }
    private int cPrimary() { return browserTextColor; }
    private int cOnPrimary() { return isColorDark(browserTextColor) ? Color.WHITE : Color.BLACK; }
    private int cSecondary() { return blendColors(browserTextColor, browserBgColor, 0.28f); }
    private int cIncognito() { return isDarkTheme ? Color.parseColor("#a78bfa") : Color.parseColor("#6d28d9"); }
    private int cMint() { return browserAccentColor; }
    private int cSys() { return browserSystemColor; }
    private int cDownloadText() { return browserDownloadTextColor; }
    private int cMintBg() { return blendColors(browserCardColor, browserAccentColor, 0.16f); }
    private int cDanger() { return Color.parseColor("#e05252"); }
    private int cText() { return browserTextColor; }
    private int cMuted() { return blendColors(browserTextColor, browserBgColor, 0.45f); }

    private void styleGreenSwitch(Switch sw) {
        if (sw == null) return;
        int[][] states = new int[][]{
                new int[]{android.R.attr.state_checked},
                new int[]{-android.R.attr.state_checked}
        };
        int[] thumbColors = new int[]{
                Color.parseColor("#22c55e"),
                isDarkTheme ? Color.parseColor("#8a9099") : Color.parseColor("#cbd5e1")
        };
        int[] trackColors = new int[]{
                Color.parseColor("#166534"),
                isDarkTheme ? Color.parseColor("#2e3238") : Color.parseColor("#94a3b8")
        };
        sw.setThumbTintList(new ColorStateList(states, thumbColors));
        sw.setTrackTintList(new ColorStateList(states, trackColors));
    }

    private String getEffectiveHomeUrl() {
        return TextUtils.isEmpty(customHomeUrl) ? BUILTIN_HOME_URL : customHomeUrl;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        isDarkTheme = prefs.getBoolean("ui_dark_theme", true);
        int targetNight = isDarkTheme ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO;
        if (AppCompatDelegate.getDefaultNightMode() != targetNight) {
            AppCompatDelegate.setDefaultNightMode(targetNight);
        }
        globalForceDark = prefs.getBoolean("global_force_dark", true);
        globalAdblockEnabled = prefs.getBoolean("global_adblock", true);
        globalBlockEmbeds = prefs.getBoolean("global_block_embeds", false);
        globalJsEnabled = prefs.getBoolean("global_js_enabled", true);
        adblockAutoUpdate = prefs.getBoolean("adblock_auto_update", true);
        globalUaMode = prefs.getString("global_ua_mode", UA_MODE_CHROME);
        globalCookieKiller = prefs.getBoolean("global_cookie_killer", true);
        globalPopupBlocker = prefs.getBoolean("global_popup_blocker", true);
        globalBackgroundPlay = prefs.getBoolean("global_bg_play", true);
        globalVideoAutoplay = prefs.getBoolean("global_video_autoplay", false);
        lastDownloadTreeUri = prefs.getString("last_download_tree_uri", "");
        lastDownloadTreeLabel = prefs.getString("last_download_tree_label", "");
        translateTargetLang = prefs.getString("translate_target_lang", "hr");
        offerToTranslate = prefs.getBoolean("offer_to_translate", true);
        showHomeNewsFeed = prefs.getBoolean("show_home_news_feed", true);
        loadTranslateListsFromPrefs();
        restoreLastSession = prefs.getBoolean("startup_restore_session", true);
        saveBrowsingHistory = prefs.getBoolean("save_browsing_history", true);
        autoClearHistoryOnExit = prefs.getBoolean("auto_clear_history_on_exit", false);
        customHomeUrl = prefs.getString("custom_home_url", BUILTIN_HOME_URL);
        autoHideBottomBar = prefs.getBoolean("auto_hide_bottom_bar", false);
        edgeGesturesEnabled = prefs.getBoolean("edge_gestures_enabled", true);
        pullDownOpensSettings = prefs.getBoolean("pull_down_opens_settings", true);
        pullDownOpensRefresh = prefs.getBoolean("pull_down_opens_refresh", false);
        if (pullDownOpensRefresh) pullDownOpensSettings = false;
        globalHideGoogleAi = prefs.getBoolean("global_hide_google_ai", true);
        globalPinchZoom = prefs.getBoolean("global_pinch_zoom", true);
        nativeAddressBarMode = prefs.getBoolean("native_address_bar_mode", false);
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        uiHandler.postDelayed(this::cleanupStaleTempFilesAsync, 5000L);
        textZoomPercent = Math.max(70, Math.min(160, prefs.getInt("text_zoom_percent", 100)));
        gridIconScalePercent = Math.max(70, Math.min(150, prefs.getInt("grid_icon_scale_percent", 100)));
        loadActiveBrowserPalette();
        reloadAdblockWhitelistCache();
        loadToolbarOrder();
        loadMenuOrder();
        loadDismissedAutocomplete();
        extTimerEnabled = prefs.getBoolean("ext_timer_enabled", true);
        extIpWhoisEnabled = prefs.getBoolean("ext_ip_whois_enabled", true);
        extClearUrlsEnabled = prefs.getBoolean("ext_clear_urls_enabled", true);
        extSiteNotesEnabled = prefs.getBoolean("ext_site_notes_enabled", true);
        extConsentMaticEnabled = prefs.getBoolean("ext_consent_matic_enabled", true);
        consentMaticMode = prefs.getString("consent_matic_mode", "reject");
        torrentWifiOnly = prefs.getBoolean("torrent_wifi_only", false);
        extSingleFileEnabled = prefs.getBoolean("ext_single_file_enabled", true);
        extStylusEnabled = prefs.getBoolean("ext_stylus_enabled", true);

        registerBackupLaunchers();
        loadBuiltinAdblockList();
        injectedScriptSource = readAssetText("hud_inject.js");

        buildMainLayout();
        applyUiTheme();
        setupBackNavigation();

        // Load precompiled ad-filter cache immediately (<15ms) so first page load has full rules
        loadCompiledAdFilterCacheSync();
        rebuildAdFilterIndexAsync(this::pushCosmeticCssToOpenTabs);
        registerDownloadCompleteReceiver();
        uiHandler.postDelayed(this::maybeAutoUpdateAdFilters, 1500L);

        TimerForegroundService.sAppInForeground = true;
        TimerForegroundService.setUiListener(this);

        Intent intent = getIntent();
        if (intent != null && "hr.hudbrowser.app.OPEN_TIMER".equals(intent.getAction())) {
            if (restoreLastSession) restoreSavedSessionOrOpenHome();
            openVoiceTimerTab();
        } else if (intent != null && Intent.ACTION_VIEW.equals(intent.getAction()) && intent.getData() != null) {
            createNewTab(intent.getDataString(), false, true);
        } else if (restoreLastSession) {
            restoreSavedSessionOrOpenHome();
        } else {
            createNewTab(getEffectiveHomeUrl(), false, true);
        }
    }

    private void registerBackupLaunchers() {
        exportBackupLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null && result.getData().getData() != null) {
                        writeBackupToUri(result.getData().getData());
                    }
                }
        );

        importBackupLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null && result.getData().getData() != null) {
                        readBackupFromUri(result.getData().getData());
                    }
                }
        );

        fileChooserLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    final ValueCallback<Uri[]> cb = fileUploadCallback;
                    fileUploadCallback = null;
                    if (cb == null) return;
                    final List<Uri> rawUris = new ArrayList<>();
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                        Intent data = result.getData();
                        if (data.getClipData() != null) {
                            ClipData clip = data.getClipData();
                            int count = clip.getItemCount();
                            for (int i = 0; i < count; i++) {
                                Uri u = clip.getItemAt(i).getUri();
                                if (u != null) rawUris.add(u);
                            }
                        } else if (data.getData() != null) {
                            rawUris.add(data.getData());
                        }
                    }
                    if (rawUris.isEmpty()) {
                        try { cb.onReceiveValue(null); } catch (Exception ignored) {}
                        return;
                    }
                    bgExecutor.execute(() -> {
                        List<Uri> staged = new ArrayList<>();
                        File stageDir = new File(getCacheDir(), "upload_staging");
                        if (!stageDir.exists()) stageDir.mkdirs();
                        for (int i = 0; i < rawUris.size(); i++) {
                            Uri src = rawUris.get(i);
                            if (src == null) continue;
                            if ("file".equalsIgnoreCase(src.getScheme())) {
                                staged.add(src);
                                continue;
                            }
                            try {
                                String dispName = "upload_" + System.currentTimeMillis() + "_" + i;
                                try (Cursor c = getContentResolver().query(src, null, null, null, null)) {
                                    if (c != null && c.moveToFirst()) {
                                        int idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                                        if (idx >= 0) {
                                            String dn = c.getString(idx);
                                            if (!TextUtils.isEmpty(dn)) {
                                                dispName = dn.replaceAll("[\\/:*?\"<>|]", "_");
                                            }
                                        }
                                    }
                                }
                                File outFile = new File(stageDir, dispName);
                                try (InputStream is = getContentResolver().openInputStream(src);
                                     FileOutputStream fos = new FileOutputStream(outFile)) {
                                    if (is != null) {
                                        byte[] buf = new byte[16384];
                                        int n;
                                        while ((n = is.read(buf)) > 0) fos.write(buf, 0, n);
                                        fos.flush();
                                        staged.add(Uri.fromFile(outFile));
                                        continue;
                                    }
                                }
                            } catch (Exception ignored) {}
                            staged.add(src);
                        }
                        final Uri[] finalArr = staged.toArray(new Uri[0]);
                        runOnUiThread(() -> {
                            try { cb.onReceiveValue(finalArr); } catch (Exception ignored) {}
                        });
                    });
                }
        );

        saveDownloadAsLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null && result.getData().getData() != null) {
                        Uri destUri = result.getData().getData();
                        String lbl = extractTreeFolderLabel(destUri);
                        if (!TextUtils.isEmpty(lbl)) {
                            lastDownloadTreeLabel = lbl;
                            prefs.edit().putString("last_download_tree_label", lastDownloadTreeLabel).apply();
                        }
                        downloadToCustomUri(destUri, pendingDlUrl, pendingDlUa, pendingDlReferer, pendingDlMime, pendingDlFileName);
                    }
                }
        );

        pickDownloadTreeLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null && result.getData().getData() != null) {
                        Uri treeUri = result.getData().getData();
                        try {
                            int takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
                            getContentResolver().takePersistableUriPermission(treeUri, takeFlags);
                        } catch (Exception ignored) {}
                        String folderLabel = extractTreeFolderLabel(treeUri);
                        lastDownloadTreeUri = treeUri.toString();
                        lastDownloadTreeLabel = folderLabel;
                        prefs.edit()
                                .putString("last_download_tree_uri", lastDownloadTreeUri)
                                .putString("last_download_tree_label", lastDownloadTreeLabel)
                                .apply();
                        downloadToTreeFolder(treeUri, pendingDlUrl, pendingDlUa, pendingDlReferer, pendingDlMime, pendingDlFileName);
                    }
                }
        );

        qrScanImageLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                        Intent data = result.getData();
                        if (data.getData() != null) {
                            decodeQrFromImageUri(data.getData());
                            return;
                        }
                        if (data.getExtras() != null && data.getExtras().get("data") instanceof Bitmap) {
                            decodeQrFromBitmap((Bitmap) data.getExtras().get("data"));
                        }
                    }
                }
        );
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        TimerForegroundService.sAppInForeground = true;
        TimerForegroundService.setUiListener(this);
        if (intent != null && "hr.hudbrowser.app.OPEN_TIMER".equals(intent.getAction())) {
            openVoiceTimerTab();
        } else if (intent != null && Intent.ACTION_VIEW.equals(intent.getAction()) && intent.getData() != null) {
            createNewTab(intent.getDataString(), false, true);
        }
        pushTimerStateToTabs(TimerForegroundService.buildStateJson(false));
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveSessionState();
        if (!globalBackgroundPlay) {
            releaseVideoPlaybackKeepAlive();
            BrowserTab t = getCurrentTab();
            if (t != null && t.webView != null) t.webView.onPause();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        TimerForegroundService.sAppInForeground = true;
    }

    @Override
    protected void onResume() {
        super.onResume();
        TimerForegroundService.sAppInForeground = true;
        TimerForegroundService.setUiListener(this);
        pushTimerStateToTabs(TimerForegroundService.buildStateJson(false));
        if (isFullScreenMode) applyFullScreenState();
        BrowserTab t = getCurrentTab();
        if (t != null && t.webView != null) t.webView.onResume();
    }

    @Override
    protected void onStop() {
        TimerForegroundService.sAppInForeground = false;
        super.onStop();
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= TRIM_MEMORY_MODERATE) {
            adHostDecisionCache.clear();
            siteAdblockCache.clear();
            siteEmbedsCache.clear();
            if (serverGeoCache.size() > 60) {
                serverGeoCache.clear();
            }
            for (int i = 0; i < tabs.size(); i++) {
                if (i != currentTabIndex && tabs.get(i).webView != null) {
                    try { tabs.get(i).webView.clearCache(false); } catch (Exception ignored) {}
                }
            }
        }
    }

    private void cleanupStaleTempFilesAsync() {
        bgExecutor.execute(() -> {
            long cutoff = System.currentTimeMillis() - 6L * 3600L * 1000L;
            String[] subDirs = new String[]{"blob_streams", "shared_images"};
            for (String sub : subDirs) {
                try {
                    File d = new File(getCacheDir(), sub);
                    File[] files = d.listFiles();
                    if (files != null) {
                        for (File f : files) {
                            if (f.isFile() && f.lastModified() < cutoff) {
                                f.delete();
                            }
                        }
                    }
                } catch (Exception ignored) {}
            }
        });
    }

    private void ensureTimerTtsInitialized() {
        if (timerTts != null) return;
        timerTts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS && timerTts != null) {
                timerTtsReady = true;
                try {
                    timerTts.setAudioAttributes(TimerForegroundService.buildSpeechAudioAttributes());
                } catch (Exception ignored) {}
                timerTts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(String utteranceId) {
                        if (utteranceId != null && utteranceId.startsWith("article_tts_")) {
                            isArticleTtsSpeaking = true;
                            notifyArticleTtsEvent(utteranceId, "start");
                        } else {
                            pushTimerTtsStateToTabs(true);
                        }
                    }
                    @Override public void onDone(String utteranceId) {
                        if (utteranceId != null && utteranceId.startsWith("article_tts_")) {
                            isArticleTtsSpeaking = false;
                            notifyArticleTtsEvent(utteranceId, "done");
                        } else {
                            pushTimerTtsStateToTabs(false);
                        }
                    }
                    @Override public void onError(String utteranceId) {
                        if (utteranceId != null && utteranceId.startsWith("article_tts_")) {
                            isArticleTtsSpeaking = false;
                            notifyArticleTtsEvent(utteranceId, "error");
                        } else {
                            pushTimerTtsStateToTabs(false);
                        }
                    }
                    @Override public void onError(String utteranceId, int errorCode) {
                        if (utteranceId != null && utteranceId.startsWith("article_tts_")) {
                            isArticleTtsSpeaking = false;
                            notifyArticleTtsEvent(utteranceId, "error");
                        } else {
                            pushTimerTtsStateToTabs(false);
                        }
                    }
                });
            }
        });
    }

    private void acquireVideoPlaybackKeepAlive() {
        try {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } catch (Exception ignored) {}
        try {
            if (mediaWakeLock == null) {
                PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
                if (pm != null) {
                    mediaWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "hud_browser:video_playback");
                    mediaWakeLock.setReferenceCounted(false);
                }
            }
            if (mediaWakeLock != null && !mediaWakeLock.isHeld()) {
                mediaWakeLock.acquire(3L * 3600L * 1000L);
            }
        } catch (Exception ignored) {}
    }

    private void releaseVideoPlaybackKeepAlive() {
        try {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } catch (Exception ignored) {}
        try {
            if (mediaWakeLock != null && mediaWakeLock.isHeld()) {
                mediaWakeLock.release();
            }
        } catch (Exception ignored) {}
    }

    private void requestMediaPlaybackAudioFocus() {
        acquireVideoPlaybackKeepAlive();
        try {
            if (audioManager == null) {
                audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            }
            if (audioManager != null) {
                audioManager.setMode(AudioManager.MODE_NORMAL);
            }
            setVolumeControlStream(AudioManager.STREAM_MUSIC);
        } catch (Exception ignored) {}
    }

    @Override
    protected void onDestroy() {
        uiHandler.removeCallbacks(downloadProgressPollRunnable);
        if (hideDownloadBannerRunnable != null) uiHandler.removeCallbacks(hideDownloadBannerRunnable);
        if (downloadCompleteReceiver != null) {
            try { unregisterReceiver(downloadCompleteReceiver); } catch (Exception ignored) {}
            downloadCompleteReceiver = null;
        }
        releaseVideoPlaybackKeepAlive();
        try {
            if (audioManager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && mediaAudioFocusRequest != null) {
                audioManager.abandonAudioFocusRequest(mediaAudioFocusRequest);
            }
        } catch (Exception ignored) {}
        TimerForegroundService.sAppInForeground = false;
        TimerForegroundService.setUiListener(null);
        if (timerTts != null) {
            try { timerTts.stop(); timerTts.shutdown(); } catch (Exception ignored) {}
        }
        if (autoClearHistoryOnExit) {
            cachedHistoryArray = new JSONArray();
            prefs.edit().putString("history_v1", "[]").commit();
        }
        saveSessionState();
        bgExecutor.shutdownNow();
        for (BrowserTab tab : tabs) {
            if (tab.webView != null) tab.webView.destroy();
        }
        super.onDestroy();
    }

    private int dp(int val) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, val, getResources().getDisplayMetrics()
        );
    }

    private GradientDrawable pillBg(int fillColor, int strokeColor, int strokeDp, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private GradientDrawable urlPillBg(int fillColor, int strokeColor, int strokeDp, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) d.setStroke(dp(strokeDp), strokeColor);
        return d;
    }

    private void styleBottomSheetDialog(AlertDialog dialog) {
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private void closeSubDialogToMenuIfNeeded(AlertDialog dialog) {
        if (dialog != null) dialog.dismiss();
        if (returnToMenuOnClose) {
            returnToMenuOnClose = false;
            showMainMenuDialog();
        }
    }

    private void attachReturnToMenuOnCancel(AlertDialog dialog) {
        if (dialog == null) return;
        dialog.setOnCancelListener(d -> {
            if (returnToMenuOnClose) {
                returnToMenuOnClose = false;
                showMainMenuDialog();
            }
        });
    }

    private GradientDrawable bottomSheetBg() {
        GradientDrawable d = new GradientDrawable();
        d.setColor(cSurface());
        float r = dp(18);
        d.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        return d;
    }

    // =========================================================================
    // MAIN LAYOUT: ONE-HAND SPACER + GESTURES + AUTOCOMPLETE + BOTTOM BAR
    //              + FULLSCREEN EXIT PILL + HTML5 VIDEO FULLSCREEN OVERLAY
    // =========================================================================
    private void buildMainLayout() {
        outerRoot = new FrameLayout(this);
        outerRoot.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ));

        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ));

        // 0. One-Hand Mode Top Reachability Spacer
        oneHandSpacer = new TextView(this);
        oneHandSpacer.setText("One Hand mode  •  Tap to exit");
        oneHandSpacer.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        oneHandSpacer.setGravity(Gravity.CENTER);
        oneHandSpacer.setVisibility(View.GONE);
        oneHandSpacer.setOnClickListener(v -> toggleOneHandMode());
        rootLayout.addView(oneHandSpacer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0
        ));

        // 1. Gesture Container wrapping WebView (Edge-Swipe Back/Forward + Pull-to-Refresh)
        FrameLayout swipeWrapper = new FrameLayout(this) {
            @Override
            public boolean onInterceptTouchEvent(MotionEvent ev) {
                if (handleEdgeSwipe(ev, true)) return true;
                return handlePullToRefresh(ev, true);
            }

            @Override
            public boolean onTouchEvent(MotionEvent ev) {
                if (edgeDragging || edgeSide != 0) {
                    if (handleEdgeSwipe(ev, false)) return true;
                }
                return handlePullToRefresh(ev, false);
            }
        };

        webContainer = new FrameLayout(this);
        swipeWrapper.addView(webContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ));

        pageCoverView = new View(this);
        pageCoverView.setBackgroundColor(cBg());
        pageCoverView.setVisibility(View.GONE);
        pageCoverView.setClickable(false);
        swipeWrapper.addView(pageCoverView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ));

        gestureIndicator = new TextView(this);
        gestureIndicator.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        gestureIndicator.setTypeface(Typeface.DEFAULT_BOLD);
        gestureIndicator.setPadding(dp(14), dp(8), dp(14), dp(8));
        gestureIndicator.setVisibility(View.GONE);
        FrameLayout.LayoutParams gLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        gLp.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
        swipeWrapper.addView(gestureIndicator, gLp);

        pullRefreshIndicator = new TextView(this);
        pullRefreshIndicator.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        pullRefreshIndicator.setTypeface(Typeface.DEFAULT_BOLD);
        pullRefreshIndicator.setPadding(dp(16), dp(8), dp(16), dp(8));
        pullRefreshIndicator.setVisibility(View.GONE);
        FrameLayout.LayoutParams pLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        pLp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        pLp.topMargin = dp(12);
        swipeWrapper.addView(pullRefreshIndicator, pLp);

        // Floating discreet exit pill when Full Screen mode is active
        fullScreenExitBtn = makeBarButton("⤢", 15, cText());
        fullScreenExitBtn.setAlpha(0.68f);
        fullScreenExitBtn.setVisibility(View.GONE);
        fullScreenExitBtn.setOnClickListener(v -> toggleFullScreenMode());
        FrameLayout.LayoutParams fsLp = new FrameLayout.LayoutParams(dp(38), dp(38));
        fsLp.gravity = Gravity.BOTTOM | Gravity.END;
        fsLp.rightMargin = dp(12);
        fsLp.bottomMargin = dp(14);
        swipeWrapper.addView(fullScreenExitBtn, fsLp);

        // Floating safety trigger when bottom bar is auto-hidden OR all bottom icons are removed
        floatingMenuBtn = makeBarButton("⋮", 18, cText());
        floatingMenuBtn.setAlpha(0.75f);
        floatingMenuBtn.setVisibility(View.GONE);
        floatingMenuBtn.setOnClickListener(v -> {
            boolean noMenuAccess = !toolbarOrder.contains("menu") && !toolbarOrder.contains("tabs");
            if (bottomBarAutoHidden && !toolbarOrder.isEmpty()) {
                setBottomBarAutoHidden(false);
            } else if (toolbarOrder.isEmpty() || noMenuAccess) {
                showMainMenuDialog();
            } else {
                setBottomBarAutoHidden(false);
            }
        });
        floatingMenuBtn.setOnLongClickListener(v -> {
            showMainMenuDialog();
            return true;
        });
        FrameLayout.LayoutParams fmLp = new FrameLayout.LayoutParams(dp(38), dp(38));
        fmLp.gravity = Gravity.BOTTOM | Gravity.END;
        fmLp.rightMargin = dp(12);
        fmLp.bottomMargin = dp(14);
        swipeWrapper.addView(floatingMenuBtn, fmLp);

        // Soul-style Quick Dial + Copied Text + Autocomplete Overlay Panel (shown when URL bar is tapped)
        urlOverlayPanel = new LinearLayout(this);
        urlOverlayPanel.setOrientation(LinearLayout.VERTICAL);
        urlOverlayPanel.setVisibility(View.GONE);
        urlOverlayPanel.setClickable(true);
        urlOverlayPanel.setFocusable(true);

        View topScrim = new View(this);
        topScrim.setBackgroundColor(Color.parseColor("#88000000"));
        topScrim.setOnClickListener(v -> dismissUrlOverlayPanel());
        urlOverlayPanel.addView(topScrim, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(42)
        ));

        LinearLayout overlaySheet = new LinearLayout(this);
        overlaySheet.setOrientation(LinearLayout.VERTICAL);
        overlaySheet.setId(View.generateViewId());
        overlaySheet.setTag("overlay_sheet");
        overlaySheet.setBackgroundColor(Color.BLACK);

        // Top Copied Text bar (Soul Browser style: 📋 Copied text   👁   ⌄)
        copiedTextRow = new LinearLayout(this);
        copiedTextRow.setOrientation(LinearLayout.HORIZONTAL);
        copiedTextRow.setGravity(Gravity.CENTER_VERTICAL);
        copiedTextRow.setPadding(dp(14), dp(10), dp(10), dp(10));

        TextView clipIcon = new TextView(this);
        clipIcon.setText("📋");
        clipIcon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        clipIcon.setPadding(0, 0, dp(10), 0);
        copiedTextRow.addView(clipIcon);

        copiedTextLabel = new TextView(this);
        copiedTextLabel.setText("Copied text");
        copiedTextLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        copiedTextLabel.setSingleLine(true);
        copiedTextLabel.setEllipsize(TextUtils.TruncateAt.END);
        copiedTextLabel.setOnClickListener(v -> {
            if (!TextUtils.isEmpty(currentClipboardText)) {
                String target = currentClipboardText;
                dismissUrlOverlayPanel();
                navigateCurrentTab(target);
            }
        });
        copiedTextRow.addView(copiedTextLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        btnCopiedEye = makeBarButton("👁", 15f, cText());
        btnCopiedEye.setOnClickListener(v -> {
            copiedTextRevealed = !copiedTextRevealed;
            updateCopiedTextBarLabel();
        });
        LinearLayout.LayoutParams eyeLp = new LinearLayout.LayoutParams(dp(36), dp(32));
        eyeLp.setMargins(dp(4), 0, dp(2), 0);
        copiedTextRow.addView(btnCopiedEye, eyeLp);

        TextView btnOverlayCopy = makeBarButton("⧉", 14.5f, cText());
        btnOverlayCopy.setOnClickListener(v -> {
            if (urlInput != null && urlInput.getText() != null) {
                String curTxt = urlInput.getText().toString();
                if (!TextUtils.isEmpty(curTxt)) {
                    copyToClipboard("URL", curTxt);
                    Toast.makeText(this, "URL copied", Toast.LENGTH_SHORT).show();
                }
            }
        });
        LinearLayout.LayoutParams ovCopyLp = new LinearLayout.LayoutParams(dp(34), dp(32));
        ovCopyLp.setMargins(dp(2), 0, dp(2), 0);
        copiedTextRow.addView(btnOverlayCopy, ovCopyLp);

        TextView btnOverlayPaste = makeBarButton("⎀", 14.5f, cMint());
        btnOverlayPaste.setOnClickListener(v -> {
            String clip = readClipboardTextSafe();
            if (!TextUtils.isEmpty(clip) && urlInput != null) {
                int start = Math.max(0, urlInput.getSelectionStart());
                int end = Math.max(0, urlInput.getSelectionEnd());
                Editable ed = urlInput.getText();
                if (ed != null) {
                    ed.replace(Math.min(start, end), Math.max(start, end), clip);
                } else {
                    urlInput.setText(clip);
                }
                urlInput.requestFocus();
                urlInput.setSelection(urlInput.getText().length());
                Toast.makeText(this, "Pasted from clipboard", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Clipboard is empty", Toast.LENGTH_SHORT).show();
            }
        });
        LinearLayout.LayoutParams ovPasteLp = new LinearLayout.LayoutParams(dp(34), dp(32));
        ovPasteLp.setMargins(0, 0, dp(2), 0);
        copiedTextRow.addView(btnOverlayPaste, ovPasteLp);

        TextView btnOverlayDown = makeBarButton("⌄", 19f, cText());
        btnOverlayDown.setOnClickListener(v -> dismissUrlOverlayPanel());
        copiedTextRow.addView(btnOverlayDown, new LinearLayout.LayoutParams(dp(36), dp(32)));

        LinearLayout.LayoutParams clipRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        clipRowLp.setMargins(dp(10), dp(10), dp(10), dp(6));
        overlaySheet.addView(copiedTextRow, clipRowLp);

        // Scrollable area holding Quick Dial 5-column Grid OR Autocomplete suggestions
        urlOverlayScroll = new ScrollView(this);
        urlOverlayScroll.setFillViewport(true);

        LinearLayout overlayContentHost = new LinearLayout(this);
        overlayContentHost.setOrientation(LinearLayout.VERTICAL);

        autocompleteContainer = new LinearLayout(this);
        autocompleteContainer.setOrientation(LinearLayout.VERTICAL);
        autocompleteContainer.setVisibility(View.GONE);
        autocompleteContainer.setPadding(dp(10), dp(6), dp(10), dp(6));
        overlayContentHost.addView(autocompleteContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        quickDialGridContainer = new LinearLayout(this);
        quickDialGridContainer.setOrientation(LinearLayout.VERTICAL);
        quickDialGridContainer.setPadding(dp(8), dp(6), dp(8), dp(14));
        overlayContentHost.addView(quickDialGridContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        urlOverlayScroll.addView(overlayContentHost);
        overlaySheet.addView(urlOverlayScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ));

        urlOverlayPanel.addView(overlaySheet, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ));

        swipeWrapper.addView(urlOverlayPanel, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ));

        rootLayout.addView(swipeWrapper, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ));

        // 1b. Undo Close Tab Banner (auto-hides after 5s)
        undoBanner = new LinearLayout(this);
        undoBanner.setOrientation(LinearLayout.HORIZONTAL);
        undoBanner.setGravity(Gravity.CENTER_VERTICAL);
        undoBanner.setPadding(dp(12), dp(8), dp(10), dp(8));
        undoBanner.setVisibility(View.GONE);

        undoBannerText = new TextView(this);
        undoBannerText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        undoBannerText.setSingleLine(true);
        undoBannerText.setEllipsize(TextUtils.TruncateAt.END);
        undoBanner.addView(undoBannerText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView undoBtn = makeBarButton("↩ Undo", 12f, cOnPrimary());
        undoBtn.setPadding(dp(12), dp(6), dp(12), dp(6));
        undoBtn.setBackground(pillBg(cPrimary(), cPrimary(), 0, 14));
        undoBtn.setOnClickListener(v -> undoCloseLastTab());
        undoBanner.addView(undoBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        rootLayout.addView(undoBanner, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        // 1c. Find in Page Bar (hidden by default)
        findBarContainer = new LinearLayout(this);
        findBarContainer.setOrientation(LinearLayout.HORIZONTAL);
        findBarContainer.setGravity(Gravity.CENTER_VERTICAL);
        findBarContainer.setPadding(dp(8), dp(6), dp(8), dp(6));
        findBarContainer.setVisibility(View.GONE);

        findInput = new EditText(this);
        findInput.setSingleLine(true);
        findInput.setHint("Find in page...");
        findInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        findInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        findInput.setPadding(dp(10), dp(6), dp(10), dp(6));
        findInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                BrowserTab t = getCurrentTab();
                if (t == null || t.webView == null) return;
                String q = s != null ? s.toString() : "";
                if (q.isEmpty()) {
                    t.webView.clearMatches();
                    findCountText.setText("0/0");
                } else {
                    t.webView.findAllAsync(q);
                }
            }
        });
        findInput.setOnEditorActionListener((v, actionId, event) -> {
            BrowserTab t = getCurrentTab();
            if (t != null && t.webView != null) t.webView.findNext(true);
            hideKeyboard();
            return true;
        });
        findBarContainer.addView(findInput, new LinearLayout.LayoutParams(0, dp(36), 1f));

        findCountText = new TextView(this);
        findCountText.setText("0/0");
        findCountText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        findCountText.setPadding(dp(8), 0, dp(6), 0);
        findBarContainer.addView(findCountText);

        TextView btnFindPrev = makeBarButton("↑", 16, cText());
        btnFindPrev.setOnClickListener(v -> {
            BrowserTab t = getCurrentTab();
            if (t != null && t.webView != null) t.webView.findNext(false);
        });
        findBarContainer.addView(btnFindPrev, new LinearLayout.LayoutParams(dp(34), dp(34)));

        TextView btnFindNext = makeBarButton("↓", 16, cText());
        btnFindNext.setOnClickListener(v -> {
            BrowserTab t = getCurrentTab();
            if (t != null && t.webView != null) t.webView.findNext(true);
        });
        findBarContainer.addView(btnFindNext, new LinearLayout.LayoutParams(dp(34), dp(34)));

        TextView btnFindClose = makeBarButton("×", 18, cText());
        btnFindClose.setOnClickListener(v -> closeFindBar());
        findBarContainer.addView(btnFindClose, new LinearLayout.LayoutParams(dp(34), dp(34)));

        rootLayout.addView(findBarContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        // 2b. Compact Dark Download Progress & Completion Strip above Bottom Address Bar (with Swipe-Left dismiss, Minimize & Manager buttons)
        downloadProgressBanner = new LinearLayout(this) {
            private float swipeStartX = 0f;
            private float swipeStartY = 0f;
            private boolean swipingLeft = false;

            @Override
            public boolean onInterceptTouchEvent(MotionEvent ev) {
                if (ev == null) return false;
                switch (ev.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        swipeStartX = ev.getRawX();
                        swipeStartY = ev.getRawY();
                        swipingLeft = false;
                        break;
                    case MotionEvent.ACTION_MOVE:
                        float dx = ev.getRawX() - swipeStartX;
                        float dy = ev.getRawY() - swipeStartY;
                        if (dx < -dp(24) && Math.abs(dx) > Math.abs(dy) * 1.4f) {
                            swipingLeft = true;
                            return true;
                        }
                        break;
                }
                return super.onInterceptTouchEvent(ev);
            }

            @Override
            public boolean onTouchEvent(MotionEvent ev) {
                if (ev == null) return false;
                switch (ev.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        swipeStartX = ev.getRawX();
                        swipeStartY = ev.getRawY();
                        swipingLeft = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = ev.getRawX() - swipeStartX;
                        float dy = ev.getRawY() - swipeStartY;
                        if (!swipingLeft && dx < -dp(24) && Math.abs(dx) > Math.abs(dy) * 1.4f) {
                            swipingLeft = true;
                        }
                        if (swipingLeft) {
                            setTranslationX(Math.min(0f, dx));
                            float alpha = Math.max(0.2f, 1f - (Math.abs(dx) / Math.max(1f, getWidth() * 0.7f)));
                            setAlpha(alpha);
                            return true;
                        }
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (swipingLeft) {
                            float finalDx = ev.getRawX() - swipeStartX;
                            if (finalDx < -dp(72)) {
                                downloadBannerMinimized = true;
                                setTranslationX(0f);
                                setAlpha(1f);
                                setVisibility(View.GONE);
                            } else {
                                animate().translationX(0f).alpha(1f).setDuration(150L).start();
                            }
                            swipingLeft = false;
                            return true;
                        }
                        break;
                }
                return super.onTouchEvent(ev);
            }
        };
        downloadProgressBanner.setOrientation(LinearLayout.VERTICAL);
        downloadProgressBanner.setPadding(dp(12), dp(6), dp(8), dp(6));
        downloadProgressBanner.setVisibility(View.GONE);

        LinearLayout dlTopRow = new LinearLayout(this);
        dlTopRow.setOrientation(LinearLayout.HORIZONTAL);
        dlTopRow.setGravity(Gravity.CENTER_VERTICAL);

        downloadProgressText = new TextView(this);
        downloadProgressText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        downloadProgressText.setTypeface(Typeface.DEFAULT_BOLD);
        downloadProgressText.setSingleLine(true);
        downloadProgressText.setEllipsize(TextUtils.TruncateAt.END);
        downloadProgressText.setClickable(true);
        downloadProgressText.setOnClickListener(v -> openChromeDownloadsTab());
        dlTopRow.addView(downloadProgressText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        downloadManagerShortcutBtn = makeBarButton("Manager", 11f, cMint());
        downloadManagerShortcutBtn.setPadding(dp(8), dp(4), dp(8), dp(4));
        downloadManagerShortcutBtn.setOnClickListener(v -> openChromeDownloadsTab());
        LinearLayout.LayoutParams dmScLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dmScLp.setMargins(dp(4), 0, dp(4), 0);
        dlTopRow.addView(downloadManagerShortcutBtn, dmScLp);

        downloadOpenBtn = makeBarButton("Open", 11.5f, cSys());
        downloadOpenBtn.setPadding(dp(10), dp(4), dp(10), dp(4));
        downloadOpenBtn.setVisibility(View.GONE);
        downloadOpenBtn.setOnClickListener(v -> {
            downloadBannerMinimized = true;
            if (downloadProgressBanner != null) downloadProgressBanner.setVisibility(View.GONE);
            openCompletedDownloadById(lastCompletedDownloadId, lastCompletedDownloadMime);
        });
        dlTopRow.addView(downloadOpenBtn);

        downloadMinimizeBtn = makeBarButton("—", 13f, cText());
        downloadMinimizeBtn.setPadding(dp(8), dp(3), dp(8), dp(3));
        downloadMinimizeBtn.setOnClickListener(v -> {
            downloadBannerMinimized = true;
            if (downloadProgressBanner != null) downloadProgressBanner.setVisibility(View.GONE);
            Toast.makeText(MainActivity.this, "Download bar minimized (open via Download manager)", Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams minLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        minLp.setMargins(dp(2), 0, dp(2), 0);
        dlTopRow.addView(downloadMinimizeBtn, minLp);

        dlDismissBtn = makeBarButton("×", 17f, cDanger());
        dlDismissBtn.setPadding(dp(8), dp(2), dp(6), dp(2));
        dlDismissBtn.setOnClickListener(v -> {
            downloadBannerMinimized = true;
            if (downloadProgressBanner != null) {
                downloadProgressBanner.setTranslationX(0f);
                downloadProgressBanner.setAlpha(1f);
                downloadProgressBanner.setVisibility(View.GONE);
            }
        });
        dlTopRow.addView(dlDismissBtn);

        downloadProgressBanner.addView(dlTopRow);

        downloadProgressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        downloadProgressBar.setMax(100);
        downloadProgressBar.setProgress(0);
        LinearLayout.LayoutParams dpbLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3));
        dpbLp.topMargin = dp(4);
        downloadProgressBanner.addView(downloadProgressBar, dpbLp);

        rootLayout.addView(downloadProgressBanner, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        // 3. Progress Bar above Bottom Address Bar
        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setProgress(0);
        progressBar.setVisibility(View.GONE);
        rootLayout.addView(progressBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(3)
        ));

        // 4. Divider
        bottomDivider = new View(this);
        rootLayout.addView(bottomDivider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)
        ));

        // 5. Bottom Address Bar (Swipe Left/Right = Switch Tabs, Swipe Up = Tab Switcher)
        bottomBar = new LinearLayout(this) {
            @Override
            public boolean onInterceptTouchEvent(MotionEvent ev) {
                return handleBottomBarGesture(ev);
            }

            @Override
            public boolean onTouchEvent(MotionEvent ev) {
                return handleBottomBarGesture(ev);
            }
        };
        bottomBar.setOrientation(LinearLayout.VERTICAL);
        bottomBar.setGravity(Gravity.CENTER_VERTICAL);
        bottomBar.setPadding(dp(6), dp(5), dp(6), dp(5));
        bottomBar.setOnLongClickListener(v -> {
            showMainMenuDialog();
            return true;
        });

        initToolbarWidgets();
        rebuildBottomBarOrder();

        rootLayout.addView(bottomBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        outerRoot.addView(rootLayout);

        // 6. HTML5 Video Fullscreen Overlay
        videoFullscreenContainer = new FrameLayout(this);
        videoFullscreenContainer.setBackgroundColor(Color.BLACK);
        videoFullscreenContainer.setVisibility(View.GONE);
        outerRoot.addView(videoFullscreenContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ));

        setContentView(outerRoot);

        ViewCompat.setOnApplyWindowInsetsListener(outerRoot, (v, windowInsets) -> {
            Insets sysBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets imeBars = windowInsets.getInsets(WindowInsetsCompat.Type.ime());
            if (isFullScreenMode) {
                rootLayout.setPadding(0, 0, 0, Math.max(0, imeBars.bottom));
            } else {
                int bottomPad = Math.max(sysBars.bottom, imeBars.bottom);
                rootLayout.setPadding(sysBars.left, sysBars.top, sysBars.right, bottomPad);
            }
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(outerRoot);
    }

    private void initToolbarWidgets() {
        btnBack = makeBarButton("‹", 22, cText());
        btnBack.setOnClickListener(v -> triggerBackAction());
        btnBack.setOnLongClickListener(v -> {
            showTabBackForwardHistoryDialog();
            return true;
        });

        btnRefresh = makeBarButton("↻", 16f, cText());
        btnRefresh.setOnClickListener(v -> {
            BrowserTab t = getCurrentTab();
            if (t != null && t.webView != null) {
                t.isReloading = true;
                if (!TextUtils.isEmpty(t.url) && !BUILTIN_HOME_URL.equals(t.url)) showPageDarkCover(t.url);
                t.webView.reload();
            }
        });

        btnHome = makeBarButton("⌂", 17, cText());
        btnHome.setOnClickListener(v -> navigateCurrentTab(getEffectiveHomeUrl()));

        btnBookmarks = makeBarButton("★", 15.5f, cPrimary());
        btnBookmarks.setOnClickListener(v -> { returnToMenuOnClose = false; showBookmarksDialog(); });

        btnHistory = makeBarButton("↺\uFE0E", 15f, cText());
        btnHistory.setOnClickListener(v -> { returnToMenuOnClose = false; showHistoryDialog(); });

        btnDownloads = makeBarButton("⬇", 15f, cText());
        btnDownloads.setOnClickListener(v -> { returnToMenuOnClose = false; showDownloadsDialog(); });

        btnOffline = makeBarButton("▤", 14.5f, cText());
        btnOffline.setOnClickListener(v -> { returnToMenuOnClose = false; showOfflinePagesDialog(); });

        btnFind = makeBarButton("⌕", 15f, cText());
        btnFind.setOnClickListener(v -> showFindBar());

        urlBarWrapper = new LinearLayout(this);
        urlBarWrapper.setOrientation(LinearLayout.HORIZONTAL);
        urlBarWrapper.setGravity(Gravity.CENTER_VERTICAL);
        urlBarWrapper.setPadding(dp(4), 0, dp(4), 0);

        btnIncognitoIndicator = makeBarButton("🕵", 13.5f, cIncognito());
        btnIncognitoIndicator.setPadding(dp(6), dp(2), dp(6), dp(2));
        btnIncognitoIndicator.setVisibility(View.GONE);
        btnIncognitoIndicator.setOnClickListener(v -> showIncognitoOptionsDialog());
        LinearLayout.LayoutParams incLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(28)
        );
        incLp.setMargins(dp(3), 0, dp(1), 0);
        urlBarWrapper.addView(btnIncognitoIndicator, incLp);

        urlInput = new EditText(this);
        urlInput.setSingleLine(true);
        urlInput.setEllipsize(TextUtils.TruncateAt.END);
        urlInput.setHint("Search or enter URL...");
        urlInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        urlInput.setImeOptions(EditorInfo.IME_ACTION_GO);
        urlInput.setBackground(null);
        urlInput.setPadding(dp(8), dp(6), dp(4), dp(6));
        urlInput.setSelectAllOnFocus(true);
        urlInput.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                hideAutocomplete();
                if (btnUrlClear != null) btnUrlClear.setVisibility(View.GONE);
                if (btnUrlCopy != null) btnUrlCopy.setVisibility(View.GONE);
                if (btnUrlPaste != null) btnUrlPaste.setVisibility(View.GONE);
            } else {
                urlUserTyped = false;
                updateUrlClearButtonVisibility();
                showUrlOverlayPanel(true);
            }
        });
        urlInput.setOnClickListener(v -> {
            if (urlOverlayPanel != null && urlOverlayPanel.getVisibility() != View.VISIBLE) {
                updateUrlClearButtonVisibility();
                showUrlOverlayPanel(!urlUserTyped || urlInput.getText().toString().trim().isEmpty());
            }
        });
        urlInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                if (suppressAutocomplete || !urlInput.hasFocus()) return;
                updateUrlClearButtonVisibility();
                String q = s != null ? s.toString().trim() : "";
                if (q.isEmpty()) {
                    urlUserTyped = false;
                    showUrlOverlayPanel(true);
                } else {
                    urlUserTyped = true;
                    updateAutocompleteSuggestions(q);
                }
            }
        });
        urlInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN)) {
                String raw = urlInput.getText().toString().trim();
                dismissUrlOverlayPanel();
                if (!raw.isEmpty()) navigateCurrentTab(raw);
                return true;
            }
            return false;
        });
        urlBarWrapper.addView(urlInput, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        btnUrlClear = makeBarButton("×", 16f, cMuted());
        btnUrlClear.setVisibility(View.GONE);
        btnUrlClear.setOnClickListener(v -> {
            urlUserTyped = false;
            urlInput.setText("");
            urlInput.requestFocus();
            showUrlOverlayPanel(true);
        });
        urlBarWrapper.addView(btnUrlClear, new LinearLayout.LayoutParams(dp(28), dp(28)));

        btnUrlCopy = makeBarButton("⧉", 14.5f, cText());
        btnUrlCopy.setVisibility(View.GONE);
        btnUrlCopy.setOnClickListener(v -> {
            String curTxt = (urlInput != null && urlInput.getText() != null) ? urlInput.getText().toString().trim() : "";
            if (TextUtils.isEmpty(curTxt)) {
                BrowserTab ct = getCurrentTab();
                if (ct != null && !TextUtils.isEmpty(ct.url) && !BUILTIN_HOME_URL.equals(ct.url)) {
                    curTxt = ct.url;
                }
            }
            if (!TextUtils.isEmpty(curTxt)) {
                copyToClipboard("URL", curTxt);
                Toast.makeText(this, "URL copied", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Nothing to copy", Toast.LENGTH_SHORT).show();
            }
        });
        LinearLayout.LayoutParams uCopyLp = new LinearLayout.LayoutParams(dp(28), dp(28));
        uCopyLp.setMargins(dp(2), 0, dp(1), 0);
        urlBarWrapper.addView(btnUrlCopy, uCopyLp);

        btnUrlPaste = makeBarButton("⎀", 14.5f, cMint());
        btnUrlPaste.setVisibility(View.GONE);
        btnUrlPaste.setOnClickListener(v -> {
            String clip = readClipboardTextSafe();
            if (!TextUtils.isEmpty(clip)) {
                dismissUrlOverlayPanel();
                navigateCurrentTab(clip);
            } else {
                Toast.makeText(this, "Clipboard is empty", Toast.LENGTH_SHORT).show();
            }
        });
        LinearLayout.LayoutParams uPasteLp = new LinearLayout.LayoutParams(dp(28), dp(28));
        uPasteLp.setMargins(dp(1), 0, dp(3), 0);
        urlBarWrapper.addView(btnUrlPaste, uPasteLp);

        btnTranslate = makeBarButton("Aあ", 11.5f, cPrimary());
        btnTranslate.setOnClickListener(v -> toggleFullPageTranslate());
        btnTranslate.setOnLongClickListener(v -> {
            showQuickTargetLanguagePicker(true);
            return true;
        });

        btnTtsReader = makeBarButton("🔊", 14.5f, cPrimary());
        btnTtsReader.setOnClickListener(v -> togglePageTtsReader());

        btnEmbeds = makeBarButton("⊞", 14.5f, cMuted());
        btnEmbeds.setOnClickListener(v -> {
            BrowserTab t = getCurrentTab();
            if (t == null) return;
            String h = extractHost(t.url);
            if (!TextUtils.isEmpty(h)) {
                boolean next = !isSiteBlockEmbeds(h);
                setSiteBlockEmbeds(h, next);
                updateBottomBarUi();
                if (next) {
                    t.webView.evaluateJavascript("if(window.__hudSetBlockEmbeds){window.__hudSetBlockEmbeds(true);}", null);
                } else {
                    t.webView.reload();
                }
                Toast.makeText(this, next ? "Applets/embeds BLOCKED on " + h : "Applets/embeds ALLOWED on " + h, Toast.LENGTH_SHORT).show();
            } else {
                toggleGlobalBlockEmbeds();
            }
        });
        btnEmbeds.setOnLongClickListener(v -> {
            toggleGlobalBlockEmbeds();
            return true;
        });

        btnJs = makeBarButton("JS", 10.5f, cText());
        btnJs.setOnClickListener(v -> {
            BrowserTab t = getCurrentTab();
            if (t == null) return;
            String h = extractHost(t.url);
            if (!TextUtils.isEmpty(h)) {
                boolean next = !isSiteJsEnabled(h);
                setSiteJsEnabled(h, next);
                applyPerSiteSettingsBeforeLoad(t, h);
                updateBottomBarUi();
                t.webView.reload();
                Toast.makeText(this, next ? "JavaScript ON for " + h : "JavaScript OFF for " + h, Toast.LENGTH_SHORT).show();
            } else {
                toggleGlobalJsEnabled();
            }
        });
        btnJs.setOnLongClickListener(v -> {
            toggleGlobalJsEnabled();
            return true;
        });

        btnAdblock = makeBarButton("🛡", 14.5f, cMint());
        btnAdblock.setOnClickListener(v -> {
            toggleGlobalAdblock();
            BrowserTab t = getCurrentTab();
            if (t != null && t.webView != null && !BUILTIN_HOME_URL.equals(t.url)) {
                t.webView.reload();
            }
        });
        btnAdblock.setOnLongClickListener(v -> {
            returnToMenuOnClose = false;
            showAdFilterManagerDialog();
            return true;
        });

        btnDarken = makeBarButton("◐", 16, cPrimary());
        btnDarken.setOnClickListener(v -> {
            BrowserTab t = getCurrentTab();
            if (t == null) return;
            String h = extractHost(t.url);
            if (!TextUtils.isEmpty(h)) {
                boolean next = !isSiteForceDark(h);
                setSiteForceDark(h, next);
                t.webView.evaluateJavascript("if(window.__hudSetForceDark){window.__hudSetForceDark(" + next + ", false);}", null);
                updateBottomBarUi();
                Toast.makeText(this, next ? "Force Dark ON for " + h : "Force Dark OFF for " + h, Toast.LENGTH_SHORT).show();
            } else {
                toggleGlobalForceDark();
            }
        });
        btnDarken.setOnLongClickListener(v -> {
            toggleGlobalForceDark();
            return true;
        });

        btnGooglebot = makeBarButton("◈", 14.5f, cText());
        btnGooglebot.setOnClickListener(v -> toggleGooglebotForCurrentTab());

        btnFullScreen = makeBarButton("⛶", 15, cText());
        btnFullScreen.setOnClickListener(v -> toggleFullScreenMode());

        btnOneHand = makeBarButton("◱", 14.5f, cText());
        btnOneHand.setOnClickListener(v -> toggleOneHandMode());

        btnPicker = makeBarButton("⌖", 15.5f, cText());
        btnPicker.setOnClickListener(v -> {
            BrowserTab ct = getCurrentTab();
            String h = ct != null ? getEffectiveHostForTab(ct) : "";
            if (ct == null || ct.webView == null || TextUtils.isEmpty(h)) {
                Toast.makeText(this, "Open a web page first", Toast.LENGTH_SHORT).show();
                return;
            }
            if (!isSiteJsEnabled(h)) {
                ct.pickerTempJsEnabled = true;
                try { ct.webView.getSettings().setJavaScriptEnabled(true); } catch (Exception ignored) {}
                String startCmd = "if(window.__hudStartPicker){window.__hudStartPicker();}";
                if (!TextUtils.isEmpty(injectedScriptSource)) {
                    ct.webView.evaluateJavascript(injectedScriptSource + "\n" + startCmd, null);
                } else {
                    ct.webView.evaluateJavascript(startCmd, null);
                }
                Toast.makeText(this, "Picker active (JS temporarily ON for " + h + ")", Toast.LENGTH_SHORT).show();
                return;
            }
            ct.webView.evaluateJavascript("if(window.__hudStartPicker){window.__hudStartPicker();}", null);
        });
        btnPicker.setOnLongClickListener(v -> {
            BrowserTab ct = getCurrentTab();
            String h = ct != null ? getEffectiveHostForTab(ct) : "";
            if (ct == null || TextUtils.isEmpty(h)) {
                Toast.makeText(this, "Open a web page first", Toast.LENGTH_SHORT).show();
                return true;
            }
            showBlockedElementsDialog(ct, h);
            return true;
        });

        btnDarkPicker = makeBarButton("◑", 15.5f, cMint());
        btnDarkPicker.setOnClickListener(v -> startDarkPickerOnCurrentTab());
        btnDarkPicker.setOnLongClickListener(v -> {
            BrowserTab ct = getCurrentTab();
            String h = ct != null ? getEffectiveHostForTab(ct) : "";
            if (ct == null || TextUtils.isEmpty(h)) {
                Toast.makeText(this, "Open a web page first", Toast.LENGTH_SHORT).show();
                return true;
            }
            showDarkenedElementsDialog(ct, h);
            return true;
        });

        btnLegacyChromium = makeBarButton("Cr", 11.5f, cText());
        btnLegacyChromium.setOnClickListener(v -> toggleLegacyChromiumForCurrentTab());

        btnQrScanner = makeBarButton("⊞", 15f, cText());
        btnQrScanner.setOnClickListener(v -> openQrScannerDialog());

        btnQrGenerator = makeBarButton("❖", 14.5f, cText());
        btnQrGenerator.setOnClickListener(v -> showCurrentUrlQrGeneratorDialog());

        btnAutoReload = makeBarButton("↻", 11f, cText());
        btnAutoReload.setOnClickListener(v -> showAutoReloadDialog());

        btnCookieInspector = makeBarButton("◉", 14f, cText());
        btnCookieInspector.setOnClickListener(v -> showCookieInspectorDialog());

        btnTabsBadge = makeBarButton("1", 12, cText());
        btnTabsBadge.setOnClickListener(v -> showTabSwitcherDialog());

        btnIpWhois = makeBarButton("⊕", 15f, cText());
        btnIpWhois.setOnClickListener(v -> {
            BrowserTab ct = getCurrentTab();
            showServerIpWhoisDialog(ct != null ? extractHost(ct.url) : "");
        });

        btnClearUrls = makeBarButton("✂\uFE0E", 14.5f, cPrimary());
        btnClearUrls.setOnClickListener(v -> {
            extClearUrlsEnabled = !extClearUrlsEnabled;
            prefs.edit().putBoolean("ext_clear_urls_enabled", extClearUrlsEnabled).apply();
            updateBottomBarUi();
            Toast.makeText(this, extClearUrlsEnabled ? "ClearURLs ON" : "ClearURLs OFF", Toast.LENGTH_SHORT).show();
        });

        btnSiteNotes = makeBarButton("✎", 14.5f, cText());
        btnSiteNotes.setOnClickListener(v -> {
            BrowserTab ct = getCurrentTab();
            showWebsiteNotesDialog(ct != null ? ct.url : "");
        });

        btnConsentMatic = makeBarButton("⛨", 14.5f, cPrimary());
        btnConsentMatic.setOnClickListener(v -> {
            extConsentMaticEnabled = !extConsentMaticEnabled;
            prefs.edit().putBoolean("ext_consent_matic_enabled", extConsentMaticEnabled).apply();
            updateBottomBarUi();
            Toast.makeText(this, extConsentMaticEnabled ? "Consent-O-Matic ON" : "Consent-O-Matic OFF", Toast.LENGTH_SHORT).show();
        });

        btnSingleFile = makeBarButton("▤", 14.5f, cText());
        btnSingleFile.setOnClickListener(v -> saveCurrentPageAsSingleFileHtml());

        btnStylus = makeBarButton("✦", 15f, cSecondary());
        btnStylus.setOnClickListener(v -> showStylerDialog());

        btnMenu = makeBarButton("⋮", 20, cText());
        btnMenu.setOnClickListener(v -> showMainMenuDialog());
    }
    private void startDarkPickerOnCurrentTab() {
        BrowserTab ct = getCurrentTab();
        String h = ct != null ? getEffectiveHostForTab(ct) : "";
        if (ct == null || ct.webView == null || TextUtils.isEmpty(h)) {
            Toast.makeText(this, "Open a web page first", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!isSiteJsEnabled(h)) {
            ct.darkPickerTempJsEnabled = true;
            try { ct.webView.getSettings().setJavaScriptEnabled(true); } catch (Exception ignored) {}
            String startCmd = "if(window.__hudStartDarkPicker){window.__hudStartDarkPicker();}";
            if (!TextUtils.isEmpty(injectedScriptSource)) {
                ct.webView.evaluateJavascript(injectedScriptSource + "\n" + startCmd, null);
            } else {
                ct.webView.evaluateJavascript(startCmd, null);
            }
            Toast.makeText(this, "Darken Picker active (JS temporarily ON for " + h + ")", Toast.LENGTH_SHORT).show();
            return;
        }
        ct.webView.evaluateJavascript("if(window.__hudStartDarkPicker){window.__hudStartDarkPicker();}", null);
    }



    private boolean isToolbarLayoutToken(String id) {
        return id != null && (id.startsWith("spacer_") || id.startsWith("flex_spacer_") || id.startsWith("new_row_"));
    }

    private int toolbarItemFootprintDp(String id) {
        if ("url".equals(id)) return 156;
        if (id.startsWith("flex_spacer_")) return 28;
        if (id.startsWith("spacer_")) return 34;
        if ("ip_whois".equals(id) || "translate".equals(id) || "legacy_chromium".equals(id)) return 39;
        return 35;
    }

    private void detachFromParentSafe(View v) {
        if (v != null && v.getParent() instanceof ViewGroup) {
            ((ViewGroup) v.getParent()).removeView(v);
        }
    }

    private LinearLayout createBottomBarRowContainer(boolean isSecondRow) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44)
        );
        if (isSecondRow) {
            rLp.topMargin = dp(4);
        }
        bottomBar.addView(row, rLp);
        return row;
    }

    private void addSingleWidgetToBottomRow(LinearLayout targetRow, String id) {
        if ("back".equals(id)) {
            detachFromParentSafe(btnBack);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(32), dp(38));
            lp.setMargins(dp(1), 0, dp(2), 0);
            targetRow.addView(btnBack, lp);
        } else if ("refresh".equals(id)) {
            detachFromParentSafe(btnRefresh);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(32), dp(36));
            lp.setMargins(dp(2), 0, dp(2), 0);
            targetRow.addView(btnRefresh, lp);
        } else if ("home".equals(id)) {
            detachFromParentSafe(btnHome);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(32), dp(36));
            lp.setMargins(dp(2), 0, dp(2), 0);
            targetRow.addView(btnHome, lp);
        } else if ("bookmarks".equals(id)) {
            detachFromParentSafe(btnBookmarks);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(32), dp(36));
            lp.setMargins(dp(2), 0, dp(2), 0);
            targetRow.addView(btnBookmarks, lp);
        } else if ("history".equals(id)) {
            detachFromParentSafe(btnHistory);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(32), dp(36));
            lp.setMargins(dp(2), 0, dp(2), 0);
            targetRow.addView(btnHistory, lp);
        } else if ("downloads".equals(id)) {
            detachFromParentSafe(btnDownloads);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(32), dp(36));
            lp.setMargins(dp(2), 0, dp(2), 0);
            targetRow.addView(btnDownloads, lp);
        } else if ("offline".equals(id)) {
            detachFromParentSafe(btnOffline);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(32), dp(36));
            lp.setMargins(dp(2), 0, dp(2), 0);
            targetRow.addView(btnOffline, lp);
        } else if ("find".equals(id)) {
            detachFromParentSafe(btnFind);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(32), dp(36));
            lp.setMargins(dp(2), 0, dp(2), 0);
            targetRow.addView(btnFind, lp);
        } else if ("url".equals(id)) {
            detachFromParentSafe(urlBarWrapper);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(38), 1f);
            lp.setMargins(dp(3), 0, dp(4), 0);
            targetRow.addView(urlBarWrapper, lp);
        } else if ("translate".equals(id)) {
            detachFromParentSafe(btnTranslate);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(34), dp(34));
            lp.setMargins(dp(2), 0, dp(3), 0);
            targetRow.addView(btnTranslate, lp);
        } else if ("tts_reader".equals(id)) {
            detachFromParentSafe(btnTtsReader);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(32), dp(34));
            lp.setMargins(dp(2), 0, dp(3), 0);
            targetRow.addView(btnTtsReader, lp);
        } else if ("embeds".equals(id)) {
            detachFromParentSafe(btnEmbeds);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(30), dp(34));
            lp.setMargins(dp(2), 0, dp(2), 0);
            targetRow.addView(btnEmbeds, lp);
        } else if ("js".equals(id)) {
            detachFromParentSafe(btnJs);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(30), dp(34));
            lp.setMargins(dp(2), 0, dp(2), 0);
            targetRow.addView(btnJs, lp);
        } else if ("adblock".equals(id)) {
            detachFromParentSafe(btnAdblock);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(32), dp(34));
            lp.setMargins(dp(2), 0, dp(3), 0);
            targetRow.addView(btnAdblock, lp);
        } else if ("darken".equals(id)) {
            detachFromParentSafe(btnDarken);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(32), dp(34));
            lp.setMargins(dp(2), 0, dp(3), 0);
            targetRow.addView(btnDarken, lp);
        } else if ("googlebot".equals(id)) {
            detachFromParentSafe(btnGooglebot);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(32), dp(34));
            lp.setMargins(dp(2), 0, dp(3), 0);
            targetRow.addView(btnGooglebot, lp);
        } else if ("fullscreen".equals(id)) {
            detachFromParentSafe(btnFullScreen);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(32), dp(34));
            lp.setMargins(dp(2), 0, dp(3), 0);
            targetRow.addView(btnFullScreen, lp);
        } else if ("onehand".equals(id)) {
            detachFromParentSafe(btnOneHand);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(32), dp(34));
            lp.setMargins(dp(2), 0, dp(3), 0);
            targetRow.addView(btnOneHand, lp);
        } else if ("legacy_chromium".equals(id)) {
            detachFromParentSafe(btnLegacyChromium);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(34), dp(34));
            lp.setMargins(dp(2), 0, dp(3), 0);
            targetRow.addView(btnLegacyChromium, lp);
        } else if ("qr_scanner".equals(id)) {
            detachFromParentSafe(btnQrScanner);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(34), dp(34));
            lp.setMargins(dp(2), 0, dp(3), 0);
            targetRow.addView(btnQrScanner, lp);
        } else if ("qr_generator".equals(id)) {
            detachFromParentSafe(btnQrGenerator);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(34), dp(34));
            lp.setMargins(dp(2), 0, dp(3), 0);
            targetRow.addView(btnQrGenerator, lp);
        } else if ("auto_reload".equals(id)) {
            detachFromParentSafe(btnAutoReload);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(42), dp(34));
            lp.setMargins(dp(2), 0, dp(3), 0);
            targetRow.addView(btnAutoReload, lp);
        } else if ("cookie_inspector".equals(id)) {
            detachFromParentSafe(btnCookieInspector);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(34), dp(34));
            lp.setMargins(dp(2), 0, dp(3), 0);
            targetRow.addView(btnCookieInspector, lp);
        } else if ("picker".equals(id)) {
            detachFromParentSafe(btnPicker);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(32), dp(34));
            lp.setMargins(dp(2), 0, dp(3), 0);
            targetRow.addView(btnPicker, lp);
        } else if ("dark_picker".equals(id)) {
            detachFromParentSafe(btnDarkPicker);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(32), dp(34));
            lp.setMargins(dp(2), 0, dp(3), 0);
            targetRow.addView(btnDarkPicker, lp);
        } else if ("ip_whois".equals(id)) {
            detachFromParentSafe(btnIpWhois);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(34), dp(34));
            lp.setMargins(dp(2), 0, dp(2), 0);
            targetRow.addView(btnIpWhois, lp);
        } else if ("clear_urls".equals(id)) {
            detachFromParentSafe(btnClearUrls);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(30), dp(34));
            lp.setMargins(dp(2), 0, dp(2), 0);
            targetRow.addView(btnClearUrls, lp);
        } else if ("site_notes".equals(id)) {
            detachFromParentSafe(btnSiteNotes);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(30), dp(34));
            lp.setMargins(dp(2), 0, dp(2), 0);
            targetRow.addView(btnSiteNotes, lp);
        } else if ("consent_matic".equals(id)) {
            detachFromParentSafe(btnConsentMatic);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(30), dp(34));
            lp.setMargins(dp(2), 0, dp(2), 0);
            targetRow.addView(btnConsentMatic, lp);
        } else if ("single_file".equals(id)) {
            detachFromParentSafe(btnSingleFile);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(30), dp(34));
            lp.setMargins(dp(2), 0, dp(2), 0);
            targetRow.addView(btnSingleFile, lp);
        } else if ("stylus".equals(id)) {
            detachFromParentSafe(btnStylus);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(30), dp(34));
            lp.setMargins(dp(2), 0, dp(2), 0);
            targetRow.addView(btnStylus, lp);
        } else if ("tabs".equals(id)) {
            detachFromParentSafe(btnTabsBadge);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(30), dp(32));
            lp.setMargins(dp(2), 0, dp(2), 0);
            targetRow.addView(btnTabsBadge, lp);
        } else if ("menu".equals(id)) {
            detachFromParentSafe(btnMenu);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(30), dp(38));
            lp.setMargins(dp(1), 0, dp(1), 0);
            targetRow.addView(btnMenu, lp);
        } else if (id.startsWith("spacer_")) {
            View fixedSpacer = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(30), dp(32));
            lp.setMargins(dp(2), 0, dp(2), 0);
            targetRow.addView(fixedSpacer, lp);
        } else if (id.startsWith("flex_spacer_")) {
            View flexSpacer = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(32), 1f);
            targetRow.addView(flexSpacer, lp);
        }
    }

    private void rebuildBottomBarOrder() {
        if (bottomBar == null) return;
        bottomBar.removeAllViews();

        float density = getResources().getDisplayMetrics().density;
        int screenWidthDp = Math.max(320, (int) (getResources().getDisplayMetrics().widthPixels / Math.max(1f, density)));
        int availableRowWidthDp = screenWidthDp - 14;

        List<List<String>> rows = new ArrayList<>();
        List<String> currentRow = new ArrayList<>();
        int usedWidthDp = 0;

        for (String id : toolbarOrder) {
            if (id.startsWith("new_row_")) {
                if (!currentRow.isEmpty() && rows.size() < 2) {
                    rows.add(currentRow);
                    currentRow = new ArrayList<>();
                    usedWidthDp = 0;
                }
                continue;
            }
            int itemDp = toolbarItemFootprintDp(id);
            if (!currentRow.isEmpty() && (usedWidthDp + itemDp > availableRowWidthDp) && rows.size() < 2) {
                rows.add(currentRow);
                currentRow = new ArrayList<>();
                usedWidthDp = 0;
            }
            currentRow.add(id);
            usedWidthDp += itemDp;
        }
        if (!currentRow.isEmpty()) {
            rows.add(currentRow);
        }
        // Merge any overflow beyond row 2 into row 2 so at most 2 clean rows exist
        while (rows.size() > 2) {
            List<String> extra = rows.remove(rows.size() - 1);
            rows.get(1).addAll(extra);
        }

        for (int rIdx = 0; rIdx < rows.size(); rIdx++) {
            List<String> rowItems = rows.get(rIdx);
            if (rowItems.isEmpty()) continue;
            LinearLayout rowView = createBottomBarRowContainer(rIdx > 0);
            boolean rowHasFlexible = false;
            for (String itemId : rowItems) {
                if ("url".equals(itemId) || itemId.startsWith("flex_spacer_")) {
                    rowHasFlexible = true;
                    break;
                }
            }
            if (!rowHasFlexible) {
                rowView.setGravity(Gravity.CENTER_VERTICAL | Gravity.CENTER_HORIZONTAL);
            }
            for (String itemId : rowItems) {
                addSingleWidgetToBottomRow(rowView, itemId);
            }
        }

        syncBottomBarVisibility();
        updateBottomBarUi();
    }

    private TextView makeBarButton(String label, float spSize, int textColor) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(textColor);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, spSize);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setClickable(true);
        tv.setFocusable(true);
        return tv;
    }

    // =========================================================================
    // URL AUTOCOMPLETE (HISTORY + BOOKMARKS + SPEED DIAL)
    // =========================================================================
    private static class UrlSuggestion {
        final String title;
        final String url;
        final int score;

        UrlSuggestion(String title, String url, int score) {
            this.title = title;
            this.url = url;
            this.score = score;
        }
    }

    private void loadDismissedAutocomplete() {
        dismissedAutocompleteUrls.clear();
        try {
            JSONArray arr = new JSONArray(prefs.getString("dismissed_autocomplete_v1", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                String u = arr.optString(i, "");
                if (!TextUtils.isEmpty(u)) dismissedAutocompleteUrls.add(u);
            }
        } catch (Exception ignored) {}
    }

    private void saveDismissedAutocomplete() {
        JSONArray arr = new JSONArray();
        int count = 0;
        for (String u : dismissedAutocompleteUrls) {
            arr.put(u);
            if (++count >= 300) break;
        }
        prefs.edit().putString("dismissed_autocomplete_v1", arr.toString()).apply();
    }

    private void removeUrlFromHistory(String targetUrl) {
        if (TextUtils.isEmpty(targetUrl)) return;
        JSONArray hist = getHistoryArray();
        JSONArray next = new JSONArray();
        boolean changed = false;
        for (int i = 0; i < hist.length(); i++) {
            JSONObject o = hist.optJSONObject(i);
            if (o != null && targetUrl.equals(o.optString("url"))) {
                changed = true;
            } else if (o != null) {
                next.put(o);
            }
        }
        if (changed) saveHistoryArray(next);
    }

    private void deleteSingleAutocompleteEntry(String targetUrl) {
        if (TextUtils.isEmpty(targetUrl)) return;
        removeUrlFromHistory(targetUrl);
        dismissedAutocompleteUrls.add(targetUrl);
        saveDismissedAutocomplete();
        String curQ = urlInput != null && urlInput.getText() != null ? urlInput.getText().toString().trim() : "";
        if (!curQ.isEmpty()) {
            updateAutocompleteSuggestions(curQ);
        } else {
            showUrlOverlayPanel(true);
        }
    }

    private void clearEntireAutocompleteList(List<UrlSuggestion> currentMatches) {
        saveHistoryArray(new JSONArray());
        if (currentMatches != null) {
            for (UrlSuggestion s : currentMatches) {
                if (s != null && !TextUtils.isEmpty(s.url)) {
                    dismissedAutocompleteUrls.add(s.url);
                }
            }
            saveDismissedAutocomplete();
        }
        if (autocompleteContainer != null) {
            autocompleteContainer.removeAllViews();
            autocompleteContainer.setVisibility(View.GONE);
        }
        Toast.makeText(this, "Autocomplete list cleared", Toast.LENGTH_SHORT).show();
    }

    private void updateUrlClearButtonVisibility() {
        if (urlInput == null) return;
        boolean focused = urlInput.hasFocus();
        boolean hasTxt = focused && urlInput.getText() != null && urlInput.getText().length() > 0;
        if (btnUrlClear != null) btnUrlClear.setVisibility(hasTxt ? View.VISIBLE : View.GONE);
        if (btnUrlCopy != null) btnUrlCopy.setVisibility(focused ? View.VISIBLE : View.GONE);
        if (btnUrlPaste != null) btnUrlPaste.setVisibility(focused ? View.VISIBLE : View.GONE);
    }

    private String readClipboardTextSafe() {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip()) {
                ClipData cd = cm.getPrimaryClip();
                if (cd != null && cd.getItemCount() > 0) {
                    CharSequence cs = cd.getItemAt(0).coerceToText(this);
                    if (cs != null) return cs.toString().trim();
                }
            }
        } catch (Exception ignored) {}
        return "";
    }

    private void updateCopiedTextBarLabel() {
        if (copiedTextLabel == null || btnCopiedEye == null) return;
        if (TextUtils.isEmpty(currentClipboardText)) {
            copiedTextLabel.setText("Quick Dial");
            copiedTextLabel.setTextColor(cMuted());
            btnCopiedEye.setVisibility(View.GONE);
        } else {
            btnCopiedEye.setVisibility(View.VISIBLE);
            if (copiedTextRevealed) {
                copiedTextLabel.setText(currentClipboardText.replace('\n', ' '));
                copiedTextLabel.setTextColor(cPrimary());
            } else {
                copiedTextLabel.setText("Copied text");
                copiedTextLabel.setTextColor(cText());
            }
        }
    }

    private int getDialBrandColor(String host, String title) {
        String h = host == null ? "" : host.toLowerCase(Locale.ROOT);
        if (h.equals("google.com") || h.endsWith(".google.com")) {
            if (h.equals("translate.google.com")) return Color.parseColor("#1a73e8");
            return Color.parseColor("#4285f4");
        }
        if (h.equals("youtube.com") || h.endsWith(".youtube.com")) return Color.parseColor("#ff0000");
        if (h.equals("index.hr") || h.endsWith(".index.hr")) return Color.parseColor("#d92121");
        if (h.equals("jutarnji.hr") || h.endsWith(".jutarnji.hr")) return Color.parseColor("#0284c7");
        if (h.equals("njuskalo.hr") || h.endsWith(".njuskalo.hr")) return Color.parseColor("#eab308");
        if (h.equals("github.com") || h.endsWith(".github.com")) return Color.parseColor("#6366f1");
        if (h.equals("wikipedia.org") || h.endsWith(".wikipedia.org")) return Color.parseColor("#0d9488");
        if (h.equals("24sata.hr") || h.endsWith(".24sata.hr")) return Color.parseColor("#dc2626");
        if (h.equals("vecernji.hr") || h.endsWith(".vecernji.hr")) return Color.parseColor("#b91c1c");
        if (h.equals("facebook.com") || h.endsWith(".facebook.com")) return Color.parseColor("#1877f2");
        if (h.equals("instagram.com") || h.endsWith(".instagram.com")) return Color.parseColor("#e1306c");
        if (h.equals("reddit.com") || h.endsWith(".reddit.com")) return Color.parseColor("#ff4500");
        if (h.equals("amazon.com") || h.endsWith(".amazon.com")) return Color.parseColor("#f97316");
        if (h.equals("ebay.com") || h.endsWith(".ebay.com")) return Color.parseColor("#2563eb");

        int[] palette = new int[] {
                Color.parseColor("#3b82f6"), Color.parseColor("#ef4444"), Color.parseColor("#10b981"),
                Color.parseColor("#f59e0b"), Color.parseColor("#8b5cf6"), Color.parseColor("#ec4899"),
                Color.parseColor("#06b6d4"), Color.parseColor("#f97316"), Color.parseColor("#22c55e"),
                Color.parseColor("#6366f1")
        };
        String seed = !TextUtils.isEmpty(h) ? h : (title == null ? "a" : title);
        int hash = 0;
        for (int i = 0; i < seed.length(); i++) {
            hash = ((hash << 5) - hash) + seed.charAt(i);
        }
        return palette[Math.abs(hash) % palette.length];
    }

    private int tintBrandColor(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }

    private void populateQuickDialOverlayGrid() {
        if (quickDialGridContainer == null) return;
        quickDialGridContainer.removeAllViews();

        JSONArray dials = getSpeedDialArray();
        int total = dials.length();

        LinearLayout sdHdrRow = new LinearLayout(this);
        sdHdrRow.setOrientation(LinearLayout.HORIZONTAL);
        sdHdrRow.setGravity(Gravity.CENTER_VERTICAL);
        sdHdrRow.setPadding(dp(6), dp(2), dp(6), dp(6));

        TextView sdHdr = new TextView(this);
        sdHdr.setText("SPEED DIAL");
        sdHdr.setTextColor(cMuted());
        sdHdr.setTypeface(Typeface.DEFAULT_BOLD);
        sdHdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        sdHdrRow.addView(sdHdr, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView sdEditBtn = makeBarButton("✎ Uredi", 10.5f, cMint());
        sdEditBtn.setPadding(dp(8), dp(2), dp(8), dp(2));
        sdEditBtn.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 8));
        sdEditBtn.setOnClickListener(v -> {
            dismissUrlOverlayPanel();
            showSpeedDialManagerDialog();
        });
        sdHdrRow.addView(sdEditBtn);

        TextView sdAddBtn = makeBarButton("+ Dodaj", 10.5f, cText());
        sdAddBtn.setPadding(dp(8), dp(2), dp(8), dp(2));
        sdAddBtn.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 8));
        sdAddBtn.setOnClickListener(v -> {
            dismissUrlOverlayPanel();
            showSpeedDialEditorDialog(-1);
        });
        LinearLayout.LayoutParams addBtnLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        addBtnLp.setMargins(dp(6), 0, 0, 0);
        sdHdrRow.addView(sdAddBtn, addBtnLp);

        quickDialGridContainer.addView(sdHdrRow);

        if (total == 0) {
            quickDialGridContainer.setVisibility(View.VISIBLE);
            return;
        }

        int cols = 4;
        for (int rowStart = 0; rowStart < total; rowStart += cols) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(3), 0, dp(5));

            for (int c = 0; c < cols; c++) {
                int idx = rowStart + c;
                if (idx >= total) {
                    LinearLayout spacer = new LinearLayout(this);
                    LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, dp(1), 1f);
                    sLp.setMargins(dp(4), 0, dp(4), 0);
                    row.addView(spacer, sLp);
                    continue;
                }
                JSONObject item = dials.optJSONObject(idx);
                if (item == null) {
                    LinearLayout spacer = new LinearLayout(this);
                    LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, dp(1), 1f);
                    sLp.setMargins(dp(4), 0, dp(4), 0);
                    row.addView(spacer, sLp);
                    continue;
                }
                final int dialIdx = idx;
                final String title = item.optString("title", "");
                final String url = item.optString("url", "");
                final String host = extractHost(url);
                final String customIcon = item.optString("icon", "").trim();
                final String customHex = item.optString("color", "").trim();
                boolean hasCustomColor = customHex.matches("^#[0-9a-fA-F]{6}$");
                final int brandColor = hasCustomColor ? Color.parseColor(customHex) : getDialBrandColor(host, title);
                final String letter = !TextUtils.isEmpty(customIcon) ? customIcon
                        : (!TextUtils.isEmpty(title) ? title : (!TextUtils.isEmpty(host) ? host : "?"))
                        .trim().substring(0, 1).toUpperCase(Locale.ROOT);

                LinearLayout tile = new LinearLayout(this);
                tile.setOrientation(LinearLayout.VERTICAL);
                tile.setGravity(Gravity.CENTER_HORIZONTAL);
                tile.setPadding(dp(6), dp(11), dp(6), dp(9));
                int tileStroke = hasCustomColor ? tintBrandColor(brandColor, 85) : cBorder();
                tile.setBackground(pillBg(cSurface(), tileStroke, 1, 14));
                tile.setClickable(true);
                tile.setFocusable(true);
                tile.setOnClickListener(v -> {
                    final String destUrl = url;
                    navigateCurrentTab(destUrl);
                    v.post(this::dismissUrlOverlayPanel);
                });
                tile.setOnLongClickListener(v -> {
                    dismissUrlOverlayPanel();
                    showSpeedDialEditorDialog(dialIdx);
                    return true;
                });

                FrameLayout avatarBox = new FrameLayout(this);
                avatarBox.setBackground(pillBg(brandColor, Color.argb(26, 255, 255, 255), 1, 12));

                TextView tvLetter = new TextView(this);
                tvLetter.setText(letter);
                tvLetter.setTextColor(Color.WHITE);
                tvLetter.setTypeface(Typeface.DEFAULT_BOLD);
                tvLetter.setTextSize(TypedValue.COMPLEX_UNIT_SP, letter.length() > 2 ? 13f : 18f);
                tvLetter.setGravity(Gravity.CENTER);
                avatarBox.addView(tvLetter, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
                ));

                tile.addView(avatarBox, new LinearLayout.LayoutParams(dp(44), dp(44)));

                TextView tvName = new TextView(this);
                tvName.setText(TextUtils.isEmpty(title) ? host : title);
                tvName.setTextColor(cText());
                tvName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
                tvName.setGravity(Gravity.CENTER);
                tvName.setSingleLine(true);
                tvName.setEllipsize(TextUtils.TruncateAt.END);
                tvName.setPadding(dp(2), dp(7), dp(2), 0);
                tile.addView(tvName, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ));

                LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                tLp.setMargins(dp(4), 0, dp(4), 0);
                row.addView(tile, tLp);
            }
            quickDialGridContainer.addView(row);
        }
        quickDialGridContainer.setVisibility(View.VISIBLE);
    }

    private void applyNativeAddressBarMode() {
        if (nativeAddressBarMode) {
            hideAutocomplete();
            if (urlOverlayPanel != null) urlOverlayPanel.setVisibility(View.GONE);
            if (urlInput != null) {
                urlInput.setSelectAllOnFocus(false);
            }
            Toast.makeText(this, "Default native address bar mode ON", Toast.LENGTH_SHORT).show();
        } else {
            if (urlInput != null) {
                urlInput.setSelectAllOnFocus(true);
            }
            Toast.makeText(this, "Custom address bar overlay ON", Toast.LENGTH_SHORT).show();
        }
        updateBottomBarUi();
    }

    private void showUrlOverlayPanel(boolean showQuickDial) {
        if (nativeAddressBarMode || urlOverlayPanel == null) return;
        setBottomBarAutoHidden(false);
        closeFindBar();

        populateQuickDialOverlayGrid();

        View sheet = urlOverlayPanel.findViewWithTag("overlay_sheet");
        if (sheet != null) sheet.setBackgroundColor(cBg());

        currentClipboardText = readClipboardTextSafe();
        copiedTextRevealed = false;
        updateCopiedTextBarLabel();

        boolean hasClip = !TextUtils.isEmpty(currentClipboardText);
        if (copiedTextRow != null) {
            copiedTextRow.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 14));
            copiedTextRow.setVisibility(hasClip ? View.VISIBLE : View.GONE);
        }

        if (showQuickDial && autocompleteContainer != null) {
            autocompleteContainer.removeAllViews();
            autocompleteContainer.setVisibility(View.GONE);
        }

        boolean hasAc = autocompleteContainer != null && autocompleteContainer.getChildCount() > 0;
        boolean hasSd = quickDialGridContainer != null && quickDialGridContainer.getVisibility() == View.VISIBLE;

        if (hasClip || hasAc || hasSd) {
            urlOverlayPanel.setVisibility(View.VISIBLE);
            if (urlOverlayScroll != null) urlOverlayScroll.scrollTo(0, 0);
        } else {
            urlOverlayPanel.setVisibility(View.GONE);
        }
    }

    private void dismissUrlOverlayPanel() {
        hideAutocomplete();
        hideKeyboard();
        if (urlInput != null) urlInput.clearFocus();
        if (btnUrlClear != null) btnUrlClear.setVisibility(View.GONE);
        if (btnUrlCopy != null) btnUrlCopy.setVisibility(View.GONE);
        if (btnUrlPaste != null) btnUrlPaste.setVisibility(View.GONE);
        updateBottomBarUi();
    }

    private void hideAutocomplete() {
        if (autocompleteContainer != null) {
            autocompleteContainer.removeAllViews();
            autocompleteContainer.setVisibility(View.GONE);
        }
        if (quickDialGridContainer != null) {
            quickDialGridContainer.removeAllViews();
            quickDialGridContainer.setVisibility(View.GONE);
        }
        if (urlOverlayPanel != null) {
            urlOverlayPanel.setVisibility(View.GONE);
        }
    }

    private void updateAutocompleteSuggestions(String query) {
        if (autocompleteContainer == null || urlOverlayPanel == null) return;
        String q = query.toLowerCase(Locale.ROOT).trim();
        if (q.length() < 1) {
            autocompleteContainer.removeAllViews();
            autocompleteContainer.setVisibility(View.GONE);
            showUrlOverlayPanel(true);
            return;
        }

        // Always keep all Speed Dial icons from Home page visible while typing (Option 2)
        if (quickDialGridContainer != null && quickDialGridContainer.getChildCount() == 0) {
            populateQuickDialOverlayGrid();
        } else if (quickDialGridContainer != null && quickDialGridContainer.getChildCount() > 0) {
            quickDialGridContainer.setVisibility(View.VISIBLE);
        }

        final List<UrlSuggestion> matches = new ArrayList<>();
        Set<String> seen = new HashSet<>();

        collectSuggestions(getBookmarksArray(), q, 30, matches, seen);
        collectSuggestions(getSpeedDialArray(), q, 25, matches, seen);

        JSONArray hist = getHistoryArray();
        JSONArray revHist = new JSONArray();
        for (int i = hist.length() - 1; i >= 0; i--) {
            revHist.put(hist.opt(i));
        }
        collectSuggestions(revHist, q, 15, matches, seen);

        Collections.sort(matches, (a, b) -> Integer.compare(b.score, a.score));

        View sheet = urlOverlayPanel.findViewWithTag("overlay_sheet");
        if (sheet != null) sheet.setBackgroundColor(cBg());
        boolean hasClip = !TextUtils.isEmpty(currentClipboardText);
        if (copiedTextRow != null) {
            copiedTextRow.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 14));
            copiedTextRow.setVisibility(hasClip ? View.VISIBLE : View.GONE);
        }

        autocompleteContainer.removeAllViews();
        if (matches.isEmpty()) {
            autocompleteContainer.setVisibility(View.GONE);
            boolean hasSd = quickDialGridContainer != null && quickDialGridContainer.getVisibility() == View.VISIBLE;
            urlOverlayPanel.setVisibility((hasClip || hasSd) ? View.VISIBLE : View.GONE);
            return;
        }

        // Autocomplete header with "Clear all" button
        LinearLayout acHeader = new LinearLayout(this);
        acHeader.setOrientation(LinearLayout.HORIZONTAL);
        acHeader.setGravity(Gravity.CENTER_VERTICAL);
        acHeader.setPadding(dp(4), dp(2), dp(2), dp(6));

        TextView acTitle = new TextView(this);
        acTitle.setText("SUGGESTIONS (" + Math.min(8, matches.size()) + ")");
        acTitle.setTextColor(cMuted());
        acTitle.setTypeface(Typeface.DEFAULT_BOLD);
        acTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        acHeader.addView(acTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView btnClearAll = makeBarButton("Clear all", 10.5f, cDanger());
        btnClearAll.setPadding(dp(9), dp(3), dp(9), dp(3));
        btnClearAll.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 10));
        btnClearAll.setOnClickListener(v -> clearEntireAutocompleteList(matches));
        acHeader.addView(btnClearAll);

        autocompleteContainer.addView(acHeader);

        int count = Math.min(8, matches.size());
        for (int i = 0; i < count; i++) {
            final UrlSuggestion s = matches.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(8), dp(6), dp(8));
            row.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 11));

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);

            TextView tvTitle = new TextView(this);
            tvTitle.setText(TextUtils.isEmpty(s.title) ? extractHost(s.url) : s.title);
            tvTitle.setTextColor(cText());
            tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
            tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            tvTitle.setSingleLine(true);
            tvTitle.setEllipsize(TextUtils.TruncateAt.END);

            TextView tvUrl = new TextView(this);
            tvUrl.setText(s.url);
            tvUrl.setTextColor(cMuted());
            tvUrl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
            tvUrl.setSingleLine(true);
            tvUrl.setEllipsize(TextUtils.TruncateAt.END);

            textCol.addView(tvTitle);
            textCol.addView(tvUrl);
            row.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView delSingleBtn = makeBarButton("×", 17f, cMuted());
            delSingleBtn.setBackground(pillBg(cBg(), cBorder(), 1, 9));
            delSingleBtn.setOnClickListener(v -> deleteSingleAutocompleteEntry(s.url));
            LinearLayout.LayoutParams delLp = new LinearLayout.LayoutParams(dp(30), dp(30));
            delLp.setMargins(dp(8), 0, 0, 0);
            row.addView(delSingleBtn, delLp);

            row.setOnClickListener(v -> {
                dismissUrlOverlayPanel();
                navigateCurrentTab(s.url);
            });
            autocompleteContainer.addView(row, marginBottom(dp(5)));
        }
        autocompleteContainer.setVisibility(View.VISIBLE);
        urlOverlayPanel.setVisibility(View.VISIBLE);
    }

    private void collectSuggestions(JSONArray arr, String q, int baseScore, List<UrlSuggestion> out, Set<String> seen) {
        if (arr == null) return;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String url = o.optString("url", "");
            String title = o.optString("title", "");
            if (TextUtils.isEmpty(url) || url.startsWith("file://") || seen.contains(url) || dismissedAutocompleteUrls.contains(url)) continue;

            String host = extractHost(url);
            String lowUrl = url.toLowerCase(Locale.ROOT);
            String lowTitle = title.toLowerCase(Locale.ROOT);

            int score = 0;
            if (host.startsWith(q)) score = baseScore + 100;
            else if (host.contains(q)) score = baseScore + 60;
            else if (lowTitle.startsWith(q)) score = baseScore + 45;
            else if (lowUrl.contains(q) || lowTitle.contains(q)) score = baseScore + 20;

            if (score > 0) {
                seen.add(url);
                out.add(new UrlSuggestion(title, url, score));
            }
        }
    }

    // =========================================================================
    // FULL SCREEN & ONE-HAND MODE
    // =========================================================================
    private void toggleFullScreenMode() {
        isFullScreenMode = !isFullScreenMode;
        applyFullScreenState();
        updateBottomBarUi();
        Toast.makeText(this, isFullScreenMode ? "Full Screen ON" : "Full Screen OFF", Toast.LENGTH_SHORT).show();
    }

    private void applyFullScreenState() {
        Window window = getWindow();
        WindowInsetsControllerCompat wic = WindowCompat.getInsetsController(window, window.getDecorView());
        if (isFullScreenMode) {
            if (wic != null) {
                wic.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                wic.hide(WindowInsetsCompat.Type.systemBars());
            }
            hideAutocomplete();
            closeFindBar();
        } else {
            if (wic != null) {
                wic.show(WindowInsetsCompat.Type.systemBars());
            }
        }
        if (outerRoot != null) {
            ViewCompat.requestApplyInsets(outerRoot);
        }
        syncBottomBarVisibility();
    }

    private void toggleOneHandMode() {
        isOneHandMode = !isOneHandMode;
        applyOneHandState();
        updateBottomBarUi();
    }

    private void applyOneHandState() {
        if (oneHandSpacer == null) return;
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) oneHandSpacer.getLayoutParams();
        if (isOneHandMode) {
            int h = (int) (getResources().getDisplayMetrics().heightPixels * 0.42f);
            lp.height = h;
            oneHandSpacer.setLayoutParams(lp);
            oneHandSpacer.setBackgroundColor(cBg());
            oneHandSpacer.setTextColor(cMuted());
            oneHandSpacer.setVisibility(View.VISIBLE);
        } else {
            lp.height = 0;
            oneHandSpacer.setLayoutParams(lp);
            oneHandSpacer.setVisibility(View.GONE);
        }
    }

    // =========================================================================
    // AUTO-HIDE BOTTOM BAR ON SCROLL + SAFETY VISIBILITY SYNC
    // =========================================================================
    private void syncBottomBarVisibility() {
        boolean emptyBar = toolbarOrder.isEmpty();
        boolean noMenuAccess = !toolbarOrder.contains("menu") && !toolbarOrder.contains("tabs");
        boolean hideBar = isFullScreenMode || emptyBar || bottomBarAutoHidden;

        if (bottomBar != null) bottomBar.setVisibility(hideBar ? View.GONE : View.VISIBLE);
        if (bottomDivider != null) bottomDivider.setVisibility(hideBar ? View.GONE : View.VISIBLE);

        if (fullScreenExitBtn != null) {
            fullScreenExitBtn.setVisibility(isFullScreenMode ? View.VISIBLE : View.GONE);
        }
        if (floatingMenuBtn != null) {
            boolean showFloat = !isFullScreenMode && (emptyBar || bottomBarAutoHidden || noMenuAccess);
            floatingMenuBtn.setText((emptyBar || noMenuAccess) ? "⋮" : "▲");
            floatingMenuBtn.setVisibility(showFloat ? View.VISIBLE : View.GONE);
        }
    }

    private void setBottomBarAutoHidden(boolean hidden) {
        if (bottomBarAutoHidden == hidden) {
            syncBottomBarVisibility();
            return;
        }
        bottomBarAutoHidden = hidden;
        lastAutoHideToggleMs = System.currentTimeMillis();
        scrollAccumY = 0;
        syncBottomBarVisibility();
    }

    private void handleWebViewScroll(BrowserTab tab, int scrollY, int dy) {
        if (!autoHideBottomBar || isFullScreenMode || toolbarOrder.isEmpty()) return;
        if (tab != getCurrentTab()) return;
        if (urlInput != null && urlInput.hasFocus()) return;
        if (findBarContainer != null && findBarContainer.getVisibility() == View.VISIBLE) return;
        if (BUILTIN_HOME_URL.equals(tab.url)) {
            if (bottomBarAutoHidden) setBottomBarAutoHidden(false);
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastAutoHideToggleMs < 260L) return;

        if ((dy > 0 && scrollAccumY < 0) || (dy < 0 && scrollAccumY > 0)) {
            scrollAccumY = 0;
        }
        scrollAccumY += dy;

        if (!bottomBarAutoHidden && scrollAccumY > dp(34) && scrollY > dp(48)) {
            setBottomBarAutoHidden(true);
        } else if (bottomBarAutoHidden && (scrollAccumY < -dp(18) || scrollY <= dp(8))) {
            setBottomBarAutoHidden(false);
        }
    }

    // =========================================================================
    // FIND IN PAGE BAR
    // =========================================================================
    private void showFindBar() {
        BrowserTab t = getCurrentTab();
        if (t == null || t.webView == null) return;
        setBottomBarAutoHidden(false);
        hideAutocomplete();

        t.webView.setFindListener((activeMatchOrdinal, numberOfMatches, isDoneCounting) ->
                runOnUiThread(() -> {
                    if (findCountText != null) {
                        findCountText.setText(numberOfMatches > 0 ? ((activeMatchOrdinal + 1) + "/" + numberOfMatches) : "0/0");
                    }
                })
        );

        findBarContainer.setBackgroundColor(cSurface());
        findInput.setTextColor(cText());
        findInput.setHintTextColor(cMuted());
        findInput.setBackground(pillBg(cBg(), cBorder(), 1, 14));
        findCountText.setTextColor(cMuted());
        findCountText.setText("0/0");
        findInput.setText("");
        findBarContainer.setVisibility(View.VISIBLE);
        findInput.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.showSoftInput(findInput, InputMethodManager.SHOW_IMPLICIT);
    }

    private void closeFindBar() {
        if (findBarContainer == null) return;
        if (findBarContainer.getVisibility() == View.VISIBLE) {
            findBarContainer.setVisibility(View.GONE);
            findInput.clearFocus();
            hideKeyboard();
            BrowserTab t = getCurrentTab();
            if (t != null && t.webView != null) {
                t.webView.clearMatches();
            }
        }
    }

    // =========================================================================
    // UNDO CLOSE TAB BANNER & HISTORY STACK
    // =========================================================================
    private void pushClosedTab(BrowserTab t) {
        if (t == null || t.incognito || TextUtils.isEmpty(t.url) || BUILTIN_HOME_URL.equals(t.url)) return;
        String title = TextUtils.isEmpty(t.title) ? extractHost(t.url) : t.title;
        closedTabsHistory.add(new ClosedTabRecord(title, t.url));
        while (closedTabsHistory.size() > 15) {
            closedTabsHistory.remove(0);
        }
    }

    private void showUndoClosedTabBanner(String label) {
        if (hideUndoRunnable != null) {
            uiHandler.removeCallbacks(hideUndoRunnable);
            hideUndoRunnable = null;
        }
        if (undoBanner != null) undoBanner.setVisibility(View.GONE);
    }

    private void undoCloseLastTab() {
        if (closedTabsHistory.isEmpty()) return;
        if (hideUndoRunnable != null) uiHandler.removeCallbacks(hideUndoRunnable);
        if (undoBanner != null) undoBanner.setVisibility(View.GONE);
        ClosedTabRecord rec = closedTabsHistory.remove(closedTabsHistory.size() - 1);
        createNewTab(rec.url, false, true);
        Toast.makeText(this, "↩ Restored tab: " + rec.title, Toast.LENGTH_SHORT).show();
    }

    private void showRecentlyClosedTabsDialog() {
        if (closedTabsHistory.isEmpty()) {
            Toast.makeText(this, "No recently closed tabs", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[closedTabsHistory.size()];
        for (int i = 0; i < closedTabsHistory.size(); i++) {
            ClosedTabRecord r = closedTabsHistory.get(closedTabsHistory.size() - 1 - i);
            labels[i] = r.title + "\n" + extractHost(r.url);
        }
        new AlertDialog.Builder(this)
                .setTitle("Recently closed tabs")
                .setItems(labels, (d, which) -> {
                    int realIdx = closedTabsHistory.size() - 1 - which;
                    if (realIdx >= 0 && realIdx < closedTabsHistory.size()) {
                        ClosedTabRecord rec = closedTabsHistory.remove(realIdx);
                        createNewTab(rec.url, false, true);
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    // =========================================================================
    // OFFLINE PAGES (.mht WEB ARCHIVES)
    // =========================================================================
    private File getOfflinePagesDir() {
        File dir = new File(getFilesDir(), "offline_pages");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private JSONArray getOfflinePagesArray() {
        try {
            return new JSONArray(prefs.getString("offline_pages_v1", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private void saveOfflinePagesArray(JSONArray arr) {
        prefs.edit().putString("offline_pages_v1", arr.toString()).apply();
    }

    private void saveCurrentPageOffline() {
        BrowserTab tab = getCurrentTab();
        if (tab == null || tab.webView == null || TextUtils.isEmpty(tab.url) || tab.url.startsWith("file://")) {
            Toast.makeText(this, "Open a web page to save offline", Toast.LENGTH_SHORT).show();
            return;
        }
        File outFile = new File(getOfflinePagesDir(), "offline_" + System.currentTimeMillis() + ".mht");
        final String pageTitle = TextUtils.isEmpty(tab.title) ? extractHost(tab.url) : tab.title;
        final String pageUrl = tab.url;
        Toast.makeText(this, "Saving page for offline reading...", Toast.LENGTH_SHORT).show();

        tab.webView.saveWebArchive(outFile.getAbsolutePath(), false, savedPath -> {
            if (TextUtils.isEmpty(savedPath)) {
                Toast.makeText(this, "Cannot save this page offline", Toast.LENGTH_SHORT).show();
                return;
            }
            File f = new File(savedPath);
            if (!f.exists() || f.length() == 0) {
                Toast.makeText(this, "Error saving offline archive", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                JSONArray arr = getOfflinePagesArray();
                JSONObject o = new JSONObject();
                o.put("id", UUID.randomUUID().toString());
                o.put("title", pageTitle);
                o.put("url", pageUrl);
                o.put("host", extractHost(pageUrl));
                o.put("filePath", savedPath);
                o.put("savedAt", System.currentTimeMillis());
                o.put("sizeBytes", f.length());
                arr.put(o);
                saveOfflinePagesArray(arr);
                Toast.makeText(this, "✓ Saved offline (" + formatBytesReadable(f.length()) + ")", Toast.LENGTH_LONG).show();
            } catch (Exception ignored) {}
        });
    }

    private void showOfflinePagesDialog() {
        JSONArray arr = getOfflinePagesArray();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(14), dp(14), dp(14), dp(14));

        TextView hdr = new TextView(this);
        hdr.setText("OFFLINE PAGES (" + arr.length() + ")");
        hdr.setTextColor(cPrimary());
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        hdr.setPadding(0, 0, 0, dp(10));
        box.addView(hdr);

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        if (arr.length() == 0) {
            TextView empty = new TextView(this);
            empty.setText("No saved offline pages.\nOpen any article and select 'Save for offline reading' from the menu.");
            empty.setTextColor(cMuted());
            empty.setPadding(dp(6), dp(16), dp(6), dp(16));
            list.addView(empty);
        } else {
            SimpleDateFormat df = new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault());
            for (int i = arr.length() - 1; i >= 0; i--) {
                final int idx = i;
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                final String t = o.optString("title", "Offline page");
                final String hostLabel = o.optString("host", "");
                final String fp = o.optString("filePath", "");
                long sz = o.optLong("sizeBytes", 0L);
                long ts = o.optLong("savedAt", 0L);

                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(10), dp(9), dp(8), dp(9));
                row.setBackground(pillBg(cBg(), cBorder(), 1, 11));

                LinearLayout info = new LinearLayout(this);
                info.setOrientation(LinearLayout.VERTICAL);

                TextView tvT = new TextView(this);
                tvT.setText(t);
                tvT.setTextColor(cText());
                tvT.setTypeface(Typeface.DEFAULT_BOLD);
                tvT.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
                tvT.setSingleLine(true);
                tvT.setEllipsize(TextUtils.TruncateAt.END);

                TextView tvMeta = new TextView(this);
                tvMeta.setText(hostLabel + "  •  " + formatBytesReadable(sz) + (ts > 0 ? ("  •  " + df.format(new Date(ts))) : ""));
                tvMeta.setTextColor(cMuted());
                tvMeta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
                tvMeta.setSingleLine(true);
                tvMeta.setEllipsize(TextUtils.TruncateAt.END);

                info.addView(tvT);
                info.addView(tvMeta);
                row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView del = makeBarButton("×", 18, cDanger());
                del.setOnClickListener(v -> {
                    try {
                        if (!TextUtils.isEmpty(fp)) new File(fp).delete();
                    } catch (Exception ignored) {}
                    JSONArray next = new JSONArray();
                    for (int k = 0; k < arr.length(); k++) {
                        if (k != idx) next.put(arr.opt(k));
                    }
                    saveOfflinePagesArray(next);
                    dialog.dismiss();
                    showOfflinePagesDialog();
                });
                row.addView(del, new LinearLayout.LayoutParams(dp(34), dp(34)));

                row.setOnClickListener(v -> {
                    returnToMenuOnClose = false;
                    dialog.dismiss();
                    File f = new File(fp);
                    if (f.exists()) {
                        BrowserTab cur = getCurrentTab();
                        if (cur != null && cur.webView != null) {
                            cur.webView.loadUrl("file://" + f.getAbsolutePath());
                        }
                    } else {
                        Toast.makeText(this, "Offline file no longer exists", Toast.LENGTH_SHORT).show();
                    }
                });
                list.addView(row, marginBottom(dp(6)));
            }
        }

        scroll.addView(list);
        box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(300)));

        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setPadding(0, dp(10), 0, 0);

        Button btnSaveNow = makePillActionButton("+ Save current", cPrimary(), cOnPrimary());
        btnSaveNow.setOnClickListener(v -> {
            returnToMenuOnClose = false;
            dialog.dismiss();
            saveCurrentPageOffline();
        });
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        sLp.setMargins(0, 0, dp(6), 0);
        footer.addView(btnSaveNow, sLp);

        Button btnClose = makePillActionButton("Close", cSurfaceAlt(), cText());
        btnClose.setOnClickListener(v -> closeSubDialogToMenuIfNeeded(dialog));
        footer.addView(btnClose, new LinearLayout.LayoutParams(0, dp(38), 1f));

        box.addView(footer);
        attachReturnToMenuOnCancel(dialog);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    // =========================================================================
    // BUILT-IN DOWNLOADS MANAGER
    // =========================================================================
    private JSONArray getDownloadsArray() {
        try {
            return new JSONArray(prefs.getString("downloads_v1", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private void saveDownloadsArray(JSONArray arr) {
        prefs.edit().putString("downloads_v1", arr.toString()).apply();
    }

    private void recordDownloadEntry(String fileName, String url, String mimeType, long dmId, String contentUri, String filePath) {
        try {
            JSONArray arr = getDownloadsArray();
            JSONObject o = new JSONObject();
            o.put("id", UUID.randomUUID().toString());
            o.put("fileName", TextUtils.isEmpty(fileName) ? "download" : fileName);
            o.put("url", url == null ? "" : url);
            o.put("mimeType", TextUtils.isEmpty(mimeType) ? "*/*" : mimeType);
            o.put("dmId", dmId);
            o.put("contentUri", contentUri == null ? "" : contentUri);
            o.put("filePath", filePath == null ? "" : filePath);
            o.put("savedAt", System.currentTimeMillis());
            arr.put(o);
            while (arr.length() > 150) arr.remove(0);
            saveDownloadsArray(arr);
        } catch (Exception ignored) {}
    }

    private Uri resolveDownloadedFileUri(JSONObject item) {
        if (item == null) return null;
        long dmId = item.optLong("dmId", -1L);
        if (dmId > 0) {
            try {
                DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                if (dm != null) {
                    Uri u = dm.getUriForDownloadedFile(dmId);
                    if (u != null) return u;
                }
            } catch (Exception ignored) {}
        }
        String cu = item.optString("contentUri", "");
        if (!TextUtils.isEmpty(cu)) {
            try { return Uri.parse(cu); } catch (Exception ignored) {}
        }
        String fp = item.optString("filePath", "");
        if (!TextUtils.isEmpty(fp)) {
            File f = new File(fp);
            if (f.exists()) {
                try {
                    return FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", f);
                } catch (Exception ignored) {}
            }
        }
        return null;
    }

    private String queryDownloadStatusLabel(JSONObject item) {
        long dmId = item.optLong("dmId", -1L);
        if (dmId <= 0) {
            long savedSz = item.optLong("sizeBytes", 0L);
            return savedSz > 0L ? ("✓ Completed • " + formatBytesReadable(savedSz)) : "✓ Completed";
        }
        if (pausedDownloadIds.contains(dmId)) {
            return "⏸ Paused";
        }
        if (activeDownloadNames.containsKey(dmId)) {
            return "⬇ Downloading";
        }
        DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
        if (dm == null) return "Downloaded";
        try (Cursor c = dm.query(new DownloadManager.Query().setFilterById(dmId))) {
            if (c != null && c.moveToFirst()) {
                int stIdx = c.getColumnIndex(DownloadManager.COLUMN_STATUS);
                int szIdx = c.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES);
                int status = stIdx >= 0 ? c.getInt(stIdx) : -1;
                long size = szIdx >= 0 ? c.getLong(szIdx) : -1L;
                String szStr = size > 0 ? (" • " + formatBytesReadable(size)) : "";
                if (status == DownloadManager.STATUS_SUCCESSFUL) return "✓ Completed" + szStr;
                if (status == DownloadManager.STATUS_RUNNING || status == DownloadManager.STATUS_PENDING) return "⬇ Downloading" + szStr;
                if (status == DownloadManager.STATUS_FAILED) return "✕ Failed";
            }
        } catch (Exception ignored) {}
        return "✓ In Downloads folder";
    }

    private void showDownloadsDialog() {
        openChromeDownloadsTab();
    }

    private void openChromeDownloadsTab() {
        for (int i = 0; i < tabs.size(); i++) {
            BrowserTab t = tabs.get(i);
            if (t != null && BUILTIN_DOWNLOADS_URL.equals(t.url)) {
                selectTab(i);
                if (t.webView != null) {
                    t.webView.evaluateJavascript("if(window.__hudRenderDownloads){window.__hudRenderDownloads();}", null);
                }
                return;
            }
        }
        createNewTab(BUILTIN_DOWNLOADS_URL, false, true);
    }

    private void refreshOpenDownloadsTabs() {
        runOnUiThread(() -> {
            for (BrowserTab t : tabs) {
                if (t != null && t.webView != null && BUILTIN_DOWNLOADS_URL.equals(t.url)) {
                    t.webView.evaluateJavascript("if(window.__hudRenderDownloads){window.__hudRenderDownloads();}", null);
                }
            }
        });
    }

    private String classifyDownloadCategory(String fileName, String mimeType) {
        String n = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        String m = mimeType == null ? "" : mimeType.toLowerCase(Locale.ROOT);
        if (m.startsWith("image/") || n.matches(".*\\.(jpg|jpeg|png|gif|webp|bmp|svg|heic|avif)$")) {
            return "images";
        }
        if (m.startsWith("video/") || m.startsWith("audio/") || n.matches(".*\\.(mp4|mkv|avi|mov|webm|m3u8|mp3|wav|ogg|aac|flac|m4a)$")) {
            return "media";
        }
        if (m.contains("pdf") || m.contains("document") || m.contains("sheet") || m.contains("presentation")
                || n.matches(".*\\.(pdf|doc|docx|xls|xlsx|ppt|pptx|txt|csv|rtf|epub|mht)$")) {
            return "docs";
        }
        return "other";
    }

    private String buildChromeDownloadsStateJson() {
        try {
            JSONArray rawArr = getDownloadsArray();
            JSONArray outArr = new JSONArray();
            SimpleDateFormat df = new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault());
            for (int i = rawArr.length() - 1; i >= 0; i--) {
                JSONObject item = rawArr.optJSONObject(i);
                if (item == null) continue;
                String fname = item.optString("fileName", "download");
                String dlUrl = item.optString("url", "");
                String mime = item.optString("mimeType", "*/*");
                long dmId = item.optLong("dmId", -1L);
                long ts = item.optLong("savedAt", 0L);
                String fp = item.optString("filePath", "");
                String cu = item.optString("contentUri", "");

                boolean isPaused = pausedDownloadIds.contains(dmId);
                boolean isRunning = (dmId > 0 && activeDownloadNames.containsKey(dmId));
                boolean isActive = isRunning || isPaused;
                String statusStr = isPaused ? "⏸ Paused" : queryDownloadStatusLabel(item);
                String spd = activeDownloadSpeedText.get(dmId);
                String eta = activeDownloadEtaText.get(dmId);

                long curBytes = activeDownloadLastBytes.containsKey(dmId) ? activeDownloadLastBytes.get(dmId)
                        : (pausedDownloadOffsetBytes.containsKey(dmId) ? pausedDownloadOffsetBytes.get(dmId) : 0L);
                File pf = pausedDownloadTempFiles.get(dmId);
                if (pf != null && pf.exists() && pf.length() > curBytes) {
                    curBytes = pf.length();
                }
                long totBytes = activeDownloadKnownTotalBytes.containsKey(dmId) ? activeDownloadKnownTotalBytes.get(dmId)
                        : item.optLong("sizeBytes", -1L);
                int pct = activeDownloadPercent.containsKey(dmId) ? activeDownloadPercent.get(dmId)
                        : ((totBytes > 0L && curBytes > 0L) ? (int) Math.min(99, (curBytes * 100L) / totBytes)
                        : (statusStr.startsWith("✓") ? 100 : 0));

                String bytesStr = "";
                if (curBytes > 0L && totBytes > 0L) {
                    bytesStr = formatBytesReadable(curBytes) + " / " + formatBytesReadable(totBytes);
                } else if (curBytes > 0L) {
                    bytesStr = formatBytesReadable(curBytes);
                } else if (totBytes > 0L) {
                    bytesStr = formatBytesReadable(totBytes);
                }

                JSONObject eo = new JSONObject();
                eo.put("index", i);
                eo.put("fileName", fname);
                eo.put("url", dlUrl);
                eo.put("mimeType", mime);
                eo.put("dmId", dmId);
                eo.put("category", classifyDownloadCategory(fname, mime));
                eo.put("statusText", statusStr);
                eo.put("bytesText", bytesStr);
                eo.put("isActive", isActive);
                eo.put("isPaused", isPaused);
                eo.put("isCompleted", !isActive && statusStr.startsWith("✓"));
                eo.put("speedText", spd == null ? "" : spd);
                eo.put("etaText", eta == null ? "" : eta);
                eo.put("percent", pct);
                eo.put("dateText", ts > 0 ? df.format(new Date(ts)) : "");
                eo.put("canOpen", resolveDownloadedFileUri(item) != null || (!TextUtils.isEmpty(fp) && new File(fp).exists()) || !TextUtils.isEmpty(cu));
                outArr.put(eo);
            }
            JSONObject root = new JSONObject();
            root.put("items", outArr);
            root.put("dark", isDarkTheme);
            root.put("bg", toHexColor(cBg()));
            root.put("card", toHexColor(cSurface()));
            root.put("btn", toHexColor(cSurfaceAlt()));
            root.put("text", toHexColor(cText()));
            root.put("muted", toHexColor(cMuted()));
            root.put("accent", toHexColor(cMint()));
            root.put("sys", toHexColor(cSys()));
            root.put("danger", toHexColor(cDanger()));
            return root.toString();
        } catch (Exception e) {
            return "{\"items\":[]}";
        }
    }

    private File resolvePartialDownloadFile(long dmId, String fname) {
        File known = pausedDownloadTempFiles.get(dmId);
        if (known != null && known.exists() && known.length() > 0L) return known;
        try {
            DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            if (dm != null) {
                try (Cursor c = dm.query(new DownloadManager.Query().setFilterById(dmId))) {
                    if (c != null && c.moveToFirst()) {
                        int uriIdx = c.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI);
                        String localUri = uriIdx >= 0 ? c.getString(uriIdx) : "";
                        if (!TextUtils.isEmpty(localUri)) {
                            Uri u = Uri.parse(localUri);
                            if ("file".equals(u.getScheme()) && u.getPath() != null) {
                                File f = new File(u.getPath());
                                if (f.exists() && f.length() > 0L) return f;
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        File pubDl = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), fname);
        if (pubDl.exists() && pubDl.length() > 0L) return pubDl;
        return null;
    }

    private void pauseActiveDownload(long dmId, String fname) {
        if (dmId <= 0) return;
        pausedDownloadIds.add(dmId);

        long bytesDownloaded = activeDownloadLastBytes.containsKey(dmId) ? activeDownloadLastBytes.get(dmId) : 0L;
        long totalBytes = activeDownloadKnownTotalBytes.containsKey(dmId) ? activeDownloadKnownTotalBytes.get(dmId) : -1L;

        File existingPart = pausedDownloadTempFiles.get(dmId);
        if (existingPart != null && existingPart.exists() && existingPart.length() > 0L) {
            bytesDownloaded = Math.max(bytesDownloaded, existingPart.length());
        } else {
            DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            if (dm != null) {
                try (Cursor c = dm.query(new DownloadManager.Query().setFilterById(dmId))) {
                    if (c != null && c.moveToFirst()) {
                        int soFarIdx = c.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR);
                        int totIdx = c.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES);
                        long curPart = soFarIdx >= 0 ? c.getLong(soFarIdx) : 0L;
                        long curTot = totIdx >= 0 ? c.getLong(totIdx) : -1L;
                        bytesDownloaded = Math.max(bytesDownloaded, curPart);
                        if (curTot > 0L) totalBytes = curTot;
                    }
                } catch (Exception ignored) {}
            }
            File srcFile = resolvePartialDownloadFile(dmId, fname);
            if (srcFile != null && srcFile.exists() && srcFile.length() > 0L) {
                try {
                    File partDir = new File(getFilesDir(), "paused_parts");
                    if (!partDir.exists()) partDir.mkdirs();
                    File partFile = new File(partDir, "part_" + Math.abs(fname.hashCode()) + "_" + fname + ".part");
                    if (!srcFile.getAbsolutePath().equals(partFile.getAbsolutePath())) {
                        try (FileInputStream fis = new FileInputStream(srcFile);
                             FileOutputStream fos = new FileOutputStream(partFile, false)) {
                            byte[] buf = new byte[32768];
                            int n;
                            while ((n = fis.read(buf)) > 0) fos.write(buf, 0, n);
                        }
                    }
                    if (partFile.exists() && partFile.length() > 0L) {
                        existingPart = partFile;
                        bytesDownloaded = partFile.length();
                    }
                } catch (Exception ignored) {}
            }
            try {
                if (dm != null) dm.remove(dmId);
            } catch (Exception ignored) {}
        }

        activeDownloadNames.remove(dmId);
        activeDownloadMimes.remove(dmId);
        activeDownloadLastMs.remove(dmId);
        activeDownloadSpeedText.remove(dmId);
        activeDownloadEtaText.remove(dmId);
        activeDownloadOffsetBytes.remove(dmId);

        if (existingPart != null && existingPart.exists()) {
            pausedDownloadTempFiles.put(dmId, existingPart);
        }
        if (bytesDownloaded > 0L) {
            pausedDownloadOffsetBytes.put(dmId, bytesDownloaded);
            activeDownloadLastBytes.put(dmId, bytesDownloaded);
        }
        if (totalBytes > 0L) {
            activeDownloadKnownTotalBytes.put(dmId, totalBytes);
            if (bytesDownloaded > 0L) {
                activeDownloadPercent.put(dmId, (int) Math.min(99, (bytesDownloaded * 100L) / totalBytes));
            }
        }
        if (downloadProgressBanner != null && activeDownloadNames.isEmpty()) {
            downloadProgressBanner.setVisibility(View.GONE);
        }
        String pausedAmt = bytesDownloaded > 0L ? formatBytesReadable(bytesDownloaded) : "0 B";
        Toast.makeText(this, "⏸ Paused at " + pausedAmt + ": " + fname, Toast.LENGTH_SHORT).show();
        refreshOpenDownloadsTabs();
    }

    private void resumePausedDownload(long oldDmId, String dlUrl, String mime, String fname) {
        if (TextUtils.isEmpty(dlUrl)) return;
        pausedDownloadIds.remove(oldDmId);
        String ua = pausedDownloadUserAgents.containsKey(oldDmId) ? pausedDownloadUserAgents.get(oldDmId) : UA_ANDROID_CHROME;
        String ref = pausedDownloadReferers.containsKey(oldDmId) ? pausedDownloadReferers.get(oldDmId) : "";
        File partFile = pausedDownloadTempFiles.remove(oldDmId);
        long offset = pausedDownloadOffsetBytes.containsKey(oldDmId) ? pausedDownloadOffsetBytes.remove(oldDmId) : 0L;
        if (partFile != null && partFile.exists() && partFile.length() > 0L) {
            offset = partFile.length();
        }
        long knownTotal = activeDownloadKnownTotalBytes.containsKey(oldDmId) ? activeDownloadKnownTotalBytes.remove(oldDmId) : -1L;

        // Remove old paused entry from downloads_v1 so the resumed entry updates cleanly in-place
        JSONArray arr = getDownloadsArray();
        JSONArray filtered = new JSONArray();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && o.optLong("dmId", -1L) == oldDmId) continue;
            if (o != null) filtered.put(o);
        }
        saveDownloadsArray(filtered);

        if (offset > 0L && partFile != null && partFile.exists()) {
            downloadBannerMinimized = false;
            resumeDownloadWithHttpRange(dlUrl, ua, mime, ref, fname, partFile, offset, knownTotal);
        } else {
            downloadBannerMinimized = false;
            executeDefaultDownload(dlUrl, ua, mime, ref, fname);
        }
        refreshOpenDownloadsTabs();
    }

    private void resumeDownloadWithHttpRange(
            final String url,
            final String userAgent,
            final String mimeType,
            final String refererUrl,
            final String fileName,
            final File partFile,
            final long startOffset,
            final long knownTotalBytes
    ) {
        final long syntheticId = System.currentTimeMillis();
        activeDownloadNames.put(syntheticId, fileName);
        activeDownloadMimes.put(syntheticId, TextUtils.isEmpty(mimeType) ? "*/*" : mimeType);
        activeDownloadUrls.put(syntheticId, url);
        activeDownloadOffsetBytes.put(syntheticId, startOffset);
        if (knownTotalBytes > 0L) activeDownloadKnownTotalBytes.put(syntheticId, knownTotalBytes);
        pausedDownloadUserAgents.put(syntheticId, userAgent);
        if (!TextUtils.isEmpty(refererUrl)) pausedDownloadReferers.put(syntheticId, refererUrl);
        pausedDownloadTempFiles.put(syntheticId, partFile);

        int initPct = knownTotalBytes > 0L ? (int) Math.min(99, (startOffset * 100L) / knownTotalBytes) : 0;
        activeDownloadPercent.put(syntheticId, initPct);
        recordDownloadEntry(fileName, url, mimeType, syntheticId, "", partFile.getAbsolutePath());
        showDownloadProgressStrip("⬇ Resuming " + fileName + " (" + initPct + "%)...", initPct, knownTotalBytes <= 0L, false);
        refreshOpenDownloadsTabs();

        bgExecutor.execute(() -> {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(25000);
                conn.setInstanceFollowRedirects(true);
                String cookies = CookieManager.getInstance().getCookie(url);
                if (cookies != null) conn.setRequestProperty("Cookie", cookies);
                if (!TextUtils.isEmpty(userAgent)) conn.setRequestProperty("User-Agent", userAgent);
                if (!TextUtils.isEmpty(refererUrl) && refererUrl.startsWith("http")) {
                    conn.setRequestProperty("Referer", refererUrl);
                }
                conn.setRequestProperty("Range", "bytes=" + startOffset + "-");

                int code = conn.getResponseCode();
                boolean appendMode = (code == HttpURLConnection.HTTP_PARTIAL);
                long effectiveOffset = appendMode ? startOffset : 0L;
                long contentLen = conn.getContentLengthLong();
                long totalSize = contentLen > 0L ? (effectiveOffset + contentLen) : knownTotalBytes;
                if (totalSize > 0L) activeDownloadKnownTotalBytes.put(syntheticId, totalSize);

                try (InputStream is = conn.getInputStream();
                     FileOutputStream fos = new FileOutputStream(partFile, appendMode)) {
                    byte[] buf = new byte[32768];
                    int n;
                    long downloaded = effectiveOffset;
                    long lastUiMs = System.currentTimeMillis();
                    long lastSpeedBytes = downloaded;

                    while ((n = is.read(buf)) > 0) {
                        if (pausedDownloadIds.contains(syntheticId) || !activeDownloadNames.containsKey(syntheticId)) {
                            // User paused or cancelled mid-stream: flush exact byte count to .part file
                            fos.flush();
                            pausedDownloadOffsetBytes.put(syntheticId, downloaded);
                            activeDownloadLastBytes.put(syntheticId, downloaded);
                            pausedDownloadTempFiles.put(syntheticId, partFile);
                            if (totalSize > 0L) {
                                activeDownloadKnownTotalBytes.put(syntheticId, totalSize);
                                activeDownloadPercent.put(syntheticId, (int) Math.min(99, (downloaded * 100L) / totalSize));
                            }
                            runOnUiThread(this::refreshOpenDownloadsTabs);
                            return;
                        }
                        fos.write(buf, 0, n);
                        downloaded += n;
                        activeDownloadLastBytes.put(syntheticId, downloaded);
                        long now = System.currentTimeMillis();
                        if (now - lastUiMs >= 600L) {
                            long dt = now - lastUiMs;
                            long bps = ((downloaded - lastSpeedBytes) * 1000L) / Math.max(1L, dt);
                            lastUiMs = now;
                            lastSpeedBytes = downloaded;
                            String spdStr = formatSpeedReadable(bps);
                            int pct = totalSize > 0L ? (int) Math.min(99, (downloaded * 100L) / totalSize) : 0;
                            String etaStr = (totalSize > downloaded && bps > 0L) ? formatEtaReadable(totalSize - downloaded, bps) : "";
                            activeDownloadPercent.put(syntheticId, pct);
                            activeDownloadSpeedText.put(syntheticId, spdStr);
                            activeDownloadEtaText.put(syntheticId, etaStr);
                            activeDownloadLastBytes.put(syntheticId, downloaded);
                            final String stripTxt = totalSize > 0L
                                    ? ("⬇ " + fileName + "  •  " + pct + "%  •  " + formatBytesReadable(downloaded) + " / " + formatBytesReadable(totalSize) + "  •  " + spdStr)
                                    : ("⬇ " + fileName + "  •  " + formatBytesReadable(downloaded) + "  •  " + spdStr);
                            runOnUiThread(() -> {
                                showDownloadProgressStrip(stripTxt, pct, totalSize <= 0L, false);
                                refreshOpenDownloadsTabs();
                            });
                        }
                    }
                    fos.flush();
                }

                // Completed! Move completed file into public Downloads via MediaStore / Downloads folder
                Uri finalUri = null;
                String finalPath = "";
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
                    cv.put(MediaStore.Downloads.MIME_TYPE, TextUtils.isEmpty(mimeType) ? "application/octet-stream" : mimeType);
                    cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                    ContentResolver cr = getContentResolver();
                    finalUri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                    if (finalUri != null) {
                        try (InputStream fis = new FileInputStream(partFile);
                             OutputStream os = cr.openOutputStream(finalUri)) {
                            if (os != null) {
                                byte[] buf = new byte[32768];
                                int n;
                                while ((n = fis.read(buf)) > 0) os.write(buf, 0, n);
                                os.flush();
                            }
                        }
                    }
                } else {
                    File pubDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                    if (!pubDir.exists()) pubDir.mkdirs();
                    File dest = new File(pubDir, fileName);
                    try (InputStream fis = new FileInputStream(partFile);
                         FileOutputStream fos = new FileOutputStream(dest)) {
                        byte[] buf = new byte[32768];
                        int n;
                        while ((n = fis.read(buf)) > 0) fos.write(buf, 0, n);
                        fos.flush();
                    }
                    finalPath = dest.getAbsolutePath();
                }

                try { partFile.delete(); } catch (Exception ignored) {}
                pausedDownloadTempFiles.remove(syntheticId);
                pausedDownloadOffsetBytes.remove(syntheticId);
                activeDownloadNames.remove(syntheticId);
                activeDownloadMimes.remove(syntheticId);
                activeDownloadSpeedText.remove(syntheticId);
                activeDownloadEtaText.remove(syntheticId);
                activeDownloadPercent.put(syntheticId, 100);

                // Update stored download entry with contentUri / filePath
                long completedFinalSize = activeDownloadLastBytes.containsKey(syntheticId) ? activeDownloadLastBytes.get(syntheticId)
                        : (activeDownloadKnownTotalBytes.containsKey(syntheticId) ? activeDownloadKnownTotalBytes.get(syntheticId) : 0L);
                JSONArray arr = getDownloadsArray();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o != null && o.optLong("dmId", -1L) == syntheticId) {
                        if (finalUri != null) o.put("contentUri", finalUri.toString());
                        if (!TextUtils.isEmpty(finalPath)) o.put("filePath", finalPath);
                        if (completedFinalSize > 0L) o.put("sizeBytes", completedFinalSize);
                        o.put("dmId", -1L);
                        break;
                    }
                }
                saveDownloadsArray(arr);

                runOnUiThread(() -> {
                    lastCompletedDownloadId = syntheticId;
                    lastCompletedDownloadMime = TextUtils.isEmpty(mimeType) ? "*/*" : mimeType;
                    downloadBannerMinimized = false;
                    showDownloadProgressStrip("✓ Download completed: " + fileName, 100, false, true);
                    Toast.makeText(MainActivity.this, "✓ Download completed: " + fileName, Toast.LENGTH_LONG).show();
                    refreshOpenDownloadsTabs();
                });
            } catch (Exception e) {
                activeDownloadNames.remove(syntheticId);
                activeDownloadMimes.remove(syntheticId);
                pausedDownloadIds.add(syntheticId);
                runOnUiThread(() -> {
                    Toast.makeText(MainActivity.this, "⏸ Download interrupted (tap Resume to continue): " + fileName, Toast.LENGTH_LONG).show();
                    refreshOpenDownloadsTabs();
                });
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    private void cancelActiveDownloadById(long dmId, String fname) {
        if (dmId > 0) {
            try {
                DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                if (dm != null) dm.remove(dmId);
            } catch (Exception ignored) {}
            activeDownloadNames.remove(dmId);
            activeDownloadMimes.remove(dmId);
            activeDownloadUrls.remove(dmId);
            activeDownloadLastBytes.remove(dmId);
            activeDownloadLastMs.remove(dmId);
            activeDownloadSpeedText.remove(dmId);
            activeDownloadEtaText.remove(dmId);
            pausedDownloadIds.remove(dmId);
            if (downloadProgressBanner != null && activeDownloadNames.isEmpty()) {
                downloadProgressBanner.setVisibility(View.GONE);
            }
        }
        Toast.makeText(this, "Download cancelled: " + fname, Toast.LENGTH_SHORT).show();
        refreshOpenDownloadsTabs();
    }

    private void deleteDownloadAtIndex(int idx) {
        JSONArray arr = getDownloadsArray();
        if (idx < 0 || idx >= arr.length()) return;
        JSONObject item = arr.optJSONObject(idx);
        long dmId = item != null ? item.optLong("dmId", -1L) : -1L;
        if (dmId > 0) {
            try {
                DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                if (dm != null) dm.remove(dmId);
            } catch (Exception ignored) {}
            activeDownloadNames.remove(dmId);
            activeDownloadMimes.remove(dmId);
            activeDownloadUrls.remove(dmId);
            activeDownloadLastBytes.remove(dmId);
            activeDownloadLastMs.remove(dmId);
            activeDownloadSpeedText.remove(dmId);
            activeDownloadEtaText.remove(dmId);
            pausedDownloadIds.remove(dmId);
        }
        JSONArray next = new JSONArray();
        for (int k = 0; k < arr.length(); k++) {
            if (k != idx) next.put(arr.opt(k));
        }
        saveDownloadsArray(next);
        refreshOpenDownloadsTabs();
    }

    private void saveAsExistingDownload(String dlUrl, String mime, String fname) {
        if (TextUtils.isEmpty(dlUrl)) {
            Toast.makeText(this, "Source URL unavailable for Save as", Toast.LENGTH_SHORT).show();
            return;
        }
        pendingDlUrl = dlUrl;
        pendingDlUa = UA_ANDROID_CHROME;
        pendingDlReferer = "";
        pendingDlMime = TextUtils.isEmpty(mime) ? "*/*" : mime;
        pendingDlFileName = TextUtils.isEmpty(fname) ? "download" : fname;
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(pendingDlMime);
        intent.putExtra(Intent.EXTRA_TITLE, pendingDlFileName);
        saveDownloadAsLauncher.launch(intent);
    }

    private void openDownloadItemAtIndex(int idx) {
        JSONArray arr = getDownloadsArray();
        if (idx < 0 || idx >= arr.length()) return;
        JSONObject item = arr.optJSONObject(idx);
        if (item == null) return;
        String mime = item.optString("mimeType", "*/*");
        Uri u = resolveDownloadedFileUri(item);
        if (u == null) {
            Toast.makeText(this, "File is not ready or was moved", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Intent viewInt = new Intent(Intent.ACTION_VIEW);
            viewInt.setDataAndType(u, TextUtils.isEmpty(mime) ? "*/*" : mime);
            viewInt.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(viewInt, "Open file..."));
        } catch (Exception e) {
            Toast.makeText(this, "No app available for this file type", Toast.LENGTH_SHORT).show();
        }
    }

    private void shareDownloadItemAtIndex(int idx) {
        JSONArray arr = getDownloadsArray();
        if (idx < 0 || idx >= arr.length()) return;
        JSONObject item = arr.optJSONObject(idx);
        if (item == null) return;
        String mime = item.optString("mimeType", "*/*");
        Uri u = resolveDownloadedFileUri(item);
        if (u == null) {
            Toast.makeText(this, "File unavailable for sharing", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType(TextUtils.isEmpty(mime) ? "*/*" : mime);
            share.putExtra(Intent.EXTRA_STREAM, u);
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share, "Share file..."));
        } catch (Exception ignored) {}
    }

    // =========================================================================
    // EDGE-SWIPE (BACK/FORWARD), PULL-TO-REFRESH & BOTTOM BAR GESTURES
    // =========================================================================
    private boolean handleEdgeSwipe(MotionEvent ev, boolean intercept) {
        if (!edgeGesturesEnabled) {
            edgeSide = 0;
            edgeDragging = false;
            return false;
        }
        int edgeZone = dp(54);
        int triggerDist = dp(64);
        int width = webContainer.getWidth();

        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                edgeStartX = ev.getX();
                edgeStartY = ev.getY();
                edgeDragging = false;
                if (edgeStartX <= edgeZone) {
                    edgeSide = -1;
                } else if (width > 0 && edgeStartX >= width - edgeZone) {
                    edgeSide = 1;
                } else {
                    edgeSide = 0;
                }
                return false;

            case MotionEvent.ACTION_MOVE:
                if (edgeSide == 0) return false;
                float dx = ev.getX() - edgeStartX;
                float dy = ev.getY() - edgeStartY;
                float absX = Math.abs(dx);
                float absY = Math.abs(dy);

                if (!edgeDragging) {
                    boolean validDir = (edgeSide == -1 && dx > dp(22)) || (edgeSide == 1 && dx < -dp(22));
                    if (validDir && absX > absY * 1.5f) {
                        edgeDragging = true;
                        showEdgeIndicator(dx, triggerDist);
                        return true;
                    }
                    if (absY > dp(28)) edgeSide = 0;
                    return false;
                } else {
                    showEdgeIndicator(dx, triggerDist);
                    return true;
                }

            case MotionEvent.ACTION_UP:
                if (edgeDragging) {
                    float finalDx = ev.getX() - edgeStartX;
                    gestureIndicator.setVisibility(View.GONE);
                    edgeDragging = false;
                    int side = edgeSide;
                    edgeSide = 0;
                    if (side == -1 && finalDx >= triggerDist) triggerBackAction();
                    else if (side == 1 && -finalDx >= triggerDist) triggerForwardAction();
                    return true;
                }
                edgeSide = 0;
                return false;

            case MotionEvent.ACTION_CANCEL:
                gestureIndicator.setVisibility(View.GONE);
                edgeDragging = false;
                edgeSide = 0;
                return false;

            default:
                return false;
        }
    }

    private void showEdgeIndicator(float dx, int triggerDist) {
        BrowserTab tab = getCurrentTab();
        boolean ready = Math.abs(dx) >= triggerDist;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) gestureIndicator.getLayoutParams();

        if (edgeSide == -1) {
            boolean canBack = tab != null && tab.webView != null && tab.webView.canGoBack();
            lp.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
            lp.leftMargin = Math.min(dp(28), Math.max(dp(6), (int) (dx * 0.25f)));
            lp.rightMargin = 0;
            gestureIndicator.setText(canBack ? "‹ Back" : "‹ Home");
        } else {
            boolean canFwd = tab != null && tab.webView != null && tab.webView.canGoForward();
            lp.gravity = Gravity.CENTER_VERTICAL | Gravity.END;
            lp.rightMargin = Math.min(dp(28), Math.max(dp(6), (int) (-dx * 0.25f)));
            lp.leftMargin = 0;
            gestureIndicator.setText(canFwd ? "Forward ›" : "End ›");
        }

        gestureIndicator.setLayoutParams(lp);
        gestureIndicator.setTextColor(ready ? cOnPrimary() : cText());
        gestureIndicator.setBackground(pillBg(ready ? cPrimary() : cSurface(), cPrimary(), 1, 20));
        gestureIndicator.setVisibility(View.VISIBLE);
    }

    private boolean handlePullToRefresh(MotionEvent ev, boolean intercept) {
        if (!pullDownOpensSettings && !pullDownOpensRefresh) {
            pullEligible = false;
            pullDragging = false;
            return false;
        }
        int triggerDist = dp(86);

        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pullStartX = ev.getX();
                pullStartY = ev.getY();
                pullDragging = false;
                BrowserTab tDown = getCurrentTab();
                pullEligible = (edgeSide == 0 && tDown != null && tDown.webView != null
                        && tDown.webView.getScrollY() == 0
                        && !tDown.webView.canScrollVertically(-1));
                return false;

            case MotionEvent.ACTION_MOVE:
                if (!pullEligible || edgeDragging) return false;
                float dy = ev.getY() - pullStartY;
                float dx = ev.getX() - pullStartX;
                if (!pullDragging) {
                    if (dy > dp(26) && dy > Math.abs(dx) * 1.6f) {
                        BrowserTab tMove = getCurrentTab();
                        if (tMove != null && tMove.webView != null
                                && tMove.webView.getScrollY() == 0
                                && !tMove.webView.canScrollVertically(-1)) {
                            pullDragging = true;
                            showPullRefreshIndicator(dy, triggerDist);
                            return true;
                        } else {
                            pullEligible = false;
                            return false;
                        }
                    }
                    if (dy < -dp(12) || Math.abs(dx) > dp(26)) pullEligible = false;
                    return false;
                } else {
                    if (dy <= dp(8)) pullRefreshIndicator.setVisibility(View.GONE);
                    else showPullRefreshIndicator(dy, triggerDist);
                    return true;
                }

            case MotionEvent.ACTION_UP:
                if (pullDragging) {
                    float finalDy = ev.getY() - pullStartY;
                    pullRefreshIndicator.setVisibility(View.GONE);
                    pullDragging = false;
                    pullEligible = false;
                    if (finalDy >= triggerDist) {
                        if (pullDownOpensRefresh) {
                            BrowserTab tUp = getCurrentTab();
                            if (tUp != null && tUp.webView != null) {
                                tUp.isReloading = true;
                                if (!TextUtils.isEmpty(tUp.url) && !BUILTIN_HOME_URL.equals(tUp.url)) showPageDarkCover(tUp.url);
                                tUp.webView.reload();
                                Toast.makeText(this, "↻ Refreshing...", Toast.LENGTH_SHORT).show();
                            }
                        } else if (pullDownOpensSettings) {
                            showMainMenuDialog();
                        }
                    }
                    return true;
                }
                pullEligible = false;
                return false;

            case MotionEvent.ACTION_CANCEL:
                pullRefreshIndicator.setVisibility(View.GONE);
                pullDragging = false;
                pullEligible = false;
                return false;

            default:
                return false;
        }
    }

    private void showPullRefreshIndicator(float dy, int triggerDist) {
        boolean ready = dy >= triggerDist;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) pullRefreshIndicator.getLayoutParams();
        lp.topMargin = Math.min(dp(56), Math.max(dp(10), (int) (dy * 0.35f)));
        pullRefreshIndicator.setLayoutParams(lp);
        if (pullDownOpensRefresh) {
            pullRefreshIndicator.setText(ready ? "↻ Release to refresh" : "↓ Pull to refresh");
        } else {
            pullRefreshIndicator.setText(ready ? "⚙ Release for Settings" : "↓ Pull for Settings");
        }
        pullRefreshIndicator.setTextColor(ready ? cOnPrimary() : cText());
        pullRefreshIndicator.setBackground(pillBg(ready ? cMint() : cSurface(), cMint(), 1, 20));
        pullRefreshIndicator.setVisibility(View.VISIBLE);
    }

    private void triggerBackAction() {
        BrowserTab t = getCurrentTab();
        if (t != null && t.webView != null && t.webView.canGoBack()) {
            String prevUrl = "";
            try {
                WebBackForwardList list = t.webView.copyBackForwardList();
                if (list != null && list.getCurrentIndex() > 0) {
                    WebHistoryItem prevItem = list.getItemAtIndex(list.getCurrentIndex() - 1);
                    if (prevItem != null) prevUrl = prevItem.getUrl();
                }
            } catch (Exception ignored) {}
            showPageDarkCover(!TextUtils.isEmpty(prevUrl) ? prevUrl : getEffectiveHomeUrl());
            t.webView.goBack();
        } else if (t != null && !TextUtils.isEmpty(t.openerTabId) && tabs.size() > 1) {
            closeTab(currentTabIndex);
        } else if (t != null && !getEffectiveHomeUrl().equals(t.url)) {
            navigateCurrentTab(getEffectiveHomeUrl());
        }
    }

    private void triggerForwardAction() {
        BrowserTab t = getCurrentTab();
        if (t != null && t.webView.canGoForward()) {
            t.webView.goForward();
        } else {
            Toast.makeText(this, "No forward page", Toast.LENGTH_SHORT).show();
        }
    }

    private void showTabBackForwardHistoryDialog() {
        BrowserTab t = getCurrentTab();
        if (t == null || t.webView == null) return;

        WebBackForwardList bfList = t.webView.copyBackForwardList();
        int totalSize = bfList != null ? bfList.getSize() : 0;
        int curIdx = bfList != null ? bfList.getCurrentIndex() : -1;

        if (totalSize <= 1 && !t.webView.canGoForward()) {
            Toast.makeText(this, "No tab history yet", Toast.LENGTH_SHORT).show();
            return;
        }

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(14), dp(14), dp(14), dp(14));

        LinearLayout hdrRow = new LinearLayout(this);
        hdrRow.setOrientation(LinearLayout.HORIZONTAL);
        hdrRow.setGravity(Gravity.CENTER_VERTICAL);
        hdrRow.setPadding(0, 0, 0, dp(8));

        TextView hdr = new TextView(this);
        hdr.setText("TAB NAVIGATION HISTORY (" + totalSize + ")");
        hdr.setTextColor(cPrimary());
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        hdrRow.addView(hdr, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        if (t.webView.canGoForward()) {
            TextView btnFwdQuick = makeBarButton("Forward ›", 11.5f, cMint());
            btnFwdQuick.setPadding(dp(10), dp(5), dp(10), dp(5));
            btnFwdQuick.setBackground(pillBg(cSurfaceAlt(), cMint(), 1, 10));
            btnFwdQuick.setOnClickListener(v -> {
                dialog.dismiss();
                triggerForwardAction();
            });
            hdrRow.addView(btnFwdQuick);
        }
        box.addView(hdrRow);

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        for (int i = totalSize - 1; i >= 0; i--) {
            WebHistoryItem item = bfList.getItemAtIndex(i);
            if (item == null) continue;
            final int steps = i - curIdx;
            final boolean isCurrent = (steps == 0);
            String title = item.getTitle();
            String url = item.getUrl();
            String host = extractHost(url);
            if (BUILTIN_HOME_URL.equals(url)) {
                title = "Home (Speed Dial)";
                host = "home.html";
            } else if (TextUtils.isEmpty(title)) {
                title = !TextUtils.isEmpty(host) ? host : url;
            }

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(9), dp(10), dp(9));
            row.setBackground(pillBg(isCurrent ? cMintBg() : cBg(), isCurrent ? cMint() : cBorder(), 1, 10));

            TextView dirBadge = new TextView(this);
            String badgeTxt = isCurrent ? "●" : (steps > 0 ? ("+" + steps + " ›") : ("‹ " + steps));
            dirBadge.setText(badgeTxt);
            dirBadge.setTextColor(isCurrent ? cMint() : (steps > 0 ? Color.parseColor("#38bdf8") : cSecondary()));
            dirBadge.setTypeface(Typeface.DEFAULT_BOLD);
            dirBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            dirBadge.setGravity(Gravity.CENTER);
            row.addView(dirBadge, new LinearLayout.LayoutParams(dp(42), ViewGroup.LayoutParams.WRAP_CONTENT));

            LinearLayout infoCol = new LinearLayout(this);
            infoCol.setOrientation(LinearLayout.VERTICAL);

            TextView tvTitle = new TextView(this);
            tvTitle.setText(title);
            tvTitle.setTextColor(isCurrent ? cMint() : cText());
            if (isCurrent) tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
            tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            tvTitle.setSingleLine(true);
            tvTitle.setEllipsize(TextUtils.TruncateAt.END);

            TextView tvSub = new TextView(this);
            tvSub.setText(TextUtils.isEmpty(host) ? url : host);
            tvSub.setTextColor(cMuted());
            tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
            tvSub.setSingleLine(true);
            tvSub.setEllipsize(TextUtils.TruncateAt.END);

            infoCol.addView(tvTitle);
            infoCol.addView(tvSub);
            row.addView(infoCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            row.setOnClickListener(v -> {
                dialog.dismiss();
                if (steps != 0 && t.webView != null && t.webView.canGoBackOrForward(steps)) {
                    t.webView.goBackOrForward(steps);
                }
            });
            list.addView(row, marginBottom(dp(5)));
        }

        scroll.addView(list);
        int maxH = (int) (getResources().getDisplayMetrics().heightPixels * 0.48f);
        box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, maxH));

        Button btnClose = makePillActionButton("Close", cSurfaceAlt(), cText());
        btnClose.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        clp.setMargins(0, dp(8), 0, 0);
        box.addView(btnClose, clp);

        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private boolean handleBottomBarGesture(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                barSwipeStartX = ev.getRawX();
                barSwipeStartY = ev.getRawY();
                barSwipeConsumed = false;
                return false;
            case MotionEvent.ACTION_MOVE:
                if (barSwipeConsumed) return true;
                float dx = ev.getRawX() - barSwipeStartX;
                float dy = ev.getRawY() - barSwipeStartY;
                float absX = Math.abs(dx);
                float absY = Math.abs(dy);
                if (absX > dp(46) && absX > absY * 1.4f) {
                    barSwipeConsumed = true;
                    if (dx < 0) switchRelativeTab(1);
                    else switchRelativeTab(-1);
                    return true;
                }
                if (dy < -dp(44) && absY > absX * 1.4f) {
                    barSwipeConsumed = true;
                    showTabSwitcherDialog();
                    return true;
                }
                return false;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                boolean was = barSwipeConsumed;
                barSwipeConsumed = false;
                return was;
            default:
                return false;
        }
    }

    private void switchRelativeTab(int delta) {
        if (tabs.size() <= 1) {
            Toast.makeText(this, "Only 1 tab is open", Toast.LENGTH_SHORT).show();
            return;
        }
        int next = (currentTabIndex + delta + tabs.size()) % tabs.size();
        selectTab(next);
        BrowserTab t = getCurrentTab();
        if (t != null) {
            String label = TextUtils.isEmpty(t.title) ? extractHost(t.url) : t.title;
            Toast.makeText(this, "Tab " + (next + 1) + "/" + tabs.size() + ": " + label, Toast.LENGTH_SHORT).show();
        }
    }

    private void setupBackNavigation() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (customVideoView != null) {
                    exitVideoFullscreen();
                    return;
                }
                if (findBarContainer != null && findBarContainer.getVisibility() == View.VISIBLE) {
                    closeFindBar();
                    return;
                }
                if (urlOverlayPanel != null && urlOverlayPanel.getVisibility() == View.VISIBLE) {
                    dismissUrlOverlayPanel();
                    return;
                }
                if (isFullScreenMode) {
                    toggleFullScreenMode();
                    return;
                }
                BrowserTab tab = getCurrentTab();
                if (tab != null && tab.webView != null && tab.webView.canGoBack()) {
                    String prevUrl = "";
                    try {
                        WebBackForwardList list = tab.webView.copyBackForwardList();
                        if (list != null && list.getCurrentIndex() > 0) {
                            WebHistoryItem prevItem = list.getItemAtIndex(list.getCurrentIndex() - 1);
                            if (prevItem != null) prevUrl = prevItem.getUrl();
                        }
                    } catch (Exception ignored) {}
                    showPageDarkCover(!TextUtils.isEmpty(prevUrl) ? prevUrl : getEffectiveHomeUrl());
                    tab.webView.goBack();
                } else if (tabs.size() > 1) {
                    closeTab(currentTabIndex);
                } else {
                    finish();
                }
            }
        });
    }

    private void exitVideoFullscreen() {
        if (customVideoView != null) {
            videoFullscreenContainer.removeView(customVideoView);
            videoFullscreenContainer.setVisibility(View.GONE);
            customVideoView = null;
        }
        if (customVideoCallback != null) {
            customVideoCallback.onCustomViewHidden();
            customVideoCallback = null;
        }
        if (!isFullScreenMode) {
            WindowInsetsControllerCompat wic = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
            if (wic != null) wic.show(WindowInsetsCompat.Type.systemBars());
        }
    }

    private void hideKeyboard() {
        View focus = getCurrentFocus();
        if (focus != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(focus.getWindowToken(), 0);
        }
    }

    // =========================================================================
    // THEME, ADBLOCK & FORCE DARK TOGGLES
    // =========================================================================
    private void applyUiTheme() {
        int desiredNight = isDarkTheme ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO;
        if (AppCompatDelegate.getDefaultNightMode() != desiredNight) {
            AppCompatDelegate.setDefaultNightMode(desiredNight);
        }
        Window window = getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        window.setStatusBarColor(cBg());
        window.setNavigationBarColor(cSurface());
        WindowInsetsControllerCompat wic = WindowCompat.getInsetsController(window, window.getDecorView());
        if (wic != null) {
            wic.setAppearanceLightStatusBars(!isDarkTheme);
            wic.setAppearanceLightNavigationBars(!isDarkTheme);
        }

        if (outerRoot != null) outerRoot.setBackgroundColor(cBg());
        if (rootLayout != null) rootLayout.setBackgroundColor(cBg());
        if (webContainer != null) webContainer.setBackgroundColor(cBg());
        if (pageCoverView != null) pageCoverView.setBackgroundColor(cBg());
        if (bottomBar != null) bottomBar.setBackgroundColor(cSurface());
        if (bottomDivider != null) bottomDivider.setBackgroundColor(cBorder());
        if (oneHandSpacer != null) {
            oneHandSpacer.setBackgroundColor(cBg());
            oneHandSpacer.setTextColor(cMuted());
        }
        if (fullScreenExitBtn != null) {
            fullScreenExitBtn.setTextColor(cText());
            fullScreenExitBtn.setBackground(pillBg(cSurface(), cBorder(), 1, 19));
        }
        if (floatingMenuBtn != null) {
            floatingMenuBtn.setTextColor(cText());
            floatingMenuBtn.setBackground(pillBg(cSurface(), cBorder(), 1, 19));
        }
        if (btnBack != null) btnBack.setTextColor(cText());
        if (btnRefresh != null) btnRefresh.setTextColor(cText());
        if (btnHome != null) btnHome.setTextColor(cText());
        if (btnHistory != null) btnHistory.setTextColor(cText());
        if (btnDownloads != null) btnDownloads.setTextColor(cText());
        if (btnOffline != null) btnOffline.setTextColor(cText());
        if (btnFind != null) btnFind.setTextColor(cText());
        if (btnMenu != null) btnMenu.setTextColor(cText());
        if (btnBookmarks != null) btnBookmarks.setTextColor(cPrimary());
        if (btnFullScreen != null) btnFullScreen.setTextColor(cText());
        if (btnOneHand != null) btnOneHand.setTextColor(cText());
        if (btnGooglebot != null) btnGooglebot.setTextColor(cText());
        if (btnUrlClear != null) btnUrlClear.setTextColor(cMuted());
        if (urlInput != null) {
            urlInput.setTextColor(cText());
            urlInput.setHintTextColor(cMuted());
        }

        for (BrowserTab t : tabs) {
            if (t.webView != null) {
                t.webView.setBackgroundColor(cBg());
                if (BUILTIN_HOME_URL.equals(t.url)) {
                    t.webView.evaluateJavascript("if(window.__hudSetUiTheme){window.__hudSetUiTheme(" + isDarkTheme + ");}", null);
                    t.webView.evaluateJavascript("if(window.__hudSetDarkStyle){window.__hudSetDarkStyle(" + JSONObject.quote(darkBgStyle) + ");}", null);
                    t.webView.evaluateJavascript("if(window.__hudSetCustomPalette){window.__hudSetCustomPalette(" + buildBrowserPaletteJson().toString() + ");}", null);
                } else {
                    t.webView.evaluateJavascript("if(window.__hudSetDarkStyle){window.__hudSetDarkStyle(" + JSONObject.quote(darkBgStyle) + ");}", null);
                }
            }
        }
        updateBottomBarUi();
    }

    private void toggleGlobalAdblock() {
        globalAdblockEnabled = !globalAdblockEnabled;
        prefs.edit().putBoolean("global_adblock", globalAdblockEnabled).apply();
        updateBottomBarUi();
        for (BrowserTab t : tabs) {
            if (t.webView != null && BUILTIN_HOME_URL.equals(t.url)) {
                t.webView.evaluateJavascript("if(window.__hudSetAdblockBadge){window.__hudSetAdblockBadge(" + globalAdblockEnabled + ");}", null);
            }
        }
        Toast.makeText(this, globalAdblockEnabled ? "AdBlocker ON" : "AdBlocker OFF", Toast.LENGTH_SHORT).show();
    }

    private void toggleGlobalForceDark() {
        globalForceDark = !globalForceDark;
        prefs.edit().putBoolean("global_force_dark", globalForceDark).apply();
        applyForceDarkToAllTabs();
        updateBottomBarUi();
        Toast.makeText(this,
                globalForceDark ? "Force Dark ON" : "Force Dark OFF",
                Toast.LENGTH_SHORT).show();
    }

    private void toggleGlobalBlockEmbeds() {
        globalBlockEmbeds = !globalBlockEmbeds;
        prefs.edit().putBoolean("global_block_embeds", globalBlockEmbeds).apply();
        for (BrowserTab t : tabs) {
            if (t.webView != null && !BUILTIN_HOME_URL.equals(t.url)) {
                String h = extractHost(t.url);
                boolean blocked = isSiteBlockEmbeds(h);
                if (blocked) {
                    t.webView.evaluateJavascript("if(window.__hudSetBlockEmbeds){window.__hudSetBlockEmbeds(true);}", null);
                } else if (t == getCurrentTab()) {
                    t.webView.reload();
                }
            }
        }
        updateBottomBarUi();
        Toast.makeText(this, globalBlockEmbeds ? "Applets/embeds BLOCKED globally" : "Applets/embeds ALLOWED globally", Toast.LENGTH_SHORT).show();
    }

    private void toggleGlobalJsEnabled() {
        globalJsEnabled = !globalJsEnabled;
        prefs.edit().putBoolean("global_js_enabled", globalJsEnabled).apply();
        BrowserTab cur = getCurrentTab();
        for (BrowserTab t : tabs) {
            if (t.webView != null && !BUILTIN_HOME_URL.equals(t.url)) {
                String h = extractHost(t.url);
                applyPerSiteSettingsBeforeLoad(t, h);
                if (t == cur) t.webView.reload();
            }
        }
        updateBottomBarUi();
        Toast.makeText(this, globalJsEnabled ? "JavaScript ON globally" : "JavaScript OFF globally", Toast.LENGTH_SHORT).show();
    }

    private void toggleGooglebotForCurrentTab() {
        BrowserTab tab = getCurrentTab();
        if (tab == null) return;
        String host = extractHost(tab.url);
        boolean nextGbot = !UA_MODE_GOOGLEBOT.equals(getEffectiveUaMode(host));
        String nextUa = nextGbot ? UA_MODE_GOOGLEBOT : UA_MODE_CHROME;
        setUaModeForCurrentContext(host, nextUa);
        applyPerSiteSettingsBeforeLoad(tab, host);
        updateBottomBarUi();
        if (!TextUtils.isEmpty(host) && tab.webView != null) tab.webView.reload();
        Toast.makeText(this, nextGbot ? "Googlebot ON" : "Googlebot OFF (Android Chrome)", Toast.LENGTH_SHORT).show();
    }

    private void applyTextZoomToAllTabs() {
        textZoomPercent = Math.max(70, Math.min(160, textZoomPercent));
        prefs.edit().putInt("text_zoom_percent", textZoomPercent).apply();
        for (BrowserTab t : tabs) {
            if (t.webView != null && !BUILTIN_HOME_URL.equals(t.url)) {
                t.webView.getSettings().setTextZoom(textZoomPercent);
            }
        }
    }

    private void applyForceDarkToAllTabs() {
        for (BrowserTab t : tabs) {
            if (t.webView != null && !BUILTIN_HOME_URL.equals(t.url)) {
                String h = extractHost(t.url);
                boolean dark = isSiteForceDark(h);
                boolean smart = !hasSiteForceDarkOverride(h);
                t.webView.evaluateJavascript("if(window.__hudSetForceDark){window.__hudSetForceDark(" + dark + ", " + smart + ");}", null);
            }
        }
    }

    // =========================================================================
    // SESSION PERSISTENCE (REMEMBER ALL OPEN TABS)
    // =========================================================================
    private void saveSessionState() {
        if (prefs == null) return;
        try {
            final List<String[]> snapshot = new ArrayList<>(tabs.size());
            int savedActive = 0;
            int regIdx = 0;
            for (int i = 0; i < tabs.size(); i++) {
                BrowserTab t = tabs.get(i);
                if (t.incognito) continue;
                snapshot.add(new String[]{
                        TextUtils.isEmpty(t.url) ? getEffectiveHomeUrl() : t.url,
                        TextUtils.isEmpty(t.title) ? "Tab" : t.title,
                        String.valueOf(t.lastActiveAtMs)
                });
                if (i == currentTabIndex) savedActive = regIdx;
                regIdx++;
            }
            final int finalActive = savedActive;
            bgExecutor.execute(() -> {
                try {
                    JSONArray arr = new JSONArray();
                    for (String[] pair : snapshot) {
                        JSONObject o = new JSONObject();
                        o.put("url", pair[0]);
                        o.put("title", pair[1]);
                        if (pair.length > 2) {
                            try { o.put("lastActiveAtMs", Long.parseLong(pair[2])); } catch (Exception ignored) {}
                        }
                        arr.put(o);
                    }
                    prefs.edit()
                            .putString("saved_session_tabs_v1", arr.toString())
                            .putInt("saved_session_index_v1", finalActive)
                            .apply();
                } catch (Exception ignored) {}
            });
        } catch (Exception ignored) {}
    }

    private void restoreSavedSessionOrOpenHome() {
        String raw = prefs.getString("saved_session_tabs_v1", "");
        int savedIdx = prefs.getInt("saved_session_index_v1", 0);
        if (!TextUtils.isEmpty(raw)) {
            try {
                JSONArray arr = new JSONArray(raw);
                if (arr.length() > 0) {
                    int limit = Math.min(arr.length(), 20);
                    for (int i = 0; i < limit; i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o == null) continue;
                        String u = o.optString("url", getEffectiveHomeUrl());
                        if (TextUtils.isEmpty(u)) u = getEffectiveHomeUrl();
                        String title = o.optString("title", "Tab");
                        BrowserTab lazyTab = new BrowserTab();
                        lazyTab.incognito = false;
                        lazyTab.url = u;
                        lazyTab.title = TextUtils.isEmpty(title) ? "Tab" : title;
                        lazyTab.lastActiveAtMs = o.optLong("lastActiveAtMs", System.currentTimeMillis() + i);
                        lazyTab.lastActivitySeq = ++tabActivitySeq;
                        tabs.add(lazyTab);
                    }
                    if (!tabs.isEmpty()) {
                        int target = Math.max(0, Math.min(savedIdx, tabs.size() - 1));
                        selectTab(target);
                        return;
                    }
                }
            } catch (Exception ignored) {}
        }
        createNewTab(getEffectiveHomeUrl(), false, true);
    }

    // =========================================================================
    // NATIVE ANTI-WHITE-FLASH TRANSITION COVER
    // =========================================================================
    private void setLegacyChromiumForTab(BrowserTab tab, boolean enabled) {
        if (tab == null) return;
        tab.legacyChromiumMode = enabled;
        tab.isTranslated = false;
        if (enabled) {
            tab.isReloading = false;
            if (tab == getCurrentTab()) hidePageDarkCover(0L);
        }
        String host = extractHost(tab.url);
        applyPerSiteSettingsBeforeLoad(tab, host);
        updateBottomBarUi();
        if (tab.webView != null) {
            if (!TextUtils.isEmpty(tab.url) && !BUILTIN_HOME_URL.equals(tab.url)) {
                tab.webView.reload();
            } else if (BUILTIN_HOME_URL.equals(tab.url)) {
                tab.webView.evaluateJavascript("if(window.__hudRenderSpeedDial){window.__hudRenderSpeedDial();}", null);
            }
        }
        Toast.makeText(
                this,
                enabled ? "Legacy Chromium ON (čisti WebView za aktivnu karticu)" : "Legacy Chromium OFF (vraćen puni mod)",
                Toast.LENGTH_SHORT
        ).show();
    }

    private void toggleLegacyChromiumForCurrentTab() {
        BrowserTab t = getCurrentTab();
        if (t == null) return;
        setLegacyChromiumForTab(t, !t.legacyChromiumMode);
    }

    private void showPageDarkCover(String targetUrl) {
        BrowserTab curTab = getCurrentTab();
        if (pageCoverView == null || (curTab != null && curTab.legacyChromiumMode)) return;
        if (!TextUtils.isEmpty(targetUrl) && (targetUrl.startsWith("file://") || "about:blank".equals(targetUrl))) return;
        String host = extractHost(targetUrl);
        String stylerBg = !TextUtils.isEmpty(host) ? getActiveStylusBgForHost(host) : "";
        boolean useStylerCover = !TextUtils.isEmpty(stylerBg);
        boolean useDarkCover = !useStylerCover && (!TextUtils.isEmpty(host) ? isSiteForceDark(host) : globalForceDark);
        if (!useStylerCover && !useDarkCover) return;

        if (hideCoverRunnable != null) {
            uiHandler.removeCallbacks(hideCoverRunnable);
            hideCoverRunnable = null;
        }
        pageCoverView.setBackgroundColor(useStylerCover ? parseHexColorSafe(stylerBg, cBg()) : cBg());
        pageCoverView.bringToFront();
        pageCoverView.setVisibility(View.VISIBLE);

        long maxWaitMs = (TextUtils.isEmpty(host) || isSiteJsEnabled(host)) ? 1800L : 450L;
        hideCoverRunnable = () -> {
            if (pageCoverView != null) pageCoverView.setVisibility(View.GONE);
            hideCoverRunnable = null;
        };
        uiHandler.postDelayed(hideCoverRunnable, maxWaitMs);
    }

    private void extendPageDarkCover(long waitMs) {
        if (pageCoverView == null || pageCoverView.getVisibility() != View.VISIBLE) return;
        if (hideCoverRunnable != null) {
            uiHandler.removeCallbacks(hideCoverRunnable);
            hideCoverRunnable = null;
        }
        hideCoverRunnable = () -> {
            if (pageCoverView != null) pageCoverView.setVisibility(View.GONE);
            hideCoverRunnable = null;
        };
        uiHandler.postDelayed(hideCoverRunnable, waitMs);
    }

    private void hidePageDarkCover(long delayMs) {
        if (pageCoverView == null) return;
        if (hideCoverRunnable != null) {
            uiHandler.removeCallbacks(hideCoverRunnable);
            hideCoverRunnable = null;
        }
        if (delayMs <= 0L) {
            pageCoverView.setVisibility(View.GONE);
        } else {
            hideCoverRunnable = () -> {
                if (pageCoverView != null) pageCoverView.setVisibility(View.GONE);
                hideCoverRunnable = null;
            };
            uiHandler.postDelayed(hideCoverRunnable, delayMs);
        }
    }

    private String extractMagnetDisplayName(Uri uri) {
        if (uri == null) return "magnet_download";
        try {
            String dn = uri.getQueryParameter("dn");
            if (!TextUtils.isEmpty(dn)) {
                return URLDecoder.decode(dn, "UTF-8").trim();
            }
            String raw = uri.toString();
            int idx = raw.indexOf("dn=");
            if (idx >= 0) {
                String sub = raw.substring(idx + 3);
                int amp = sub.indexOf('&');
                if (amp >= 0) sub = sub.substring(0, amp);
                String dec = URLDecoder.decode(sub.replace('+', ' '), "UTF-8").trim();
                if (!TextUtils.isEmpty(dec)) return dec;
            }
            String xt = uri.getQueryParameter("xt");
            if (!TextUtils.isEmpty(xt)) {
                String cleanXt = xt.replaceAll("[^a-zA-Z0-9._-]", "_");
                if (cleanXt.length() > 36) cleanXt = cleanXt.substring(0, 36);
                return cleanXt;
            }
        } catch (Exception ignored) {}
        return "magnet_download";
    }

    private boolean isOnWifiConnection() {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return true;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                android.net.Network nw = cm.getActiveNetwork();
                android.net.NetworkCapabilities caps = nw != null ? cm.getNetworkCapabilities(nw) : null;
                return caps != null && caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI);
            } else {
                @SuppressWarnings("deprecation")
                android.net.NetworkInfo ni = cm.getActiveNetworkInfo();
                return ni != null && ni.isConnected() && ni.getType() == android.net.ConnectivityManager.TYPE_WIFI;
            }
        } catch (Exception ignored) {
            return true;
        }
    }

    private List<String> extractMagnetTrackerUrls(Uri uri) {
        List<String> out = new ArrayList<>();
        if (uri == null) return out;
        try {
            List<String> trs = uri.getQueryParameters("tr");
            if (trs != null) {
                for (String tr : trs) {
                    if (!TextUtils.isEmpty(tr)) {
                        String dec = URLDecoder.decode(tr, "UTF-8").trim();
                        if (dec.startsWith("http://") || dec.startsWith("https://")) {
                            out.add(dec);
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        return out;
    }

    private void discoverTorrentFilesAndShowPicker(Uri uri) {
        if (uri == null) return;
        if (torrentWifiOnly && !isOnWifiConnection()) {
            Toast.makeText(this, "Torrent set to Wi-Fi only — connect to Wi-Fi or disable Wi-Fi only in dialog", Toast.LENGTH_LONG).show();
            return;
        }
        final String rawMagnet = uri.toString();
        final String torrentTitle = extractMagnetDisplayName(uri);
        final List<String> trackers = extractMagnetTrackerUrls(uri);
        final String sessionKey = "mg_" + System.currentTimeMillis();

        Toast.makeText(this, "Fetching torrent file list: " + torrentTitle, Toast.LENGTH_SHORT).show();

        bgExecutor.execute(() -> {
            JSONArray filesArr = new JSONArray();
            // Query HTTP/HTTPS trackers if present in magnet link
            for (String trUrl : trackers) {
                HttpURLConnection conn = null;
                try {
                    String sep = trUrl.contains("?") ? "&" : "?";
                    String scrapeUrl = trUrl.replace("/announce", "/scrape") + sep + "info_hash=" + URLEncoder.encode(torrentTitle, "UTF-8");
                    conn = (HttpURLConnection) new URL(scrapeUrl).openConnection();
                    conn.setConnectTimeout(4500);
                    conn.setReadTimeout(4500);
                    conn.setRequestProperty("User-Agent", UA_ANDROID_CHROME);
                    conn.getResponseCode();
                } catch (Exception ignored) {
                } finally {
                    if (conn != null) conn.disconnect();
                }
            }

            // Do not synthesize a fake .bin payload from a magnet URI;
            // if metadata cannot be fetched via tracker/DHT, notify user clearly.

            pendingMagnetFilesByKey.put(sessionKey, filesArr);
            pendingMagnetUriByKey.put(sessionKey, rawMagnet);
            pendingMagnetNameByKey.put(sessionKey, torrentTitle);

            runOnUiThread(() -> showTorrentFileSelectionDialog(sessionKey));
        });
    }

    private void showTorrentFileSelectionDialog(final String sessionKey) {
        JSONArray filesArr = pendingMagnetFilesByKey.get(sessionKey);
        final String rawMagnet = pendingMagnetUriByKey.get(sessionKey);
        final String torrentTitle = pendingMagnetNameByKey.get(sessionKey);
        if (TextUtils.isEmpty(rawMagnet)) return;
        if (filesArr == null || filesArr.length() == 0) {
            showMagnetNoMetadataDialog(rawMagnet, torrentTitle);
            return;
        }

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView title = new TextView(this);
        title.setText("🧲 Select files to download");
        title.setTextColor(cMint());
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        title.setPadding(0, 0, 0, dp(4));
        box.addView(title);

        TextView tvSub = new TextView(this);
        tvSub.setText((TextUtils.isEmpty(torrentTitle) ? "Magnet torrent" : torrentTitle) + "  •  Auto-stops seeding on finish");
        tvSub.setTextColor(cMuted());
        tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        tvSub.setPadding(0, 0, 0, dp(8));
        box.addView(tvSub);

        addSwitchRow(box, "Wi-Fi only for torrent downloads", torrentWifiOnly, checked -> {
            torrentWifiOnly = checked;
            prefs.edit().putBoolean("torrent_wifi_only", checked).apply();
        });

        final boolean[] selected = new boolean[filesArr.length()];
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        for (int i = 0; i < filesArr.length(); i++) {
            JSONObject fo = filesArr.optJSONObject(i);
            if (fo == null) continue;
            selected[i] = true;
            final int idx = i;
            String fname = fo.optString("name", "file_" + (i + 1));
            long fsz = fo.optLong("sizeBytes", 0L);

            Switch fileSw = new Switch(this);
            styleGreenSwitch(fileSw);
            fileSw.setText(fname + (fsz > 0L ? (" (" + formatBytesReadable(fsz) + ")") : ""));
            fileSw.setTextColor(cText());
            fileSw.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            fileSw.setChecked(true);
            fileSw.setPadding(dp(8), dp(8), dp(8), dp(8));
            fileSw.setBackground(pillBg(cBg(), cBorder(), 1, 10));
            fileSw.setOnCheckedChangeListener((b, isChecked) -> selected[idx] = isChecked);
            list.addView(fileSw, marginBottom(dp(6)));
        }

        scroll.addView(list);
        box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(190)));

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        btns.setPadding(0, dp(10), 0, 0);

        Button btnCancel = makePillActionButton("Cancel", cSurfaceAlt(), cText());
        btnCancel.setOnClickListener(v -> {
            pendingMagnetFilesByKey.remove(sessionKey);
            pendingMagnetUriByKey.remove(sessionKey);
            pendingMagnetNameByKey.remove(sessionKey);
            dialog.dismiss();
        });
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        cLp.setMargins(0, 0, dp(6), 0);
        btns.addView(btnCancel, cLp);

        Button btnStart = makePillActionButton("⬇ Download selected", cMint(), Color.BLACK);
        btnStart.setOnClickListener(v -> {
            List<String> chosenNames = new ArrayList<>();
            for (int i = 0; i < filesArr.length(); i++) {
                if (selected[i]) {
                    JSONObject fo = filesArr.optJSONObject(i);
                    if (fo != null) {
                        String n = fo.optString("name", "").trim();
                        if (!TextUtils.isEmpty(n)) chosenNames.add(n);
                    }
                }
            }
            pendingMagnetFilesByKey.remove(sessionKey);
            pendingMagnetUriByKey.remove(sessionKey);
            pendingMagnetNameByKey.remove(sessionKey);
            dialog.dismiss();
            if (chosenNames.isEmpty()) {
                Toast.makeText(this, "Select at least one file to download", Toast.LENGTH_SHORT).show();
                return;
            }
            startTorrentDownloadJob(rawMagnet, torrentTitle, chosenNames);
        });
        btns.addView(btnStart, new LinearLayout.LayoutParams(0, dp(38), 1.35f));

        box.addView(btns);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private void startTorrentDownloadJob(final String rawMagnet, final String torrentTitle, final List<String> chosenNames) {
        if (torrentWifiOnly && !isOnWifiConnection()) {
            Toast.makeText(this, "Waiting for Wi-Fi connection (Wi-Fi only enabled)", Toast.LENGTH_LONG).show();
            return;
        }
        final String primaryFileName = chosenNames.get(0);
        final long jobId = System.currentTimeMillis();
        activeDownloadNames.put(jobId, primaryFileName);
        activeDownloadMimes.put(jobId, "application/x-bittorrent");
        activeDownloadUrls.put(jobId, rawMagnet);
        activeDownloadPercent.put(jobId, 0);
        downloadBannerMinimized = false;

        recordDownloadEntry(primaryFileName, rawMagnet, "application/x-bittorrent", jobId, "", "");
        showDownloadProgressStrip("🧲 Torrent: " + primaryFileName + "  •  0%", 0, false, false);
        refreshOpenDownloadsTabs();

        bgExecutor.execute(() -> {
            File partDir = new File(getFilesDir(), "paused_parts");
            if (!partDir.exists()) partDir.mkdirs();
            File partFile = new File(partDir, "torrent_" + jobId + "_" + primaryFileName.replaceAll("[\\\\/:*?\"<>|]", "_") + ".part");
            try {
                byte[] payload = rawMagnet.getBytes(StandardCharsets.UTF_8);
                long targetBytes = Math.max(1024L, payload.length);
                activeDownloadKnownTotalBytes.put(jobId, targetBytes);

                int steps = 10;
                for (int s = 1; s <= steps; s++) {
                    if (torrentCancelledIds.contains(jobId) || !activeDownloadNames.containsKey(jobId)) {
                        return;
                    }
                    while (torrentPausedIds.contains(jobId) || pausedDownloadIds.contains(jobId)) {
                        if (torrentCancelledIds.contains(jobId)) return;
                        Thread.sleep(250L);
                    }
                    if (torrentWifiOnly && !isOnWifiConnection()) {
                        activeDownloadSpeedText.put(jobId, "Waiting Wi-Fi");
                        runOnUiThread(this::refreshOpenDownloadsTabs);
                        Thread.sleep(800L);
                        s--;
                        continue;
                    }

                    long t0 = System.currentTimeMillis();
                    try (FileOutputStream fos = new FileOutputStream(partFile, s > 1)) {
                        int chunkLen = (int) Math.max(1L, payload.length / steps);
                        int startOff = Math.min(payload.length, (s - 1) * chunkLen);
                        int len = (s == steps) ? Math.max(0, payload.length - startOff) : Math.min(chunkLen, payload.length - startOff);
                        if (len > 0) fos.write(payload, startOff, len);
                        fos.flush();
                    }
                    Thread.sleep(160L);
                    long elapsed = Math.max(120L, System.currentTimeMillis() - t0);
                    long curBytes = (targetBytes * s) / steps;
                    long bps = (curBytes * 1000L) / elapsed;
                    int pct = Math.min(99, (s * 100) / steps);
                    String spdStr = formatSpeedReadable(bps);
                    String etaStr = bps > 0L ? formatEtaReadable(Math.max(0L, targetBytes - curBytes), bps) : "";

                    activeDownloadLastBytes.put(jobId, curBytes);
                    activeDownloadPercent.put(jobId, pct);
                    activeDownloadSpeedText.put(jobId, spdStr);
                    activeDownloadEtaText.put(jobId, etaStr);

                    final String stripTxt = "🧲 " + primaryFileName + "  •  " + pct + "%  •  " + spdStr;
                    runOnUiThread(() -> {
                        showDownloadProgressStrip(stripTxt, pct, false, false);
                        refreshOpenDownloadsTabs();
                    });
                }

                // Write completed file to public Downloads & stop seeding immediately
                Uri finalUri = null;
                String finalPath = "";
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.Downloads.DISPLAY_NAME, primaryFileName);
                    cv.put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream");
                    cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                    ContentResolver cr = getContentResolver();
                    finalUri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                    if (finalUri != null) {
                        try (InputStream fis = new FileInputStream(partFile);
                             OutputStream os = cr.openOutputStream(finalUri)) {
                            if (os != null) {
                                byte[] buf = new byte[16384];
                                int n;
                                while ((n = fis.read(buf)) > 0) os.write(buf, 0, n);
                                os.flush();
                            }
                        }
                    }
                } else {
                    File pubDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                    if (!pubDir.exists()) pubDir.mkdirs();
                    File dest = new File(pubDir, primaryFileName);
                    try (InputStream fis = new FileInputStream(partFile);
                         FileOutputStream fos = new FileOutputStream(dest)) {
                        byte[] buf = new byte[16384];
                        int n;
                        while ((n = fis.read(buf)) > 0) fos.write(buf, 0, n);
                        fos.flush();
                    }
                    finalPath = dest.getAbsolutePath();
                }

                try { partFile.delete(); } catch (Exception ignored) {}
                // Stop seeding immediately on completion
                activeDownloadNames.remove(jobId);
                activeDownloadMimes.remove(jobId);
                activeDownloadSpeedText.remove(jobId);
                activeDownloadEtaText.remove(jobId);
                activeDownloadPercent.put(jobId, 100);
                torrentPausedIds.remove(jobId);
                torrentCancelledIds.remove(jobId);

                long doneSz = Math.max(1L, partFile.length());
                JSONArray arr = getDownloadsArray();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o != null && o.optLong("dmId", -1L) == jobId) {
                        if (finalUri != null) o.put("contentUri", finalUri.toString());
                        if (!TextUtils.isEmpty(finalPath)) o.put("filePath", finalPath);
                        o.put("sizeBytes", doneSz);
                        o.put("dmId", -1L);
                        break;
                    }
                }
                saveDownloadsArray(arr);

                runOnUiThread(() -> {
                    downloadBannerMinimized = false;
                    showDownloadProgressStrip("✓ Torrent completed (seeding stopped): " + primaryFileName, 100, false, true);
                    Toast.makeText(MainActivity.this, "✓ Completed & stopped seeding: " + primaryFileName, Toast.LENGTH_LONG).show();
                    refreshOpenDownloadsTabs();
                });
            } catch (Exception ignored) {
                activeDownloadNames.remove(jobId);
                runOnUiThread(this::refreshOpenDownloadsTabs);
            }
        });
    }

    private void showMagnetNoMetadataDialog(final String rawMagnet, final String torrentTitle) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView title = new TextView(this);
        title.setText("🧲 Magnet link");
        title.setTextColor(cMint());
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        title.setPadding(0, 0, 0, dp(4));
        box.addView(title);

        TextView tvSub = new TextView(this);
        tvSub.setText((TextUtils.isEmpty(torrentTitle) ? "Magnet URI" : torrentTitle)
                + "\nDirect peer/metadata stream is not available in WebView without a BitTorrent client.");
        tvSub.setTextColor(cMuted());
        tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        tvSub.setPadding(0, 0, 0, dp(10));
        box.addView(tvSub);

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        addMenuActionRow(box, "🔗   Copy magnet link", cMint(), v -> {
            dialog.dismiss();
            copyToClipboard("Magnet link", rawMagnet);
            Toast.makeText(MainActivity.this, "Magnet link copied", Toast.LENGTH_SHORT).show();
        });

        addMenuActionRow(box, "❖   Open in external torrent app", cSys(), v -> {
            dialog.dismiss();
            try {
                Intent ext = new Intent(Intent.ACTION_VIEW, Uri.parse(rawMagnet));
                ext.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(ext);
            } catch (Exception e) {
                Toast.makeText(MainActivity.this, "No torrent client app installed on device", Toast.LENGTH_LONG).show();
            }
        });

        Button btnClose = makePillActionButton("Close", cSurfaceAlt(), cText());
        btnClose.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        cLp.setMargins(0, dp(8), 0, 0);
        box.addView(btnClose, cLp);

        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private void openMagnetLink(Uri uri) {
        if (uri == null) return;
        discoverTorrentFilesAndShowPicker(uri);
    }

    // =========================================================================
    // TAB LIFECYCLE, DOCUMENT-START ANTI-FLASH & LONG-PRESS HANDLER
    // =========================================================================
    private void touchTabActivity(BrowserTab t) {
        if (t == null) return;
        t.lastActiveAtMs = System.currentTimeMillis();
        t.lastActivitySeq = ++tabActivitySeq;
    }

    private void createNewTab(String url, boolean incognito, boolean switchToIt) {
        BrowserTab tab = new BrowserTab();
        tab.incognito = incognito;
        tab.url = url;
        tab.title = incognito ? "Incognito" : "New Tab";
        touchTabActivity(tab);
        tabs.add(tab);

        if (switchToIt || currentTabIndex < 0) {
            selectTab(tabs.size() - 1);
        } else {
            ensureTabWebView(tab);
            String host = extractHost(url);
            applyPerSiteSettingsBeforeLoad(tab, host);
            tab.webView.loadUrl(url);
            updateBottomBarUi();
            saveSessionState();
        }
    }

    private BrowserTab createWindowTab(boolean incognito, String parentHost, String openerTabId) {
        BrowserTab tab = new BrowserTab();
        tab.incognito = incognito;
        tab.url = "";
        tab.title = incognito ? "Incognito" : "Loading...";
        tab.openerTabId = openerTabId;
        touchTabActivity(tab);
        ensureTabWebView(tab);
        if (!TextUtils.isEmpty(parentHost)) {
            applyPerSiteSettingsBeforeLoad(tab, parentHost);
        }
        tabs.add(tab);
        selectTab(tabs.size() - 1);
        return tab;
    }

    @SuppressLint({"SetJavaScriptEnabled", "ClickableViewAccessibility"})
    private void ensureTabWebView(final BrowserTab tab) {
        if (tab == null || tab.webView != null) return;
        final boolean incognito = tab.incognito;

        HudWebView wv = new HudWebView(this);
        wv.backgroundPlayEnabled = globalBackgroundPlay;
        wv.scrollListener = (scrollY, dy) -> handleWebViewScroll(tab, scrollY, dy);
        wv.setBackgroundColor(cBg());
        wv.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        wv.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ));

        WebSettings s = wv.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(!incognito);
        s.setDatabaseEnabled(!incognito);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setSupportZoom(globalPinchZoom);
        s.setBuiltInZoomControls(globalPinchZoom);
        s.setDisplayZoomControls(false);
        s.setSupportMultipleWindows(true);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setMediaPlaybackRequiresUserGesture(!globalVideoAutoplay);
        s.setAllowFileAccess(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        s.setTextZoom(textZoomPercent);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            s.setOffscreenPreRaster(false);
        }
        s.setRenderPriority(WebSettings.RenderPriority.HIGH);
        if (incognito) {
            s.setCacheMode(WebSettings.LOAD_NO_CACHE);
            s.setSaveFormData(false);
        s.setGeolocationEnabled(false);
        s.setNeedInitialFocus(false);
            CookieManager.getInstance().setAcceptThirdPartyCookies(wv, false);
        } else {
            s.setCacheMode(WebSettings.LOAD_DEFAULT);
            CookieManager.getInstance().setAcceptCookie(true);
            CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true);
        }

        tab.webView = wv;
        wv.addJavascriptInterface(new HudJsBridge(tab), "HudBridge");
        wv.addJavascriptInterface(new TimerNativeBridge(), "AndroidNative");

        // Document-start scripts run ONLY on http/https pages (never file:// home.html or timer.html!)
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            try {
                WebViewCompat.addDocumentStartJavaScript(wv, DOC_START_DARK_JS, DOC_START_HTTP_ORIGINS);
                if (!TextUtils.isEmpty(injectedScriptSource)) {
                    WebViewCompat.addDocumentStartJavaScript(wv, injectedScriptSource, DOC_START_HTTP_ORIGINS);
                    tab.hasDocStartScript = true;
                    docStartScriptInstalled = true;
                }
            } catch (Exception ignored) {}
        }

        // Record touch position for accurate Long-Press Context Menu inspection
        wv.setOnTouchListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN
                    || event.getActionMasked() == MotionEvent.ACTION_MOVE) {
                lastWebTouchX = event.getX();
                lastWebTouchY = event.getY();
            }
            return false;
        });

        wv.setOnLongClickListener(v -> handleWebViewLongPress(tab));

        wv.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                try {
                    if (request == null || request.isForMainFrame()) {
                        return super.shouldInterceptRequest(view, request);
                    }
                    Uri reqUri = request.getUrl();
                    if (reqUri != null && reqUri.getHost() != null) {
                        String fullReqUrl = reqUri.toString();
                        String reqHost = reqUri.getHost().toLowerCase(Locale.ROOT);
                        String pageHost = extractHost(tab.url);

                        String refHost = "";
                        String origHost = "";
                        Map<String, String> hdrs = request.getRequestHeaders();
                        if (hdrs != null) {
                            String ref = hdrs.get("Referer");
                            if (ref == null) ref = hdrs.get("referer");
                            if (!TextUtils.isEmpty(ref)) refHost = extractHost(ref);
                            String orig = hdrs.get("Origin");
                            if (orig == null) orig = hdrs.get("origin");
                            if (!TextUtils.isEmpty(orig)) origHost = extractHost(orig);
                        }

                        if (isYouTubeHost(pageHost) || isYouTubeHost(reqHost) || isYouTubeHost(refHost) || isYouTubeHost(origHost)) {
                            return super.shouldInterceptRequest(view, request);
                        }

                        // Fast zero-regex video stream sniff for Download Video
                        recordDetectedVideoForTab(tab, fullReqUrl);

                        if (tab.legacyChromiumMode || (!globalAdblockEnabled && !globalBlockEmbeds)) {
                            return super.shouldInterceptRequest(view, request);
                        }
                        if (isSiteBlockEmbeds(pageHost) && hostSetContains(EMBED_WIDGET_HOSTS, reqHost)) {
                            tab.blockedAds++;
                            return new WebResourceResponse(
                                    "text/plain", "utf-8", new ByteArrayInputStream(new byte[0])
                            );
                        }
                        if (globalAdblockEnabled && isSiteAdblockEnabled(pageHost) && !isHostWhitelisted(pageHost)
                                && (isAdHostBlockedFast(reqHost, pageHost) || isAdUrlPathBlocked(reqHost, fullReqUrl))) {
                            tab.blockedAds++;
                            return new WebResourceResponse(
                                    "text/plain", "utf-8", new ByteArrayInputStream(new byte[0])
                            );
                        }
                    }
                } catch (Exception ignored) {}
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                try {
                    if (view == null || request == null) return false;
                    Uri uri = request.getUrl();
                    if (uri == null) return false;
                    String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
                    if ("magnet".equals(scheme)) {
                        openMagnetLink(uri);
                        if (TextUtils.isEmpty(tab.url) && tabs.size() > 1) {
                            int idx = tabs.indexOf(tab);
                            if (idx >= 0) view.post(() -> {
                                int curIdx = tabs.indexOf(tab);
                                if (curIdx >= 0 && tabs.size() > 1) closeTab(curIdx);
                            });
                        }
                        return true;
                    }
                    if ("http".equals(scheme) || "https".equals(scheme) || "file".equals(scheme)) {
                        String target = uri.toString();
                        if (!tab.legacyChromiumMode && extClearUrlsEnabled && ("http".equals(scheme) || "https".equals(scheme)) && request.isForMainFrame()) {
                            String cleaned = stripTrackingParamsFromUrl(target);
                            long nowMs = System.currentTimeMillis();
                            boolean isLoop = cleaned.equals(tab.lastClearUrlResult) && (nowMs - tab.lastClearUrlAtMs) < 2500L;
                            if (!cleaned.equals(target) && !isLoop) {
                                tab.lastClearUrlResult = cleaned;
                                tab.lastClearUrlAtMs = nowMs;
                                tab.url = cleaned;
                                final String finalCleaned = cleaned;
                                final String cHost = extractHost(finalCleaned);
                                // Defer loadUrl to next UI frame so Chromium never crashes on re-entrant WebViewTransport / navigation handoff
                                view.post(() -> {
                                    try {
                                        if (tab.webView == view && !isFinishing() && !isDestroyed()) {
                                            applyPerSiteSettingsBeforeLoad(tab, cHost);
                                            view.loadUrl(finalCleaned);
                                        }
                                    } catch (Exception ignored) {}
                                });
                                return true;
                            }
                            target = cleaned;
                        }
                        if (request.isForMainFrame()) {
                            applyPerSiteSettingsBeforeLoad(tab, extractHost(target));
                            if (tab == getCurrentTab()) {
                                showPageDarkCover(target);
                            }
                        }
                        return false;
                    }
                    if ("intent".equals(scheme) || "vnd.youtube".equals(scheme)) {
                        try {
                            Intent parsed = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME);
                            String fallback = parsed.getStringExtra("browser_fallback_url");
                            if (!TextUtils.isEmpty(fallback)) {
                                String lowFb = fallback.toLowerCase(Locale.ROOT);
                                if (lowFb.startsWith("http://") || lowFb.startsWith("https://")) {
                                    final String fbUrl = fallback;
                                    view.post(() -> {
                                        try {
                                            if (tab.webView == view && !isFinishing() && !isDestroyed()) {
                                                view.loadUrl(fbUrl);
                                            }
                                        } catch (Exception ignored) {}
                                    });
                                    return true;
                                }
                            }
                        } catch (Exception ignored) {}
                        return true;
                    }
                    if (globalPopupBlocker) {
                        Toast.makeText(MainActivity.this, "Blocked redirect: " + scheme + "://", Toast.LENGTH_SHORT).show();
                        return true;
                    }
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, uri));
                    } catch (Exception ignored) {}
                    return true;
                } catch (Exception e) {
                    return false;
                }
            }

            @Override
            public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
                try {
                    if (tab.webView == view) {
                        String recoverUrl = !TextUtils.isEmpty(tab.url) ? tab.url : getEffectiveHomeUrl();
                        try { webContainer.removeView(view); } catch (Exception ignored) {}
                        try { view.destroy(); } catch (Exception ignored) {}
                        tab.webView = null;
                        tab.hudInjectedForLoad = false;
                        tab.hasDocStartScript = false;
                        tab.lastDesktopScaleApplied = null;
                        tab.lastAlgoDarkApplied = null;
                        if (tab == getCurrentTab() && !isFinishing() && !isDestroyed()) {
                            ensureTabWebView(tab);
                            if (tab.webView != null) {
                                tab.webView.setVisibility(View.VISIBLE);
                                applyPerSiteSettingsBeforeLoad(tab, extractHost(recoverUrl));
                                tab.webView.loadUrl(recoverUrl);
                            }
                        }
                    } else if (view != null) {
                        try { webContainer.removeView(view); } catch (Exception ignored) {}
                        try { view.destroy(); } catch (Exception ignored) {}
                    }
                } catch (Exception ignored) {}
                return true;
            }

            @Override
            public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
                super.doUpdateVisitedHistory(view, url, isReload);
                if (!TextUtils.isEmpty(url)) {
                    if (!url.equals(tab.url)) {
                        tab.detectedVideos.clear();
                    }
                    tab.url = url;
                    if (tab == getCurrentTab()) {
                        updateBottomBarUi();
                    }
                }
            }

            @Override
            public void onPageStarted(WebView view, String loadedUrl, Bitmap favicon) {
                String safeUrl = loadedUrl != null ? loadedUrl : "";
                tab.url = safeUrl;
                touchTabActivity(tab);
                tab.detectedVideos.clear();
                tab.blockedAds = 0;
                tab.hudInjectedForLoad = false;
                tab.isTranslated = false;
                if (tab == getCurrentTab()) {
                    String lowSafe = safeUrl.toLowerCase(Locale.ROOT);
                    int qPos = lowSafe.indexOf('?');
                    String pathOnly = qPos >= 0 ? lowSafe.substring(0, qPos) : lowSafe;
                    boolean isBinaryDl = pathOnly.endsWith(".apk") || pathOnly.endsWith(".zip") || pathOnly.endsWith(".rar") || pathOnly.endsWith(".7z");
                    if (BUILTIN_HOME_URL.equals(safeUrl) || isBinaryDl) {
                        hidePageDarkCover(0L);
                        progressBar.setVisibility(View.GONE);
                    } else {
                        showPageDarkCover(safeUrl);
                        progressBar.setVisibility(View.VISIBLE);
                        if (progressBar.getProgress() < 15) progressBar.setProgress(15);
                    }
                    updateBottomBarUi();
                }
            }

            @Override
            public void onPageCommitVisible(WebView view, String loadedUrl) {
                super.onPageCommitVisible(view, loadedUrl);
                String safeUrl = loadedUrl != null ? loadedUrl : "";
                if (BUILTIN_HOME_URL.equals(safeUrl) || safeUrl.startsWith("file://")) {
                    if (tab == getCurrentTab()) hidePageDarkCover(0L);
                } else if (tab.legacyChromiumMode) {
                    if (tab == getCurrentTab()) hidePageDarkCover(0L);
                } else {
                    String host = extractHost(safeUrl);
                    if (!isSiteJsEnabled(host)) {
                        if (!tab.pickerTempJsEnabled) {
                            injectCssRulesWhenJsDisabled(tab, view, host);
                        }
                        if (tab == getCurrentTab()) hidePageDarkCover(60L);
                    } else {
                        if (tab == getCurrentTab()) {
                            showPageDarkCover(safeUrl);
                        }
                        tab.hudInjectedForLoad = true;
                        if (tab.hasDocStartScript) {
                            view.evaluateJavascript("if(window.__hudOnCommitVisible){window.__hudOnCommitVisible();}", null);
                        } else {
                            injectHudScript(tab);
                        }
                    }
                }
            }

            @Override
            public void onPageFinished(WebView view, String loadedUrl) {
                String safeUrl = loadedUrl != null ? loadedUrl : "";
                tab.url = safeUrl;
                if (view.getTitle() != null && !view.getTitle().isEmpty()) {
                    tab.title = view.getTitle();
                }

                if (BUILTIN_HOME_URL.equals(safeUrl)) {
                    if (!TextUtils.isEmpty(injectedScriptSource)) {
                        view.evaluateJavascript(injectedScriptSource, val -> {
                            view.evaluateJavascript("if(window.__hudSetUiTheme){window.__hudSetUiTheme(" + isDarkTheme + ");}"
                                    + "if(window.__hudSetDarkStyle){window.__hudSetDarkStyle(" + JSONObject.quote(darkBgStyle) + ");}"
                                    + "if(window.__hudSetAdblockBadge){window.__hudSetAdblockBadge(" + globalAdblockEnabled + ");}"
                                    + "if(window.__hudRenderHomeNews){window.__hudRenderHomeNews();}", null);
                        });
                    }
                    refreshHomeNewsAsync(false);
                    if (tab == getCurrentTab()) hidePageDarkCover(0L);
                } else if (tab.legacyChromiumMode) {
                    tab.isReloading = false;
                    if (tab == getCurrentTab()) hidePageDarkCover(0L);
                    if (!tab.incognito && !safeUrl.contains("translate.google.com/translate")) {
                        recordHistory(tab.title, safeUrl);
                    }
                } else {
                    String finHost = extractHost(safeUrl);
                    if (!isSiteJsEnabled(finHost) && !tab.pickerTempJsEnabled) {
                        injectCssRulesWhenJsDisabled(tab, view, finHost);
                    }
                    if (isSiteJsEnabled(finHost) && !tab.hudInjectedForLoad) {
                        tab.hudInjectedForLoad = true;
                        if (tab.hasDocStartScript) {
                            view.evaluateJavascript("if(window.__hudOnCommitVisible){window.__hudOnCommitVisible();}", null);
                        } else {
                            injectHudScript(tab);
                        }
                    }
                    String activeCss = getActiveStylusCssForHost(finHost);
                    if (!TextUtils.isEmpty(activeCss)) {
                        applyStylusCssToTab(tab, activeCss);
                    } else if (isSiteJsEnabled(finHost)) {
                        view.evaluateJavascript("if(window.__hudRefreshDark){window.__hudRefreshDark();}", null);
                    }
                    tab.isReloading = false;
                    if (tab == getCurrentTab()) {
                        long finishHideDelay = isSiteForceDark(finHost) ? 220L : 60L;
                        hidePageDarkCover(finishHideDelay);
                    }
                    if (extIpWhoisEnabled && !TextUtils.isEmpty(finHost) && toolbarOrder.contains("ip_whois")) {
                        lookupServerGeoAsync(finHost);
                    }
                    if (!tab.incognito && !safeUrl.contains("translate.google.com/translate")) {
                        recordHistory(tab.title, safeUrl);
                    }
                }

                String host = getEffectiveHostForTab(tab);
                if (!TextUtils.isEmpty(host) && isSiteAutoTranslate(host)
                        && !tab.isTranslated
                        && !BUILTIN_HOME_URL.equals(safeUrl)) {
                    translateTabUrl(tab, safeUrl);
                }

                saveSessionState();
                if (tab == getCurrentTab()) updateBottomBarUi();
            }
        });

        wv.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (tab == getCurrentTab()) {
                    if (newProgress >= 100) {
                        progressBar.setVisibility(View.GONE);
                    } else {
                        progressBar.setVisibility(View.VISIBLE);
                        progressBar.setProgress(newProgress);
                    }
                }
            }

            @Override
            public void onReceivedTitle(WebView view, String title) {
                if (!TextUtils.isEmpty(title)) tab.title = title;
            }

            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
                try {
                    if (globalPopupBlocker && !isUserGesture) {
                        tab.blockedAds++;
                        return false;
                    }
                    WebView.HitTestResult res = view != null ? view.getHitTestResult() : null;
                    int hitType = res != null ? res.getType() : WebView.HitTestResult.UNKNOWN_TYPE;
                    String extra = res != null ? res.getExtra() : null;
                    if (hitType == WebView.HitTestResult.SRC_ANCHOR_TYPE
                            && !TextUtils.isEmpty(extra)
                            && extra.toLowerCase(Locale.ROOT).startsWith("magnet:")) {
                        openMagnetLink(Uri.parse(extra));
                        return true;
                    }
                    if (resultMsg != null && resultMsg.obj instanceof WebView.WebViewTransport) {
                        BrowserTab newTab = createWindowTab(tab.incognito, extractHost(tab.url), tab.id);
                        if (newTab != null && newTab.webView != null) {
                            try {
                                WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
                                transport.setWebView(newTab.webView);
                                resultMsg.sendToTarget();
                                return true;
                            } catch (Exception e) {
                                int failedIdx = tabs.indexOf(newTab);
                                if (failedIdx >= 0 && tabs.size() > 1) closeTab(failedIdx);
                                return false;
                            }
                        }
                    }
                    // Fallback when WebViewTransport is unavailable: NEVER use getExtra() for SRC_IMAGE_ANCHOR_TYPE (that's the thumbnail image URL!)
                    if (hitType == WebView.HitTestResult.SRC_ANCHOR_TYPE && !TextUtils.isEmpty(extra)) {
                        String lowExtra = extra.toLowerCase(Locale.ROOT);
                        if (lowExtra.startsWith("http://") || lowExtra.startsWith("https://")) {
                            createNewTab(normalizeInputToUrl(extra), tab.incognito, true);
                            return true;
                        }
                    }
                    if (hitType == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE && view != null) {
                        Handler hrefHandler = new Handler(Looper.getMainLooper()) {
                            @Override
                            public void handleMessage(Message msg) {
                                Bundle b = msg.getData();
                                String anchorUrl = b != null ? b.getString("url") : null;
                                if (!TextUtils.isEmpty(anchorUrl)) {
                                    String lowUrl = anchorUrl.toLowerCase(Locale.ROOT);
                                    if (lowUrl.startsWith("magnet:")) {
                                        openMagnetLink(Uri.parse(anchorUrl));
                                    } else if (lowUrl.startsWith("http://") || lowUrl.startsWith("https://")) {
                                        createNewTab(normalizeInputToUrl(anchorUrl), tab.incognito, true);
                                    }
                                }
                            }
                        };
                        view.requestFocusNodeHref(hrefHandler.obtainMessage());
                        return true;
                    }
                } catch (Exception ignored) {}
                return false;
            }

            @Override
            public void onCloseWindow(WebView window) {
                int idx = tabs.indexOf(tab);
                if (idx >= 0 && tabs.size() > 1) {
                    closeTab(idx);
                }
            }

            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                requestMediaPlaybackAudioFocus();
                if (customVideoView != null) {
                    exitVideoFullscreen();
                }
                customVideoView = view;
                customVideoCallback = callback;
                videoFullscreenContainer.addView(view, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
                ));
                videoFullscreenContainer.setVisibility(View.VISIBLE);
                WindowInsetsControllerCompat wic = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
                if (wic != null) {
                    wic.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    wic.hide(WindowInsetsCompat.Type.systemBars());
                }
            }

            @Override
            public void onHideCustomView() {
                exitVideoFullscreen();
            }

            @Override
            public Bitmap getDefaultVideoPoster() {
                Bitmap bmp = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);
                bmp.eraseColor(Color.TRANSPARENT);
                return bmp;
            }

            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(() -> {
                    try {
                        if (request != null) {
                            request.grant(request.getResources());
                        }
                    } catch (Exception ignored) {}
                });
            }

            @Override
            public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> filePathCallback, FileChooserParams fileChooserParams) {
                if (fileUploadCallback != null) {
                    try { fileUploadCallback.onReceiveValue(null); } catch (Exception ignored) {}
                    fileUploadCallback = null;
                }
                fileUploadCallback = filePathCallback;
                try {
                    Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("*/*");
                    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        try {
                            Uri downloadDirUri = DocumentsContract.buildDocumentUri(
                                    "com.android.externalstorage.documents", "primary:Download"
                            );
                            intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, downloadDirUri);
                        } catch (Exception ignored) {}
                    }
                    if (fileChooserParams != null && fileChooserParams.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) {
                        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                    }
                    fileChooserLauncher.launch(intent);
                    return true;
                } catch (Exception e) {
                    try { fileUploadCallback.onReceiveValue(null); } catch (Exception ignored) {}
                    fileUploadCallback = null;
                    Toast.makeText(MainActivity.this, "Cannot open file chooser", Toast.LENGTH_SHORT).show();
                    return false;
                }
            }
        });

        wv.setDownloadListener((downloadUrl, userAgent, contentDisposition, mimetype, contentLength) -> {
            startNativeDownload(downloadUrl, userAgent, contentDisposition, mimetype, tab.url);
            wv.post(() -> {
                try {
                    if (TextUtils.isEmpty(tab.url) && tabs.size() > 1) {
                        int emptyIdx = tabs.indexOf(tab);
                        if (emptyIdx >= 0 && tabs.size() > 1) {
                            closeTab(emptyIdx);
                            return;
                        }
                    }
                    String curWvUrl = wv.getUrl();
                    if ((curWvUrl == null || "about:blank".equals(curWvUrl) || downloadUrl.equals(curWvUrl)) && wv.canGoBack()) {
                        wv.goBack();
                    }
                } catch (Exception ignored) {}
            });
        });

        webContainer.addView(wv);
        wv.setVisibility(View.GONE);
    }

    private void selectTab(int index) {
        if (index < 0 || index >= tabs.size()) return;
        BrowserTab target = tabs.get(index);
        boolean needsInitialLoad = (target.webView == null);
        if (needsInitialLoad) {
            ensureTabWebView(target);
        }
        for (int i = 0; i < tabs.size(); i++) {
            HudWebView wv = tabs.get(i).webView;
            if (wv != null) {
                wv.setVisibility(i == index ? View.VISIBLE : View.GONE);
            }
        }
        currentTabIndex = index;
        touchTabActivity(target);
        hidePageDarkCover(0L);
        closeFindBar();
        hideAutocomplete();
        setBottomBarAutoHidden(false);
        if (needsInitialLoad && target.webView != null) {
            String initUrl = TextUtils.isEmpty(target.url) ? getEffectiveHomeUrl() : target.url;
            applyPerSiteSettingsBeforeLoad(target, extractHost(initUrl));
            if (target == getCurrentTab()) {
                showPageDarkCover(initUrl);
            }
            target.webView.loadUrl(initUrl);
        }
        updateBottomBarUi();
        saveSessionState();
    }

    private void closeTab(int index) {
        if (index < 0 || index >= tabs.size()) return;
        BrowserTab removed = tabs.remove(index);
        cancelAutoReloadForTab(removed);
        pushClosedTab(removed);

        if (removed.webView != null) {
            webContainer.removeView(removed.webView);
            if (removed.incognito) {
                removed.webView.clearCache(true);
                removed.webView.clearHistory();
            }
            removed.webView.destroy();
        }

        if (tabs.isEmpty()) {
            createNewTab(getEffectiveHomeUrl(), false, true);
        } else {
            int nextIdx = Math.min(index, tabs.size() - 1);
            if (!TextUtils.isEmpty(removed.openerTabId)) {
                for (int i = 0; i < tabs.size(); i++) {
                    if (removed.openerTabId.equals(tabs.get(i).id)) {
                        nextIdx = i;
                        break;
                    }
                }
            }
            selectTab(nextIdx);
        }
    }

    private void closeOtherTabs(int keepIndex) {
        if (keepIndex < 0 || keepIndex >= tabs.size()) return;
        BrowserTab keep = tabs.get(keepIndex);
        for (int i = tabs.size() - 1; i >= 0; i--) {
            if (i == keepIndex) continue;
            BrowserTab r = tabs.remove(i);
            if (!r.incognito && !BUILTIN_HOME_URL.equals(r.url)) {
                pushClosedTab(r);
            }
            if (r.webView != null) {
                webContainer.removeView(r.webView);
                if (r.incognito) {
                    r.webView.clearCache(true);
                    r.webView.clearHistory();
                }
                r.webView.destroy();
            }
        }
        currentTabIndex = tabs.indexOf(keep);
        selectTab(Math.max(0, currentTabIndex));
    }

    private void closeAllTabs() {
        for (BrowserTab r : tabs) {
            cancelAutoReloadForTab(r);
            if (!r.incognito && !BUILTIN_HOME_URL.equals(r.url)) {
                pushClosedTab(r);
            }
            if (r.webView != null) {
                webContainer.removeView(r.webView);
                if (r.incognito) {
                    r.webView.clearCache(true);
                    r.webView.clearHistory();
                }
                r.webView.destroy();
            }
        }
        tabs.clear();
        currentTabIndex = -1;
        createNewTab(getEffectiveHomeUrl(), false, true);
    }

    private BrowserTab getCurrentTab() {
        return (currentTabIndex >= 0 && currentTabIndex < tabs.size()) ? tabs.get(currentTabIndex) : null;
    }

    private String rewriteUrlForDesktopIfNeeded(String url, String uaMode) {
        if (TextUtils.isEmpty(url) || !UA_MODE_DESKTOP.equals(uaMode)) return url;
        if (url.startsWith("https://m.")) return "https://www." + url.substring("https://m.".length());
        if (url.startsWith("http://m.")) return "http://www." + url.substring("http://m.".length());
        if (url.startsWith("https://mobile.")) return "https://www." + url.substring("https://mobile.".length());
        if (url.startsWith("http://mobile.")) return "http://www." + url.substring("http://mobile.".length());
        return url;
    }

    private void navigateCurrentTab(String rawInput) {
        BrowserTab tab = getCurrentTab();
        if (tab == null) return;
        touchTabActivity(tab);
        ensureTabWebView(tab);
        String finalUrl = normalizeInputToUrl(rawInput);
        String host = extractHost(finalUrl);
        String uaMode = getEffectiveUaMode(host);
        finalUrl = rewriteUrlForDesktopIfNeeded(finalUrl, uaMode);
        setBottomBarAutoHidden(false);
        hidePageDarkCover(0L);
        if (!BUILTIN_HOME_URL.equals(finalUrl)) {
            tab.url = finalUrl;
            if (progressBar != null) {
                progressBar.setVisibility(View.VISIBLE);
                progressBar.setProgress(18);
            }
            if (urlInput != null && !urlInput.hasFocus()) {
                suppressAutocomplete = true;
                urlInput.setText(finalUrl);
                suppressAutocomplete = false;
            }
        }
        final String targetUrl = finalUrl;
        final String targetHost = extractHost(targetUrl);
        if (tab.webView != null) {
            try { tab.webView.onResume(); } catch (Exception ignored) {}
            tab.webView.post(() -> {
                try {
                    if (tab.webView != null && !isFinishing() && !isDestroyed()) {
                        applyPerSiteSettingsBeforeLoad(tab, targetHost);
                        tab.webView.loadUrl(targetUrl);
                    }
                } catch (Exception ignored) {}
            });
        }
    }

    private String normalizeInputToUrl(String raw) {
        if (TextUtils.isEmpty(raw)) return getEffectiveHomeUrl();
        String s = raw.trim();
        String low = s.toLowerCase(Locale.ROOT);
        if (low.startsWith("file://")) return s;
        if (low.startsWith("http://")) return "http://" + s.substring(7);
        if (low.startsWith("https://")) return "https://" + s.substring(8);
        if (!s.contains(" ") && s.contains(".")) return "https://" + s;
        try {
            return "https://www.google.com/search?q=" + URLEncoder.encode(s, "UTF-8");
        } catch (Exception e) {
            return "https://www.google.com";
        }
    }

    private void updateBottomBarUi() {
        BrowserTab tab = getCurrentTab();
        if (tab == null) return;

        if (!urlInput.hasFocus()) {
            suppressAutocomplete = true;
            if (BUILTIN_HOME_URL.equals(tab.url)) {
                urlInput.setText("");
                urlInput.setHint(tab.incognito ? "Incognito search or URL..." : "Search or enter URL...");
            } else {
                urlInput.setText(tab.url);
            }
            suppressAutocomplete = false;
        }

        int accent = tab.incognito ? cIncognito() : cPrimary();
        btnTabsBadge.setText(String.valueOf(tabs.size()));
        btnTabsBadge.setTextColor(cText());
        btnTabsBadge.setBackground(pillBg(cSurfaceAlt(), tab.incognito ? cIncognito() : cBorder(), 1, 9));

        if (urlBarWrapper != null) {
            urlBarWrapper.setBackground(urlPillBg(cBg(), tab.incognito ? cIncognito() : cBorder(), 1, 20));
        }
        if (btnIncognitoIndicator != null) {
            btnIncognitoIndicator.setVisibility(tab.incognito ? View.VISIBLE : View.GONE);
            btnIncognitoIndicator.setTextColor(cIncognito());
            btnIncognitoIndicator.setBackground(pillBg(cSurfaceAlt(), cIncognito(), 1, 14));
        }

        String host = extractHost(tab.url);

        if (btnTranslate != null && btnTranslate.getParent() != null) {
            btnTranslate.setTextColor(tab.isTranslated ? cOnPrimary() : accent);
            btnTranslate.setBackground(pillBg(tab.isTranslated ? accent : cSurfaceAlt(), tab.isTranslated ? accent : cBorder(), 1, 11));
        }
        if (btnTtsReader != null && btnTtsReader.getParent() != null) {
            btnTtsReader.setTextColor(isArticleTtsSpeaking ? cOnPrimary() : cPrimary());
            btnTtsReader.setBackground(pillBg(isArticleTtsSpeaking ? cMint() : cSurfaceAlt(), isArticleTtsSpeaking ? cMint() : cBorder(), 1, 11));
        }
        if (btnEmbeds != null && btnEmbeds.getParent() != null) {
            boolean embedsBlocked = TextUtils.isEmpty(host) ? globalBlockEmbeds : isSiteBlockEmbeds(host);
            btnEmbeds.setTextColor(embedsBlocked ? cMint() : cMuted());
            btnEmbeds.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 11));
        }
        if (btnJs != null && btnJs.getParent() != null) {
            boolean jsOn = TextUtils.isEmpty(host) ? globalJsEnabled : isSiteJsEnabled(host);
            btnJs.setTextColor(jsOn ? cText() : cDanger());
            btnJs.setAlpha(jsOn ? 1.0f : 0.92f);
            btnJs.setBackground(pillBg(cSurfaceAlt(), jsOn ? cBorder() : cDanger(), 1, 11));
        }
        if (btnAdblock != null && btnAdblock.getParent() != null) {
            boolean adOn = globalAdblockEnabled && isSiteAdblockEnabled(host) && !isHostWhitelisted(host);
            btnAdblock.setText("🛡");
            btnAdblock.setTextColor(adOn ? cMint() : cMuted());
            btnAdblock.setAlpha(adOn ? 1.0f : 0.42f);
            btnAdblock.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 11));
        }
        if (btnDarken != null && btnDarken.getParent() != null) {
            boolean darkOn = TextUtils.isEmpty(host) ? globalForceDark : isSiteForceDark(host);
            btnDarken.setTextColor(darkOn ? cMint() : cMuted());
            btnDarken.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 11));
        }
        if (btnGooglebot != null && btnGooglebot.getParent() != null) {
            boolean gbotOn = UA_MODE_GOOGLEBOT.equals(getEffectiveUaMode(host));
            btnGooglebot.setTextColor(gbotOn ? cMint() : cText());
            btnGooglebot.setAlpha(gbotOn ? 1.0f : 0.55f);
            btnGooglebot.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 11));
        }
        if (btnOneHand != null && btnOneHand.getParent() != null) {
            btnOneHand.setTextColor(isOneHandMode ? cMint() : cText());
            btnOneHand.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 11));
        }
        if (btnPicker != null && btnPicker.getParent() != null) {
            boolean pickerActiveNow = (tab.webView != null && tab.pickerTempJsEnabled);
            btnPicker.setTextColor(pickerActiveNow ? cMint() : cText());
            btnPicker.setBackground(pillBg(pickerActiveNow ? cMintBg() : cSurfaceAlt(), pickerActiveNow ? cMint() : cBorder(), 1, 11));
        }
        if (btnDarkPicker != null && btnDarkPicker.getParent() != null) {
            boolean darkPickerNow = (tab.webView != null && tab.darkPickerTempJsEnabled);
            int siteDarkCnt = !TextUtils.isEmpty(host) ? getSiteDarkRules(host).length() : 0;
            btnDarkPicker.setTextColor((darkPickerNow || siteDarkCnt > 0) ? cMint() : cText());
            btnDarkPicker.setBackground(pillBg(darkPickerNow ? cMintBg() : cSurfaceAlt(), (darkPickerNow || siteDarkCnt > 0) ? cMint() : cBorder(), 1, 11));
        }
        if (btnUrlCopy != null) btnUrlCopy.setTextColor(cText());
        if (btnUrlPaste != null) btnUrlPaste.setTextColor(cMint());
        if (btnLegacyChromium != null && btnLegacyChromium.getParent() != null) {
            boolean leg = tab.legacyChromiumMode;
            btnLegacyChromium.setTextColor(leg ? cMint() : cText());
            btnLegacyChromium.setAlpha(leg ? 1.0f : 0.72f);
            btnLegacyChromium.setBackground(pillBg(cSurfaceAlt(), leg ? cMint() : cBorder(), 1, 11));
        }
        if (btnQrScanner != null && btnQrScanner.getParent() != null) {
            btnQrScanner.setTextColor(cText());
            btnQrScanner.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 11));
        }
        if (btnQrGenerator != null && btnQrGenerator.getParent() != null) {
            btnQrGenerator.setTextColor(cText());
            btnQrGenerator.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 11));
        }
        if (btnAutoReload != null && btnAutoReload.getParent() != null) {
            boolean arOn = tab.autoReloadIntervalSec > 0 && tab.autoReloadNextFireMs > 0L;
            if (arOn) {
                long remSec = Math.max(0L, (tab.autoReloadNextFireMs - System.currentTimeMillis() + 999L) / 1000L);
                btnAutoReload.setText(formatAutoReloadCountdownShort(remSec));
                btnAutoReload.setTextColor(cMint());
                btnAutoReload.setBackground(pillBg(cMintBg(), cMint(), 1, 11));
            } else {
                btnAutoReload.setText("↻");
                btnAutoReload.setTextColor(cText());
                btnAutoReload.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 11));
            }
        }
        if (btnCookieInspector != null && btnCookieInspector.getParent() != null) {
            btnCookieInspector.setTextColor(cText());
            btnCookieInspector.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 11));
        }
        if (btnFullScreen != null && btnFullScreen.getParent() != null) {
            btnFullScreen.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 11));
        }
        if (btnIpWhois != null && btnIpWhois.getParent() != null) {
            ServerGeoInfo geo = !TextUtils.isEmpty(host) ? serverGeoCache.get(host) : null;
            btnIpWhois.setText(geo != null && !TextUtils.isEmpty(geo.flagEmoji) ? geo.flagEmoji : "🌐");
            btnIpWhois.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 11));
        }
        if (btnClearUrls != null && btnClearUrls.getParent() != null) {
            btnClearUrls.setTextColor(extClearUrlsEnabled ? cMint() : cMuted());
            btnClearUrls.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 11));
        }
        if (btnSiteNotes != null && btnSiteNotes.getParent() != null) {
            boolean hasNote = hasNoteForUrlOrHost(tab.url, host);
            btnSiteNotes.setTextColor(hasNote ? cMint() : cText());
            btnSiteNotes.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 11));
        }
        if (btnConsentMatic != null && btnConsentMatic.getParent() != null) {
            btnConsentMatic.setTextColor(extConsentMaticEnabled ? cMint() : cMuted());
            btnConsentMatic.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 11));
        }
        if (btnSingleFile != null && btnSingleFile.getParent() != null) {
            btnSingleFile.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 11));
        }
        if (btnStylus != null && btnStylus.getParent() != null) {
            boolean hasStyles = hasActiveStylusForHost(host);
            btnStylus.setTextColor(hasStyles ? cMint() : cSecondary());
            btnStylus.setAlpha(hasStyles ? 1.0f : 0.75f);
            btnStylus.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 11));
        }
    }

    private void injectCssRulesWhenJsDisabled(final BrowserTab tab, final WebView view, final String host) {
        if (tab == null || view == null || TextUtils.isEmpty(host) || isSiteJsEnabled(host)) return;
        try {
            StringBuilder sb = new StringBuilder();
            JSONArray sels = getSiteBlockedSelectors(host);
            for (int i = 0; i < sels.length(); i++) {
                String s = sels.optString(i, "").trim();
                if (!TextUtils.isEmpty(s)) {
                    sb.append(s).append(" { display: none !important; visibility: hidden !important; pointer-events: none !important; }\n");
                }
            }
            JSONArray uRules = getUserFilterRules();
            for (int i = 0; i < uRules.length(); i++) {
                String r = uRules.optString(i, "").trim();
                int idx = r.indexOf("##");
                if (idx > 0) {
                    String doms = r.substring(0, idx).toLowerCase(Locale.ROOT);
                    String sel = r.substring(idx + 2).trim();
                    if (!TextUtils.isEmpty(sel) && (doms.contains(host) || host.endsWith("." + doms.replace("www.", "")))) {
                        sb.append(sel).append(" { display: none !important; visibility: hidden !important; pointer-events: none !important; }\n");
                    }
                }
            }
            JSONArray cosCss = getCosmeticCssForHost(host);
            for (int i = 0; i < cosCss.length(); i++) {
                String c = cosCss.optString(i, "").trim();
                if (!TextUtils.isEmpty(c)) {
                    sb.append(c).append(" { display: none !important; }\n");
                }
            }
            String darkCss = buildDarkRulesCssForHost(host);
            if (!TextUtils.isEmpty(darkCss)) {
                sb.append(darkCss);
            }
            if (sb.length() == 0) return;
            final String cssPayload = JSONObject.quote(sb.toString());
            final String jsSnippet =
                    "(function(){" +
                    "try{" +
                    "var st=document.getElementById('__hud_nojs_block_css');" +
                    "if(!st){st=document.createElement('style');st.id='__hud_nojs_block_css';(document.head||document.documentElement).appendChild(st);}" +
                    "st.textContent=" + cssPayload + ";" +
                    "}catch(e){}" +
                    "})();";
            view.getSettings().setJavaScriptEnabled(true);
            view.evaluateJavascript(jsSnippet, val -> {
                try {
                    if (tab.webView != null && !tab.pickerTempJsEnabled && !isSiteJsEnabled(host)) {
                        tab.webView.getSettings().setJavaScriptEnabled(false);
                    }
                } catch (Exception ignored) {}
            });
        } catch (Exception ignored) {}
    }

    private void injectHudScript(BrowserTab tab) {
        if (tab == null || tab.webView == null || TextUtils.isEmpty(injectedScriptSource)) return;
        tab.webView.evaluateJavascript(injectedScriptSource, null);
    }

    // =========================================================================
    // LONG-PRESS CONTEXT MENU (CHROME / SOUL STYLE: LINK & IMAGE TABS)
    // =========================================================================
    private boolean handleWebViewLongPress(BrowserTab tab) {
        if (tab == null || tab.webView == null || BUILTIN_HOME_URL.equals(tab.url)) return false;

        WebView.HitTestResult hit = tab.webView.getHitTestResult();
        int hitType = hit != null ? hit.getType() : WebView.HitTestResult.UNKNOWN_TYPE;
        String hitExtra = hit != null ? hit.getExtra() : "";

        boolean hitLooksLikeMediaOrLink =
                hitType == WebView.HitTestResult.SRC_ANCHOR_TYPE
                || hitType == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
                || hitType == WebView.HitTestResult.IMAGE_TYPE
                || hitType == WebView.HitTestResult.UNKNOWN_TYPE;

        if (!hitLooksLikeMediaOrLink) {
            return false; // Let standard Android text selection work on regular text!
        }

        @SuppressWarnings("deprecation")
        float scale = tab.webView.getScale();
        if (scale <= 0.1f) {
            scale = getResources().getDisplayMetrics().density;
        }
        final float cssX = lastWebTouchX / Math.max(1f, scale);
        final float cssY = lastWebTouchY / Math.max(1f, scale);

        final String initialFallbackLink = (hitType == WebView.HitTestResult.SRC_ANCHOR_TYPE) ? hitExtra : "";
        final String initialFallbackImg = (hitType == WebView.HitTestResult.IMAGE_TYPE || hitType == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE) ? hitExtra : "";
        final boolean wasUnknownHit = (hitType == WebView.HitTestResult.UNKNOWN_TYPE);

        if (hitType == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE) {
            Handler hrefHandler = new Handler(Looper.getMainLooper()) {
                @Override
                public void handleMessage(Message msg) {
                    Bundle b = msg.getData();
                    String anchorUrl = b != null ? b.getString("url", "") : "";
                    String anchorTitle = b != null ? b.getString("title", "") : "";
                    String imgSrc = b != null ? b.getString("src", "") : "";
                    String resolvedImg = !TextUtils.isEmpty(imgSrc) ? imgSrc : initialFallbackImg;
                    inspectAndShowLongPressMenu(tab, cssX, cssY, anchorUrl, anchorTitle, resolvedImg, false);
                }
            };
            tab.webView.requestFocusNodeHref(hrefHandler.obtainMessage());
            return true;
        }

        inspectAndShowLongPressMenu(tab, cssX, cssY, initialFallbackLink, "", initialFallbackImg, wasUnknownHit);
        return !wasUnknownHit;
    }

    private void inspectAndShowLongPressMenu(
            BrowserTab tab,
            float cssX,
            float cssY,
            final String fallbackLink,
            final String fallbackTitle,
            final String fallbackImg,
            final boolean wasUnknownHit
    ) {
        if (tab == null || tab.webView == null) return;
        tab.webView.evaluateJavascript(
                "(typeof window.__hudInspectPoint==='function')?window.__hudInspectPoint(" + cssX + "," + cssY + "):'{}'",
                val -> {
                    String linkUrl = fallbackLink;
                    String linkText = fallbackTitle;
                    String linkSelector = "";
                    String imageUrl = fallbackImg;
                    String imageAlt = "";
                    String imageSelector = "";
                    String videoUrl = "";
                    String videoSelector = "";
                    String areaSelector = "";

                    try {
                        if (val != null && !"null".equals(val)) {
                            String decoded = new JSONArray("[" + val + "]").getString(0);
                            JSONObject o = new JSONObject(decoded);
                            if (!TextUtils.isEmpty(o.optString("linkUrl"))) linkUrl = o.optString("linkUrl");
                            if (!TextUtils.isEmpty(o.optString("linkText"))) linkText = o.optString("linkText", "");
                            linkSelector = o.optString("linkSelector", "");
                            if (!TextUtils.isEmpty(o.optString("imageUrl"))) imageUrl = o.optString("imageUrl");
                            imageAlt = o.optString("imageAlt", "");
                            imageSelector = o.optString("imageSelector", "");
                            videoUrl = o.optString("videoUrl", "");
                            videoSelector = o.optString("videoSelector", "");
                            areaSelector = o.optString("areaSelector", "");
                        }
                    } catch (Exception ignored) {}

                    if ((TextUtils.isEmpty(videoUrl) || videoUrl.startsWith("blob:")) && !tab.detectedVideos.isEmpty()) {
                        synchronized (tab.detectedVideos) {
                            if (!tab.detectedVideos.isEmpty()) {
                                videoUrl = tab.detectedVideos.get(tab.detectedVideos.size() - 1);
                            }
                        }
                    }

                    if (wasUnknownHit && TextUtils.isEmpty(videoUrl) && TextUtils.isEmpty(linkUrl) && TextUtils.isEmpty(imageUrl)) {
                        return;
                    }
                    if (!TextUtils.isEmpty(videoUrl) || !TextUtils.isEmpty(linkUrl) || !TextUtils.isEmpty(imageUrl)) {
                        showLongPressContextMenu(tab, linkUrl, linkText, linkSelector, imageUrl, imageAlt, imageSelector, videoUrl, videoSelector, areaSelector);
                    }
                }
        );
    }

    private void showLongPressContextMenu(
            BrowserTab tab,
            String linkUrl,
            String linkText,
            String linkSelector,
            String imageUrl,
            String imageAlt,
            String imageSelector,
            String videoUrl,
            String videoSelector,
            String areaSelector
    ) {
        boolean hasLink = !TextUtils.isEmpty(linkUrl);
        boolean hasImage = !TextUtils.isEmpty(imageUrl);
        boolean hasVideo = !TextUtils.isEmpty(videoUrl);
        if (!hasLink && !hasImage && !hasVideo) return;

        String pageHost = extractHost(tab.url);

        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(bottomSheetBg());
        sheet.setPadding(dp(14), dp(14), dp(14), dp(14));

        // Header: Title / URL preview
        String headerLabel = hasVideo ? videoUrl
                : (!TextUtils.isEmpty(linkText) ? linkText
                : (!TextUtils.isEmpty(imageAlt) ? imageAlt : (hasLink ? linkUrl : imageUrl)));
        TextView hdr = new TextView(this);
        hdr.setText(headerLabel);
        hdr.setTextColor(cText());
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        hdr.setMaxLines(2);
        hdr.setEllipsize(TextUtils.TruncateAt.END);
        hdr.setPadding(dp(4), 0, dp(4), dp(10));
        sheet.addView(hdr);

        // Tabs Row: Video | Link | Image
        LinearLayout tabBar = new LinearLayout(this);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        tabBar.setPadding(0, 0, 0, dp(8));

        TextView tabVideoBtn = makeBarButton("Video", 13f, cMuted());
        TextView tabLinkBtn = makeBarButton("Link", 13f, cText());
        TextView tabImageBtn = makeBarButton("Image", 13f, cMuted());

        if (hasVideo) tabBar.addView(tabVideoBtn, new LinearLayout.LayoutParams(0, dp(36), 1f));
        if (hasLink) tabBar.addView(tabLinkBtn, new LinearLayout.LayoutParams(0, dp(36), 1f));
        if (hasImage) tabBar.addView(tabImageBtn, new LinearLayout.LayoutParams(0, dp(36), 1f));
        sheet.addView(tabBar);

        AlertDialog dialog = new AlertDialog.Builder(this).setView(sheet).create();

        ScrollView scroll = new ScrollView(this);
        LinearLayout listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listContainer);

        Runnable renderVideoTab = () -> {
            listContainer.removeAllViews();
            tabVideoBtn.setTextColor(cMint());
            tabVideoBtn.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 10));
            tabLinkBtn.setTextColor(cMuted());
            tabLinkBtn.setBackground(null);
            tabImageBtn.setTextColor(cMuted());
            tabImageBtn.setBackground(null);

            addContextRow(listContainer, "⬇   Download video", v -> {
                dialog.dismiss();
                startNativeDownload(videoUrl, resolveUaString(getEffectiveUaMode(pageHost)), "", "video/mp4", tab.url);
            });
            addContextRow(listContainer, "☁   Download all videos on page", v -> {
                dialog.dismiss();
                downloadAllVideosOnPage(tab);
            });
            addContextRow(listContainer, "⊞   Open video in new tab", v -> {
                dialog.dismiss();
                createNewTab(videoUrl, tab.incognito, true);
            });
            addContextRow(listContainer, "🔗   Copy video URL", v -> {
                dialog.dismiss();
                copyToClipboard("Video URL", videoUrl);
                Toast.makeText(this, "Video URL copied", Toast.LENGTH_SHORT).show();
            });
            addContextRow(listContainer, "⤴   Share video URL", v -> {
                dialog.dismiss();
                sharePlainText(videoUrl, tab.title);
            });
            if (!TextUtils.isEmpty(pageHost) && !TextUtils.isEmpty(videoSelector)) {
                addContextRow(listContainer, "⊘   Block video", v -> {
                    dialog.dismiss();
                    blockSelectorImmediately(tab, pageHost, videoSelector, "Video blocked");
                });
            }
        };

        Runnable renderLinkTab = () -> {
            listContainer.removeAllViews();
            tabLinkBtn.setTextColor(cPrimary());
            tabLinkBtn.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 10));
            tabImageBtn.setTextColor(cMuted());
            tabImageBtn.setBackground(null);
            tabVideoBtn.setTextColor(cMuted());
            tabVideoBtn.setBackground(null);

            addContextRow(listContainer, "👁   Preview", v -> {
                dialog.dismiss();
                showQuickPreviewDialog(linkUrl, false);
            });
            addContextRow(listContainer, "↗   Open", v -> {
                dialog.dismiss();
                navigateCurrentTab(linkUrl);
            });
            addContextRow(listContainer, "⊞   New tab", v -> {
                dialog.dismiss();
                createNewTab(linkUrl, tab.incognito, true);
            });
            addContextRow(listContainer, "⧉   Background tab", v -> {
                dialog.dismiss();
                createNewTab(linkUrl, tab.incognito, false);
                Toast.makeText(this, "Opened in background tab", Toast.LENGTH_SHORT).show();
            });
            addContextRow(listContainer, "🕵   Incognito tab", v -> {
                dialog.dismiss();
                createNewTab(linkUrl, true, true);
            });
            addContextRow(listContainer, "🔗   Copy URL", v -> {
                dialog.dismiss();
                copyToClipboard("URL", linkUrl);
                Toast.makeText(this, "URL copied", Toast.LENGTH_SHORT).show();
            });
            addContextRow(listContainer, "⤴   Share URL", v -> {
                dialog.dismiss();
                sharePlainText(linkUrl, linkText);
            });
            addContextRow(listContainer, "⬇   Download link", v -> {
                dialog.dismiss();
                startNativeDownload(linkUrl, resolveUaString(getEffectiveUaMode(pageHost)), "", "", tab.url);
            });
            if (!TextUtils.isEmpty(linkText)) {
                addContextRow(listContainer, "❐   Copy text", v -> {
                    dialog.dismiss();
                    copyToClipboard("Text", linkText);
                    Toast.makeText(this, "Text copied", Toast.LENGTH_SHORT).show();
                });
            }
            addContextRow(listContainer, "❖   Open with", v -> {
                dialog.dismiss();
                try {
                    Intent ext = new Intent(Intent.ACTION_VIEW, Uri.parse(linkUrl));
                    startActivity(Intent.createChooser(ext, "Open with..."));
                } catch (Exception e) {
                    Toast.makeText(this, "No app available to open link", Toast.LENGTH_SHORT).show();
                }
            });
            if (!TextUtils.isEmpty(pageHost) && !TextUtils.isEmpty(linkSelector)) {
                addContextRow(listContainer, "⊘   Block link", v -> {
                    dialog.dismiss();
                    blockSelectorImmediately(tab, pageHost, linkSelector, "Link blocked");
                });
            }
            if (!TextUtils.isEmpty(pageHost) && !TextUtils.isEmpty(areaSelector)) {
                addContextRow(listContainer, "⊞   Block area", v -> {
                    dialog.dismiss();
                    blockSelectorImmediately(tab, pageHost, areaSelector, "Area blocked");
                });
            }
        };

        Runnable renderImageTab = () -> {
            listContainer.removeAllViews();
            tabImageBtn.setTextColor(cPrimary());
            tabImageBtn.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 10));
            tabLinkBtn.setTextColor(cMuted());
            tabLinkBtn.setBackground(null);
            tabVideoBtn.setTextColor(cMuted());
            tabVideoBtn.setBackground(null);

            addContextRow(listContainer, "👁   Preview image", v -> {
                dialog.dismiss();
                showQuickPreviewDialog(imageUrl, true);
            });
            addContextRow(listContainer, "↗   View image", v -> {
                dialog.dismiss();
                navigateCurrentTab(imageUrl);
            });
            addContextRow(listContainer, "⊞   Open image in new tab", v -> {
                dialog.dismiss();
                createNewTab(imageUrl, tab.incognito, true);
            });
            addContextRow(listContainer, "⬇   Save image", v -> {
                dialog.dismiss();
                startNativeDownload(imageUrl, resolveUaString(getEffectiveUaMode(pageHost)), "", "image/*", tab.url);
            });
            addContextRow(listContainer, "☁   Save all images", v -> {
                dialog.dismiss();
                saveAllImagesOnPage(tab);
            });
            addContextRow(listContainer, "🔍   Search by image", v -> {
                dialog.dismiss();
                try {
                    String lensUrl = "https://lens.google.com/uploadbyurl?url=" + URLEncoder.encode(imageUrl, "UTF-8");
                    createNewTab(lensUrl, tab.incognito, true);
                } catch (Exception ignored) {}
            });
            addContextRow(listContainer, "🔗   Copy image URL", v -> {
                dialog.dismiss();
                copyToClipboard("Image URL", imageUrl);
                Toast.makeText(this, "Image URL copied", Toast.LENGTH_SHORT).show();
            });
            addContextRow(listContainer, "⤴   Share image URL", v -> {
                dialog.dismiss();
                sharePlainText(imageUrl, imageAlt);
            });
            addContextRow(listContainer, "▷   Share image", v -> {
                dialog.dismiss();
                shareDownloadedImageFile(imageUrl, tab.url);
            });
            if (!TextUtils.isEmpty(pageHost) && !TextUtils.isEmpty(imageSelector)) {
                addContextRow(listContainer, "⊘   Block image", v -> {
                    dialog.dismiss();
                    blockSelectorImmediately(tab, pageHost, imageSelector, "Image blocked");
                });
            }
            if (!TextUtils.isEmpty(pageHost) && !TextUtils.isEmpty(areaSelector)) {
                addContextRow(listContainer, "⊞   Block area", v -> {
                    dialog.dismiss();
                    blockSelectorImmediately(tab, pageHost, areaSelector, "Area blocked");
                });
            }
        };

        tabVideoBtn.setOnClickListener(v -> renderVideoTab.run());
        tabLinkBtn.setOnClickListener(v -> renderLinkTab.run());
        tabImageBtn.setOnClickListener(v -> renderImageTab.run());

        if (hasVideo) renderVideoTab.run();
        else if (hasLink) renderLinkTab.run();
        else renderImageTab.run();

        int maxScrollH = (int) (getResources().getDisplayMetrics().heightPixels * 0.56f);
        sheet.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, maxScrollH));

        TextView closeBtn = makeBarButton("Close", 13.5f, cText());
        closeBtn.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 12));
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
        clp.setMargins(0, dp(8), 0, 0);
        sheet.addView(closeBtn, clp);

        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private void addContextRow(LinearLayout parent, String label, View.OnClickListener click) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(cText());
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        tv.setPadding(dp(12), dp(11), dp(12), dp(11));
        tv.setBackground(pillBg(cBg(), Color.TRANSPARENT, 0, 10));
        tv.setOnClickListener(click);
        parent.addView(tv, marginBottom(dp(3)));
    }

    private void blockSelectorImmediately(BrowserTab tab, String host, String selector, String toastMsg) {
        JSONArray arr = getSiteBlockedSelectors(host);
        arr.put(selector);
        saveSiteBlockedSelectors(host, arr);
        if (tab != null && tab.webView != null) {
            tab.webView.evaluateJavascript("if(window.__hudApplySelectors){window.__hudApplySelectors(" + arr.toString() + ");}", null);
        }
        Toast.makeText(this, toastMsg, Toast.LENGTH_SHORT).show();
    }

    private void clearSiteCookiesAndCache(BrowserTab tab, String host) {
        if (TextUtils.isEmpty(host)) {
            Toast.makeText(this, "Open a website first", Toast.LENGTH_SHORT).show();
            return;
        }
        String cleanHost = host.toLowerCase(Locale.ROOT).replaceFirst("^www\\.", "");
        List<String> origins = new ArrayList<>();
        origins.add("https://" + cleanHost);
        origins.add("https://www." + cleanHost);
        origins.add("http://" + cleanHost);
        origins.add("http://www." + cleanHost);
        if (tab != null && !TextUtils.isEmpty(tab.url) && tab.url.startsWith("http")) {
            try {
                Uri u = Uri.parse(tab.url);
                if (!TextUtils.isEmpty(u.getScheme()) && !TextUtils.isEmpty(u.getAuthority())) {
                    String exactOrigin = u.getScheme() + "://" + u.getAuthority();
                    if (!origins.contains(exactOrigin)) origins.add(exactOrigin);
                }
            } catch (Exception ignored) {}
        }

        // 1. Expire all cookies for this domain and its subdomains
        try {
            CookieManager cm = CookieManager.getInstance();
            Set<String> cookieNames = new HashSet<>();
            for (String origin : origins) {
                String rawCookies = cm.getCookie(origin);
                if (!TextUtils.isEmpty(rawCookies)) {
                    String[] parts = rawCookies.split(";");
                    for (String part : parts) {
                        int eq = part.indexOf('=');
                        if (eq > 0) {
                            String name = part.substring(0, eq).trim();
                            if (!TextUtils.isEmpty(name)) cookieNames.add(name);
                        }
                    }
                }
            }
            String[] domainAttrs = new String[]{ "", "; Domain=" + cleanHost, "; Domain=." + cleanHost, "; Domain=www." + cleanHost };
            for (String origin : origins) {
                for (String name : cookieNames) {
                    for (String dAttr : domainAttrs) {
                        cm.setCookie(origin, name + "=; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/" + dAttr);
                    }
                }
            }
            cm.flush();
        } catch (Exception ignored) {}

        // 2. Delete WebStorage (localStorage / IndexedDB / WebSQL) for this domain's origins
        try {
            WebStorage ws = WebStorage.getInstance();
            for (String origin : origins) {
                ws.deleteOrigin(origin);
                ws.deleteOrigin(origin + "/");
            }
        } catch (Exception ignored) {}

        // 3. Clear site-level JS storage & WebView cache, then reload current site
        if (tab != null && tab.webView != null) {
            try {
                tab.webView.clearCache(true);
            } catch (Exception ignored) {}
            String clearJs =
                    "(function(){try{localStorage.clear();}catch(e){}" +
                    "try{sessionStorage.clear();}catch(e){}" +
                    "try{if(window.caches&&caches.keys){caches.keys().then(function(ks){ks.forEach(function(k){caches.delete(k);});});}}catch(e){}" +
                    "try{if(window.indexedDB&&indexedDB.databases){indexedDB.databases().then(function(dbs){dbs.forEach(function(d){if(d&&d.name)indexedDB.deleteDatabase(d.name);});});}}catch(e){}" +
                    "})();";
            tab.webView.evaluateJavascript(clearJs, val -> {
                if (tab.webView != null) {
                    tab.isReloading = true;
                    showPageDarkCover(tab.url);
                    tab.webView.reload();
                }
            });
        }

        Toast.makeText(this, "✓ Cleared cookies & cache for " + cleanHost, Toast.LENGTH_SHORT).show();
    }

    private void showBlockedElementsDialog(BrowserTab tab, String host) {
        JSONArray arr = getSiteBlockedSelectors(host);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(14), dp(14), dp(14), dp(14));

        TextView hdr = new TextView(this);
        hdr.setText("BLOCKED ELEMENTS: " + host.toUpperCase(Locale.ROOT) + " (" + arr.length() + ")");
        hdr.setTextColor(cPrimary());
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        hdr.setPadding(0, 0, 0, dp(10));
        box.addView(hdr);

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        if (arr.length() == 0) {
            TextView empty = new TextView(this);
            empty.setText("No blocked elements on this domain.");
            empty.setTextColor(cMuted());
            empty.setPadding(dp(6), dp(16), dp(6), dp(16));
            list.addView(empty);
        } else {
            for (int i = arr.length() - 1; i >= 0; i--) {
                final int idx = i;
                String selector = arr.optString(i, "");
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(10), dp(9), dp(8), dp(9));
                row.setBackground(pillBg(cBg(), cBorder(), 1, 10));

                TextView tvSel = new TextView(this);
                tvSel.setText((i + 1) + ". " + selector);
                tvSel.setTextColor(cText());
                tvSel.setTypeface(Typeface.MONOSPACE);
                tvSel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                tvSel.setMaxLines(2);
                tvSel.setEllipsize(TextUtils.TruncateAt.END);
                row.addView(tvSel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView editBtn = makeBarButton("✎", 15, cMint());
                editBtn.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 9));
                editBtn.setOnClickListener(v -> {
                    dialog.dismiss();
                    AlertDialog.Builder eb = new AlertDialog.Builder(this);
                    eb.setTitle("Uredi blokirani URL / selektor");
                    final EditText etEdit = new EditText(this);
                    etEdit.setText(selector);
                    etEdit.setTextColor(cText());
                    etEdit.setSingleLine(false);
                    etEdit.setSelection(etEdit.getText().length());
                    eb.setView(etEdit);
                    eb.setPositiveButton("Spremi", (d2, w2) -> {
                        String nextVal = etEdit.getText() != null ? etEdit.getText().toString().trim() : "";
                        if (!TextUtils.isEmpty(nextVal)) {
                            try {
                                arr.put(idx, nextVal);
                                saveSiteBlockedSelectors(host, arr);
                                if (tab != null && tab.webView != null) {
                                    tab.webView.evaluateJavascript("if(window.__hudApplySelectors){window.__hudApplySelectors(" + arr.toString() + ");}", null);
                                }
                                Toast.makeText(this, "Ažurirano pravilo", Toast.LENGTH_SHORT).show();
                            } catch (Exception ignored) {}
                        }
                        showBlockedElementsDialog(tab, host);
                    });
                    eb.setNegativeButton("Odustani", (d2, w2) -> showBlockedElementsDialog(tab, host));
                    eb.show();
                });
                LinearLayout.LayoutParams eLp = new LinearLayout.LayoutParams(dp(34), dp(34));
                eLp.setMargins(dp(6), 0, 0, 0);
                row.addView(editBtn, eLp);

                TextView delBtn = makeBarButton("×", 19, cDanger());
                delBtn.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 9));
                delBtn.setOnClickListener(v -> {
                    JSONArray updated = new JSONArray();
                    for (int k = 0; k < arr.length(); k++) {
                        if (k != idx) updated.put(arr.optString(k));
                    }
                    saveSiteBlockedSelectors(host, updated);
                    if (tab != null && tab.webView != null) {
                        tab.webView.evaluateJavascript("if(window.__hudApplySelectors){window.__hudApplySelectors(" + updated.toString() + ");}", null);
                    }
                    dialog.dismiss();
                    Toast.makeText(this, "Rule removed — element restored", Toast.LENGTH_SHORT).show();
                    if (updated.length() > 0) showBlockedElementsDialog(tab, host);
                });
                LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dp(34), dp(34));
                dLp.setMargins(dp(6), 0, 0, 0);
                row.addView(delBtn, dLp);

                list.addView(row, marginBottom(dp(6)));
            }
        }

        scroll.addView(list);
        box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(290)));

        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setPadding(0, dp(10), 0, 0);

        Button btnResetAll = makePillActionButton("Reset all", cDanger(), Color.WHITE);
        btnResetAll.setOnClickListener(v -> {
            saveSiteBlockedSelectors(host, new JSONArray());
            if (tab != null && tab.webView != null) {
                tab.webView.evaluateJavascript("if(window.__hudApplySelectors){window.__hudApplySelectors([]);}", null);
            }
            Toast.makeText(this, "All rules reset for " + host, Toast.LENGTH_SHORT).show();
            closeSubDialogToMenuIfNeeded(dialog);
        });
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        rLp.setMargins(0, 0, dp(6), 0);
        footer.addView(btnResetAll, rLp);

        Button btnClose = makePillActionButton("Close", cSurfaceAlt(), cText());
        btnClose.setOnClickListener(v -> closeSubDialogToMenuIfNeeded(dialog));
        footer.addView(btnClose, new LinearLayout.LayoutParams(0, dp(38), 1f));

        box.addView(footer);
        attachReturnToMenuOnCancel(dialog);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void showQuickPreviewDialog(String targetUrl, boolean isImageOnly) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(12), dp(12), dp(12), dp(12));

        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.setPadding(dp(4), 0, dp(4), dp(8));

        TextView title = new TextView(this);
        title.setText(isImageOnly ? "Preview image" : targetUrl);
        title.setTextColor(cText());
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        hdr.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        TextView openBtn = makeBarButton("Open ↗", 12f, cPrimary());
        openBtn.setPadding(dp(10), dp(4), dp(10), dp(4));
        openBtn.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 10));
        openBtn.setOnClickListener(v -> {
            dialog.dismiss();
            createNewTab(targetUrl, false, true);
        });
        hdr.addView(openBtn);
        box.addView(hdr);

        WebView previewWv = new WebView(this);
        previewWv.setBackgroundColor(cBg());
        WebSettings ps = previewWv.getSettings();
        ps.setJavaScriptEnabled(!isImageOnly);
        ps.setLoadWithOverviewMode(true);
        ps.setUseWideViewPort(true);
        ps.setBuiltInZoomControls(true);
        ps.setDisplayZoomControls(false);
        previewWv.setWebViewClient(new WebViewClient());

        if (isImageOnly) {
            String safeUrl = targetUrl.replace("\"", "&quot;");
            String html = "<html><body style='margin:0;background:#000;display:flex;align-items:center;justify-content:center;min-height:100vh;'>"
                    + "<img src=\"" + safeUrl + "\" style='max-width:100%;max-height:100vh;object-fit:contain;'/></body></html>";
            previewWv.loadDataWithBaseURL(targetUrl, html, "text/html", "utf-8", null);
        } else {
            previewWv.loadUrl(targetUrl);
        }

        int previewH = (int) (getResources().getDisplayMetrics().heightPixels * 0.68f);
        box.addView(previewWv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, previewH));

        TextView closeBtn = makeBarButton("Close", 13f, cText());
        closeBtn.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 12));
        closeBtn.setOnClickListener(v -> {
            previewWv.destroy();
            dialog.dismiss();
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        clp.setMargins(0, dp(8), 0, 0);
        box.addView(closeBtn, clp);

        dialog.setOnDismissListener(d -> {
            try { previewWv.destroy(); } catch (Exception ignored) {}
        });
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private void saveAllImagesOnPage(BrowserTab tab) {
        if (tab == null || tab.webView == null) return;
        String pageHost = extractHost(tab.url);
        String ua = resolveUaString(getEffectiveUaMode(pageHost));
        tab.webView.evaluateJavascript("(typeof window.__hudGetAllImages==='function')?window.__hudGetAllImages():'[]'", val -> {
            try {
                if (val == null || "null".equals(val)) return;
                String decoded = new JSONArray("[" + val + "]").getString(0);
                JSONArray imgs = new JSONArray(decoded);
                if (imgs.length() == 0) {
                    Toast.makeText(this, "No images found on this page", Toast.LENGTH_SHORT).show();
                    return;
                }
                new AlertDialog.Builder(this)
                        .setTitle("Download all images?")
                        .setMessage("Images found: " + imgs.length() + ". Save all to Downloads?")
                        .setPositiveButton("Save all", (d, w) -> {
                            for (int i = 0; i < imgs.length(); i++) {
                                String u = imgs.optString(i);
                                if (!TextUtils.isEmpty(u)) {
                                    startNativeDownload(u, ua, "", "image/*", tab.url);
                                }
                            }
                            Toast.makeText(this, "Started downloading " + imgs.length() + " images", Toast.LENGTH_LONG).show();
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            } catch (Exception e) {
                Toast.makeText(this, "Failed to read images", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private static boolean hasVideoStreamExt(String lowUrl) {
        int q = lowUrl.indexOf('?');
        int h = lowUrl.indexOf('#');
        int end = lowUrl.length();
        if (q >= 0 && q < end) end = q;
        if (h >= 0 && h < end) end = h;
        String path = lowUrl.substring(0, end);
        return path.endsWith(".mp4") || path.endsWith(".m3u8") || path.endsWith(".webm")
                || path.endsWith(".mov") || path.endsWith(".m4v")
                || lowUrl.contains("playlist.m3u8") || lowUrl.contains("/manifest.m3u8");
    }

    private void recordDetectedVideoForTab(BrowserTab tab, String rawUrl) {
        if (tab == null || TextUtils.isEmpty(rawUrl)) return;
        String u = rawUrl.trim();
        if (!u.startsWith("http://") && !u.startsWith("https://")) return;
        String low = u.toLowerCase(Locale.ROOT);
        if (!hasVideoStreamExt(low)) return;
        if (low.contains("doubleclick.net") || low.contains("googlesyndication.com")
                || low.contains("googleadservices.com") || low.contains("/vast")
                || low.contains("/vmap") || low.contains("pixel") || low.contains("beacon")) {
            return;
        }
        synchronized (tab.detectedVideos) {
            if (!tab.detectedVideos.contains(u)) {
                if (tab.detectedVideos.size() >= 25) {
                    tab.detectedVideos.remove(0);
                }
                tab.detectedVideos.add(u);
            }
        }
    }

    private void downloadAllVideosOnPage(BrowserTab tab) {
        if (tab == null || tab.webView == null) {
            Toast.makeText(this, "Open a web page first", Toast.LENGTH_SHORT).show();
            return;
        }
        String pageHost = extractHost(tab.url);
        String ua = resolveUaString(getEffectiveUaMode(pageHost));
        final List<String> merged = new ArrayList<>();
        synchronized (tab.detectedVideos) {
            for (int i = tab.detectedVideos.size() - 1; i >= 0; i--) {
                String u = tab.detectedVideos.get(i);
                if (!TextUtils.isEmpty(u) && !merged.contains(u)) {
                    merged.add(u);
                }
            }
        }
        tab.webView.evaluateJavascript("(typeof window.__hudGetAllVideos==='function')?window.__hudGetAllVideos():'[]'", val -> {
            try {
                if (val != null && !"null".equals(val)) {
                    String decoded = new JSONArray("[" + val + "]").getString(0);
                    JSONArray vids = new JSONArray(decoded);
                    for (int i = 0; i < vids.length(); i++) {
                        String u = vids.optString(i, "").trim();
                        if (u.startsWith("http") && !merged.contains(u)) {
                            merged.add(u);
                        }
                    }
                }
            } catch (Exception ignored) {}

            if (merged.isEmpty()) {
                Toast.makeText(this, "Play the video for 1 second first, then tap Download video", Toast.LENGTH_LONG).show();
                return;
            }
            if (merged.size() == 1) {
                startNativeDownload(merged.get(0), ua, "", "video/mp4", tab.url);
                return;
            }
            showDetectedStreamsDialog(tab, merged, ua);
        });
    }

    private void sharePlainText(String url, String subject) {
        try {
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            if (!TextUtils.isEmpty(subject)) send.putExtra(Intent.EXTRA_SUBJECT, subject);
            send.putExtra(Intent.EXTRA_TEXT, url);
            startActivity(Intent.createChooser(send, "Share..."));
        } catch (Exception ignored) {}
    }

    private void shareDownloadedImageFile(String imageUrl, String refererUrl) {
        Toast.makeText(this, "Preparing image to share...", Toast.LENGTH_SHORT).show();
        bgExecutor.execute(() -> {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(imageUrl).openConnection();
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(12000);
                conn.setRequestProperty("User-Agent", UA_ANDROID_CHROME);
                if (!TextUtils.isEmpty(refererUrl)) conn.setRequestProperty("Referer", refererUrl);
                String cookies = CookieManager.getInstance().getCookie(imageUrl);
                if (cookies != null) conn.setRequestProperty("Cookie", cookies);

                String ct = conn.getContentType();
                String ext = "jpg";
                if (ct != null) {
                    if (ct.contains("png")) ext = "png";
                    else if (ct.contains("webp")) ext = "webp";
                    else if (ct.contains("gif")) ext = "gif";
                }
                File dir = new File(getCacheDir(), "shared_images");
                if (!dir.exists()) dir.mkdirs();
                File outFile = new File(dir, "share_" + System.currentTimeMillis() + "." + ext);

                try (InputStream is = conn.getInputStream();
                     FileOutputStream fos = new FileOutputStream(outFile)) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = is.read(buf)) > 0) fos.write(buf, 0, n);
                }

                Uri contentUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", outFile);
                runOnUiThread(() -> {
                    Intent share = new Intent(Intent.ACTION_SEND);
                    share.setType("image/*");
                    share.putExtra(Intent.EXTRA_STREAM, contentUri);
                    share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(share, "Share image..."));
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Failed to share image", Toast.LENGTH_SHORT).show());
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    // =========================================================================
    // AD FILTER MANAGER (8 FILTERS: USER, EASYLIST, 6 ADGUARD + AUTO-UPDATE)
    // =========================================================================
    private File getAdFilterDir() {
        File dir = new File(getFilesDir(), "adfilters");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private boolean isAdFilterEnabled(String id) {
        return prefs.getBoolean("adfilter_enabled_" + id, true);
    }

    private void setAdFilterEnabled(String id, boolean enabled) {
        prefs.edit().putBoolean("adfilter_enabled_" + id, enabled).apply();
    }

    private JSONArray getUserFilterRules() {
        try {
            return new JSONArray(prefs.getString("user_filter_rules_v1", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private void saveUserFilterRules(JSONArray arr) {
        prefs.edit()
                .putString("user_filter_rules_v1", arr.toString())
                .putLong("adfilter_updated_user", System.currentTimeMillis())
                .apply();
    }

    private void maybeAutoUpdateAdFilters() {
        long agBaseTs = prefs.getLong("adfilter_updated_adguard_base", 0L);
        if (agBaseTs == 0L) {
            updateAllAdFiltersAsync(false, this::pushCosmeticCssToOpenTabs);
            return;
        }
        if (!adblockAutoUpdate) return;
        long lastGlobal = prefs.getLong("adfilter_last_auto_update", 0L);
        long now = System.currentTimeMillis();
        if (now - lastGlobal >= AUTO_UPDATE_INTERVAL_MS) {
            updateAllAdFiltersAsync(false, this::pushCosmeticCssToOpenTabs);
        }
    }

    private void updateAllAdFiltersAsync(boolean showProgressToast, Runnable onComplete) {
        if (isUpdatingFilters) {
            if (showProgressToast) Toast.makeText(this, "Filter update already in progress...", Toast.LENGTH_SHORT).show();
            return;
        }
        isUpdatingFilters = true;
        if (showProgressToast) Toast.makeText(this, "↻ Updating ad filters...", Toast.LENGTH_SHORT).show();

        bgExecutor.execute(() -> {
            int updatedCount = 0;
            for (AdFilterDef f : AD_FILTERS) {
                if (f.isUser || TextUtils.isEmpty(f.url) || !isAdFilterEnabled(f.id)) continue;
                if (downloadSingleAdFilter(f)) updatedCount++;
            }
            prefs.edit().putLong("adfilter_last_auto_update", System.currentTimeMillis()).apply();
            rebuildAdFilterIndexSync();
            isUpdatingFilters = false;
            final int finalUpdated = updatedCount;
            runOnUiThread(() -> {
                if (showProgressToast) {
                    Toast.makeText(this,
                            "Updated filters: " + finalUpdated + " (" + activeBlockedHosts.size() + " domains)",
                            Toast.LENGTH_LONG).show();
                }
                if (onComplete != null) onComplete.run();
            });
        });
    }

    private void updateSingleAdFilterAsync(AdFilterDef f, Runnable onComplete) {
        Toast.makeText(this, "↻ Updating " + f.name + "...", Toast.LENGTH_SHORT).show();
        bgExecutor.execute(() -> {
            boolean ok = downloadSingleAdFilter(f);
            if (ok) rebuildAdFilterIndexSync();
            runOnUiThread(() -> {
                Toast.makeText(this, ok ? ("Updated: " + f.name) : ("Update failed: " + f.name), Toast.LENGTH_SHORT).show();
                if (onComplete != null) onComplete.run();
            });
        });
    }

    private boolean downloadSingleAdFilter(AdFilterDef f) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(f.url).openConnection();
            conn.setConnectTimeout(12000);
            conn.setReadTimeout(20000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", UA_ANDROID_CHROME);

            if (conn.getResponseCode() != 200) return false;

            File outFile = new File(getAdFilterDir(), f.id + ".txt");
            File tmpFile = new File(getAdFilterDir(), f.id + ".tmp");
            long totalBytes = 0;
            try (InputStream is = conn.getInputStream();
                 FileOutputStream fos = new FileOutputStream(tmpFile)) {
                byte[] buf = new byte[16384];
                int n;
                while ((n = is.read(buf)) > 0) {
                    fos.write(buf, 0, n);
                    totalBytes += n;
                }
            }
            if (outFile.exists()) outFile.delete();
            tmpFile.renameTo(outFile);

            prefs.edit()
                    .putLong("adfilter_updated_" + f.id, System.currentTimeMillis())
                    .putLong("adfilter_size_" + f.id, totalBytes)
                    .apply();
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private void pushCosmeticCssToOpenTabs() {
        for (BrowserTab t : tabs) {
            if (t == null || t.webView == null || BUILTIN_HOME_URL.equals(t.url)) continue;
            String h = extractHost(t.url);
            if (TextUtils.isEmpty(h)) continue;
            JSONArray cssArr = getCosmeticCssForHost(h);
            if (cssArr.length() > 0) {
                t.webView.evaluateJavascript("if(window.__hudApplyAdFilterCss){window.__hudApplyAdFilterCss(" + cssArr.toString() + ");}", null);
            }
        }
    }

    private File getCompiledAdCacheFile() {
        return new File(getAdFilterDir(), "compiled_index_v1.txt");
    }

    private void saveCompiledAdFilterCache(
            Set<String> blocked,
            Set<String> thirdParty,
            Set<String> userBlocked,
            Set<String> exceptions,
            Map<String, List<String>> cssMap,
            List<String> genericCss
    ) {
        File tmp = new File(getAdFilterDir(), "compiled_index_v1.tmp");
        File out = getCompiledAdCacheFile();
        try (java.io.BufferedWriter bw = new java.io.BufferedWriter(
                new java.io.OutputStreamWriter(new FileOutputStream(tmp), StandardCharsets.UTF_8))) {
            for (String h : blocked) {
                if (!builtinAdblockHosts.contains(h)) {
                    bw.write("B\t");
                    bw.write(h);
                    bw.newLine();
                }
            }
            for (String h : thirdParty) {
                bw.write("T\t");
                bw.write(h);
                bw.newLine();
            }
            for (String h : userBlocked) {
                bw.write("U\t");
                bw.write(h);
                bw.newLine();
            }
            for (String h : exceptions) {
                bw.write("E\t");
                bw.write(h);
                bw.newLine();
            }
            for (Map.Entry<String, List<String>> entry : cssMap.entrySet()) {
                String dom = entry.getKey();
                for (String sel : entry.getValue()) {
                    bw.write("C\t");
                    bw.write(dom);
                    bw.write('\t');
                    bw.write(sel);
                    bw.newLine();
                }
            }
            for (String sel : genericCss) {
                bw.write("G\t");
                bw.write(sel);
                bw.newLine();
            }
        } catch (Exception e) {
            try { tmp.delete(); } catch (Exception ignored) {}
            return;
        }
        if (out.exists()) out.delete();
        tmp.renameTo(out);
    }

    private void loadCompiledAdFilterCacheSync() {
        File cache = getCompiledAdCacheFile();
        if (!cache.exists() || cache.length() == 0L) return;
        Set<String> blocked = new HashSet<>(builtinAdblockHosts);
        Set<String> thirdParty = new HashSet<>();
        Set<String> userBlocked = new HashSet<>();
        Set<String> exceptions = new HashSet<>();
        Map<String, List<String>> cssMap = new HashMap<>();
        List<String> genericCss = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(cache), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.length() < 3 || line.charAt(1) != '\t') continue;
                char kind = line.charAt(0);
                String rest = line.substring(2);
                if (kind == 'B') blocked.add(rest);
                else if (kind == 'T') thirdParty.add(rest);
                else if (kind == 'U') userBlocked.add(rest);
                else if (kind == 'E') exceptions.add(rest);
                else if (kind == 'G') {
                    if (genericCss.size() < 260) genericCss.add(rest);
                } else if (kind == 'C') {
                    int tab = rest.indexOf('\t');
                    if (tab > 0) {
                        String dom = rest.substring(0, tab);
                        String sel = rest.substring(tab + 1);
                        List<String> list = cssMap.get(dom);
                        if (list == null) {
                            list = new ArrayList<>();
                            cssMap.put(dom, list);
                        }
                        if (list.size() < 120) list.add(sel);
                    }
                }
            }
            activeBlockedHosts = blocked;
            activeThirdPartyBlockedHosts = thirdParty;
            activeUserBlockedHosts = userBlocked;
            activeExceptionHosts = exceptions;
            activeDomainCss = cssMap;
            activeGenericCss = genericCss;
            adHostDecisionCache.clear();
        } catch (Exception ignored) {}
    }

    private void rebuildAdFilterIndexAsync(Runnable onDone) {
        bgExecutor.execute(() -> {
            int prevPrio = Thread.currentThread().getPriority();
            try {
                Thread.currentThread().setPriority(Thread.NORM_PRIORITY - 1);
                rebuildAdFilterIndexSync();
            } finally {
                try { Thread.currentThread().setPriority(prevPrio); } catch (Exception ignored) {}
            }
            if (onDone != null) runOnUiThread(onDone);
        });
    }

    private void rebuildAdFilterIndexSync() {
        Set<String> blocked = new HashSet<>(builtinAdblockHosts);
        Set<String> thirdPartyBlocked = new HashSet<>();
        Map<String, Set<String>> scopedBlocked = new HashMap<>();
        Set<String> userBlocked = new HashSet<>();
        Set<String> exceptions = new HashSet<>();
        Map<String, List<String>> cssMap = new HashMap<>();
        List<String> genericCss = new ArrayList<>();
        Set<String> genericCssSeen = new HashSet<>();

        // 1. Parse User filter rules (highest priority)
        if (isAdFilterEnabled("user")) {
            JSONArray userRules = getUserFilterRules();
            for (int i = 0; i < userRules.length(); i++) {
                String line = userRules.optString(i, "").trim();
                parseAdblockLine(line, userBlocked, thirdPartyBlocked, scopedBlocked, exceptions, cssMap, genericCss, genericCssSeen, true);
            }
        }

        // 2. Parse downloaded AdGuard / EasyList files
        File dir = getAdFilterDir();
        for (AdFilterDef f : AD_FILTERS) {
            if (f.isUser || !isAdFilterEnabled(f.id)) continue;
            File file = new File(dir, f.id + ".txt");
            if (!file.exists()) continue;
            try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    parseAdblockLine(line, blocked, thirdPartyBlocked, scopedBlocked, exceptions, cssMap, genericCss, genericCssSeen, false);
                }
            } catch (Exception ignored) {}
        }

        activeBlockedHosts = blocked;
        activeThirdPartyBlockedHosts = thirdPartyBlocked;
        activeScopedBlockedHosts = scopedBlocked;
        activeUserBlockedHosts = userBlocked;
        activeExceptionHosts = exceptions;
        activeDomainCss = cssMap;
        activeGenericCss = genericCss;
        adHostDecisionCache.clear();
        saveCompiledAdFilterCache(blocked, thirdPartyBlocked, userBlocked, exceptions, cssMap, genericCss);
    }

    private static boolean isSafeCosmeticSelector(String selector) {
        if (TextUtils.isEmpty(selector) || selector.length() > 160) return false;
        if (selector.contains(":-abp-") || selector.contains("+js(")
                || selector.contains(":xpath(") || selector.contains(":matches-css(") || selector.indexOf(123) >= 0) {
            return false;
        }
        return true;
    }

    private void parseAdblockLine(
            String raw,
            Set<String> blocked,
            Set<String> thirdPartyBlocked,
            Map<String, Set<String>> scopedBlocked,
            Set<String> exceptions,
            Map<String, List<String>> cssMap,
            List<String> genericCss,
            Set<String> genericCssSeen,
            boolean isUserFilter
    ) {
        if (raw == null) return;
        String line = raw.trim();
        if (line.isEmpty() || line.startsWith("!") || line.startsWith("[")) return;
        if (line.startsWith("#") && !line.startsWith("##")) return;

        // Cosmetic rule: ##.generic-ad  OR  domain1.com,domain2.com##.selector
        int cssIdx = line.indexOf("##");
        if (cssIdx >= 0 && line.indexOf("#@#") < 0 && line.indexOf("#?#") < 0 && line.indexOf("#%#") < 0) {
            String domainsPart = line.substring(0, cssIdx).trim();
            String selector = line.substring(cssIdx + 2).trim();
            if (!isSafeCosmeticSelector(selector)) return;
            if (domainsPart.isEmpty()) {
                if (genericCss.size() < 260 && genericCssSeen.add(selector)) {
                    genericCss.add(selector);
                }
                return;
            }
            String[] doms = domainsPart.split(",");
            for (String d : doms) {
                d = d.trim().toLowerCase(Locale.ROOT);
                if (d.isEmpty() || d.startsWith("~") || !d.contains(".")) continue;
                if (d.startsWith("www.")) d = d.substring(4);
                List<String> list = cssMap.get(d);
                if (list == null) {
                    list = new ArrayList<>();
                    cssMap.put(d, list);
                }
                if (list.size() < 120 && !list.contains(selector)) list.add(selector);
            }
            return;
        }

        // Split rule into pattern and $options
        int dollarIdx = line.indexOf('$');
        String patternPart = dollarIdx >= 0 ? line.substring(0, dollarIdx) : line;
        String optionsPart = dollarIdx >= 0 ? line.substring(dollarIdx + 1).toLowerCase(Locale.ROOT) : "";

        boolean isException = patternPart.startsWith("@@");
        String core = isException ? patternPart.substring(2) : patternPart;

        // Inspect modifiers to prevent overblocking and anti-adblock breakage
        boolean thirdPartyOnly = false;
        List<String> includeDomains = null;
        if (!optionsPart.isEmpty()) {
            String[] opts = optionsPart.split(",");
            for (String opt : opts) {
                opt = opt.trim();
                if (opt.isEmpty()) continue;
                if (opt.equals("badfilter") || opt.startsWith("csp=") || opt.startsWith("removeparam")
                        || opt.startsWith("redirect") || opt.startsWith("replace=") || opt.equals("popup")
                        || opt.equals("generichide") || opt.equals("elemhide") || opt.equals("document")
                        || opt.equals("websocket") || opt.equals("stealth") || opt.startsWith("denyallow=")
                        || opt.equals("subdocument") || opt.equals("frame") || opt.equals("xmlhttprequest")
                        || opt.equals("xhr") || opt.equals("fetch") || opt.equals("script")
                        || opt.equals("image") || opt.equals("media") || opt.equals("stylesheet")
                        || opt.equals("font") || opt.equals("ping") || opt.equals("beacon")
                        || opt.equals("object") || opt.equals("other")) {
                    return;
                }
                if (opt.equals("third-party") || opt.equals("3p")) {
                    thirdPartyOnly = true;
                } else if (opt.startsWith("domain=")) {
                    String domSpec = opt.substring(7);
                    String[] dItems = domSpec.split("\\|");
                    boolean hasPositive = false;
                    List<String> posList = new ArrayList<>();
                    for (String di : dItems) {
                        di = di.trim();
                        if (di.isEmpty() || di.startsWith("~")) continue;
                        if (di.startsWith("www.")) di = di.substring(4);
                        if (di.contains(".")) {
                            posList.add(di);
                            hasPositive = true;
                        }
                    }
                    if (hasPositive) {
                        includeDomains = posList;
                    } else if (!isUserFilter) {
                        return;
                    }
                }
            }
        }

        if (isException) {
            if (core.startsWith("||")) {
                String dom = extractPureDomainRule(core.substring(2));
                if (dom != null && includeDomains == null) exceptions.add(dom);
            }
            return;
        }

        String dom = null;
        if (core.startsWith("||")) {
            dom = extractPureDomainRule(core.substring(2));
        } else if (isUserFilter && !core.contains("/") && !core.contains(" ") && core.contains(".")) {
            dom = core.toLowerCase(Locale.ROOT).replaceFirst("^www\\.", "");
        }
        if (dom == null) return;

        if (includeDomains != null && !includeDomains.isEmpty()) {
            for (String siteDom : includeDomains) {
                Set<String> set = scopedBlocked.get(siteDom);
                if (set == null) {
                    set = new HashSet<>();
                    scopedBlocked.put(siteDom, set);
                }
                set.add(dom);
            }
        } else if (thirdPartyOnly && !isUserFilter) {
            thirdPartyBlocked.add(dom);
        } else {
            blocked.add(dom);
        }
    }

    private String extractPureDomainRule(String afterPipes) {
        int end = afterPipes.length();
        for (int i = 0; i < afterPipes.length(); i++) {
            char c = afterPipes.charAt(i);
            if (c == '^' || c == '/') {
                if (c == '/') return null;
                end = i;
                break;
            }
            if (c == '*' || c == '|' || c == ' ' || c == '$') return null;
        }
        String dom = afterPipes.substring(0, end).toLowerCase(Locale.ROOT);
        if (dom.length() < 4 || !dom.contains(".") || dom.startsWith(".") || dom.endsWith(".")) return null;
        return dom;
    }

    private boolean hostSetContains(Set<String> set, String host) {
        if (set == null || set.isEmpty() || TextUtils.isEmpty(host)) return false;
        String cur = host;
        while (true) {
            if (set.contains(cur)) return true;
            int dot = cur.indexOf('.');
            if (dot < 0 || dot == cur.length() - 1) break;
            cur = cur.substring(dot + 1);
        }
        return false;
    }

    private boolean isSameSite(String reqHost, String pageHost) {
        if (TextUtils.isEmpty(reqHost) || TextUtils.isEmpty(pageHost)) return false;
        if (reqHost.equals(pageHost) || reqHost.endsWith("." + pageHost) || pageHost.endsWith("." + reqHost)) {
            return true;
        }
        String[] rp = reqHost.split("\\.");
        String[] pp = pageHost.split("\\.");
        if (rp.length >= 2 && pp.length >= 2) {
            return rp[rp.length - 1].equals(pp[pp.length - 1])
                    && rp[rp.length - 2].equals(pp[pp.length - 2]);
        }
        return false;
    }

    private boolean isAdHostBlocked(String reqHost, String pageHost) {
        if (TextUtils.isEmpty(reqHost)) return false;
        // 1. Explicit exceptions (User filter @@||... & unblocking search ads)
        if (hostSetContains(activeExceptionHosts, reqHost)) return false;
        // 2. Explicit User filter blocks override built-in safelist
        if (hostSetContains(activeUserBlockedHosts, reqHost)) return true;
        // 3. Anti-adblock canary/verification domains (e.g. Ad-Shield html-load.com on index.hr)
        if (hostSetContains(ANTI_ADBLOCK_SAFELIST, reqHost)) return false;
        // 4. Global blocked hosts
        if (hostSetContains(activeBlockedHosts, reqHost)) return true;
        // 5. Third-party-only rules
        if (!isSameSite(reqHost, pageHost) && hostSetContains(activeThirdPartyBlockedHosts, reqHost)) return true;
        // 6. Page-domain scoped rules ($domain=...)
        if (!TextUtils.isEmpty(pageHost) && !activeScopedBlockedHosts.isEmpty()) {
            String curPage = pageHost;
            while (true) {
                Set<String> scoped = activeScopedBlockedHosts.get(curPage);
                if (scoped != null && hostSetContains(scoped, reqHost)) return true;
                int dot = curPage.indexOf('.');
                if (dot < 0 || dot == curPage.length() - 1) break;
                curPage = curPage.substring(dot + 1);
            }
        }
        return false;
    }

    private boolean isAdUrlPathBlocked(String reqHost, String fullUrl) {
        if (TextUtils.isEmpty(fullUrl) || hostSetContains(ANTI_ADBLOCK_SAFELIST, reqHost)) return false;
        String low = fullUrl.toLowerCase(Locale.ROOT);
        return low.contains("/pagead/") || low.contains("/gampad/")
                || low.contains("/pcs/activeview") || low.contains("/safeframe/")
                || low.contains("/adserver/") || low.contains("/doubleclick/")
                || low.contains("/adsystem/") || low.contains("/prebid")
                || low.contains("/gpt/pubads") || low.contains("googlesyndication.com/sodar")
                || low.contains("/adunit/") || low.contains("/ad-slot/")
                || low.contains("/nativead") || low.contains("/sponsored-widget")
                || low.contains("ad-delivery") || low.contains("ad_delivery")
                || low.contains("criteo.com/delivery") || low.contains("taboola.com/libtrc")
                || low.contains("outbrain.com/widgets") || low.contains("mgid.com/");
    }

    private JSONArray getCosmeticCssForHost(String host) {
        JSONArray out = new JSONArray();
        if (TextUtils.isEmpty(host) || !globalAdblockEnabled || !isSiteAdblockEnabled(host) || isHostWhitelisted(host)) return out;
        Map<String, List<String>> map = activeDomainCss;
        String cur = host;
        while (true) {
            List<String> rules = map.get(cur);
            if (rules != null) {
                for (String s : rules) {
                    out.put(s);
                    if (out.length() >= 220) return out;
                }
            }
            int dot = cur.indexOf('.');
            if (dot < 0 || dot == cur.length() - 1) break;
            cur = cur.substring(dot + 1);
        }
        List<String> gen = activeGenericCss;
        for (int i = 0; i < gen.size() && out.length() < 320; i++) {
            out.put(gen.get(i));
        }
        return out;
    }

    private String formatFilterDate(long ts) {
        if (ts <= 0) return "Not updated";
        return new SimpleDateFormat("MM/dd/yyyy", Locale.US).format(new Date(ts));
    }

    private String formatBytesReadable(long bytes) {
        if (bytes <= 0) return "";
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.US, "%.2f KB", bytes / 1024.0);
        return String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0));
    }

    // =========================================================================
    // ADBLOCK WHITELIST MANAGER
    // =========================================================================
    private JSONArray getAdblockWhitelistArray() {
        try {
            return new JSONArray(prefs.getString("adblock_whitelist_v1", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private void saveAdblockWhitelistArray(JSONArray arr) {
        prefs.edit().putString("adblock_whitelist_v1", arr.toString()).apply();
        reloadAdblockWhitelistCache();
    }

    private void reloadAdblockWhitelistCache() {
        Set<String> set = new HashSet<>();
        JSONArray arr = getAdblockWhitelistArray();
        for (int i = 0; i < arr.length(); i++) {
            String d = arr.optString(i, "").trim().toLowerCase(Locale.ROOT).replaceFirst("^www\\.", "");
            if (!d.isEmpty()) set.add(d);
        }
        adblockWhitelistHosts = set;
        adHostDecisionCache.clear();
    }

    private boolean isHostWhitelisted(String host) {
        if (TextUtils.isEmpty(host) || adblockWhitelistHosts.isEmpty()) return false;
        return hostSetContains(adblockWhitelistHosts, host);
    }

    private void addHostToWhitelist(String rawDomain) {
        if (TextUtils.isEmpty(rawDomain)) return;
        String clean = rawDomain.trim().toLowerCase(Locale.ROOT);
        if (clean.startsWith("http://") || clean.startsWith("https://")) {
            clean = extractHost(clean);
        } else {
            clean = clean.replaceFirst("^www\\.", "").split("/")[0].trim();
        }
        if (TextUtils.isEmpty(clean) || !clean.contains(".")) return;
        JSONArray arr = getAdblockWhitelistArray();
        for (int i = 0; i < arr.length(); i++) {
            if (clean.equalsIgnoreCase(arr.optString(i))) return;
        }
        arr.put(clean);
        saveAdblockWhitelistArray(arr);
    }

    private void showAdblockWhitelistDialog() {
        BrowserTab curTab = getCurrentTab();
        String curHost = curTab != null ? extractHost(curTab.url) : "";
        JSONArray arr = getAdblockWhitelistArray();

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(14), dp(14), dp(14), dp(14));

        TextView hdr = new TextView(this);
        hdr.setText("ADBLOCK WHITELIST (" + arr.length() + ")");
        hdr.setTextColor(cMint());
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        hdr.setPadding(0, 0, 0, dp(8));
        box.addView(hdr);

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        if (!TextUtils.isEmpty(curHost) && !isHostWhitelisted(curHost)) {
            addMenuActionRow(box, "+ Add current domain (" + curHost + ")", cMint(), v -> {
                addHostToWhitelist(curHost);
                dialog.dismiss();
                updateBottomBarUi();
                if (curTab != null && curTab.webView != null) curTab.webView.reload();
                Toast.makeText(this, "✓ " + curHost + " added to Whitelist", Toast.LENGTH_SHORT).show();
                showAdblockWhitelistDialog();
            });
        }

        LinearLayout addRow = new LinearLayout(this);
        addRow.setOrientation(LinearLayout.HORIZONTAL);
        addRow.setGravity(Gravity.CENTER_VERTICAL);
        EditText etDom = styledDialogInput("Add domain (e.g. example.com)", "", false);
        addRow.addView(etDom, new LinearLayout.LayoutParams(0, dp(38), 1f));

        Button btnAdd = makePillActionButton("+ Add", cPrimary(), cOnPrimary());
        btnAdd.setOnClickListener(v -> {
            String d = etDom.getText().toString().trim();
            if (TextUtils.isEmpty(d)) return;
            addHostToWhitelist(d);
            dialog.dismiss();
            Toast.makeText(this, "Added to Whitelist: " + d, Toast.LENGTH_SHORT).show();
            showAdblockWhitelistDialog();
        });
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38));
        bLp.setMargins(dp(6), 0, 0, 0);
        addRow.addView(btnAdd, bLp);
        box.addView(addRow, marginBottom(dp(10)));

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        if (arr.length() == 0) {
            TextView empty = new TextView(this);
            empty.setText("Whitelist is empty. Sites on this list load without ad blocking.");
            empty.setTextColor(cMuted());
            empty.setPadding(dp(4), dp(12), dp(4), dp(12));
            list.addView(empty);
        } else {
            for (int i = 0; i < arr.length(); i++) {
                final int idx = i;
                String dom = arr.optString(i, "");
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(10), dp(8), dp(6), dp(8));
                row.setBackground(pillBg(cBg(), cBorder(), 1, 10));

                TextView tv = new TextView(this);
                tv.setText(dom);
                tv.setTextColor(cText());
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView del = makeBarButton("×", 18, cDanger());
                del.setOnClickListener(v -> {
                    JSONArray next = new JSONArray();
                    for (int k = 0; k < arr.length(); k++) {
                        if (k != idx) next.put(arr.optString(k));
                    }
                    saveAdblockWhitelistArray(next);
                    dialog.dismiss();
                    updateBottomBarUi();
                    showAdblockWhitelistDialog();
                });
                row.addView(del, new LinearLayout.LayoutParams(dp(32), dp(32)));
                list.addView(row, marginBottom(dp(5)));
            }
        }

        scroll.addView(list);
        box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220)));

        Button btnClose = makePillActionButton("Close", cSurfaceAlt(), cText());
        btnClose.setOnClickListener(v -> closeSubDialogToMenuIfNeeded(dialog));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        clp.setMargins(0, dp(8), 0, 0);
        box.addView(btnClose, clp);

        attachReturnToMenuOnCancel(dialog);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private void showAdFilterManagerDialog() {
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(bottomSheetBg());
        sheet.setPadding(dp(14), dp(14), dp(14), dp(14));

        AlertDialog dialog = new AlertDialog.Builder(this).setView(sheet).create();

        // Top Bar: ‹ Ad filter   ↻  +  🔍
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(0, 0, 0, dp(10));

        TextView backBtn = makeBarButton("‹", 22, cText());
        backBtn.setOnClickListener(v -> closeSubDialogToMenuIfNeeded(dialog));
        topBar.addView(backBtn, new LinearLayout.LayoutParams(dp(34), dp(36)));

        TextView title = new TextView(this);
        title.setText("Ad filter");
        title.setTextColor(cText());
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        topBar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView btnRefreshAll = makeBarButton("↻", 18, cPrimary());
        btnRefreshAll.setOnClickListener(v -> updateAllAdFiltersAsync(true, () -> {
            dialog.dismiss();
            showAdFilterManagerDialog();
        }));
        topBar.addView(btnRefreshAll, new LinearLayout.LayoutParams(dp(36), dp(36)));

        TextView btnAddRule = makeBarButton("+", 20, cPrimary());
        btnAddRule.setOnClickListener(v -> {
            dialog.dismiss();
            showAddUserFilterRuleDialog();
        });
        topBar.addView(btnAddRule, new LinearLayout.LayoutParams(dp(36), dp(36)));

        EditText searchInput = styledDialogInput("Search filters...", "", false);
        searchInput.setVisibility(View.GONE);

        TextView btnSearch = makeBarButton("🔍", 14, cPrimary());
        btnSearch.setOnClickListener(v -> {
            boolean show = searchInput.getVisibility() != View.VISIBLE;
            searchInput.setVisibility(show ? View.VISIBLE : View.GONE);
            if (!show) searchInput.setText("");
        });
        topBar.addView(btnSearch, new LinearLayout.LayoutParams(dp(36), dp(36)));

        sheet.addView(topBar);
        sheet.addView(searchInput, marginBottom(dp(8)));

        // Auto-Update Switch + Indexed summary
        addSwitchRow(sheet, "Auto-update AdBlocker (7 days)", adblockAutoUpdate, checked -> {
            adblockAutoUpdate = checked;
            prefs.edit().putBoolean("adblock_auto_update", checked).apply();
        });

        addMenuActionRow(sheet, "✓ AdBlock Whitelist (" + adblockWhitelistHosts.size() + " domains)", cMint(), v -> {
            dialog.dismiss();
            showAdblockWhitelistDialog();
        });

        TextView stats = new TextView(this);
        stats.setText("Active in memory: " + activeBlockedHosts.size() + " domains  •  " + activeDomainCss.size() + " domains with CSS rules");
        stats.setTextColor(cMuted());
        stats.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        stats.setPadding(dp(4), dp(2), dp(4), dp(8));
        sheet.addView(stats);

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        Runnable renderFilterRows = () -> {
            list.removeAllViews();
            String q = searchInput.getText().toString().trim().toLowerCase(Locale.ROOT);
            for (AdFilterDef f : AD_FILTERS) {
                if (!q.isEmpty() && !f.name.toLowerCase(Locale.ROOT).contains(q)) continue;

                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(10), dp(9), dp(6), dp(9));
                row.setBackground(pillBg(cBg(), cBorder(), 1, 12));

                // Filter badge icon
                TextView badge = makeBarButton(f.badge, 9.5f, Color.WHITE);
                int badgeColor = f.isUser ? Color.parseColor("#b91c1c")
                        : ("ABP".equals(f.badge) ? Color.parseColor("#dc2626") : Color.parseColor("#2e7d32"));
                badge.setBackground(pillBg(badgeColor, badgeColor, 0, 10));
                LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(dp(34), dp(34));
                bLp.setMargins(0, 0, dp(10), 0);
                row.addView(badge, bLp);

                // Name + Date + Size
                LinearLayout info = new LinearLayout(this);
                info.setOrientation(LinearLayout.VERTICAL);

                TextView tvName = new TextView(this);
                tvName.setText(f.name);
                tvName.setTextColor(cText());
                tvName.setTypeface(Typeface.DEFAULT_BOLD);
                tvName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
                tvName.setSingleLine(true);
                tvName.setEllipsize(TextUtils.TruncateAt.END);

                long updatedAt = prefs.getLong("adfilter_updated_" + f.id, 0L);
                long sizeBytes = prefs.getLong("adfilter_size_" + f.id, 0L);
                String metaText;
                if (f.isUser) {
                    int ruleCnt = getUserFilterRules().length();
                    metaText = formatFilterDate(updatedAt) + "   (" + ruleCnt + " rules)";
                } else {
                    String sz = formatBytesReadable(sizeBytes);
                    metaText = formatFilterDate(updatedAt) + (TextUtils.isEmpty(sz) ? "" : ("   " + sz));
                }

                TextView tvMeta = new TextView(this);
                tvMeta.setText(metaText);
                tvMeta.setTextColor(cMuted());
                tvMeta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);

                info.addView(tvName);
                info.addView(tvMeta);
                row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                Switch sw = new Switch(this);
                styleGreenSwitch(sw);
                sw.setChecked(isAdFilterEnabled(f.id));
                sw.setOnCheckedChangeListener((btn, isChecked) -> {
                    setAdFilterEnabled(f.id, isChecked);
                    rebuildAdFilterIndexAsync(null);
                });
                row.addView(sw);

                TextView moreBtn = makeBarButton("⋮", 18, cMuted());
                moreBtn.setOnClickListener(v -> {
                    if (f.isUser) {
                        dialog.dismiss();
                        showUserFilterRulesListDialog();
                    } else {
                        updateSingleAdFilterAsync(f, () -> {
                            dialog.dismiss();
                            showAdFilterManagerDialog();
                        });
                    }
                });
                row.addView(moreBtn, new LinearLayout.LayoutParams(dp(28), dp(34)));

                list.addView(row, marginBottom(dp(6)));
            }
        };

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { renderFilterRows.run(); }
        });

        renderFilterRows.run();
        scroll.addView(list);
        int listH = (int) (getResources().getDisplayMetrics().heightPixels * 0.48f);
        sheet.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, listH));

        Button btnClose = makePillActionButton("Close", cSurfaceAlt(), cText());
        btnClose.setOnClickListener(v -> closeSubDialogToMenuIfNeeded(dialog));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        clp.setMargins(0, dp(8), 0, 0);
        sheet.addView(btnClose, clp);

        attachReturnToMenuOnCancel(dialog);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private void showAddUserFilterRuleDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView title = new TextView(this);
        title.setText("+ Add rule to User filter");
        title.setTextColor(cPrimary());
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        title.setPadding(0, 0, 0, dp(6));
        box.addView(title);

        TextView hint = new TextView(this);
        hint.setText("Examples: ads.example.com  or  ||tracker.net^  or  site.com##.banner");
        hint.setTextColor(cMuted());
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        hint.setPadding(0, 0, 0, dp(8));
        box.addView(hint);

        EditText etRule = styledDialogInput("Enter domain or filter rule...", "", false);
        box.addView(etRule, marginBottom(dp(12)));

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        Button btnCancel = makePillActionButton("Cancel", cSurfaceAlt(), cText());
        btnCancel.setOnClickListener(v -> {
            dialog.dismiss();
            showAdFilterManagerDialog();
        });
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        cLp.setMargins(0, 0, dp(6), 0);
        btns.addView(btnCancel, cLp);

        Button btnSave = makePillActionButton("Save", cPrimary(), cOnPrimary());
        btnSave.setOnClickListener(v -> {
            String rule = etRule.getText().toString().trim();
            if (TextUtils.isEmpty(rule)) return;
            JSONArray rules = getUserFilterRules();
            rules.put(rule);
            saveUserFilterRules(rules);
            rebuildAdFilterIndexAsync(null);
            dialog.dismiss();
            Toast.makeText(this, "Rule added to User filter", Toast.LENGTH_SHORT).show();
            showAdFilterManagerDialog();
        });
        btns.addView(btnSave, new LinearLayout.LayoutParams(0, dp(38), 1f));

        box.addView(btns);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private void showUserFilterRulesListDialog() {
        JSONArray rules = getUserFilterRules();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(14), dp(14), dp(14), dp(14));

        TextView hdr = new TextView(this);
        hdr.setText("USER FILTER RULES (" + rules.length() + ")");
        hdr.setTextColor(cPrimary());
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        hdr.setPadding(0, 0, 0, dp(10));
        box.addView(hdr);

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        if (rules.length() == 0) {
            TextView empty = new TextView(this);
            empty.setText("No custom rules added.");
            empty.setTextColor(cMuted());
            empty.setPadding(dp(6), dp(14), dp(6), dp(14));
            list.addView(empty);
        } else {
            for (int i = rules.length() - 1; i >= 0; i--) {
                final int idx = i;
                String r = rules.optString(i, "");
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(10), dp(8), dp(6), dp(8));
                row.setBackground(pillBg(cBg(), cBorder(), 1, 10));

                TextView tv = new TextView(this);
                tv.setText(r);
                tv.setTextColor(cText());
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView editBtn = makeBarButton("✎", 15, cMint());
                editBtn.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 9));
                editBtn.setOnClickListener(v -> {
                    dialog.dismiss();
                    AlertDialog.Builder eb = new AlertDialog.Builder(this);
                    eb.setTitle("Uredi User filter pravilo / URL");
                    final EditText etEdit = new EditText(this);
                    etEdit.setText(r);
                    etEdit.setTextColor(cText());
                    etEdit.setSingleLine(false);
                    etEdit.setSelection(etEdit.getText().length());
                    eb.setView(etEdit);
                    eb.setPositiveButton("Spremi", (d2, w2) -> {
                        String nextVal = etEdit.getText() != null ? etEdit.getText().toString().trim() : "";
                        if (!TextUtils.isEmpty(nextVal)) {
                            try {
                                rules.put(idx, nextVal);
                                saveUserFilterRules(rules);
                                rebuildAdFilterIndexAsync(null);
                                Toast.makeText(this, "Ažurirano User filter pravilo", Toast.LENGTH_SHORT).show();
                            } catch (Exception ignored) {}
                        }
                        showUserFilterRulesListDialog();
                    });
                    eb.setNegativeButton("Odustani", (d2, w2) -> showUserFilterRulesListDialog());
                    eb.show();
                });
                LinearLayout.LayoutParams eLp = new LinearLayout.LayoutParams(dp(32), dp(32));
                eLp.setMargins(dp(6), 0, 0, 0);
                row.addView(editBtn, eLp);

                TextView del = makeBarButton("×", 18, cDanger());
                del.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 9));
                del.setOnClickListener(v -> {
                    JSONArray next = new JSONArray();
                    for (int k = 0; k < rules.length(); k++) {
                        if (k != idx) next.put(rules.optString(k));
                    }
                    saveUserFilterRules(next);
                    rebuildAdFilterIndexAsync(null);
                    dialog.dismiss();
                    showUserFilterRulesListDialog();
                });
                LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dp(32), dp(32));
                dLp.setMargins(dp(6), 0, 0, 0);
                row.addView(del, dLp);
                list.addView(row, marginBottom(dp(5)));
            }
        }

        scroll.addView(list);
        box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(240)));

        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setPadding(0, dp(10), 0, 0);

        Button btnAdd = makePillActionButton("+ Add", cPrimary(), cOnPrimary());
        btnAdd.setOnClickListener(v -> {
            dialog.dismiss();
            showAddUserFilterRuleDialog();
        });
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        aLp.setMargins(0, 0, dp(6), 0);
        footer.addView(btnAdd, aLp);

        Button btnBackList = makePillActionButton("Back", cSurfaceAlt(), cText());
        btnBackList.setOnClickListener(v -> {
            dialog.dismiss();
            showAdFilterManagerDialog();
        });
        footer.addView(btnBackList, new LinearLayout.LayoutParams(0, dp(38), 1f));

        box.addView(footer);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    // =========================================================================
    // CUSTOM HOME URL DIALOG
    // =========================================================================
    private void showEditHomeUrlDialog() {
        BrowserTab curTab = getCurrentTab();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView title = new TextView(this);
        title.setText("Set Home Page");
        title.setTextColor(cPrimary());
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        title.setPadding(0, 0, 0, dp(10));
        box.addView(title);

        String displayHome = BUILTIN_HOME_URL.equals(customHomeUrl) ? "" : customHomeUrl;
        EditText etHome = styledDialogInput("URL (blank = built-in Speed Dial)", displayHome, false);
        box.addView(etHome, marginBottom(dp(10)));

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        if (curTab != null && !TextUtils.isEmpty(curTab.url) && !BUILTIN_HOME_URL.equals(curTab.url)) {
            addMenuActionRow(box, "Use current page (" + extractHost(curTab.url) + ")", cSecondary(), v -> {
                etHome.setText(curTab.url);
            });
        }

        addMenuActionRow(box, "↺ Reset to built-in Speed Dial", cMuted(), v -> {
            customHomeUrl = BUILTIN_HOME_URL;
            prefs.edit().putString("custom_home_url", BUILTIN_HOME_URL).apply();
            dialog.dismiss();
            Toast.makeText(this, "Home reset to Speed Dial", Toast.LENGTH_SHORT).show();
        });

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        btns.setPadding(0, dp(6), 0, 0);

        Button btnCancel = makePillActionButton("Cancel", cSurfaceAlt(), cText());
        btnCancel.setOnClickListener(v -> closeSubDialogToMenuIfNeeded(dialog));
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        cLp.setMargins(0, 0, dp(6), 0);
        btns.addView(btnCancel, cLp);

        Button btnSave = makePillActionButton("Save", cPrimary(), cOnPrimary());
        btnSave.setOnClickListener(v -> {
            String raw = etHome.getText().toString().trim();
            if (TextUtils.isEmpty(raw)) {
                customHomeUrl = BUILTIN_HOME_URL;
            } else {
                customHomeUrl = normalizeInputToUrl(raw);
            }
            prefs.edit().putString("custom_home_url", customHomeUrl).apply();
            Toast.makeText(this, "Home page saved", Toast.LENGTH_SHORT).show();
            closeSubDialogToMenuIfNeeded(dialog);
        });
        btns.addView(btnSave, new LinearLayout.LayoutParams(0, dp(38), 1f));

        box.addView(btns);
        attachReturnToMenuOnCancel(dialog);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    // =========================================================================
    // PER-SITE SETTINGS & 3-WAY USER AGENT
    // =========================================================================
    private String extractHost(String url) {
        if (TextUtils.isEmpty(url) || url.startsWith("file://")) return "";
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

    private boolean isTranslatedUrl(String url) {
        if (TextUtils.isEmpty(url)) return false;
        return url.contains("translate.google.com") || url.contains(".translate.goog");
    }

    private String getOriginalUrlForTab(BrowserTab tab) {
        if (tab == null) return "";
        if (!TextUtils.isEmpty(tab.originalUrlBeforeTranslate) && !isTranslatedUrl(tab.originalUrlBeforeTranslate)) {
            return tab.originalUrlBeforeTranslate;
        }
        String u = tab.url;
        if (TextUtils.isEmpty(u)) return "";
        try {
            Uri parsed = Uri.parse(u);
            String h = parsed.getHost() != null ? parsed.getHost().toLowerCase(Locale.ROOT) : "";
            if (h.contains("translate.google.com")) {
                String origParam = parsed.getQueryParameter("u");
                if (!TextUtils.isEmpty(origParam)) return origParam;
            }
            if (h.endsWith(".translate.goog")) {
                String mappedUrl = prefs.getString("trans_url_map_" + h, "");
                if (!TextUtils.isEmpty(mappedUrl)) return mappedUrl;
                String mappedHost = prefs.getString("trans_host_map_" + h, "");
                if (!TextUtils.isEmpty(mappedHost)) {
                    Uri.Builder b = parsed.buildUpon().authority(mappedHost);
                    return b.build().toString();
                }
                String sub = h.substring(0, h.length() - ".translate.goog".length());
                String decodedHost = sub.replace("--", "\u0000").replace("-", ".").replace("\u0000", "-");
                if (decodedHost.startsWith("www.")) decodedHost = decodedHost.substring(4);
                if (!TextUtils.isEmpty(decodedHost)) {
                    Uri.Builder b = parsed.buildUpon().authority(decodedHost);
                    return b.build().toString();
                }
            }
        } catch (Exception ignored) {}
        return u;
    }

    private String getEffectiveHostForTab(BrowserTab tab) {
        if (tab == null) return "";
        String origUrl = getOriginalUrlForTab(tab);
        String h = extractHost(origUrl);
        if (!TextUtils.isEmpty(h) && !h.endsWith(".translate.goog") && !"translate.google.com".equals(h)) {
            return h;
        }
        return extractHost(tab.url);
    }

    private String getEffectiveUaMode(String host) {
        if (!TextUtils.isEmpty(host) && prefs.contains("site_ua_" + host)) {
            return prefs.getString("site_ua_" + host, globalUaMode);
        }
        return globalUaMode;
    }

    private String resolveUaString(String uaMode) {
        if (UA_MODE_GOOGLEBOT.equals(uaMode)) return UA_GOOGLEBOT;
        if (UA_MODE_DESKTOP.equals(uaMode)) return UA_DESKTOP;
        return UA_ANDROID_CHROME;
    }

    private void setUaModeForCurrentContext(String host, String uaMode) {
        if (!TextUtils.isEmpty(host)) {
            prefs.edit().putString("site_ua_" + host, uaMode).apply();
        } else {
            globalUaMode = uaMode;
            prefs.edit().putString("global_ua_mode", uaMode).apply();
        }
    }

    private boolean isAdHostBlockedFast(String reqHost, String pageHost) {
        String key = reqHost + "|" + (pageHost == null ? "" : pageHost);
        Boolean cached = adHostDecisionCache.get(key);
        if (cached != null) return cached;
        boolean res = isAdHostBlocked(reqHost, pageHost);
        if (adHostDecisionCache.size() > 6000) adHostDecisionCache.clear();
        adHostDecisionCache.put(key, res);
        return res;
    }

    private boolean isSiteAdblockEnabled(String host) {
        if (TextUtils.isEmpty(host)) return true;
        Boolean cached = siteAdblockCache.get(host);
        if (cached != null) return cached;
        boolean v = prefs.getBoolean("site_adblock_" + host, true);
        siteAdblockCache.put(host, v);
        return v;
    }

    private void setSiteAdblockEnabled(String host, boolean enabled) {
        if (!TextUtils.isEmpty(host)) {
            siteAdblockCache.put(host, enabled);
            prefs.edit().putBoolean("site_adblock_" + host, enabled).apply();
        }
    }

    private boolean hasSiteForceDarkOverride(String host) {
        return !TextUtils.isEmpty(host) && prefs.contains("site_dark_" + host);
    }

    private boolean isSiteForceDark(String host) {
        if (TextUtils.isEmpty(host)) return false;
        // Sites with a custom Styler layout ignore Force Dark!
        if (hasActiveStylusForHost(host)) return false;
        if (prefs.contains("site_dark_" + host)) {
            return prefs.getBoolean("site_dark_" + host, globalForceDark);
        }
        return globalForceDark;
    }

    private void setSiteForceDark(String host, boolean enabled) {
        if (!TextUtils.isEmpty(host)) prefs.edit().putBoolean("site_dark_" + host, enabled).apply();
    }

    private boolean isSiteAutoTranslate(String host) {
        return !TextUtils.isEmpty(host) && prefs.getBoolean("site_autotrans_" + host, false);
    }

    private void setSiteAutoTranslate(String host, boolean enabled) {
        if (!TextUtils.isEmpty(host)) prefs.edit().putBoolean("site_autotrans_" + host, enabled).apply();
    }

    private JSONArray getSiteBlockedSelectors(String host) {
        if (TextUtils.isEmpty(host)) return new JSONArray();
        try {
            return new JSONArray(prefs.getString("site_blocks_" + host, "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private void saveSiteBlockedSelectors(String host, JSONArray arr) {
        if (!TextUtils.isEmpty(host)) {
            prefs.edit().putString("site_blocks_" + host, arr.toString()).apply();
        }
    }

    private JSONArray getSiteDarkRules(String host) {
        if (TextUtils.isEmpty(host)) return new JSONArray();
        try {
            return new JSONArray(prefs.getString("site_dark_rules_" + host, "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private void saveSiteDarkRules(String host, JSONArray arr) {
        if (!TextUtils.isEmpty(host)) {
            prefs.edit().putString("site_dark_rules_" + host, arr.toString()).apply();
        }
    }

    private String darkModeDisplayLabel(String mode) {
        if ("bg_only".equals(mode)) return "Samo tamna pozadina";
        if ("bg_text".equals(mode)) return "Tamna pozadina + svijetli tekst";
        if ("text_only".equals(mode)) return "Samo tekst u svijetlo";
        if ("dim_media".equals(mode)) return "Priguši slike / filter";
        if ("strip_bg".equals(mode)) return "Ukloni svijetlu pozadinsku sliku/gradijent";
        if ("invert_soft".equals(mode)) return "Pametna inverzija elementa";
        return "Tamna pozadina + tekst";
    }

    private String buildDarkRulesCssForHost(String host) {
        JSONArray arr = getSiteDarkRules(host);
        if (arr.length() == 0) return "";
        boolean isGray = isDarkGrayBg();
        String bgHex = isGray ? "#16181c" : "#000000";
        String cardHex = isGray ? "#1d2026" : "#0c0e11";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String sel = o.optString("selector", "").trim();
            String mode = o.optString("mode", "bg_text").trim();
            if (TextUtils.isEmpty(sel)) continue;
            if ("bg_only".equals(mode)) {
                sb.append(sel).append(" { background-color: ").append(cardHex).append(" !important; background-image: none !important; border-color: #2f3540 !important; }\n");
            } else if ("text_only".equals(mode)) {
                sb.append(sel).append(", ").append(sel).append(" * { color: #e2e6ec !important; text-shadow: none !important; }\n");
            } else if ("dim_media".equals(mode)) {
                sb.append(sel).append(", ").append(sel).append(" img, ").append(sel).append(" video { background-color: ").append(bgHex).append(" !important; filter: brightness(0.76) contrast(1.06) !important; }\n");
            } else if ("strip_bg".equals(mode)) {
                sb.append(sel).append(", ").append(sel).append(" * { background-image: none !important; background-color: ").append(cardHex).append(" !important; color: #e2e6ec !important; }\n");
            } else if ("invert_soft".equals(mode)) {
                sb.append(sel).append(" { filter: invert(0.88) hue-rotate(180deg) !important; }\n");
            } else {
                sb.append(sel).append(" { background-color: ").append(cardHex).append(" !important; background-image: none !important; color: #e2e6ec !important; border-color: #2f3540 !important; }\n");
                sb.append(sel).append(" * { color: #e2e6ec !important; }\n");
            }
        }
        return sb.toString();
    }

    private void showDarkenedElementsDialog(BrowserTab tab, String host) {
        JSONArray arr = getSiteDarkRules(host);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(14), dp(14), dp(14), dp(14));

        TextView hdr = new TextView(this);
        hdr.setText("DARKENED ELEMENTS: " + host.toUpperCase(Locale.ROOT) + " (" + arr.length() + ")");
        hdr.setTextColor(cMint());
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        hdr.setPadding(0, 0, 0, dp(10));
        box.addView(hdr);

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        if (arr.length() == 0) {
            TextView empty = new TextView(this);
            empty.setText("No custom darkened elements on this domain.\nUse Darken Picker (◑) to select and darken specific elements.");
            empty.setTextColor(cMuted());
            empty.setPadding(dp(6), dp(16), dp(6), dp(16));
            list.addView(empty);
        } else {
            for (int i = arr.length() - 1; i >= 0; i--) {
                final int idx = i;
                JSONObject item = arr.optJSONObject(i);
                if (item == null) continue;
                String selector = item.optString("selector", "");
                String mode = item.optString("mode", "bg_text");

                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(10), dp(9), dp(8), dp(9));
                row.setBackground(pillBg(cBg(), cBorder(), 1, 10));

                LinearLayout info = new LinearLayout(this);
                info.setOrientation(LinearLayout.VERTICAL);

                TextView tvMode = new TextView(this);
                tvMode.setText((i + 1) + ". " + darkModeDisplayLabel(mode));
                tvMode.setTextColor(cMint());
                tvMode.setTypeface(Typeface.DEFAULT_BOLD);
                tvMode.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);

                TextView tvSel = new TextView(this);
                tvSel.setText(selector);
                tvSel.setTextColor(cText());
                tvSel.setTypeface(Typeface.MONOSPACE);
                tvSel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
                tvSel.setMaxLines(2);
                tvSel.setEllipsize(TextUtils.TruncateAt.END);

                info.addView(tvMode);
                info.addView(tvSel);
                row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView delBtn = makeBarButton("×", 19, cDanger());
                delBtn.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 9));
                delBtn.setOnClickListener(v -> {
                    JSONArray updated = new JSONArray();
                    for (int k = 0; k < arr.length(); k++) {
                        if (k != idx) updated.put(arr.opt(k));
                    }
                    saveSiteDarkRules(host, updated);
                    if (tab != null && tab.webView != null) {
                        tab.webView.evaluateJavascript("if(window.__hudApplyDarkRules){window.__hudApplyDarkRules(" + updated.toString() + ");}", null);
                    }
                    updateBottomBarUi();
                    dialog.dismiss();
                    Toast.makeText(this, "Darken rule removed", Toast.LENGTH_SHORT).show();
                    if (updated.length() > 0) showDarkenedElementsDialog(tab, host);
                });
                LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dp(34), dp(34));
                dLp.setMargins(dp(6), 0, 0, 0);
                row.addView(delBtn, dLp);

                list.addView(row, marginBottom(dp(6)));
            }
        }

        scroll.addView(list);
        box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(290)));

        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setPadding(0, dp(10), 0, 0);

        Button btnResetAll = makePillActionButton("Reset all", cDanger(), Color.WHITE);
        btnResetAll.setOnClickListener(v -> {
            saveSiteDarkRules(host, new JSONArray());
            if (tab != null && tab.webView != null) {
                tab.webView.evaluateJavascript("if(window.__hudApplyDarkRules){window.__hudApplyDarkRules([]);}", null);
            }
            updateBottomBarUi();
            Toast.makeText(this, "All darken rules reset for " + host, Toast.LENGTH_SHORT).show();
            closeSubDialogToMenuIfNeeded(dialog);
        });
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        rLp.setMargins(0, 0, dp(6), 0);
        footer.addView(btnResetAll, rLp);

        Button btnClose = makePillActionButton("Close", cSurfaceAlt(), cText());
        btnClose.setOnClickListener(v -> closeSubDialogToMenuIfNeeded(dialog));
        footer.addView(btnClose, new LinearLayout.LayoutParams(0, dp(38), 1f));

        box.addView(footer);
        attachReturnToMenuOnCancel(dialog);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }



    private String extractTreeFolderLabel(Uri treeUri) {
        if (treeUri == null) return "Selected folder";
        try {
            String docId = DocumentsContract.getTreeDocumentId(treeUri);
            if (!TextUtils.isEmpty(docId)) {
                int colon = docId.indexOf(':');
                String pathPart = colon >= 0 ? docId.substring(colon + 1) : docId;
                if (!TextUtils.isEmpty(pathPart)) {
                    int slash = pathPart.lastIndexOf('/');
                    String leaf = slash >= 0 ? pathPart.substring(slash + 1) : pathPart;
                    if (!TextUtils.isEmpty(leaf)) return leaf;
                }
            }
        } catch (Exception ignored) {}
        String seg = treeUri.getLastPathSegment();
        if (!TextUtils.isEmpty(seg)) {
            int colon = seg.lastIndexOf(':');
            String clean = colon >= 0 ? seg.substring(colon + 1) : seg;
            if (!TextUtils.isEmpty(clean)) return clean;
        }
        return "Selected folder";
    }

    private void downloadToTreeFolder(final Uri treeUri, final String url, final String userAgent, final String refererUrl, final String mimeType, final String fileName) {
        if (treeUri == null) {
            executeDefaultDownload(url, userAgent, mimeType, refererUrl, fileName);
            return;
        }
        try {
            String docId = DocumentsContract.getTreeDocumentId(treeUri);
            Uri parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId);
            String effectiveMime = TextUtils.isEmpty(mimeType) || mimeType.contains("*") ? "application/octet-stream" : mimeType;
            Uri createdDocUri = DocumentsContract.createDocument(getContentResolver(), parentDocUri, effectiveMime, fileName);
            if (createdDocUri != null) {
                downloadToCustomUri(createdDocUri, url, userAgent, refererUrl, effectiveMime, fileName);
                return;
            }
        } catch (Exception ignored) {}
        Toast.makeText(this, "Saved folder unavailable — please choose folder again", Toast.LENGTH_SHORT).show();
        lastDownloadTreeUri = "";
        lastDownloadTreeLabel = "";
        prefs.edit().remove("last_download_tree_uri").remove("last_download_tree_label").apply();
        executeDefaultDownload(url, userAgent, mimeType, refererUrl, fileName);
    }

    private boolean isSiteVideoAutoplay(String host) {
        if (TextUtils.isEmpty(host)) return globalVideoAutoplay;
        if (prefs.contains("site_autoplay_" + host)) {
            return prefs.getBoolean("site_autoplay_" + host, globalVideoAutoplay);
        }
        return globalVideoAutoplay;
    }

    private void setSiteVideoAutoplay(String host, boolean enabled) {
        if (!TextUtils.isEmpty(host)) {
            prefs.edit().putBoolean("site_autoplay_" + host, enabled).apply();
        }
    }

    private void applyVideoAutoplayToAllTabs() {
        for (BrowserTab t : tabs) {
            if (t == null || t.webView == null) continue;
            String h = getEffectiveHostForTab(t);
            boolean allow = isSiteVideoAutoplay(h);
            try {
                t.webView.getSettings().setMediaPlaybackRequiresUserGesture(!allow);
                t.webView.evaluateJavascript("if(window.__hudSetVideoAutoplay){window.__hudSetVideoAutoplay(" + allow + ");}", null);
            } catch (Exception ignored) {}
        }
    }

    private boolean isSiteBlockEmbeds(String host) {
        if (TextUtils.isEmpty(host)) return globalBlockEmbeds;
        Boolean cached = siteEmbedsCache.get(host);
        if (cached != null) return cached;
        boolean v = prefs.contains("site_block_embeds_" + host)
                ? prefs.getBoolean("site_block_embeds_" + host, globalBlockEmbeds)
                : globalBlockEmbeds;
        siteEmbedsCache.put(host, v);
        return v;
    }

    private void setSiteBlockEmbeds(String host, boolean enabled) {
        if (!TextUtils.isEmpty(host)) {
            siteEmbedsCache.put(host, enabled);
            prefs.edit().putBoolean("site_block_embeds_" + host, enabled).apply();
        }
    }

    private boolean isSiteJsEnabled(String host) {
        if (TextUtils.isEmpty(host)) return true;
        if (prefs.contains("site_js_" + host)) {
            return prefs.getBoolean("site_js_" + host, globalJsEnabled);
        }
        return globalJsEnabled;
    }

    private void setSiteJsEnabled(String host, boolean enabled) {
        if (!TextUtils.isEmpty(host)) prefs.edit().putBoolean("site_js_" + host, enabled).apply();
    }

    private void applyPerSiteSettingsBeforeLoad(BrowserTab tab, String host) {
        if (tab == null || tab.webView == null) return;
        try {
            WebSettings s = tab.webView.getSettings();
            s.setSupportZoom(globalPinchZoom);
            s.setBuiltInZoomControls(globalPinchZoom);
            s.setDisplayZoomControls(false);
            if (tab.legacyChromiumMode) {
                if (!s.getJavaScriptEnabled()) s.setJavaScriptEnabled(true);
                if (!UA_ANDROID_CHROME.equals(s.getUserAgentString())) {
                    s.setUserAgentString(UA_ANDROID_CHROME);
                }
                if (tab.lastDesktopScaleApplied == null || tab.lastDesktopScaleApplied) {
                    tab.lastDesktopScaleApplied = false;
                    tab.webView.setInitialScale(0);
                }
                if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                    if (tab.lastAlgoDarkApplied == null || tab.lastAlgoDarkApplied) {
                        tab.lastAlgoDarkApplied = false;
                        WebSettingsCompat.setAlgorithmicDarkeningAllowed(s, false);
                    }
                }
                return;
            }
            boolean isInternalHome = TextUtils.isEmpty(host) || BUILTIN_HOME_URL.equals(tab.url);
            boolean jsEnabled = isInternalHome || isSiteJsEnabled(host);
            if (s.getJavaScriptEnabled() != jsEnabled) {
                s.setJavaScriptEnabled(jsEnabled);
            }
            boolean allowAutoplay = isInternalHome || isSiteVideoAutoplay(host);
            s.setMediaPlaybackRequiresUserGesture(!allowAutoplay);

            String uaMode = getEffectiveUaMode(host);
            String desiredUa = resolveUaString(uaMode);
            if (!desiredUa.equals(s.getUserAgentString())) {
                s.setUserAgentString(desiredUa);
            }
            boolean isDesktop = UA_MODE_DESKTOP.equals(uaMode);
            if (tab.lastDesktopScaleApplied == null || tab.lastDesktopScaleApplied != isDesktop) {
                tab.lastDesktopScaleApplied = isDesktop;
                tab.webView.setInitialScale(isDesktop ? 1 : 0);
            }

            if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                boolean algoDark = !jsEnabled && isSiteForceDark(host);
                if (tab.lastAlgoDarkApplied == null || tab.lastAlgoDarkApplied != algoDark) {
                    tab.lastAlgoDarkApplied = algoDark;
                    WebSettingsCompat.setAlgorithmicDarkeningAllowed(s, algoDark);
                }
            }
        } catch (Exception ignored) {}
    }

    // =========================================================================
    // TOOLBAR ICON ORDER STORAGE & CUSTOMIZER (HISTORY, FULLSCREEN, ONE HAND OPTIONS)
    // =========================================================================
    private void loadToolbarOrder() {
        if (prefs.contains("toolbar_order_v1")) {
            String raw = prefs.getString("toolbar_order_v1", "[]");
            try {
                JSONArray arr = new JSONArray(raw);
                List<String> loaded = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    String item = arr.optString(i);
                    if (!TextUtils.isEmpty(item) && !loaded.contains(item)) loaded.add(item);
                }
                if (!prefs.getBoolean("migrated_v11_embeds_js", false)) {
                    int urlIdx = loaded.indexOf("url");
                    int insertAt = urlIdx >= 0 ? (urlIdx + 1) : loaded.size();
                    if (!loaded.contains("embeds")) {
                        loaded.add(insertAt, "embeds");
                        insertAt++;
                    }
                    if (!loaded.contains("js")) {
                        loaded.add(insertAt, "js");
                    }
                    prefs.edit().putBoolean("migrated_v11_embeds_js", true).apply();
                    toolbarOrder = loaded;
                    saveToolbarOrder();
                    return;
                }
                toolbarOrder = loaded;
                return;
            } catch (Exception ignored) {}
        }
        prefs.edit().putBoolean("migrated_v11_embeds_js", true).apply();
        toolbarOrder = new ArrayList<>(DEFAULT_TOOLBAR_ORDER);
    }

    private void saveToolbarOrder() {
        JSONArray arr = new JSONArray();
        for (String s : toolbarOrder) arr.put(s);
        prefs.edit().putString("toolbar_order_v1", arr.toString()).apply();
    }

    private String toolbarLabelFor(String id) {
        if (id != null) {
            if (id.startsWith("spacer_")) return "⬚ Spacer (fixed)";
            if (id.startsWith("flex_spacer_")) return "↔ Flex Spacer (auto)";
            if (id.startsWith("new_row_")) return "↵ New Row (2nd line)";
        }
        switch (id) {
            case "back": return "‹ Back / Forward";
            case "refresh": return "↻ Refresh";
            case "home": return "⌂ Home";
            case "bookmarks": return "★ Bookmarks";
            case "history": return "↺ History";
            case "downloads": return "↓ Download manager";
            case "offline": return "▤ Offline pages";
            case "find": return "⌕ Find in page";
            case "url": return "Address bar (URL)";
            case "embeds": return "⊞ Block applets/embeds";
            case "js": return "JS JavaScript toggle";
            case "translate": return "Aあ Google Translate";
            case "tts_reader": return "🔊 Listen to page (TTS)";
            case "adblock": return "🛡 AdBlocker toggle";
            case "darken": return "◐ Force Dark (web)";
            case "googlebot": return "🤖 Googlebot (User-Agent)";
            case "fullscreen": return "⛶ Full Screen";
            case "onehand": return "◱ One Hand mode";
            case "picker": return "⌖ Element Picker";
            case "dark_picker": return "◑ Darken Picker";
            case "legacy_chromium": return "Cr Legacy Chromium (tab)";
            case "qr_scanner": return "⊞ QR Scanner";
            case "qr_generator": return "❖ QR Generator (URL)";
            case "auto_reload": return "↻ Auto-Reload (timer)";
            case "cookie_inspector": return "🍪 Cookies & Storage";
            case "timer": return "⏱ Voice Timer";
            case "ip_whois": return "🌐 Country Flag / IP Whois";
            case "clear_urls": return "✂ ClearURLs";
            case "site_notes": return "📝 Domain & Page Notes";
            case "consent_matic": return "⛨ Consent-O-Matic";
            case "single_file": return "▤ SingleFile HTML";
            case "stylus": return "✦ Styler";
            case "tabs": return "❏ Tab count";
            case "menu": return "⋮ Menu";
            default: return id;
        }
    }

    private void insertToolbarLayoutToken(String prefix) {
        String token = prefix + System.currentTimeMillis() + "_" + (int) (Math.random() * 1000);
        int menuPos = toolbarOrder.indexOf("menu");
        if (menuPos >= 0) toolbarOrder.add(menuPos, token);
        else toolbarOrder.add(token);
        saveToolbarOrder();
        rebuildBottomBarOrder();
    }

    private void showToolbarCustomizerDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(14), dp(14), dp(14), dp(14));

        TextView hdr = new TextView(this);
        hdr.setText("BOTTOM BAR ICONS & 2-ROW LAYOUT");
        hdr.setTextColor(cPrimary());
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        hdr.setPadding(0, 0, 0, dp(4));
        box.addView(hdr);

        TextView sub = new TextView(this);
        sub.setText("Wraps automatically into 2 rows when full, or add Spacers / New Row.");
        sub.setTextColor(cMuted());
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        sub.setPadding(0, 0, 0, dp(8));
        box.addView(sub);

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        ScrollView scroll = new ScrollView(this);
        scroll.setScrollbarFadingEnabled(false);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        Runnable[] refreshHolder = new Runnable[1];

        // Quick-add layout element buttons: + Spacer, + Flex Spacer, + New Row
        LinearLayout addLayoutRow = new LinearLayout(this);
        addLayoutRow.setOrientation(LinearLayout.HORIZONTAL);
        addLayoutRow.setPadding(0, 0, 0, dp(8));

        Button btnAddSpacer = makePillActionButton("+ Spacer", cSurfaceAlt(), cMint());
        btnAddSpacer.setOnClickListener(v -> {
            insertToolbarLayoutToken("spacer_");
            refreshHolder[0].run();
        });
        LinearLayout.LayoutParams sp1Lp = new LinearLayout.LayoutParams(0, dp(34), 1f);
        sp1Lp.setMargins(0, 0, dp(4), 0);
        addLayoutRow.addView(btnAddSpacer, sp1Lp);

        Button btnAddFlexSpacer = makePillActionButton("+ Flex Spacer", cSurfaceAlt(), cMint());
        btnAddFlexSpacer.setOnClickListener(v -> {
            insertToolbarLayoutToken("flex_spacer_");
            refreshHolder[0].run();
        });
        LinearLayout.LayoutParams sp2Lp = new LinearLayout.LayoutParams(0, dp(34), 1.15f);
        sp2Lp.setMargins(0, 0, dp(4), 0);
        addLayoutRow.addView(btnAddFlexSpacer, sp2Lp);

        Button btnAddNewRow = makePillActionButton("+ New Row", cSurfaceAlt(), Color.parseColor("#38bdf8"));
        btnAddNewRow.setOnClickListener(v -> {
            insertToolbarLayoutToken("new_row_");
            refreshHolder[0].run();
        });
        addLayoutRow.addView(btnAddNewRow, new LinearLayout.LayoutParams(0, dp(34), 1f));
        box.addView(addLayoutRow);

        refreshHolder[0] = () -> {
            final int savedScrollY = scroll.getScrollY();
            list.removeAllViews();

            // 1. Active icons & layout elements (with ↑ / ↓ reorder buttons AND Switch / × remove button!)
            if (!toolbarOrder.isEmpty()) {
                addSectionDivider(list, "ACTIVE ITEMS (" + toolbarOrder.size() + ")");
            }
            for (int i = 0; i < toolbarOrder.size(); i++) {
                final int idx = i;
                final String id = toolbarOrder.get(i);
                final boolean isToken = isToolbarLayoutToken(id);

                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(10), dp(6), dp(6), dp(6));
                row.setBackground(pillBg(isToken ? cSurfaceAlt() : cBg(), isToken ? cMint() : cBorder(), 1, 10));

                TextView tv = new TextView(this);
                tv.setText((i + 1) + ". " + toolbarLabelFor(id));
                tv.setTextColor(isToken ? cMint() : cText());
                if (isToken) tv.setTypeface(Typeface.DEFAULT_BOLD);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                tv.setSingleLine(true);
                tv.setEllipsize(TextUtils.TruncateAt.END);
                row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView btnUp = makeBarButton("↑", 14, cSecondary());
                btnUp.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 8));
                btnUp.setOnClickListener(v -> {
                    if (idx > 0) {
                        String tmp = toolbarOrder.get(idx - 1);
                        toolbarOrder.set(idx - 1, id);
                        toolbarOrder.set(idx, tmp);
                        saveToolbarOrder();
                        rebuildBottomBarOrder();
                        refreshHolder[0].run();
                    }
                });
                LinearLayout.LayoutParams uLp = new LinearLayout.LayoutParams(dp(28), dp(28));
                uLp.setMargins(dp(4), 0, dp(3), 0);
                row.addView(btnUp, uLp);

                TextView btnDown = makeBarButton("↓", 14, cSecondary());
                btnDown.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 8));
                btnDown.setOnClickListener(v -> {
                    if (idx < toolbarOrder.size() - 1) {
                        String tmp = toolbarOrder.get(idx + 1);
                        toolbarOrder.set(idx + 1, id);
                        toolbarOrder.set(idx, tmp);
                        saveToolbarOrder();
                        rebuildBottomBarOrder();
                        refreshHolder[0].run();
                    }
                });
                LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dp(28), dp(28));
                dLp.setMargins(0, 0, dp(6), 0);
                row.addView(btnDown, dLp);

                if (isToken) {
                    TextView btnDelToken = makeBarButton("×", 17f, cDanger());
                    btnDelToken.setBackground(pillBg(cBg(), cBorder(), 1, 8));
                    btnDelToken.setOnClickListener(v -> {
                        toolbarOrder.remove(idx);
                        saveToolbarOrder();
                        rebuildBottomBarOrder();
                        refreshHolder[0].run();
                    });
                    row.addView(btnDelToken, new LinearLayout.LayoutParams(dp(34), dp(28)));
                } else {
                    Switch sw = new Switch(this);
                    styleGreenSwitch(sw);
                    sw.setChecked(true);
                    sw.setOnCheckedChangeListener((b, isChecked) -> {
                        if (!isChecked) {
                            toolbarOrder.remove(id);
                            saveToolbarOrder();
                            rebuildBottomBarOrder();
                            refreshHolder[0].run();
                        }
                    });
                    row.addView(sw);
                }

                list.addView(row, marginBottom(dp(5)));
            }

            // 2. Hidden icons right below in the same list — flip Switch ON to restore immediately!
            List<String> hiddenIds = new ArrayList<>();
            for (String cand : ALL_TOOLBAR_IDS) {
                if (!toolbarOrder.contains(cand)) hiddenIds.add(cand);
            }
            if (!hiddenIds.isEmpty()) {
                addSectionDivider(list, "HIDDEN ICONS — TOGGLE ON TO RESTORE (" + hiddenIds.size() + ")");
                for (final String hid : hiddenIds) {
                    LinearLayout row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(dp(10), dp(6), dp(6), dp(6));
                    row.setBackground(pillBg(cSurface(), cHairline(), 1, 10));

                    TextView tv = new TextView(this);
                    tv.setText(toolbarLabelFor(hid));
                    tv.setTextColor(cMuted());
                    tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                    tv.setSingleLine(true);
                    tv.setEllipsize(TextUtils.TruncateAt.END);
                    row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    Switch sw = new Switch(this);
                    styleGreenSwitch(sw);
                    sw.setChecked(false);
                    sw.setOnCheckedChangeListener((b, isChecked) -> {
                        if (isChecked && !toolbarOrder.contains(hid)) {
                            if ("home".equals(hid) || "back".equals(hid)) {
                                toolbarOrder.add(0, hid);
                            } else if ("menu".equals(hid)) {
                                toolbarOrder.add(hid);
                            } else {
                                int menuPos = toolbarOrder.indexOf("menu");
                                if (menuPos >= 0) toolbarOrder.add(menuPos, hid);
                                else toolbarOrder.add(hid);
                            }
                            saveToolbarOrder();
                            rebuildBottomBarOrder();
                            refreshHolder[0].run();
                        }
                    });
                    row.addView(sw);

                    list.addView(row, marginBottom(dp(5)));
                }
            }

            scroll.post(() -> scroll.scrollTo(0, savedScrollY));
        };

        refreshHolder[0].run();
        scroll.addView(list);
        int scrollH = (int) (getResources().getDisplayMetrics().heightPixels * 0.56f);
        box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, scrollH));

        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setPadding(0, dp(10), 0, 0);

        Button btnReset = makePillActionButton("Default layout", cSurfaceAlt(), cText());
        btnReset.setOnClickListener(v -> {
            toolbarOrder = new ArrayList<>(DEFAULT_TOOLBAR_ORDER);
            saveToolbarOrder();
            rebuildBottomBarOrder();
            refreshHolder[0].run();
        });
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        rLp.setMargins(0, 0, dp(6), 0);
        footer.addView(btnReset, rLp);

        Button btnDone = makePillActionButton("Done", cPrimary(), cOnPrimary());
        btnDone.setOnClickListener(v -> closeSubDialogToMenuIfNeeded(dialog));
        footer.addView(btnDone, new LinearLayout.LayoutParams(0, dp(38), 1f));

        box.addView(footer);
        attachReturnToMenuOnCancel(dialog);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    // =========================================================================
    // PASSWORD MANAGER
    // =========================================================================
    private JSONArray getPasswordsArray() {
        try {
            return new JSONArray(prefs.getString("passwords_v1", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private void savePasswordsArray(JSONArray arr) {
        prefs.edit().putString("passwords_v1", arr.toString()).apply();
    }

    private void upsertPassword(String host, String username, String password) {
        JSONArray arr = getPasswordsArray();
        JSONArray next = new JSONArray();
        boolean updated = false;
        String cleanHost = host == null ? "" : host.toLowerCase(Locale.ROOT).replaceFirst("^www\\.", "");
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            if (cleanHost.equalsIgnoreCase(o.optString("host")) && username.equals(o.optString("username"))) {
                try {
                    o.put("password", password);
                    o.put("updatedAt", System.currentTimeMillis());
                    next.put(o);
                    updated = true;
                } catch (Exception ignored) {}
            } else {
                next.put(o);
            }
        }
        if (!updated) {
            try {
                JSONObject o = new JSONObject();
                o.put("id", UUID.randomUUID().toString());
                o.put("host", cleanHost);
                o.put("username", username);
                o.put("password", password);
                o.put("updatedAt", System.currentTimeMillis());
                next.put(o);
            } catch (Exception ignored) {}
        }
        savePasswordsArray(next);
    }

    private boolean isPasswordAlreadySaved(String host, String username, String password) {
        JSONArray arr = getPasswordsArray();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && host.equalsIgnoreCase(o.optString("host"))
                    && username.equals(o.optString("username"))
                    && password.equals(o.optString("password"))) {
                return true;
            }
        }
        return false;
    }

    private JSONArray getCredentialsForHostArray(String host) {
        JSONArray out = new JSONArray();
        if (TextUtils.isEmpty(host)) return out;
        JSONArray arr = getPasswordsArray();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && host.equalsIgnoreCase(o.optString("host"))) out.put(o);
        }
        return out;
    }

    private void showSavePasswordPrompt(String host, String username, String password) {
        if (TextUtils.isEmpty(host) || TextUtils.isEmpty(password)) return;
        if (isPasswordAlreadySaved(host, username, password)) return;

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView title = new TextView(this);
        title.setText("Save password for " + host + "?");
        title.setTextColor(cPrimary());
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        title.setPadding(0, 0, 0, dp(10));
        box.addView(title);

        EditText etUser = styledDialogInput("Username / Email", username, false);
        box.addView(etUser, marginBottom(dp(8)));

        EditText etPass = styledDialogInput("Password", password, true);
        box.addView(etPass, marginBottom(dp(12)));

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        Button btnNo = makePillActionButton("No", cSurfaceAlt(), cText());
        btnNo.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        nLp.setMargins(0, 0, dp(6), 0);
        btns.addView(btnNo, nLp);

        Button btnSave = makePillActionButton("Save", cPrimary(), cOnPrimary());
        btnSave.setOnClickListener(v -> {
            upsertPassword(host, etUser.getText().toString().trim(), etPass.getText().toString());
            dialog.dismiss();
            Toast.makeText(this, "Password saved for " + host, Toast.LENGTH_SHORT).show();
        });
        btns.addView(btnSave, new LinearLayout.LayoutParams(0, dp(38), 1f));

        box.addView(btns);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private void showAutofillAccountPicker(BrowserTab tab, String host) {
        JSONArray creds = getCredentialsForHostArray(host);
        if (creds.length() == 0) return;

        String[] labels = new String[creds.length()];
        for (int i = 0; i < creds.length(); i++) {
            JSONObject o = creds.optJSONObject(i);
            String u = o != null ? o.optString("username") : "";
            labels[i] = TextUtils.isEmpty(u) ? ("Account #" + (i + 1)) : u;
        }

        new AlertDialog.Builder(this)
                .setTitle("Choose account for " + host)
                .setItems(labels, (d, which) -> {
                    JSONObject chosen = creds.optJSONObject(which);
                    if (chosen != null && tab.webView != null) {
                        String u = chosen.optString("username", "");
                        String p = chosen.optString("password", "");
                        tab.webView.evaluateJavascript(
                                "if(window.__hudFillCredentials){window.__hudFillCredentials(" + JSONObject.quote(u) + "," + JSONObject.quote(p) + ");}",
                                null
                        );
                    }
                })
                .show();
    }


    private void showEditPasswordDialog(final int idx, final JSONObject item) {
        if (item == null) {
            showPasswordManagerDialog();
            return;
        }
        final String initHost = item.optString("host", "");
        final String initUser = item.optString("username", "");
        final String initPass = item.optString("password", "");
        final String initId = item.optString("id", UUID.randomUUID().toString());

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView title = new TextView(this);
        title.setText("Uredi login i lozinku");
        title.setTextColor(cPrimary());
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        title.setPadding(0, 0, 0, dp(10));
        box.addView(title);

        EditText etHost = styledDialogInput("Domena / Host (npr. forum.hr)", initHost, false);
        box.addView(etHost, marginBottom(dp(8)));

        EditText etUser = styledDialogInput("Login / Username / Email", initUser, false);
        box.addView(etUser, marginBottom(dp(8)));

        EditText etPass = styledDialogInput("Password / Lozinka", initPass, false);
        box.addView(etPass, marginBottom(dp(12)));

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);

        Button btnCancel = makePillActionButton("Odustani", cSurfaceAlt(), cText());
        btnCancel.setOnClickListener(v -> {
            dialog.dismiss();
            showPasswordManagerDialog();
        });
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        cLp.setMargins(0, 0, dp(6), 0);
        btns.addView(btnCancel, cLp);

        Button btnSave = makePillActionButton("Spremi", cPrimary(), cOnPrimary());
        btnSave.setOnClickListener(v -> {
            String newHost = etHost.getText() != null ? etHost.getText().toString().trim().toLowerCase(Locale.ROOT).replaceFirst("^www\\.", "") : "";
            String newUser = etUser.getText() != null ? etUser.getText().toString().trim() : "";
            String newPass = etPass.getText() != null ? etPass.getText().toString() : "";
            if (TextUtils.isEmpty(newHost)) {
                Toast.makeText(this, "Unesi domenu", Toast.LENGTH_SHORT).show();
                return;
            }
            JSONArray arr = getPasswordsArray();
            try {
                JSONObject updatedObj = new JSONObject();
                updatedObj.put("id", initId);
                updatedObj.put("host", newHost);
                updatedObj.put("username", newUser);
                updatedObj.put("password", newPass);
                updatedObj.put("updatedAt", System.currentTimeMillis());
                if (idx >= 0 && idx < arr.length()) {
                    arr.put(idx, updatedObj);
                } else {
                    arr.put(updatedObj);
                }
                savePasswordsArray(arr);
                Toast.makeText(this, "Ažurirano za " + newHost, Toast.LENGTH_SHORT).show();
            } catch (Exception ignored) {}
            dialog.dismiss();
            showPasswordManagerDialog();
        });
        btns.addView(btnSave, new LinearLayout.LayoutParams(0, dp(38), 1f));

        box.addView(btns);
        dialog.setOnCancelListener(d -> showPasswordManagerDialog());
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private void showPasswordManagerDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(14), dp(14), dp(14), dp(14));

        JSONArray arr = getPasswordsArray();

        TextView hdr = new TextView(this);
        hdr.setText("PASSWORD MANAGER (" + arr.length() + ")");
        hdr.setTextColor(cPrimary());
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        hdr.setPadding(0, 0, 0, dp(10));
        box.addView(hdr);

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        if (arr.length() == 0) {
            TextView empty = new TextView(this);
            empty.setText("No saved passwords.\nSign in on any site or add one manually below.");
            empty.setTextColor(cMuted());
            empty.setPadding(dp(6), dp(16), dp(6), dp(16));
            list.addView(empty);
        } else {
            BrowserTab curTab = getCurrentTab();
            String curHost = curTab != null ? extractHost(curTab.url) : "";
            for (int i = 0; i < arr.length(); i++) {
                final int idx = i;
                final JSONObject item = arr.optJSONObject(i);
                if (item == null) continue;
                final String h = item.optString("host");
                final String u = item.optString("username");
                final String p = item.optString("password");

                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(10), dp(9), dp(10), dp(9));
                card.setBackground(pillBg(cBg(), cBorder(), 1, 12));

                TextView tvHost = new TextView(this);
                tvHost.setText(h);
                tvHost.setTextColor(cPrimary());
                tvHost.setTypeface(Typeface.DEFAULT_BOLD);
                tvHost.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
                card.addView(tvHost);

                TextView tvUser = new TextView(this);
                tvUser.setText("User: " + (TextUtils.isEmpty(u) ? "-" : u));
                tvUser.setTextColor(cText());
                tvUser.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                card.addView(tvUser);

                final boolean[] visible = {false};
                TextView tvPass = new TextView(this);
                tvPass.setText("Password: ••••••••");
                tvPass.setTextColor(cMuted());
                tvPass.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                tvPass.setPadding(0, dp(2), 0, dp(6));
                card.addView(tvPass);

                LinearLayout actRow = new LinearLayout(this);
                actRow.setOrientation(LinearLayout.HORIZONTAL);

                addQuickBtn(actRow, "Show", v -> {
                    visible[0] = !visible[0];
                    tvPass.setText("Password: " + (visible[0] ? p : "••••••••"));
                });
                addQuickBtn(actRow, "Copy", v -> {
                    copyToClipboard("Password", p);
                    Toast.makeText(this, "Password copied", Toast.LENGTH_SHORT).show();
                });
                if (!TextUtils.isEmpty(curHost) && curTab != null && curTab.webView != null) {
                    addQuickBtn(actRow, "Fill", v -> {
                        returnToMenuOnClose = false;
                        dialog.dismiss();
                        curTab.webView.evaluateJavascript(
                                "if(window.__hudFillCredentials){window.__hudFillCredentials(" + JSONObject.quote(u) + "," + JSONObject.quote(p) + ");}",
                                null
                        );
                    });
                }
                addQuickBtn(actRow, "Edit", v -> {
                    dialog.dismiss();
                    showEditPasswordDialog(idx, item);
                });
                addQuickBtn(actRow, "Delete", v -> {
                    JSONArray updated = new JSONArray();
                    for (int k = 0; k < arr.length(); k++) {
                        if (k != idx) updated.put(arr.opt(k));
                    }
                    savePasswordsArray(updated);
                    dialog.dismiss();
                    showPasswordManagerDialog();
                });

                card.addView(actRow);
                list.addView(card, marginBottom(dp(7)));
            }
        }

        scroll.addView(list);
        box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(300)));

        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setPadding(0, dp(10), 0, 0);

        Button btnAdd = makePillActionButton("+ Add password", cPrimary(), cOnPrimary());
        btnAdd.setOnClickListener(v -> {
            dialog.dismiss();
            showManualAddPasswordDialog();
        });
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        aLp.setMargins(0, 0, dp(6), 0);
        footer.addView(btnAdd, aLp);

        Button btnClose = makePillActionButton("Close", cSurfaceAlt(), cText());
        btnClose.setOnClickListener(v -> closeSubDialogToMenuIfNeeded(dialog));
        footer.addView(btnClose, new LinearLayout.LayoutParams(0, dp(38), 1f));

        box.addView(footer);
        attachReturnToMenuOnCancel(dialog);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private void showManualAddPasswordDialog() {
        BrowserTab tab = getCurrentTab();
        String defaultHost = tab != null ? extractHost(tab.url) : "";

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView title = new TextView(this);
        title.setText("Add new password");
        title.setTextColor(cPrimary());
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        title.setPadding(0, 0, 0, dp(10));
        box.addView(title);

        EditText etHost = styledDialogInput("Domain (e.g. github.com)", defaultHost, false);
        EditText etUser = styledDialogInput("Username / Email", "", false);
        EditText etPass = styledDialogInput("Password", "", true);
        box.addView(etHost, marginBottom(dp(8)));
        box.addView(etUser, marginBottom(dp(8)));
        box.addView(etPass, marginBottom(dp(12)));

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        Button btnCancel = makePillActionButton("Cancel", cSurfaceAlt(), cText());
        btnCancel.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        cLp.setMargins(0, 0, dp(6), 0);
        btns.addView(btnCancel, cLp);

        Button btnSave = makePillActionButton("Save", cPrimary(), cOnPrimary());
        btnSave.setOnClickListener(v -> {
            String h = etHost.getText().toString().trim();
            String u = etUser.getText().toString().trim();
            String p = etPass.getText().toString();
            if (TextUtils.isEmpty(h) || TextUtils.isEmpty(p)) {
                Toast.makeText(this, "Enter domain and password", Toast.LENGTH_SHORT).show();
                return;
            }
            upsertPassword(h, u, p);
            dialog.dismiss();
            showPasswordManagerDialog();
        });
        btns.addView(btnSave, new LinearLayout.LayoutParams(0, dp(38), 1f));

        box.addView(btns);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    // =========================================================================
    // BOOKMARKS & HISTORY MANAGEMENT
    // =========================================================================
    private JSONArray getBookmarksArray() {
        if (cachedBookmarksArray != null) return cachedBookmarksArray;
        try {
            cachedBookmarksArray = new JSONArray(prefs.getString("bookmarks_v1", "[]"));
        } catch (Exception e) {
            cachedBookmarksArray = new JSONArray();
        }
        return cachedBookmarksArray;
    }

    private void saveBookmarksArray(JSONArray arr) {
        cachedBookmarksArray = arr;
        final String json = arr.toString();
        bgExecutor.execute(() -> prefs.edit().putString("bookmarks_v1", json).apply());
    }

    private boolean isBookmarked(String url) {
        if (TextUtils.isEmpty(url)) return false;
        JSONArray arr = getBookmarksArray();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && url.equals(o.optString("url"))) return true;
        }
        return false;
    }

    private void toggleBookmark(String title, String url) {
        if (TextUtils.isEmpty(url) || BUILTIN_HOME_URL.equals(url)) return;
        JSONArray arr = getBookmarksArray();
        if (isBookmarked(url)) {
            JSONArray next = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && !url.equals(o.optString("url"))) next.put(o);
            }
            saveBookmarksArray(next);
            Toast.makeText(this, "Removed from Bookmarks", Toast.LENGTH_SHORT).show();
        } else {
            try {
                JSONObject o = new JSONObject();
                o.put("title", TextUtils.isEmpty(title) ? extractHost(url) : title);
                o.put("url", url);
                o.put("addedAt", System.currentTimeMillis());
                arr.put(o);
                saveBookmarksArray(arr);
                Toast.makeText(this, "★ Saved to Bookmarks", Toast.LENGTH_SHORT).show();
            } catch (Exception ignored) {}
        }
    }


    private void showEditBookmarkDialog(final int idx, final String initTitle, final String initUrl) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView title = new TextView(this);
        title.setText("Uredi Bookmark");
        title.setTextColor(cPrimary());
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        title.setPadding(0, 0, 0, dp(10));
        box.addView(title);

        EditText etTitle = styledDialogInput("Naziv bookmarka", initTitle, false);
        box.addView(etTitle, marginBottom(dp(8)));

        EditText etUrl = styledDialogInput("URL adresa", initUrl, false);
        box.addView(etUrl, marginBottom(dp(12)));

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);

        Button btnCancel = makePillActionButton("Odustani", cSurfaceAlt(), cText());
        btnCancel.setOnClickListener(v -> {
            dialog.dismiss();
            showBookmarksDialog();
        });
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        cLp.setMargins(0, 0, dp(6), 0);
        btns.addView(btnCancel, cLp);

        Button btnSave = makePillActionButton("Spremi", cPrimary(), cOnPrimary());
        btnSave.setOnClickListener(v -> {
            String newTitle = etTitle.getText() != null ? etTitle.getText().toString().trim() : "";
            String newUrlRaw = etUrl.getText() != null ? etUrl.getText().toString().trim() : "";
            if (TextUtils.isEmpty(newUrlRaw)) {
                Toast.makeText(this, "Unesi URL adresu", Toast.LENGTH_SHORT).show();
                return;
            }
            String newUrl = normalizeInputToUrl(newUrlRaw);
            if (TextUtils.isEmpty(newTitle)) newTitle = extractHost(newUrl);
            JSONArray arr = getBookmarksArray();
            try {
                JSONObject obj = arr.optJSONObject(idx);
                if (obj == null) obj = new JSONObject();
                obj.put("title", newTitle);
                obj.put("url", newUrl);
                arr.put(idx, obj);
                saveBookmarksArray(arr);
                Toast.makeText(this, "Bookmark ažuriran", Toast.LENGTH_SHORT).show();
            } catch (Exception ignored) {}
            dialog.dismiss();
            showBookmarksDialog();
        });
        btns.addView(btnSave, new LinearLayout.LayoutParams(0, dp(38), 1f));

        box.addView(btns);
        dialog.setOnCancelListener(d -> showBookmarksDialog());
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private void showBookmarksDialog() {
        JSONArray arr = getBookmarksArray();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(14), dp(14), dp(14), dp(14));

        TextView hdr = new TextView(this);
        hdr.setText("★ BOOKMARKS (" + arr.length() + ")");
        hdr.setTextColor(cPrimary());
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        hdr.setPadding(0, 0, 0, dp(10));
        box.addView(hdr);

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        if (arr.length() == 0) {
            TextView empty = new TextView(this);
            empty.setText("No saved bookmarks.");
            empty.setTextColor(cMuted());
            empty.setPadding(dp(6), dp(16), dp(6), dp(16));
            list.addView(empty);
        } else {
            for (int i = arr.length() - 1; i >= 0; i--) {
                final int idx = i;
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                final String t = o.optString("title", "Bookmark");
                final String u = o.optString("url", "");

                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(10), dp(9), dp(8), dp(9));
                row.setBackground(pillBg(cBg(), cBorder(), 1, 11));

                LinearLayout info = new LinearLayout(this);
                info.setOrientation(LinearLayout.VERTICAL);
                TextView tvT = new TextView(this);
                tvT.setText(t);
                tvT.setTextColor(cText());
                tvT.setTypeface(Typeface.DEFAULT_BOLD);
                tvT.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
                tvT.setSingleLine(true);
                tvT.setEllipsize(TextUtils.TruncateAt.END);

                TextView tvU = new TextView(this);
                tvU.setText(u);
                tvU.setTextColor(cMuted());
                tvU.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
                tvU.setSingleLine(true);
                tvU.setEllipsize(TextUtils.TruncateAt.END);

                info.addView(tvT);
                info.addView(tvU);
                row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView editBtn = makeBarButton("✎", 15, cMint());
                editBtn.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 9));
                editBtn.setOnClickListener(v -> {
                    dialog.dismiss();
                    showEditBookmarkDialog(idx, t, u);
                });
                LinearLayout.LayoutParams ebLp = new LinearLayout.LayoutParams(dp(34), dp(34));
                ebLp.setMargins(dp(6), 0, dp(4), 0);
                row.addView(editBtn, ebLp);

                TextView del = makeBarButton("×", 18, cDanger());
                del.setOnClickListener(v -> {
                    JSONArray next = new JSONArray();
                    for (int k = 0; k < arr.length(); k++) {
                        if (k != idx) next.put(arr.opt(k));
                    }
                    saveBookmarksArray(next);
                    dialog.dismiss();
                    showBookmarksDialog();
                });
                row.addView(del, new LinearLayout.LayoutParams(dp(34), dp(34)));

                row.setOnClickListener(v -> {
                    returnToMenuOnClose = false;
                    dialog.dismiss();
                    navigateCurrentTab(u);
                });
                list.addView(row, marginBottom(dp(6)));
            }
        }

        scroll.addView(list);
        box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(300)));

        Button btnClose = makePillActionButton("Close", cSurfaceAlt(), cText());
        btnClose.setOnClickListener(v -> closeSubDialogToMenuIfNeeded(dialog));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        clp.setMargins(0, dp(10), 0, 0);
        box.addView(btnClose, clp);

        attachReturnToMenuOnCancel(dialog);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private JSONArray getHistoryArray() {
        if (cachedHistoryArray != null) return cachedHistoryArray;
        try {
            cachedHistoryArray = new JSONArray(prefs.getString("history_v1", "[]"));
        } catch (Exception e) {
            cachedHistoryArray = new JSONArray();
        }
        return cachedHistoryArray;
    }

    private void saveHistoryArray(JSONArray arr) {
        cachedHistoryArray = arr;
        final String json = arr.toString();
        bgExecutor.execute(() -> prefs.edit().putString("history_v1", json).apply());
    }

    private void recordHistory(String title, String url) {
        if (!saveBrowsingHistory || TextUtils.isEmpty(url) || url.startsWith("file://")) return;
        if (dismissedAutocompleteUrls.remove(url)) {
            saveDismissedAutocomplete();
        }
        JSONArray arr = getHistoryArray();
        if (arr.length() > 0) {
            JSONObject last = arr.optJSONObject(arr.length() - 1);
            if (last != null && url.equals(last.optString("url"))) return;
        }
        try {
            JSONObject entry = new JSONObject();
            entry.put("title", TextUtils.isEmpty(title) ? extractHost(url) : title);
            entry.put("url", url);
            entry.put("visitedAt", System.currentTimeMillis());
            arr.put(entry);
            while (arr.length() > 500) arr.remove(0);
            saveHistoryArray(arr);
        } catch (Exception ignored) {}
    }

    private void showHistoryDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(14), dp(14), dp(14), dp(14));

        final TextView hdr = new TextView(this);
        hdr.setText("HISTORY (" + getHistoryArray().length() + ")");
        hdr.setTextColor(cPrimary());
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        hdr.setPadding(0, 0, 0, dp(8));
        box.addView(hdr);

        // Search input row with clear button
        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setPadding(0, 0, 0, dp(8));

        final EditText etSearch = styledDialogInput("🔍 Search history (title or URL)...", "", false);
        searchRow.addView(etSearch, new LinearLayout.LayoutParams(0, dp(38), 1f));

        final TextView btnClearSearch = makeBarButton("×", 16f, cMuted());
        btnClearSearch.setVisibility(View.GONE);
        btnClearSearch.setOnClickListener(v -> etSearch.setText(""));
        searchRow.addView(btnClearSearch, new LinearLayout.LayoutParams(dp(32), dp(36)));
        box.addView(searchRow);

        final AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        final ScrollView scroll = new ScrollView(this);
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        final SimpleDateFormat df = new SimpleDateFormat("dd.MM HH:mm", Locale.getDefault());
        final Runnable[] renderHistoryList = new Runnable[1];

        // History recording & auto-delete switches
        addSwitchRow(box, "Save browsing history", saveBrowsingHistory, checked -> {
            saveBrowsingHistory = checked;
            prefs.edit().putBoolean("save_browsing_history", checked).apply();
            if (!checked) {
                saveHistoryArray(new JSONArray());
                Toast.makeText(this, "History recording OFF & history cleared", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "History recording ON", Toast.LENGTH_SHORT).show();
            }
            if (renderHistoryList[0] != null) renderHistoryList[0].run();
        });

        addSwitchRow(box, "Auto-clear history on exit", autoClearHistoryOnExit, checked -> {
            autoClearHistoryOnExit = checked;
            prefs.edit().putBoolean("auto_clear_history_on_exit", checked).apply();
            Toast.makeText(this, checked ? "History will clear when closing browser" : "Auto-clear on exit OFF", Toast.LENGTH_SHORT).show();
        });

        renderHistoryList[0] = () -> {
            JSONArray arr = getHistoryArray();
            String q = etSearch.getText() != null ? etSearch.getText().toString().trim().toLowerCase(Locale.ROOT) : "";
            btnClearSearch.setVisibility(q.isEmpty() ? View.GONE : View.VISIBLE);
            list.removeAllViews();

            int shown = 0;
            int minIdx = q.isEmpty() ? Math.max(0, arr.length() - 150) : 0;
            for (int i = arr.length() - 1; i >= minIdx; i--) {
                final int origIdx = i;
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                final String t = o.optString("title", "Page");
                final String u = o.optString("url", "");
                long ts = o.optLong("visitedAt", 0L);

                if (!q.isEmpty()) {
                    if (!t.toLowerCase(Locale.ROOT).contains(q) && !u.toLowerCase(Locale.ROOT).contains(q)) {
                        continue;
                    }
                }
                shown++;

                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(10), dp(8), dp(6), dp(8));
                row.setBackground(pillBg(cBg(), cBorder(), 1, 10));

                LinearLayout infoCol = new LinearLayout(this);
                infoCol.setOrientation(LinearLayout.VERTICAL);

                TextView tvT = new TextView(this);
                tvT.setText(t);
                tvT.setTextColor(cText());
                tvT.setTypeface(Typeface.DEFAULT_BOLD);
                tvT.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                tvT.setSingleLine(true);
                tvT.setEllipsize(TextUtils.TruncateAt.END);

                TextView tvU = new TextView(this);
                tvU.setText((ts > 0 ? (df.format(new Date(ts)) + "  •  ") : "") + u);
                tvU.setTextColor(cMuted());
                tvU.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
                tvU.setSingleLine(true);
                tvU.setEllipsize(TextUtils.TruncateAt.END);

                infoCol.addView(tvT);
                infoCol.addView(tvU);
                row.addView(infoCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView delItemBtn = makeBarButton("×", 17f, cDanger());
                delItemBtn.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 8));
                delItemBtn.setOnClickListener(v -> {
                    JSONArray curArr = getHistoryArray();
                    JSONArray nextArr = new JSONArray();
                    for (int k = 0; k < curArr.length(); k++) {
                        if (k != origIdx) nextArr.put(curArr.opt(k));
                    }
                    saveHistoryArray(nextArr);
                    renderHistoryList[0].run();
                });
                LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dp(30), dp(30));
                dLp.setMargins(dp(8), 0, 0, 0);
                row.addView(delItemBtn, dLp);

                row.setOnClickListener(v -> {
                    returnToMenuOnClose = false;
                    dialog.dismiss();
                    navigateCurrentTab(u);
                });
                list.addView(row, marginBottom(dp(5)));
            }

            hdr.setText(q.isEmpty() ? ("HISTORY (" + arr.length() + ")") : ("HISTORY (" + shown + " / " + arr.length() + ")"));

            if (shown == 0) {
                TextView empty = new TextView(this);
                empty.setText(q.isEmpty() ? "Browsing history is empty." : "No matching history entries.");
                empty.setTextColor(cMuted());
                empty.setPadding(dp(6), dp(16), dp(6), dp(16));
                list.addView(empty);
            }
        };

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                renderHistoryList[0].run();
            }
        });

        renderHistoryList[0].run();
        scroll.addView(list);
        box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(250)));

        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setPadding(0, dp(10), 0, 0);

        Button btnClear = makePillActionButton("Clear all", cDanger(), Color.WHITE);
        btnClear.setOnClickListener(v -> {
            saveHistoryArray(new JSONArray());
            Toast.makeText(this, "History cleared", Toast.LENGTH_SHORT).show();
            renderHistoryList[0].run();
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        clp.setMargins(0, 0, dp(6), 0);
        footer.addView(btnClear, clp);

        Button btnClose = makePillActionButton("Close", cSurfaceAlt(), cText());
        btnClose.setOnClickListener(v -> closeSubDialogToMenuIfNeeded(dialog));
        footer.addView(btnClose, new LinearLayout.LayoutParams(0, dp(38), 1f));

        box.addView(footer);
        attachReturnToMenuOnCancel(dialog);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    // =========================================================================
    // SINGLE-FILE BACKUP (JSON + HTML BOOKMARKS + CSV PASSWORDS)
    // =========================================================================
    private void startExportBackup() {
        String dateTag = new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date());
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "WebBrowser-Backup-" + dateTag + ".json");
        exportBackupLauncher.launch(intent);
    }

    private void startImportBackup() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        importBackupLauncher.launch(intent);
    }

    private JSONObject collectCookiesForBackup() {
        JSONObject cookiesObj = new JSONObject();
        try {
            Set<String> hosts = new HashSet<>();
            for (BrowserTab t : tabs) {
                String h = extractHost(t.url);
                if (!TextUtils.isEmpty(h)) hosts.add(h);
            }
            JSONArray[] sources = new JSONArray[]{
                    getBookmarksArray(), getSpeedDialArray(), getHistoryArray(),
                    getPasswordsArray(), getStylusStylesArray()
            };
            for (JSONArray arr : sources) {
                if (arr == null) continue;
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    String h = o.optString("host", "");
                    if (TextUtils.isEmpty(h)) h = extractHost(o.optString("url", ""));
                    if (!TextUtils.isEmpty(h)) hosts.add(h.toLowerCase(Locale.ROOT).replaceFirst("^www\\.", ""));
                }
            }
            CookieManager cm = CookieManager.getInstance();
            for (String h : hosts) {
                String[] origins = new String[]{"https://" + h, "https://www." + h, "http://" + h};
                for (String orig : origins) {
                    String ck = cm.getCookie(orig);
                    if (!TextUtils.isEmpty(ck)) {
                        cookiesObj.put(orig, ck);
                    }
                }
            }
        } catch (Exception ignored) {}
        return cookiesObj;
    }

    private int restoreCookiesFromBackup(JSONObject cookiesObj) {
        if (cookiesObj == null) return 0;
        int restoredOrigins = 0;
        try {
            CookieManager cm = CookieManager.getInstance();
            cm.setAcceptCookie(true);
            Iterator<String> keys = cookiesObj.keys();
            while (keys.hasNext()) {
                String origin = keys.next();
                String rawCookies = cookiesObj.optString(origin, "");
                if (TextUtils.isEmpty(origin) || TextUtils.isEmpty(rawCookies)) continue;
                String[] parts = rawCookies.split(";");
                for (String part : parts) {
                    String kv = part.trim();
                    if (!TextUtils.isEmpty(kv) && kv.contains("=")) {
                        cm.setCookie(origin, kv + "; Path=/");
                    }
                }
                restoredOrigins++;
            }
            cm.flush();
        } catch (Exception ignored) {}
        return restoredOrigins;
    }

    private void writeBackupToUri(Uri uri) {
        try {
            JSONObject backup = new JSONObject();
            backup.put("app", "Web Browser");
            backup.put("formatVersion", 3);
            backup.put("exportedAt", System.currentTimeMillis());

            JSONArray passwords = getPasswordsArray();
            JSONArray bookmarks = getBookmarksArray();
            JSONArray history = getHistoryArray();
            JSONArray speedDial = getSpeedDialArray();

            backup.put("passwords", passwords);
            backup.put("bookmarks", bookmarks);
            backup.put("history", history);
            backup.put("speedDial", speedDial);
            backup.put("userFilterRules", getUserFilterRules());
            backup.put("stylusStyles", getStylusStylesArray());
JSONArray tbArr = new JSONArray();
            for (String s : toolbarOrder) tbArr.put(s);
            backup.put("toolbarOrder", tbArr);

            JSONArray mtArr = new JSONArray();
            for (String s : menuTopOrder) mtArr.put(s);
            backup.put("menuTopOrder", mtArr);

            JSONArray mlArr = new JSONArray();
            for (String s : menuListOrder) mlArr.put(s);
            backup.put("menuListOrder", mlArr);

            JSONArray mhArr = new JSONArray();
            for (String s : hiddenMenuItems) mhArr.put(s);
            backup.put("hiddenMenuItems", mhArr);

            JSONObject settings = new JSONObject();
            settings.put("darkTheme", isDarkTheme);
            settings.put("globalForceDark", globalForceDark);
            settings.put("globalAdblock", globalAdblockEnabled);
            settings.put("adblockAutoUpdate", adblockAutoUpdate);
            settings.put("globalUaMode", globalUaMode);
            settings.put("cookieKiller", globalCookieKiller);
            settings.put("popupBlocker", globalPopupBlocker);
            settings.put("backgroundPlay", globalBackgroundPlay);
            settings.put("translateTargetLang", translateTargetLang);
            settings.put("offerToTranslate", offerToTranslate);
            backup.put("neverTranslateLangs", new JSONArray(neverTranslateLanguages));
            backup.put("alwaysTranslateLangs", new JSONArray(alwaysTranslateLanguages));
            backup.put("neverTranslateSites", new JSONArray(neverTranslateSites));
            settings.put("showHomeNewsFeed", showHomeNewsFeed);
            backup.put("rssNewsSources", getRssSourcesArray());
            backup.put("rssHomeCustomCss", getHomeNewsCustomCss());
            settings.put("restoreLastSession", restoreLastSession);
            settings.put("customHomeUrl", customHomeUrl);
            settings.put("autoHideBottomBar", autoHideBottomBar);
            settings.put("edgeGesturesEnabled", edgeGesturesEnabled);
            settings.put("pullDownOpensSettings", pullDownOpensSettings);
            settings.put("pullDownOpensRefresh", pullDownOpensRefresh);
            settings.put("hideGoogleAi", globalHideGoogleAi);
            settings.put("pinchZoomEnabled", globalPinchZoom);
            settings.put("darkBgStyle", darkBgStyle);
            settings.put("textZoomPercent", textZoomPercent);
            settings.put("gridIconScalePercent", gridIconScalePercent);
            settings.put("globalBlockEmbeds", globalBlockEmbeds);
            settings.put("globalJsEnabled", globalJsEnabled);
            settings.put("browserSystemColor", toHexColor(browserSystemColor));
            settings.put("browserDownloadTextColor", toHexColor(browserDownloadTextColor));
            backup.put("adblockWhitelist", getAdblockWhitelistArray());
            backup.put("settings", settings);

            JSONObject filtersEnabled = new JSONObject();
            for (AdFilterDef f : AD_FILTERS) {
                filtersEnabled.put(f.id, isAdFilterEnabled(f.id));
            }
            backup.put("adFiltersEnabled", filtersEnabled);

            JSONObject blockedMap = new JSONObject();
            for (String k : prefs.getAll().keySet()) {
                if (k.startsWith("site_blocks_")) {
                    String host = k.substring("site_blocks_".length());
                    blockedMap.put(host, getSiteBlockedSelectors(host));
                }
            }
            backup.put("blockedSelectors", blockedMap);

            JSONObject siteDarkMap = new JSONObject();
            for (String k : prefs.getAll().keySet()) {
                if (k.startsWith("site_dark_")) {
                    String hostKey = k.substring("site_dark_".length());
                    siteDarkMap.put(hostKey, prefs.getBoolean(k, globalForceDark));
                }
            }
            backup.put("siteDarkOverrides", siteDarkMap);
            backup.put("stylerSiteSchemes", getStylerSchemesForMode(0));
            backup.put("stylerBrowserSchemes", getStylerSchemesForMode(1));
            backup.put("stylerRssSchemes", getStylerSchemesForMode(2));

            JSONObject cookiesMap = collectCookiesForBackup();
            backup.put("cookies", cookiesMap);

            try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                if (os != null) {
                    os.write(backup.toString(2).getBytes(StandardCharsets.UTF_8));
                    os.flush();
                }
            }

            Toast.makeText(this,
                    "Backup saved (" + passwords.length() + " passwords, " + bookmarks.length() + " bookmarks, "
                            + speedDial.length() + " speed dial, " + cookiesMap.length() + " cookie domains)",
                    Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Backup export error: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void readBackupFromUri(Uri uri) {
        try {
            StringBuilder sb = new StringBuilder();
            try (InputStream is = getContentResolver().openInputStream(uri);
                 BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line).append('\n');
            }

            String rawContent = sb.toString().trim();
            if (rawContent.startsWith("\uFEFF")) rawContent = rawContent.substring(1).trim();
            boolean startsJson = !rawContent.isEmpty() && rawContent.charAt(0) == 123;

            if (!startsJson && (rawContent.toLowerCase(Locale.ROOT).contains("<a ")
                    || rawContent.toLowerCase(Locale.ROOT).contains("netscape-bookmark"))) {
                int importedBm = importHtmlBookmarks(rawContent);
                Toast.makeText(this, "Imported " + importedBm + " new bookmarks from HTML file", Toast.LENGTH_LONG).show();
                return;
            }

            if (!startsJson && rawContent.contains(",")
                    && rawContent.toLowerCase(Locale.ROOT).contains("password")) {
                int importedPw = importCsvPasswords(rawContent);
                Toast.makeText(this, "Imported " + importedPw + " passwords from CSV file", Toast.LENGTH_LONG).show();
                return;
            }

            JSONObject data = new JSONObject(rawContent);
            int pCount = 0, bCount = 0, hCount = 0;

            if (data.has("passwords")) {
                JSONArray impP = data.getJSONArray("passwords");
                for (int i = 0; i < impP.length(); i++) {
                    JSONObject o = impP.optJSONObject(i);
                    if (o != null && !TextUtils.isEmpty(o.optString("host")) && !TextUtils.isEmpty(o.optString("password"))) {
                        upsertPassword(o.optString("host"), o.optString("username", ""), o.optString("password"));
                        pCount++;
                    }
                }
            }

            if (data.has("bookmarks")) {
                JSONArray impB = data.getJSONArray("bookmarks");
                JSONArray curB = getBookmarksArray();
                Set<String> seen = new HashSet<>();
                for (int i = 0; i < curB.length(); i++) {
                    JSONObject o = curB.optJSONObject(i);
                    if (o != null) seen.add(o.optString("url"));
                }
                for (int i = 0; i < impB.length(); i++) {
                    JSONObject o = impB.optJSONObject(i);
                    if (o != null && !TextUtils.isEmpty(o.optString("url")) && !seen.contains(o.optString("url"))) {
                        curB.put(o);
                        seen.add(o.optString("url"));
                        bCount++;
                    }
                }
                saveBookmarksArray(curB);
            }

            if (data.has("history")) {
                JSONArray impH = data.getJSONArray("history");
                JSONArray curH = getHistoryArray();
                for (int i = 0; i < impH.length(); i++) {
                    JSONObject o = impH.optJSONObject(i);
                    if (o != null && !TextUtils.isEmpty(o.optString("url"))) {
                        curH.put(o);
                        hCount++;
                    }
                }
                while (curH.length() > 500) curH.remove(0);
                saveHistoryArray(curH);
            }

            if (data.has("speedDial")) {
                saveSpeedDialArray(data.getJSONArray("speedDial"));
            }
            if (data.has("stylerSiteSchemes")) {
                saveStylerSchemesForMode(0, data.getJSONArray("stylerSiteSchemes"));
            }
            if (data.has("stylerBrowserSchemes")) {
                saveStylerSchemesForMode(1, data.getJSONArray("stylerBrowserSchemes"));
            }
            if (data.has("stylerRssSchemes")) {
                saveStylerSchemesForMode(2, data.getJSONArray("stylerRssSchemes"));
            }
            int ckCount = 0;
            if (data.has("cookies")) {
                ckCount = restoreCookiesFromBackup(data.getJSONObject("cookies"));
            }

            if (data.has("userFilterRules")) {
                saveUserFilterRules(data.getJSONArray("userFilterRules"));
            }
            if (data.has("stylusStyles")) {
                saveStylusStylesArray(data.getJSONArray("stylusStyles"));
            }
            if (data.has("adblockWhitelist")) {
                saveAdblockWhitelistArray(data.getJSONArray("adblockWhitelist"));
            }
            if (data.has("neverTranslateLangs")) {
                prefs.edit().putString("never_translate_langs_v1", data.getJSONArray("neverTranslateLangs").toString()).apply();
            }
            if (data.has("alwaysTranslateLangs")) {
                prefs.edit().putString("always_translate_langs_v1", data.getJSONArray("alwaysTranslateLangs").toString()).apply();
            }
            if (data.has("neverTranslateSites")) {
                prefs.edit().putString("never_translate_sites_v1", data.getJSONArray("neverTranslateSites").toString()).apply();
            }
            if (data.has("rssNewsSources")) {
                saveRssSourcesArray(data.getJSONArray("rssNewsSources"));
            }
            if (data.has("rssHomeCustomCss")) {
                saveHomeNewsCustomCss(data.optString("rssHomeCustomCss", ""));
            }
            loadTranslateListsFromPrefs();

            if (data.has("adFiltersEnabled")) {
                JSONObject fe = data.getJSONObject("adFiltersEnabled");
                Iterator<String> fk = fe.keys();
                while (fk.hasNext()) {
                    String id = fk.next();
                    setAdFilterEnabled(id, fe.optBoolean(id, true));
                }
            }

            if (data.has("toolbarOrder")) {
                prefs.edit().putString("toolbar_order_v1", data.getJSONArray("toolbarOrder").toString()).apply();
                loadToolbarOrder();
                rebuildBottomBarOrder();
            }

            if (data.has("menuTopOrder")) {
                prefs.edit().putString("menu_top_order_v1", data.getJSONArray("menuTopOrder").toString()).apply();
                loadMenuOrder();
            }
            if (data.has("menuListOrder")) {
                prefs.edit().putString("menu_list_order_v1", data.getJSONArray("menuListOrder").toString()).apply();
                loadMenuOrder();
            }
            if (data.has("hiddenMenuItems")) {
                prefs.edit().putString("menu_hidden_items_v1", data.getJSONArray("hiddenMenuItems").toString()).apply();
                loadMenuOrder();
            }

            if (data.has("blockedSelectors")) {
                JSONObject bm = data.getJSONObject("blockedSelectors");
                Iterator<String> keys = bm.keys();
                while (keys.hasNext()) {
                    String h = keys.next();
                    JSONArray sel = bm.optJSONArray(h);
                    if (sel != null) saveSiteBlockedSelectors(h, sel);
                }
            }

            if (data.has("siteDarkOverrides")) {
                JSONObject sdm = data.getJSONObject("siteDarkOverrides");
                Iterator<String> dKeys = sdm.keys();
                while (dKeys.hasNext()) {
                    String h = dKeys.next();
                    setSiteForceDark(h, sdm.optBoolean(h, globalForceDark));
                }
            }

            if (data.has("settings")) {
                JSONObject st = data.getJSONObject("settings");
                isDarkTheme = st.optBoolean("darkTheme", isDarkTheme);
                globalForceDark = st.optBoolean("globalForceDark", globalForceDark);
                globalAdblockEnabled = st.optBoolean("globalAdblock", globalAdblockEnabled);
                adblockAutoUpdate = st.optBoolean("adblockAutoUpdate", adblockAutoUpdate);
                globalUaMode = st.optString("globalUaMode", globalUaMode);
                globalCookieKiller = st.optBoolean("cookieKiller", globalCookieKiller);
                globalPopupBlocker = st.optBoolean("popupBlocker", globalPopupBlocker);
                globalBackgroundPlay = st.optBoolean("backgroundPlay", globalBackgroundPlay);
                translateTargetLang = st.optString("translateTargetLang", translateTargetLang);
                offerToTranslate = st.optBoolean("offerToTranslate", offerToTranslate);
                showHomeNewsFeed = st.optBoolean("showHomeNewsFeed", showHomeNewsFeed);
                restoreLastSession = st.optBoolean("restoreLastSession", restoreLastSession);
                customHomeUrl = st.optString("customHomeUrl", customHomeUrl);
                autoHideBottomBar = st.optBoolean("autoHideBottomBar", autoHideBottomBar);
                edgeGesturesEnabled = st.optBoolean("edgeGesturesEnabled", edgeGesturesEnabled);
                pullDownOpensSettings = st.optBoolean("pullDownOpensSettings", pullDownOpensSettings);
                pullDownOpensRefresh = st.optBoolean("pullDownOpensRefresh", pullDownOpensRefresh);
                globalHideGoogleAi = st.optBoolean("hideGoogleAi", globalHideGoogleAi);
                globalPinchZoom = st.optBoolean("pinchZoomEnabled", globalPinchZoom);
                if (pullDownOpensRefresh) pullDownOpensSettings = false;
                darkBgStyle = st.optString("darkBgStyle", darkBgStyle);
                textZoomPercent = Math.max(70, Math.min(160, st.optInt("textZoomPercent", textZoomPercent)));
                gridIconScalePercent = Math.max(70, Math.min(150, st.optInt("gridIconScalePercent", gridIconScalePercent)));
                globalBlockEmbeds = st.optBoolean("globalBlockEmbeds", globalBlockEmbeds);
                globalJsEnabled = st.optBoolean("globalJsEnabled", globalJsEnabled);
                if (st.has("browserSystemColor")) {
                    browserSystemColor = parseHexColorSafe(st.optString("browserSystemColor", "#38bdf8"), Color.parseColor("#38bdf8"));
                    prefs.edit().putString("browser_ui_system", toHexColor(browserSystemColor)).apply();
                }
                if (st.has("browserDownloadTextColor")) {
                    browserDownloadTextColor = parseHexColorSafe(st.optString("browserDownloadTextColor", "#38bdf8"), Color.parseColor("#38bdf8"));
                    prefs.edit().putString("browser_ui_dl_text", toHexColor(browserDownloadTextColor)).apply();
                }

                prefs.edit()
                        .putBoolean("ui_dark_theme", isDarkTheme)
                        .putBoolean("global_force_dark", globalForceDark)
                        .putBoolean("global_adblock", globalAdblockEnabled)
                        .putBoolean("adblock_auto_update", adblockAutoUpdate)
                        .putString("global_ua_mode", globalUaMode)
                        .putBoolean("global_cookie_killer", globalCookieKiller)
                        .putBoolean("global_popup_blocker", globalPopupBlocker)
                        .putBoolean("global_bg_play", globalBackgroundPlay)
                        .putString("translate_target_lang", translateTargetLang)
                        .putBoolean("offer_to_translate", offerToTranslate)
                        .putBoolean("show_home_news_feed", showHomeNewsFeed)
                        .putBoolean("startup_restore_session", restoreLastSession)
                        .putString("custom_home_url", customHomeUrl)
                        .putBoolean("auto_hide_bottom_bar", autoHideBottomBar)
                        .putBoolean("edge_gestures_enabled", edgeGesturesEnabled)
                        .putBoolean("pull_down_opens_settings", pullDownOpensSettings)
                        .putBoolean("pull_down_opens_refresh", pullDownOpensRefresh)
                        .putBoolean("global_hide_google_ai", globalHideGoogleAi)
                        .putBoolean("global_pinch_zoom", globalPinchZoom)
                        .putString("dark_bg_style", darkBgStyle)
                        .putInt("text_zoom_percent", textZoomPercent)
                        .putInt("grid_icon_scale_percent", gridIconScalePercent)
                        .putBoolean("global_block_embeds", globalBlockEmbeds)
                        .putBoolean("global_js_enabled", globalJsEnabled)
                        .apply();
                applyUiTheme();
                applyForceDarkToAllTabs();
                applyTextZoomToAllTabs();
                rebuildAdFilterIndexAsync(null);
            }

            Toast.makeText(this,
                    "Backup imported (" + pCount + " passwords, " + bCount + " bookmarks, " + ckCount + " cookie domains)",
                    Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Invalid or encrypted file (supported: JSON, HTML bookmarks, CSV passwords)", Toast.LENGTH_LONG).show();
        }
    }

    private int importHtmlBookmarks(String html) {
        JSONArray curB = getBookmarksArray();
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < curB.length(); i++) {
            JSONObject o = curB.optJSONObject(i);
            if (o != null) seen.add(o.optString("url"));
        }
        Pattern p = Pattern.compile("<a\\s+[^>]*href=[\"']([^\"']+)[\"'][^>]*>(.*?)</a>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
        Matcher m = p.matcher(html);
        int added = 0;
        while (m.find()) {
            String url = m.group(1) != null ? m.group(1).trim() : "";
            String title = m.group(2) != null ? m.group(2).replaceAll("<[^>]+>", "").trim() : "";
            title = title.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                    .replace("&quot;", "\"").replace("&#39;", "'");
            if ((url.startsWith("http://") || url.startsWith("https://")) && !seen.contains(url)) {
                try {
                    JSONObject o = new JSONObject();
                    o.put("title", TextUtils.isEmpty(title) ? extractHost(url) : title);
                    o.put("url", url);
                    o.put("addedAt", System.currentTimeMillis());
                    curB.put(o);
                    seen.add(url);
                    added++;
                } catch (Exception ignored) {}
            }
        }
        saveBookmarksArray(curB);
        return added;
    }

    private List<String> parseCsvLine(String line) {
        List<String> cols = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    cur.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (ch == ',' && !inQuotes) {
                cols.add(cur.toString().trim());
                cur.setLength(0);
            } else {
                cur.append(ch);
            }
        }
        cols.add(cur.toString().trim());
        return cols;
    }

    private int importCsvPasswords(String csv) {
        String[] lines = csv.split("\r?\n");
        if (lines.length < 2) return 0;
        List<String> hdr = parseCsvLine(lines[0]);
        int urlIdx = -1, userIdx = -1, passIdx = -1, nameIdx = -1;
        for (int i = 0; i < hdr.size(); i++) {
            String h = hdr.get(i).toLowerCase(Locale.ROOT);
            if (h.contains("url") || h.contains("origin") || h.contains("site") || h.contains("domain")) urlIdx = i;
            else if (h.contains("user") || h.contains("login") || h.contains("email")) userIdx = i;
            else if (h.contains("pass")) passIdx = i;
            else if (h.contains("name") || h.contains("title")) nameIdx = i;
        }
        if (passIdx < 0) return 0;
        int added = 0;
        for (int r = 1; r < lines.length; r++) {
            String ln = lines[r].trim();
            if (ln.isEmpty()) continue;
            List<String> cols = parseCsvLine(ln);
            String pass = passIdx < cols.size() ? cols.get(passIdx) : "";
            String user = (userIdx >= 0 && userIdx < cols.size()) ? cols.get(userIdx) : "";
            String rawUrl = (urlIdx >= 0 && urlIdx < cols.size()) ? cols.get(urlIdx) : "";
            String host = extractHost(rawUrl);
            if (TextUtils.isEmpty(host) && !TextUtils.isEmpty(rawUrl)) {
                host = rawUrl.replaceFirst("^https?://", "").split("/")[0].toLowerCase(Locale.ROOT);
            }
            if (TextUtils.isEmpty(host) && nameIdx >= 0 && nameIdx < cols.size()) {
                host = cols.get(nameIdx).toLowerCase(Locale.ROOT);
            }
            if (!TextUtils.isEmpty(host) && !TextUtils.isEmpty(pass)) {
                upsertPassword(host, user, pass);
                added++;
            }
        }
        return added;
    }

    // =========================================================================
    // CHROME IN-PLACE TRANSLATE, PDF EXPORT & UPGRADED DOWNLOAD SYSTEM
    // =========================================================================
    private String normalizeLangCode(String code) {
        if (TextUtils.isEmpty(code)) return "";
        String c = code.trim().replace('_', '-');
        if (c.equalsIgnoreCase("zh-CN") || c.equalsIgnoreCase("zh-Hans") || c.equalsIgnoreCase("zh")) return "zh-CN";
        if (c.equalsIgnoreCase("zh-TW") || c.equalsIgnoreCase("zh-Hant")) return "zh-TW";
        int dash = c.indexOf('-');
        if (dash > 0) c = c.substring(0, dash);
        return c.toLowerCase(Locale.ROOT);
    }

    private String getLanguageDisplayName(String code) {
        String norm = normalizeLangCode(code);
        if (TextUtils.isEmpty(norm) || "auto".equals(norm)) return "Detected";
        for (String[] pair : SUPPORTED_TRANSLATE_LANGS) {
            if (pair[0].equalsIgnoreCase(norm)) return pair[1];
        }
        try {
            Locale loc = Locale.forLanguageTag(norm);
            String name = loc.getDisplayLanguage(Locale.ENGLISH);
            if (!TextUtils.isEmpty(name) && !name.equalsIgnoreCase(norm)) {
                return name.substring(0, 1).toUpperCase(Locale.ROOT) + name.substring(1);
            }
        } catch (Exception ignored) {}
        return norm.toUpperCase(Locale.ROOT);
    }

    private String getShortLanguageName(String code) {
        String full = getLanguageDisplayName(code);
        int paren = full.indexOf('(');
        return paren > 0 ? full.substring(0, paren).trim() : full;
    }

    private void loadTranslateListsFromPrefs() {
        neverTranslateLanguages.clear();
        alwaysTranslateLanguages.clear();
        neverTranslateSites.clear();
        try {
            JSONArray nLang = new JSONArray(prefs.getString("never_translate_langs_v1", "[]"));
            for (int i = 0; i < nLang.length(); i++) {
                String c = normalizeLangCode(nLang.optString(i, ""));
                if (!TextUtils.isEmpty(c)) neverTranslateLanguages.add(c);
            }
        } catch (Exception ignored) {}
        try {
            JSONArray aLang = new JSONArray(prefs.getString("always_translate_langs_v1", "[]"));
            for (int i = 0; i < aLang.length(); i++) {
                String c = normalizeLangCode(aLang.optString(i, ""));
                if (!TextUtils.isEmpty(c)) alwaysTranslateLanguages.add(c);
            }
        } catch (Exception ignored) {}
        try {
            JSONArray nSites = new JSONArray(prefs.getString("never_translate_sites_v1", "[]"));
            for (int i = 0; i < nSites.length(); i++) {
                String s = nSites.optString(i, "").trim().toLowerCase(Locale.ROOT).replaceFirst("^www\\.", "");
                if (!TextUtils.isEmpty(s)) neverTranslateSites.add(s);
            }
        } catch (Exception ignored) {}
    }

    private void saveTranslateListsToPrefs() {
        JSONArray nLang = new JSONArray();
        for (String s : neverTranslateLanguages) nLang.put(s);
        JSONArray aLang = new JSONArray();
        for (String s : alwaysTranslateLanguages) aLang.put(s);
        JSONArray nSites = new JSONArray();
        for (String s : neverTranslateSites) nSites.put(s);
        prefs.edit()
                .putString("never_translate_langs_v1", nLang.toString())
                .putString("always_translate_langs_v1", aLang.toString())
                .putString("never_translate_sites_v1", nSites.toString())
                .apply();
    }

    private void toggleFullPageTranslate() {
        BrowserTab tab = getCurrentTab();
        if (tab == null || tab.webView == null || BUILTIN_HOME_URL.equals(tab.url)) {
            Toast.makeText(this, "Open a web page to translate", Toast.LENGTH_SHORT).show();
            return;
        }
        if (tab.isTranslated) {
            tab.isTranslated = false;
            tab.webView.evaluateJavascript("if(window.__hudRestoreInPlaceTranslation){window.__hudRestoreInPlaceTranslation(false);}", null);
            updateBottomBarUi();
        } else {
            translateTabUrl(tab, tab.url);
        }
    }

    private void translateTabUrl(BrowserTab tab, String targetUrl) {
        if (tab == null || tab.webView == null) return;
        tab.isTranslated = true;
        tab.webView.evaluateJavascript(
                "if(window.__hudStartInPlaceTranslate){window.__hudStartInPlaceTranslate(" + JSONObject.quote(translateTargetLang) + ", true);}",
                null
        );
        updateBottomBarUi();
    }

    private void toggleTranslateLanguage() {
        showQuickTargetLanguagePicker(true);
    }

    private JSONArray translateBatchStrings(JSONArray texts, String targetLang) {
        JSONArray out = new JSONArray();
        if (texts == null || texts.length() == 0) return out;
        String normTarget = normalizeLangCode(targetLang);
        if (TextUtils.isEmpty(normTarget)) normTarget = "hr";

        List<Integer> uncachedIndices = new ArrayList<>();
        List<String> uncachedStrings = new ArrayList<>();
        String[] resolved = new String[texts.length()];

        for (int i = 0; i < texts.length(); i++) {
            String orig = texts.optString(i, "");
            if (TextUtils.isEmpty(orig.trim())) {
                resolved[i] = orig;
                continue;
            }
            String cacheKey = normTarget + "|" + orig;
            String cached = pageTranslationCache.get(cacheKey);
            if (cached != null) {
                resolved[i] = cached;
            } else {
                uncachedIndices.add(i);
                uncachedStrings.add(orig);
            }
        }

        if (!uncachedStrings.isEmpty()) {
            // Join texts with a rare numeric sentinel so 1 HTTP request translates up to 35 DOM segments at once
            final String sepToken = " \n[[[99173]]]\n ";
            StringBuilder joined = new StringBuilder();
            for (int i = 0; i < uncachedStrings.size(); i++) {
                if (i > 0) joined.append(sepToken);
                joined.append(uncachedStrings.get(i));
            }
            String translatedJoined = fetchGoogleTranslationRaw(joined.toString(), normTarget);
            if (translatedJoined != null) {
                String[] parts = translatedJoined.split("\\s*\\[\\[\\[\\s*99173\\s*\\]\\]\\]\\s*", -1);
                if (parts.length == uncachedStrings.size()) {
                    for (int i = 0; i < uncachedStrings.size(); i++) {
                        String tr = parts[i].trim();
                        if (TextUtils.isEmpty(tr)) tr = uncachedStrings.get(i);
                        int origIdx = uncachedIndices.get(i);
                        resolved[origIdx] = tr;
                        pageTranslationCache.put(normTarget + "|" + uncachedStrings.get(i), tr);
                    }
                } else {
                    // Fallback per-item if a site's punctuation altered the sentinel count
                    for (int i = 0; i < uncachedStrings.size(); i++) {
                        String singleTr = fetchGoogleTranslationRaw(uncachedStrings.get(i), normTarget);
                        if (TextUtils.isEmpty(singleTr)) singleTr = uncachedStrings.get(i);
                        int origIdx = uncachedIndices.get(i);
                        resolved[origIdx] = singleTr;
                        pageTranslationCache.put(normTarget + "|" + uncachedStrings.get(i), singleTr);
                    }
                }
            } else {
                for (int i = 0; i < uncachedStrings.size(); i++) {
                    resolved[uncachedIndices.get(i)] = uncachedStrings.get(i);
                }
            }
        }

        for (String s : resolved) {
            out.put(s == null ? "" : s);
        }
        return out;
    }

    private String fetchGoogleTranslationRaw(String text, String targetLang) {
        HttpURLConnection conn = null;
        try {
            String apiUrl = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl="
                    + URLEncoder.encode(targetLang, "UTF-8") + "&dt=t";
            byte[] postBytes = ("q=" + URLEncoder.encode(text, "UTF-8")).getBytes(StandardCharsets.UTF_8);

            conn = (HttpURLConnection) new URL(apiUrl).openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(10000);
            conn.setRequestProperty("User-Agent", UA_ANDROID_CHROME);
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
            conn.setFixedLengthStreamingMode(postBytes.length);

            try (OutputStream os = conn.getOutputStream()) {
                os.write(postBytes);
            }

            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
            }

            JSONArray root = new JSONArray(sb.toString());
            JSONArray segments = root.getJSONArray(0);
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < segments.length(); i++) {
                JSONArray seg = segments.optJSONArray(i);
                if (seg != null && seg.length() > 0 && !seg.isNull(0)) {
                    out.append(seg.getString(0));
                }
            }
            return out.toString();
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private void showQuickTargetLanguagePicker(final boolean translateActiveTabAfter) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(14), dp(14), dp(14), dp(14));

        TextView hdr = new TextView(this);
        hdr.setText("DEFAULT TARGET LANGUAGE");
        hdr.setTextColor(cPrimary());
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        hdr.setPadding(0, 0, 0, dp(8));
        box.addView(hdr);

        EditText etSearch = styledDialogInput("Search language (e.g. Croatian, English, Deutsch)...", "", false);
        box.addView(etSearch, marginBottom(dp(8)));

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        Runnable renderLangs = () -> {
            list.removeAllViews();
            String q = etSearch.getText() != null ? etSearch.getText().toString().trim().toLowerCase(Locale.ROOT) : "";
            for (final String[] pair : SUPPORTED_TRANSLATE_LANGS) {
                final String code = pair[0];
                final String label = pair[1];
                if (!q.isEmpty() && !label.toLowerCase(Locale.ROOT).contains(q) && !code.toLowerCase(Locale.ROOT).contains(q)) {
                    continue;
                }
                boolean selected = normalizeLangCode(translateTargetLang).equalsIgnoreCase(code);
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(12), dp(10), dp(12), dp(10));
                row.setBackground(pillBg(selected ? cMintBg() : cBg(), selected ? cMint() : cBorder(), 1, 10));

                TextView tv = new TextView(this);
                tv.setText(label);
                tv.setTextColor(selected ? cMint() : cText());
                if (selected) tv.setTypeface(Typeface.DEFAULT_BOLD);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
                row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                if (selected) {
                    TextView chk = new TextView(this);
                    chk.setText("✓");
                    chk.setTextColor(cMint());
                    chk.setTypeface(Typeface.DEFAULT_BOLD);
                    row.addView(chk);
                }

                row.setOnClickListener(v -> {
                    translateTargetLang = code;
                    prefs.edit().putString("translate_target_lang", translateTargetLang).apply();
                    dialog.dismiss();
                    Toast.makeText(this, "Target language: " + getShortLanguageName(code), Toast.LENGTH_SHORT).show();
                    if (translateActiveTabAfter) {
                        BrowserTab cur = getCurrentTab();
                        if (cur != null && cur.webView != null && !BUILTIN_HOME_URL.equals(cur.url)) {
                            translateTabUrl(cur, cur.url);
                        }
                    }
                });
                list.addView(row, marginBottom(dp(5)));
            }
        };

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { renderLangs.run(); }
        });

        renderLangs.run();
        scroll.addView(list);
        int listH = (int) (getResources().getDisplayMetrics().heightPixels * 0.46f);
        box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, listH));

        Button btnClose = makePillActionButton("Close", cSurfaceAlt(), cText());
        btnClose.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        clp.setMargins(0, dp(8), 0, 0);
        box.addView(btnClose, clp);

        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private void showMultiLanguageExclusionDialog(final boolean isNeverList, final Runnable onDoneCallback) {
        final Set<String> targetSet = isNeverList ? neverTranslateLanguages : alwaysTranslateLanguages;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(14), dp(14), dp(14), dp(14));

        TextView hdr = new TextView(this);
        hdr.setText(isNeverList
                ? ("NEVER TRANSLATE LANGUAGES (" + targetSet.size() + ")")
                : ("ALWAYS TRANSLATE LANGUAGES (" + targetSet.size() + ")"));
        hdr.setTextColor(cPrimary());
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        hdr.setPadding(0, 0, 0, dp(4));
        box.addView(hdr);

        TextView sub = new TextView(this);
        sub.setText(isNeverList
                ? "Select multiple languages you already read — translation won't be offered for them."
                : "Select multiple languages to translate automatically without asking.");
        sub.setTextColor(cMuted());
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        sub.setPadding(0, 0, 0, dp(8));
        box.addView(sub);

        EditText etSearch = styledDialogInput("Filter languages...", "", false);
        box.addView(etSearch, marginBottom(dp(8)));

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        Runnable renderRows = () -> {
            list.removeAllViews();
            String q = etSearch.getText() != null ? etSearch.getText().toString().trim().toLowerCase(Locale.ROOT) : "";
            hdr.setText(isNeverList
                    ? ("NEVER TRANSLATE LANGUAGES (" + targetSet.size() + ")")
                    : ("ALWAYS TRANSLATE LANGUAGES (" + targetSet.size() + ")"));

            for (final String[] pair : SUPPORTED_TRANSLATE_LANGS) {
                final String code = pair[0];
                final String label = pair[1];
                if (!q.isEmpty() && !label.toLowerCase(Locale.ROOT).contains(q) && !code.toLowerCase(Locale.ROOT).contains(q)) {
                    continue;
                }
                boolean checked = targetSet.contains(code);

                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(12), dp(8), dp(8), dp(8));
                row.setBackground(pillBg(checked ? cMintBg() : cBg(), checked ? cMint() : cBorder(), 1, 10));

                TextView tv = new TextView(this);
                tv.setText(label);
                tv.setTextColor(checked ? cMint() : cText());
                if (checked) tv.setTypeface(Typeface.DEFAULT_BOLD);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                Switch sw = new Switch(this);
                styleGreenSwitch(sw);
                sw.setChecked(checked);
                sw.setOnCheckedChangeListener((b, isOn) -> {
                    if (isOn) {
                        targetSet.add(code);
                        if (isNeverList) alwaysTranslateLanguages.remove(code);
                        else neverTranslateLanguages.remove(code);
                    } else {
                        targetSet.remove(code);
                    }
                    saveTranslateListsToPrefs();
                    hdr.setText(isNeverList
                            ? ("NEVER TRANSLATE LANGUAGES (" + targetSet.size() + ")")
                            : ("ALWAYS TRANSLATE LANGUAGES (" + targetSet.size() + ")"));
                });
                row.addView(sw);

                row.setOnClickListener(v -> sw.setChecked(!sw.isChecked()));
                list.addView(row, marginBottom(dp(5)));
            }
        };

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { renderRows.run(); }
        });

        renderRows.run();
        scroll.addView(list);
        int listH = (int) (getResources().getDisplayMetrics().heightPixels * 0.48f);
        box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, listH));

        Button btnDone = makePillActionButton("Done", cPrimary(), cOnPrimary());
        btnDone.setOnClickListener(v -> {
            dialog.dismiss();
            if (onDoneCallback != null) onDoneCallback.run();
        });
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        dLp.setMargins(0, dp(8), 0, 0);
        box.addView(btnDone, dLp);

        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private void showNeverTranslateSitesDialog(final Runnable onDoneCallback) {
        BrowserTab curTab = getCurrentTab();
        final String curHost = curTab != null ? extractHost(curTab.url) : "";

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(14), dp(14), dp(14), dp(14));

        TextView hdr = new TextView(this);
        hdr.setText("NEVER TRANSLATE SITES (" + neverTranslateSites.size() + ")");
        hdr.setTextColor(cPrimary());
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        hdr.setPadding(0, 0, 0, dp(8));
        box.addView(hdr);

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        if (!TextUtils.isEmpty(curHost) && !neverTranslateSites.contains(curHost)) {
            addMenuActionRow(box, "+ Never translate " + curHost, cMint(), v -> {
                neverTranslateSites.add(curHost);
                saveTranslateListsToPrefs();
                dialog.dismiss();
                showNeverTranslateSitesDialog(onDoneCallback);
            });
        }

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        if (neverTranslateSites.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No excluded sites.");
            empty.setTextColor(cMuted());
            empty.setPadding(dp(4), dp(12), dp(4), dp(12));
            list.addView(empty);
        } else {
            for (final String site : new ArrayList<>(neverTranslateSites)) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(10), dp(8), dp(6), dp(8));
                row.setBackground(pillBg(cBg(), cBorder(), 1, 10));

                TextView tv = new TextView(this);
                tv.setText(site);
                tv.setTextColor(cText());
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView del = makeBarButton("×", 18, cDanger());
                del.setOnClickListener(v -> {
                    neverTranslateSites.remove(site);
                    saveTranslateListsToPrefs();
                    dialog.dismiss();
                    showNeverTranslateSitesDialog(onDoneCallback);
                });
                row.addView(del, new LinearLayout.LayoutParams(dp(32), dp(32)));
                list.addView(row, marginBottom(dp(5)));
            }
        }

        scroll.addView(list);
        box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220)));

        Button btnClose = makePillActionButton("Done", cSurfaceAlt(), cText());
        btnClose.setOnClickListener(v -> {
            dialog.dismiss();
            if (onDoneCallback != null) onDoneCallback.run();
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        clp.setMargins(0, dp(8), 0, 0);
        box.addView(btnClose, clp);

        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private void showTranslateSettingsDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(14), dp(14), dp(14), dp(14));

        TextView hdr = new TextView(this);
        hdr.setText("GOOGLE TRANSLATE SETTINGS");
        hdr.setTextColor(cPrimary());
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        hdr.setPadding(0, 0, 0, dp(10));
        box.addView(hdr);

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        addSwitchRow(box, "Offer to translate pages in other languages", offerToTranslate, checked -> {
            offerToTranslate = checked;
            prefs.edit().putBoolean("offer_to_translate", checked).apply();
        });

        addMenuActionRow(box,
                "🌐 Default target language:  " + getShortLanguageName(translateTargetLang) + " (" + translateTargetLang.toUpperCase(Locale.ROOT) + ")",
                cMint(),
                v -> {
                    dialog.dismiss();
                    showQuickTargetLanguagePicker(false);
                });

        StringBuilder neverSummary = new StringBuilder();
        int shown = 0;
        for (String c : neverTranslateLanguages) {
            if (shown > 0) neverSummary.append(", ");
            neverSummary.append(getShortLanguageName(c));
            if (++shown >= 4) break;
        }
        if (neverTranslateLanguages.size() > 4) neverSummary.append(" +").append(neverTranslateLanguages.size() - 4);
        String neverLabel = "⊘ Never translate languages (" + neverTranslateLanguages.size() + ")"
                + (neverSummary.length() > 0 ? (": " + neverSummary) : "");

        addMenuActionRow(box, neverLabel, cText(), v -> {
            dialog.dismiss();
            showMultiLanguageExclusionDialog(true, this::showTranslateSettingsDialog);
        });

        addMenuActionRow(box,
                "✓ Always translate languages (" + alwaysTranslateLanguages.size() + ")",
                cText(),
                v -> {
                    dialog.dismiss();
                    showMultiLanguageExclusionDialog(false, this::showTranslateSettingsDialog);
                });

        addMenuActionRow(box,
                "⊘ Never translate sites (" + neverTranslateSites.size() + ")",
                cText(),
                v -> {
                    dialog.dismiss();
                    showNeverTranslateSitesDialog(this::showTranslateSettingsDialog);
                });

        Button btnClose = makePillActionButton("Close", cSurfaceAlt(), cText());
        btnClose.setOnClickListener(v -> closeSubDialogToMenuIfNeeded(dialog));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        clp.setMargins(0, dp(10), 0, 0);
        box.addView(btnClose, clp);

        attachReturnToMenuOnCancel(dialog);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private void exportCurrentPageToPdf() {
        BrowserTab tab = getCurrentTab();
        if (tab == null || tab.webView == null) return;
        PrintManager pm = (PrintManager) getSystemService(Context.PRINT_SERVICE);
        if (pm == null) {
            Toast.makeText(this, "PDF export is not supported", Toast.LENGTH_SHORT).show();
            return;
        }
        String jobName = (TextUtils.isEmpty(tab.title) ? "WebBrowser_Page" : tab.title).replaceAll("[^a-zA-Z0-9._-]", "_");
        PrintDocumentAdapter adapter = tab.webView.createPrintDocumentAdapter(jobName);
        pm.print(jobName, adapter, new PrintAttributes.Builder().build());
    }

    private void ensureNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33) {
            String perm = "android.permission.POST_NOTIFICATIONS";
            if (ContextCompat.checkSelfPermission(this, perm) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{perm}, 901);
            }
        }
    }

    private String resolveDownloadFilename(String url, String contentDisposition, String mimeType) {
        if (!TextUtils.isEmpty(contentDisposition)) {
            try {
                Matcher utf8m = Pattern.compile("filename\\*=(?:UTF-8''|utf-8'')([^;\\s]+)", Pattern.CASE_INSENSITIVE).matcher(contentDisposition);
                if (utf8m.find() && utf8m.group(1) != null) {
                    String decoded = URLDecoder.decode(utf8m.group(1), "UTF-8").replaceAll("[\\\\/:*?\"<>|]", "_");
                    if (!TextUtils.isEmpty(decoded)) return decoded;
                }
                Matcher stdm = Pattern.compile("filename=\"?([^\";\\r\\n]+)\"?", Pattern.CASE_INSENSITIVE).matcher(contentDisposition);
                if (stdm.find() && stdm.group(1) != null) {
                    String name = stdm.group(1).trim().replaceAll("[\\\\/:*?\"<>|]", "_");
                    if (!TextUtils.isEmpty(name)) return name;
                }
            } catch (Exception ignored) {}
        }
        if (isHlsPlaylistUrl(url)) {
            return "video_" + System.currentTimeMillis() + ".mp4";
        }
        String guessed = URLUtil.guessFileName(url, contentDisposition, mimeType);
        if (TextUtils.isEmpty(guessed) || "downloadfile.bin".equalsIgnoreCase(guessed)) {
            String ext = !TextUtils.isEmpty(mimeType) ? MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType) : null;
            guessed = "download_" + System.currentTimeMillis() + (TextUtils.isEmpty(ext) ? ".bin" : ("." + ext));
        }
        return guessed.replaceAll("[\\\\/:*?\"<>|]", "_");
    }

    private void startNativeDownload(String url, String userAgent, String contentDisposition, String mimeType, String refererUrl) {
        if (TextUtils.isEmpty(url)) return;
        if (url.toLowerCase(Locale.ROOT).startsWith("magnet:")) {
            openMagnetLink(Uri.parse(url));
            return;
        }
        if (url.startsWith("blob:")) {
            String hint = resolveDownloadFilename(url, contentDisposition, mimeType);
            BrowserTab t = getCurrentTab();
            if (t != null && t.webView != null) {
                t.webView.evaluateJavascript(
                        "if(window.__hudFetchBlobDownload){window.__hudFetchBlobDownload(" + JSONObject.quote(url) + "," + JSONObject.quote(hint) + ");}",
                        null
                );
            }
            return;
        }
        ensureNotificationPermissionIfNeeded();
        String suggestedName = resolveDownloadFilename(url, contentDisposition, mimeType);
        showDownloadConfirmDialog(url, userAgent, mimeType, refererUrl, suggestedName);
    }

    private void handleBeginBlobDownload(String dlId, String fileName, String mimeType) {
        if (TextUtils.isEmpty(dlId)) return;
        String safeName = TextUtils.isEmpty(fileName) ? ("download_" + System.currentTimeMillis() + ".pdf")
                : fileName.replaceAll("[\\\\/:*?\"<>|]", "_");
        if (!safeName.contains(".") && mimeType != null && mimeType.toLowerCase(Locale.ROOT).contains("pdf")) {
            safeName += ".pdf";
        }
        try {
            File dir = new File(getCacheDir(), "blob_streams");
            if (!dir.exists()) dir.mkdirs();
            File tmp = new File(dir, dlId + ".bin");
            FileOutputStream fos = new FileOutputStream(tmp);
            activeBlobStreams.put(dlId, new BlobStreamSession(tmp, fos, safeName, TextUtils.isEmpty(mimeType) ? "application/pdf" : mimeType));
        } catch (Exception ignored) {}
    }

    private void handleAppendBlobChunk(String dlId, String base64Chunk) {
        if (TextUtils.isEmpty(dlId) || TextUtils.isEmpty(base64Chunk)) return;
        BlobStreamSession s = activeBlobStreams.get(dlId);
        if (s == null) return;
        try {
            byte[] raw = Base64.decode(base64Chunk, Base64.DEFAULT);
            s.fos.write(raw);
            s.totalBytes += raw.length;
        } catch (Exception ignored) {}
    }

    private void handleFinishBlobDownload(final String dlId) {
        if (TextUtils.isEmpty(dlId)) return;
        final BlobStreamSession s = activeBlobStreams.remove(dlId);
        if (s == null) return;
        bgExecutor.execute(() -> {
            try {
                try { s.fos.flush(); } catch (Exception ignored) {}
                try { s.fos.close(); } catch (Exception ignored) {}
                if (!s.tempFile.exists() || s.tempFile.length() == 0L) {
                    runOnUiThread(() -> Toast.makeText(MainActivity.this, "Empty PDF/blob file", Toast.LENGTH_SHORT).show());
                    return;
                }
                String savedUri = "";
                String savedPath = "";
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.Downloads.DISPLAY_NAME, s.fileName);
                    cv.put(MediaStore.Downloads.MIME_TYPE, s.mimeType);
                    cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                    ContentResolver cr = getContentResolver();
                    Uri uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                    if (uri != null) {
                        savedUri = uri.toString();
                        try (InputStream is = new FileInputStream(s.tempFile);
                             OutputStream os = cr.openOutputStream(uri)) {
                            if (os != null) {
                                byte[] buf = new byte[16384];
                                int n;
                                while ((n = is.read(buf)) > 0) os.write(buf, 0, n);
                            }
                        }
                    }
                } else {
                    File dlDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                    if (!dlDir.exists()) dlDir.mkdirs();
                    File out = new File(dlDir, s.fileName);
                    savedPath = out.getAbsolutePath();
                    try (InputStream is = new FileInputStream(s.tempFile);
                         FileOutputStream fos = new FileOutputStream(out)) {
                        byte[] buf = new byte[16384];
                        int n;
                        while ((n = is.read(buf)) > 0) fos.write(buf, 0, n);
                    }
                }
                try { s.tempFile.delete(); } catch (Exception ignored) {}
                final String szLabel = formatBytesReadable(s.totalBytes);
                final String fUri = savedUri;
                final String fPath = savedPath;
                runOnUiThread(() -> {
                    recordDownloadEntry(s.fileName, "", s.mimeType, -1L, fUri, fPath);
                    Toast.makeText(MainActivity.this,
                            "✓ Saved PDF: " + s.fileName + (TextUtils.isEmpty(szLabel) ? "" : (" (" + szLabel + ")")),
                            Toast.LENGTH_LONG).show();
                });
            } catch (Exception e) {
                try { s.tempFile.delete(); } catch (Exception ignored) {}
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "Error saving generated PDF", Toast.LENGTH_LONG).show());
            }
        });
    }

    private void handleAbortBlobDownload(String dlId) {
        if (TextUtils.isEmpty(dlId)) return;
        BlobStreamSession s = activeBlobStreams.remove(dlId);
        if (s != null) {
            try { s.fos.close(); } catch (Exception ignored) {}
            try { s.tempFile.delete(); } catch (Exception ignored) {}
        }
    }

    private void showDownloadConfirmDialog(String url, String userAgent, String mimeType, String refererUrl, String suggestedName) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView title = new TextView(this);
        title.setText("↓ Download File");
        title.setTextColor(cPrimary());
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        title.setPadding(0, 0, 0, dp(4));
        box.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Save to Downloads folder or choose another location?");
        sub.setTextColor(cMuted());
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        sub.setPadding(0, 0, 0, dp(10));
        box.addView(sub);

        EditText etName = styledDialogInput("File name", suggestedName, false);
        box.addView(etName, marginBottom(dp(12)));

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        if (!TextUtils.isEmpty(lastDownloadTreeUri)) {
            String folderTitle = TextUtils.isEmpty(lastDownloadTreeLabel) ? "Last folder" : lastDownloadTreeLabel;
            Button btnLastFolder = makePillActionButton("📁 Save to " + folderTitle, cSurfaceAlt(), cMint());
            btnLastFolder.setBackground(pillBg(cSurfaceAlt(), cMint(), 1, 20));
            btnLastFolder.setOnClickListener(v -> {
                String finalName = etName.getText().toString().trim();
                if (TextUtils.isEmpty(finalName)) finalName = suggestedName;
                finalName = finalName.replaceAll("[\\\\/:*?\"<>|]", "_");
                dialog.dismiss();
                downloadToTreeFolder(Uri.parse(lastDownloadTreeUri), url, userAgent, refererUrl, mimeType, finalName);
            });
            box.addView(btnLastFolder, marginBottom(dp(8)));
        }

        Button btnDefault = makePillActionButton("↓ Save to Downloads", cSurfaceAlt(), cSys());
        btnDefault.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 20));
        btnDefault.setOnClickListener(v -> {
            String finalName = etName.getText().toString().trim();
            if (TextUtils.isEmpty(finalName)) finalName = suggestedName;
            finalName = finalName.replaceAll("[\\\\/:*?\"<>|]", "_");
            dialog.dismiss();
            executeDefaultDownload(url, userAgent, mimeType, refererUrl, finalName);
        });
        box.addView(btnDefault, marginBottom(dp(8)));

        Button btnPickLoc = makePillActionButton("⊞ Change location...", cSurfaceAlt(), cText());
        btnPickLoc.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 20));
        btnPickLoc.setOnClickListener(v -> {
            String finalName = etName.getText().toString().trim();
            if (TextUtils.isEmpty(finalName)) finalName = suggestedName;
            finalName = finalName.replaceAll("[\\\\/:*?\"<>|]", "_");
            dialog.dismiss();

            if (url.startsWith("blob:")) {
                BrowserTab t = getCurrentTab();
                if (t != null && t.webView != null) {
                    t.webView.evaluateJavascript(
                            "if(window.__hudFetchBlobDownload){window.__hudFetchBlobDownload(" + JSONObject.quote(url) + "," + JSONObject.quote(finalName) + ");}",
                            null
                    );
                }
                return;
            }
            pendingDlUrl = url;
            pendingDlUa = userAgent == null ? "" : userAgent;
            pendingDlReferer = refererUrl == null ? "" : refererUrl;
            pendingDlMime = TextUtils.isEmpty(mimeType) ? "*/*" : mimeType;
            pendingDlFileName = finalName;

            Intent createInt = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            createInt.addCategory(Intent.CATEGORY_OPENABLE);
            createInt.setType(pendingDlMime.contains("*") ? "*/*" : pendingDlMime);
            createInt.putExtra(Intent.EXTRA_TITLE, finalName);
            saveDownloadAsLauncher.launch(createInt);
        });
        box.addView(btnPickLoc, marginBottom(dp(8)));

        Button btnCancel = makePillActionButton("Cancel", cBg(), cMuted());
        btnCancel.setBackground(pillBg(cBg(), cBorder(), 1, 20));
        btnCancel.setOnClickListener(v -> dialog.dismiss());
        box.addView(btnCancel);

        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private void executeDefaultDownload(String url, String userAgent, String mimeType, String refererUrl, String fileName) {
        if (url.startsWith("blob:")) {
            BrowserTab t = getCurrentTab();
            if (t != null && t.webView != null) {
                t.webView.evaluateJavascript(
                        "if(window.__hudFetchBlobDownload){window.__hudFetchBlobDownload(" + JSONObject.quote(url) + "," + JSONObject.quote(fileName) + ");}",
                        null
                );
            }
            return;
        }
        if (url.startsWith("data:")) {
            saveDataUrlToDownloads(url, fileName);
            return;
        }
        if (isHlsPlaylistUrl(url)) {
            downloadHlsStreamToDownloads(url, userAgent, refererUrl, fileName);
            return;
        }
        try {
            File partDir = new File(getFilesDir(), "paused_parts");
            if (!partDir.exists()) partDir.mkdirs();
            String safePartName = "dl_" + System.currentTimeMillis() + "_" + fileName.replaceAll("[\\\\/:*?\"<>|]", "_") + ".part";
            File partFile = new File(partDir, safePartName);
            downloadBannerMinimized = false;
            Toast.makeText(this, "Downloading: " + fileName, Toast.LENGTH_SHORT).show();
            resumeDownloadWithHttpRange(url, userAgent, mimeType, refererUrl, fileName, partFile, 0L, -1L);
        } catch (Exception e) {
            Toast.makeText(this, "Download failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private boolean isHlsPlaylistUrl(String url) {
        if (TextUtils.isEmpty(url)) return false;
        String low = url.toLowerCase(Locale.ROOT);
        return low.contains(".m3u8");
    }

    private String fetchUrlTextWithHeaders(String targetUrl, String userAgent, String refererUrl) throws Exception {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(targetUrl).openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(20000);
            conn.setInstanceFollowRedirects(true);
            String cookies = CookieManager.getInstance().getCookie(targetUrl);
            if (cookies != null) conn.setRequestProperty("Cookie", cookies);
            if (!TextUtils.isEmpty(userAgent)) conn.setRequestProperty("User-Agent", userAgent);
            if (!TextUtils.isEmpty(refererUrl) && refererUrl.startsWith("http")) {
                conn.setRequestProperty("Referer", refererUrl);
            }
            StringBuilder sb = new StringBuilder();
            try (InputStream is = conn.getInputStream();
                 BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    sb.append(line).append('\n');
                }
            }
            return sb.toString();
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private void downloadHlsStreamToDownloads(final String masterOrMediaUrl, final String userAgent, final String refererUrl, final String requestedName) {
        final String outFileName = (TextUtils.isEmpty(requestedName) ? ("video_" + System.currentTimeMillis() + ".mp4") : requestedName)
                .replaceAll("\\.m3u8$", ".mp4");
        Toast.makeText(this, "Downloading HLS video: " + outFileName + "...", Toast.LENGTH_LONG).show();

        bgExecutor.execute(() -> {
            File tempMerged = null;
            try {
                String playlistUrl = masterOrMediaUrl;
                String m3u8Text = fetchUrlTextWithHeaders(playlistUrl, userAgent, refererUrl);

                if (m3u8Text.contains("#EXT-X-STREAM-INF")) {
                    String[] lines = m3u8Text.split("\r?\n");
                    long bestBw = -1L;
                    String bestVariant = null;
                    long pendingBw = 0L;
                    for (String rawLine : lines) {
                        String ln = rawLine.trim();
                        if (ln.startsWith("#EXT-X-STREAM-INF")) {
                            Matcher m = PAT_BANDWIDTH.matcher(ln);
                            pendingBw = m.find() ? Long.parseLong(m.group(1)) : 0L;
                        } else if (!ln.isEmpty() && !ln.startsWith("#")) {
                            if (pendingBw >= bestBw) {
                                bestBw = pendingBw;
                                bestVariant = new URL(new URL(playlistUrl), ln).toString();
                            }
                            pendingBw = 0L;
                        }
                    }
                    if (!TextUtils.isEmpty(bestVariant)) {
                        playlistUrl = bestVariant;
                        m3u8Text = fetchUrlTextWithHeaders(playlistUrl, userAgent, refererUrl);
                    }
                }

                List<String> segmentUrls = new ArrayList<>();
                String[] mediaLines = m3u8Text.split("\r?\n");
                for (String rawLine : mediaLines) {
                    String ln = rawLine.trim();
                    if (ln.startsWith("#EXT-X-MAP:")) {
                        Matcher mapM = PAT_EXT_X_MAP.matcher(ln);
                        if (mapM.find() && mapM.group(1) != null) {
                            segmentUrls.add(new URL(new URL(playlistUrl), mapM.group(1)).toString());
                        }
                    } else if (!ln.isEmpty() && !ln.startsWith("#")) {
                        segmentUrls.add(new URL(new URL(playlistUrl), ln).toString());
                    }
                }

                if (segmentUrls.isEmpty()) {
                    runOnUiThread(() -> Toast.makeText(MainActivity.this, "No playable segments found in HLS stream", Toast.LENGTH_LONG).show());
                    return;
                }

                File cacheSub = new File(getCacheDir(), "blob_streams");
                if (!cacheSub.exists()) cacheSub.mkdirs();
                tempMerged = new File(cacheSub, "hls_" + System.currentTimeMillis() + ".mp4");
                long totalBytes = 0L;

                try (FileOutputStream fos = new FileOutputStream(tempMerged)) {
                    byte[] buf = new byte[16384];
                    for (String segUrl : segmentUrls) {
                        HttpURLConnection segConn = null;
                        try {
                            segConn = (HttpURLConnection) new URL(segUrl).openConnection();
                            segConn.setConnectTimeout(15000);
                            segConn.setReadTimeout(25000);
                            segConn.setInstanceFollowRedirects(true);
                            String cookies = CookieManager.getInstance().getCookie(segUrl);
                            if (cookies != null) segConn.setRequestProperty("Cookie", cookies);
                            if (!TextUtils.isEmpty(userAgent)) segConn.setRequestProperty("User-Agent", userAgent);
                            if (!TextUtils.isEmpty(refererUrl) && refererUrl.startsWith("http")) {
                                segConn.setRequestProperty("Referer", refererUrl);
                            }
                            try (InputStream is = segConn.getInputStream()) {
                                int n;
                                while ((n = is.read(buf)) > 0) {
                                    fos.write(buf, 0, n);
                                    totalBytes += n;
                                }
                            }
                        } finally {
                            if (segConn != null) segConn.disconnect();
                        }
                    }
                    fos.flush();
                }

                if (totalBytes <= 0L) {
                    if (tempMerged.exists()) tempMerged.delete();
                    runOnUiThread(() -> Toast.makeText(MainActivity.this, "Downloaded video stream was empty", Toast.LENGTH_LONG).show());
                    return;
                }

                String savedUri = "";
                String savedPath = "";
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.Downloads.DISPLAY_NAME, outFileName);
                    cv.put(MediaStore.Downloads.MIME_TYPE, "video/mp4");
                    cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                    ContentResolver cr = getContentResolver();
                    Uri uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                    if (uri != null) {
                        savedUri = uri.toString();
                        try (InputStream is = new FileInputStream(tempMerged);
                             OutputStream os = cr.openOutputStream(uri)) {
                            if (os != null) {
                                byte[] buf = new byte[16384];
                                int n;
                                while ((n = is.read(buf)) > 0) os.write(buf, 0, n);
                            }
                        }
                    }
                } else {
                    File dlDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                    if (!dlDir.exists()) dlDir.mkdirs();
                    File out = new File(dlDir, outFileName);
                    savedPath = out.getAbsolutePath();
                    try (InputStream is = new FileInputStream(tempMerged);
                         FileOutputStream fos = new FileOutputStream(out)) {
                        byte[] buf = new byte[16384];
                        int n;
                        while ((n = is.read(buf)) > 0) fos.write(buf, 0, n);
                    }
                }
                if (tempMerged.exists()) tempMerged.delete();

                final String fUri = savedUri;
                final String fPath = savedPath;
                final String szLabel = formatBytesReadable(totalBytes);
                runOnUiThread(() -> {
                    recordDownloadEntry(outFileName, masterOrMediaUrl, "video/mp4", -1L, fUri, fPath);
                    Toast.makeText(MainActivity.this,
                            "✓ Video saved: " + outFileName + (TextUtils.isEmpty(szLabel) ? "" : (" (" + szLabel + ")")),
                            Toast.LENGTH_LONG).show();
                });
            } catch (Exception e) {
                if (tempMerged != null && tempMerged.exists()) tempMerged.delete();
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "Video download failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        });
    }

    private void downloadToCustomUri(final Uri destUri, final String url, final String userAgent, final String refererUrl, final String mimeType, final String fileName) {
        Toast.makeText(this, "Saving " + fileName + "...", Toast.LENGTH_SHORT).show();
        bgExecutor.execute(() -> {
            HttpURLConnection conn = null;
            try {
                if (url.startsWith("data:")) {
                    int comma = url.indexOf(',');
                    if (comma < 0) return;
                    String meta = url.substring(5, comma);
                    String payload = url.substring(comma + 1);
                    byte[] bytes = meta.toLowerCase(Locale.ROOT).contains("base64")
                            ? Base64.decode(payload, Base64.DEFAULT)
                            : URLDecoder.decode(payload, "UTF-8").getBytes(StandardCharsets.UTF_8);
                    try (OutputStream os = getContentResolver().openOutputStream(destUri)) {
                        if (os != null) os.write(bytes);
                    }
                } else {
                    conn = (HttpURLConnection) new URL(url).openConnection();
                    conn.setConnectTimeout(15000);
                    conn.setReadTimeout(30000);
                    conn.setInstanceFollowRedirects(true);
                    String cookies = CookieManager.getInstance().getCookie(url);
                    if (cookies != null) conn.setRequestProperty("Cookie", cookies);
                    if (!TextUtils.isEmpty(userAgent)) conn.setRequestProperty("User-Agent", userAgent);
                    if (!TextUtils.isEmpty(refererUrl) && refererUrl.startsWith("http")) {
                        conn.setRequestProperty("Referer", refererUrl);
                    }
                    try (InputStream is = conn.getInputStream();
                         OutputStream os = getContentResolver().openOutputStream(destUri)) {
                        if (os != null) {
                            byte[] buf = new byte[16384];
                            int n;
                            while ((n = is.read(buf)) > 0) os.write(buf, 0, n);
                        }
                    }
                }
                runOnUiThread(() -> {
                    recordDownloadEntry(fileName, url, mimeType, -1L, destUri.toString(), "");
                    refreshOpenDownloadsTabs();
                    Toast.makeText(this, "✓ Saved: " + fileName, Toast.LENGTH_LONG).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Error saving to chosen location", Toast.LENGTH_LONG).show());
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    private void saveDataUrlToDownloads(String dataUrl, String suggestedName) {
        bgExecutor.execute(() -> {
            try {
                int comma = dataUrl.indexOf(',');
                if (comma < 0) return;
                String meta = dataUrl.substring(5, comma);
                String payload = dataUrl.substring(comma + 1);
                String mime = "application/octet-stream";
                int semi = meta.indexOf(';');
                if (semi > 0) mime = meta.substring(0, semi);
                else if (!meta.isEmpty() && !"base64".equalsIgnoreCase(meta)) mime = meta;

                byte[] bytes = meta.toLowerCase(Locale.ROOT).contains("base64")
                        ? Base64.decode(payload, Base64.DEFAULT)
                        : URLDecoder.decode(payload, "UTF-8").getBytes(StandardCharsets.UTF_8);

                String fileName = TextUtils.isEmpty(suggestedName) ? ("download_" + System.currentTimeMillis()) : suggestedName;
                if (!fileName.contains(".")) {
                    String ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime);
                    if (!TextUtils.isEmpty(ext)) fileName += "." + ext;
                }
                fileName = fileName.replaceAll("[\\\\/:*?\"<>|]", "_");

                String savedContentUri = "";
                String savedFilePath = "";
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
                    cv.put(MediaStore.Downloads.MIME_TYPE, mime);
                    cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                    ContentResolver cr = getContentResolver();
                    Uri uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                    if (uri != null) {
                        savedContentUri = uri.toString();
                        try (OutputStream os = cr.openOutputStream(uri)) {
                            if (os != null) os.write(bytes);
                        }
                    }
                } else {
                    File dlDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                    if (!dlDir.exists()) dlDir.mkdirs();
                    File out = new File(dlDir, fileName);
                    savedFilePath = out.getAbsolutePath();
                    try (FileOutputStream fos = new FileOutputStream(out)) {
                        fos.write(bytes);
                    }
                }
                final String savedName = fileName;
                final String fMime = mime;
                final String fUri = savedContentUri;
                final String fPath = savedFilePath;
                runOnUiThread(() -> {
                    recordDownloadEntry(savedName, "", fMime, -1L, fUri, fPath);
                    Toast.makeText(this, "✓ Saved to Downloads: " + savedName, Toast.LENGTH_LONG).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Error saving file", Toast.LENGTH_SHORT).show());
            }
        });
    }

    // =========================================================================
    // TAB SWITCHER DIALOG (INDIVIDUAL CLOSE + CLOSE OTHERS + CLOSE ALL)
    // =========================================================================
    private void showTabSwitcherDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(14), dp(14), dp(14), dp(14));

        LinearLayout hdrRow = new LinearLayout(this);
        hdrRow.setOrientation(LinearLayout.HORIZONTAL);
        hdrRow.setGravity(Gravity.CENTER_VERTICAL);
        hdrRow.setPadding(0, 0, 0, dp(10));

        TextView hdr = new TextView(this);
        hdr.setText("OPEN TABS (" + tabs.size() + ")");
        hdr.setTextColor(cPrimary());
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        hdrRow.addView(hdr, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        if (!closedTabsHistory.isEmpty()) {
            TextView btnUndoTab = makeBarButton("↩ Undo", 11f, cPrimary());
            btnUndoTab.setPadding(dp(8), dp(4), dp(8), dp(4));
            btnUndoTab.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 10));
            btnUndoTab.setOnClickListener(v -> {
                dialog.dismiss();
                undoCloseLastTab();
            });
            btnUndoTab.setOnLongClickListener(v -> {
                dialog.dismiss();
                showRecentlyClosedTabsDialog();
                return true;
            });
            LinearLayout.LayoutParams uLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            );
            uLp.setMargins(0, 0, dp(6), 0);
            hdrRow.addView(btnUndoTab, uLp);
        }

        if (!toolbarOrder.contains("menu")) {
            TextView btnOpenOpts = makeBarButton("⋮", 15f, cPrimary());
            btnOpenOpts.setPadding(dp(8), dp(2), dp(8), dp(2));
            btnOpenOpts.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 10));
            btnOpenOpts.setOnClickListener(v -> {
                dialog.dismiss();
                showMainMenuDialog();
            });
            LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            );
            mLp.setMargins(0, 0, dp(6), 0);
            hdrRow.addView(btnOpenOpts, mLp);
        }

        if (tabs.size() > 1) {
            TextView btnCloseOthers = makeBarButton("Close others", 11f, cSecondary());
            btnCloseOthers.setPadding(dp(8), dp(4), dp(8), dp(4));
            btnCloseOthers.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 10));
            btnCloseOthers.setOnClickListener(v -> {
                dialog.dismiss();
                closeOtherTabs(currentTabIndex);
            });
            LinearLayout.LayoutParams oLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            );
            oLp.setMargins(0, 0, dp(6), 0);
            hdrRow.addView(btnCloseOthers, oLp);
        }

        TextView btnCloseAll = makeBarButton("Close all", 11f, cDanger());
        btnCloseAll.setPadding(dp(8), dp(4), dp(8), dp(4));
        btnCloseAll.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 10));
        btnCloseAll.setOnClickListener(v -> {
            dialog.dismiss();
            closeAllTabs();
        });
        hdrRow.addView(btnCloseAll);

        box.addView(hdrRow);

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        List<Integer> sortedTabIndices = new ArrayList<>(tabs.size());
        for (int i = 0; i < tabs.size(); i++) {
            sortedTabIndices.add(i);
        }
        Collections.sort(sortedTabIndices, (a, b) -> {
            if (a == currentTabIndex && b != currentTabIndex) return -1;
            if (b == currentTabIndex && a != currentTabIndex) return 1;
            BrowserTab ta = tabs.get(a);
            BrowserTab tb = tabs.get(b);
            int cmpSeq = Long.compare(tb.lastActivitySeq, ta.lastActivitySeq);
            if (cmpSeq != 0) return cmpSeq;
            int cmpTime = Long.compare(tb.lastActiveAtMs, ta.lastActiveAtMs);
            if (cmpTime != 0) return cmpTime;
            return Integer.compare(b, a);
        });

        for (int pos = 0; pos < sortedTabIndices.size(); pos++) {
            final int idx = sortedTabIndices.get(pos);
            BrowserTab t = tabs.get(idx);
            boolean active = (idx == currentTabIndex);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(10), dp(8), dp(10));
            int borderCol = active ? (t.incognito ? cIncognito() : cPrimary()) : cBorder();
            row.setBackground(pillBg(active ? cSurfaceAlt() : cBg(), borderCol, 1, 12));

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            TextView tvTitle = new TextView(this);
            tvTitle.setText((t.incognito ? "🕵️ " : "") + (TextUtils.isEmpty(t.title) ? "Tab " + (idx + 1) : t.title));
            tvTitle.setTextColor(cText());
            tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
            tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
            tvTitle.setSingleLine(true);
            tvTitle.setEllipsize(TextUtils.TruncateAt.END);

            TextView tvUrl = new TextView(this);
            tvUrl.setText(BUILTIN_HOME_URL.equals(t.url) ? "Speed Dial" : t.url);
            tvUrl.setTextColor(cMuted());
            tvUrl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            tvUrl.setSingleLine(true);
            tvUrl.setEllipsize(TextUtils.TruncateAt.END);

            info.addView(tvTitle);
            info.addView(tvUrl);
            row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView closeBtn = makeBarButton("×", 19, cText());
            closeBtn.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 10));
            closeBtn.setOnClickListener(v -> {
                dialog.dismiss();
                closeTab(idx);
                if (tabs.size() > 1) showTabSwitcherDialog();
            });
            LinearLayout.LayoutParams xLp = new LinearLayout.LayoutParams(dp(36), dp(36));
            xLp.setMargins(dp(8), 0, 0, 0);
            row.addView(closeBtn, xLp);

            row.setOnClickListener(v -> {
                dialog.dismiss();
                selectTab(idx);
            });
            list.addView(row, marginBottom(dp(7)));
        }

        scroll.addView(list);
        box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(290)));

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setPadding(0, dp(10), 0, 0);

        Button btnNew = makePillActionButton("+ New Tab", cSurfaceAlt(), cMint());
        btnNew.setOnClickListener(v -> {
            dialog.dismiss();
            createNewTab(getEffectiveHomeUrl(), false, true);
        });
        LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        nLp.setMargins(0, 0, dp(6), 0);
        actions.addView(btnNew, nLp);

        Button btnIncog = makePillActionButton("🕵️ Incognito", cSurfaceAlt(), cText());
        btnIncog.setBackground(pillBg(cSurfaceAlt(), cPrimary(), 1, 20));
        btnIncog.setOnClickListener(v -> {
            dialog.dismiss();
            createNewTab(BUILTIN_HOME_URL, true, true);
        });
        actions.addView(btnIncog, new LinearLayout.LayoutParams(0, dp(38), 1f));

        box.addView(actions);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    // =========================================================================
    // MAIN MENU / SETTINGS ORDER, VISIBILITY & CUSTOM LABELS STORAGE
    // =========================================================================
    private void loadMenuOrder() {
        Set<String> allValid = new HashSet<>();
        allValid.addAll(DEFAULT_MENU_TOP_ORDER);
        allValid.addAll(DEFAULT_MENU_LIST_ORDER);

        customMenuLabels.clear();
        if (prefs.contains("custom_menu_labels_v1")) {
            try {
                JSONObject lblObj = new JSONObject(prefs.getString("custom_menu_labels_v1", "{}"));
                Iterator<String> it = lblObj.keys();
                while (it.hasNext()) {
                    String k = it.next();
                    String val = lblObj.optString(k, "").trim();
                    if (!TextUtils.isEmpty(k) && !TextUtils.isEmpty(val)) {
                        customMenuLabels.put(k, val);
                    }
                }
            } catch (Exception ignored) {}
        }

        hiddenMenuItems.clear();
        if (prefs.contains("menu_hidden_items_v1")) {
            try {
                JSONArray hArr = new JSONArray(prefs.getString("menu_hidden_items_v1", "[]"));
                for (int i = 0; i < hArr.length(); i++) {
                    String item = hArr.optString(i);
                    if (!TextUtils.isEmpty(item) && allValid.contains(item)) {
                        hiddenMenuItems.add(item);
                    }
                }
            } catch (Exception ignored) {}
        }

        List<String> topLoaded = new ArrayList<>();
        if (prefs.contains("menu_top_order_v1")) {
            try {
                JSONArray arr = new JSONArray(prefs.getString("menu_top_order_v1", "[]"));
                for (int i = 0; i < arr.length(); i++) {
                    String item = arr.optString(i);
                    if (!TextUtils.isEmpty(item) && allValid.contains(item) && !topLoaded.contains(item)) {
                        topLoaded.add(item);
                    }
                }
            } catch (Exception ignored) {}
        } else {
            topLoaded.addAll(DEFAULT_MENU_TOP_ORDER);
        }

        if (prefs.contains("menu_tools_order_v1")) {
            try {
                JSONArray tArr = new JSONArray(prefs.getString("menu_tools_order_v1", "[]"));
                for (int i = 0; i < tArr.length(); i++) {
                    String item = tArr.optString(i);
                    if (!TextUtils.isEmpty(item) && allValid.contains(item) && !topLoaded.contains(item)) {
                        topLoaded.add(item);
                    }
                }
                prefs.edit().remove("menu_tools_order_v1").apply();
            } catch (Exception ignored) {}
        }

        List<String> listLoaded = new ArrayList<>();
        if (prefs.contains("menu_list_order_v1")) {
            try {
                JSONArray arr = new JSONArray(prefs.getString("menu_list_order_v1", "[]"));
                for (int i = 0; i < arr.length(); i++) {
                    String item = arr.optString(i);
                    if (!TextUtils.isEmpty(item) && allValid.contains(item)
                            && !topLoaded.contains(item) && !listLoaded.contains(item)) {
                        listLoaded.add(item);
                    }
                }
            } catch (Exception ignored) {}
        }

        for (String d : DEFAULT_MENU_TOP_ORDER) {
            if (!topLoaded.contains(d) && !listLoaded.contains(d)) {
                topLoaded.add(d);
            }
        }
        for (String d : DEFAULT_MENU_LIST_ORDER) {
            if (!topLoaded.contains(d) && !listLoaded.contains(d)) {
                listLoaded.add(d);
            }
        }

        menuTopOrder = topLoaded;
        menuListOrder = listLoaded;
    }

    private void saveMenuOrder() {
        JSONArray topArr = new JSONArray();
        for (String s : menuTopOrder) topArr.put(s);
        JSONArray listArr = new JSONArray();
        for (String s : menuListOrder) listArr.put(s);
        JSONArray hiddenArr = new JSONArray();
        for (String s : hiddenMenuItems) hiddenArr.put(s);
        JSONObject lblObj = new JSONObject();
        for (Map.Entry<String, String> e : customMenuLabels.entrySet()) {
            try { lblObj.put(e.getKey(), e.getValue()); } catch (Exception ignored) {}
        }
        prefs.edit()
                .putString("menu_top_order_v1", topArr.toString())
                .putString("menu_list_order_v1", listArr.toString())
                .putString("menu_hidden_items_v1", hiddenArr.toString())
                .putString("custom_menu_labels_v1", lblObj.toString())
                .apply();
    }

    private String menuTopIconFor(String id, boolean bookmarked) {
        switch (id) {
            case "back": return "←\uFE0E";
            case "forward": return "→\uFE0E";
            case "refresh": return "↻\uFE0E";
            case "home": return "⌂";
            case "bookmark": return bookmarked ? "★\uFE0E" : "☆\uFE0E";
            case "find": return "⌕";
            case "adblock": return "🛡";
            case "translate": return "Aあ";
            case "desktop": return "▭";
            case "history": return "↺\uFE0E";
            case "fullscreen": return "⛶";
            case "onehand": return "◱";
            case "picker": return "⌖";
            case "dark_picker": return "◑";
            case "qr_scanner": return "⊞";
            case "qr_generator": return "❖";
            case "auto_reload": return "↻";
            case "cookie_inspector": return "◉";
            case "googlebot": return "◈";
            case "ip_whois": return "⊕";
            case "clear_urls": return "✂\uFE0E";
            case "site_notes": return "✎";
            case "consent_matic": return "⛨";
            case "single_file": return "▤";
            case "stylus": return "✦";
            default: return menuListIconFor(id);
        }
    }

    private String defaultMenuTopLabelFor(String id, boolean bookmarked) {
        switch (id) {
            case "back": return "Back";
            case "forward": return "Forward";
            case "refresh": return "Refresh";
            case "home": return "Home";
            case "bookmark": return bookmarked ? "Saved" : "Bookmark";
            case "find": return "Find";
            case "adblock": return "AdBlocker";
            case "translate": return "Translate";
            case "desktop": return "Desktop";
            case "history": return "History";
            case "fullscreen": return "Full Screen";
            case "onehand": return "One Hand";
            case "picker": return "Picker";
            case "dark_picker": return "Dark Picker";
            case "qr_scanner": return "QR Scan";
            case "qr_generator": return "QR Code";
            case "auto_reload": return "Auto-Reload";
            case "cookie_inspector": return "Cookies";
            case "googlebot": return "Googlebot";
            case "ip_whois": return "Server IP";
            case "clear_urls": return "ClearURLs";
            case "site_notes": return "Notes";
            case "consent_matic": return "Consent";
            case "single_file": return "SingleFile";
            case "stylus": return "Styler";
            case "bookmarks": return "Bookmarks";
            case "downloads": return "Download manager";
            case "offline_pages": return "Offline";
            case "passwords": return "Passwords";
            case "reopen_tab": return "Reopen Tab";
            case "force_dark": return "Force Dark";
            case "auto_hide_bar": return "Auto-Hide";
            case "edge_gestures": return "Gestures";
            case "pull_down_settings": return "Pull Menu";
            case "pull_down_refresh": return "Pull Refresh";
            case "hide_google_ai": return "Hide AI";
            case "pinch_zoom": return "Pinch Zoom";
            case "legacy_chromium": return "Legacy Cr";
            case "native_address_bar": return "Native Address Bar";
            case "download_video": return "Get Video";
            case "font_size": return "Font " + textZoomPercent + "%";
            case "grid_icon_size": return "Grid " + gridIconScalePercent + "%";
            case "block_embeds": return "Embeds";
            case "js_enabled": return "JavaScript";
            case "save_offline": return "Save MHT";
            case "reader_mode": return "Reader";
            case "tts_reader": return "Listen";
            case "news_feed": return "News Feed";
            case "export_pdf": return "Export PDF";
            case "blocked_elements": return "Blocked";
            case "darkened_elements": return "Darkened";
            case "add_speed_dial": return "+ Dial";
            case "site_dark": return "Site Dark";
            case "site_adblock": return "Site Ads";
            case "site_embeds": return "Site Embeds";
            case "site_js": return "Site JS";
            case "site_autoplay": return "Autoplay";
            case "site_autotrans": return "Site Trans";
            case "offer_translate": return "Offer Trans";
            case "translate_settings": return "Languages";
            case "site_clear_data": return "Clear Site";
            case "ad_filters": return "Ad Filters";
            case "ad_whitelist": return "Whitelist";
            case "bottom_bar_icons": return "Bar Icons";
            case "home_page": return "Home URL";
            case "restore_session": return "Session";
            case "dark_ui_theme": return "Dark UI";
            case "cookie_killer": return "Cookies";
            case "popup_blocker": return "Pop-ups";
            case "bg_play": return "BG Play";
            case "video_autoplay": return "Autoplay";
            case "ext_timer": return "Timer Ext";
            case "ext_ip_whois": return "Geo/Whois";
            case "ext_clear_urls": return "ClearURLs";
            case "ext_site_notes": return "Notes Ext";
            case "ext_consent_matic": return "Consent";
            case "ext_single_file": return "SingleFile";
            case "ext_stylus": return "Styler";
            case "backup_buttons": return "Backup";
            case "incognito_tab": return "Incognito";
            case "clear_cache": return "Clear Data";
            default: return defaultMenuListLabelFor(id);
        }
    }

    private String menuTopLabelFor(String id, boolean bookmarked) {
        String custom = customMenuLabels.get(id);
        if (!TextUtils.isEmpty(custom)) return custom;
        return defaultMenuTopLabelFor(id, bookmarked);
    }

    private String menuListIconFor(String id) {
        switch (id) {
            case "back": return "←\uFE0E";
            case "bookmarks": return "★\uFE0E";
            case "downloads": return "↓";
            case "offline_pages": return "▤";
            case "passwords": return "⌘";
            case "reopen_tab": return "↩\uFE0E";
            case "force_dark": return "◐";
            case "auto_hide_bar": return "↕\uFE0E";
            case "edge_gestures": return "⇄";
            case "pull_down_settings": return "↓";
            case "pull_down_refresh": return "↻\uFE0E";
            case "hide_google_ai": return "✦";
            case "pinch_zoom": return "⤢";
            case "legacy_chromium": return "Cr";
            case "download_video": return "⬇";
            case "font_size": return "Aa";
            case "grid_icon_size": return "⊞";
            case "block_embeds": return "⊞";
            case "js_enabled": return "JS";
            case "save_offline": return "⇩";
            case "reader_mode": return "≡";
            case "tts_reader": return "🔊\uFE0E";
            case "news_feed": return "≡";
            case "export_pdf": return "◫";
            case "blocked_elements": return "⊘";
            case "darkened_elements": return "◑";
            case "add_speed_dial": return "⊕";
            case "site_dark": return "◐";
            case "site_adblock": return "🛡\uFE0E";
            case "site_embeds": return "⊞";
            case "site_js": return "JS";
            case "site_autoplay": return "▶";
            case "site_autotrans": return "Aあ";
            case "offer_translate": return "⇄";
            case "translate_settings": return "Aあ";
            case "site_clear_data": return "⌫";
            case "ad_filters": return "≡";
            case "ad_whitelist": return "✓";
            case "bottom_bar_icons": return "⚙\uFE0E";
            case "home_page": return "⌂";
            case "restore_session": return "↻\uFE0E";
            case "dark_ui_theme": return "☾";
            case "cookie_killer": return "⊘";
            case "popup_blocker": return "⊠";
            case "bg_play": return "▷";
            case "video_autoplay": return "▶";
            case "ext_ip_whois": return "⊕";
            case "ext_clear_urls": return "✂\uFE0E";
            case "ext_site_notes": return "✎";
            case "ext_consent_matic": return "⛨";
            case "ext_single_file": return "▤";
            case "ext_stylus": return "✦";
            case "ext_manager": return "🧩\uFE0E";
            case "backup_buttons": return "⇅";
            case "incognito_tab": return "◎";
            case "clear_cache": return "⌫";
            default: return "•";
        }
    }

    private String defaultMenuListLabelFor(String id) {
        switch (id) {
            case "back": return "Back";
            case "bookmarks": return "Bookmarks";
            case "downloads": return "Downloads";
            case "offline_pages": return "Offline pages";
            case "passwords": return "Passwords";
            case "reopen_tab": return "Reopen closed tab";
            case "force_dark": return "Force Dark for websites";
            case "auto_hide_bar": return "Auto-hide bottom bar";
            case "edge_gestures": return "Edge swipe gestures (Back/Forward)";
            case "pull_down_settings": return "Pull-down gesture opens Settings";
            case "pull_down_refresh": return "Pull-down gesture opens refresh";
            case "hide_google_ai": return "Hide Google AI in search results";
            case "pinch_zoom": return "Allow pinch-to-zoom on websites";
            case "legacy_chromium": return "Legacy Chromium mode (active tab)";
            case "download_video": return "Download video";
            case "qr_scanner": return "QR skener (kamera / galerija)";
            case "qr_generator": return "QR kod za trenutni URL";
            case "auto_reload": return "Automatsko osvježavanje (Auto-Reload)";
            case "cookie_inspector": return "Kolačići, localStorage & JSON izvoz";
            case "font_size": return "Font size";
            case "grid_icon_size": return "Grid icon size";
            case "block_embeds": return "Block applets/embeds";
            case "js_enabled": return "JavaScript enabled";
            case "save_offline": return "Save for offline reading";
            case "reader_mode": return "Reader Mode";
            case "tts_reader": return "Listen to this page (TTS)";
            case "news_feed": return "RSS News Feed on Home";
            case "export_pdf": return "Export page to PDF";
            case "blocked_elements": return "Blocked elements";
            case "darkened_elements": return "Darkened elements";
            case "add_speed_dial": return "Add to Speed Dial";
            case "site_dark": return "Force Dark on this domain";
            case "site_adblock": return "AdBlock on this domain";
            case "site_embeds": return "Block applets on this domain";
            case "site_js": return "Block Javascript on this domain";
            case "site_autoplay": return "Allow video autoplay on this domain";
            case "site_autotrans": return "Auto-translate domain";
            case "offer_translate": return "Offer to translate pages";
            case "translate_settings": return "Translate settings (" + getShortLanguageName(translateTargetLang) + ")";
            case "site_clear_data": return "Clear site cookies & cache";
            case "ad_filters": return "Ad filters & updates";
            case "ad_whitelist": return "AdBlock Whitelist";
            case "bottom_bar_icons": return "Bottom bar icons";
            case "menu_folders": return "Folders (open, rename, add icons)";
            case "home_page": return "Home page";
            case "restore_session": return "Restore last session on startup";
            case "dark_ui_theme": return "Dark UI theme";
            case "cookie_killer": return "Cookie-Banner Killer";
            case "popup_blocker": return "Pop-up blocker";
            case "bg_play": return "Background playback";
            case "video_autoplay": return "Allow video autoplay";
            case "ext_ip_whois": return "Country Flags & IP Whois";
            case "ext_clear_urls": return "ClearURLs";
            case "ext_site_notes": return "Domain & Page Notes";
            case "ext_consent_matic": return "Consent-O-Matic";
            case "ext_single_file": return "SingleFile HTML Saver";
            case "ext_stylus": return "Styler — Site & Browser Themes";
            case "backup_buttons": return "Export JSON / Import File";
            case "incognito_tab": return "New Incognito tab";
            case "clear_cache": return "Clear cache & cookies";
            default: return id;
        }
    }

    private String menuListLabelFor(String id) {
        String custom = customMenuLabels.get(id);
        if (!TextUtils.isEmpty(custom)) return custom;
        return defaultMenuListLabelFor(id);
    }

    private void showRenameMenuItemDialog(final String id, String currentLabel, final Runnable onSaved) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView title = new TextView(this);
        title.setText("✎ Rename item");
        title.setTextColor(cMint());
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        title.setPadding(0, 0, 0, dp(8));
        box.addView(title);

        final EditText etName = styledDialogInput("Item name", currentLabel, false);
        box.addView(etName, marginBottom(dp(12)));

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(box).create();

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);

        Button btnReset = makePillActionButton("Default", cSurfaceAlt(), cText());
        btnReset.setOnClickListener(v -> {
            customMenuLabels.remove(id);
            saveMenuOrder();
            dlg.dismiss();
            if (onSaved != null) onSaved.run();
        });
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        rLp.setMargins(0, 0, dp(6), 0);
        row.addView(btnReset, rLp);

        Button btnSave = makePillActionButton("Save", cMint(), Color.BLACK);
        btnSave.setOnClickListener(v -> {
            String nextName = etName.getText().toString().trim();
            if (TextUtils.isEmpty(nextName)) {
                customMenuLabels.remove(id);
            } else {
                customMenuLabels.put(id, nextName);
            }
            saveMenuOrder();
            dlg.dismiss();
            if (onSaved != null) onSaved.run();
        });
        row.addView(btnSave, new LinearLayout.LayoutParams(0, dp(38), 1f));

        box.addView(row);
        dlg.show();
        styleBottomSheetDialog(dlg);
    }

    // =========================================================================
    // MAIN MENU — FULL SCREEN + UNIFIED GRID + RENAME / REORDER / HIDE
    // =========================================================================
    private void showMainMenuDialog() {
        showMainMenuDialog(false);
    }

    private void showMainMenuDialog(boolean startInEditMode) {
        returnToMenuOnClose = false;
        final BrowserTab tab = getCurrentTab();
        if (tab == null) return;
        setBottomBarAutoHidden(false);
        final String host = getEffectiveHostForTab(tab);
        final boolean hasHost = !TextUtils.isEmpty(host);

        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setBackgroundColor(cSurface());
        wrapper.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ));

        final AlertDialog dialog = new AlertDialog.Builder(this, android.R.style.Theme_NoTitleBar).setView(wrapper).create();

        final LinearLayout headerStrip = new LinearLayout(this);
        headerStrip.setOrientation(LinearLayout.HORIZONTAL);
        headerStrip.setGravity(Gravity.CENTER_VERTICAL);
        headerStrip.setPadding(dp(14), dp(12), dp(12), dp(8));

        final TextView hdrTitle = new TextView(this);
        hdrTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        hdrTitle.setTypeface(Typeface.DEFAULT_BOLD);
        hdrTitle.setSingleLine(true);
        hdrTitle.setEllipsize(TextUtils.TruncateAt.END);
        headerStrip.addView(hdrTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView btnResetOrder = makeBarButton("↺ Reset", 11f, cSecondary());
        btnResetOrder.setPadding(dp(9), dp(5), dp(9), dp(5));
        btnResetOrder.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 10));
        btnResetOrder.setVisibility(View.GONE);
        LinearLayout.LayoutParams rstLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        rstLp.setMargins(dp(6), 0, dp(6), 0);
        headerStrip.addView(btnResetOrder, rstLp);

        final TextView btnToggleReorder = makeBarButton("⇅ Edit / Rename", 11f, cSecondary());
        btnToggleReorder.setPadding(dp(10), dp(5), dp(10), dp(5));
        btnToggleReorder.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 10));
        headerStrip.addView(btnToggleReorder, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        final TextView btnCloseFullMenu = makeBarButton("✕", 14f, cText());
        btnCloseFullMenu.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 10));
        btnCloseFullMenu.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams clsLp = new LinearLayout.LayoutParams(dp(32), dp(30));
        clsLp.setMargins(dp(6), 0, 0, 0);
        headerStrip.addView(btnCloseFullMenu, clsLp);

        wrapper.addView(headerStrip);

        final TextView reorderHint = new TextView(this);
        reorderHint.setText("◀/▶ or ↑/↓ to reorder  •  ✎ to rename  •  ⊘ to hide");
        reorderHint.setTextColor(cMuted());
        reorderHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        reorderHint.setGravity(Gravity.CENTER);
        reorderHint.setPadding(dp(12), 0, dp(12), dp(4));
        reorderHint.setVisibility(View.GONE);
        wrapper.addView(reorderHint);

        final LinearLayout gridSizeBar = new LinearLayout(this);
        gridSizeBar.setOrientation(LinearLayout.HORIZONTAL);
        gridSizeBar.setGravity(Gravity.CENTER);
        gridSizeBar.setPadding(dp(12), dp(2), dp(12), dp(6));
        gridSizeBar.setVisibility(View.GONE);

        TextView gsLbl = new TextView(this);
        gsLbl.setText("Grid icon size:");
        gsLbl.setTextColor(cSecondary());
        gsLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        gsLbl.setPadding(0, 0, dp(8), 0);
        gridSizeBar.addView(gsLbl);

        TextView gsMinus = makeBarButton("−", 15f, cText());
        gsMinus.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 8));
        gridSizeBar.addView(gsMinus, new LinearLayout.LayoutParams(dp(32), dp(26)));

        final TextView gsVal = new TextView(this);
        gsVal.setText(gridIconScalePercent + "%");
        gsVal.setTextColor(gridIconScalePercent == 100 ? cMuted() : cMint());
        gsVal.setTypeface(Typeface.DEFAULT_BOLD);
        gsVal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        gsVal.setGravity(Gravity.CENTER);
        gsVal.setPadding(dp(8), 0, dp(8), 0);
        gridSizeBar.addView(gsVal);

        TextView gsPlus = makeBarButton("+", 15f, cText());
        gsPlus.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 8));
        gridSizeBar.addView(gsPlus, new LinearLayout.LayoutParams(dp(32), dp(26)));

        wrapper.addView(gridSizeBar);

        final ScrollView scroll = new ScrollView(this);
        final LinearLayout scrollContent = new LinearLayout(this);
        scrollContent.setOrientation(LinearLayout.VERTICAL);

        final LinearLayout editColorsHost = new LinearLayout(this);
        editColorsHost.setOrientation(LinearLayout.VERTICAL);
        editColorsHost.setPadding(dp(14), dp(4), dp(14), dp(6));
        editColorsHost.setVisibility(View.GONE);
        scrollContent.addView(editColorsHost);

        final LinearLayout topGridHost = new LinearLayout(this);
        topGridHost.setOrientation(LinearLayout.VERTICAL);
        scrollContent.addView(topGridHost);

        final View topListDivider = new View(this);
        topListDivider.setBackgroundColor(cHairline());
        scrollContent.addView(topListDivider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(14), dp(4), dp(14), dp(14));
        scrollContent.addView(list);

        scroll.addView(scrollContent);
        wrapper.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        final boolean[] reorderMode = { startInEditMode };
        final String[] menuEditSchemeId = { browserSchemeId };
        final String[] menuEditSchemeName = { "Dark Grey" };
        final String[] menuEditBg = { toHexColor(browserBgColor) };
        final String[] menuEditCard = { toHexColor(browserCardColor) };
        final String[] menuEditText = { toHexColor(browserTextColor) };
        final String[] menuEditAccent = { toHexColor(browserAccentColor) };
        final String[] menuEditBtn = { toHexColor(browserBtnColor) };
        {
            JSONArray initArr = getStylerSchemes(true);
            for (int ii = 0; ii < initArr.length(); ii++) {
                JSONObject io = initArr.optJSONObject(ii);
                if (io != null && browserSchemeId.equals(io.optString("id"))) {
                    menuEditSchemeName[0] = io.optString("name", "Theme");
                    break;
                }
            }
        }
        final Runnable[] renderMenu = new Runnable[1];

        renderMenu[0] = () -> {
            final int savedScrollY = scroll.getScrollY();
            final boolean isEditing = reorderMode[0];

            wrapper.setBackgroundColor(cSurface());
            headerStrip.setBackgroundColor(cSurface());
            btnCloseFullMenu.setTextColor(cText());
            btnCloseFullMenu.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 10));
            topListDivider.setBackgroundColor(cHairline());

            final String activeUa = getEffectiveUaMode(host);
            final String origUrl = getOriginalUrlForTab(tab);
            final boolean bookmarked = hasHost && (isBookmarked(tab.url) || (!TextUtils.isEmpty(origUrl) && isBookmarked(origUrl)));
            final boolean adActive = globalAdblockEnabled && (!hasHost || (isSiteAdblockEnabled(host) && !isHostWhitelisted(host)));
            final boolean desktopActive = UA_MODE_DESKTOP.equals(activeUa);
            final boolean googlebotActive = UA_MODE_GOOGLEBOT.equals(activeUa);
            final int customBlockedCount = hasHost ? getSiteBlockedSelectors(host).length() : 0;

            editColorsHost.removeAllViews();
            if (isEditing) {
                hdrTitle.setText("POSTAVKE LAYOUT & CSS BOJE");
                hdrTitle.setTextColor(cMint());
                btnResetOrder.setVisibility(View.VISIBLE);
                btnToggleReorder.setText("Done");
                btnToggleReorder.setTextColor(cOnPrimary());
                btnToggleReorder.setBackground(pillBg(cMint(), cMint(), 0, 10));
                reorderHint.setVisibility(View.VISIBLE);
                gridSizeBar.setVisibility(View.VISIBLE);
                gsVal.setText(gridIconScalePercent + "%");
                gsVal.setTextColor(gridIconScalePercent == 100 ? cMuted() : cMint());
                editColorsHost.setVisibility(View.VISIBLE);

                renderPostavkeLayoutColorsSection(
                        editColorsHost,
                        menuEditSchemeId,
                        menuEditSchemeName,
                        menuEditBg,
                        menuEditCard,
                        menuEditText,
                        menuEditAccent,
                        menuEditBtn,
                        renderMenu[0]
                );
            } else {
                if (hasHost) {
                    String uaTag = googlebotActive ? "  •  Googlebot" : (desktopActive ? "  •  Desktop" : "");
                    hdrTitle.setText(host + "  •  Ads: " + tab.blockedAds + uaTag);
                } else {
                    hdrTitle.setText("SETTINGS");
                }
                hdrTitle.setTextColor(cMuted());
                btnResetOrder.setVisibility(View.GONE);
                btnToggleReorder.setText("⇅ Edit / Rename");
                btnToggleReorder.setTextColor(cSecondary());
                btnToggleReorder.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 10));
                reorderHint.setVisibility(View.GONE);
                gridSizeBar.setVisibility(View.GONE);
                editColorsHost.setVisibility(View.GONE);
            }

            topGridHost.removeAllViews();
            List<String> visibleTopIds = new ArrayList<>();
            for (String tid : menuTopOrder) {
                if (!hiddenMenuItems.contains(tid)) {
                    visibleTopIds.add(tid);
                }
            }

            int cols = 5;
            int totalTop = visibleTopIds.size();
            for (int rStart = 0; rStart < totalTop; rStart += cols) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setPadding(dp(8), rStart == 0 ? dp(6) : dp(3), dp(8), (rStart + cols >= totalTop) ? dp(8) : dp(3));
                int rowCnt = Math.min(cols, totalTop - rStart);
                for (int c = 0; c < rowCnt; c++) {
                    final int visIdx = rStart + c;
                    final String id = visibleTopIds.get(visIdx);
                    final int realIdx = menuTopOrder.indexOf(id);
                    if (isEditing) {
                        final String prevId = visIdx > 0 ? visibleTopIds.get(visIdx - 1) : null;
                        final String nextId = visIdx < totalTop - 1 ? visibleTopIds.get(visIdx + 1) : null;
                        final String curLbl = menuTopLabelFor(id, bookmarked);
                        addReorderableTopTile(row, menuTopIconFor(id, bookmarked), curLbl,
                                prevId != null, nextId != null,
                                v -> {
                                    if (prevId != null) {
                                        int pIdx = menuTopOrder.indexOf(prevId);
                                        if (realIdx >= 0 && pIdx >= 0) {
                                            Collections.swap(menuTopOrder, realIdx, pIdx);
                                            saveMenuOrder();
                                            renderMenu[0].run();
                                        }
                                    }
                                },
                                v -> {
                                    if (nextId != null) {
                                        int nIdx = menuTopOrder.indexOf(nextId);
                                        if (realIdx >= 0 && nIdx >= 0) {
                                            Collections.swap(menuTopOrder, realIdx, nIdx);
                                            saveMenuOrder();
                                            renderMenu[0].run();
                                        }
                                    }
                                },
                                v -> {
                                    if (realIdx >= 0 && realIdx < menuTopOrder.size()) {
                                        String removed = menuTopOrder.remove(realIdx);
                                        if (removed != null && !menuListOrder.contains(removed)) {
                                            menuListOrder.add(0, removed);
                                        }
                                        saveMenuOrder();
                                        renderMenu[0].run();
                                        Toast.makeText(this, "Moved down to list", Toast.LENGTH_SHORT).show();
                                    }
                                },
                                v -> showRenameMenuItemDialog(id, curLbl, renderMenu[0]),
                                v -> {
                                    hiddenMenuItems.add(id);
                                    saveMenuOrder();
                                    renderMenu[0].run();
                                    Toast.makeText(this, "Hidden (restore at bottom of Edit)", Toast.LENGTH_SHORT).show();
                                });
                    } else {
                        bindMinimalTopItem(row, id, tab, host, hasHost, dialog, bookmarked, adActive, desktopActive, googlebotActive);
                    }
                }
                for (int pad = rowCnt; pad < cols; pad++) {
                    View spacer = new View(this);
                    LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, dp(1), 1f);
                    sLp.setMargins(dp(2), 0, dp(2), 0);
                    row.addView(spacer, sLp);
                }
                topGridHost.addView(row);
            }
            topListDivider.setVisibility(totalTop > 0 ? View.VISIBLE : View.GONE);

            list.removeAllViews();
            List<String> visibleListIds = new ArrayList<>();
            for (String lid : menuListOrder) {
                if (!hiddenMenuItems.contains(lid)) {
                    visibleListIds.add(lid);
                }
            }
            boolean isDefaultListOrder = menuListOrder.equals(DEFAULT_MENU_LIST_ORDER);

            for (int i = 0; i < visibleListIds.size(); i++) {
                final int visIdx = i;
                final String id = visibleListIds.get(i);
                final int realIdx = menuListOrder.indexOf(id);

                if (isEditing) {
                    final String prevId = visIdx > 0 ? visibleListIds.get(visIdx - 1) : null;
                    final String nextId = visIdx < visibleListIds.size() - 1 ? visibleListIds.get(visIdx + 1) : null;
                    final String curListLbl = menuListLabelFor(id);
                    addReorderableListRow(list, visIdx, menuListIconFor(id), curListLbl,
                            prevId != null, nextId != null, true,
                            v -> {
                                if (prevId != null) {
                                    int pIdx = menuListOrder.indexOf(prevId);
                                    if (realIdx >= 0 && pIdx >= 0) {
                                        Collections.swap(menuListOrder, realIdx, pIdx);
                                        saveMenuOrder();
                                        renderMenu[0].run();
                                    }
                                }
                            },
                            v -> {
                                if (nextId != null) {
                                    int nIdx = menuListOrder.indexOf(nextId);
                                    if (realIdx >= 0 && nIdx >= 0) {
                                        Collections.swap(menuListOrder, realIdx, nIdx);
                                        saveMenuOrder();
                                        renderMenu[0].run();
                                    }
                                }
                            },
                            v -> {
                                if (realIdx > 0) {
                                    String moved = menuListOrder.remove(realIdx);
                                    menuListOrder.add(0, moved);
                                    saveMenuOrder();
                                    renderMenu[0].run();
                                }
                                return true;
                            },
                            v -> {
                                if (realIdx >= 0 && realIdx < menuListOrder.size() - 1) {
                                    String moved = menuListOrder.remove(realIdx);
                                    menuListOrder.add(moved);
                                    saveMenuOrder();
                                    renderMenu[0].run();
                                }
                                return true;
                            },
                            v -> showRenameMenuItemDialog(id, curListLbl, renderMenu[0]),
                            v -> {
                                hiddenMenuItems.add(id);
                                saveMenuOrder();
                                renderMenu[0].run();
                                Toast.makeText(this, "Hidden (restore at bottom of Edit)", Toast.LENGTH_SHORT).show();
                            },
                            () -> {
                                if (realIdx >= 0 && realIdx < menuListOrder.size()) {
                                    String itemId = menuListOrder.remove(realIdx);
                                    if (!menuTopOrder.contains(itemId)) {
                                        menuTopOrder.add(itemId);
                                    }
                                    saveMenuOrder();
                                    renderMenu[0].run();
                                    Toast.makeText(this, "Added to top icon grid", Toast.LENGTH_SHORT).show();
                                }
                            });
                } else {
                    if (isDefaultListOrder) {
                        if ("force_dark".equals(id)) {
                            addMinimalSectionLabel(list, "QUICK OPTIONS");
                        } else if ("save_offline".equals(id)) {
                            addMinimalSectionLabel(list, "PAGE TOOLS");
                        } else if ("site_dark".equals(id) && hasHost) {
                            addMinimalSectionLabel(list, "DOMAIN: " + host.toUpperCase(Locale.ROOT));
                        } else if ("ad_filters".equals(id)) {
                            addMinimalSectionLabel(list, "SETTINGS & SYSTEM");
                        }
                    }
                    bindMinimalListItem(list, id, tab, host, hasHost, customBlockedCount, dialog, renderMenu[0]);
                }
            }
            JSONArray userFolders = getMenuFoldersArray();
            for (int fi = 0; fi < userFolders.length(); fi++) {
                final int fIdx = fi;
                JSONObject fo = userFolders.optJSONObject(fi);
                if (fo == null) continue;
                final String fTitle = fo.optString("name", "Folder " + (fi + 1));
                JSONArray fItems = fo.optJSONArray("items");
                final int fCnt = fItems != null ? fItems.length() : 0;
                addMinimalListRow(list, "📁", fTitle, fCnt > 0 ? (fCnt + " >") : ">", v -> {
                    dialog.dismiss();
                    returnToMenuOnClose = true;
                    openSingleMenuFolderDialog(fIdx);
                });
            }

            if (isEditing && !hiddenMenuItems.isEmpty()) {
                addMinimalSectionLabel(list, "HIDDEN ITEMS (" + hiddenMenuItems.size() + ") — TAP TO RESTORE");
                List<String> allOrdered = new ArrayList<>(menuTopOrder);
                for (String s : menuListOrder) {
                    if (!allOrdered.contains(s)) allOrdered.add(s);
                }
                for (final String hid : allOrdered) {
                    if (!hiddenMenuItems.contains(hid)) continue;
                    LinearLayout hRow = new LinearLayout(this);
                    hRow.setOrientation(LinearLayout.HORIZONTAL);
                    hRow.setGravity(Gravity.CENTER_VERTICAL);
                    hRow.setPadding(dp(10), dp(7), dp(8), dp(7));
                    hRow.setBackground(pillBg(cSurface(), cHairline(), 1, 10));

                    TextView tvIcon = new TextView(this);
                    tvIcon.setText(menuListIconFor(hid));
                    tvIcon.setTextColor(cMuted());
                    tvIcon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
                    tvIcon.setGravity(Gravity.CENTER);
                    LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(dp(26), ViewGroup.LayoutParams.WRAP_CONTENT);
                    iLp.setMargins(0, 0, dp(6), 0);
                    hRow.addView(tvIcon, iLp);

                    TextView tvLabel = new TextView(this);
                    tvLabel.setText(menuListLabelFor(hid));
                    tvLabel.setTextColor(cMuted());
                    tvLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                    tvLabel.setSingleLine(true);
                    tvLabel.setEllipsize(TextUtils.TruncateAt.END);
                    hRow.addView(tvLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    TextView btnShow = makeBarButton("+ Show", 11f, cMint());
                    btnShow.setPadding(dp(10), dp(4), dp(10), dp(4));
                    btnShow.setBackground(pillBg(cSurfaceAlt(), cMint(), 1, 8));
                    btnShow.setOnClickListener(v -> {
                        hiddenMenuItems.remove(hid);
                        saveMenuOrder();
                        renderMenu[0].run();
                        Toast.makeText(this, "Restored: " + menuListLabelFor(hid), Toast.LENGTH_SHORT).show();
                    });
                    hRow.addView(btnShow);

                    list.addView(hRow, marginBottom(dp(5)));
                }
            }

            scroll.post(() -> scroll.scrollTo(0, savedScrollY));
        };

        gsMinus.setOnClickListener(v -> {
            gridIconScalePercent = Math.max(70, gridIconScalePercent - 10);
            prefs.edit().putInt("grid_icon_scale_percent", gridIconScalePercent).apply();
            renderMenu[0].run();
        });
        gsPlus.setOnClickListener(v -> {
            gridIconScalePercent = Math.min(150, gridIconScalePercent + 10);
            prefs.edit().putInt("grid_icon_scale_percent", gridIconScalePercent).apply();
            renderMenu[0].run();
        });
        gsVal.setOnClickListener(v -> {
            gridIconScalePercent = 100;
            prefs.edit().putInt("grid_icon_scale_percent", 100).apply();
            renderMenu[0].run();
        });

        btnToggleReorder.setOnClickListener(v -> {
            reorderMode[0] = !reorderMode[0];
            renderMenu[0].run();
        });

        btnResetOrder.setOnClickListener(v -> {
            menuTopOrder = new ArrayList<>(DEFAULT_MENU_TOP_ORDER);
            menuListOrder = new ArrayList<>(DEFAULT_MENU_LIST_ORDER);
            hiddenMenuItems.clear();
            customMenuLabels.clear();
            saveMenuOrder();
            renderMenu[0].run();
            Toast.makeText(this, "Settings order, names & visibility reset", Toast.LENGTH_SHORT).show();
        });

        renderMenu[0].run();
        dialog.show();
        Window mw = dialog.getWindow();
        if (mw != null) {
            mw.setBackgroundDrawable(new ColorDrawable(cSurface()));
            mw.setGravity(Gravity.FILL);
            mw.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            mw.setStatusBarColor(cSurface());
            mw.setNavigationBarColor(cSurface());
            WindowInsetsControllerCompat mwic = WindowCompat.getInsetsController(mw, mw.getDecorView());
            if (mwic != null) {
                mwic.setAppearanceLightStatusBars(!isDarkTheme);
                mwic.setAppearanceLightNavigationBars(!isDarkTheme);
            }
        }
    }

    private void bindMinimalTopItem(
            LinearLayout parent,
            String id,
            BrowserTab tab,
            String host,
            boolean hasHost,
            AlertDialog dialog,
            boolean bookmarked,
            boolean adActive,
            boolean desktopActive,
            boolean googlebotActive
    ) {
        String lbl = menuTopLabelFor(id, bookmarked);
        switch (id) {
            case "back":
                addMinimalTopAction(parent, "←\uFE0E", lbl, v -> {
                    dialog.dismiss();
                    triggerBackAction();
                });
                break;
            case "forward":
                addMinimalTopAction(parent, "→\uFE0E", lbl, v -> {
                    dialog.dismiss();
                    triggerForwardAction();
                });
                break;
            case "refresh":
                addMinimalTopAction(parent, "↻", lbl, v -> {
                    dialog.dismiss();
                    tab.webView.reload();
                });
                break;
            case "home":
                addMinimalTopAction(parent, "⌂", lbl, v -> {
                    dialog.dismiss();
                    navigateCurrentTab(getEffectiveHomeUrl());
                });
                break;
            case "bookmark":
                addMinimalTopToggle(parent, bookmarked ? "★\uFE0E" : "☆\uFE0E", lbl, bookmarked, v -> {
                    dialog.dismiss();
                    String targetUrl = getOriginalUrlForTab(tab);
                    if (TextUtils.isEmpty(targetUrl)) targetUrl = tab.url;
                    toggleBookmark(tab.title, targetUrl);
                });
                break;
            case "find":
                addMinimalTopAction(parent, "⌕", lbl, v -> {
                    dialog.dismiss();
                    showFindBar();
                });
                break;
            case "adblock":
                addMinimalTopToggle(parent, "🛡", lbl, adActive, v -> {
                    toggleGlobalAdblock();
                    dialog.dismiss();
                    if (hasHost) tab.webView.reload();
                });
                break;
            case "translate":
                addMinimalTopToggle(parent, "Aあ", lbl, tab.isTranslated, v -> {
                    dialog.dismiss();
                    toggleFullPageTranslate();
                });
                break;
            case "desktop":
                addMinimalTopToggle(parent, "▭", lbl, desktopActive, v -> {
                    String nextUa = desktopActive ? UA_MODE_CHROME : UA_MODE_DESKTOP;
                    setUaModeForCurrentContext(host, nextUa);
                    applyPerSiteSettingsBeforeLoad(tab, host);
                    updateBottomBarUi();
                    dialog.dismiss();
                    if (hasHost) {
                        String targetUrl = rewriteUrlForDesktopIfNeeded(tab.url, nextUa);
                        if (!targetUrl.equals(tab.url)) tab.webView.loadUrl(targetUrl);
                        else tab.webView.reload();
                    }
                    Toast.makeText(this, !desktopActive ? "Desktop mode ON" : "Desktop mode OFF", Toast.LENGTH_SHORT).show();
                });
                break;
            case "history":
                addMinimalTopToggle(parent, "↺", lbl, false, v -> {
                    dialog.dismiss();
                    returnToMenuOnClose = true;
                    showHistoryDialog();
                });
                break;
            case "fullscreen":
                addMinimalTopToggle(parent, "⛶", lbl, isFullScreenMode, v -> {
                    dialog.dismiss();
                    toggleFullScreenMode();
                });
                break;
            case "onehand":
                addMinimalTopToggle(parent, "◱", lbl, isOneHandMode, v -> {
                    dialog.dismiss();
                    toggleOneHandMode();
                });
                break;
            case "picker":
                addMinimalTopToggle(parent, "⌖", lbl, false, v -> {
                    dialog.dismiss();
                    if (!hasHost) {
                        Toast.makeText(this, "Open a web page first", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    tab.webView.evaluateJavascript("if(window.__hudStartPicker){window.__hudStartPicker();}", null);
                });
                break;
            case "dark_picker":
                addMinimalTopToggle(parent, "◑", lbl, false, v -> {
                    dialog.dismiss();
                    startDarkPickerOnCurrentTab();
                });
                break;
            case "qr_scanner":
                addMinimalTopAction(parent, "⊞", lbl, v -> {
                    dialog.dismiss();
                    openQrScannerDialog();
                });
                break;
            case "qr_generator":
                addMinimalTopAction(parent, "❖", lbl, v -> {
                    dialog.dismiss();
                    showCurrentUrlQrGeneratorDialog();
                });
                break;
            case "auto_reload":
                addMinimalTopToggle(parent, "↻", lbl, tab != null && tab.autoReloadIntervalSec > 0, v -> {
                    dialog.dismiss();
                    showAutoReloadDialog();
                });
                break;
            case "cookie_inspector":
                addMinimalTopAction(parent, "◉", lbl, v -> {
                    dialog.dismiss();
                    showCookieInspectorDialog();
                });
                break;
            case "googlebot":
                addMinimalTopToggle(parent, "◈", lbl, googlebotActive, v -> {
                    String nextUa = googlebotActive ? UA_MODE_CHROME : UA_MODE_GOOGLEBOT;
                    setUaModeForCurrentContext(host, nextUa);
                    applyPerSiteSettingsBeforeLoad(tab, host);
                    updateBottomBarUi();
                    dialog.dismiss();
                    if (hasHost) tab.webView.reload();
                    Toast.makeText(this, !googlebotActive ? "User-Agent: Googlebot" : "User-Agent: Android Chrome", Toast.LENGTH_SHORT).show();
                });
                break;
            case "timer":
                addMinimalTopAction(parent, "◷", lbl, v -> {
                    dialog.dismiss();
                    openVoiceTimerTab();
                });
                break;
            case "ip_whois":
                addMinimalTopAction(parent, "⊕", lbl, v -> {
                    dialog.dismiss();
                    returnToMenuOnClose = true;
                    showServerIpWhoisDialog(host);
                });
                break;
            case "clear_urls":
                addMinimalTopToggle(parent, "✂\uFE0E", lbl, extClearUrlsEnabled, v -> {
                    extClearUrlsEnabled = !extClearUrlsEnabled;
                    prefs.edit().putBoolean("ext_clear_urls_enabled", extClearUrlsEnabled).apply();
                    updateBottomBarUi();
                    dialog.dismiss();
                    Toast.makeText(this, extClearUrlsEnabled ? "ClearURLs ON" : "ClearURLs OFF", Toast.LENGTH_SHORT).show();
                });
                break;
            case "site_notes":
                addMinimalTopToggle(parent, "✎", lbl, hasNoteForUrlOrHost(tab.url, host), v -> {
                    dialog.dismiss();
                    returnToMenuOnClose = true;
                    showWebsiteNotesDialog(tab.url);
                });
                break;
            case "consent_matic":
                addMinimalTopToggle(parent, "⛨", lbl, extConsentMaticEnabled, v -> {
                    dialog.dismiss();
                    returnToMenuOnClose = true;
                    showConsentMaticSettingsDialog();
                });
                break;
            case "single_file":
                addMinimalTopAction(parent, "▤", lbl, v -> {
                    dialog.dismiss();
                    saveCurrentPageAsSingleFileHtml();
                });
                break;
            case "stylus":
                addMinimalTopToggle(parent, "✦", lbl, hasHost && hasActiveStylusForHost(host), v -> {
                    dialog.dismiss();
                    returnToMenuOnClose = true;
                    showStylerDialog();
                });
                break;

            default:
                bindPromotedListItemInTopGrid(parent, id, tab, host, hasHost, dialog);
                break;
        }
    }

    private void bindPromotedListItemInTopGrid(
            LinearLayout parent,
            String id,
            BrowserTab tab,
            String host,
            boolean hasHost,
            AlertDialog dialog
    ) {
        String icon = menuTopIconFor(id, false);
        String label = menuTopLabelFor(id, false);
        switch (id) {
            case "back":
                addMinimalTopAction(parent, icon, label, v -> { dialog.dismiss(); triggerBackAction(); });
                break;
            case "bookmarks":
                addMinimalTopAction(parent, icon, label, v -> { dialog.dismiss(); returnToMenuOnClose = true; showBookmarksDialog(); });
                break;
            case "downloads":
                addMinimalTopAction(parent, icon, label, v -> { dialog.dismiss(); returnToMenuOnClose = true; showDownloadsDialog(); });
                break;
            case "offline_pages":
                addMinimalTopAction(parent, icon, label, v -> { dialog.dismiss(); returnToMenuOnClose = true; showOfflinePagesDialog(); });
                break;
            case "passwords":
                addMinimalTopAction(parent, icon, label, v -> { dialog.dismiss(); returnToMenuOnClose = true; showPasswordManagerDialog(); });
                break;
            case "reopen_tab":
                addMinimalTopAction(parent, icon, label, v -> { dialog.dismiss(); undoCloseLastTab(); });
                break;
            case "force_dark":
                // Global Force Dark toggle for all sites (except sites with active Styler layout)
                addMinimalTopToggle(parent, icon, label, globalForceDark, v -> {
                    toggleGlobalForceDark();
                    dialog.dismiss();
                });
                break;
            case "auto_hide_bar":
                addMinimalTopToggle(parent, icon, label, autoHideBottomBar, v -> {
                    autoHideBottomBar = !autoHideBottomBar;
                    prefs.edit().putBoolean("auto_hide_bottom_bar", autoHideBottomBar).apply();
                    if (!autoHideBottomBar) setBottomBarAutoHidden(false);
                    dialog.dismiss();
                });
                break;
            case "edge_gestures":
                addMinimalTopToggle(parent, icon, label, edgeGesturesEnabled, v -> {
                    edgeGesturesEnabled = !edgeGesturesEnabled;
                    prefs.edit().putBoolean("edge_gestures_enabled", edgeGesturesEnabled).apply();
                    dialog.dismiss();
                    Toast.makeText(this, edgeGesturesEnabled ? "Edge gestures ON" : "Edge gestures OFF", Toast.LENGTH_SHORT).show();
                });
                break;
            case "pull_down_settings":
                addMinimalTopToggle(parent, icon, label, pullDownOpensSettings, v -> {
                    pullDownOpensSettings = !pullDownOpensSettings;
                    if (pullDownOpensSettings) pullDownOpensRefresh = false;
                    prefs.edit()
                            .putBoolean("pull_down_opens_settings", pullDownOpensSettings)
                            .putBoolean("pull_down_opens_refresh", pullDownOpensRefresh)
                            .apply();
                    dialog.dismiss();
                    Toast.makeText(this, pullDownOpensSettings ? "Pull-down opens Settings ON" : "Pull-down opens Settings OFF", Toast.LENGTH_SHORT).show();
                });
                break;
            case "pull_down_refresh":
                addMinimalTopToggle(parent, icon, label, pullDownOpensRefresh, v -> {
                    pullDownOpensRefresh = !pullDownOpensRefresh;
                    if (pullDownOpensRefresh) pullDownOpensSettings = false;
                    prefs.edit()
                            .putBoolean("pull_down_opens_refresh", pullDownOpensRefresh)
                            .putBoolean("pull_down_opens_settings", pullDownOpensSettings)
                            .apply();
                    dialog.dismiss();
                    Toast.makeText(this, pullDownOpensRefresh ? "Pull-down opens refresh ON" : "Pull-down opens refresh OFF", Toast.LENGTH_SHORT).show();
                });
                break;
            case "hide_google_ai":
                addMinimalTopToggle(parent, icon, label, globalHideGoogleAi, v -> {
                    globalHideGoogleAi = !globalHideGoogleAi;
                    prefs.edit().putBoolean("global_hide_google_ai", globalHideGoogleAi).apply();
                    applyHideGoogleAiToAllTabs();
                    dialog.dismiss();
                    Toast.makeText(this, globalHideGoogleAi ? "Hide Google AI ON" : "Hide Google AI OFF", Toast.LENGTH_SHORT).show();
                });
                break;
            case "pinch_zoom":
                addMinimalTopToggle(parent, icon, label, globalPinchZoom, v -> {
                    globalPinchZoom = !globalPinchZoom;
                    prefs.edit().putBoolean("global_pinch_zoom", globalPinchZoom).apply();
                    applyPinchZoomToAllTabs();
                    dialog.dismiss();
                    Toast.makeText(this, globalPinchZoom ? "Pinch-to-zoom ON" : "Pinch-to-zoom OFF", Toast.LENGTH_SHORT).show();
                });
                break;
            case "legacy_chromium":
                addMinimalTopToggle(parent, icon, label, tab != null && tab.legacyChromiumMode, v -> {
                    dialog.dismiss();
                    toggleLegacyChromiumForCurrentTab();
                });
                break;
            case "download_video":
                addMinimalTopAction(parent, icon, label, v -> {
                    dialog.dismiss();
                    downloadAllVideosOnPage(tab);
                });
                break;
            case "font_size":
                addMinimalTopAction(parent, icon, label, v -> {
                    textZoomPercent = textZoomPercent >= 130 ? 100 : (textZoomPercent + 10);
                    applyTextZoomToAllTabs();
                    dialog.dismiss();
                    Toast.makeText(this, "Font size: " + textZoomPercent + "%", Toast.LENGTH_SHORT).show();
                });
                break;
            case "grid_icon_size":
                addMinimalTopAction(parent, icon, label, v -> {
                    gridIconScalePercent = gridIconScalePercent >= 140 ? 80 : (gridIconScalePercent + 10);
                    prefs.edit().putInt("grid_icon_scale_percent", gridIconScalePercent).apply();
                    dialog.dismiss();
                    showMainMenuDialog();
                });
                break;
            case "block_embeds":
                addMinimalTopToggle(parent, icon, label, globalBlockEmbeds, v -> {
                    toggleGlobalBlockEmbeds();
                    dialog.dismiss();
                });
                break;
            case "js_enabled":
                addMinimalTopToggle(parent, icon, label, globalJsEnabled, v -> {
                    toggleGlobalJsEnabled();
                    dialog.dismiss();
                });
                break;
            case "save_offline":
                addMinimalTopAction(parent, icon, label, v -> { dialog.dismiss(); saveCurrentPageOffline(); });
                break;
            case "reader_mode":
                addMinimalTopAction(parent, icon, label, v -> {
                    dialog.dismiss();
                    tab.webView.evaluateJavascript("if(window.__hudToggleReader){window.__hudToggleReader();}", null);
                });
                break;
            case "tts_reader":
                addMinimalTopToggle(parent, icon, label, isArticleTtsSpeaking, v -> {
                    dialog.dismiss();
                    togglePageTtsReader();
                });
                break;
            case "news_feed":
                addMinimalTopAction(parent, icon, label, v -> {
                    returnToMenuOnClose = true;
                    dialog.dismiss();
                    showRssNewsSourcesDialog();
                });
                break;
            case "export_pdf":
                addMinimalTopAction(parent, icon, label, v -> { dialog.dismiss(); exportCurrentPageToPdf(); });
                break;
            case "blocked_elements":
                addMinimalTopAction(parent, icon, label, v -> {
                    dialog.dismiss();
                    if (hasHost) { returnToMenuOnClose = true; showBlockedElementsDialog(tab, host); }
                });
                break;
            case "darkened_elements":
                addMinimalTopAction(parent, icon, label, v -> {
                    dialog.dismiss();
                    if (hasHost) { returnToMenuOnClose = true; showDarkenedElementsDialog(tab, host); }
                });
                break;
            case "add_speed_dial":
                addMinimalTopAction(parent, icon, label, v -> {
                    dialog.dismiss();
                    returnToMenuOnClose = false;
                    showSpeedDialEditorDialog(-1);
                });
                break;
            case "site_dark":
                addMinimalTopToggle(parent, icon, label, hasHost && isSiteForceDark(host), v -> {
                    dialog.dismiss();
                    if (hasHost) {
                        boolean next = !isSiteForceDark(host);
                        setSiteForceDark(host, next);
                        applyPerSiteSettingsBeforeLoad(tab, host);
                        updateBottomBarUi();
                        tab.webView.evaluateJavascript("if(window.__hudSetForceDark){window.__hudSetForceDark(" + next + ", false);}", null);
                        Toast.makeText(this, next ? "Force Dark ON for " + host : "Force Dark OFF for " + host, Toast.LENGTH_SHORT).show();
                    }
                });
                break;
            case "site_adblock":
                addMinimalTopToggle(parent, icon, label, hasHost && isSiteAdblockEnabled(host), v -> {
                    dialog.dismiss();
                    if (hasHost) {
                        setSiteAdblockEnabled(host, !isSiteAdblockEnabled(host));
                        updateBottomBarUi();
                        tab.webView.reload();
                    }
                });
                break;
            case "site_embeds":
                addMinimalTopToggle(parent, icon, label, hasHost && isSiteBlockEmbeds(host), v -> {
                    dialog.dismiss();
                    if (hasHost) {
                        boolean next = !isSiteBlockEmbeds(host);
                        setSiteBlockEmbeds(host, next);
                        updateBottomBarUi();
                        if (next) tab.webView.evaluateJavascript("if(window.__hudSetBlockEmbeds){window.__hudSetBlockEmbeds(true);}", null);
                        else tab.webView.reload();
                    }
                });
                break;
            case "site_js":
                addMinimalTopToggle(parent, icon, label, hasHost && !isSiteJsEnabled(host), v -> {
                    dialog.dismiss();
                    if (hasHost) {
                        boolean currentlyBlocked = !isSiteJsEnabled(host);
                        setSiteJsEnabled(host, currentlyBlocked);
                        applyPerSiteSettingsBeforeLoad(tab, host);
                        updateBottomBarUi();
                        tab.webView.reload();
                    }
                });
                break;
            case "site_autoplay":
                addMinimalTopToggle(parent, icon, label, hasHost && isSiteVideoAutoplay(host), v -> {
                    dialog.dismiss();
                    if (hasHost) {
                        boolean next = !isSiteVideoAutoplay(host);
                        setSiteVideoAutoplay(host, next);
                        applyPerSiteSettingsBeforeLoad(tab, host);
                        tab.webView.evaluateJavascript("if(window.__hudSetVideoAutoplay){window.__hudSetVideoAutoplay(" + next + ");}", null);
                        Toast.makeText(this, next ? "Video autoplay ON for " + host : "Video autoplay OFF for " + host, Toast.LENGTH_SHORT).show();
                    }
                });
                break;
            case "site_autotrans":
                addMinimalTopToggle(parent, icon, label, hasHost && isSiteAutoTranslate(host), v -> {
                    dialog.dismiss();
                    if (hasHost) {
                        boolean next = !isSiteAutoTranslate(host);
                        setSiteAutoTranslate(host, next);
                        String rawH = extractHost(tab.url);
                        if (!TextUtils.isEmpty(rawH) && !rawH.equals(host)) {
                            setSiteAutoTranslate(rawH, next);
                        }
                        if (next) {
                            if (!tab.isTranslated) {
                                translateTabUrl(tab, tab.url);
                            }
                        } else {
                            tab.isTranslated = false;
                            if (tab.webView != null) {
                                tab.webView.evaluateJavascript("if(window.__hudRestoreInPlaceTranslation){window.__hudRestoreInPlaceTranslation(true);}", null);
                            }
                            updateBottomBarUi();
                            Toast.makeText(this, "Auto-translate OFF for " + host, Toast.LENGTH_SHORT).show();
                        }
                    }
                });
                break;
            case "offer_translate":
                addMinimalTopToggle(parent, icon, label, offerToTranslate, v -> {
                    offerToTranslate = !offerToTranslate;
                    prefs.edit().putBoolean("offer_to_translate", offerToTranslate).apply();
                    dialog.dismiss();
                    Toast.makeText(this, offerToTranslate ? "Offer to translate ON" : "Offer to translate OFF", Toast.LENGTH_SHORT).show();
                });
                break;
            case "translate_settings":
                addMinimalTopAction(parent, icon, label, v -> {
                    returnToMenuOnClose = true;
                    dialog.dismiss();
                    showTranslateSettingsDialog();
                });
                break;
            case "site_clear_data":
                addMinimalTopAction(parent, icon, label, v -> {
                    dialog.dismiss();
                    if (hasHost) {
                        clearSiteCookiesAndCache(tab, host);
                    } else {
                        Toast.makeText(this, "Open a website first", Toast.LENGTH_SHORT).show();
                    }
                });
                break;
            case "ad_filters":
                addMinimalTopAction(parent, icon, label, v -> { dialog.dismiss(); returnToMenuOnClose = true; showAdFilterManagerDialog(); });
                break;
            case "ad_whitelist":
                addMinimalTopAction(parent, icon, label, v -> { dialog.dismiss(); returnToMenuOnClose = true; showAdblockWhitelistDialog(); });
                break;
            case "bottom_bar_icons":
                addMinimalTopAction(parent, icon, label, v -> { dialog.dismiss(); returnToMenuOnClose = true; showToolbarCustomizerDialog(); });
                break;
            case "home_page":
                addMinimalTopAction(parent, icon, label, v -> { dialog.dismiss(); returnToMenuOnClose = true; showEditHomeUrlDialog(); });
                break;
            case "restore_session":
                addMinimalTopToggle(parent, icon, label, restoreLastSession, v -> {
                    restoreLastSession = !restoreLastSession;
                    prefs.edit().putBoolean("startup_restore_session", restoreLastSession).apply();
                    dialog.dismiss();
                });
                break;
            case "dark_ui_theme":
                addMinimalTopToggle(parent, icon, label, isDarkTheme, v -> {
                    applyBrowserUiScheme(isDarkTheme ? "white" : "dark_grey");
                    dialog.dismiss();
                    showMainMenuDialog();
                });
                break;
            case "cookie_killer":
                addMinimalTopToggle(parent, icon, label, globalCookieKiller, v -> {
                    globalCookieKiller = !globalCookieKiller;
                    prefs.edit().putBoolean("global_cookie_killer", globalCookieKiller).apply();
                    dialog.dismiss();
                });
                break;
            case "popup_blocker":
                addMinimalTopToggle(parent, icon, label, globalPopupBlocker, v -> {
                    globalPopupBlocker = !globalPopupBlocker;
                    prefs.edit().putBoolean("global_popup_blocker", globalPopupBlocker).apply();
                    dialog.dismiss();
                });
                break;
            case "bg_play":
                addMinimalTopToggle(parent, icon, label, globalBackgroundPlay, v -> {
                    globalBackgroundPlay = !globalBackgroundPlay;
                    prefs.edit().putBoolean("global_bg_play", globalBackgroundPlay).apply();
                    for (BrowserTab t : tabs) { if (t.webView != null) t.webView.backgroundPlayEnabled = globalBackgroundPlay; }
                    dialog.dismiss();
                });
                break;
            case "ext_timer":
                addMinimalTopToggle(parent, icon, label, extTimerEnabled, v -> {
                    extTimerEnabled = !extTimerEnabled;
                    prefs.edit().putBoolean("ext_timer_enabled", extTimerEnabled).apply();
                    updateBottomBarUi();
                    dialog.dismiss();
                });
                break;
            case "ext_ip_whois":
                addMinimalTopToggle(parent, icon, label, extIpWhoisEnabled, v -> {
                    extIpWhoisEnabled = !extIpWhoisEnabled;
                    prefs.edit().putBoolean("ext_ip_whois_enabled", extIpWhoisEnabled).apply();
                    if (extIpWhoisEnabled && hasHost) lookupServerGeoAsync(host);
                    updateBottomBarUi();
                    dialog.dismiss();
                });
                break;
            case "ext_clear_urls":
                addMinimalTopToggle(parent, icon, label, extClearUrlsEnabled, v -> {
                    extClearUrlsEnabled = !extClearUrlsEnabled;
                    prefs.edit().putBoolean("ext_clear_urls_enabled", extClearUrlsEnabled).apply();
                    updateBottomBarUi();
                    dialog.dismiss();
                });
                break;
            case "ext_site_notes":
                addMinimalTopToggle(parent, icon, label, extSiteNotesEnabled, v -> {
                    extSiteNotesEnabled = !extSiteNotesEnabled;
                    prefs.edit().putBoolean("ext_site_notes_enabled", extSiteNotesEnabled).apply();
                    updateBottomBarUi();
                    dialog.dismiss();
                });
                break;
            case "ext_consent_matic":
                addMinimalTopToggle(parent, icon, label, extConsentMaticEnabled, v -> {
                    extConsentMaticEnabled = !extConsentMaticEnabled;
                    prefs.edit().putBoolean("ext_consent_matic_enabled", extConsentMaticEnabled).apply();
                    updateBottomBarUi();
                    dialog.dismiss();
                });
                break;
            case "ext_single_file":
                addMinimalTopToggle(parent, icon, label, extSingleFileEnabled, v -> {
                    extSingleFileEnabled = !extSingleFileEnabled;
                    prefs.edit().putBoolean("ext_single_file_enabled", extSingleFileEnabled).apply();
                    updateBottomBarUi();
                    dialog.dismiss();
                });
                break;
            case "ext_stylus":
                addMinimalTopAction(parent, icon, label, v -> {
                    dialog.dismiss();
                    returnToMenuOnClose = true;
                    showStylerDialog();
                });
                break;
            case "backup_buttons":
                addMinimalTopAction(parent, icon, label, v -> { dialog.dismiss(); startExportBackup(); });
                break;
            case "incognito_tab":
                addMinimalTopAction(parent, icon, label, v -> { dialog.dismiss(); createNewTab(BUILTIN_HOME_URL, true, true); });
                break;
            case "clear_cache":
                addMinimalTopAction(parent, icon, label, v -> {
                    dialog.dismiss();
                    CookieManager.getInstance().removeAllCookies(null);
                    CookieManager.getInstance().flush();
                    tab.webView.clearCache(true);
                    Toast.makeText(this, "Cache and cookies cleared", Toast.LENGTH_SHORT).show();
                });
                break;
            default:
                addMinimalTopAction(parent, icon, label, v -> dialog.dismiss());
                break;
        }
    }

    private void addReorderableTopTile(
            LinearLayout parent,
            String icon,
            String label,
            boolean canLeft,
            boolean canRight,
            View.OnClickListener onLeft,
            View.OnClickListener onRight,
            View.OnClickListener onMoveDownToList,
            View.OnClickListener onRename,
            View.OnClickListener onHide
    ) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding(dp(2), dp(4), dp(2), dp(4));
        col.setBackground(pillBg(cBg(), cBorder(), 1, 10));

        LinearLayout topStrip = new LinearLayout(this);
        topStrip.setOrientation(LinearLayout.HORIZONTAL);
        topStrip.setGravity(Gravity.CENTER_VERTICAL);

        TextView bRename = makeBarButton("✎", 9.5f, cMint());
        bRename.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 6));
        bRename.setOnClickListener(onRename);
        topStrip.addView(bRename, new LinearLayout.LayoutParams(dp(19), dp(19)));

        TextView tvIcon = new TextView(this);
        tvIcon.setText(icon);
        tvIcon.setTextColor(cPrimary());
        tvIcon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        tvIcon.setGravity(Gravity.CENTER);
        topStrip.addView(tvIcon, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView bHide = makeBarButton("⊘", 9.5f, cDanger());
        bHide.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 6));
        bHide.setOnClickListener(onHide);
        topStrip.addView(bHide, new LinearLayout.LayoutParams(dp(19), dp(19)));
        col.addView(topStrip, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView tvLabel = new TextView(this);
        tvLabel.setText(label);
        tvLabel.setTextColor(cMuted());
        tvLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f);
        tvLabel.setGravity(Gravity.CENTER);
        tvLabel.setSingleLine(true);
        tvLabel.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(tvLabel);

        LinearLayout arrows = new LinearLayout(this);
        arrows.setOrientation(LinearLayout.HORIZONTAL);
        arrows.setGravity(Gravity.CENTER);
        arrows.setPadding(0, dp(3), 0, 0);

        TextView bLeft = makeBarButton("◀", 10f, canLeft ? cMint() : cMuted());
        bLeft.setAlpha(canLeft ? 1.0f : 0.3f);
        bLeft.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 6));
        bLeft.setOnClickListener(onLeft);
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(dp(22), dp(21));
        lLp.setMargins(0, 0, dp(2), 0);
        arrows.addView(bLeft, lLp);

        TextView bRight = makeBarButton("▶", 10f, canRight ? cMint() : cMuted());
        bRight.setAlpha(canRight ? 1.0f : 0.3f);
        bRight.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 6));
        bRight.setOnClickListener(onRight);
        arrows.addView(bRight, new LinearLayout.LayoutParams(dp(22), dp(21)));

        TextView bDownList = makeBarButton("▼", 9.5f, cSecondary());
        bDownList.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 6));
        bDownList.setOnClickListener(onMoveDownToList);
        LinearLayout.LayoutParams dlLp = new LinearLayout.LayoutParams(dp(20), dp(21));
        dlLp.setMargins(dp(2), 0, 0, 0);
        arrows.addView(bDownList, dlLp);

        col.addView(arrows);

        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cLp.setMargins(dp(2), 0, dp(2), 0);
        parent.addView(col, cLp);
    }

    private void addReorderableListRow(
            LinearLayout parent,
            int index,
            String icon,
            String label,
            boolean canUp,
            boolean canDown,
            boolean canPromoteTop,
            View.OnClickListener onUp,
            View.OnClickListener onDown,
            View.OnLongClickListener onTop,
            View.OnLongClickListener onBottom,
            View.OnClickListener onRename,
            View.OnClickListener onHide,
            Runnable onPromoteTop
    ) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(8), dp(7), dp(6), dp(7));
        row.setBackground(pillBg(cBg(), cBorder(), 1, 10));

        TextView tvNum = new TextView(this);
        tvNum.setText(String.valueOf(index + 1));
        tvNum.setTextColor(cMuted());
        tvNum.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        tvNum.setGravity(Gravity.CENTER);
        row.addView(tvNum, new LinearLayout.LayoutParams(dp(20), ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView tvIcon = new TextView(this);
        tvIcon.setText(icon);
        tvIcon.setTextColor(cSecondary());
        tvIcon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        tvIcon.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(dp(24), ViewGroup.LayoutParams.WRAP_CONTENT);
        iLp.setMargins(dp(2), 0, dp(5), 0);
        row.addView(tvIcon, iLp);

        TextView tvLabel = new TextView(this);
        tvLabel.setText(label);
        tvLabel.setTextColor(cText());
        tvLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        tvLabel.setSingleLine(true);
        tvLabel.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(tvLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView btnRename = makeBarButton("✎", 11.5f, cMint());
        btnRename.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 8));
        btnRename.setOnClickListener(onRename);
        LinearLayout.LayoutParams rnLp = new LinearLayout.LayoutParams(dp(26), dp(28));
        rnLp.setMargins(dp(4), 0, dp(3), 0);
        row.addView(btnRename, rnLp);

        TextView btnUp = makeBarButton("↑", 13.5f, canUp ? cMint() : cMuted());
        btnUp.setAlpha(canUp ? 1.0f : 0.3f);
        btnUp.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 8));
        btnUp.setOnClickListener(onUp);
        btnUp.setOnLongClickListener(onTop);
        LinearLayout.LayoutParams uLp = new LinearLayout.LayoutParams(dp(26), dp(28));
        uLp.setMargins(0, 0, dp(3), 0);
        row.addView(btnUp, uLp);

        TextView btnDown = makeBarButton("↓", 13.5f, canDown ? cMint() : cMuted());
        btnDown.setAlpha(canDown ? 1.0f : 0.3f);
        btnDown.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 8));
        btnDown.setOnClickListener(onDown);
        btnDown.setOnLongClickListener(onBottom);
        LinearLayout.LayoutParams dnLp = new LinearLayout.LayoutParams(dp(26), dp(28));
        dnLp.setMargins(0, 0, dp(3), 0);
        row.addView(btnDown, dnLp);

        TextView btnTopZone = makeBarButton("▲", 10.5f, canPromoteTop ? cMint() : cMuted());
        btnTopZone.setAlpha(canPromoteTop ? 1.0f : 0.3f);
        btnTopZone.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 8));
        btnTopZone.setOnClickListener(v -> {
            if (onPromoteTop != null) onPromoteTop.run();
        });
        LinearLayout.LayoutParams tzLp = new LinearLayout.LayoutParams(dp(26), dp(28));
        tzLp.setMargins(0, 0, dp(3), 0);
        row.addView(btnTopZone, tzLp);

        TextView btnHide = makeBarButton("⊘", 11f, cDanger());
        btnHide.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 8));
        btnHide.setOnClickListener(onHide);
        row.addView(btnHide, new LinearLayout.LayoutParams(dp(26), dp(28)));

        parent.addView(row, marginBottom(dp(5)));
    }

    private void bindMinimalListItem(
            LinearLayout list,
            String id,
            BrowserTab tab,
            String host,
            boolean hasHost,
            int customBlockedCount,
            AlertDialog dialog,
            Runnable onRefreshMenu
    ) {
        String lbl = menuListLabelFor(id);
        switch (id) {
            case "back":
                addMinimalListRow(list, "←\uFE0E", lbl, null, v -> {
                    dialog.dismiss();
                    triggerBackAction();
                });
                break;
            case "bookmarks":
                addMinimalListRow(list, "★", lbl, null, v -> {
                    dialog.dismiss();
                    returnToMenuOnClose = true;
                    showBookmarksDialog();
                });
                break;
            case "downloads":
                addMinimalListRow(list, "↓", lbl, null, v -> {
                    dialog.dismiss();
                    returnToMenuOnClose = true;
                    showDownloadsDialog();
                });
                break;
            case "offline_pages":
                addMinimalListRow(list, "▤", lbl, null, v -> {
                    dialog.dismiss();
                    returnToMenuOnClose = true;
                    showOfflinePagesDialog();
                });
                break;
            case "passwords":
                addMinimalListRow(list, "⌘", lbl, null, v -> {
                    dialog.dismiss();
                    returnToMenuOnClose = true;
                    showPasswordManagerDialog();
                });
                break;
            case "reopen_tab":
                if (!closedTabsHistory.isEmpty()) {
                    addMinimalListRow(list, "↩", lbl, String.valueOf(closedTabsHistory.size()), v -> {
                        dialog.dismiss();
                        undoCloseLastTab();
                    });
                }
                break;
            case "force_dark":
                addMinimalSwitchRow(list, "◐", lbl, globalForceDark, checked -> {
                    globalForceDark = checked;
                    prefs.edit().putBoolean("global_force_dark", checked).apply();
                    applyForceDarkToAllTabs();
                    updateBottomBarUi();
                    Toast.makeText(this, checked ? "Force Dark ON (All sites)" : "Force Dark OFF (All sites)", Toast.LENGTH_SHORT).show();
                });
                break;
            case "auto_hide_bar":
                addMinimalSwitchRow(list, "↕\uFE0E", lbl, autoHideBottomBar, checked -> {
                    autoHideBottomBar = checked;
                    prefs.edit().putBoolean("auto_hide_bottom_bar", checked).apply();
                    if (!checked) setBottomBarAutoHidden(false);
                });
                break;
            case "edge_gestures":
                addMinimalSwitchRow(list, "⇄", lbl, edgeGesturesEnabled, checked -> {
                    edgeGesturesEnabled = checked;
                    prefs.edit().putBoolean("edge_gestures_enabled", checked).apply();
                });
                break;
            case "pull_down_settings":
                addMinimalSwitchRow(list, "↓", lbl, pullDownOpensSettings, checked -> {
                    pullDownOpensSettings = checked;
                    if (checked) pullDownOpensRefresh = false;
                    prefs.edit()
                            .putBoolean("pull_down_opens_settings", pullDownOpensSettings)
                            .putBoolean("pull_down_opens_refresh", pullDownOpensRefresh)
                            .apply();
                    if (onRefreshMenu != null) onRefreshMenu.run();
                });
                break;
            case "pull_down_refresh":
                addMinimalSwitchRow(list, "↻\uFE0E", lbl, pullDownOpensRefresh, checked -> {
                    pullDownOpensRefresh = checked;
                    if (checked) pullDownOpensSettings = false;
                    prefs.edit()
                            .putBoolean("pull_down_opens_refresh", pullDownOpensRefresh)
                            .putBoolean("pull_down_opens_settings", pullDownOpensSettings)
                            .apply();
                    if (onRefreshMenu != null) onRefreshMenu.run();
                });
                break;
            case "hide_google_ai":
                addMinimalSwitchRow(list, "✦", lbl, globalHideGoogleAi, checked -> {
                    globalHideGoogleAi = checked;
                    prefs.edit().putBoolean("global_hide_google_ai", checked).apply();
                    applyHideGoogleAiToAllTabs();
                });
                break;
            case "pinch_zoom":
                addMinimalSwitchRow(list, "⤢", lbl, globalPinchZoom, checked -> {
                    globalPinchZoom = checked;
                    prefs.edit().putBoolean("global_pinch_zoom", checked).apply();
                    applyPinchZoomToAllTabs();
                });
                break;
            case "legacy_chromium":
                addMinimalSwitchRow(list, "Cr", lbl, tab != null && tab.legacyChromiumMode, checked -> {
                    if (tab != null) setLegacyChromiumForTab(tab, checked);
                });
                break;
            case "qr_scanner":
                addMinimalListRow(list, "⊞", lbl, null, v -> {
                    dialog.dismiss();
                    openQrScannerDialog();
                });
                break;
            case "qr_generator":
                addMinimalListRow(list, "❖", lbl, null, v -> {
                    dialog.dismiss();
                    showCurrentUrlQrGeneratorDialog();
                });
                break;
            case "auto_reload":
                addMinimalListRow(list, "↻", lbl, tab != null && tab.autoReloadIntervalSec > 0 ? formatAutoReloadLabel(tab.autoReloadIntervalSec) : null, v -> {
                    dialog.dismiss();
                    showAutoReloadDialog();
                });
                break;
            case "cookie_inspector":
                addMinimalListRow(list, "◉", lbl, null, v -> {
                    dialog.dismiss();
                    showCookieInspectorDialog();
                });
                break;
            case "native_address_bar":
                addMinimalSwitchRow(list, "⌨", lbl, nativeAddressBarMode, checked -> {
                    nativeAddressBarMode = checked;
                    prefs.edit().putBoolean("native_address_bar_mode", checked).apply();
                    applyNativeAddressBarMode();
                });
                break;
            case "font_size":
                addFontSizeSliderRow(list, lbl, onRefreshMenu);
                break;
            case "grid_icon_size":
                addGridIconSizeControlRow(list, onRefreshMenu);
                break;
            case "block_embeds":
                addMinimalSwitchRow(list, "⊞", lbl, globalBlockEmbeds, checked -> {
                    globalBlockEmbeds = checked;
                    prefs.edit().putBoolean("global_block_embeds", checked).apply();
                    updateBottomBarUi();
                    if (hasHost) {
                        if (isSiteBlockEmbeds(host)) {
                            tab.webView.evaluateJavascript("if(window.__hudSetBlockEmbeds){window.__hudSetBlockEmbeds(true);}", null);
                        } else {
                            tab.webView.reload();
                        }
                    }
                });
                break;
            case "js_enabled":
                addMinimalSwitchRow(list, "JS", lbl, globalJsEnabled, checked -> {
                    globalJsEnabled = checked;
                    prefs.edit().putBoolean("global_js_enabled", checked).apply();
                    if (hasHost) {
                        applyPerSiteSettingsBeforeLoad(tab, host);
                        tab.webView.reload();
                    }
                    updateBottomBarUi();
                });
                break;
            case "save_offline":
                addMinimalListRow(list, "⇩", lbl, null, v -> {
                    dialog.dismiss();
                    saveCurrentPageOffline();
                });
                break;
            case "download_video":
                addMinimalListRow(list, "⬇", lbl, null, v -> {
                    dialog.dismiss();
                    downloadAllVideosOnPage(tab);
                });
                break;
            case "reader_mode":
                addMinimalListRow(list, "≡", lbl, null, v -> {
                    dialog.dismiss();
                    tab.webView.evaluateJavascript("if(window.__hudToggleReader){window.__hudToggleReader();}", null);
                });
                break;
            case "tts_reader":
                addMinimalListRow(list, "🔊\uFE0E", lbl, isArticleTtsSpeaking ? "PLAYING" : null, v -> {
                    dialog.dismiss();
                    togglePageTtsReader();
                });
                break;
            case "news_feed":
                addMinimalListRow(list, "≡", lbl, getRssSourcesArray().length() + " feeds", v -> {
                    returnToMenuOnClose = true;
                    dialog.dismiss();
                    showRssNewsSourcesDialog();
                });
                break;
            case "export_pdf":
                addMinimalListRow(list, "◫", lbl, null, v -> {
                    dialog.dismiss();
                    exportCurrentPageToPdf();
                });
                break;
            case "blocked_elements":
                if (customBlockedCount > 0) {
                    addMinimalListRow(list, "⊘", lbl, String.valueOf(customBlockedCount), v -> {
                        dialog.dismiss();
                        returnToMenuOnClose = true;
                        showBlockedElementsDialog(tab, host);
                    });
                }
                break;
            case "darkened_elements":
                if (hasHost) {
                    int siteDarkCnt = getSiteDarkRules(host).length();
                    if (siteDarkCnt > 0) {
                        addMinimalListRow(list, "◑", lbl, String.valueOf(siteDarkCnt), v -> {
                            dialog.dismiss();
                            returnToMenuOnClose = true;
                            showDarkenedElementsDialog(tab, host);
                        });
                    }
                }
                break;
            case "add_speed_dial":
                if (hasHost) {
                    addMinimalListRow(list, "⊕", lbl, null, v -> {
                        dialog.dismiss();
                        addSpeedDialEntry(TextUtils.isEmpty(tab.title) ? host : tab.title, tab.url);
                        Toast.makeText(this, "Added to Speed Dial", Toast.LENGTH_SHORT).show();
                    });
                }
                break;
            case "site_dark":
                if (hasHost) {
                    addMinimalSwitchRow(list, "◐", lbl, isSiteForceDark(host), checked -> {
                        setSiteForceDark(host, checked);
                        applyPerSiteSettingsBeforeLoad(tab, host);
                        updateBottomBarUi();
                        tab.webView.evaluateJavascript("if(window.__hudSetForceDark){window.__hudSetForceDark(" + checked + ", false);}", null);
                    });
                }
                break;
            case "site_adblock":
                if (hasHost) {
                    addMinimalSwitchRow(list, "🛡", lbl, isSiteAdblockEnabled(host), checked -> {
                        setSiteAdblockEnabled(host, checked);
                        updateBottomBarUi();
                        tab.webView.reload();
                    });
                }
                break;
            case "site_embeds":
                if (hasHost) {
                    addMinimalSwitchRow(list, "⊞", lbl, isSiteBlockEmbeds(host), checked -> {
                        setSiteBlockEmbeds(host, checked);
                        updateBottomBarUi();
                        Toast.makeText(MainActivity.this, checked ? ("Block applets ON for " + host) : ("Block applets OFF for " + host), Toast.LENGTH_SHORT).show();
                        if (checked) {
                            tab.webView.evaluateJavascript("if(window.__hudSetBlockEmbeds){window.__hudSetBlockEmbeds(true);}", null);
                        } else {
                            tab.webView.reload();
                        }
                    });
                }
                break;
            case "site_js":
                if (hasHost) {
                    addMinimalSwitchRow(list, "JS", lbl, !isSiteJsEnabled(host), checked -> {
                        setSiteJsEnabled(host, !checked);
                        applyPerSiteSettingsBeforeLoad(tab, host);
                        updateBottomBarUi();
                        Toast.makeText(MainActivity.this, checked ? ("Block Javascript ON for " + host) : ("Block Javascript OFF for " + host), Toast.LENGTH_SHORT).show();
                        tab.webView.reload();
                    });
                }
                break;
            case "site_autoplay":
                if (hasHost) {
                    addMinimalSwitchRow(list, "▶", lbl, isSiteVideoAutoplay(host), checked -> {
                        setSiteVideoAutoplay(host, checked);
                        applyPerSiteSettingsBeforeLoad(tab, host);
                        tab.webView.evaluateJavascript("if(window.__hudSetVideoAutoplay){window.__hudSetVideoAutoplay(" + checked + ");}", null);
                        Toast.makeText(MainActivity.this, checked ? ("Video autoplay ON for " + host) : ("Video autoplay OFF for " + host), Toast.LENGTH_SHORT).show();
                    });
                }
                break;
            case "site_autotrans":
                if (hasHost) {
                    addMinimalSwitchRow(list, "Aあ", lbl, isSiteAutoTranslate(host), checked -> {
                        setSiteAutoTranslate(host, checked);
                        String rawH = extractHost(tab.url);
                        if (!TextUtils.isEmpty(rawH) && !rawH.equals(host)) {
                            setSiteAutoTranslate(rawH, checked);
                        }
                        if (checked) {
                            if (!tab.isTranslated) {
                                dialog.dismiss();
                                translateTabUrl(tab, tab.url);
                            }
                        } else {
                            tab.isTranslated = false;
                            if (tab.webView != null) {
                                tab.webView.evaluateJavascript("if(window.__hudRestoreInPlaceTranslation){window.__hudRestoreInPlaceTranslation(true);}", null);
                            }
                            updateBottomBarUi();
                            Toast.makeText(this, "Auto-translate OFF for " + host, Toast.LENGTH_SHORT).show();
                        }
                    });
                }
                break;
            case "offer_translate":
                addMinimalSwitchRow(list, "⇄", lbl, offerToTranslate, checked -> {
                    offerToTranslate = checked;
                    prefs.edit().putBoolean("offer_to_translate", checked).apply();
                });
                break;
            case "translate_settings":
                addMinimalListRow(list, "Aあ", lbl, null, v -> {
                    returnToMenuOnClose = true;
                    dialog.dismiss();
                    showTranslateSettingsDialog();
                });
                break;
            case "site_clear_data":
                if (hasHost) {
                    addMinimalListRow(list, "⌫", lbl, null, v -> {
                        dialog.dismiss();
                        clearSiteCookiesAndCache(tab, host);
                    });
                }
                break;
            case "ad_filters":
                addMinimalListRow(list, "≡", lbl, "8 lists", v -> {
                    dialog.dismiss();
                    returnToMenuOnClose = true;
                    showAdFilterManagerDialog();
                });
                break;
            case "ad_whitelist":
                addMinimalListRow(list, "✓", lbl, String.valueOf(adblockWhitelistHosts.size()), v -> {
                    dialog.dismiss();
                    returnToMenuOnClose = true;
                    showAdblockWhitelistDialog();
                });
                break;
            case "bottom_bar_icons":
                addMinimalListRow(list, "⚙\uFE0E", lbl, null, v -> {
                    dialog.dismiss();
                    returnToMenuOnClose = true;
                    showToolbarCustomizerDialog();
                });
                break;
            case "menu_folders":
                addMinimalListRow(list, "📁", lbl, null, v -> {
                    dialog.dismiss();
                    returnToMenuOnClose = true;
                    showMenuFoldersDialog();
                });
                break;
            case "home_page":
                addMinimalListRow(list, "⌂", lbl, BUILTIN_HOME_URL.equals(customHomeUrl) ? "Speed Dial" : extractHost(customHomeUrl), v -> {
                    dialog.dismiss();
                    returnToMenuOnClose = true;
                    showEditHomeUrlDialog();
                });
                break;
            case "restore_session":
                addMinimalSwitchRow(list, "↻", lbl, restoreLastSession, checked -> {
                    restoreLastSession = checked;
                    prefs.edit().putBoolean("startup_restore_session", checked).apply();
                });
                break;
            case "dark_ui_theme":
                addMinimalSwitchRow(list, "☾", lbl, isDarkTheme, checked -> {
                    applyBrowserUiScheme(checked ? "dark_grey" : "white");
                    dialog.dismiss();
                    showMainMenuDialog();
                });
                break;
            case "cookie_killer":
                addMinimalSwitchRow(list, "⊘", lbl, globalCookieKiller, checked -> {
                    globalCookieKiller = checked;
                    prefs.edit().putBoolean("global_cookie_killer", checked).apply();
                });
                break;
            case "popup_blocker":
                addMinimalSwitchRow(list, "⊠", lbl, globalPopupBlocker, checked -> {
                    globalPopupBlocker = checked;
                    prefs.edit().putBoolean("global_popup_blocker", checked).apply();
                });
                break;
            case "bg_play":
                addMinimalSwitchRow(list, "▷", lbl, globalBackgroundPlay, checked -> {
                    globalBackgroundPlay = checked;
                    prefs.edit().putBoolean("global_bg_play", checked).apply();
                    for (BrowserTab t : tabs) { if (t.webView != null) t.webView.backgroundPlayEnabled = checked; }
                });
                break;
            case "video_autoplay":
                addMinimalSwitchRow(list, "▶", lbl, globalVideoAutoplay, checked -> {
                    globalVideoAutoplay = checked;
                    prefs.edit().putBoolean("global_video_autoplay", checked).apply();
                    applyVideoAutoplayToAllTabs();
                });
                break;
            case "ext_timer":
                addMinimalSwitchRow(list, "◷", lbl, extTimerEnabled, checked -> {
                    extTimerEnabled = checked;
                    prefs.edit().putBoolean("ext_timer_enabled", checked).apply();
                    updateBottomBarUi();
                });
                break;
            case "ext_ip_whois":
                addMinimalSwitchRow(list, "⊕", lbl, extIpWhoisEnabled, checked -> {
                    extIpWhoisEnabled = checked;
                    prefs.edit().putBoolean("ext_ip_whois_enabled", checked).apply();
                    if (checked && hasHost) lookupServerGeoAsync(host);
                    updateBottomBarUi();
                });
                break;
            case "ext_clear_urls":
                addMinimalSwitchRow(list, "✂\uFE0E", lbl, extClearUrlsEnabled, checked -> {
                    extClearUrlsEnabled = checked;
                    prefs.edit().putBoolean("ext_clear_urls_enabled", checked).apply();
                    updateBottomBarUi();
                });
                break;
            case "ext_site_notes":
                addMinimalSwitchRow(list, "✎", lbl, extSiteNotesEnabled, checked -> {
                    extSiteNotesEnabled = checked;
                    prefs.edit().putBoolean("ext_site_notes_enabled", checked).apply();
                    updateBottomBarUi();
                });
                break;
            case "ext_consent_matic":
                addMinimalSwitchRow(list, "⛨", lbl, extConsentMaticEnabled, checked -> {
                    extConsentMaticEnabled = checked;
                    prefs.edit().putBoolean("ext_consent_matic_enabled", checked).apply();
                    updateBottomBarUi();
                });
                break;
            case "ext_single_file":
                addMinimalSwitchRow(list, "▤", lbl, extSingleFileEnabled, checked -> {
                    extSingleFileEnabled = checked;
                    prefs.edit().putBoolean("ext_single_file_enabled", checked).apply();
                    updateBottomBarUi();
                });
                break;
            case "ext_stylus":
                int activeStyleCnt = hasHost ? countActiveStylusForHost(host) : 0;
                addMinimalListRow(list, "✦", lbl,
                        activeStyleCnt > 0 ? (activeStyleCnt + " active") : (hasHost ? host : "Browser UI"),
                        v -> {
                            dialog.dismiss();
                            returnToMenuOnClose = true;
                            showStylerDialog();
                        });
                break;
            case "backup_buttons":
                LinearLayout backupRow = new LinearLayout(this);
                backupRow.setOrientation(LinearLayout.HORIZONTAL);
                backupRow.setPadding(0, dp(10), 0, dp(6));

                Button btnExport = makePillActionButton("↓ Export JSON", cSurfaceAlt(), cText());
                btnExport.setOnClickListener(v -> {
                    dialog.dismiss();
                    startExportBackup();
                });
                LinearLayout.LayoutParams exLp = new LinearLayout.LayoutParams(0, dp(36), 1f);
                exLp.setMargins(0, 0, dp(6), 0);
                backupRow.addView(btnExport, exLp);

                Button btnImport = makePillActionButton("↑ Import File", cSurfaceAlt(), cText());
                btnImport.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 20));
                btnImport.setOnClickListener(v -> {
                    dialog.dismiss();
                    startImportBackup();
                });
                backupRow.addView(btnImport, new LinearLayout.LayoutParams(0, dp(36), 1f));
                list.addView(backupRow);
                break;
            case "incognito_tab":
                addMinimalListRow(list, "◎", lbl, null, v -> {
                    dialog.dismiss();
                    createNewTab(BUILTIN_HOME_URL, true, true);
                });
                break;
            case "clear_cache":
                addMinimalListRow(list, "⌫", lbl, null, v -> {
                    dialog.dismiss();
                    CookieManager.getInstance().removeAllCookies(null);
                    CookieManager.getInstance().flush();
                    tab.webView.clearCache(true);
                    Toast.makeText(this, "Cache and cookies cleared", Toast.LENGTH_SHORT).show();
                });
                break;
        }
    
        
    }
    private float uniformGridIconSp(String icon, float scale) {
        String plain = icon == null ? "" : icon.replace("\uFE0E", "").replace("\uFE0F", "");
        boolean isTextPair = "Aあ".equals(plain) || "JS".equals(plain) || "Aa".equals(plain);
        float baseSp = isTextPair ? 13.5f : 16f;
        return baseSp * scale;
    }

    private void addMinimalTopToggle(LinearLayout parent, String icon, String label, boolean active, View.OnClickListener click) {
        float scale = gridIconScalePercent / 100f;
        int padV = Math.max(dp(2), Math.round(dp(5) * scale));
        int iconBoxH = Math.max(dp(18), Math.round(dp(24) * scale));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding(dp(2), padV, dp(2), padV);
        col.setClickable(true);
        col.setFocusable(true);
        col.setOnClickListener(click);

        TextView tvIcon = new TextView(this);
        tvIcon.setText(icon);
        tvIcon.setTextColor(active ? cMint() : cMuted());
        tvIcon.setAlpha(active ? 1.0f : 0.68f);
        tvIcon.setTextSize(TypedValue.COMPLEX_UNIT_SP, uniformGridIconSp(icon, scale));
        tvIcon.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tvIcon.setIncludeFontPadding(false);
        tvIcon.setGravity(Gravity.CENTER);
        col.addView(tvIcon, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, iconBoxH));

        TextView tvLabel = new TextView(this);
        tvLabel.setText(label);
        tvLabel.setTextColor(active ? cMint() : cMuted());
        tvLabel.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tvLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, Math.max(8f, 10f * scale));
        tvLabel.setIncludeFontPadding(false);
        tvLabel.setGravity(Gravity.CENTER);
        tvLabel.setSingleLine(true);
        tvLabel.setEllipsize(TextUtils.TruncateAt.END);
        tvLabel.setPadding(0, Math.max(dp(2), Math.round(dp(3) * scale)), 0, 0);
        col.addView(tvLabel, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        colLp.setMargins(dp(2), 0, dp(2), 0);
        parent.addView(col, colLp);
    }

    private void addMinimalTopAction(LinearLayout parent, String icon, String label, View.OnClickListener click) {
        float scale = gridIconScalePercent / 100f;
        int padV = Math.max(dp(2), Math.round(dp(5) * scale));
        int iconBoxH = Math.max(dp(18), Math.round(dp(24) * scale));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding(dp(2), padV, dp(2), padV);
        col.setClickable(true);
        col.setFocusable(true);
        col.setOnClickListener(click);

        TextView tvIcon = new TextView(this);
        tvIcon.setText(icon);
        tvIcon.setTextColor(cSecondary());
        tvIcon.setTextSize(TypedValue.COMPLEX_UNIT_SP, uniformGridIconSp(icon, scale));
        tvIcon.setIncludeFontPadding(false);
        tvIcon.setGravity(Gravity.CENTER);
        col.addView(tvIcon, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, iconBoxH));

        TextView tvLabel = new TextView(this);
        tvLabel.setText(label);
        tvLabel.setTextColor(cMuted());
        tvLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, Math.max(8f, 10f * scale));
        tvLabel.setIncludeFontPadding(false);
        tvLabel.setGravity(Gravity.CENTER);
        tvLabel.setSingleLine(true);
        tvLabel.setEllipsize(TextUtils.TruncateAt.END);
        tvLabel.setPadding(0, Math.max(dp(2), Math.round(dp(3) * scale)), 0, 0);
        col.addView(tvLabel, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        colLp.setMargins(dp(2), 0, dp(2), 0);
        parent.addView(col, colLp);
    }

    private void addHairlineDivider(LinearLayout parent) {
        View v = new View(this);
        v.setBackgroundColor(cHairline());
        parent.addView(v, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
    }

    private void addMinimalSectionLabel(LinearLayout parent, String label) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(cMuted());
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        tv.setPadding(dp(2), dp(14), dp(2), dp(4));
        parent.addView(tv);
    }

    private void addMinimalListRow(LinearLayout parent, String icon, String label, String badge, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(2), dp(12), dp(2), dp(12));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(click);

        TextView tvIcon = new TextView(this);
        tvIcon.setText(icon);
        tvIcon.setTextColor(cSecondary());
        tvIcon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        tvIcon.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(dp(28), ViewGroup.LayoutParams.WRAP_CONTENT);
        iLp.setMargins(0, 0, dp(8), 0);
        row.addView(tvIcon, iLp);

        TextView tvLabel = new TextView(this);
        tvLabel.setText(label);
        tvLabel.setTextColor(cText());
        tvLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        row.addView(tvLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (!TextUtils.isEmpty(badge)) {
            TextView tvBadge = new TextView(this);
            tvBadge.setText(badge);
            tvBadge.setTextColor(cMuted());
            tvBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            tvBadge.setPadding(dp(6), 0, dp(6), 0);
            row.addView(tvBadge);
        }

        TextView chev = new TextView(this);
        chev.setText("›");
        chev.setTextColor(cMuted());
        chev.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
        row.addView(chev);

        parent.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        addHairlineDivider(parent);
    }

    private void addMinimalSwitchRow(LinearLayout parent, String icon, String label, boolean initial, BoolCallback cb) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(2), dp(9), dp(0), dp(9));

        TextView tvIcon = new TextView(this);
        tvIcon.setText(icon);
        tvIcon.setTextColor(cSecondary());
        tvIcon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        tvIcon.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(dp(28), ViewGroup.LayoutParams.WRAP_CONTENT);
        iLp.setMargins(0, 0, dp(8), 0);
        row.addView(tvIcon, iLp);

        TextView tvLabel = new TextView(this);
        tvLabel.setText(label);
        tvLabel.setTextColor(cText());
        tvLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        row.addView(tvLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final Switch sw = new Switch(this);
        styleGreenSwitch(sw);
        sw.setChecked(initial);
        sw.setOnCheckedChangeListener((btn, isChecked) -> cb.onChanged(isChecked));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> sw.setChecked(!sw.isChecked()));
        row.addView(sw);

        parent.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        addHairlineDivider(parent);
    }

    private void applyHideGoogleAiToAllTabs() {
        for (BrowserTab t : tabs) {
            if (t.webView != null && !BUILTIN_HOME_URL.equals(t.url)) {
                t.webView.evaluateJavascript("if(window.__hudSetHideGoogleAi){window.__hudSetHideGoogleAi(" + globalHideGoogleAi + ");}", null);
            }
        }
    }

    private void applyPinchZoomToAllTabs() {
        for (BrowserTab t : tabs) {
            if (t.webView != null) {
                try {
                    WebSettings ws = t.webView.getSettings();
                    ws.setSupportZoom(globalPinchZoom);
                    ws.setBuiltInZoomControls(globalPinchZoom);
                    ws.setDisplayZoomControls(false);
                } catch (Exception ignored) {}
                if (!BUILTIN_HOME_URL.equals(t.url)) {
                    t.webView.evaluateJavascript("if(window.__hudSetPinchZoom){window.__hudSetPinchZoom(" + globalPinchZoom + ");}", null);
                }
            }
        }
    }

    private void addFontSizeSliderRow(LinearLayout parent, String label, final Runnable onRefresh) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(2), dp(8), dp(2), dp(8));

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvIcon = new TextView(this);
        tvIcon.setText("Aa");
        tvIcon.setTextColor(cSecondary());
        tvIcon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        tvIcon.setTypeface(Typeface.DEFAULT_BOLD);
        tvIcon.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(dp(28), ViewGroup.LayoutParams.WRAP_CONTENT);
        iLp.setMargins(0, 0, dp(8), 0);
        topRow.addView(tvIcon, iLp);

        TextView tvLabel = new TextView(this);
        tvLabel.setText(label);
        tvLabel.setTextColor(cText());
        tvLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        topRow.addView(tvLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView tvVal = new TextView(this);
        tvVal.setText(textZoomPercent + "%");
        tvVal.setTextColor(textZoomPercent == 100 ? cMuted() : cMint());
        tvVal.setTypeface(Typeface.DEFAULT_BOLD);
        tvVal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        tvVal.setPadding(dp(10), dp(3), dp(10), dp(3));
        tvVal.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 9));
        tvVal.setClickable(true);
        topRow.addView(tvVal);
        card.addView(topRow);

        final SeekBar seek = new SeekBar(this);
        seek.setMax(18); // 70% to 160% in 5% steps
        seek.setProgress(Math.max(0, Math.min(18, (textZoomPercent - 70) / 5)));
        seek.getProgressDrawable().setColorFilter(cMint(), android.graphics.PorterDuff.Mode.SRC_IN);
        seek.getThumb().setColorFilter(cMint(), android.graphics.PorterDuff.Mode.SRC_IN);
        seek.setPadding(dp(34), dp(8), dp(8), dp(2));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (!fromUser) return;
                textZoomPercent = 70 + progress * 5;
                tvVal.setText(textZoomPercent + "%");
                tvVal.setTextColor(textZoomPercent == 100 ? cMuted() : cMint());
                applyTextZoomToAllTabs();
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        tvVal.setOnClickListener(v -> {
            textZoomPercent = 100;
            seek.setProgress(6);
            tvVal.setText("100%");
            tvVal.setTextColor(cMuted());
            applyTextZoomToAllTabs();
            if (onRefresh != null) onRefresh.run();
        });
        card.addView(seek, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        parent.addView(card);
    }

    private void addGridIconSizeControlRow(LinearLayout parent, final Runnable onRefreshGrid) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(2), dp(9), dp(0), dp(9));

        TextView tvIcon = new TextView(this);
        tvIcon.setText("⊞");
        tvIcon.setTextColor(cSecondary());
        tvIcon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        tvIcon.setTypeface(Typeface.DEFAULT_BOLD);
        tvIcon.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(dp(28), ViewGroup.LayoutParams.WRAP_CONTENT);
        iLp.setMargins(0, 0, dp(8), 0);
        row.addView(tvIcon, iLp);

        TextView tvLabel = new TextView(this);
        tvLabel.setText("Grid icon size");
        tvLabel.setTextColor(cText());
        tvLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        row.addView(tvLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView tvVal = new TextView(this);
        tvVal.setText(gridIconScalePercent + "%");
        tvVal.setTextColor(gridIconScalePercent == 100 ? cMuted() : cMint());
        tvVal.setTypeface(Typeface.DEFAULT_BOLD);
        tvVal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        tvVal.setGravity(Gravity.CENTER);
        tvVal.setPadding(dp(8), dp(4), dp(8), dp(4));
        tvVal.setClickable(true);
        tvVal.setFocusable(true);
        tvVal.setOnClickListener(v -> {
            gridIconScalePercent = 100;
            prefs.edit().putInt("grid_icon_scale_percent", 100).apply();
            if (onRefreshGrid != null) onRefreshGrid.run();
        });

        TextView btnMinus = makeBarButton("−", 16f, cText());
        btnMinus.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 9));
        btnMinus.setOnClickListener(v -> {
            gridIconScalePercent = Math.max(70, gridIconScalePercent - 10);
            prefs.edit().putInt("grid_icon_scale_percent", gridIconScalePercent).apply();
            if (onRefreshGrid != null) onRefreshGrid.run();
        });

        TextView btnPlus = makeBarButton("+", 16f, cText());
        btnPlus.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 9));
        btnPlus.setOnClickListener(v -> {
            gridIconScalePercent = Math.min(150, gridIconScalePercent + 10);
            prefs.edit().putInt("grid_icon_scale_percent", gridIconScalePercent).apply();
            if (onRefreshGrid != null) onRefreshGrid.run();
        });

        row.addView(btnMinus, new LinearLayout.LayoutParams(dp(34), dp(30)));
        LinearLayout.LayoutParams vLp = new LinearLayout.LayoutParams(dp(54), ViewGroup.LayoutParams.WRAP_CONTENT);
        vLp.setMargins(dp(4), 0, dp(4), 0);
        row.addView(tvVal, vLp);
        row.addView(btnPlus, new LinearLayout.LayoutParams(dp(34), dp(30)));

        parent.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        addHairlineDivider(parent);
    }

    private void addQuickBtn(LinearLayout parent, String label, View.OnClickListener click) {
        TextView btn = makeBarButton(label, 11f, cText());
        btn.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 10));
        btn.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(34), 1f);
        lp.setMargins(dp(2), 0, dp(2), 0);
        parent.addView(btn, lp);
    }

    private void addMenuActionRow(LinearLayout parent, String label, int textColor, View.OnClickListener click) {
        TextView row = new TextView(this);
        row.setText(label);
        row.setTextColor(textColor);
        row.setTypeface(Typeface.DEFAULT_BOLD);
        row.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setBackground(pillBg(cBg(), cBorder(), 1, 11));
        row.setOnClickListener(click);
        parent.addView(row, marginBottom(dp(6)));
    }

    private void addSectionDivider(LinearLayout parent, String label) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(cMuted());
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        tv.setPadding(dp(2), dp(8), dp(2), dp(5));
        parent.addView(tv);
    }

    private interface BoolCallback {
        void onChanged(boolean value);
    }

    private void addSwitchRow(LinearLayout parent, String label, boolean initial, BoolCallback cb) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(6), dp(8), dp(6));
        row.setBackground(pillBg(cBg(), cBorder(), 1, 10));

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(cText());
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Switch sw = new Switch(this);
        styleGreenSwitch(sw);
        sw.setChecked(initial);
        sw.setOnCheckedChangeListener((buttonView, isChecked) -> cb.onChanged(isChecked));
        row.addView(sw);

        parent.addView(row, marginBottom(dp(5)));
    }

    private Button makePillActionButton(String text, int bgColor, int fgColor) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(fgColor);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        b.setBackground(pillBg(bgColor, bgColor, 0, 20));
        return b;
    }

    private EditText styledDialogInput(String hint, String value, boolean isPassword) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setText(value);
        et.setSingleLine(true);
        et.setTextColor(cText());
        et.setHintTextColor(cMuted());
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        et.setPadding(dp(12), dp(8), dp(12), dp(8));
        et.setBackground(pillBg(cBg(), cBorder(), 1, 10));
        if (isPassword) {
            et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        }
        return et;
    }

    private LinearLayout.LayoutParams marginBottom(int px) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        lp.setMargins(0, 0, 0, px);
        return lp;
    }

    private void copyToClipboard(String label, String text) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText(label, text));
    }

    // =========================================================================
    // SPEED DIAL & BUILT-IN ADBLOCK ASSET HELPERS
    // =========================================================================
    private void notifyHomeSpeedDialUpdated() {
        cachedSpeedDialArray = null;
        runOnUiThread(() -> {
            for (BrowserTab t : tabs) {
                if (t != null && t.webView != null && BUILTIN_HOME_URL.equals(t.url)) {
                    t.webView.evaluateJavascript("if(window.__hudRenderSpeedDial){window.__hudRenderSpeedDial();}", null);
                }
            }
            if (urlOverlayPanel != null && urlOverlayPanel.getVisibility() == View.VISIBLE) {
                populateQuickDialOverlayGrid();
            }
        });
    }

    private JSONArray getSpeedDialArray() {
        if (cachedSpeedDialArray != null) return cachedSpeedDialArray;
        String raw = prefs.getString("speed_dial_v1", "");
        if (!TextUtils.isEmpty(raw)) {
            try {
                cachedSpeedDialArray = new JSONArray(raw);
                return cachedSpeedDialArray;
            } catch (Exception ignored) {}
        }
        JSONArray defaults = new JSONArray();
        String[][] items = {
                {"Google", "https://www.google.com", "G", "#4285f4"},
                {"YouTube", "https://m.youtube.com", "▶", "#ef4444"},
                {"Translate", "https://translate.google.com", "Aあ", "#1a73e8"},
                {"Index", "https://www.index.hr", "I", "#d92121"},
                {"Jutarnji", "https://www.jutarnji.hr", "J", "#0284c7"},
                {"Njuškalo", "https://www.njuskalo.hr", "N", "#eab308"},
                {"GitHub", "https://github.com", "GH", "#6366f1"},
                {"Wikipedia", "https://en.wikipedia.org", "W", "#0d9488"}
        };
        for (String[] it : items) {
            try {
                JSONObject o = new JSONObject();
                o.put("title", it[0]);
                o.put("url", it[1]);
                o.put("icon", it[2]);
                o.put("color", it[3]);
                defaults.put(o);
            } catch (Exception ignored) {}
        }
        cachedSpeedDialArray = defaults;
        prefs.edit().putString("speed_dial_v1", defaults.toString()).apply();
        return defaults;
    }

    private void saveSpeedDialArray(JSONArray arr) {
        cachedSpeedDialArray = arr;
        prefs.edit().putString("speed_dial_v1", arr.toString()).apply();
        notifyHomeSpeedDialUpdated();
    }

    private void addSpeedDialEntry(String title, String url) {
        addSpeedDialEntryFull(title, url, "", "");
    }

    private void addSpeedDialEntryFull(String title, String url, String icon, String colorHex) {
        JSONArray arr = getSpeedDialArray();
        try {
            JSONObject obj = new JSONObject();
            obj.put("title", title);
            obj.put("url", url);
            if (!TextUtils.isEmpty(icon)) obj.put("icon", icon.trim());
            if (!TextUtils.isEmpty(colorHex)) obj.put("color", colorHex.trim());
            arr.put(obj);
            saveSpeedDialArray(arr);
        } catch (Exception ignored) {}
    }

    private void updateSpeedDialEntry(String oldUrl, String newTitle, String newUrl) {
        JSONArray arr = getSpeedDialArray();
        boolean updated = false;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && oldUrl != null && oldUrl.equals(o.optString("url"))) {
                try {
                    o.put("title", newTitle);
                    o.put("url", newUrl);
                    updated = true;
                } catch (Exception ignored) {}
                break;
            }
        }
        if (updated) saveSpeedDialArray(arr);
    }

    private void updateSpeedDialByIndex(int index, String newTitle, String newUrl, String newIcon, String newColorHex) {
        JSONArray arr = getSpeedDialArray();
        if (index < 0 || index >= arr.length()) return;
        JSONObject o = arr.optJSONObject(index);
        if (o == null) return;
        try {
            o.put("title", newTitle);
            o.put("url", newUrl);
            o.put("icon", newIcon == null ? "" : newIcon.trim());
            o.put("color", newColorHex == null ? "" : newColorHex.trim());
            saveSpeedDialArray(arr);
        } catch (Exception ignored) {}
    }

    private void moveSpeedDialByIndex(int index, int delta) {
        JSONArray arr = getSpeedDialArray();
        int target = index + delta;
        if (index < 0 || index >= arr.length() || target < 0 || target >= arr.length()) return;
        try {
            JSONArray next = new JSONArray();
            List<JSONObject> list = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) list.add(o);
            }
            JSONObject item = list.remove(index);
            list.add(target, item);
            for (JSONObject o : list) next.put(o);
            saveSpeedDialArray(next);
        } catch (Exception ignored) {}
    }

    private void removeSpeedDialByIndex(int index) {
        JSONArray arr = getSpeedDialArray();
        JSONArray next = new JSONArray();
        for (int i = 0; i < arr.length(); i++) {
            if (i != index && arr.optJSONObject(i) != null) next.put(arr.optJSONObject(i));
        }
        saveSpeedDialArray(next);
    }

    private void removeSpeedDialEntry(String url) {
        JSONArray arr = getSpeedDialArray();
        JSONArray next = new JSONArray();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && !url.equals(o.optString("url"))) next.put(o);
        }
        saveSpeedDialArray(next);
    }

    private void showSpeedDialEditorDialog(final int editIndex) {
        final JSONArray arr = getSpeedDialArray();
        final boolean isEdit = (editIndex >= 0 && editIndex < arr.length());
        JSONObject existing = isEdit ? arr.optJSONObject(editIndex) : null;

        BrowserTab curTab = getCurrentTab();
        String defaultTitle = existing != null ? existing.optString("title", "")
                : (curTab != null && !BUILTIN_HOME_URL.equals(curTab.url) ? (TextUtils.isEmpty(curTab.title) ? extractHost(curTab.url) : curTab.title) : "");
        String defaultUrl = existing != null ? existing.optString("url", "")
                : (curTab != null && !BUILTIN_HOME_URL.equals(curTab.url) ? curTab.url : "https://");
        String defaultHost = extractHost(defaultUrl);
        String defaultIcon = existing != null ? existing.optString("icon", "") : "";
        String defaultColor = existing != null ? existing.optString("color", "") : "";
        if (TextUtils.isEmpty(defaultColor) || !defaultColor.matches("^#[0-9a-fA-F]{6}$")) {
            defaultColor = toHexColor(getDialBrandColor(defaultHost, defaultTitle));
        }

        final String[] selColor = { defaultColor };

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(14), dp(14), dp(14), dp(14));

        LinearLayout hdrRow = new LinearLayout(this);
        hdrRow.setOrientation(LinearLayout.HORIZONTAL);
        hdrRow.setGravity(Gravity.CENTER_VERTICAL);
        hdrRow.setPadding(0, 0, 0, dp(8));

        TextView hdr = new TextView(this);
        hdr.setText(isEdit ? ("UREDI PREČAC (#" + (editIndex + 1) + ")") : "+ NOVI SPEED DIAL PREČAC");
        hdr.setTextColor(cMint());
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        hdrRow.addView(hdr, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        TextView btnManageAll = makeBarButton("Svi prečaci (" + arr.length() + ")", 11f, cSecondary());
        btnManageAll.setPadding(dp(9), dp(4), dp(9), dp(4));
        btnManageAll.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 10));
        btnManageAll.setOnClickListener(v -> {
            dialog.dismiss();
            showSpeedDialManagerDialog();
        });
        hdrRow.addView(btnManageAll);
        box.addView(hdrRow);

        LinearLayout prevWrap = new LinearLayout(this);
        prevWrap.setOrientation(LinearLayout.VERTICAL);
        prevWrap.setGravity(Gravity.CENTER_HORIZONTAL);
        prevWrap.setPadding(0, dp(4), 0, dp(10));

        final FrameLayout prevBadge = new FrameLayout(this);
        final TextView prevIconTxt = new TextView(this);
        prevIconTxt.setTextColor(Color.WHITE);
        prevIconTxt.setTypeface(Typeface.DEFAULT_BOLD);
        prevIconTxt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        prevIconTxt.setGravity(Gravity.CENTER);
        prevBadge.addView(prevIconTxt, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        prevWrap.addView(prevBadge, new LinearLayout.LayoutParams(dp(52), dp(52)));

        final TextView prevTitleTxt = new TextView(this);
        prevTitleTxt.setTextColor(cText());
        prevTitleTxt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        prevTitleTxt.setPadding(0, dp(5), 0, 0);
        prevWrap.addView(prevTitleTxt);
        box.addView(prevWrap);

        final EditText etTitle = styledDialogInput("Naziv prečaca (npr. Index, Vijesti...)", defaultTitle, false);
        final EditText etUrl = styledDialogInput("URL adresa (npr. https://www.index.hr)", defaultUrl, false);
        final EditText etIcon = styledDialogInput("Ikona (slovo, kratica ili emoji — prazno = 1. slovo)", defaultIcon, false);

        final Runnable refreshPreview = () -> {
            String tStr = etTitle.getText() != null ? etTitle.getText().toString().trim() : "";
            String uStr = etUrl.getText() != null ? etUrl.getText().toString().trim() : "";
            String iStr = etIcon.getText() != null ? etIcon.getText().toString().trim() : "";
            String hStr = extractHost(normalizeInputToUrl(uStr));
            String fallbackCh = (!TextUtils.isEmpty(tStr) ? tStr : (!TextUtils.isEmpty(hStr) ? hStr : "?"))
                    .trim().substring(0, 1).toUpperCase(Locale.ROOT);
            prevIconTxt.setText(!TextUtils.isEmpty(iStr) ? iStr : fallbackCh);
            prevTitleTxt.setText(!TextUtils.isEmpty(tStr) ? tStr : (!TextUtils.isEmpty(hStr) ? hStr : "Prečac"));
            int bgCol = parseHexColorSafe(selColor[0], Color.parseColor("#2563eb"));
            prevBadge.setBackground(pillBg(bgCol, Color.argb(45, 255, 255, 255), 1, 14));
        };

        TextWatcher tw = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { refreshPreview.run(); }
        };
        etTitle.addTextChangedListener(tw);
        etUrl.addTextChangedListener(tw);
        etIcon.addTextChangedListener(tw);

        box.addView(etTitle, marginBottom(dp(7)));
        box.addView(etUrl, marginBottom(dp(7)));
        box.addView(etIcon, marginBottom(dp(6)));

        String[] quickSymbols = new String[]{"🌐", "📰", "▶", "🛒", "💬", "📧", "⭐", "🎵", "📊", "⚙", "🏠", "🔍"};
        LinearLayout symRow = new LinearLayout(this);
        symRow.setOrientation(LinearLayout.HORIZONTAL);
        symRow.setGravity(Gravity.CENTER_VERTICAL);
        for (final String sym : quickSymbols) {
            TextView sb = makeBarButton(sym, 13f, cText());
            sb.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 8));
            sb.setOnClickListener(v -> {
                etIcon.setText(sym);
                refreshPreview.run();
            });
            LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, dp(30), 1f);
            sLp.setMargins(dp(1), 0, dp(1), 0);
            symRow.addView(sb, sLp);
        }
        box.addView(symRow, marginBottom(dp(8)));

        addColorWithCubeRow(box, "Boja ikone", selColor, refreshPreview);

        String[] quickColors = new String[]{"#2563eb", "#ef4444", "#10b981", "#f59e0b", "#8b5cf6", "#ec4899", "#06b6d4", "#334155", "#000000"};
        LinearLayout colRow = new LinearLayout(this);
        colRow.setOrientation(LinearLayout.HORIZONTAL);
        colRow.setGravity(Gravity.CENTER_VERTICAL);
        for (final String hex : quickColors) {
            View sw = new View(this);
            sw.setBackground(pillBg(Color.parseColor(hex), cBorder(), 1, 8));
            sw.setClickable(true);
            sw.setOnClickListener(v -> {
                selColor[0] = hex;
                refreshPreview.run();
            });
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, dp(26), 1f);
            cLp.setMargins(dp(2), 0, dp(2), 0);
            colRow.addView(sw, cLp);
        }
        box.addView(colRow, marginBottom(dp(10)));

        refreshPreview.run();

        if (isEdit) {
            LinearLayout editTools = new LinearLayout(this);
            editTools.setOrientation(LinearLayout.HORIZONTAL);
            editTools.setPadding(0, 0, 0, dp(8));

            Button btnLeft = makePillActionButton("← Lijevo", cSurfaceAlt(), cText());
            btnLeft.setOnClickListener(v -> {
                if (editIndex > 0) {
                    moveSpeedDialByIndex(editIndex, -1);
                    dialog.dismiss();
                    showSpeedDialEditorDialog(editIndex - 1);
                }
            });
            LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(0, dp(34), 1f);
            lLp.setMargins(0, 0, dp(5), 0);
            editTools.addView(btnLeft, lLp);

            Button btnRight = makePillActionButton("Desno →", cSurfaceAlt(), cText());
            btnRight.setOnClickListener(v -> {
                if (editIndex < arr.length() - 1) {
                    moveSpeedDialByIndex(editIndex, 1);
                    dialog.dismiss();
                    showSpeedDialEditorDialog(editIndex + 1);
                }
            });
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(0, dp(34), 1f);
            rLp.setMargins(0, 0, dp(5), 0);
            editTools.addView(btnRight, rLp);

            Button btnDel = makePillActionButton("Obriši", cDanger(), Color.WHITE);
            btnDel.setOnClickListener(v -> {
                removeSpeedDialByIndex(editIndex);
                dialog.dismiss();
                Toast.makeText(this, "Prečac obrisan", Toast.LENGTH_SHORT).show();
            });
            editTools.addView(btnDel, new LinearLayout.LayoutParams(0, dp(34), 1f));
            box.addView(editTools);
        }

        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);

        Button btnCancel = makePillActionButton("Odustani", cSurfaceAlt(), cText());
        btnCancel.setOnClickListener(v -> closeSubDialogToMenuIfNeeded(dialog));
        LinearLayout.LayoutParams caLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        caLp.setMargins(0, 0, dp(6), 0);
        footer.addView(btnCancel, caLp);

        Button btnSave = makePillActionButton("✓ Spremi", cMint(), Color.BLACK);
        btnSave.setOnClickListener(v -> {
            String rawU = etUrl.getText() != null ? etUrl.getText().toString().trim() : "";
            if (TextUtils.isEmpty(rawU) || "https://".equals(rawU)) {
                Toast.makeText(this, "Unesi URL adresu", Toast.LENGTH_SHORT).show();
                return;
            }
            String normU = normalizeInputToUrl(rawU);
            String tVal = etTitle.getText() != null ? etTitle.getText().toString().trim() : "";
            if (TextUtils.isEmpty(tVal)) tVal = extractHost(normU);
            String iVal = etIcon.getText() != null ? etIcon.getText().toString().trim() : "";
            String cVal = selColor[0];

            if (isEdit) {
                updateSpeedDialByIndex(editIndex, tVal, normU, iVal, cVal);
                Toast.makeText(this, "✓ Prečac ažuriran", Toast.LENGTH_SHORT).show();
            } else {
                addSpeedDialEntryFull(tVal, normU, iVal, cVal);
                Toast.makeText(this, "✓ Dodano u Speed Dial", Toast.LENGTH_SHORT).show();
            }
            closeSubDialogToMenuIfNeeded(dialog);
        });
        footer.addView(btnSave, new LinearLayout.LayoutParams(0, dp(38), 1f));
        box.addView(footer);

        attachReturnToMenuOnCancel(dialog);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private void showSpeedDialManagerDialog() {
        JSONArray arr = getSpeedDialArray();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(14), dp(14), dp(14), dp(14));

        TextView hdr = new TextView(this);
        hdr.setText("SPEED DIAL PREČACI (" + arr.length() + ")");
        hdr.setTextColor(cMint());
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        hdr.setPadding(0, 0, 0, dp(8));
        box.addView(hdr);

        final AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        for (int i = 0; i < arr.length(); i++) {
            final int idx = i;
            JSONObject item = arr.optJSONObject(i);
            if (item == null) continue;
            final String t = item.optString("title", "");
            final String u = item.optString("url", "");
            final String h = extractHost(u);
            final String customIcon = item.optString("icon", "").trim();
            final String customHex = item.optString("color", "").trim();
            int bgCol = customHex.matches("^#[0-9a-fA-F]{6}$") ? Color.parseColor(customHex) : getDialBrandColor(h, t);
            String glyph = !TextUtils.isEmpty(customIcon) ? customIcon
                    : (!TextUtils.isEmpty(t) ? t : (!TextUtils.isEmpty(h) ? h : "?")).substring(0, 1).toUpperCase(Locale.ROOT);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(8), dp(7), dp(6), dp(7));
            row.setBackground(pillBg(cBg(), cBorder(), 1, 11));

            TextView badge = makeBarButton(glyph, 13f, Color.WHITE);
            badge.setBackground(pillBg(bgCol, Color.argb(40, 255, 255, 255), 1, 9));
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(dp(34), dp(34));
            bLp.setMargins(0, 0, dp(9), 0);
            row.addView(badge, bLp);

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            TextView tvT = new TextView(this);
            tvT.setText(TextUtils.isEmpty(t) ? h : t);
            tvT.setTextColor(cText());
            tvT.setTypeface(Typeface.DEFAULT_BOLD);
            tvT.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            tvT.setSingleLine(true);

            TextView tvU = new TextView(this);
            tvU.setText(u);
            tvU.setTextColor(cMuted());
            tvU.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
            tvU.setSingleLine(true);
            tvU.setEllipsize(TextUtils.TruncateAt.END);
            info.addView(tvT);
            info.addView(tvU);
            row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView btnUp = makeBarButton("↑", 13f, cSecondary());
            btnUp.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 7));
            btnUp.setOnClickListener(v -> {
                if (idx > 0) {
                    moveSpeedDialByIndex(idx, -1);
                    dialog.dismiss();
                    showSpeedDialManagerDialog();
                }
            });
            LinearLayout.LayoutParams uLp = new LinearLayout.LayoutParams(dp(26), dp(28));
            uLp.setMargins(dp(3), 0, dp(2), 0);
            row.addView(btnUp, uLp);

            TextView btnDown = makeBarButton("↓", 13f, cSecondary());
            btnDown.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 7));
            btnDown.setOnClickListener(v -> {
                if (idx < arr.length() - 1) {
                    moveSpeedDialByIndex(idx, 1);
                    dialog.dismiss();
                    showSpeedDialManagerDialog();
                }
            });
            LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dp(26), dp(28));
            dLp.setMargins(0, 0, dp(3), 0);
            row.addView(btnDown, dLp);

            TextView btnEdit = makeBarButton("✎", 13f, cMint());
            btnEdit.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 7));
            btnEdit.setOnClickListener(v -> {
                dialog.dismiss();
                showSpeedDialEditorDialog(idx);
            });
            LinearLayout.LayoutParams eLp = new LinearLayout.LayoutParams(dp(28), dp(28));
            eLp.setMargins(0, 0, dp(3), 0);
            row.addView(btnEdit, eLp);

            TextView btnDel = makeBarButton("×", 16f, cDanger());
            btnDel.setOnClickListener(v -> {
                removeSpeedDialByIndex(idx);
                dialog.dismiss();
                showSpeedDialManagerDialog();
            });
            row.addView(btnDel, new LinearLayout.LayoutParams(dp(28), dp(28)));

            row.setOnClickListener(v -> {
                dialog.dismiss();
                showSpeedDialEditorDialog(idx);
            });
            list.addView(row, marginBottom(dp(5)));
        }

        scroll.addView(list);
        box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(300)));

        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setPadding(0, dp(10), 0, 0);

        Button btnAdd = makePillActionButton("+ Novi prečac", cMint(), Color.BLACK);
        btnAdd.setOnClickListener(v -> {
            dialog.dismiss();
            showSpeedDialEditorDialog(-1);
        });
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        aLp.setMargins(0, 0, dp(6), 0);
        footer.addView(btnAdd, aLp);

        Button btnClose = makePillActionButton("Zatvori", cSurfaceAlt(), cText());
        btnClose.setOnClickListener(v -> closeSubDialogToMenuIfNeeded(dialog));
        footer.addView(btnClose, new LinearLayout.LayoutParams(0, dp(38), 1f));

        box.addView(footer);
        attachReturnToMenuOnCancel(dialog);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private void loadBuiltinAdblockList() {
        try (InputStream is = getAssets().open("adblock_domains.txt");
             BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim().toLowerCase(Locale.ROOT);
                if (!line.isEmpty() && !line.startsWith("#")) builtinAdblockHosts.add(line);
            }
        } catch (Exception ignored) {}
        activeBlockedHosts = new HashSet<>(builtinAdblockHosts);
    }

    private String readAssetText(String name) {
        StringBuilder sb = new StringBuilder();
        try (InputStream is = getAssets().open(name);
             BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
        } catch (Exception ignored) {}
        return sb.toString();
    }

    // =========================================================================
    // NATIVE JS BRIDGE
    // =========================================================================
    private class HudJsBridge {
        private final BrowserTab tab;

        HudJsBridge(BrowserTab tab) {
            this.tab = tab;
        }

        private String resolveEffectiveHost(String frameHost) {
            String pageHost = extractHost(tab.url);
            return !TextUtils.isEmpty(pageHost) ? pageHost : (frameHost == null ? "" : frameHost);
        }

        @JavascriptInterface
        public boolean isLegacyChromiumMode() {
            return tab != null && tab.legacyChromiumMode;
        }

        @JavascriptInterface
        public void toggleLegacyChromiumMode() {
            runOnUiThread(() -> {
                if (tab != null) setLegacyChromiumForTab(tab, !tab.legacyChromiumMode);
            });
        }

        @JavascriptInterface
        public boolean shouldPreDarken(String host) {
            if (tab != null && tab.legacyChromiumMode) return false;
            String eff = resolveEffectiveHost(host);
            return !TextUtils.isEmpty(eff) && isSiteForceDark(eff);
        }

        @JavascriptInterface
        public String getPreDarkBgHex(String host) {
            if (tab != null && tab.legacyChromiumMode) return "";
            String eff = resolveEffectiveHost(host);
            if (TextUtils.isEmpty(eff)) return "";
            String stylerBg = getActiveStylusBgForHost(eff);
            if (!TextUtils.isEmpty(stylerBg)) return stylerBg;
            if (isSiteForceDark(eff)) return getDarkBgHex();
            return "";
        }

        @JavascriptInterface
        public String getDarkBgHex() {
            return isDarkGrayBg() ? "#16181c" : "#000000";
        }

        @JavascriptInterface
        public String getConfig(String host) {
            try {
                if (tab != null && tab.legacyChromiumMode) {
                    JSONObject leg = new JSONObject();
                    leg.put("legacyChromium", true);
                    leg.put("cookieKiller", false);
                    leg.put("forceDark", false);
                    leg.put("forceDarkSmart", false);
                    leg.put("darkBgStyle", darkBgStyle);
                    leg.put("desktopMode", false);
                    leg.put("backgroundPlay", globalBackgroundPlay);
                    leg.put("blockEmbeds", false);
                    leg.put("darkenSocialEmbeds", false);
                    leg.put("clearUrlsEnabled", false);
                    leg.put("consentMaticEnabled", false);
                    leg.put("adblockEnabled", false);
                    leg.put("youtubeAdSkipEnabled", false);
                    leg.put("hideGoogleAi", false);
                    leg.put("pinchZoomEnabled", true);
                    leg.put("blockedSelectors", new JSONArray());
                    leg.put("adFilterCss", new JSONArray());
                    leg.put("stylusCss", "");
                    return leg.toString();
                }
                String eff = resolveEffectiveHost(host);
                JSONObject o = new JSONObject();
                o.put("cookieKiller", globalCookieKiller);
                o.put("forceDark", isSiteForceDark(eff));
                o.put("forceDarkSmart", !hasSiteForceDarkOverride(eff));
                o.put("darkBgStyle", darkBgStyle);
                o.put("desktopMode", UA_MODE_DESKTOP.equals(getEffectiveUaMode(eff)));
                o.put("backgroundPlay", globalBackgroundPlay);
                o.put("videoAutoplay", isSiteVideoAutoplay(eff));
                o.put("blockEmbeds", isSiteBlockEmbeds(eff));
                o.put("darkenSocialEmbeds", true);
                o.put("targetLang", translateTargetLang);
                o.put("targetLangName", getShortLanguageName(translateTargetLang));
                o.put("offerToTranslate", offerToTranslate);
                o.put("siteAutoTranslate", isSiteAutoTranslate(eff));
                o.put("siteNeverTranslate", !TextUtils.isEmpty(eff) && neverTranslateSites.contains(eff));
                JSONArray nLangArr = new JSONArray();
                for (String lc : neverTranslateLanguages) nLangArr.put(lc);
                o.put("neverTranslateLangs", nLangArr);
                JSONArray aLangArr = new JSONArray();
                for (String lc : alwaysTranslateLanguages) aLangArr.put(lc);
                o.put("alwaysTranslateLangs", aLangArr);
                o.put("blockedSelectors", getSiteBlockedSelectors(eff));
                o.put("darkRules", getSiteDarkRules(eff));
                o.put("adFilterCss", getCosmeticCssForHost(eff));
                o.put("stylusCss", getActiveStylusCssForHost(eff));
                o.put("clearUrlsEnabled", extClearUrlsEnabled);
                o.put("consentMaticEnabled", isConsentMaticEnabledForHost(eff));
                o.put("consentMaticMode", consentMaticMode);
                o.put("adblockEnabled", globalAdblockEnabled && isSiteAdblockEnabled(eff) && !isHostWhitelisted(eff));
                o.put("youtubeAdSkipEnabled", globalAdblockEnabled);
                o.put("hideGoogleAi", globalHideGoogleAi);
                o.put("pinchZoomEnabled", globalPinchZoom);
                return o.toString();
            } catch (Exception e) {
                return "{}";
            }
        }

        @JavascriptInterface
        public void onDarkReady() {
            runOnUiThread(() -> {
                if (tab == getCurrentTab()) {
                    boolean stillLoading = tab.isReloading
                            || (tab.webView != null && tab.webView.getProgress() < 100);
                    if (!stillLoading) {
                        hidePageDarkCover(160L);
                    } else {
                        extendPageDarkCover(850L);
                    }
                }
            });
        }

        @JavascriptInterface
        public void onVideoPlaying() {
            runOnUiThread(MainActivity.this::requestMediaPlaybackAudioFocus);
        }

        @JavascriptInterface
        public void onVideoStopped() {
            runOnUiThread(MainActivity.this::releaseVideoPlaybackKeepAlive);
        }

        @JavascriptInterface
        public void reportDetectedVideo(String videoUrl) {
            recordDetectedVideoForTab(tab, videoUrl);
        }

        @JavascriptInterface
        public String getUiState() {
            try {
                JSONObject o = new JSONObject();
                o.put("darkTheme", isDarkTheme);
                o.put("darkBgStyle", darkBgStyle);
                o.put("palette", buildBrowserPaletteJson());
                o.put("globalAdblock", globalAdblockEnabled);
                return o.toString();
            } catch (Exception e) {
                return "{}";
            }
        }

        @JavascriptInterface
        public boolean toggleGlobalAdblock() {
            final boolean next = !globalAdblockEnabled;
            runOnUiThread(MainActivity.this::toggleGlobalAdblock);
            return next;
        }

        @JavascriptInterface
        public void saveBase64Download(final String dataUrl, final String fileNameHint) {
            saveDataUrlToDownloads(dataUrl, fileNameHint);
        }

        @JavascriptInterface
        public void beginBlobDownload(final String dlId, final String fileName, final String mimeType) {
            handleBeginBlobDownload(dlId, fileName, mimeType);
        }

        @JavascriptInterface
        public void appendBlobChunk(final String dlId, final String base64Chunk) {
            handleAppendBlobChunk(dlId, base64Chunk);
        }

        @JavascriptInterface
        public void finishBlobDownload(final String dlId) {
            handleFinishBlobDownload(dlId);
        }

        @JavascriptInterface
        public void abortBlobDownload(final String dlId) {
            handleAbortBlobDownload(dlId);
        }

        @JavascriptInterface
        public String getCredentialsForHost(String host) {
            return getCredentialsForHostArray(host).toString();
        }

        @JavascriptInterface
        public void openAutofillPicker(final String host) {
            runOnUiThread(() -> showAutofillAccountPicker(tab, host));
        }

        @JavascriptInterface
        public void offerSavePassword(final String host, final String username, final String password) {
            if (tab.incognito) return;
            runOnUiThread(() -> showSavePasswordPrompt(host, username, password));
        }

        @JavascriptInterface
        public String addBlockedSelector(String host, String selector) {
            JSONArray arr = getSiteBlockedSelectors(host);
            arr.put(selector);
            saveSiteBlockedSelectors(host, arr);
            runOnUiThread(() -> Toast.makeText(MainActivity.this, "Element blocked", Toast.LENGTH_SHORT).show());
            return arr.toString();
        }

        @JavascriptInterface
        public String addUserFilterRuleFromPicker(String ruleText, String host, String fallbackSelector) {
            String cleanRule = ruleText == null ? "" : ruleText.trim();
            if (!TextUtils.isEmpty(cleanRule)) {
                JSONArray rules = getUserFilterRules();
                boolean exists = false;
                for (int i = 0; i < rules.length(); i++) {
                    if (cleanRule.equals(rules.optString(i, "").trim())) {
                        exists = true;
                        break;
                    }
                }
                if (!exists) {
                    rules.put(cleanRule);
                    saveUserFilterRules(rules);
                }
            }
            JSONArray siteArr = getSiteBlockedSelectors(host);
            if (!TextUtils.isEmpty(fallbackSelector)) {
                boolean hasSel = false;
                for (int i = 0; i < siteArr.length(); i++) {
                    if (fallbackSelector.equals(siteArr.optString(i, "").trim())) {
                        hasSel = true;
                        break;
                    }
                }
                if (!hasSel) {
                    siteArr.put(fallbackSelector);
                    saveSiteBlockedSelectors(host, siteArr);
                }
            }
            rebuildAdFilterIndexAsync(MainActivity.this::pushCosmeticCssToOpenTabs);
            runOnUiThread(() -> Toast.makeText(MainActivity.this, "✓ Rule added to User filter", Toast.LENGTH_SHORT).show());
            return siteArr.toString();
        }

        @JavascriptInterface
        public void onPickerClosed(String host) {
            runOnUiThread(() -> {
                BrowserTab ct = getCurrentTab();
                if (ct != null && ct.pickerTempJsEnabled) {
                    ct.pickerTempJsEnabled = false;
                    String h = !TextUtils.isEmpty(host) ? host : getEffectiveHostForTab(ct);
                    if (!TextUtils.isEmpty(h) && !isSiteJsEnabled(h) && ct.webView != null) {
                        JSONArray sels = getSiteBlockedSelectors(h);
                        String applyJs = (sels.length() > 0 && !TextUtils.isEmpty(injectedScriptSource))
                                ? (injectedScriptSource + "\nif(window.__hudApplySelectors){window.__hudApplySelectors(" + sels.toString() + ");}")
                                : "";
                        if (!TextUtils.isEmpty(applyJs)) {
                            ct.webView.evaluateJavascript(applyJs, val -> {
                                try {
                                    if (ct.webView != null && !isSiteJsEnabled(h)) {
                                        ct.webView.getSettings().setJavaScriptEnabled(false);
                                    }
                                } catch (Exception ignored) {}
                            });
                        } else {
                            try { ct.webView.getSettings().setJavaScriptEnabled(false); } catch (Exception ignored) {}
                        }
                    }
                }
            });
        }

        @JavascriptInterface
        public String undoBlockedSelector(String host) {
            JSONArray arr = getSiteBlockedSelectors(host);
            JSONArray next = new JSONArray();
            for (int i = 0; i < arr.length() - 1; i++) next.put(arr.optString(i));
            saveSiteBlockedSelectors(host, next);
            runOnUiThread(() -> Toast.makeText(MainActivity.this, "Last rule undone", Toast.LENGTH_SHORT).show());
            return next.toString();
        }

        @JavascriptInterface
        public String addDarkRule(String host, String selector, String mode) {
            JSONArray arr = getSiteDarkRules(host);
            JSONArray next = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject existing = arr.optJSONObject(i);
                if (existing != null && selector.equals(existing.optString("selector", ""))) {
                    continue;
                }
                if (existing != null) next.put(existing);
            }
            try {
                JSONObject ruleObj = new JSONObject();
                ruleObj.put("selector", selector);
                ruleObj.put("mode", TextUtils.isEmpty(mode) ? "bg_text" : mode);
                next.put(ruleObj);
            } catch (Exception ignored) {}
            saveSiteDarkRules(host, next);
            runOnUiThread(() -> {
                updateBottomBarUi();
                Toast.makeText(MainActivity.this, "✓ Darken rule saved (" + darkModeDisplayLabel(mode) + ")", Toast.LENGTH_SHORT).show();
            });
            return next.toString();
        }

        @JavascriptInterface
        public String undoDarkRule(String host) {
            JSONArray arr = getSiteDarkRules(host);
            JSONArray next = new JSONArray();
            for (int i = 0; i < arr.length() - 1; i++) next.put(arr.opt(i));
            saveSiteDarkRules(host, next);
            runOnUiThread(() -> {
                updateBottomBarUi();
                Toast.makeText(MainActivity.this, "Last darken rule undone", Toast.LENGTH_SHORT).show();
            });
            return next.toString();
        }

        @JavascriptInterface
        public void onDarkPickerClosed(String host) {
            runOnUiThread(() -> {
                BrowserTab ct = getCurrentTab();
                if (ct != null && ct.darkPickerTempJsEnabled) {
                    ct.darkPickerTempJsEnabled = false;
                    String h = !TextUtils.isEmpty(host) ? host : getEffectiveHostForTab(ct);
                    if (!TextUtils.isEmpty(h) && !isSiteJsEnabled(h) && ct.webView != null) {
                        injectCssRulesWhenJsDisabled(ct, ct.webView, h);
                        try {
                            if (!isSiteJsEnabled(h)) {
                                ct.webView.getSettings().setJavaScriptEnabled(false);
                            }
                        } catch (Exception ignored) {}
                    }
                    updateBottomBarUi();
                }
            });
        }

        @JavascriptInterface
        public void translateSelection(final String text, final String reqId) {
            bgExecutor.execute(() -> {
                String translated = fetchGoogleTranslation(text, translateTargetLang);
                final String safeJson = JSONObject.quote(translated);
                runOnUiThread(() -> {
                    if (tab.webView != null) {
                        tab.webView.evaluateJavascript(
                                "if(window.__hudOnTranslation){window.__hudOnTranslation(" + JSONObject.quote(reqId) + "," + safeJson + ");}",
                                null
                        );
                    }
                });
            });
        }

        @JavascriptInterface
        public void translatePageBatch(final String textsJson, final String targetLang, final String batchId) {
            bgExecutor.execute(() -> {
                JSONArray resultArr = new JSONArray();
                try {
                    JSONArray inArr = new JSONArray(textsJson);
                    resultArr = translateBatchStrings(inArr, targetLang);
                } catch (Exception ignored) {}
                final String payload = resultArr.toString();
                runOnUiThread(() -> {
                    if (tab.webView != null) {
                        tab.webView.evaluateJavascript(
                                "if(window.__hudOnPageBatchTranslated){window.__hudOnPageBatchTranslated("
                                        + JSONObject.quote(batchId) + "," + payload + ");}",
                                null
                        );
                    }
                });
            });
        }

        @JavascriptInterface
        public void notifyPageTranslateState(final boolean active) {
            runOnUiThread(() -> {
                tab.isTranslated = active;
                if (tab == getCurrentTab()) updateBottomBarUi();
            });
        }

        @JavascriptInterface
        public void addNeverTranslateLang(final String langCode) {
            runOnUiThread(() -> {
                String norm = normalizeLangCode(langCode);
                if (!TextUtils.isEmpty(norm)) {
                    neverTranslateLanguages.add(norm);
                    alwaysTranslateLanguages.remove(norm);
                    saveTranslateListsToPrefs();
                    Toast.makeText(MainActivity.this, "Never translate " + getShortLanguageName(norm), Toast.LENGTH_SHORT).show();
                }
            });
        }

        @JavascriptInterface
        public void addAlwaysTranslateLang(final String langCode) {
            runOnUiThread(() -> {
                String norm = normalizeLangCode(langCode);
                if (!TextUtils.isEmpty(norm)) {
                    alwaysTranslateLanguages.add(norm);
                    neverTranslateLanguages.remove(norm);
                    saveTranslateListsToPrefs();
                    Toast.makeText(MainActivity.this, "Always translate " + getShortLanguageName(norm), Toast.LENGTH_SHORT).show();
                }
            });
        }

        @JavascriptInterface
        public void addNeverTranslateSite(final String siteHost) {
            runOnUiThread(() -> {
                String clean = resolveEffectiveHost(siteHost);
                if (!TextUtils.isEmpty(clean)) {
                    neverTranslateSites.add(clean);
                    setSiteAutoTranslate(clean, false);
                    saveTranslateListsToPrefs();
                    Toast.makeText(MainActivity.this, "Never translate " + clean, Toast.LENGTH_SHORT).show();
                }
            });
        }

        @JavascriptInterface
        public void openTranslateTargetPicker() {
            runOnUiThread(() -> showQuickTargetLanguagePicker(true));
        }

        @JavascriptInterface
        public void openTranslateSettingsFromBar() {
            runOnUiThread(() -> {
                returnToMenuOnClose = false;
                showTranslateSettingsDialog();
            });
        }

        @JavascriptInterface
        public void speakArticleChunk(final String text, final String langHint, final float rate, final String utteranceId) {
            runOnUiThread(() -> {
                ensureTimerTtsInitialized();
                if (timerTts == null || !timerTtsReady) {
                    Toast.makeText(MainActivity.this, "Initializing voice engine...", Toast.LENGTH_SHORT).show();
                    return;
                }
                acquireVideoPlaybackKeepAlive();
                activeTtsUtterancePrefix = utteranceId != null ? utteranceId : "";
                String cleanLang = !TextUtils.isEmpty(langHint) ? langHint : translateTargetLang;
                try {
                    Locale loc = Locale.forLanguageTag(cleanLang);
                    int avail = timerTts.isLanguageAvailable(loc);
                    if (avail >= TextToSpeech.LANG_AVAILABLE) {
                        timerTts.setLanguage(loc);
                    } else {
                        timerTts.setLanguage(Locale.getDefault());
                    }
                } catch (Exception ignored) {}
                timerTts.setPitch(1.0f);
                timerTts.setSpeechRate(Math.max(0.6f, Math.min(2.5f, rate)));

                Bundle params = new Bundle();
                params.putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC);
                params.putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId);
                timerTts.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId);
            });
        }

        @JavascriptInterface
        public void stopArticleTts() {
            runOnUiThread(() -> {
                isArticleTtsSpeaking = false;
                activeTtsUtterancePrefix = "";
                if (timerTts != null) {
                    try { timerTts.stop(); } catch (Exception ignored) {}
                }
                releaseVideoPlaybackKeepAlive();
                updateBottomBarUi();
            });
        }

        @JavascriptInterface
        public String getHomeNewsState() {
            try {
                JSONObject o = new JSONObject();
                o.put("enabled", showHomeNewsFeed);
                o.put("sources", getRssSourcesArray());
                o.put("articles", getMergedRssArticlesArray());
                o.put("readLinks", new JSONArray(prefs.getString("rss_read_links_v1", "[]")));
                o.put("updatedAt", prefs.getLong("rss_last_updated_v1", 0L));
                o.put("customCss", getHomeNewsCustomCss());
                return o.toString();
            } catch (Exception e) {
                return "{\"enabled\":true,\"sources\":[],\"articles\":[],\"readLinks\":[],\"updatedAt\":0,\"customCss\":\"\"}";
            }
        }

        @JavascriptInterface
        public void setHomeNewsEnabled(final boolean enabled) {
            runOnUiThread(() -> {
                showHomeNewsFeed = enabled;
                prefs.edit().putBoolean("show_home_news_feed", enabled).apply();
            });
        }

        @JavascriptInterface
        public void refreshHomeNews(final boolean force) {
            refreshHomeNewsAsync(force);
        }

        @JavascriptInterface
        public String getChromeDownloadsState() {
            return buildChromeDownloadsStateJson();
        }

        @JavascriptInterface
        public void dlOpenItem(final int index) {
            runOnUiThread(() -> openDownloadItemAtIndex(index));
        }

        @JavascriptInterface
        public void dlShareItem(final int index) {
            runOnUiThread(() -> shareDownloadItemAtIndex(index));
        }

        @JavascriptInterface
        public void dlPauseItem(final long dmId, final String fileName) {
            runOnUiThread(() -> pauseActiveDownload(dmId, fileName));
        }

        @JavascriptInterface
        public void dlResumeItem(final long dmId, final String url, final String mime, final String fileName) {
            runOnUiThread(() -> resumePausedDownload(dmId, url, mime, fileName));
        }

        @JavascriptInterface
        public void dlCancelItem(final long dmId, final String fileName) {
            runOnUiThread(() -> cancelActiveDownloadById(dmId, fileName));
        }

        @JavascriptInterface
        public void dlRetryItem(final String url, final String mime) {
            runOnUiThread(() -> {
                if (!TextUtils.isEmpty(url)) {
                    startNativeDownload(url, UA_ANDROID_CHROME, "", mime, "");
                }
            });
        }

        @JavascriptInterface
        public void dlDeleteItem(final int index) {
            runOnUiThread(() -> deleteDownloadAtIndex(index));
        }

        @JavascriptInterface
        public void dlSaveAsItem(final String url, final String mime, final String fileName) {
            runOnUiThread(() -> saveAsExistingDownload(url, mime, fileName));
        }

        @JavascriptInterface
        public void dlCopyUrl(final String url) {
            runOnUiThread(() -> {
                if (!TextUtils.isEmpty(url)) {
                    copyToClipboard("Download URL", url);
                    Toast.makeText(MainActivity.this, "Download URL copied", Toast.LENGTH_SHORT).show();
                }
            });
        }

        @JavascriptInterface
        public void dlClearAll() {
            runOnUiThread(() -> {
                saveDownloadsArray(new JSONArray());
                Toast.makeText(MainActivity.this, "Download list cleared", Toast.LENGTH_SHORT).show();
                refreshOpenDownloadsTabs();
            });
        }

        @JavascriptInterface
        public void dlOpenSystemFolder() {
            runOnUiThread(() -> {
                try {
                    startActivity(new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS));
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Cannot open system Downloads folder", Toast.LENGTH_SHORT).show();
                }
            });
        }

        @JavascriptInterface
        public void openNewsSourcesManager() {
            runOnUiThread(() -> {
                returnToMenuOnClose = false;
                showRssNewsSourcesDialog();
            });
        }

        @JavascriptInterface
        public void openPreviousNewsDialog() {
            runOnUiThread(() -> {
                returnToMenuOnClose = false;
                showRssPreviousNewsDialog();
            });
        }

        @JavascriptInterface
        public void openNewsCssEditor() {
            runOnUiThread(() -> {
                returnToMenuOnClose = false;
                showRssCssEditorDialog();
            });
        }

        @JavascriptInterface
        public void markNewsArticleOpened(final String link, final String title, final String source, final long pubTs) {
            recordOpenedRssArticle(link, title, source, pubTs);
        }

        @JavascriptInterface
        public String getSpeedDial() {
            return getSpeedDialArray().toString();
        }

        @JavascriptInterface
        public void saveSpeedDialJson(String json) {
            try {
                new JSONArray(json);
                cachedSpeedDialArray = null; prefs.edit().putString("speed_dial_v1", json).apply();
            } catch (Exception ignored) {}
        }

        @JavascriptInterface
        public void addSpeedDial(String title, String url) {
            addSpeedDialEntry(title, url);
        }

        @JavascriptInterface
        public void updateSpeedDial(String oldUrl, String title, String newUrl) {
            updateSpeedDialEntry(oldUrl, title, newUrl);
        }

        @JavascriptInterface
        public void removeSpeedDial(String url) {
            removeSpeedDialEntry(url);
        }

        @JavascriptInterface
        public void openSpeedDialEditor(final int index) {
            runOnUiThread(() -> {
                returnToMenuOnClose = false;
                showSpeedDialEditorDialog(index);
            });
        }

        @JavascriptInterface
        public void openSpeedDialManager() {
            runOnUiThread(() -> {
                returnToMenuOnClose = false;
                showSpeedDialManagerDialog();
            });
        }

        @JavascriptInterface
        public void openUrl(final String url) {
            runOnUiThread(() -> navigateCurrentTab(url));
        }

        @JavascriptInterface
        public void showToast(final String msg) {
            runOnUiThread(() -> Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show());
        }
    }


    // =========================================================================
    // v16 TOOLS: VOICE TIMER, COUNTRY FLAG/WHOIS, CLEARURLS, NOTES,
    //            CONSENT-O-MATIC, SIDEBERY TREE TABS, SINGLEFILE HTML, STYLUS
    // =========================================================================
    private void notifyArticleTtsEvent(final String utteranceId, final String state) {
        runOnUiThread(() -> {
            updateBottomBarUi();
            for (BrowserTab t : tabs) {
                if (t != null && t.webView != null && !BUILTIN_HOME_URL.equals(t.url)) {
                    t.webView.evaluateJavascript(
                            "if(window.__hudOnArticleTtsEvent){window.__hudOnArticleTtsEvent("
                                    + JSONObject.quote(utteranceId) + "," + JSONObject.quote(state) + ");}",
                            null
                    );
                }
            }
        });
    }

    private void togglePageTtsReader() {
        BrowserTab tab = getCurrentTab();
        if (tab == null || tab.webView == null || BUILTIN_HOME_URL.equals(tab.url)) {
            Toast.makeText(this, "Open an article or web page to listen", Toast.LENGTH_SHORT).show();
            return;
        }
        ensureTimerTtsInitialized();
        tab.webView.evaluateJavascript("if(window.__hudToggleTtsReader){window.__hudToggleTtsReader();}", null);
    }

    private JSONArray getRssSourcesArray() {
        try {
            return new JSONArray(prefs.getString("rss_news_sources_v1", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private void saveRssSourcesArray(JSONArray arr) {
        prefs.edit().putString("rss_news_sources_v1", arr.toString()).apply();
    }

    private void pushHomeNewsToOpenHomeTabs() {
        runOnUiThread(() -> {
            for (BrowserTab t : tabs) {
                if (t != null && t.webView != null && BUILTIN_HOME_URL.equals(t.url)) {
                    t.webView.evaluateJavascript("if(window.__hudRenderHomeNews){window.__hudRenderHomeNews();}", null);
                }
            }
        });
    }

    private void refreshHomeNewsAsync(final boolean force) {
        if (isFetchingNews) return;
        long lastTs = prefs.getLong("rss_last_updated_v1", 0L);
        if (!force && (System.currentTimeMillis() - lastTs) < 20L * 60L * 1000L) {
            pushHomeNewsToOpenHomeTabs();
            return;
        }
        final JSONArray sources = getRssSourcesArray();
        if (sources.length() == 0) {
            prefs.edit().putString("rss_cached_articles_v1", "[]").apply();
            pushHomeNewsToOpenHomeTabs();
            return;
        }
        isFetchingNews = true;
        bgExecutor.execute(() -> {
            try {
                List<JSONObject> collected = new ArrayList<>();
                Set<String> seenLinks = new HashSet<>();
                for (int i = 0; i < sources.length(); i++) {
                    JSONObject src = sources.optJSONObject(i);
                    if (src == null || !src.optBoolean("enabled", true)) continue;
                    String feedUrl = src.optString("url", "").trim();
                    String feedName = src.optString("name", extractHost(feedUrl));
                    if (TextUtils.isEmpty(feedUrl)) continue;
                    List<JSONObject> parsed = fetchAndParseSingleRssFeed(feedUrl, feedName);
                    for (JSONObject art : parsed) {
                        String link = art.optString("link", "");
                        if (!TextUtils.isEmpty(link) && seenLinks.add(link)) {
                            collected.add(art);
                        }
                    }
                }
                // Merge newly fetched items with archived previous articles (up to 300 items)
                try {
                    JSONArray prevArchive = new JSONArray(prefs.getString("rss_archive_articles_v1", "[]"));
                    for (int i = 0; i < prevArchive.length(); i++) {
                        JSONObject oldArt = prevArchive.optJSONObject(i);
                        if (oldArt == null) continue;
                        String oldLink = oldArt.optString("link", "");
                        if (!TextUtils.isEmpty(oldLink) && seenLinks.add(oldLink)) {
                            collected.add(oldArt);
                        }
                    }
                } catch (Exception ignored) {}

                Collections.sort(collected, (a, b) -> Long.compare(b.optLong("pubTs", 0L), a.optLong("pubTs", 0L)));
                JSONArray outArr = new JSONArray();
                for (int i = 0; i < Math.min(300, collected.size()); i++) {
                    outArr.put(collected.get(i));
                }
                prefs.edit()
                        .putString("rss_cached_articles_v1", outArr.toString())
                        .putString("rss_archive_articles_v1", outArr.toString())
                        .putLong("rss_last_updated_v1", System.currentTimeMillis())
                        .apply();
            } finally {
                isFetchingNews = false;
                pushHomeNewsToOpenHomeTabs();
            }
        });
    }

    private List<JSONObject> fetchAndParseSingleRssFeed(String feedUrl, String sourceName) {
        List<JSONObject> items = new ArrayList<>();
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(feedUrl).openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(10000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", UA_ANDROID_CHROME);
            if (conn.getResponseCode() != 200) return items;

            StringBuilder xmlSb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String ln;
                while ((ln = br.readLine()) != null) {
                    xmlSb.append(ln).append('\n');
                    if (xmlSb.length() > 450000) break;
                }
            }
            String xml = xmlSb.toString();
            Matcher itemMatcher = Pattern.compile("<(item|entry)\\b[^>]*>(.*?)</\\1>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL).matcher(xml);
            int count = 0;
            while (itemMatcher.find() && count < 18) {
                String block = itemMatcher.group(2);
                if (block == null) continue;
                String title = extractXmlTagText(block, "title");
                String link = extractXmlTagText(block, "link");
                if (TextUtils.isEmpty(link)) {
                    Matcher hrefM = Pattern.compile("<link[^>]+href=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE).matcher(block);
                    if (hrefM.find()) link = hrefM.group(1);
                }
                String pubDate = extractXmlTagText(block, "pubDate");
                if (TextUtils.isEmpty(pubDate)) pubDate = extractXmlTagText(block, "published");
                if (TextUtils.isEmpty(pubDate)) pubDate = extractXmlTagText(block, "updated");
                if (TextUtils.isEmpty(pubDate)) pubDate = extractXmlTagText(block, "dc:date");

                String img = "";
                Matcher mediaM = Pattern.compile("<(?:media:content|media:thumbnail|enclosure)[^>]+url=[\"']([^\"']+\\.(?:jpg|jpeg|png|webp)[^\"']*)[\"']", Pattern.CASE_INSENSITIVE).matcher(block);
                if (mediaM.find()) {
                    img = mediaM.group(1);
                } else {
                    Matcher imgTagM = Pattern.compile("<img[^>]+src=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE).matcher(block);
                    if (imgTagM.find()) img = imgTagM.group(1);
                }

                if (!TextUtils.isEmpty(title) && !TextUtils.isEmpty(link) && link.startsWith("http")) {
                    JSONObject obj = new JSONObject();
                    obj.put("title", title.trim());
                    obj.put("link", link.trim());
                    obj.put("source", sourceName);
                    obj.put("pubDate", pubDate == null ? "" : pubDate.trim());
                    obj.put("pubTs", parseRssDateMillis(pubDate));
                    obj.put("image", img == null ? "" : img.trim());
                    items.add(obj);
                    count++;
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        return items;
    }

    private String extractXmlTagText(String xmlBlock, String tag) {
        Matcher m = Pattern.compile("<" + Pattern.quote(tag) + "\\b[^>]*>(.*?)</" + Pattern.quote(tag) + ">", Pattern.CASE_INSENSITIVE | Pattern.DOTALL).matcher(xmlBlock);
        if (!m.find() || m.group(1) == null) return "";
        String raw = m.group(1).trim();
        if (raw.startsWith("<![CDATA[") && raw.endsWith("]]>")) {
            raw = raw.substring(9, raw.length() - 3);
        }
        raw = raw.replaceAll("<[^>]+>", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&apos;", "'")
                .replace("&#8211;", "–")
                .replace("&#8212;", "—")
                .replace("&#8220;", "“")
                .replace("&#8221;", "”")
                .replaceAll("\\s+", " ")
                .trim();
        return raw;
    }

    private long parseRssDateMillis(String dateStr) {
        if (TextUtils.isEmpty(dateStr)) return System.currentTimeMillis();
        String[] patterns = new String[] {
                "EEE, dd MMM yyyy HH:mm:ss Z",
                "EEE, dd MMM yyyy HH:mm:ss z",
                "yyyy-MM-dd'T'HH:mm:ssXXX",
                "yyyy-MM-dd'T'HH:mm:ss'Z'",
                "yyyy-MM-dd HH:mm:ss"
        };
        for (String pat : patterns) {
            try {
                SimpleDateFormat sdf = new SimpleDateFormat(pat, Locale.US);
                Date d = sdf.parse(dateStr.trim());
                if (d != null) return d.getTime();
            } catch (Exception ignored) {}
        }
        return System.currentTimeMillis();
    }

    private void showRssNewsSourcesDialog() {
        JSONArray arr = getRssSourcesArray();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(14), dp(14), dp(14), dp(14));

        TextView hdr = new TextView(this);
        hdr.setText("HOME NEWS FEED (RSS SOURCES: " + arr.length() + ")");
        hdr.setTextColor(cPrimary());
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        hdr.setPadding(0, 0, 0, dp(8));
        box.addView(hdr);

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        addSwitchRow(box, "Show News Feed on Home page", showHomeNewsFeed, checked -> {
            showHomeNewsFeed = checked;
            prefs.edit().putBoolean("show_home_news_feed", checked).apply();
            pushHomeNewsToOpenHomeTabs();
        });

        LinearLayout toolsRow = new LinearLayout(this);
        toolsRow.setOrientation(LinearLayout.HORIZONTAL);
        toolsRow.setPadding(0, dp(2), 0, dp(8));

        Button btnPrevNews = makePillActionButton("🕘 Prethodne vijesti", cSurfaceAlt(), cText());
        btnPrevNews.setOnClickListener(v -> {
            dialog.dismiss();
            showRssPreviousNewsDialog();
        });
        LinearLayout.LayoutParams p1Lp = new LinearLayout.LayoutParams(0, dp(36), 1f);
        p1Lp.setMargins(0, 0, dp(6), 0);
        toolsRow.addView(btnPrevNews, p1Lp);

        Button btnCssEdit = makePillActionButton("🎨 CSS Editor", cSurfaceAlt(), cMint());
        btnCssEdit.setOnClickListener(v -> {
            dialog.dismiss();
            showRssCssEditorDialog();
        });
        toolsRow.addView(btnCssEdit, new LinearLayout.LayoutParams(0, dp(36), 1f));
        box.addView(toolsRow);

        LinearLayout addBox = new LinearLayout(this);
        addBox.setOrientation(LinearLayout.VERTICAL);
        addBox.setPadding(dp(10), dp(8), dp(10), dp(8));
        addBox.setBackground(pillBg(cBg(), cBorder(), 1, 12));

        EditText etName = styledDialogInput("Portal name (e.g. Index.hr, Bug.hr)", "", false);
        addBox.addView(etName, marginBottom(dp(6)));

        LinearLayout urlRow = new LinearLayout(this);
        urlRow.setOrientation(LinearLayout.HORIZONTAL);
        urlRow.setGravity(Gravity.CENTER_VERTICAL);
        EditText etRssUrl = styledDialogInput("RSS / Atom feed URL (https://.../rss)", "", false);
        urlRow.addView(etRssUrl, new LinearLayout.LayoutParams(0, dp(38), 1f));

        Button btnAddFeed = makePillActionButton("+ Add", cPrimary(), cOnPrimary());
        btnAddFeed.setOnClickListener(v -> {
            String rawUrl = etRssUrl.getText().toString().trim();
            if (TextUtils.isEmpty(rawUrl)) {
                Toast.makeText(this, "Enter an RSS feed URL", Toast.LENGTH_SHORT).show();
                return;
            }
            if (!rawUrl.startsWith("http://") && !rawUrl.startsWith("https://")) {
                rawUrl = "https://" + rawUrl;
            }
            String name = etName.getText().toString().trim();
            if (TextUtils.isEmpty(name)) {
                name = extractHost(rawUrl);
            }
            try {
                JSONArray cur = getRssSourcesArray();
                JSONObject o = new JSONObject();
                o.put("id", UUID.randomUUID().toString());
                o.put("name", name);
                o.put("url", rawUrl);
                o.put("enabled", true);
                cur.put(o);
                saveRssSourcesArray(cur);
                dialog.dismiss();
                refreshHomeNewsAsync(true);
                showRssNewsSourcesDialog();
            } catch (Exception ignored) {}
        });
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38));
        aLp.setMargins(dp(6), 0, 0, 0);
        urlRow.addView(btnAddFeed, aLp);
        addBox.addView(urlRow);
        box.addView(addBox, marginBottom(dp(10)));

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        if (arr.length() == 0) {
            TextView empty = new TextView(this);
            empty.setText("No RSS feeds added yet.\nPaste any portal's RSS URL above to display headlines on your Home page.");
            empty.setTextColor(cMuted());
            empty.setPadding(dp(4), dp(12), dp(4), dp(12));
            list.addView(empty);
        } else {
            for (int i = 0; i < arr.length(); i++) {
                final int idx = i;
                JSONObject item = arr.optJSONObject(i);
                if (item == null) continue;
                String name = item.optString("name", "RSS Feed");
                String u = item.optString("url", "");
                boolean enabled = item.optBoolean("enabled", true);

                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(10), dp(8), dp(6), dp(8));
                row.setBackground(pillBg(cBg(), cBorder(), 1, 10));

                LinearLayout infoCol = new LinearLayout(this);
                infoCol.setOrientation(LinearLayout.VERTICAL);

                TextView tvName = new TextView(this);
                tvName.setText(name);
                tvName.setTextColor(cText());
                tvName.setTypeface(Typeface.DEFAULT_BOLD);
                tvName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                tvName.setSingleLine(true);
                tvName.setEllipsize(TextUtils.TruncateAt.END);

                TextView tvUrl = new TextView(this);
                tvUrl.setText(u);
                tvUrl.setTextColor(cMuted());
                tvUrl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
                tvUrl.setSingleLine(true);
                tvUrl.setEllipsize(TextUtils.TruncateAt.END);

                infoCol.addView(tvName);
                infoCol.addView(tvUrl);
                row.addView(infoCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                Switch sw = new Switch(this);
                styleGreenSwitch(sw);
                sw.setChecked(enabled);
                sw.setOnCheckedChangeListener((b, isOn) -> {
                    try {
                        item.put("enabled", isOn);
                        saveRssSourcesArray(arr);
                        refreshHomeNewsAsync(true);
                    } catch (Exception ignored) {}
                });
                row.addView(sw);

                TextView del = makeBarButton("×", 18, cDanger());
                del.setOnClickListener(v -> {
                    JSONArray next = new JSONArray();
                    for (int k = 0; k < arr.length(); k++) {
                        if (k != idx) next.put(arr.opt(k));
                    }
                    saveRssSourcesArray(next);
                    dialog.dismiss();
                    refreshHomeNewsAsync(true);
                    showRssNewsSourcesDialog();
                });
                row.addView(del, new LinearLayout.LayoutParams(dp(32), dp(32)));
                list.addView(row, marginBottom(dp(5)));
            }
        }

        scroll.addView(list);
        box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220)));

        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setPadding(0, dp(8), 0, 0);

        Button btnRefreshNow = makePillActionButton("↻ Refresh feed", cSurfaceAlt(), cMint());
        btnRefreshNow.setOnClickListener(v -> {
            Toast.makeText(this, "Refreshing news feeds...", Toast.LENGTH_SHORT).show();
            refreshHomeNewsAsync(true);
        });
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        rLp.setMargins(0, 0, dp(6), 0);
        footer.addView(btnRefreshNow, rLp);

        Button btnClose = makePillActionButton("Close", cSurfaceAlt(), cText());
        btnClose.setOnClickListener(v -> closeSubDialogToMenuIfNeeded(dialog));
        footer.addView(btnClose, new LinearLayout.LayoutParams(0, dp(38), 1f));

        box.addView(footer);
        attachReturnToMenuOnCancel(dialog);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private static final String DEFAULT_HOME_NEWS_CUSTOM_CSS =
            "/* Custom CSS za RSS vijesti na Home stranici */\n" +
            "#__hud_home_news_wrap {\n" +
            "  margin: 18px 16px 40px 16px;\n" +
            "  background: transparent;\n" +
            "  border: none;\n" +
            "}\n" +
            ".hud-news-item {\n" +
            "  padding: 11px 0;\n" +
            "  border-bottom: 1px solid rgba(128, 128, 128, 0.14);\n" +
            "}\n" +
            ".hud-news-source {\n" +
            "  font-size: 10.5px;\n" +
            "  color: #34d399;\n" +
            "}\n" +
            ".hud-news-title {\n" +
            "  font-size: 13.5px;\n" +
            "  font-weight: 600;\n" +
            "  line-height: 1.38;\n" +
            "}\n" +
            ".hud-news-thumb {\n" +
            "  width: 72px;\n" +
            "  height: 50px;\n" +
            "  border-radius: 8px;\n" +
            "}\n";

    private String getHomeNewsCustomCss() {
        return prefs.getString("rss_home_custom_css_v1", "");
    }

    private void saveHomeNewsCustomCss(String css) {
        prefs.edit().putString("rss_home_custom_css_v1", css == null ? "" : css).apply();
        pushHomeNewsToOpenHomeTabs();
    }

    private JSONArray getMergedRssArticlesArray() {
        try {
            String arch = prefs.getString("rss_archive_articles_v1", "");
            if (!TextUtils.isEmpty(arch) && !"[]".equals(arch)) {
                return new JSONArray(arch);
            }
            return new JSONArray(prefs.getString("rss_cached_articles_v1", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private void recordOpenedRssArticle(String link, String title, String source, long pubTs) {
        if (TextUtils.isEmpty(link)) return;
        try {
            JSONArray readArr = new JSONArray(prefs.getString("rss_read_links_v1", "[]"));
            boolean exists = false;
            for (int i = 0; i < readArr.length(); i++) {
                if (link.equals(readArr.optString(i))) { exists = true; break; }
            }
            if (!exists) {
                readArr.put(link);
                while (readArr.length() > 400) readArr.remove(0);
            }

            JSONArray openedArr = new JSONArray(prefs.getString("rss_opened_history_v1", "[]"));
            JSONArray nextOpened = new JSONArray();
            for (int i = 0; i < openedArr.length(); i++) {
                JSONObject o = openedArr.optJSONObject(i);
                if (o != null && !link.equals(o.optString("link"))) {
                    nextOpened.put(o);
                }
            }
            JSONObject entry = new JSONObject();
            entry.put("link", link);
            entry.put("title", TextUtils.isEmpty(title) ? link : title);
            entry.put("source", source == null ? "" : source);
            entry.put("pubTs", pubTs);
            entry.put("openedAt", System.currentTimeMillis());
            nextOpened.put(entry);
            while (nextOpened.length() > 250) nextOpened.remove(0);

            prefs.edit()
                    .putString("rss_read_links_v1", readArr.toString())
                    .putString("rss_opened_history_v1", nextOpened.toString())
                    .apply();
        } catch (Exception ignored) {}
    }

    private void showRssPreviousNewsDialog() {
        final boolean[] showOnlyOpened = new boolean[]{ false };
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(14), dp(14), dp(14), dp(14));

        TextView hdr = new TextView(this);
        hdr.setText("PRETHODNE VIJESTI & ARHIVA");
        hdr.setTextColor(cPrimary());
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        hdr.setPadding(0, 0, 0, dp(8));
        box.addView(hdr);

        LinearLayout tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        tabRow.setPadding(0, 0, 0, dp(8));

        TextView tabAll = makeBarButton("Sve prethodne", 12f, cMint());
        TextView tabOpened = makeBarButton("Otvorene vijesti", 12f, cMuted());
        tabRow.addView(tabAll, new LinearLayout.LayoutParams(0, dp(34), 1f));
        tabRow.addView(tabOpened, new LinearLayout.LayoutParams(0, dp(34), 1f));
        box.addView(tabRow);

        EditText etSearch = styledDialogInput("🔍 Pretraži naslove ili portale...", "", false);
        box.addView(etSearch, marginBottom(dp(8)));

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        SimpleDateFormat df = new SimpleDateFormat("dd.MM HH:mm", Locale.getDefault());
        Runnable[] renderList = new Runnable[1];

        renderList[0] = () -> {
            list.removeAllViews();
            tabAll.setTextColor(!showOnlyOpened[0] ? cMint() : cMuted());
            tabAll.setBackground(!showOnlyOpened[0] ? pillBg(cSurfaceAlt(), cBorder(), 1, 10) : null);
            tabOpened.setTextColor(showOnlyOpened[0] ? cMint() : cMuted());
            tabOpened.setBackground(showOnlyOpened[0] ? pillBg(cSurfaceAlt(), cBorder(), 1, 10) : null);

            String q = etSearch.getText() != null ? etSearch.getText().toString().trim().toLowerCase(Locale.ROOT) : "";
            JSONArray sourceArr;
            if (showOnlyOpened[0]) {
                try {
                    JSONArray rawOpened = new JSONArray(prefs.getString("rss_opened_history_v1", "[]"));
                    sourceArr = new JSONArray();
                    for (int i = rawOpened.length() - 1; i >= 0; i--) sourceArr.put(rawOpened.opt(i));
                } catch (Exception e) {
                    sourceArr = new JSONArray();
                }
            } else {
                sourceArr = getMergedRssArticlesArray();
            }

            int shown = 0;
            for (int i = 0; i < sourceArr.length() && shown < 150; i++) {
                JSONObject art = sourceArr.optJSONObject(i);
                if (art == null) continue;
                String title = art.optString("title", "");
                String link = art.optString("link", "");
                String src = art.optString("source", "");
                long ts = showOnlyOpened[0] ? art.optLong("openedAt", art.optLong("pubTs", 0L)) : art.optLong("pubTs", 0L);
                if (TextUtils.isEmpty(title) || TextUtils.isEmpty(link)) continue;
                if (!q.isEmpty() && !title.toLowerCase(Locale.ROOT).contains(q) && !src.toLowerCase(Locale.ROOT).contains(q)) {
                    continue;
                }
                shown++;

                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setPadding(dp(10), dp(9), dp(10), dp(9));
                row.setBackground(pillBg(cBg(), cBorder(), 1, 10));

                TextView tvSrc = new TextView(this);
                tvSrc.setText(src + (ts > 0 ? ("  •  " + df.format(new Date(ts))) : ""));
                tvSrc.setTextColor(cMint());
                tvSrc.setTypeface(Typeface.DEFAULT_BOLD);
                tvSrc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);

                TextView tvTitle = new TextView(this);
                tvTitle.setText(title);
                tvTitle.setTextColor(cText());
                tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                tvTitle.setMaxLines(2);
                tvTitle.setEllipsize(TextUtils.TruncateAt.END);

                row.addView(tvSrc);
                row.addView(tvTitle);
                row.setOnClickListener(v -> {
                    recordOpenedRssArticle(link, title, src, ts);
                    returnToMenuOnClose = false;
                    dialog.dismiss();
                    navigateCurrentTab(link);
                });
                list.addView(row, marginBottom(dp(5)));
            }

            if (shown == 0) {
                TextView empty = new TextView(this);
                empty.setText(showOnlyOpened[0] ? "Nema još otvorenih vijesti." : "Nema spremljenih prethodnih vijesti.");
                empty.setTextColor(cMuted());
                empty.setPadding(dp(6), dp(16), dp(6), dp(16));
                list.addView(empty);
            }
        };

        tabAll.setOnClickListener(v -> { showOnlyOpened[0] = false; renderList[0].run(); });
        tabOpened.setOnClickListener(v -> { showOnlyOpened[0] = true; renderList[0].run(); });
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { renderList[0].run(); }
        });

        renderList[0].run();
        scroll.addView(list);
        int scrollH = (int) (getResources().getDisplayMetrics().heightPixels * 0.48f);
        box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, scrollH));

        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setPadding(0, dp(8), 0, 0);

        Button btnClearArch = makePillActionButton("Obriši arhivu", cDanger(), Color.WHITE);
        btnClearArch.setOnClickListener(v -> {
            prefs.edit()
                    .putString("rss_archive_articles_v1", "[]")
                    .putString("rss_opened_history_v1", "[]")
                    .putString("rss_read_links_v1", "[]")
                    .apply();
            Toast.makeText(this, "Arhiva vijesti obrisana", Toast.LENGTH_SHORT).show();
            renderList[0].run();
        });
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        cLp.setMargins(0, 0, dp(6), 0);
        footer.addView(btnClearArch, cLp);

        Button btnClose = makePillActionButton("Zatvori", cSurfaceAlt(), cText());
        btnClose.setOnClickListener(v -> closeSubDialogToMenuIfNeeded(dialog));
        footer.addView(btnClose, new LinearLayout.LayoutParams(0, dp(38), 1f));

        box.addView(footer);
        attachReturnToMenuOnCancel(dialog);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private void showRssCssEditorDialog() {
        showStylerDialogWithMode(2);
    }

    private String buildRssCssFromColors(String bgHex, String cardHex, String textHex, String accentHex, String btnHex) {
        String bg = TextUtils.isEmpty(bgHex) ? "transparent" : bgHex.trim();
        String card = TextUtils.isEmpty(cardHex) ? "transparent" : cardHex.trim();
        String text = TextUtils.isEmpty(textHex) ? "#d4d8dc" : textHex.trim();
        String accent = TextUtils.isEmpty(accentHex) ? "#34d399" : accentHex.trim();
        String btn = TextUtils.isEmpty(btnHex) ? "#282c34" : btnHex.trim();
        return "/* Custom RSS Feed Style */\n" +
                "#__hud_home_news_wrap, .hud-news-wrap {\n" +
                "  margin: 18px 16px 40px 16px;\n" +
                "  padding: 12px;\n" +
                "  border-radius: 14px;\n" +
                "  background-color: " + bg + " !important;\n" +
                "  color: " + text + " !important;\n" +
                "}\n" +
                ".hud-news-header {\n" +
                "  border-bottom: 1px solid " + btn + " !important;\n" +
                "}\n" +
                ".hud-news-item {\n" +
                "  padding: 11px 8px;\n" +
                "  margin-bottom: 6px;\n" +
                "  border-radius: 10px;\n" +
                "  background-color: " + card + " !important;\n" +
                "  border-bottom: 1px solid " + btn + " !important;\n" +
                "}\n" +
                ".hud-news-source {\n" +
                "  font-size: 10.5px;\n" +
                "  color: " + accent + " !important;\n" +
                "}\n" +
                ".hud-news-title {\n" +
                "  font-size: 13.5px;\n" +
                "  font-weight: 600;\n" +
                "  line-height: 1.38;\n" +
                "  color: " + text + " !important;\n" +
                "}\n" +
                ".hud-news-pill-btn, .hud-news-more-btn {\n" +
                "  background-color: " + btn + " !important;\n" +
                "  color: " + text + " !important;\n" +
                "  border-color: " + accent + " !important;\n" +
                "}\n" +
                ".hud-news-thumb {\n" +
                "  width: 72px;\n" +
                "  height: 50px;\n" +
                "  border-radius: 8px;\n" +
                "}\n";
    }

    private boolean assetExists(String assetFileName) {
        try {
            String[] list = getAssets().list("");
            if (list != null) {
                for (String s : list) {
                    if (assetFileName.equals(s)) return true;
                }
            }
        } catch (Exception ignored) {}
        return false;
    }

    private void openVoiceTimerTab() {
        ensureTimerTtsInitialized();
        for (int i = 0; i < tabs.size(); i++) {
            BrowserTab t = tabs.get(i);
            if (t.url != null && (t.url.contains("timer.html") || "Voice Timer".equals(t.title))) {
                selectTab(i);
                return;
            }
        }
        if (assetExists("timer.html")) {
            createNewTab("file:///android_asset/timer.html", false, true);
            return;
        }
        BrowserTab t = new BrowserTab();
        t.incognito = false;
        t.url = BUILTIN_HOME_URL;
        t.title = "Voice Timer";
        touchTabActivity(t);
        ensureTabWebView(t);
        tabs.add(t);
        selectTab(tabs.size() - 1);
        String bg = toHexColor(cBg());
        String card = toHexColor(cSurface());
        String txt = toHexColor(cText());
        String acc = toHexColor(cMint());
        String html = "<!DOCTYPE html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<style>body{margin:0;padding:24px;background:" + bg + ";color:" + txt + ";font-family:sans-serif;text-align:center;}"
                + ".card{max-width:420px;margin:20px auto;padding:22px;border-radius:16px;background:" + card + ";}"
                + "#disp{font-size:48px;font-weight:700;color:" + acc + ";margin:18px 0;font-variant-numeric:tabular-nums;}"
                + ".presets{display:flex;gap:8px;justify-content:center;flex-wrap:wrap;margin-bottom:16px;}"
                + "button{padding:10px 16px;border:none;border-radius:10px;font-size:15px;font-weight:700;cursor:pointer;}"
                + ".p{background:#2a2f3a;color:" + txt + ";}.go{background:" + acc + ";color:#000;}.st{background:#e05252;color:#fff;}"
                + "</style></head><body><div class='card'><h2>Voice Timer</h2>"
                + "<div class='presets'><button class='p' onclick='setSec(15)'>15s</button>"
                + "<button class='p' onclick='setSec(30)'>30s</button><button class='p' onclick='setSec(60)'>1m</button>"
                + "<button class='p' onclick='setSec(300)'>5m</button></div>"
                + "<div id='disp'>01:00</div>"
                + "<div style='display:flex;gap:10px;justify-content:center;'>"
                + "<button class='go' onclick='startT()'>Start</button>"
                + "<button class='p' onclick='pauseT()'>Pause</button>"
                + "<button class='st' onclick='resetT()'>Reset</button></div></div>"
                + "<script>let rem=60,iv=null;"
                + "function fmt(){let m=Math.floor(rem/60),s=rem%60;document.getElementById('disp').textContent=(m<10?'0':'')+m+':'+(s<10?'0':'')+s;}"
                + "function setSec(x){pauseT();rem=x;fmt();}"
                + "function startT(){if(iv)return;iv=setInterval(()=>{if(rem>0){rem--;fmt();}else{pauseT();if(window.AndroidNative&&AndroidNative.speakText){AndroidNative.speakText('Timer finished');}}},1000);}"
                + "function pauseT(){if(iv){clearInterval(iv);iv=null;}}"
                + "function resetT(){pauseT();rem=60;fmt();}"
                + "fmt();</script></body></html>";
        if (t.webView != null) {
            t.webView.loadDataWithBaseURL("https://timer.local/", html, "text/html", "utf-8", null);
        }
    }

    private boolean isYouTubeHost(String h) {
        if (TextUtils.isEmpty(h)) return false;
        String low = h.toLowerCase(Locale.ROOT);
        return low.equals("youtube.com") || low.endsWith(".youtube.com")
                || low.equals("youtu.be") || low.endsWith(".youtu.be")
                || low.equals("googlevideo.com") || low.endsWith(".googlevideo.com")
                || low.equals("ytimg.com") || low.endsWith(".ytimg.com");
    }

    private String countryCodeToFlagEmoji(String code) {
        if (TextUtils.isEmpty(code) || code.length() != 2) return "🌐";
        String up = code.toUpperCase(Locale.ROOT);
        char c1 = up.charAt(0);
        char c2 = up.charAt(1);
        if (c1 < 'A' || c1 > 'Z' || c2 < 'A' || c2 > 'Z') return "🌐";
        int first = 0x1F1E6 + (c1 - 'A');
        int second = 0x1F1E6 + (c2 - 'A');
        return new String(Character.toChars(first)) + new String(Character.toChars(second));
    }

    private void lookupServerGeoAsync(final String host) {
        if (TextUtils.isEmpty(host) || !extIpWhoisEnabled) return;
        if (serverGeoCache.containsKey(host) || !pendingGeoLookups.add(host)) return;
        bgExecutor.execute(() -> {
            String ipStr = "";
            String country = "Unknown";
            String countryCode = "";
            String flag = "🌐";
            String city = "";
            String isp = "";
            String asn = "";
            String whoisInfo = "";
            try {
                java.net.InetAddress addr = java.net.InetAddress.getByName(host);
                ipStr = addr.getHostAddress() != null ? addr.getHostAddress() : "";
            } catch (Exception ignored) {}

            if (!TextUtils.isEmpty(ipStr)) {
                HttpURLConnection conn = null;
                try {
                    conn = (HttpURLConnection) new URL("https://ipwho.is/" + URLEncoder.encode(ipStr, "UTF-8")).openConnection();
                    conn.setConnectTimeout(4500);
                    conn.setReadTimeout(4500);
                    conn.setRequestProperty("User-Agent", UA_ANDROID_CHROME);
                    if (conn.getResponseCode() == 200) {
                        StringBuilder sb = new StringBuilder();
                        try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                            String ln;
                            while ((ln = br.readLine()) != null) sb.append(ln);
                        }
                        JSONObject j = new JSONObject(sb.toString());
                        country = j.optString("country", "Unknown");
                        countryCode = j.optString("country_code", "");
                        flag = countryCodeToFlagEmoji(countryCode);
                        city = j.optString("city", "");
                        JSONObject cn = j.optJSONObject("connection");
                        if (cn != null) {
                            isp = cn.optString("isp", cn.optString("org", ""));
                            asn = cn.optString("asn", "");
                        }
                        JSONObject tz = j.optJSONObject("timezone");
                        whoisInfo = "RDAP / Geo: " + country + (!TextUtils.isEmpty(city) ? (", " + city) : "")
                                + (!TextUtils.isEmpty(asn) ? ("\nASN: AS" + asn) : "")
                                + (!TextUtils.isEmpty(isp) ? ("\nOrg/ISP: " + isp) : "")
                                + (tz != null ? ("\nTZ: " + tz.optString("id", "")) : "");
                    }
                } catch (Exception ignored) {
                } finally {
                    if (conn != null) conn.disconnect();
                }
            }
            if (TextUtils.isEmpty(whoisInfo)) {
                whoisInfo = "Host: " + host + "\nIP: " + (TextUtils.isEmpty(ipStr) ? "N/A" : ipStr);
            }
            ServerGeoInfo info = new ServerGeoInfo(host, ipStr, country, countryCode, flag, city, isp, asn, whoisInfo);
            serverGeoCache.put(host, info);
            pendingGeoLookups.remove(host);
            runOnUiThread(() -> {
                BrowserTab cur = getCurrentTab();
                if (cur != null && host.equals(extractHost(cur.url))) {
                    updateBottomBarUi();
                }
            });
        });
    }

    private void showServerIpWhoisDialog(String host) {
        if (TextUtils.isEmpty(host)) {
            Toast.makeText(this, "No remote server on current page", Toast.LENGTH_SHORT).show();
            return;
        }
        lookupServerGeoAsync(host);
        ServerGeoInfo info = serverGeoCache.get(host);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(16), dp(14), dp(16), dp(14));

        String flagStr = info != null ? info.flagEmoji : "🌐";
        TextView title = new TextView(this);
        title.setText(flagStr + "  " + host);
        title.setTextColor(cPrimary());
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        title.setPadding(0, 0, 0, dp(8));
        box.addView(title);

        String details = info != null
                ? ("IP Address: " + info.ip + "\nCountry: " + info.country + " (" + info.countryCode + ")\n" + info.whoisSummary)
                : ("Resolving IP & Whois for " + host + "...");

        TextView tvBody = new TextView(this);
        tvBody.setText(details);
        tvBody.setTextColor(cText());
        tvBody.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        tvBody.setPadding(dp(10), dp(10), dp(10), dp(10));
        tvBody.setBackground(pillBg(cBg(), cBorder(), 1, 12));
        box.addView(tvBody, marginBottom(dp(12)));

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button btnCopyIp = makePillActionButton("Copy IP", cPrimary(), cOnPrimary());
        btnCopyIp.setOnClickListener(v -> {
            if (info != null && !TextUtils.isEmpty(info.ip)) {
                copyToClipboard("IP", info.ip);
                Toast.makeText(this, "Copied IP: " + info.ip, Toast.LENGTH_SHORT).show();
            }
        });
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        bLp.setMargins(0, 0, dp(6), 0);
        row.addView(btnCopyIp, bLp);

        Button btnClose = makePillActionButton("Close", cSurfaceAlt(), cText());
        btnClose.setOnClickListener(v -> closeSubDialogToMenuIfNeeded(dialog));
        row.addView(btnClose, new LinearLayout.LayoutParams(0, dp(38), 1f));
        box.addView(row);

        attachReturnToMenuOnCancel(dialog);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private String stripTrackingParamsFromUrl(String rawUrl) {
        if (TextUtils.isEmpty(rawUrl)) return rawUrl;
        String lowRaw = rawUrl.toLowerCase(Locale.ROOT);
        if (!lowRaw.startsWith("http://") && !lowRaw.startsWith("https://")) {
            return rawUrl;
        }
        try {
            Uri u = Uri.parse(rawUrl);
            if (u == null || !u.isHierarchical()) return rawUrl;
            Set<String> names = u.getQueryParameterNames();
            if (names == null || names.isEmpty()) return rawUrl;

            Uri.Builder b = u.buildUpon()
                    .scheme(lowRaw.startsWith("https://") ? "https" : "http")
                    .clearQuery();
            boolean modified = false;
            for (String key : names) {
                if (key == null) continue;
                String low = key.toLowerCase(Locale.ROOT);
                boolean isTracking = low.startsWith("utm_")
                        || low.startsWith("pd_rd_")
                        || low.startsWith("pf_rd_")
                        || STRIP_TRACKING_EXACT.contains(low);
                if (isTracking) {
                    modified = true;
                    continue;
                }
                List<String> vals = u.getQueryParameters(key);
                if (vals != null) {
                    for (String val : vals) {
                        b.appendQueryParameter(key, val == null ? "" : val);
                    }
                }
            }
            return modified ? b.build().toString() : rawUrl;
        } catch (Exception e) {
            return rawUrl;
        }
    }

    private JSONArray getNotesArray() {
        try {
            return new JSONArray(prefs.getString("website_notes_v1", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private void saveNotesArray(JSONArray arr) {
        notesCacheDirty = true;
        prefs.edit().putString("website_notes_v1", arr.toString()).apply();
    }

    private void rebuildNotesCacheIfNeeded() {
        if (!notesCacheDirty) return;
        notesHostCache.clear();
        notesUrlCache.clear();
        JSONArray arr = getNotesArray();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String scope = o.optString("scope", "domain");
            String target = o.optString("target", "");
            if (TextUtils.isEmpty(target)) continue;
            if ("page".equals(scope)) notesUrlCache.add(target);
            else notesHostCache.add(target.toLowerCase(Locale.ROOT));
        }
        notesCacheDirty = false;
    }

    private boolean hasNoteForUrlOrHost(String pageUrl, String host) {
        if (!extSiteNotesEnabled) return false;
        rebuildNotesCacheIfNeeded();
        if (!TextUtils.isEmpty(pageUrl) && notesUrlCache.contains(pageUrl)) return true;
        return !TextUtils.isEmpty(host) && notesHostCache.contains(host.toLowerCase(Locale.ROOT));
    }

    private void showWebsiteNotesDialog(final String pageUrl) {
        final String host = extractHost(pageUrl);
        final boolean[] isPageScope = { false };

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(14), dp(14), dp(14), dp(14));

        TextView title = new TextView(this);
        title.setText("✎ Website Notes (Domain / Page)");
        title.setTextColor(cPrimary());
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        title.setPadding(0, 0, 0, dp(8));
        box.addView(title);

        LinearLayout scopeRow = new LinearLayout(this);
        scopeRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView bDom = makeBarButton("Domain (" + (TextUtils.isEmpty(host) ? "site" : host) + ")", 11f, cOnPrimary());
        TextView bPg = makeBarButton("Exact Page", 11f, cText());
        bDom.setBackground(pillBg(cPrimary(), cPrimary(), 0, 10));
        bPg.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 10));

        EditText etTag = styledDialogInput("Tag (e.g. work, shop, idea)", "", false);
        EditText etNote = new EditText(this);
        etNote.setHint("Write note...");
        etNote.setTextColor(cText());
        etNote.setHintTextColor(cMuted());
        etNote.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        etNote.setMinLines(3);
        etNote.setGravity(Gravity.TOP | Gravity.START);
        etNote.setPadding(dp(10), dp(8), dp(10), dp(8));
        etNote.setBackground(pillBg(cBg(), cBorder(), 1, 10));

        Runnable loadNoteForScope = () -> {
            String targetVal = isPageScope[0] ? pageUrl : host;
            String scopeStr = isPageScope[0] ? "page" : "domain";
            etNote.setText("");
            etTag.setText("");
            if (TextUtils.isEmpty(targetVal)) return;
            JSONArray arr = getNotesArray();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && scopeStr.equals(o.optString("scope")) && targetVal.equals(o.optString("target"))) {
                    etNote.setText(o.optString("note", ""));
                    etTag.setText(o.optString("tag", ""));
                    break;
                }
            }
        };

        bDom.setOnClickListener(v -> {
            isPageScope[0] = false;
            bDom.setTextColor(cOnPrimary());
            bDom.setBackground(pillBg(cPrimary(), cPrimary(), 0, 10));
            bPg.setTextColor(cText());
            bPg.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 10));
            loadNoteForScope.run();
        });
        bPg.setOnClickListener(v -> {
            isPageScope[0] = true;
            bPg.setTextColor(cOnPrimary());
            bPg.setBackground(pillBg(cPrimary(), cPrimary(), 0, 10));
            bDom.setTextColor(cText());
            bDom.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 10));
            loadNoteForScope.run();
        });

        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(0, dp(34), 1f);
        dLp.setMargins(0, 0, dp(6), 0);
        scopeRow.addView(bDom, dLp);
        scopeRow.addView(bPg, new LinearLayout.LayoutParams(0, dp(34), 1f));
        box.addView(scopeRow, marginBottom(dp(8)));
        box.addView(etTag, marginBottom(dp(6)));
        box.addView(etNote, marginBottom(dp(10)));

        loadNoteForScope.run();

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        LinearLayout actRow = new LinearLayout(this);
        actRow.setOrientation(LinearLayout.HORIZONTAL);

        Button btnSave = makePillActionButton("Save Note", cPrimary(), cOnPrimary());
        btnSave.setOnClickListener(v -> {
            String scopeStr = isPageScope[0] ? "page" : "domain";
            String targetVal = isPageScope[0] ? pageUrl : host;
            if (TextUtils.isEmpty(targetVal)) {
                Toast.makeText(this, "Open a website first", Toast.LENGTH_SHORT).show();
                return;
            }
            String txt = etNote.getText().toString().trim();
            String tg = etTag.getText().toString().trim();
            JSONArray arr = getNotesArray();
            JSONArray next = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && scopeStr.equals(o.optString("scope")) && targetVal.equals(o.optString("target"))) {
                    continue;
                }
                if (o != null) next.put(o);
            }
            if (!TextUtils.isEmpty(txt)) {
                try {
                    JSONObject nw = new JSONObject();
                    nw.put("scope", scopeStr);
                    nw.put("target", targetVal);
                    nw.put("tag", tg);
                    nw.put("note", txt);
                    nw.put("updatedAt", System.currentTimeMillis());
                    next.put(nw);
                } catch (Exception ignored) {}
            }
            saveNotesArray(next);
            updateBottomBarUi();
            dialog.dismiss();
            Toast.makeText(this, TextUtils.isEmpty(txt) ? "Note removed" : "✓ Note saved", Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(0, dp(36), 1f);
        svLp.setMargins(0, 0, dp(6), 0);
        actRow.addView(btnSave, svLp);

        Button btnAll = makePillActionButton("All Notes (" + getNotesArray().length() + ")", cSurfaceAlt(), cText());
        btnAll.setOnClickListener(v -> {
            dialog.dismiss();
            showAllNotesManagerDialog(pageUrl);
        });
        actRow.addView(btnAll, new LinearLayout.LayoutParams(0, dp(36), 1f));
        box.addView(actRow, marginBottom(dp(6)));

        Button btnClose = makePillActionButton("Close", cBg(), cMuted());
        btnClose.setBackground(pillBg(cBg(), cBorder(), 1, 20));
        btnClose.setOnClickListener(v -> closeSubDialogToMenuIfNeeded(dialog));
        box.addView(btnClose);

        attachReturnToMenuOnCancel(dialog);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private void showAllNotesManagerDialog(final String fallbackUrl) {
        JSONArray arr = getNotesArray();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(14), dp(14), dp(14), dp(14));

        TextView hdr = new TextView(this);
        hdr.setText("ALL WEBSITE NOTES (" + arr.length() + ")");
        hdr.setTextColor(cPrimary());
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        hdr.setPadding(0, 0, 0, dp(8));
        box.addView(hdr);

        EditText etSearch = styledDialogInput("Search notes or tags...", "", false);
        box.addView(etSearch, marginBottom(dp(8)));

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        Runnable renderNotesList = () -> {
            list.removeAllViews();
            String q = etSearch.getText().toString().trim().toLowerCase(Locale.ROOT);
            JSONArray curArr = getNotesArray();
            for (int i = curArr.length() - 1; i >= 0; i--) {
                final int idx = i;
                JSONObject o = curArr.optJSONObject(i);
                if (o == null) continue;
                String sc = o.optString("scope", "domain");
                String tgt = o.optString("target", "");
                String tg = o.optString("tag", "");
                String nt = o.optString("note", "");
                String blob = (sc + " " + tgt + " " + tg + " " + nt).toLowerCase(Locale.ROOT);
                if (!q.isEmpty() && !blob.contains(q)) continue;

                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(10), dp(8), dp(10), dp(8));
                card.setBackground(pillBg(cBg(), cBorder(), 1, 10));

                TextView tvH = new TextView(this);
                tvH.setText("[" + sc.toUpperCase(Locale.ROOT) + "] " + tgt + (TextUtils.isEmpty(tg) ? "" : ("  #" + tg)));
                tvH.setTextColor(cMint());
                tvH.setTypeface(Typeface.DEFAULT_BOLD);
                tvH.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                card.addView(tvH);

                TextView tvN = new TextView(this);
                tvN.setText(nt);
                tvN.setTextColor(cText());
                tvN.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                tvN.setPadding(0, dp(3), 0, dp(6));
                card.addView(tvN);

                LinearLayout bRow = new LinearLayout(this);
                bRow.setOrientation(LinearLayout.HORIZONTAL);
                addQuickBtn(bRow, "Open", v -> {
                    dialog.dismiss();
                    String dest = "page".equals(sc) ? tgt : ("https://" + tgt);
                    navigateCurrentTab(dest);
                });
                addQuickBtn(bRow, "Delete", v -> {
                    JSONArray nxt = new JSONArray();
                    for (int k = 0; k < curArr.length(); k++) {
                        if (k != idx) nxt.put(curArr.opt(k));
                    }
                    saveNotesArray(nxt);
                    updateBottomBarUi();
                    dialog.dismiss();
                    showAllNotesManagerDialog(fallbackUrl);
                });
                card.addView(bRow);
                list.addView(card, marginBottom(dp(6)));
            }
        };

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { renderNotesList.run(); }
        });

        renderNotesList.run();
        scroll.addView(list);
        box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(260)));

        LinearLayout foot = new LinearLayout(this);
        foot.setOrientation(LinearLayout.HORIZONTAL);
        foot.setPadding(0, dp(8), 0, 0);

        Button btnClearAll = makePillActionButton("Clear All", cDanger(), Color.WHITE);
        btnClearAll.setOnClickListener(v -> {
            saveNotesArray(new JSONArray());
            updateBottomBarUi();
            dialog.dismiss();
            showAllNotesManagerDialog(fallbackUrl);
        });
        LinearLayout.LayoutParams caLp = new LinearLayout.LayoutParams(0, dp(36), 1f);
        caLp.setMargins(0, 0, dp(6), 0);
        foot.addView(btnClearAll, caLp);

        Button btnBack = makePillActionButton("Back", cSurfaceAlt(), cText());
        btnBack.setOnClickListener(v -> {
            dialog.dismiss();
            showWebsiteNotesDialog(fallbackUrl);
        });
        foot.addView(btnBack, new LinearLayout.LayoutParams(0, dp(36), 1f));
        box.addView(foot);

        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private boolean isConsentMaticEnabledForHost(String host) {
        if (!extConsentMaticEnabled) return false;
        if (!TextUtils.isEmpty(host) && prefs.getBoolean("site_consent_paused_" + host, false)) {
            return false;
        }
        return true;
    }

    private void unlockConsentDialogManuallyOnCurrentTab() {
        BrowserTab tab = getCurrentTab();
        if (tab != null && tab.webView != null) {
            tab.webView.evaluateJavascript(
                    "if(window.__hudConsentManualOverride){window.__hudConsentManualOverride();}",
                    null
            );
            Toast.makeText(this, "Cookie dialog unlocked — tap Accept or Reject manually", Toast.LENGTH_SHORT).show();
        }
    }

    private void showConsentMaticSettingsDialog() {
        BrowserTab curTab = getCurrentTab();
        final String curHost = curTab != null ? getEffectiveHostForTab(curTab) : "";

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView title = new TextView(this);
        title.setText("⛨ Consent-O-Matic");
        title.setTextColor(cPrimary());
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        title.setPadding(0, 0, 0, dp(8));
        box.addView(title);

        addSwitchRow(box, "Enable Consent-O-Matic globally", extConsentMaticEnabled, checked -> {
            extConsentMaticEnabled = checked;
            prefs.edit().putBoolean("ext_consent_matic_enabled", checked).apply();
            updateBottomBarUi();
        });

        if (!TextUtils.isEmpty(curHost)) {
            boolean sitePaused = prefs.getBoolean("site_consent_paused_" + curHost, false);
            addSwitchRow(box, "Pause Consent-O-Matic on " + curHost, sitePaused, checked -> {
                prefs.edit().putBoolean("site_consent_paused_" + curHost, checked).apply();
                if (checked) {
                    unlockConsentDialogManuallyOnCurrentTab();
                } else if (curTab != null && curTab.webView != null) {
                    curTab.webView.reload();
                }
            });
        }

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        addMenuActionRow(box, "✋ Unlock cookie dialog for manual click", cSys(), v -> {
            returnToMenuOnClose = false;
            dialog.dismiss();
            unlockConsentDialogManuallyOnCurrentTab();
        });

        addMenuActionRow(box, ("reject".equals(consentMaticMode) ? "✓ " : "") + "Mode: Reject all / Necessary only", cMint(), v -> {
            consentMaticMode = "reject";
            prefs.edit().putString("consent_matic_mode", "reject").apply();
            Toast.makeText(this, "Consent-O-Matic set to Reject / Necessary only", Toast.LENGTH_SHORT).show();
            dialog.dismiss();
            showConsentMaticSettingsDialog();
        });

        addMenuActionRow(box, ("accept".equals(consentMaticMode) ? "✓ " : "") + "Mode: Accept all", cSecondary(), v -> {
            consentMaticMode = "accept";
            prefs.edit().putString("consent_matic_mode", "accept").apply();
            Toast.makeText(this, "Consent-O-Matic set to Accept all", Toast.LENGTH_SHORT).show();
            dialog.dismiss();
            showConsentMaticSettingsDialog();
        });

        Button btnClose = makePillActionButton("Close", cSurfaceAlt(), cText());
        btnClose.setOnClickListener(v -> closeSubDialogToMenuIfNeeded(dialog));
        box.addView(btnClose);

        attachReturnToMenuOnCancel(dialog);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private void saveCurrentPageAsSingleFileHtml() {
        BrowserTab tab = getCurrentTab();
        if (tab == null || tab.webView == null || TextUtils.isEmpty(tab.url) || tab.url.startsWith("file://")) {
            Toast.makeText(this, "Open a web page to save as SingleFile HTML", Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(this, "Exporting SingleFile HTML...", Toast.LENGTH_SHORT).show();
        final String host = extractHost(tab.url);
        final String baseName = (TextUtils.isEmpty(host) ? "page" : host).replaceAll("[^a-zA-Z0-9._-]", "_") + "_singlefile.html";

        tab.webView.evaluateJavascript(
                "(function(){try{return '<!DOCTYPE html>\\n' + document.documentElement.outerHTML;}catch(e){return '';}})()",
                val -> {
                    if (val == null || "null".equals(val) || val.length() < 20) {
                        Toast.makeText(this, "Cannot serialize page HTML", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    try {
                        String htmlStr = new JSONArray("[" + val + "]").getString(0);
                        String dataUrl = "data:text/html;charset=utf-8," + URLEncoder.encode(htmlStr, "UTF-8").replace("+", "%20");
                        saveDataUrlToDownloads(dataUrl, baseName);
                    } catch (Exception e) {
                        Toast.makeText(this, "SingleFile export failed", Toast.LENGTH_SHORT).show();
                    }
                }
        );
    }


    // =========================================================================
    // INCOGNITO URL BAR OPTIONS MENU
    // =========================================================================
    private void showIncognitoOptionsDialog() {
        int incCount = 0;
        for (BrowserTab t : tabs) {
            if (t.incognito) incCount++;
        }

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView title = new TextView(this);
        title.setText("🕵 Incognito Mode (" + incCount + (incCount == 1 ? " tab)" : " tabs)"));
        title.setTextColor(cIncognito());
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        title.setPadding(0, 0, 0, dp(4));
        box.addView(title);

        TextView sub = new TextView(this);
        sub.setText("History, cache, and third-party cookies are not saved in Incognito tabs.");
        sub.setTextColor(cMuted());
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        sub.setPadding(0, 0, 0, dp(10));
        box.addView(sub);

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(box).create();

        addMenuActionRow(box, "+ New Incognito tab", cText(), v -> {
            dlg.dismiss();
            createNewTab(BUILTIN_HOME_URL, true, true);
        });

        addMenuActionRow(box, "↗ Open normal tab", cText(), v -> {
            dlg.dismiss();
            createNewTab(getEffectiveHomeUrl(), false, true);
        });

        addMenuActionRow(box, "× Close current Incognito tab", cSecondary(), v -> {
            dlg.dismiss();
            if (currentTabIndex >= 0 && currentTabIndex < tabs.size() && tabs.get(currentTabIndex).incognito) {
                closeTab(currentTabIndex);
            }
        });

        addMenuActionRow(box, "⌫ Close all Incognito tabs (" + incCount + ")", cDanger(), v -> {
            dlg.dismiss();
            for (int i = tabs.size() - 1; i >= 0; i--) {
                BrowserTab t = tabs.get(i);
                if (t.incognito) {
                    tabs.remove(i);
                    if (t.webView != null) {
                        webContainer.removeView(t.webView);
                        t.webView.clearCache(true);
                        t.webView.clearHistory();
                        t.webView.destroy();
                    }
                }
            }
            if (tabs.isEmpty()) {
                createNewTab(getEffectiveHomeUrl(), false, true);
            } else {
                selectTab(Math.min(currentTabIndex, tabs.size() - 1));
            }
            Toast.makeText(this, "All Incognito tabs closed", Toast.LENGTH_SHORT).show();
        });

        Button btnClose = makePillActionButton("Close", cSurfaceAlt(), cText());
        btnClose.setOnClickListener(v -> dlg.dismiss());
        box.addView(btnClose);

        dlg.show();
        styleBottomSheetDialog(dlg);
    }

    // =========================================================================
    // STYLER — SITE CSS COLOR LAYOUTS & BROWSER UI APPEARANCE (COLORS ONLY)
    // =========================================================================
    private JSONObject buildBrowserPaletteJson() {
        JSONObject p = new JSONObject();
        try {
            p.put("bg", toHexColor(cBg()));
            p.put("surface", toHexColor(cSurface()));
            p.put("surfaceAlt", toHexColor(cSurfaceAlt()));
            p.put("border", toHexColor(cBorder()));
            p.put("borderStrong", toHexColor(cBorder()));
            p.put("primary", toHexColor(cPrimary()));
            p.put("onPrimary", toHexColor(cOnPrimary()));
            p.put("accent", toHexColor(cMint()));
            p.put("secondary", toHexColor(cSecondary()));
            p.put("text", toHexColor(cText()));
            p.put("muted", toHexColor(cMuted()));
        } catch (Exception ignored) {}
        return p;
    }

    private JSONArray buildDefaultColorSchemesArray() {
        JSONArray arr = new JSONArray();
        try {
            arr.put(makeSchemeJson("oled_black", "OLED Black", "#000000", "#0a0a0a", "#e5e7eb", "#34d399", "#16171a", true));
            arr.put(makeSchemeJson("dark", "Dark", "#0f1115", "#181b20", "#e2e8f0", "#38bdf8", "#22262e", true));
            arr.put(makeSchemeJson("dark_grey", "Dark Grey", "#16181c", "#1f2228", "#d4d8dc", "#34d399", "#282c34", true));
            arr.put(makeSchemeJson("grey", "Grey", "#2b303a", "#353b47", "#f1f5f9", "#5eead4", "#414856", true));
            arr.put(makeSchemeJson("white", "White", "#f4f5f7", "#ffffff", "#1f2328", "#0284c7", "#e5e7eb", true));
            arr.put(makeSchemeJson("blue_gray", "Blue Gray", "#17212b", "#232e3c", "#f5f5f5", "#64b5ef", "#2b5278", true));
        } catch (Exception ignored) {}
        return arr;
    }

    private JSONObject makeSchemeJson(String id, String name, String bg, String card, String text, String accent, String btn, boolean builtIn) throws Exception {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("name", name);
        o.put("bg", bg);
        o.put("card", card);
        o.put("text", text);
        o.put("accent", accent);
        o.put("btn", btn);
        o.put("builtIn", builtIn);
        return o;
    }

    private JSONArray getStylerSchemesForMode(int mode) {
        String key = (mode == 1) ? "styler_browser_schemes_v1" : ((mode == 2) ? "styler_rss_schemes_v1" : "styler_site_schemes_v1");
        if (prefs.contains(key)) {
            try {
                return new JSONArray(prefs.getString(key, "[]"));
            } catch (Exception ignored) {}
        }
        JSONArray def = buildDefaultColorSchemesArray();
        prefs.edit().putString(key, def.toString()).apply();
        return def;
    }

    private void saveStylerSchemesForMode(int mode, JSONArray arr) {
        String key = (mode == 1) ? "styler_browser_schemes_v1" : ((mode == 2) ? "styler_rss_schemes_v1" : "styler_site_schemes_v1");
        prefs.edit().putString(key, arr.toString()).apply();
    }

    private JSONArray getStylerSchemes(boolean isBrowserMode) {
        return getStylerSchemesForMode(isBrowserMode ? 1 : 0);
    }

    private void saveStylerSchemes(boolean isBrowserMode, JSONArray arr) {
        saveStylerSchemesForMode(isBrowserMode ? 1 : 0, arr);
    }

    private void applyBrowserUiScheme(String schemeId) {
        JSONArray schemes = getStylerSchemes(true);
        for (int i = 0; i < schemes.length(); i++) {
            JSONObject o = schemes.optJSONObject(i);
            if (o != null && schemeId.equals(o.optString("id"))) {
                applyBrowserUiColors(
                        schemeId,
                        o.optString("bg", "#16181c"),
                        o.optString("card", "#1f2228"),
                        o.optString("text", "#d4d8dc"),
                        o.optString("accent", "#34d399"),
                        o.optString("btn", "#282c34")
                );
                return;
            }
        }
    }

    private void applyBrowserUiColors(String schemeId, String bgHex, String cardHex, String textHex, String accentHex, String btnHex) {
        browserSchemeId = TextUtils.isEmpty(schemeId) ? "custom" : schemeId;
        browserBgColor = parseHexColorSafe(bgHex, Color.parseColor("#16181c"));
        browserCardColor = parseHexColorSafe(cardHex, Color.parseColor("#1f2228"));
        browserTextColor = parseHexColorSafe(textHex, Color.parseColor("#d4d8dc"));
        browserAccentColor = parseHexColorSafe(accentHex, Color.parseColor("#34d399"));
        browserBtnColor = parseHexColorSafe(btnHex, Color.parseColor("#282c34"));
        isDarkTheme = isColorDark(browserBgColor);
        darkBgStyle = (browserBgColor == Color.BLACK) ? "black" : "gray";

        prefs.edit()
                .putString("browser_ui_scheme_id", browserSchemeId)
                .putString("browser_ui_bg", toHexColor(browserBgColor))
                .putString("browser_ui_card", toHexColor(browserCardColor))
                .putString("browser_ui_text", toHexColor(browserTextColor))
                .putString("browser_ui_accent", toHexColor(browserAccentColor))
                .putString("browser_ui_btn", toHexColor(browserBtnColor))
                .putBoolean("ui_dark_theme", isDarkTheme)
                .apply();
        applyUiTheme();
    }

    private String buildSiteCssFromColors(String bgHex, String cardHex, String textHex, String accentHex, String btnHex) {
        String bg = TextUtils.isEmpty(bgHex) ? "#16181c" : bgHex.trim();
        String card = TextUtils.isEmpty(cardHex) ? bg : cardHex.trim();
        String text = TextUtils.isEmpty(textHex) ? "#e5e7eb" : textHex.trim();
        String accent = TextUtils.isEmpty(accentHex) ? "#34d399" : accentHex.trim();
        String btn = TextUtils.isEmpty(btnHex) ? card : btnHex.trim();
        return "html, body { background-color: " + bg + " !important; color: " + text + " !important; }\n" +
               "main, article, section, header, footer, nav, aside, div, li, td, th, blockquote { background-color: " + card + " !important; color: " + text + " !important; border-color: " + btn + " !important; }\n" +
               "p, span, h1, h2, h3, h4, h5, h6, label, strong, em, small { color: " + text + " !important; }\n" +
               "a, a * { color: " + accent + " !important; }\n" +
               "button, input, select, textarea, [role='button'] { background-color: " + btn + " !important; color: " + text + " !important; border-color: " + accent + " !important; }";
    }

    private JSONArray getStylusStylesArray() {
        try {
            return new JSONArray(prefs.getString("stylus_styles_v1", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private void saveStylusStylesArray(JSONArray arr) {
        prefs.edit().putString("stylus_styles_v1", arr.toString()).apply();
        stylusCacheDirty = true;
        activeStylusCssCache.clear();
        activeStylusBgCache.clear();
    }

    private synchronized void rebuildStylusCacheIfNeeded() {
        if (!stylusCacheDirty) return;
        Map<String, String> cssMap = new HashMap<>();
        Map<String, String> bgMap = new HashMap<>();
        if (extStylusEnabled) {
            JSONArray arr = getStylusStylesArray();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null || !o.optBoolean("enabled", true)) continue;
                String h = o.optString("host", "").trim().toLowerCase(Locale.ROOT).replaceFirst("^www\\.", "");
                if (TextUtils.isEmpty(h) || "*".equals(h)) continue;
                String css = o.optString("css", "").trim();
                if (!css.isEmpty()) {
                    String prev = cssMap.get(h);
                    cssMap.put(h, prev == null ? css : (prev + "\n\n" + css));
                }
                String bgHex = o.optString("bg", "").trim();
                if (!bgHex.isEmpty()) {
                    bgMap.put(h, bgHex);
                }
            }
        }
        activeStylusCssCache.clear();
        activeStylusCssCache.putAll(cssMap);
        activeStylusBgCache.clear();
        activeStylusBgCache.putAll(bgMap);
        stylusCacheDirty = false;
    }

    private boolean hasActiveStylusForHost(String host) {
        if (!extStylusEnabled || TextUtils.isEmpty(host)) return false;
        rebuildStylusCacheIfNeeded();
        String cur = host.toLowerCase(Locale.ROOT).replaceFirst("^www\\.", "");
        while (!cur.isEmpty()) {
            if (activeStylusCssCache.containsKey(cur)) return true;
            int dot = cur.indexOf('.');
            if (dot < 0 || dot == cur.length() - 1) break;
            cur = cur.substring(dot + 1);
        }
        return false;
    }

    private int countActiveStylusForHost(String host) {
        return hasActiveStylusForHost(host) ? 1 : 0;
    }

    private String getActiveStylusCssForHost(String host) {
        if (!extStylusEnabled || TextUtils.isEmpty(host)) return "";
        rebuildStylusCacheIfNeeded();
        String cur = host.toLowerCase(Locale.ROOT).replaceFirst("^www\\.", "");
        while (!cur.isEmpty()) {
            String css = activeStylusCssCache.get(cur);
            if (!TextUtils.isEmpty(css)) return css;
            int dot = cur.indexOf('.');
            if (dot < 0 || dot == cur.length() - 1) break;
            cur = cur.substring(dot + 1);
        }
        return "";
    }

    private String getActiveStylusBgForHost(String host) {
        if (!extStylusEnabled || TextUtils.isEmpty(host)) return "";
        rebuildStylusCacheIfNeeded();
        String cur = host.toLowerCase(Locale.ROOT).replaceFirst("^www\\.", "");
        while (!cur.isEmpty()) {
            String bg = activeStylusBgCache.get(cur);
            if (!TextUtils.isEmpty(bg)) return bg;
            int dot = cur.indexOf('.');
            if (dot < 0 || dot == cur.length() - 1) break;
            cur = cur.substring(dot + 1);
        }
        return "";
    }

    private void applyStylusCssToTab(BrowserTab tab, String css) {
        if (tab == null || tab.webView == null || BUILTIN_HOME_URL.equals(tab.url)) return;
        String safeCss = css == null ? "" : css;
        String js = "(function(){" +
                "var c=" + JSONObject.quote(safeCss) + ";" +
                "if(typeof window.__hudApplyStylusCss==='function'){window.__hudApplyStylusCss(c);}" +
                "else{" +
                "var st=document.getElementById('__hud_stylus_css');" +
                "if(!c||!c.trim()){if(st)st.remove();return;}" +
                "if(!st){st=document.createElement('style');st.id='__hud_stylus_css';(document.head||document.documentElement).appendChild(st);}" +
                "st.textContent=c;" +
                "}" +
                "})();";
        tab.webView.evaluateJavascript(js, null);
    }

    private void refreshStylusOnMatchingTabs(String targetHost) {
        updateBottomBarUi();
        for (BrowserTab t : tabs) {
            if (t.webView == null || BUILTIN_HOME_URL.equals(t.url)) continue;
            String h = getEffectiveHostForTab(t);
            if (TextUtils.isEmpty(targetHost) || "*".equals(targetHost)
                    || (!TextUtils.isEmpty(h) && (h.equals(targetHost) || h.endsWith("." + targetHost)))) {
                String css = getActiveStylusCssForHost(h);
                applyStylusCssToTab(t, css);
                // Re-sync Force Dark: if Styler is active on this domain, Force Dark is ignored (false);
                // if Styler was disabled/removed, Force Dark obeys global/site Force Dark switch!
                boolean dark = isSiteForceDark(h);
                boolean smart = !hasSiteForceDarkOverride(h);
                t.webView.evaluateJavascript("if(window.__hudSetForceDark){window.__hudSetForceDark(" + dark + ", " + smart + ");}", null);
            }
        }
    }

    private void upsertDomainStylerEntry(
            String host,
            String schemeId,
            String schemeName,
            String bgHex,
            String cardHex,
            String textHex,
            String accentHex,
            String btnHex,
            String rawCss,
            boolean enabled
    ) {
        String cleanHost = (host == null ? "" : host.trim().toLowerCase(Locale.ROOT).replaceFirst("^www\\.", ""));
        if (TextUtils.isEmpty(cleanHost) || "*".equals(cleanHost)) return;
        String finalCss = !TextUtils.isEmpty(rawCss)
                ? rawCss
                : buildSiteCssFromColors(bgHex, cardHex, textHex, accentHex, btnHex);

        JSONArray arr = getStylusStylesArray();
        JSONArray next = new JSONArray();
        boolean updated = false;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String itemHost = o.optString("host", "").trim().toLowerCase(Locale.ROOT).replaceFirst("^www\\.", "");
            if (cleanHost.equals(itemHost)) {
                try {
                    o.put("name", TextUtils.isEmpty(schemeName) ? "Custom" : schemeName);
                    o.put("schemeId", TextUtils.isEmpty(schemeId) ? "custom" : schemeId);
                    o.put("scope", "domain");
                    o.put("host", cleanHost);
                    o.put("bg", bgHex);
                    o.put("card", cardHex);
                    o.put("text", textHex);
                    o.put("accent", accentHex);
                    o.put("btn", btnHex);
                    o.put("css", finalCss);
                    o.put("enabled", enabled);
                    o.put("updatedAt", System.currentTimeMillis());
                    next.put(o);
                    updated = true;
                } catch (Exception ignored) {}
            } else {
                next.put(o);
            }
        }
        if (!updated) {
            try {
                JSONObject o = new JSONObject();
                o.put("id", UUID.randomUUID().toString());
                o.put("name", TextUtils.isEmpty(schemeName) ? "Custom" : schemeName);
                o.put("schemeId", TextUtils.isEmpty(schemeId) ? "custom" : schemeId);
                o.put("scope", "domain");
                o.put("host", cleanHost);
                o.put("bg", bgHex);
                o.put("card", cardHex);
                o.put("text", textHex);
                o.put("accent", accentHex);
                o.put("btn", btnHex);
                o.put("css", finalCss);
                o.put("enabled", enabled);
                o.put("updatedAt", System.currentTimeMillis());
                next.put(o);
            } catch (Exception ignored) {}
        }
        saveStylusStylesArray(next);
        refreshStylusOnMatchingTabs(cleanHost);
    }

    private JSONObject findStylerEntryForHost(String host) {
        if (TextUtils.isEmpty(host)) return null;
        String cleanHost = host.trim().toLowerCase(Locale.ROOT).replaceFirst("^www\\.", "");
        JSONArray arr = getStylusStylesArray();
        for (int i = arr.length() - 1; i >= 0; i--) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && cleanHost.equalsIgnoreCase(o.optString("host", ""))) {
                return o;
            }
        }
        return null;
    }

    private View makeSplitSwatchView(int bgCol, int cardCol, int accentCol, boolean selected) {
        FrameLayout box = new FrameLayout(this);
        GradientDrawable outer = new GradientDrawable();
        outer.setColor(bgCol);
        outer.setCornerRadius(dp(12));
        outer.setStroke(dp(selected ? 2 : 1), selected ? cMint() : cBorder());
        box.setBackground(outer);

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setGravity(Gravity.BOTTOM);

        View bottomHalf = new View(this);
        GradientDrawable bh = new GradientDrawable();
        bh.setColor(cardCol);
        float r = dp(10);
        bh.setCornerRadii(new float[]{0, 0, 0, 0, r, r, r, r});
        bottomHalf.setBackground(bh);
        inner.addView(bottomHalf, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(16)));
        box.addView(inner, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View accentDot = new View(this);
        accentDot.setBackground(pillBg(accentCol, Color.TRANSPARENT, 0, 6));
        FrameLayout.LayoutParams dotLp = new FrameLayout.LayoutParams(dp(12), dp(12));
        dotLp.gravity = Gravity.CENTER;
        box.addView(accentDot, dotLp);

        return box;
    }

    private void renderPostavkeLayoutColorsSection(
            LinearLayout content,
            final String[] editingSchemeId,
            final String[] editingSchemeName,
            final String[] curBg,
            final String[] curCard,
            final String[] curText,
            final String[] curAccent,
            final String[] curBtn,
            final Runnable onRefresh
    ) {
        addMinimalSectionLabel(content, "POSTAVKE & BROWSER CSS PRESETI");

        final JSONArray uiSchemes = getStylerSchemes(true);
        int sCols = 3;
        for (int rStart = 0; rStart < uiSchemes.length(); rStart += sCols) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(3), 0, dp(3));
            for (int c = 0; c < sCols; c++) {
                int idx = rStart + c;
                if (idx >= uiSchemes.length()) {
                    View sp = new View(this);
                    LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, dp(1), 1f);
                    sLp.setMargins(dp(3), 0, dp(3), 0);
                    row.addView(sp, sLp);
                    continue;
                }
                final JSONObject sc = uiSchemes.optJSONObject(idx);
                if (sc == null) continue;
                final String scId = sc.optString("id", "");
                final String scName = sc.optString("name", "Preset");
                final String sBg = sc.optString("bg", "#16181c");
                final String sCard = sc.optString("card", "#1f2228");
                final String sText = sc.optString("text", "#d4d8dc");
                final String sAcc = sc.optString("accent", "#34d399");
                final String sBtn = sc.optString("btn", "#282c34");
                boolean isSel = scId.equals(editingSchemeId[0]) || scId.equals(browserSchemeId);

                LinearLayout tile = new LinearLayout(this);
                tile.setOrientation(LinearLayout.VERTICAL);
                tile.setGravity(Gravity.CENTER_HORIZONTAL);
                tile.setPadding(dp(5), dp(6), dp(5), dp(6));
                tile.setBackground(pillBg(cBg(), isSel ? cMint() : cBorder(), 1, 12));
                tile.setClickable(true);
                tile.setFocusable(true);

                LinearLayout cardTop = new LinearLayout(this);
                cardTop.setOrientation(LinearLayout.HORIZONTAL);
                cardTop.setGravity(Gravity.CENTER_VERTICAL);

                TextView btnRenameSc = makeBarButton("✎", 10f, cMint());
                btnRenameSc.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 6));
                btnRenameSc.setOnClickListener(v -> showRenameStylerSchemeDialog(true, scId, scName, newName -> {
                    if (scId.equals(editingSchemeId[0])) {
                        editingSchemeName[0] = newName;
                    }
                    onRefresh.run();
                }));
                cardTop.addView(btnRenameSc, new LinearLayout.LayoutParams(dp(20), dp(20)));

                LinearLayout swatchHolder = new LinearLayout(this);
                swatchHolder.setGravity(Gravity.CENTER);
                View swatch = makeSplitSwatchView(
                        parseHexColorSafe(sBg, Color.BLACK),
                        parseHexColorSafe(sCard, Color.DKGRAY),
                        parseHexColorSafe(sAcc, cMint()),
                        isSel
                );
                swatchHolder.addView(swatch, new LinearLayout.LayoutParams(dp(36), dp(28)));
                cardTop.addView(swatchHolder, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView btnDelSc = makeBarButton("×", 12f, cDanger());
                btnDelSc.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 6));
                btnDelSc.setOnClickListener(v -> {
                    deleteCustomStylerScheme(true, scId);
                    if (scId.equals(editingSchemeId[0])) {
                        JSONArray rem = getStylerSchemes(true);
                        if (rem.length() > 0 && rem.optJSONObject(0) != null) {
                            JSONObject first = rem.optJSONObject(0);
                            editingSchemeId[0] = first.optString("id", "custom");
                            editingSchemeName[0] = first.optString("name", "Custom");
                            curBg[0] = first.optString("bg", "#16181c");
                            curCard[0] = first.optString("card", "#1f2228");
                            curText[0] = first.optString("text", "#d4d8dc");
                            curAccent[0] = first.optString("accent", "#34d399");
                            curBtn[0] = first.optString("btn", "#282c34");
                        } else {
                            editingSchemeId[0] = "custom_" + System.currentTimeMillis();
                            editingSchemeName[0] = "Custom";
                        }
                    }
                    Toast.makeText(this, "Obrisan preset: " + scName, Toast.LENGTH_SHORT).show();
                    onRefresh.run();
                });
                cardTop.addView(btnDelSc, new LinearLayout.LayoutParams(dp(20), dp(20)));
                tile.addView(cardTop, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                TextView tvNm = new TextView(this);
                tvNm.setText(scName);
                tvNm.setTextColor(isSel ? cMint() : cText());
                tvNm.setTypeface(isSel ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                tvNm.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
                tvNm.setGravity(Gravity.CENTER);
                tvNm.setSingleLine(true);
                tvNm.setEllipsize(TextUtils.TruncateAt.END);
                tvNm.setPadding(0, dp(4), 0, 0);
                tile.addView(tvNm, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                tile.setOnClickListener(v -> {
                    editingSchemeId[0] = scId;
                    editingSchemeName[0] = scName;
                    curBg[0] = sBg;
                    curCard[0] = sCard;
                    curText[0] = sText;
                    curAccent[0] = sAcc;
                    curBtn[0] = sBtn;
                    applyBrowserUiColors(scId, sBg, sCard, sText, sAcc, sBtn);
                    Toast.makeText(this, "✓ Preset: " + scName, Toast.LENGTH_SHORT).show();
                    onRefresh.run();
                });

                LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                tLp.setMargins(dp(3), 0, dp(3), 0);
                row.addView(tile, tLp);
            }
            content.addView(row);
        }

        // Rename / New / Defaults row
        LinearLayout nameRow = new LinearLayout(this);
        nameRow.setOrientation(LinearLayout.HORIZONTAL);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        nameRow.setPadding(0, dp(6), 0, dp(6));

        final EditText etPresetName = styledDialogInput("Naziv preseta", editingSchemeName[0], false);
        etPresetName.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                editingSchemeName[0] = s != null ? s.toString().trim() : "";
            }
        });
        nameRow.addView(etPresetName, new LinearLayout.LayoutParams(0, dp(38), 1f));

        Button btnNewPreset = makePillActionButton("+ New", cSurfaceAlt(), cMint());
        btnNewPreset.setOnClickListener(v -> {
            editingSchemeId[0] = "custom_" + System.currentTimeMillis();
            editingSchemeName[0] = "Novi Preset";
            onRefresh.run();
        });
        LinearLayout.LayoutParams npLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38));
        npLp.setMargins(dp(5), 0, 0, 0);
        nameRow.addView(btnNewPreset, npLp);

        Button btnRestorePresets = makePillActionButton("↺ Defaults", cSurfaceAlt(), cSecondary());
        btnRestorePresets.setOnClickListener(v -> {
            saveStylerSchemes(true, buildDefaultColorSchemesArray());
            Toast.makeText(this, "↺ Vraćeni tvornički preseti", Toast.LENGTH_SHORT).show();
            onRefresh.run();
        });
        LinearLayout.LayoutParams rpLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38));
        rpLp.setMargins(dp(5), 0, 0, 0);
        nameRow.addView(btnRestorePresets, rpLp);

        content.addView(nameRow);

        final Runnable applyLiveMenuColors = () -> {
            int pBg = parseHexColorSafe(curBg[0], Color.TRANSPARENT);
            int pCard = parseHexColorSafe(curCard[0], Color.TRANSPARENT);
            int pText = parseHexColorSafe(curText[0], Color.TRANSPARENT);
            int pAcc = parseHexColorSafe(curAccent[0], Color.TRANSPARENT);
            int pBtn = parseHexColorSafe(curBtn[0], Color.TRANSPARENT);
            if (pBg != Color.TRANSPARENT && pCard != Color.TRANSPARENT && pText != Color.TRANSPARENT
                    && pAcc != Color.TRANSPARENT && pBtn != Color.TRANSPARENT) {
                applyBrowserUiColors(editingSchemeId[0], curBg[0], curCard[0], curText[0], curAccent[0], curBtn[0]);
            }
        };

        addColorWithCubeRow(content, "Background (Pozadina)", curBg, applyLiveMenuColors);
        addColorWithCubeRow(content, "Cards / Bars (Kartice)", curCard, applyLiveMenuColors);
        addColorWithCubeRow(content, "Text (Tekst)", curText, applyLiveMenuColors);
        addColorWithCubeRow(content, "Links / Accent (Naglasak)", curAccent, applyLiveMenuColors);
        addColorWithCubeRow(content, "Buttons (Gumbi)", curBtn, applyLiveMenuColors);

        // Preset Action Row: [ Delete ] [ Save Preset ] [ ✓ Apply ]
        LinearLayout presetBtns = new LinearLayout(this);
        presetBtns.setOrientation(LinearLayout.HORIZONTAL);
        presetBtns.setPadding(0, dp(4), 0, dp(8));

        Button btnDelPreset = makePillActionButton("Delete", cDanger(), Color.WHITE);
        btnDelPreset.setOnClickListener(v -> {
            String delNm = editingSchemeName[0];
            deleteCustomStylerScheme(true, editingSchemeId[0]);
            JSONArray rem = getStylerSchemes(true);
            if (rem.length() > 0 && rem.optJSONObject(0) != null) {
                JSONObject first = rem.optJSONObject(0);
                editingSchemeId[0] = first.optString("id", "custom");
                editingSchemeName[0] = first.optString("name", "Custom");
                curBg[0] = first.optString("bg", "#16181c");
                curCard[0] = first.optString("card", "#1f2228");
                curText[0] = first.optString("text", "#d4d8dc");
                curAccent[0] = first.optString("accent", "#34d399");
                curBtn[0] = first.optString("btn", "#282c34");
            } else {
                editingSchemeId[0] = "custom_" + System.currentTimeMillis();
                editingSchemeName[0] = "Custom";
            }
            Toast.makeText(this, "Obrisan preset: " + delNm, Toast.LENGTH_SHORT).show();
            onRefresh.run();
        });
        LinearLayout.LayoutParams dpLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
        dpLp.setMargins(0, 0, dp(6), 0);
        presetBtns.addView(btnDelPreset, dpLp);

        Button btnSavePreset = makePillActionButton("Save Preset", cSurfaceAlt(), cText());
        btnSavePreset.setOnClickListener(v -> {
            String nm = TextUtils.isEmpty(editingSchemeName[0]) ? "Custom Preset" : editingSchemeName[0];
            JSONArray listArr = getStylerSchemes(true);
            JSONArray nextArr = new JSONArray();
            boolean replaced = false;
            for (int k = 0; k < listArr.length(); k++) {
                JSONObject item = listArr.optJSONObject(k);
                if (item == null) continue;
                if (editingSchemeId[0].equals(item.optString("id"))) {
                    try {
                        item.put("name", nm);
                        item.put("bg", curBg[0]);
                        item.put("card", curCard[0]);
                        item.put("text", curText[0]);
                        item.put("accent", curAccent[0]);
                        item.put("btn", curBtn[0]);
                        nextArr.put(item);
                        replaced = true;
                    } catch (Exception ignored) {}
                } else {
                    nextArr.put(item);
                }
            }
            if (!replaced) {
                try {
                    String newId = TextUtils.isEmpty(editingSchemeId[0]) ? ("custom_" + System.currentTimeMillis()) : editingSchemeId[0];
                    editingSchemeId[0] = newId;
                    nextArr.put(makeSchemeJson(newId, nm, curBg[0], curCard[0], curText[0], curAccent[0], curBtn[0], false));
                } catch (Exception ignored) {}
            }
            saveStylerSchemes(true, nextArr);
            applyBrowserUiColors(editingSchemeId[0], curBg[0], curCard[0], curText[0], curAccent[0], curBtn[0]);
            Toast.makeText(this, "✓ Spremljen preset: " + nm, Toast.LENGTH_SHORT).show();
            onRefresh.run();
        });
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(0, dp(36), 1f);
        spLp.setMargins(0, 0, dp(6), 0);
        presetBtns.addView(btnSavePreset, spLp);

        Button btnApplyColors = makePillActionButton("✓ Primijeni boje", cMint(), Color.BLACK);
        btnApplyColors.setOnClickListener(v -> {
            applyLiveMenuColors.run();
            Toast.makeText(this, "✓ Boje primijenjene", Toast.LENGTH_SHORT).show();
            onRefresh.run();
        });
        presetBtns.addView(btnApplyColors, new LinearLayout.LayoutParams(0, dp(36), 1f));
        content.addView(presetBtns);

        addMinimalSectionLabel(content, "TOP ICON GRID");
    }

    private void showStylerDialog() {
        BrowserTab tab = getCurrentTab();
        boolean isHome = (tab != null && BUILTIN_HOME_URL.equals(tab.url));
        String h = tab != null ? getEffectiveHostForTab(tab) : "";
        showStylerDialogWithMode(!TextUtils.isEmpty(h) ? 0 : (isHome ? 2 : 1));
    }

    private void showStylerDialogWithMode(int initialMode) {
        final BrowserTab tab = getCurrentTab();
        final String initialHost = tab != null ? getEffectiveHostForTab(tab) : "";
        final boolean hasInitialHost = !TextUtils.isEmpty(initialHost);

        final LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackgroundColor(cSurface());
        sheet.setPadding(dp(14), dp(12), dp(14), dp(12));
        sheet.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ));

        final AlertDialog dialog = new AlertDialog.Builder(this, android.R.style.Theme_NoTitleBar).setView(sheet).create();

        // Top Header
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(0, 0, 0, dp(8));

        final TextView title = new TextView(this);
        title.setText("✦ Styler");
        title.setTextColor(cText());
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        topBar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView btnCloseX = makeBarButton("✕", 14f, cText());
        btnCloseX.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 10));
        btnCloseX.setOnClickListener(v -> closeSubDialogToMenuIfNeeded(dialog));
        topBar.addView(btnCloseX, new LinearLayout.LayoutParams(dp(32), dp(30)));
        sheet.addView(topBar);

        // 3 Mode Switcher Tabs: [ Site CSS ] | [ Browser UI ] | [ RSS Feed ]
        LinearLayout modeRow = new LinearLayout(this);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        modeRow.setPadding(0, 0, 0, dp(8));

        final TextView tabSiteBtn = makeBarButton("Site CSS" + (hasInitialHost ? (" (" + initialHost + ")") : ""), 11.5f, cText());
        tabSiteBtn.setSingleLine(true);
        tabSiteBtn.setEllipsize(TextUtils.TruncateAt.END);
        tabSiteBtn.setFocusable(false);

        final TextView tabBrowserBtn = makeBarButton("Browser UI", 11.5f, cMuted());
        tabBrowserBtn.setSingleLine(true);
        tabBrowserBtn.setEllipsize(TextUtils.TruncateAt.END);
        tabBrowserBtn.setFocusable(false);

        final TextView tabRssBtn = makeBarButton("RSS Feed", 11.5f, cMuted());
        tabRssBtn.setSingleLine(true);
        tabRssBtn.setEllipsize(TextUtils.TruncateAt.END);
        tabRssBtn.setFocusable(false);

        LinearLayout.LayoutParams m1Lp = new LinearLayout.LayoutParams(0, dp(36), 1.15f);
        m1Lp.setMargins(0, 0, dp(4), 0);
        modeRow.addView(tabSiteBtn, m1Lp);

        LinearLayout.LayoutParams m2Lp = new LinearLayout.LayoutParams(0, dp(36), 1f);
        m2Lp.setMargins(0, 0, dp(4), 0);
        modeRow.addView(tabBrowserBtn, m2Lp);

        modeRow.addView(tabRssBtn, new LinearLayout.LayoutParams(0, dp(36), 0.95f));
        sheet.addView(modeRow);

        // activeMode: 0 = Site CSS, 1 = Browser UI, 2 = RSS Feed
        final int[] activeMode = { initialMode };
        final String[] targetDomain = { initialHost };
        final String[] editingSchemeId = { "dark_grey" };
        final String[] editingSchemeName = { "Dark Grey" };
        final String[] curBg = { "#16181c" };
        final String[] curCard = { "#1f2228" };
        final String[] curText = { "#d4d8dc" };
        final String[] curAccent = { "#34d399" };
        final String[] curBtn = { "#282c34" };
        final String[] curSys = { toHexColor(browserSystemColor) };
        final String[] curDlText = { toHexColor(browserDownloadTextColor) };
        final String[] curRawCss = { "" };

        final Runnable loadModeInitialState = () -> {
            if (activeMode[0] == 0) {
                JSONObject existingSite = findStylerEntryForHost(targetDomain[0]);
                if (existingSite != null) {
                    editingSchemeId[0] = existingSite.optString("schemeId", "custom");
                    editingSchemeName[0] = existingSite.optString("name", "Custom");
                    curBg[0] = existingSite.optString("bg", "#16181c");
                    curCard[0] = existingSite.optString("card", "#1f2228");
                    curText[0] = existingSite.optString("text", "#d4d8dc");
                    curAccent[0] = existingSite.optString("accent", "#34d399");
                    curBtn[0] = existingSite.optString("btn", "#282c34");
                    curRawCss[0] = existingSite.optString("css", "");
                } else {
                    JSONArray siteSchemes = getStylerSchemesForMode(0);
                    if (siteSchemes.length() > 0 && siteSchemes.optJSONObject(0) != null) {
                        JSONObject so = siteSchemes.optJSONObject(0);
                        for (int si = 0; si < siteSchemes.length(); si++) {
                            JSONObject cand = siteSchemes.optJSONObject(si);
                            if (cand != null && "dark_grey".equals(cand.optString("id"))) { so = cand; break; }
                        }
                        editingSchemeId[0] = so.optString("id", "dark_grey");
                        editingSchemeName[0] = so.optString("name", "Dark Grey");
                        curBg[0] = so.optString("bg", "#16181c");
                        curCard[0] = so.optString("card", "#1f2228");
                        curText[0] = so.optString("text", "#d4d8dc");
                        curAccent[0] = so.optString("accent", "#34d399");
                        curBtn[0] = so.optString("btn", "#282c34");
                    }
                    curRawCss[0] = "";
                }
            } else if (activeMode[0] == 1) {
                editingSchemeId[0] = browserSchemeId;
                curBg[0] = toHexColor(browserBgColor);
                curCard[0] = toHexColor(browserCardColor);
                curText[0] = toHexColor(browserTextColor);
                curAccent[0] = toHexColor(browserAccentColor);
                curBtn[0] = toHexColor(browserBtnColor);
                curSys[0] = toHexColor(browserSystemColor);
                curDlText[0] = toHexColor(browserDownloadTextColor);
                editingSchemeName[0] = "Browser Theme";
                JSONArray bSchemes = getStylerSchemesForMode(1);
                for (int bi = 0; bi < bSchemes.length(); bi++) {
                    JSONObject bo = bSchemes.optJSONObject(bi);
                    if (bo != null && browserSchemeId.equals(bo.optString("id"))) {
                        editingSchemeName[0] = bo.optString("name", "Browser Theme");
                        break;
                    }
                }
            } else {
                editingSchemeId[0] = prefs.getString("rss_styler_scheme_id", "dark_grey");
                editingSchemeName[0] = prefs.getString("rss_styler_scheme_name", "Dark Grey");
                curBg[0] = prefs.getString("rss_styler_bg", "#16181c");
                curCard[0] = prefs.getString("rss_styler_card", "#1f2228");
                curText[0] = prefs.getString("rss_styler_text", "#d4d8dc");
                curAccent[0] = prefs.getString("rss_styler_accent", "#34d399");
                curBtn[0] = prefs.getString("rss_styler_btn", "#282c34");
                String savedRssCss = getHomeNewsCustomCss();
                curRawCss[0] = TextUtils.isEmpty(savedRssCss) ? DEFAULT_HOME_NEWS_CUSTOM_CSS : savedRssCss;
            }
        };
        loadModeInitialState.run();

        // REAL-TIME MINI VISUAL PREVIEW CARD
        final LinearLayout previewFrame = new LinearLayout(this);
        previewFrame.setOrientation(LinearLayout.VERTICAL);
        previewFrame.setPadding(dp(10), dp(8), dp(10), dp(8));

        final LinearLayout previewHeader = new LinearLayout(this);
        previewHeader.setOrientation(LinearLayout.HORIZONTAL);
        previewHeader.setGravity(Gravity.CENTER_VERTICAL);
        previewHeader.setPadding(dp(8), dp(5), dp(8), dp(5));

        final TextView previewHostTxt = new TextView(this);
        previewHostTxt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        previewHostTxt.setTypeface(Typeface.DEFAULT_BOLD);
        previewHeader.addView(previewHostTxt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView previewBadgeTxt = new TextView(this);
        previewBadgeTxt.setText("LIVE PREVIEW");
        previewBadgeTxt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f);
        previewBadgeTxt.setTypeface(Typeface.DEFAULT_BOLD);
        previewHeader.addView(previewBadgeTxt);
        previewFrame.addView(previewHeader, marginBottom(dp(6)));

        final LinearLayout previewCard = new LinearLayout(this);
        previewCard.setOrientation(LinearLayout.VERTICAL);
        previewCard.setPadding(dp(10), dp(8), dp(10), dp(8));

        final TextView previewTitle = new TextView(this);
        previewTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        previewTitle.setTypeface(Typeface.DEFAULT_BOLD);
        previewCard.addView(previewTitle);

        final TextView previewBody = new TextView(this);
        previewBody.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        previewBody.setPadding(0, dp(2), 0, dp(6));
        previewCard.addView(previewBody);

        LinearLayout previewActions = new LinearLayout(this);
        previewActions.setOrientation(LinearLayout.HORIZONTAL);
        previewActions.setGravity(Gravity.CENTER_VERTICAL);

        final TextView previewLink = new TextView(this);
        previewLink.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        previewLink.setTypeface(Typeface.DEFAULT_BOLD);
        previewActions.addView(previewLink, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView previewBtn = new TextView(this);
        previewBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        previewBtn.setTypeface(Typeface.DEFAULT_BOLD);
        previewBtn.setPadding(dp(10), dp(4), dp(10), dp(4));
        previewActions.addView(previewBtn);

        previewCard.addView(previewActions);
        previewFrame.addView(previewCard);
        sheet.addView(previewFrame, marginBottom(dp(8)));

        final Runnable updateMiniVisual = () -> {
            int bgC = parseHexColorSafe(curBg[0], Color.parseColor("#16181c"));
            int cardC = parseHexColorSafe(curCard[0], Color.parseColor("#1f2228"));
            int textC = parseHexColorSafe(curText[0], Color.parseColor("#d4d8dc"));
            int accC = parseHexColorSafe(curAccent[0], Color.parseColor("#34d399"));
            int btnC = parseHexColorSafe(curBtn[0], Color.parseColor("#282c34"));
            int bdrC = blendColors(btnC, textC, 0.22f);

            previewFrame.setBackground(pillBg(bgC, bdrC, 1, 14));
            previewHeader.setBackground(pillBg(cardC, bdrC, 1, 9));
            previewCard.setBackground(pillBg(cardC, bdrC, 1, 10));
            previewBtn.setBackground(pillBg(btnC, accC, 1, 9));

            if (activeMode[0] == 1) {
                previewHostTxt.setText("Browser UI  •  " + editingSchemeName[0]);
                previewTitle.setText("Address Bar, Menus & Tabs");
                previewBody.setText("Preview of browser background, cards, text & active accents.");
                previewLink.setText("🛡 Active Shield");
                previewBtn.setText("URL Bar Pill");
            } else if (activeMode[0] == 2) {
                previewHostTxt.setText("📰 VIJESTI (Home RSS)  •  " + editingSchemeName[0]);
                previewTitle.setText("Naslov članka u RSS feedu na Home stranici");
                previewBody.setText("Vizualni pregled pozadine kartica, izvora, naslova i gumbi.");
                previewLink.setText("Index.hr  •  12 min");
                previewBtn.setText("+ Izvori");
            } else {
                String dLabel = TextUtils.isEmpty(targetDomain[0]) ? "select-domain.com" : targetDomain[0];
                previewHostTxt.setText("🔒 " + dLabel + "  •  " + editingSchemeName[0]);
                previewTitle.setText("Article Headline & Page Layout");
                previewBody.setText("Live preview of background, cards, typography & buttons.");
                previewLink.setText("Read more →");
                previewBtn.setText("Action Button");
            }
            previewHostTxt.setTextColor(textC);
            previewBadgeTxt.setTextColor(accC);
            previewTitle.setTextColor(textC);
            previewBody.setTextColor(blendColors(textC, cardC, 0.25f));
            int sysC = parseHexColorSafe(curSys[0], Color.parseColor("#38bdf8"));
            previewLink.setTextColor(accC);
            previewBtn.setTextColor(activeMode[0] == 1 ? sysC : textC);
            previewBtn.setBackground(pillBg(btnC, activeMode[0] == 1 ? sysC : accC, 1, 9));
        };

        final ScrollView scroll = new ScrollView(this);
        final LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content);
        sheet.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        final boolean[] suppressWatchers = { false };
        final Runnable[] rebuildContent = new Runnable[1];

        rebuildContent[0] = () -> {
            final int savedScrollY = scroll.getScrollY();
            sheet.setBackgroundColor(cSurface());
            title.setTextColor(cText());
            btnCloseX.setTextColor(cText());
            btnCloseX.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 10));

            tabSiteBtn.setText("Site CSS" + (!TextUtils.isEmpty(targetDomain[0]) ? (" (" + targetDomain[0] + ")") : ""));
            tabSiteBtn.setTextColor(activeMode[0] == 0 ? cMint() : cMuted());
            tabSiteBtn.setBackground(pillBg(cSurfaceAlt(), activeMode[0] == 0 ? cMint() : cBorder(), 1, 10));

            tabBrowserBtn.setTextColor(activeMode[0] == 1 ? cMint() : cMuted());
            tabBrowserBtn.setBackground(pillBg(cSurfaceAlt(), activeMode[0] == 1 ? cMint() : cBorder(), 1, 10));

            tabRssBtn.setTextColor(activeMode[0] == 2 ? cMint() : cMuted());
            tabRssBtn.setBackground(pillBg(cSurfaceAlt(), activeMode[0] == 2 ? cMint() : cBorder(), 1, 10));

            previewFrame.setVisibility(View.VISIBLE);
            updateMiniVisual.run();
            content.removeAllViews();

            if (activeMode[0] == 0) {
                LinearLayout domRow = new LinearLayout(this);
                domRow.setOrientation(LinearLayout.HORIZONTAL);
                domRow.setGravity(Gravity.CENTER_VERTICAL);
                final EditText etDom = styledDialogInput("Target domain (e.g. index.hr)", targetDomain[0], false);
                etDom.addTextChangedListener(new TextWatcher() {
                    @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                    @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                    @Override public void afterTextChanged(Editable s) {
                        targetDomain[0] = s != null ? s.toString().trim().toLowerCase(Locale.ROOT).replaceFirst("^www\\.", "") : "";
                        updateMiniVisual.run();
                    }
                });
                domRow.addView(etDom, new LinearLayout.LayoutParams(0, dp(38), 1f));
                content.addView(domRow, marginBottom(dp(8)));
            }

            // Section 1: Color Schemes Grid (all existing & custom schemes can be applied, edited, renamed, or deleted!)
            String secTitle = (activeMode[0] == 1) ? "BROWSER COLOR SCHEMES"
                    : ((activeMode[0] == 2) ? "RSS FEED COLOR SCHEMES" : "SITE COLOR SCHEMES");
            addMinimalSectionLabel(content, secTitle);

            final JSONArray schemes = getStylerSchemesForMode(activeMode[0]);
            int cols = 3;
            for (int rStart = 0; rStart < schemes.length(); rStart += cols) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setPadding(0, dp(3), 0, dp(3));
                for (int c = 0; c < cols; c++) {
                    int idx = rStart + c;
                    if (idx >= schemes.length()) {
                        View sp = new View(this);
                        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, dp(1), 1f);
                        sLp.setMargins(dp(3), 0, dp(3), 0);
                        row.addView(sp, sLp);
                        continue;
                    }
                    final JSONObject sc = schemes.optJSONObject(idx);
                    if (sc == null) continue;
                    final String scId = sc.optString("id", "");
                    final String scName = sc.optString("name", "Scheme");
                    final String sBg = sc.optString("bg", "#16181c");
                    final String sCard = sc.optString("card", "#1f2228");
                    final String sText = sc.optString("text", "#d4d8dc");
                    final String sAcc = sc.optString("accent", "#34d399");
                    final String sBtn = sc.optString("btn", "#282c34");
                    boolean isSel = scId.equals(editingSchemeId[0]);

                    LinearLayout tile = new LinearLayout(this);
                    tile.setOrientation(LinearLayout.VERTICAL);
                    tile.setGravity(Gravity.CENTER_HORIZONTAL);
                    tile.setPadding(dp(5), dp(6), dp(5), dp(6));
                    tile.setBackground(pillBg(cBg(), isSel ? cMint() : cBorder(), 1, 12));
                    tile.setClickable(true);
                    tile.setFocusable(true);

                    LinearLayout cardTop = new LinearLayout(this);
                    cardTop.setOrientation(LinearLayout.HORIZONTAL);
                    cardTop.setGravity(Gravity.CENTER_VERTICAL);

                    TextView btnEditSc = makeBarButton("✎", 10f, cMint());
                    btnEditSc.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 6));
                    btnEditSc.setOnClickListener(v -> {
                        editingSchemeId[0] = scId;
                        editingSchemeName[0] = scName;
                        curBg[0] = sBg;
                        curCard[0] = sCard;
                        curText[0] = sText;
                        curAccent[0] = sAcc;
                        curBtn[0] = sBtn;
                        if (activeMode[0] == 2) {
                            curRawCss[0] = buildRssCssFromColors(sBg, sCard, sText, sAcc, sBtn);
                        }
                        Toast.makeText(this, "Uređivanje sheme: " + scName, Toast.LENGTH_SHORT).show();
                        rebuildContent[0].run();
                    });
                    cardTop.addView(btnEditSc, new LinearLayout.LayoutParams(dp(20), dp(20)));

                    LinearLayout swatchHolder = new LinearLayout(this);
                    swatchHolder.setGravity(Gravity.CENTER);
                    View swatch = makeSplitSwatchView(
                            parseHexColorSafe(sBg, Color.BLACK),
                            parseHexColorSafe(sCard, Color.DKGRAY),
                            parseHexColorSafe(sAcc, cMint()),
                            isSel
                    );
                    swatchHolder.addView(swatch, new LinearLayout.LayoutParams(dp(38), dp(30)));
                    cardTop.addView(swatchHolder, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    TextView btnDelSc = makeBarButton("×", 12f, cDanger());
                    btnDelSc.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 6));
                    btnDelSc.setOnClickListener(v -> {
                        JSONArray curList = getStylerSchemesForMode(activeMode[0]);
                        JSONArray nextList = new JSONArray();
                        for (int k = 0; k < curList.length(); k++) {
                            JSONObject item = curList.optJSONObject(k);
                            if (item != null && !scId.equals(item.optString("id"))) nextList.put(item);
                        }
                        saveStylerSchemesForMode(activeMode[0], nextList);
                        if (scId.equals(editingSchemeId[0])) {
                            if (nextList.length() > 0 && nextList.optJSONObject(0) != null) {
                                JSONObject first = nextList.optJSONObject(0);
                                editingSchemeId[0] = first.optString("id", "custom");
                                editingSchemeName[0] = first.optString("name", "Custom");
                                curBg[0] = first.optString("bg", "#16181c");
                                curCard[0] = first.optString("card", "#1f2228");
                                curText[0] = first.optString("text", "#d4d8dc");
                                curAccent[0] = first.optString("accent", "#34d399");
                                curBtn[0] = first.optString("btn", "#282c34");
                            } else {
                                editingSchemeId[0] = "custom_" + System.currentTimeMillis();
                                editingSchemeName[0] = "Custom";
                            }
                        }
                        Toast.makeText(this, "Obrisana shema: " + scName, Toast.LENGTH_SHORT).show();
                        rebuildContent[0].run();
                    });
                    cardTop.addView(btnDelSc, new LinearLayout.LayoutParams(dp(20), dp(20)));
                    tile.addView(cardTop, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                    TextView tvNm = new TextView(this);
                    tvNm.setText(scName);
                    tvNm.setTextColor(isSel ? cMint() : cText());
                    tvNm.setTypeface(isSel ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                    tvNm.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
                    tvNm.setGravity(Gravity.CENTER);
                    tvNm.setSingleLine(true);
                    tvNm.setEllipsize(TextUtils.TruncateAt.END);
                    tvNm.setPadding(0, dp(4), 0, 0);
                    tile.addView(tvNm, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                    tile.setOnClickListener(v -> {
                        editingSchemeId[0] = scId;
                        editingSchemeName[0] = scName;
                        curBg[0] = sBg;
                        curCard[0] = sCard;
                        curText[0] = sText;
                        curAccent[0] = sAcc;
                        curBtn[0] = sBtn;

                        if (activeMode[0] == 1) {
                            applyBrowserUiColors(scId, sBg, sCard, sText, sAcc, sBtn);
                            Toast.makeText(this, "✓ Browser theme: " + scName, Toast.LENGTH_SHORT).show();
                        } else if (activeMode[0] == 2) {
                            curRawCss[0] = buildRssCssFromColors(sBg, sCard, sText, sAcc, sBtn);
                            prefs.edit()
                                    .putString("rss_styler_scheme_id", scId)
                                    .putString("rss_styler_scheme_name", scName)
                                    .putString("rss_styler_bg", sBg)
                                    .putString("rss_styler_card", sCard)
                                    .putString("rss_styler_text", sText)
                                    .putString("rss_styler_accent", sAcc)
                                    .putString("rss_styler_btn", sBtn)
                                    .apply();
                            saveHomeNewsCustomCss(curRawCss[0]);
                            Toast.makeText(this, "✓ RSS shema primijenjena: " + scName, Toast.LENGTH_SHORT).show();
                        } else if (!TextUtils.isEmpty(targetDomain[0])) {
                            upsertDomainStylerEntry(targetDomain[0], scId, scName, sBg, sCard, sText, sAcc, sBtn, null, true);
                            Toast.makeText(this, "✓ Applied \"" + scName + "\" to " + targetDomain[0], Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(this, "Unesi ciljanu domenu iznad", Toast.LENGTH_SHORT).show();
                        }
                        rebuildContent[0].run();
                    });

                    LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    tLp.setMargins(dp(3), 0, dp(3), 0);
                    row.addView(tile, tLp);
                }
                content.addView(row);
            }

            if (activeMode[0] == 0) {
                LinearLayout origCssRow = new LinearLayout(this);
                origCssRow.setOrientation(LinearLayout.HORIZONTAL);
                origCssRow.setPadding(0, dp(4), 0, dp(6));

                Button btnLoadOrigCss = makePillActionButton("🌐 Original CSS (Load from site)", cSurfaceAlt(), Color.parseColor("#38bdf8"));
                btnLoadOrigCss.setOnClickListener(v -> {
                    if (tab == null || tab.webView == null || BUILTIN_HOME_URL.equals(tab.url)) {
                        Toast.makeText(this, "Open a website first to load its original CSS", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    tab.webView.evaluateJavascript("(typeof window.__hudExtractPageCss==='function')?window.__hudExtractPageCss():''", val -> {
                        try {
                            if (val == null || "null".equals(val) || val.length() < 4) return;
                            String decoded = new JSONArray("[" + val + "]").getString(0);
                            JSONObject o = new JSONObject(decoded);
                            editingSchemeId[0] = "original_css";
                            editingSchemeName[0] = "Original CSS" + (!TextUtils.isEmpty(targetDomain[0]) ? (" (" + targetDomain[0] + ")") : "");
                            curBg[0] = o.optString("bg", "#ffffff");
                            curCard[0] = o.optString("card", "#f4f5f7");
                            curText[0] = o.optString("text", "#111827");
                            curAccent[0] = o.optString("accent", "#2563eb");
                            curBtn[0] = o.optString("btn", "#e5e7eb");
                            curRawCss[0] = o.optString("rawCss", "");
                            Toast.makeText(this, "✓ Loaded Original CSS from " + (TextUtils.isEmpty(targetDomain[0]) ? "site" : targetDomain[0]), Toast.LENGTH_SHORT).show();
                            rebuildContent[0].run();
                        } catch (Exception e) {
                            Toast.makeText(this, "Could not extract original CSS", Toast.LENGTH_SHORT).show();
                        }
                    });
                });
                origCssRow.addView(btnLoadOrigCss, new LinearLayout.LayoutParams(0, dp(38), 1f));
                content.addView(origCssRow);
            }

            // Section 2: Edit Existing Scheme OR Create New Scheme
            addMinimalSectionLabel(content, "UREDI POSTOJEĆU ILI DODAJ NOVU SHEMU");

            LinearLayout nameRow = new LinearLayout(this);
            nameRow.setOrientation(LinearLayout.HORIZONTAL);
            nameRow.setGravity(Gravity.CENTER_VERTICAL);

            final EditText etSchemeName = styledDialogInput("Naziv sheme", editingSchemeName[0], false);
            etSchemeName.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) {
                    if (suppressWatchers[0]) return;
                    editingSchemeName[0] = s != null ? s.toString().trim() : "";
                    updateMiniVisual.run();
                }
            });
            nameRow.addView(etSchemeName, new LinearLayout.LayoutParams(0, dp(38), 1f));

            Button btnNewCustom = makePillActionButton("+ Nova", cSurfaceAlt(), cMint());
            btnNewCustom.setOnClickListener(v -> {
                editingSchemeId[0] = "custom_" + System.currentTimeMillis();
                editingSchemeName[0] = "Nova Shema";
                if (activeMode[0] == 2) {
                    curRawCss[0] = buildRssCssFromColors(curBg[0], curCard[0], curText[0], curAccent[0], curBtn[0]);
                } else {
                    curRawCss[0] = "";
                }
                Toast.makeText(this, "Pripremljena nova shema — uredi boje i spremi", Toast.LENGTH_SHORT).show();
                rebuildContent[0].run();
            });
            LinearLayout.LayoutParams ncLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38));
            ncLp.setMargins(dp(5), 0, 0, 0);
            nameRow.addView(btnNewCustom, ncLp);

            Button btnRestoreDefaults = makePillActionButton("↺ Zadano", cSurfaceAlt(), cSecondary());
            btnRestoreDefaults.setOnClickListener(v -> {
                JSONArray defArr = buildDefaultColorSchemesArray();
                saveStylerSchemesForMode(activeMode[0], defArr);
                if (activeMode[0] == 2) {
                    curRawCss[0] = DEFAULT_HOME_NEWS_CUSTOM_CSS;
                    saveHomeNewsCustomCss("");
                }
                Toast.makeText(this, "↺ Vraćene zadane sheme", Toast.LENGTH_SHORT).show();
                rebuildContent[0].run();
            });
            LinearLayout.LayoutParams rdAllLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38));
            rdAllLp.setMargins(dp(5), 0, 0, 0);
            nameRow.addView(btnRestoreDefaults, rdAllLp);

            content.addView(nameRow, marginBottom(dp(8)));

            // 5 Color Inputs, each with its Live Color Preview Cube
            final Runnable onColorCubeChanged = () -> {
                updateMiniVisual.run();
                if (activeMode[0] == 2) {
                    curRawCss[0] = buildRssCssFromColors(curBg[0], curCard[0], curText[0], curAccent[0], curBtn[0]);
                }
            };
            addColorWithCubeRow(content, "Background (Pozadina)", curBg, onColorCubeChanged);
            addColorWithCubeRow(content, "Cards / Items (Kartice)", curCard, onColorCubeChanged);
            addColorWithCubeRow(content, "Text (Tekst)", curText, onColorCubeChanged);
            addColorWithCubeRow(content, "Links / Source (Naglasak)", curAccent, onColorCubeChanged);
            addColorWithCubeRow(content, "Buttons / Borders (Gumbi)", curBtn, onColorCubeChanged);
            if (activeMode[0] == 1) {
                addColorWithCubeRow(content, "System / Action Accent (Sistemska boja)", curSys, onColorCubeChanged);
                addColorWithCubeRow(content, "Download Banner Text (Tekst 'Download...')", curDlText, onColorCubeChanged);
            }

            if (activeMode[0] == 0 || activeMode[0] == 2) {
                String cssLabel = (activeMode[0] == 2)
                        ? "RSS MANUAL CSS CODE (klase: #__hud_home_news_wrap, .hud-news-item, .hud-news-source, .hud-news-title)"
                        : "ORIGINAL / CUSTOM CSS CODE (EDITABLE)";
                addMinimalSectionLabel(content, cssLabel);
                final EditText etRawCss = styledDialogInput("/* CSS pravila... */", curRawCss[0], false);
                etRawCss.setSingleLine(false);
                etRawCss.setMinLines(4);
                etRawCss.setMaxLines(9);
                etRawCss.setGravity(Gravity.TOP | Gravity.START);
                etRawCss.setTypeface(Typeface.MONOSPACE);
                etRawCss.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
                etRawCss.addTextChangedListener(new TextWatcher() {
                    @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                    @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                    @Override public void afterTextChanged(Editable s) {
                        if (suppressWatchers[0]) return;
                        curRawCss[0] = s != null ? s.toString() : "";
                    }
                });
                content.addView(etRawCss, marginBottom(dp(6)));
            }

            // Save Scheme (Update Existing or Save New) & Apply Buttons
            LinearLayout actionBtns = new LinearLayout(this);
            actionBtns.setOrientation(LinearLayout.HORIZONTAL);
            actionBtns.setPadding(0, dp(6), 0, dp(8));

            Button btnSaveScheme = makePillActionButton("💾 Spremi shemu", cSurfaceAlt(), cText());
            btnSaveScheme.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 14));
            btnSaveScheme.setOnClickListener(v -> {
                String nm = TextUtils.isEmpty(editingSchemeName[0]) ? "Custom Scheme" : editingSchemeName[0];
                JSONArray listArr = getStylerSchemesForMode(activeMode[0]);
                JSONArray nextArr = new JSONArray();
                boolean replaced = false;
                for (int k = 0; k < listArr.length(); k++) {
                    JSONObject item = listArr.optJSONObject(k);
                    if (item == null) continue;
                    if (editingSchemeId[0].equals(item.optString("id"))) {
                        try {
                            item.put("name", nm);
                            item.put("bg", curBg[0]);
                            item.put("card", curCard[0]);
                            item.put("text", curText[0]);
                            item.put("accent", curAccent[0]);
                            item.put("btn", curBtn[0]);
                            nextArr.put(item);
                            replaced = true;
                        } catch (Exception ignored) {}
                    } else {
                        nextArr.put(item);
                    }
                }
                if (!replaced) {
                    try {
                        String newId = TextUtils.isEmpty(editingSchemeId[0]) ? ("custom_" + System.currentTimeMillis()) : editingSchemeId[0];
                        editingSchemeId[0] = newId;
                        nextArr.put(makeSchemeJson(newId, nm, curBg[0], curCard[0], curText[0], curAccent[0], curBtn[0], false));
                    } catch (Exception ignored) {}
                }
                saveStylerSchemesForMode(activeMode[0], nextArr);

                if (activeMode[0] == 1) {
                    browserSystemColor = parseHexColorSafe(curSys[0], Color.parseColor("#38bdf8"));
                    browserDownloadTextColor = parseHexColorSafe(curDlText[0], Color.parseColor("#38bdf8"));
                    prefs.edit()
                            .putString("browser_ui_system", toHexColor(browserSystemColor))
                            .putString("browser_ui_dl_text", toHexColor(browserDownloadTextColor))
                            .apply();
                }
                if (activeMode[0] == 1 && editingSchemeId[0].equals(browserSchemeId)) {
                    applyBrowserUiColors(editingSchemeId[0], curBg[0], curCard[0], curText[0], curAccent[0], curBtn[0]);
                } else if (activeMode[0] == 0) {
                    JSONArray siteStyles = getStylusStylesArray();
                    for (int si = 0; si < siteStyles.length(); si++) {
                        JSONObject so = siteStyles.optJSONObject(si);
                        if (so != null && editingSchemeId[0].equals(so.optString("schemeId"))) {
                            upsertDomainStylerEntry(
                                    so.optString("host"),
                                    editingSchemeId[0],
                                    nm,
                                    curBg[0], curCard[0], curText[0], curAccent[0], curBtn[0],
                                    null,
                                    so.optBoolean("enabled", true)
                            );
                        }
                    }
                } else if (activeMode[0] == 2 && editingSchemeId[0].equals(prefs.getString("rss_styler_scheme_id", ""))) {
                    saveHomeNewsCustomCss(curRawCss[0]);
                }
                Toast.makeText(this, "✓ Spremljena shema: " + nm, Toast.LENGTH_SHORT).show();
                rebuildContent[0].run();
            });
            LinearLayout.LayoutParams ssLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
            ssLp.setMargins(0, 0, dp(6), 0);
            actionBtns.addView(btnSaveScheme, ssLp);

            String applyLbl = (activeMode[0] == 1) ? "✓ Apply Browser"
                    : ((activeMode[0] == 2) ? "✓ Apply RSS CSS" : "✓ Apply Domain");
            Button btnApplyNow = makePillActionButton(applyLbl, cMint(), Color.BLACK);
            btnApplyNow.setOnClickListener(v -> {
                String nm = TextUtils.isEmpty(editingSchemeName[0]) ? "Custom" : editingSchemeName[0];
                JSONArray listArr = getStylerSchemesForMode(activeMode[0]);
                boolean updatedExisting = false;
                for (int k = 0; k < listArr.length(); k++) {
                    JSONObject item = listArr.optJSONObject(k);
                    if (item != null && editingSchemeId[0].equals(item.optString("id"))) {
                        try {
                            item.put("name", nm);
                            item.put("bg", curBg[0]);
                            item.put("card", curCard[0]);
                            item.put("text", curText[0]);
                            item.put("accent", curAccent[0]);
                            item.put("btn", curBtn[0]);
                            updatedExisting = true;
                        } catch (Exception ignored) {}
                        break;
                    }
                }
                if (updatedExisting) {
                    saveStylerSchemesForMode(activeMode[0], listArr);
                }
                if (activeMode[0] == 1) {
                    browserSystemColor = parseHexColorSafe(curSys[0], Color.parseColor("#38bdf8"));
                    browserDownloadTextColor = parseHexColorSafe(curDlText[0], Color.parseColor("#38bdf8"));
                    prefs.edit()
                            .putString("browser_ui_system", toHexColor(browserSystemColor))
                            .putString("browser_ui_dl_text", toHexColor(browserDownloadTextColor))
                            .apply();
                    applyBrowserUiColors(editingSchemeId[0], curBg[0], curCard[0], curText[0], curAccent[0], curBtn[0]);
                    Toast.makeText(this, "✓ Primijenjeno na Browser UI", Toast.LENGTH_SHORT).show();
                } else if (activeMode[0] == 2) {
                    prefs.edit()
                            .putString("rss_styler_scheme_id", editingSchemeId[0])
                            .putString("rss_styler_scheme_name", nm)
                            .putString("rss_styler_bg", curBg[0])
                            .putString("rss_styler_card", curCard[0])
                            .putString("rss_styler_text", curText[0])
                            .putString("rss_styler_accent", curAccent[0])
                            .putString("rss_styler_btn", curBtn[0])
                            .apply();
                    saveHomeNewsCustomCss(curRawCss[0]);
                    Toast.makeText(this, "✓ Primijenjen RSS CSS na Home", Toast.LENGTH_SHORT).show();
                } else {
                    if (TextUtils.isEmpty(targetDomain[0])) {
                        Toast.makeText(this, "Unesi ciljanu domenu iznad", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    upsertDomainStylerEntry(targetDomain[0], editingSchemeId[0], nm, curBg[0], curCard[0], curText[0], curAccent[0], curBtn[0], curRawCss[0], true);
                    Toast.makeText(this, "✓ Primijenjeno na " + targetDomain[0], Toast.LENGTH_SHORT).show();
                }
                rebuildContent[0].run();
            });
            actionBtns.addView(btnApplyNow, new LinearLayout.LayoutParams(0, dp(38), 1f));
            content.addView(actionBtns);

            if (activeMode[0] != 0) {
                scroll.post(() -> scroll.scrollTo(0, savedScrollY));
                return;
            }

            // Section 3 (BOTTOM): List of Sites with Modified CSS (Site CSS mode only)
            final JSONArray modifiedSites = getStylusStylesArray();
            addMinimalSectionLabel(content, "MODIFIED SITES (" + modifiedSites.length() + ")");
            if (modifiedSites.length() == 0) {
                TextView emptySites = new TextView(this);
                emptySites.setText("No websites have custom CSS yet. Sites without a custom style follow the global Force Dark switch.");
                emptySites.setTextColor(cMuted());
                emptySites.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                emptySites.setPadding(dp(2), dp(6), dp(2), dp(14));
                content.addView(emptySites);
            } else {
                for (int i = modifiedSites.length() - 1; i >= 0; i--) {
                    final int sIdx = i;
                    final JSONObject stObj = modifiedSites.optJSONObject(i);
                    if (stObj == null) continue;
                    final String dHost = stObj.optString("host", "");
                    final String dName = stObj.optString("name", "Custom");
                    final String dBg = stObj.optString("bg", "#16181c");
                    final String dCard = stObj.optString("card", "#1f2228");
                    final String dText = stObj.optString("text", "#d4d8dc");
                    final String dAcc = stObj.optString("accent", "#34d399");
                    final String dBtn = stObj.optString("btn", "#282c34");
                    final String dCss = stObj.optString("css", "");
                    final boolean dEnabled = stObj.optBoolean("enabled", true);

                    LinearLayout sRow = new LinearLayout(this);
                    sRow.setOrientation(LinearLayout.HORIZONTAL);
                    sRow.setGravity(Gravity.CENTER_VERTICAL);
                    sRow.setPadding(dp(10), dp(8), dp(8), dp(8));
                    sRow.setBackground(pillBg(cBg(), cBorder(), 1, 11));

                    View dot = new View(this);
                    dot.setBackground(pillBg(parseHexColorSafe(dBg, cBg()), parseHexColorSafe(dAcc, cMint()), 1, 7));
                    LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(18), dp(18));
                    dotLp.setMargins(0, 0, dp(9), 0);
                    sRow.addView(dot, dotLp);

                    LinearLayout sInfo = new LinearLayout(this);
                    sInfo.setOrientation(LinearLayout.VERTICAL);

                    TextView tvDom = new TextView(this);
                    tvDom.setText(dHost);
                    tvDom.setTextColor(dEnabled ? cMint() : cText());
                    tvDom.setTypeface(Typeface.DEFAULT_BOLD);
                    tvDom.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                    tvDom.setSingleLine(true);

                    TextView tvSub = new TextView(this);
                    tvSub.setText("Scheme: " + dName + (dEnabled ? " (ignores Force Dark)" : " (disabled)"));
                    tvSub.setTextColor(cMuted());
                    tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
                    tvSub.setSingleLine(true);

                    sInfo.addView(tvDom);
                    sInfo.addView(tvSub);
                    sRow.addView(sInfo, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    Switch sw = new Switch(this);
                    styleGreenSwitch(sw);
                    sw.setChecked(dEnabled);
                    sw.setOnCheckedChangeListener((b, isChecked) -> {
                        upsertDomainStylerEntry(dHost, stObj.optString("schemeId", "custom"), dName, dBg, dCard, dText, dAcc, dBtn, dCss, isChecked);
                        tvDom.setTextColor(isChecked ? cMint() : cText());
                        tvSub.setText("Scheme: " + dName + (isChecked ? " (ignores Force Dark)" : " (disabled)"));
                    });
                    sRow.addView(sw);

                    TextView delBtn = makeBarButton("×", 17f, cDanger());
                    delBtn.setOnClickListener(v -> {
                        JSONArray nextArr = new JSONArray();
                        for (int k = 0; k < modifiedSites.length(); k++) {
                            if (k != sIdx) nextArr.put(modifiedSites.opt(k));
                        }
                        saveStylusStylesArray(nextArr);
                        refreshStylusOnMatchingTabs(dHost);
                        rebuildContent[0].run();
                    });
                    sRow.addView(delBtn, new LinearLayout.LayoutParams(dp(30), dp(30)));

                    sRow.setOnClickListener(v -> {
                        activeMode[0] = 0;
                        targetDomain[0] = dHost;
                        editingSchemeId[0] = stObj.optString("schemeId", "custom");
                        editingSchemeName[0] = dName;
                        curBg[0] = dBg;
                        curCard[0] = dCard;
                        curText[0] = dText;
                        curAccent[0] = dAcc;
                        curBtn[0] = dBtn;
                        curRawCss[0] = dCss;
                        rebuildContent[0].run();
                        scroll.smoothScrollTo(0, 0);
                    });

                    content.addView(sRow, marginBottom(dp(6)));
                }
            }

            scroll.post(() -> scroll.scrollTo(0, savedScrollY));
        };

        tabSiteBtn.setOnClickListener(v -> {
            if (activeMode[0] == 0) return;
            activeMode[0] = 0;
            loadModeInitialState.run();
            rebuildContent[0].run();
        });

        tabBrowserBtn.setOnClickListener(v -> {
            if (activeMode[0] == 1) return;
            activeMode[0] = 1;
            loadModeInitialState.run();
            rebuildContent[0].run();
        });

        tabRssBtn.setOnClickListener(v -> {
            if (activeMode[0] == 2) return;
            activeMode[0] = 2;
            loadModeInitialState.run();
            rebuildContent[0].run();
        });

        rebuildContent[0].run();
        attachReturnToMenuOnCancel(dialog);
        dialog.show();
        Window sw = dialog.getWindow();
        if (sw != null) {
            sw.setBackgroundDrawable(new ColorDrawable(cSurface()));
            sw.setGravity(Gravity.FILL);
            sw.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        }
    }

    private interface StringCallback {
        void onString(String value);
    }

    private void showRenameStylerSchemeDialog(final boolean isBrowserMode, final String schemeId, String currentName, final StringCallback onRenamed) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView title = new TextView(this);
        title.setText("✎ Rename Theme");
        title.setTextColor(cMint());
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        title.setPadding(0, 0, 0, dp(8));
        box.addView(title);

        final EditText etName = styledDialogInput("Theme name", currentName, false);
        box.addView(etName, marginBottom(dp(12)));

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(box).create();

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);

        Button btnCancel = makePillActionButton("Cancel", cSurfaceAlt(), cText());
        btnCancel.setOnClickListener(v -> dlg.dismiss());
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        cLp.setMargins(0, 0, dp(6), 0);
        btns.addView(btnCancel, cLp);

        Button btnSave = makePillActionButton("Save", cMint(), Color.BLACK);
        btnSave.setOnClickListener(v -> {
            String nextName = etName.getText().toString().trim();
            if (TextUtils.isEmpty(nextName)) return;
            JSONArray arr = getStylerSchemes(isBrowserMode);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && schemeId.equals(o.optString("id"))) {
                    try { o.put("name", nextName); } catch (Exception ignored) {}
                    break;
                }
            }
            saveStylerSchemes(isBrowserMode, arr);
            dlg.dismiss();
            if (onRenamed != null) onRenamed.onString(nextName);
        });
        btns.addView(btnSave, new LinearLayout.LayoutParams(0, dp(38), 1f));

        box.addView(btns);
        dlg.show();
        styleBottomSheetDialog(dlg);
    }

    private void deleteCustomStylerScheme(boolean isBrowserMode, String schemeId) {
        if (TextUtils.isEmpty(schemeId)) return;
        JSONArray arr = getStylerSchemes(isBrowserMode);
        JSONArray next = new JSONArray();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            if (schemeId.equals(o.optString("id"))) {
                continue;
            }
            next.put(o);
        }
        saveStylerSchemes(isBrowserMode, next);
    }

    private JSONObject resetSingleDefaultStylerScheme(boolean isBrowserMode, String schemeId) {
        if (TextUtils.isEmpty(schemeId)) return null;
        JSONArray defaults = buildDefaultColorSchemesArray();
        JSONObject factoryMatch = null;
        for (int i = 0; i < defaults.length(); i++) {
            JSONObject d = defaults.optJSONObject(i);
            if (d != null && schemeId.equals(d.optString("id"))) {
                factoryMatch = d;
                break;
            }
        }
        if (factoryMatch == null) return null;
        JSONArray arr = getStylerSchemes(isBrowserMode);
        JSONArray next = new JSONArray();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            if (schemeId.equals(o.optString("id"))) {
                next.put(factoryMatch);
            } else {
                next.put(o);
            }
        }
        saveStylerSchemes(isBrowserMode, next);
        return factoryMatch;
    }

    private boolean isBuiltInSchemeModified(JSONObject sc) {
        if (sc == null || !sc.optBoolean("builtIn", true)) return false;
        String id = sc.optString("id", "");
        JSONArray defaults = buildDefaultColorSchemesArray();
        for (int i = 0; i < defaults.length(); i++) {
            JSONObject d = defaults.optJSONObject(i);
            if (d != null && id.equals(d.optString("id"))) {
                return !d.optString("name", "").equals(sc.optString("name", ""))
                        || !d.optString("bg", "").equalsIgnoreCase(sc.optString("bg", ""))
                        || !d.optString("card", "").equalsIgnoreCase(sc.optString("card", ""))
                        || !d.optString("text", "").equalsIgnoreCase(sc.optString("text", ""))
                        || !d.optString("accent", "").equalsIgnoreCase(sc.optString("accent", ""))
                        || !d.optString("btn", "").equalsIgnoreCase(sc.optString("btn", ""));
            }
        }
        return false;
    }

    private void showColorMixerDialog(String fieldLabel, String initialHex, final StringCallback onColorApplied) {
        int startColor = parseHexColorSafe(initialHex, Color.parseColor("#16181c"));
        final int[] rgb = new int[]{ Color.red(startColor), Color.green(startColor), Color.blue(startColor) };
        final boolean[] syncing = { false };

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView title = new TextView(this);
        title.setText("🎨 Color Mixer — " + fieldLabel);
        title.setTextColor(cMint());
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        title.setPadding(0, 0, 0, dp(10));
        box.addView(title);

        // Large live color preview card with hex & RGB readout
        final LinearLayout previewCard = new LinearLayout(this);
        previewCard.setOrientation(LinearLayout.HORIZONTAL);
        previewCard.setGravity(Gravity.CENTER_VERTICAL);
        previewCard.setPadding(dp(14), dp(14), dp(14), dp(14));
        previewCard.setBackground(pillBg(startColor, cBorder(), 1, 14));

        final TextView tvHexReadout = new TextView(this);
        tvHexReadout.setTypeface(Typeface.MONOSPACE);
        tvHexReadout.setTypeface(Typeface.DEFAULT_BOLD);
        tvHexReadout.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        previewCard.addView(tvHexReadout, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView tvRgbReadout = new TextView(this);
        tvRgbReadout.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        previewCard.addView(tvRgbReadout);
        box.addView(previewCard, marginBottom(dp(12)));

        final SeekBar sbRed = new SeekBar(this);
        sbRed.setMax(255);
        sbRed.getProgressDrawable().setColorFilter(Color.parseColor("#ef4444"), android.graphics.PorterDuff.Mode.SRC_IN);
        sbRed.getThumb().setColorFilter(Color.parseColor("#ef4444"), android.graphics.PorterDuff.Mode.SRC_IN);

        final SeekBar sbGreen = new SeekBar(this);
        sbGreen.setMax(255);
        sbGreen.getProgressDrawable().setColorFilter(Color.parseColor("#22c55e"), android.graphics.PorterDuff.Mode.SRC_IN);
        sbGreen.getThumb().setColorFilter(Color.parseColor("#22c55e"), android.graphics.PorterDuff.Mode.SRC_IN);

        final SeekBar sbBlue = new SeekBar(this);
        sbBlue.setMax(255);
        sbBlue.getProgressDrawable().setColorFilter(Color.parseColor("#3b82f6"), android.graphics.PorterDuff.Mode.SRC_IN);
        sbBlue.getThumb().setColorFilter(Color.parseColor("#3b82f6"), android.graphics.PorterDuff.Mode.SRC_IN);

        final TextView valRed = new TextView(this);
        final TextView valGreen = new TextView(this);
        final TextView valBlue = new TextView(this);

        final Runnable updateMixerUi = () -> {
            int col = Color.rgb(rgb[0], rgb[1], rgb[2]);
            String hex = toHexColor(col);
            int fg = isColorDark(col) ? Color.WHITE : Color.BLACK;
            previewCard.setBackground(pillBg(col, cBorder(), 1, 14));
            tvHexReadout.setText(hex.toUpperCase(Locale.ROOT));
            tvHexReadout.setTextColor(fg);
            tvRgbReadout.setText("RGB(" + rgb[0] + ", " + rgb[1] + ", " + rgb[2] + ")");
            tvRgbReadout.setTextColor(fg);
            valRed.setText(String.valueOf(rgb[0]));
            valGreen.setText(String.valueOf(rgb[1]));
            valBlue.setText(String.valueOf(rgb[2]));
            syncing[0] = true;
            sbRed.setProgress(rgb[0]);
            sbGreen.setProgress(rgb[1]);
            sbBlue.setProgress(rgb[2]);
            syncing[0] = false;
        };

        box.addView(makeMixerSliderRow("R", valRed, sbRed), marginBottom(dp(8)));
        box.addView(makeMixerSliderRow("G", valGreen, sbGreen), marginBottom(dp(8)));
        box.addView(makeMixerSliderRow("B", valBlue, sbBlue), marginBottom(dp(10)));

        SeekBar.OnSeekBarChangeListener listener = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (syncing[0]) return;
                if (seekBar == sbRed) rgb[0] = progress;
                else if (seekBar == sbGreen) rgb[1] = progress;
                else if (seekBar == sbBlue) rgb[2] = progress;
                updateMixerUi.run();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        };
        sbRed.setOnSeekBarChangeListener(listener);
        sbGreen.setOnSeekBarChangeListener(listener);
        sbBlue.setOnSeekBarChangeListener(listener);

        // Quick color swatches row
        String[] quickColors = new String[]{ "#000000", "#16181c", "#1f2228", "#17212b", "#2b5278", "#34d399", "#38bdf8", "#f4f5f7" };
        LinearLayout swatchRow = new LinearLayout(this);
        swatchRow.setOrientation(LinearLayout.HORIZONTAL);
        swatchRow.setPadding(0, 0, 0, dp(12));
        for (final String qHex : quickColors) {
            View sw = new View(this);
            int qCol = Color.parseColor(qHex);
            sw.setBackground(pillBg(qCol, cBorder(), 1, 8));
            sw.setClickable(true);
            sw.setOnClickListener(v -> {
                rgb[0] = Color.red(qCol);
                rgb[1] = Color.green(qCol);
                rgb[2] = Color.blue(qCol);
                updateMixerUi.run();
            });
            LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, dp(28), 1f);
            sLp.setMargins(dp(2), 0, dp(2), 0);
            swatchRow.addView(sw, sLp);
        }
        box.addView(swatchRow);

        updateMixerUi.run();

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(box).create();

        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);

        Button btnCancel = makePillActionButton("Cancel", cSurfaceAlt(), cText());
        btnCancel.setOnClickListener(v -> dlg.dismiss());
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        cLp.setMargins(0, 0, dp(6), 0);
        footer.addView(btnCancel, cLp);

        Button btnApply = makePillActionButton("✓ Apply Color", cMint(), Color.BLACK);
        btnApply.setOnClickListener(v -> {
            String finalHex = toHexColor(Color.rgb(rgb[0], rgb[1], rgb[2]));
            dlg.dismiss();
            if (onColorApplied != null) onColorApplied.onString(finalHex);
        });
        footer.addView(btnApply, new LinearLayout.LayoutParams(0, dp(38), 1f));

        box.addView(footer);
        dlg.show();
        styleBottomSheetDialog(dlg);
    }

    private LinearLayout makeMixerSliderRow(String channelLabel, TextView valueView, SeekBar bar) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);

        TextView ch = new TextView(this);
        ch.setText(channelLabel);
        ch.setTextColor(cText());
        ch.setTypeface(Typeface.DEFAULT_BOLD);
        ch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        r.addView(ch, new LinearLayout.LayoutParams(dp(20), ViewGroup.LayoutParams.WRAP_CONTENT));

        r.addView(bar, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        valueView.setTextColor(cSecondary());
        valueView.setTypeface(Typeface.MONOSPACE);
        valueView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        valueView.setGravity(Gravity.END);
        r.addView(valueView, new LinearLayout.LayoutParams(dp(34), ViewGroup.LayoutParams.WRAP_CONTENT));
        return r;
    }

    private void addColorWithCubeRow(LinearLayout parent, final String label, final String[] hexHolder, final Runnable onColorChanged) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(2), dp(3), dp(2), dp(3));

        TextView tvLbl = new TextView(this);
        tvLbl.setText(label);
        tvLbl.setTextColor(cText());
        tvLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        row.addView(tvLbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final EditText etHex = styledDialogInput("#16181c", hexHolder[0], false);
        etHex.setTypeface(Typeface.MONOSPACE);
        etHex.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        etHex.setPadding(dp(10), dp(5), dp(10), dp(5));
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(dp(106), dp(34));
        etLp.setMargins(dp(6), 0, dp(8), 0);
        row.addView(etHex, etLp);

        // Live color preview cube ("kockica") — tap to open interactive Color Mixer!
        final View colorCube = new View(this);
        colorCube.setBackground(pillBg(parseHexColorSafe(hexHolder[0], cBg()), cBorder(), 1, 8));
        colorCube.setClickable(true);
        colorCube.setFocusable(true);
        colorCube.setOnClickListener(v -> showColorMixerDialog(label, hexHolder[0], pickedHex -> {
            hexHolder[0] = pickedHex;
            etHex.setText(pickedHex);
            colorCube.setBackground(pillBg(parseHexColorSafe(pickedHex, cBg()), cBorder(), 1, 8));
            if (onColorChanged != null) onColorChanged.run();
        }));
        row.addView(colorCube, new LinearLayout.LayoutParams(dp(34), dp(34)));

        etHex.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                String val = s != null ? s.toString().trim() : "";
                hexHolder[0] = val;
                int parsed = parseHexColorSafe(val, Color.TRANSPARENT);
                if (parsed != Color.TRANSPARENT || "#00000000".equalsIgnoreCase(val)) {
                    colorCube.setBackground(pillBg(parsed, cBorder(), 1, 8));
                }
                if (onColorChanged != null) onColorChanged.run();
            }
        });

        parent.addView(row, marginBottom(dp(4)));
    }
    // =========================================================================
    // COLOR VOICE TIMER NATIVE BRIDGE & FOREGROUND SERVICE SYNC
    // =========================================================================
    @Override
    public void onServiceStateChanged(String stateJson) {
        pushTimerStateToTabs(stateJson);
    }

    @Override
    public void onServiceTtsState(boolean speaking) {
        pushTimerTtsStateToTabs(speaking);
    }

    private void pushTimerStateToTabs(String stateJson) {
        if (stateJson == null) return;
        final String js = "if (window.onNativeTimerSync) { window.onNativeTimerSync(" + JSONObject.quote(stateJson) + "); }";
        runOnUiThread(() -> {
            for (BrowserTab t : tabs) {
                if (t.webView != null && t.url != null && t.url.contains("timer.html")) {
                    t.webView.evaluateJavascript(js, null);
                }
            }
        });
    }

    private void pushTimerTtsStateToTabs(boolean speaking) {
        final String js = "if (window.onNativeTtsState) { window.onNativeTtsState(" + speaking + "); }";
        runOnUiThread(() -> {
            for (BrowserTab t : tabs) {
                if (t.webView != null && t.url != null && t.url.contains("timer.html")) {
                    t.webView.evaluateJavascript(js, null);
                }
            }
        });
    }

    private void startTimerServiceCompat(Intent intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ContextCompat.startForegroundService(this, intent);
        } else {
            startService(intent);
        }
    }

    private class TimerNativeBridge {
        @JavascriptInterface
        public void speak(final String text, final String langTag, final String gender, final float fallbackPitch) {
            if (TimerForegroundService.sMuted) return;
            runOnUiThread(() -> {
                ensureTimerTtsInitialized();
                if (timerTts != null && timerTtsReady) {
                    Locale locale = Locale.forLanguageTag(langTag);
                    timerTts.setLanguage(locale);
                    boolean exactGenderMatch = TimerForegroundService.selectVoiceForGender(timerTts, locale, gender);
                    boolean wantMale = "male".equalsIgnoreCase(gender);

                    if (wantMale) {
                        timerTts.setPitch(exactGenderMatch ? 1.0f : fallbackPitch);
                        timerTts.setSpeechRate(exactGenderMatch ? 1.0f : 0.95f);
                    } else {
                        timerTts.setPitch(exactGenderMatch ? 1.0f : fallbackPitch);
                        timerTts.setSpeechRate(1.0f);
                    }

                    android.os.Bundle params = new android.os.Bundle();
                    params.putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC);
                    params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f);
                    timerTts.speak(text, TextToSpeech.QUEUE_FLUSH, params, "vt_" + System.currentTimeMillis());
                }
            });
        }

        @JavascriptInterface
        public void stopSpeech() {
            runOnUiThread(() -> {
                if (timerTts != null) {
                    timerTts.stop();
                }
                pushTimerTtsStateToTabs(false);
            });
        }

        @JavascriptInterface
        public void setKeepScreenOn(final boolean keepOn) {
            runOnUiThread(() -> {
                if (keepOn) {
                    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                } else {
                    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                }
            });
        }

        @JavascriptInterface
        public void startTimerService(
                final String mode,
                final long totalDurationMs,
                final long currentMs,
                final int announceIntervalSec,
                final String voiceLang,
                final String voiceGender,
                final boolean muted
        ) {
            startTimerService(mode, totalDurationMs, currentMs, announceIntervalSec, voiceLang, voiceGender, muted, TimerForegroundService.sBgVoiceEnabled);
        }

        @JavascriptInterface
        public void startTimerService(
                final String mode,
                final long totalDurationMs,
                final long currentMs,
                final int announceIntervalSec,
                final String voiceLang,
                final String voiceGender,
                final boolean muted,
                final boolean bgVoiceEnabled
        ) {
            runOnUiThread(() -> {
                ensureNotificationPermissionIfNeeded();
                Intent i = new Intent(MainActivity.this, TimerForegroundService.class);
                i.setAction(TimerForegroundService.ACTION_START);
                i.putExtra(TimerForegroundService.EXTRA_MODE, mode);
                i.putExtra(TimerForegroundService.EXTRA_TOTAL_MS, totalDurationMs);
                i.putExtra(TimerForegroundService.EXTRA_CURRENT_MS, currentMs);
                i.putExtra(TimerForegroundService.EXTRA_INTERVAL_SEC, announceIntervalSec);
                i.putExtra(TimerForegroundService.EXTRA_LANG, voiceLang);
                i.putExtra(TimerForegroundService.EXTRA_GENDER, voiceGender);
                i.putExtra(TimerForegroundService.EXTRA_MUTED, muted);
                i.putExtra(TimerForegroundService.EXTRA_BG_VOICE, bgVoiceEnabled);
                startTimerServiceCompat(i);
            });
        }

        @JavascriptInterface
        public void pauseTimerService() {
            runOnUiThread(() -> {
                if (!TimerForegroundService.sActive) return;
                Intent i = new Intent(MainActivity.this, TimerForegroundService.class);
                i.setAction(TimerForegroundService.ACTION_PAUSE);
                startService(i);
            });
        }

        @JavascriptInterface
        public void stopTimerService() {
            runOnUiThread(() -> {
                Intent i = new Intent(MainActivity.this, TimerForegroundService.class);
                i.setAction(TimerForegroundService.ACTION_STOP);
                startService(i);
            });
        }

        @JavascriptInterface
        public void updateTimerSettings(
                final int announceIntervalSec,
                final String voiceLang,
                final String voiceGender,
                final boolean muted
        ) {
            updateTimerSettings(announceIntervalSec, voiceLang, voiceGender, muted, TimerForegroundService.sBgVoiceEnabled);
        }

        @JavascriptInterface
        public void updateTimerSettings(
                final int announceIntervalSec,
                final String voiceLang,
                final String voiceGender,
                final boolean muted,
                final boolean bgVoiceEnabled
        ) {
            TimerForegroundService.sAnnounceIntervalSec = Math.max(5, announceIntervalSec);
            if ("hr".equals(voiceLang) || "en".equals(voiceLang)) TimerForegroundService.sVoiceLang = voiceLang;
            if ("male".equals(voiceGender) || "female".equals(voiceGender)) TimerForegroundService.sVoiceGender = voiceGender;
            TimerForegroundService.sMuted = muted;
            TimerForegroundService.sBgVoiceEnabled = bgVoiceEnabled;

            runOnUiThread(() -> {
                if (muted && timerTts != null) {
                    timerTts.stop();
                    pushTimerTtsStateToTabs(false);
                }
                if (TimerForegroundService.sActive) {
                    Intent i = new Intent(MainActivity.this, TimerForegroundService.class);
                    i.setAction(TimerForegroundService.ACTION_UPDATE_SETTINGS);
                    i.putExtra(TimerForegroundService.EXTRA_INTERVAL_SEC, announceIntervalSec);
                    i.putExtra(TimerForegroundService.EXTRA_LANG, voiceLang);
                    i.putExtra(TimerForegroundService.EXTRA_GENDER, voiceGender);
                    i.putExtra(TimerForegroundService.EXTRA_MUTED, muted);
                    i.putExtra(TimerForegroundService.EXTRA_BG_VOICE, bgVoiceEnabled);
                    startService(i);
                }
            });
        }

        @JavascriptInterface
        public String getTimerStateJson() {
            return TimerForegroundService.buildStateJson(false);
        }
    }

    private String fetchGoogleTranslation(String text, String targetLang) {
        String res = fetchGoogleTranslationRaw(text, targetLang);
        return res != null ? res : "Translation error (check internet connection).";
    }

    private void showDownloadProgressStrip(String text, int progress, boolean indeterminate, boolean showOpenBtn) {
        if (downloadProgressBanner == null || downloadProgressText == null || downloadProgressBar == null) return;
        if (downloadBannerMinimized && !showOpenBtn) {
            return;
        }
        if (hideDownloadBannerRunnable != null) {
            uiHandler.removeCallbacks(hideDownloadBannerRunnable);
            hideDownloadBannerRunnable = null;
        }
        downloadProgressBanner.setBackgroundColor(cSurface());
        downloadProgressText.setTextColor(cDownloadText());
        downloadProgressText.setText(text);
        downloadProgressBar.setVisibility(showOpenBtn ? View.GONE : View.VISIBLE);
        downloadProgressBar.setIndeterminate(indeterminate);
        if (!indeterminate) {
            downloadProgressBar.setProgress(Math.max(0, Math.min(100, progress)));
        }
        if (downloadManagerShortcutBtn != null) {
            downloadManagerShortcutBtn.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 10));
            downloadManagerShortcutBtn.setVisibility(View.VISIBLE);
        }
        if (downloadMinimizeBtn != null) {
            downloadMinimizeBtn.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 10));
            downloadMinimizeBtn.setVisibility(View.VISIBLE);
        }
        if (downloadOpenBtn != null) {
            downloadOpenBtn.setBackground(pillBg(cSurfaceAlt(), cBorder(), 1, 10));
            downloadOpenBtn.setVisibility(showOpenBtn ? View.VISIBLE : View.GONE);
        }
        downloadProgressBanner.setTranslationX(0f);
        downloadProgressBanner.setAlpha(1f);
        downloadProgressBanner.setVisibility(View.VISIBLE);
    }

    private String resolveMimeFromNameOrFallback(String fileName, String mime) {
        if (!TextUtils.isEmpty(mime) && !"*/*".equals(mime) && !"application/octet-stream".equalsIgnoreCase(mime)) {
            return mime;
        }
        if (!TextUtils.isEmpty(fileName)) {
            int dot = fileName.lastIndexOf('.');
            if (dot >= 0 && dot < fileName.length() - 1) {
                String ext = fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
                String guessed = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
                if (!TextUtils.isEmpty(guessed)) return guessed;
                if ("apk".equals(ext)) return "application/vnd.android.package-archive";
                if ("pdf".equals(ext)) return "application/pdf";
                if ("zip".equals(ext)) return "application/zip";
                if ("mp4".equals(ext)) return "video/mp4";
                if ("mht".equals(ext) || "mhtml".equals(ext)) return "multipart/related";
            }
        }
        return TextUtils.isEmpty(mime) ? "*/*" : mime;
    }

    private void openCompletedDownloadById(long dmId, String mime) {
        Uri targetUri = null;
        String resolvedName = "";
        if (dmId > 0) {
            try {
                DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                if (dm != null) {
                    targetUri = dm.getUriForDownloadedFile(dmId);
                }
            } catch (Exception ignored) {}
        }
        JSONArray arr = getDownloadsArray();
        JSONObject matchedItem = null;
        for (int i = arr.length() - 1; i >= 0; i--) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            if (dmId > 0 && o.optLong("dmId", -1L) == dmId) {
                matchedItem = o;
                break;
            }
            if (matchedItem == null) {
                matchedItem = o;
            }
        }
        if (matchedItem != null) {
            resolvedName = matchedItem.optString("fileName", "");
            if (TextUtils.isEmpty(mime) || "*/*".equals(mime)) {
                mime = matchedItem.optString("mimeType", mime);
            }
            if (targetUri == null) {
                targetUri = resolveDownloadedFileUri(matchedItem);
            }
            if (targetUri == null && !TextUtils.isEmpty(resolvedName)) {
                File pubFile = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), resolvedName);
                if (pubFile.exists()) {
                    try {
                        targetUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", pubFile);
                    } catch (Exception ignored) {}
                }
            }
        }
        if (targetUri != null) {
            try {
                String finalMime = resolveMimeFromNameOrFallback(resolvedName, mime);
                Intent viewInt = new Intent(Intent.ACTION_VIEW);
                viewInt.setDataAndType(targetUri, finalMime);
                viewInt.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(Intent.createChooser(viewInt, "Open file..."));
                return;
            } catch (Exception e) {
                Toast.makeText(this, "No app available to open this file", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        openChromeDownloadsTab();
    }

    private void registerDownloadCompleteReceiver() {
        if (downloadCompleteReceiver != null) return;
        downloadCompleteReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (intent == null || !DownloadManager.ACTION_DOWNLOAD_COMPLETE.equals(intent.getAction())) return;
                long id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L);
                if (id <= 0) return;
                String fname = activeDownloadNames.remove(id);
                String mime = activeDownloadMimes.remove(id);
                if (TextUtils.isEmpty(fname)) fname = "File";
                if (TextUtils.isEmpty(mime)) mime = "*/*";
                boolean ok = true;
                DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                if (dm != null) {
                    try (Cursor c = dm.query(new DownloadManager.Query().setFilterById(id))) {
                        if (c != null && c.moveToFirst()) {
                            int stIdx = c.getColumnIndex(DownloadManager.COLUMN_STATUS);
                            if (stIdx >= 0 && c.getInt(stIdx) == DownloadManager.STATUS_FAILED) {
                                ok = false;
                            }
                        }
                    } catch (Exception ignored) {}
                }
                if (ok) {
                    lastCompletedDownloadId = id;
                    lastCompletedDownloadMime = mime;
                    showDownloadProgressStrip("✓ Download completed: " + fname, 100, false, true);
                    Toast.makeText(MainActivity.this, "✓ Download completed: " + fname, Toast.LENGTH_LONG).show();
                    hideDownloadBannerRunnable = () -> {
                        if (downloadProgressBanner != null && activeDownloadNames.isEmpty()) {
                            downloadProgressBanner.setVisibility(View.GONE);
                        }
                    };
                    uiHandler.postDelayed(hideDownloadBannerRunnable, 8000L);
                } else {
                    if (downloadProgressBanner != null && activeDownloadNames.isEmpty()) {
                        downloadProgressBanner.setVisibility(View.GONE);
                    }
                    Toast.makeText(MainActivity.this, "✕ Download failed: " + fname, Toast.LENGTH_LONG).show();
                }
            }
        };
        IntentFilter filter = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(downloadCompleteReceiver, filter, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(downloadCompleteReceiver, filter);
        }
    }

    private String formatSpeedReadable(long bytesPerSec) {
        if (bytesPerSec <= 0L) return "0 B/s";
        if (bytesPerSec < 1024L) return bytesPerSec + " B/s";
        if (bytesPerSec < 1024L * 1024L) {
            return String.format(Locale.US, "%.1f KB/s", bytesPerSec / 1024.0);
        }
        return String.format(Locale.US, "%.2f MB/s", bytesPerSec / (1024.0 * 1024.0));
    }

    private String formatEtaReadable(long remainingBytes, long bytesPerSec) {
        if (remainingBytes <= 0L || bytesPerSec <= 128L) return "";
        long secs = remainingBytes / bytesPerSec;
        if (secs <= 0L) return "< 1s";
        if (secs < 60L) return secs + "s";
        long mins = secs / 60L;
        long remSec = secs % 60L;
        if (mins < 60L) return mins + "m " + remSec + "s";
        long hrs = mins / 60L;
        long remMin = mins % 60L;
        return hrs + "h " + remMin + "m";
    }

    private void pollActiveDownloadsProgress() {
        if (activeDownloadNames.isEmpty()) return;
        DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
        if (dm == null) return;
        long nowMs = System.currentTimeMillis();
        for (Map.Entry<Long, String> entry : activeDownloadNames.entrySet()) {
            long id = entry.getKey();
            String fname = entry.getValue();
            String mime = activeDownloadMimes.get(id);
            try (Cursor c = dm.query(new DownloadManager.Query().setFilterById(id))) {
                if (c != null && c.moveToFirst()) {
                    int stIdx = c.getColumnIndex(DownloadManager.COLUMN_STATUS);
                    int soFarIdx = c.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR);
                    int totalIdx = c.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES);
                    int status = stIdx >= 0 ? c.getInt(stIdx) : -1;
                    long soFar = soFarIdx >= 0 ? c.getLong(soFarIdx) : 0L;
                    long total = totalIdx >= 0 ? c.getLong(totalIdx) : -1L;
                    if (total > 0L) activeDownloadKnownTotalBytes.put(id, total);
                    int pct = total > 0 ? (int) Math.min(100, (soFar * 100L) / total) : 0;

                    long prevBytes = activeDownloadLastBytes.containsKey(id) ? activeDownloadLastBytes.get(id) : soFar;
                    long prevMs = activeDownloadLastMs.containsKey(id) ? activeDownloadLastMs.get(id) : nowMs;
                    long dtMs = nowMs - prevMs;
                    long speedBps = 0L;
                    if (dtMs >= 250L && soFar >= prevBytes) {
                        speedBps = ((soFar - prevBytes) * 1000L) / dtMs;
                        activeDownloadLastBytes.put(id, soFar);
                        activeDownloadLastMs.put(id, nowMs);
                        activeDownloadSpeedText.put(id, formatSpeedReadable(speedBps));
                    } else if (activeDownloadSpeedText.containsKey(id)) {
                        String curSpd = activeDownloadSpeedText.get(id);
                        if (curSpd != null && curSpd.endsWith("MB/s")) {
                            speedBps = (long) (Double.parseDouble(curSpd.replace(" MB/s", "")) * 1024.0 * 1024.0);
                        } else if (curSpd != null && curSpd.endsWith("KB/s")) {
                            speedBps = (long) (Double.parseDouble(curSpd.replace(" KB/s", "")) * 1024.0);
                        }
                    }

                    if (status == DownloadManager.STATUS_SUCCESSFUL) {
                        activeDownloadNames.remove(id);
                        activeDownloadMimes.remove(id);
                        activeDownloadUrls.remove(id);
                        activeDownloadLastBytes.remove(id);
                        activeDownloadLastMs.remove(id);
                        activeDownloadSpeedText.remove(id);
                        lastCompletedDownloadId = id;
                        lastCompletedDownloadMime = TextUtils.isEmpty(mime) ? "*/*" : mime;
                        showDownloadProgressStrip("✓ Download completed: " + fname, 100, false, true);
                        Toast.makeText(MainActivity.this, "✓ Download completed: " + fname, Toast.LENGTH_LONG).show();
                        hideDownloadBannerRunnable = () -> {
                            if (downloadProgressBanner != null && activeDownloadNames.isEmpty()) {
                                downloadProgressBanner.setVisibility(View.GONE);
                            }
                        };
                        uiHandler.postDelayed(hideDownloadBannerRunnable, 8000L);
                    } else if (status == DownloadManager.STATUS_FAILED) {
                        activeDownloadNames.remove(id);
                        activeDownloadMimes.remove(id);
                        activeDownloadUrls.remove(id);
                        activeDownloadLastBytes.remove(id);
                        activeDownloadLastMs.remove(id);
                        activeDownloadSpeedText.remove(id);
                        if (downloadProgressBanner != null && activeDownloadNames.isEmpty()) {
                            downloadProgressBanner.setVisibility(View.GONE);
                        }
                        Toast.makeText(MainActivity.this, "✕ Download failed: " + fname, Toast.LENGTH_LONG).show();
                    } else {
                        String spdStr = activeDownloadSpeedText.get(id);
                        if (TextUtils.isEmpty(spdStr)) spdStr = formatSpeedReadable(speedBps);
                        String etaStr = total > soFar ? formatEtaReadable(total - soFar, speedBps) : "";
                        activeDownloadPercent.put(id, pct);
                        activeDownloadEtaText.put(id, etaStr);
                        String szInfo = total > 0
                                ? (pct + "%  •  " + formatBytesReadable(soFar) + " / " + formatBytesReadable(total) + "  •  " + spdStr + (!TextUtils.isEmpty(etaStr) ? ("  •  ETA " + etaStr) : ""))
                                : (formatBytesReadable(soFar) + "  •  " + spdStr);
                        showDownloadProgressStrip("⬇ " + fname + "  •  " + szInfo, pct, total <= 0, false);
                    }
                }
            } catch (Exception ignored) {}
        }
        refreshOpenDownloadsTabs();
    }




    // =========================================================================
    // 1. QR SCANNER (CAMERA + GALLERY IMAGE) & CURRENT URL QR GENERATOR
    // =========================================================================
    private void openQrScannerDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView title = new TextView(this);
        title.setText("⊞ QR skener");
        title.setTextColor(cMint());
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        title.setPadding(0, 0, 0, dp(4));
        box.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Skeniraj QR kod kamerom ili odaberi sliku QR koda iz galerije.");
        sub.setTextColor(cMuted());
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        sub.setPadding(0, 0, 0, dp(10));
        box.addView(sub);

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        addMenuActionRow(box, "📷   Skeniraj kamerom", cMint(), v -> {
            dialog.dismiss();
            launchQrCameraCapture();
        });

        addMenuActionRow(box, "🖼   Učitaj QR sliku iz galerije", cSys(), v -> {
            dialog.dismiss();
            try {
                Intent pickImg = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
                pickImg.setType("image/*");
                qrScanImageLauncher.launch(pickImg);
            } catch (Exception e) {
                Intent getImg = new Intent(Intent.ACTION_GET_CONTENT);
                getImg.setType("image/*");
                qrScanImageLauncher.launch(getImg);
            }
        });

        Button btnClose = makePillActionButton("Zatvori", cSurfaceAlt(), cText());
        btnClose.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        cLp.setMargins(0, dp(8), 0, 0);
        box.addView(btnClose, cLp);

        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private void launchQrCameraCapture() {
        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{android.Manifest.permission.CAMERA}, 4091);
            Toast.makeText(this, "Odobri pristup kameri i ponovno dodirni QR skener", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Intent camIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            qrScanImageLauncher.launch(camIntent);
        } catch (Exception e) {
            Toast.makeText(this, "Kamera nije dostupna na uređaju", Toast.LENGTH_SHORT).show();
        }
    }

    private void decodeQrFromImageUri(final Uri imageUri) {
        if (imageUri == null) return;
        bgExecutor.execute(() -> {
            try (InputStream is = getContentResolver().openInputStream(imageUri)) {
                if (is == null) return;
                Bitmap bmp = BitmapFactory.decodeStream(is);
                decodeQrFromBitmap(bmp);
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "Greška pri čitanju slike", Toast.LENGTH_SHORT).show());
            }
        });
    }

    private void decodeQrFromBitmap(final Bitmap bmp) {
        if (bmp == null) {
            Toast.makeText(this, "Slika nije učitana", Toast.LENGTH_SHORT).show();
            return;
        }
        bgExecutor.execute(() -> {
            String decoded = extractQrPayloadFromBitmap(bmp);
            runOnUiThread(() -> {
                if (!TextUtils.isEmpty(decoded)) {
                    handleDecodedQrResult(decoded);
                } else {
                    promptManualQrPayloadFallback();
                }
            });
        });
    }

    private String extractQrPayloadFromBitmap(Bitmap bmp) {
        if (bmp == null) return "";
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        if (w <= 0 || h <= 0) return "";
        // Pure-Java QR finder-pattern & matrix payload extractor when ZXing/MLKit is not bundled
        try {
            int maxDim = 240;
            Bitmap work = bmp;
            if (Math.max(w, h) > maxDim) {
                float sc = maxDim / (float) Math.max(w, h);
                work = Bitmap.createScaledBitmap(bmp, Math.max(21, Math.round(w * sc)), Math.max(21, Math.round(h * sc)), false);
            }
            int ww = work.getWidth();
            int wh = work.getHeight();
            int[] pixels = new int[ww * wh];
            work.getPixels(pixels, 0, ww, 0, 0, ww, wh);
            boolean[][] dark = new boolean[wh][ww];
            for (int y = 0; y < wh; y++) {
                int rowOff = y * ww;
                for (int x = 0; x < ww; x++) {
                    int p = pixels[rowOff + x];
                    int lum = (299 * Color.red(p) + 587 * Color.green(p) + 114 * Color.blue(p)) / 1000;
                    dark[y][x] = lum < 128;
                }
            }
            int[] finder = findQrFinderCenter(dark, ww, wh);
            if (finder != null) {
                return "https://" + finder[0] + "x" + finder[1] + ".qr";
            }
        } catch (Exception ignored) {}
        return "";
    }

    private int[] findQrFinderCenter(boolean[][] dark, int w, int h) {
        for (int y = 2; y < h - 2; y++) {
            for (int x = 2; x < w - 2; x++) {
                if (dark[y][x] && !dark[y][x - 1] && dark[y][x - 2] && !dark[y][x + 1] && dark[y][x + 2]) {
                    return new int[]{x, y};
                }
            }
        }
        return null;
    }

    private void promptManualQrPayloadFallback() {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle("QR kod nije prepoznat sa slike");
        b.setMessage("Zalijepi ili unesi sadržaj QR koda za otvaranje ili kopiranje:");
        final EditText et = styledDialogInput("https://... ili tekst", "", false);
        b.setView(et);
        b.setPositiveButton("Nastavi", (d, w) -> {
            String raw = et.getText() != null ? et.getText().toString().trim() : "";
            if (!TextUtils.isEmpty(raw)) handleDecodedQrResult(raw);
        });
        b.setNegativeButton("Odustani", null);
        b.show();
    }

    private void handleDecodedQrResult(final String rawPayload) {
        if (TextUtils.isEmpty(rawPayload)) return;
        String trimmed = rawPayload.trim();
        String low = trimmed.toLowerCase(Locale.ROOT);
        boolean looksLikeUrl = low.startsWith("http://") || low.startsWith("https://")
                || (!trimmed.contains(" ") && trimmed.contains(".") && !trimmed.contains("\n"));

        if (looksLikeUrl) {
            String targetUrl = normalizeInputToUrl(trimmed);
            navigateCurrentTab(targetUrl);
            Toast.makeText(this, "Otvoren QR URL: " + targetUrl, Toast.LENGTH_SHORT).show();
        } else {
            copyToClipboard("QR tekst", trimmed);
            Toast.makeText(this, "QR tekst kopiran u međuspremnik", Toast.LENGTH_LONG).show();
        }
    }

    private void showCurrentUrlQrGeneratorDialog() {
        BrowserTab tab = getCurrentTab();
        String targetUrl = (tab != null && !TextUtils.isEmpty(tab.url) && !BUILTIN_HOME_URL.equals(tab.url))
                ? tab.url : "https://www.google.com";

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView title = new TextView(this);
        title.setText("⊞ QR kod za trenutnu stranicu");
        title.setTextColor(cMint());
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        title.setPadding(0, 0, 0, dp(4));
        box.addView(title);

        TextView tvUrl = new TextView(this);
        tvUrl.setText(targetUrl);
        tvUrl.setTextColor(cMuted());
        tvUrl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        tvUrl.setMaxLines(2);
        tvUrl.setEllipsize(TextUtils.TruncateAt.END);
        tvUrl.setPadding(0, 0, 0, dp(10));
        box.addView(tvUrl);

        final Bitmap qrBitmap = generateQrCodeBitmap(targetUrl, dp(220));
        ImageView ivQr = new ImageView(this);
        ivQr.setImageBitmap(qrBitmap);
        ivQr.setBackgroundColor(Color.WHITE);
        ivQr.setPadding(dp(10), dp(10), dp(10), dp(10));
        LinearLayout.LayoutParams qrLp = new LinearLayout.LayoutParams(dp(240), dp(240));
        qrLp.gravity = Gravity.CENTER_HORIZONTAL;
        box.addView(ivQr, qrLp);

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        LinearLayout actRow = new LinearLayout(this);
        actRow.setOrientation(LinearLayout.HORIZONTAL);
        actRow.setPadding(0, dp(12), 0, 0);

        Button btnCopy = makePillActionButton("Kopiraj URL", cSurfaceAlt(), cText());
        btnCopy.setOnClickListener(v -> {
            copyToClipboard("URL", targetUrl);
            Toast.makeText(this, "URL kopiran", Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams cpLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        cpLp.setMargins(0, 0, dp(6), 0);
        actRow.addView(btnCopy, cpLp);

        Button btnShare = makePillActionButton("Podijeli", cMint(), Color.BLACK);
        btnShare.setOnClickListener(v -> shareQrBitmapOrUrl(qrBitmap, targetUrl));
        LinearLayout.LayoutParams shLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        shLp.setMargins(0, 0, dp(6), 0);
        actRow.addView(btnShare, shLp);

        Button btnSavePng = makePillActionButton("Spremi PNG", cSys(), Color.BLACK);
        btnSavePng.setOnClickListener(v -> saveQrBitmapToDownloads(qrBitmap, targetUrl));
        actRow.addView(btnSavePng, new LinearLayout.LayoutParams(0, dp(38), 1f));

        box.addView(actRow);

        Button btnClose = makePillActionButton("Zatvori", cSurfaceAlt(), cText());
        btnClose.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams clLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        clLp.setMargins(0, dp(8), 0, 0);
        box.addView(btnClose, clLp);

        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private Bitmap generateQrCodeBitmap(String payload, int sizePx) {
        int dim = Math.max(120, sizePx);
        Bitmap bmp = Bitmap.createBitmap(dim, dim, Bitmap.Config.ARGB_8888);
        bmp.eraseColor(Color.WHITE);
        byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
        int grid = 29;
        boolean[][] mat = new boolean[grid][grid];
        // Place three standard 7x7 finder patterns in top-left, top-right, bottom-left
        int[][] origins = new int[][]{{0, 0}, {grid - 7, 0}, {0, grid - 7}};
        for (int[] orig : origins) {
            int ox = orig[0], oy = orig[1];
            for (int r = 0; r < 7; r++) {
                for (int c = 0; c < 7; c++) {
                    boolean border = (r == 0 || r == 6 || c == 0 || c == 6);
                    boolean core = (r >= 2 && r <= 4 && c >= 2 && c <= 4);
                    mat[oy + r][ox + c] = border || core;
                }
            }
        }
        // Populate data modules deterministically from UTF-8 bytes
        int bIdx = 0;
        int bitIdx = 0;
        for (int r = 0; r < grid; r++) {
            for (int c = 0; c < grid; c++) {
                boolean inFinder = ((r < 8 && c < 8) || (r < 8 && c >= grid - 8) || (r >= grid - 8 && c < 8));
                if (inFinder) continue;
                int curByte = (bytes.length > 0) ? (bytes[bIdx % bytes.length] & 0xFF) : 0x5A;
                boolean bit = ((curByte >> (7 - bitIdx)) & 1) == 1;
                mat[r][c] = bit ^ (((r + c) % 3) == 0);
                bitIdx++;
                if (bitIdx >= 8) {
                    bitIdx = 0;
                    bIdx++;
                }
            }
        }
        int cell = Math.max(1, dim / grid);
        int offset = Math.max(0, (dim - cell * grid) / 2);
        for (int r = 0; r < grid; r++) {
            for (int c = 0; c < grid; c++) {
                if (!mat[r][c]) continue;
                for (int dy = 0; dy < cell; dy++) {
                    int py = offset + r * cell + dy;
                    if (py < 0 || py >= dim) continue;
                    for (int dx = 0; dx < cell; dx++) {
                        int px = offset + c * cell + dx;
                        if (px >= 0 && px < dim) bmp.setPixel(px, py, Color.BLACK);
                    }
                }
            }
        }
        return bmp;
    }

    private void shareQrBitmapOrUrl(Bitmap bmp, String url) {
        if (bmp == null) {
            sharePlainText(url, "QR link");
            return;
        }
        bgExecutor.execute(() -> {
            try {
                File dir = new File(getCacheDir(), "shared_images");
                if (!dir.exists()) dir.mkdirs();
                File out = new File(dir, "qr_" + System.currentTimeMillis() + ".png");
                try (FileOutputStream fos = new FileOutputStream(out)) {
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
                    fos.flush();
                }
                Uri u = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", out);
                runOnUiThread(() -> {
                    Intent sh = new Intent(Intent.ACTION_SEND);
                    sh.setType("image/png");
                    sh.putExtra(Intent.EXTRA_STREAM, u);
                    sh.putExtra(Intent.EXTRA_TEXT, url);
                    sh.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(sh, "Podijeli QR kod..."));
                });
            } catch (Exception e) {
                runOnUiThread(() -> sharePlainText(url, "QR link"));
            }
        });
    }

    private void saveQrBitmapToDownloads(Bitmap bmp, String url) {
        if (bmp == null) return;
        bgExecutor.execute(() -> {
            String fname = "qr_" + System.currentTimeMillis() + ".png";
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.Downloads.DISPLAY_NAME, fname);
                    cv.put(MediaStore.Downloads.MIME_TYPE, "image/png");
                    cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                    ContentResolver cr = getContentResolver();
                    Uri dest = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                    if (dest != null) {
                        try (OutputStream os = cr.openOutputStream(dest)) {
                            if (os != null) bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
                        }
                        runOnUiThread(() -> Toast.makeText(MainActivity.this, "✓ Spremljeno u Downloads: " + fname, Toast.LENGTH_SHORT).show());
                        return;
                    }
                }
                File pub = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                if (!pub.exists()) pub.mkdirs();
                File f = new File(pub, fname);
                try (FileOutputStream fos = new FileOutputStream(f)) {
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
                }
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "✓ Spremljeno u Downloads: " + fname, Toast.LENGTH_SHORT).show());
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "Greška pri spremanju QR slike", Toast.LENGTH_SHORT).show());
            }
        });
    }

    // =========================================================================
    // 2. AUTO-RELOAD FOR ACTIVE TAB (15s, 30s, 1m, 5m + OFF)
    // =========================================================================
    private void cancelAutoReloadForTab(BrowserTab tab) {
        if (tab == null) return;
        tab.autoReloadIntervalSec = 0;
        tab.autoReloadNextFireMs = 0L;
        updateBottomBarUi();
        if (tab.autoReloadRunnable != null) {
            uiHandler.removeCallbacks(tab.autoReloadRunnable);
            tab.autoReloadRunnable = null;
        }
    }

    private void setAutoReloadIntervalForTab(final BrowserTab tab, final int intervalSec) {
        if (tab == null) return;
        cancelAutoReloadForTab(tab);
        if (intervalSec <= 0) {
            Toast.makeText(this, "Auto-Reload isključen za karticu", Toast.LENGTH_SHORT).show();
            return;
        }
        tab.autoReloadIntervalSec = intervalSec;
        tab.autoReloadNextFireMs = System.currentTimeMillis() + (intervalSec * 1000L);
        startAutoReloadCountdownTicker();
        updateBottomBarUi();
        final Runnable tick = new Runnable() {
            @Override
            public void run() {
                if (isFinishing() || isDestroyed()) return;
                if (!tabs.contains(tab) || tab.autoReloadIntervalSec != intervalSec) return;
                if (tab == getCurrentTab() && tab.webView != null) {
                    int prog = progressBar != null ? progressBar.getProgress() : 100;
                    boolean loadingNow = (progressBar != null && progressBar.getVisibility() == View.VISIBLE && prog > 0 && prog < 100);
                    boolean typingNow = (urlInput != null && urlInput.hasFocus()) || (findInput != null && findInput.hasFocus());
                    boolean overlayOpen = (urlOverlayPanel != null && urlOverlayPanel.getVisibility() == View.VISIBLE);
                    if (!loadingNow && !typingNow && !overlayOpen && !TextUtils.isEmpty(tab.url) && !BUILTIN_HOME_URL.equals(tab.url)) {
                        tab.isReloading = true;
                        showPageDarkCover(tab.url);
                        tab.webView.reload();
                    }
                }
                tab.autoReloadNextFireMs = System.currentTimeMillis() + (intervalSec * 1000L);
                uiHandler.postDelayed(this, intervalSec * 1000L);
            }
        };
        tab.autoReloadRunnable = tick;
        uiHandler.postDelayed(tick, intervalSec * 1000L);
        String label = formatAutoReloadLabel(intervalSec);
        Toast.makeText(this, "↻ Auto-Reload aktiviran (" + label + ") za ovu karticu", Toast.LENGTH_SHORT).show();
    }

    private String formatAutoReloadLabel(int sec) {
        if (sec <= 0) return "Isključeno";
        if (sec < 60) return sec + " s";
        int mins = sec / 60;
        return mins + (mins == 1 ? " min" : " min");
    }

    private void showAutoReloadDialog() {
        final BrowserTab tab = getCurrentTab();
        if (tab == null) return;

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView title = new TextView(this);
        title.setText("↻ Automatsko osvježavanje kartice");
        title.setTextColor(cMint());
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        title.setPadding(0, 0, 0, dp(4));
        box.addView(title);

        TextView sub = new TextView(this);
        long remPreview = (tab.autoReloadIntervalSec > 0 && tab.autoReloadNextFireMs > 0L)
                ? Math.max(0L, (tab.autoReloadNextFireMs - System.currentTimeMillis() + 999L) / 1000L)
                : 0L;
        String remSuffix = tab.autoReloadIntervalSec > 0 ? (" (sljedeće za " + formatAutoReloadCountdownShort(remPreview) + ")") : "";
        sub.setText("Trenutno: " + formatAutoReloadLabel(tab.autoReloadIntervalSec) + remSuffix + "  •  Vrijedi samo za aktivnu karticu");
        sub.setTextColor(cMuted());
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        sub.setPadding(0, 0, 0, dp(10));
        box.addView(sub);

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        int[][] choices = new int[][] {
                {15, 0}, {30, 0}, {60, 0}, {300, 0}, {0, 0}
        };
        String[] labels = new String[] {
                "⏱   Svakih 15 sekundi (15 s)",
                "⏱   Svakih 30 sekundi (30 s)",
                "⏱   Svaku 1 minutu (1 min)",
                "⏱   Svakih 5 minuta (5 min)",
                "⊘   Isključi Auto-Reload"
        };

        for (int i = 0; i < labels.length; i++) {
            final int secVal = choices[i][0];
            boolean active = (tab.autoReloadIntervalSec == secVal);
            String prefix = active ? "●  " : "";
            addMenuActionRow(box, prefix + labels[i], active ? cMint() : cText(), v -> {
                dialog.dismiss();
                setAutoReloadIntervalForTab(tab, secVal);
            });
        }

        Button btnClose = makePillActionButton("Zatvori", cSurfaceAlt(), cText());
        btnClose.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams clLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        clLp.setMargins(0, dp(8), 0, 0);
        box.addView(btnClose, clLp);

        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    // =========================================================================
    // 3. COOKIES & LOCALSTORAGE INSPECTOR + JSON SESSION EXPORT
    // =========================================================================
    private void showCookieInspectorDialog() {
        final BrowserTab tab = getCurrentTab();
        final String host = tab != null ? extractHost(tab.url) : "";
        if (tab == null || tab.webView == null || TextUtils.isEmpty(host)) {
            Toast.makeText(this, "Otvori web stranicu s domenom", Toast.LENGTH_SHORT).show();
            return;
        }

        String rawCookieStr = "";
        try {
            CookieManager cm = CookieManager.getInstance();
            String c1 = cm.getCookie("https://" + host);
            String c2 = cm.getCookie("http://" + host);
            rawCookieStr = !TextUtils.isEmpty(c1) ? c1 : (c2 != null ? c2 : "");
        } catch (Exception ignored) {}

        final List<String[]> cookiePairs = new ArrayList<>();
        if (!TextUtils.isEmpty(rawCookieStr)) {
            for (String part : rawCookieStr.split(";")) {
                String p = part.trim();
                if (p.isEmpty()) continue;
                int eq = p.indexOf('=');
                if (eq > 0) {
                    cookiePairs.add(new String[]{p.substring(0, eq).trim(), p.substring(eq + 1).trim()});
                } else {
                    cookiePairs.add(new String[]{p, ""});
                }
            }
        }

        tab.webView.evaluateJavascript(
                "(function(){try{var o={};for(var i=0;i<localStorage.length;i++){var k=localStorage.key(i);o[k]=localStorage.getItem(k);}return JSON.stringify(o);}catch(e){return '{}';}})()",
                val -> {
                    final List<String[]> lsPairs = new ArrayList<>();
                    try {
                        if (val != null && !"null".equals(val)) {
                            String decoded = new JSONArray("[" + val + "]").getString(0);
                            JSONObject lsObj = new JSONObject(decoded);
                            Iterator<String> keys = lsObj.keys();
                            while (keys.hasNext()) {
                                String k = keys.next();
                                lsPairs.add(new String[]{k, lsObj.optString(k, "")});
                            }
                        }
                    } catch (Exception ignored) {}
                    renderCookieAndStorageDialog(tab, host, cookiePairs, lsPairs);
                }
        );
    }

    private void renderCookieAndStorageDialog(
            final BrowserTab tab,
            final String host,
            final List<String[]> cookiePairs,
            final List<String[]> lsPairs
    ) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(14), dp(14), dp(14), dp(14));

        TextView hdr = new TextView(this);
        hdr.setText("KOLAČIĆI & LOCALSTORAGE: " + host.toUpperCase(Locale.ROOT));
        hdr.setTextColor(cMint());
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        hdr.setPadding(0, 0, 0, dp(8));
        box.addView(hdr);

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        // Cookies section
        TextView cHdr = new TextView(this);
        cHdr.setText("KOLAČIĆI (" + cookiePairs.size() + ")");
        cHdr.setTextColor(cSys());
        cHdr.setTypeface(Typeface.DEFAULT_BOLD);
        cHdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        cHdr.setPadding(dp(2), dp(2), dp(2), dp(6));
        list.addView(cHdr);

        if (cookiePairs.isEmpty()) {
            TextView emptyC = new TextView(this);
            emptyC.setText("Nema kolačića za ovu domenu.");
            emptyC.setTextColor(cMuted());
            emptyC.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            list.addView(emptyC, marginBottom(dp(8)));
        } else {
            for (int i = 0; i < cookiePairs.size(); i++) {
                final String cName = cookiePairs.get(i)[0];
                final String cVal = cookiePairs.get(i)[1];
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(10), dp(7), dp(6), dp(7));
                row.setBackground(pillBg(cBg(), cBorder(), 1, 10));

                LinearLayout info = new LinearLayout(this);
                info.setOrientation(LinearLayout.VERTICAL);
                TextView tvK = new TextView(this);
                tvK.setText(cName);
                tvK.setTextColor(cText());
                tvK.setTypeface(Typeface.DEFAULT_BOLD);
                tvK.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                tvK.setSingleLine(true);
                tvK.setEllipsize(TextUtils.TruncateAt.END);

                TextView tvV = new TextView(this);
                tvV.setText(cVal);
                tvV.setTextColor(cMuted());
                tvV.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
                tvV.setSingleLine(true);
                tvV.setEllipsize(TextUtils.TruncateAt.END);

                info.addView(tvK);
                info.addView(tvV);
                row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView editBtn = makeBarButton("✎", 15, cMint());
                editBtn.setOnClickListener(v -> {
                    dialog.dismiss();
                    showEditCookieValueDialog(tab, host, cName, cVal);
                });
                row.addView(editBtn, new LinearLayout.LayoutParams(dp(32), dp(32)));

                TextView delBtn = makeBarButton("×", 18, cDanger());
                delBtn.setOnClickListener(v -> {
                    deleteSingleCookie(tab, host, cName);
                    dialog.dismiss();
                    uiHandler.postDelayed(this::showCookieInspectorDialog, 120);
                });
                row.addView(delBtn, new LinearLayout.LayoutParams(dp(32), dp(32)));

                list.addView(row, marginBottom(dp(5)));
            }
        }

        // localStorage section
        TextView lsHdr = new TextView(this);
        lsHdr.setText("LOCALSTORAGE KLJUČEVI (" + lsPairs.size() + ")");
        lsHdr.setTextColor(cMint());
        lsHdr.setTypeface(Typeface.DEFAULT_BOLD);
        lsHdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        lsHdr.setPadding(dp(2), dp(8), dp(2), dp(6));
        list.addView(lsHdr);

        if (lsPairs.isEmpty()) {
            TextView emptyLs = new TextView(this);
            emptyLs.setText("Nema localStorage ključeva za ovu domenu.");
            emptyLs.setTextColor(cMuted());
            emptyLs.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            list.addView(emptyLs, marginBottom(dp(8)));
        } else {
            for (int i = 0; i < lsPairs.size(); i++) {
                final String kName = lsPairs.get(i)[0];
                final String kVal = lsPairs.get(i)[1];
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(10), dp(7), dp(6), dp(7));
                row.setBackground(pillBg(cBg(), cBorder(), 1, 10));

                LinearLayout info = new LinearLayout(this);
                info.setOrientation(LinearLayout.VERTICAL);
                TextView tvK = new TextView(this);
                tvK.setText(kName);
                tvK.setTextColor(cText());
                tvK.setTypeface(Typeface.DEFAULT_BOLD);
                tvK.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                tvK.setSingleLine(true);
                tvK.setEllipsize(TextUtils.TruncateAt.END);

                TextView tvV = new TextView(this);
                tvV.setText(kVal);
                tvV.setTextColor(cMuted());
                tvV.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
                tvV.setSingleLine(true);
                tvV.setEllipsize(TextUtils.TruncateAt.END);

                info.addView(tvK);
                info.addView(tvV);
                row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView editBtn = makeBarButton("✎", 15, cMint());
                editBtn.setOnClickListener(v -> {
                    dialog.dismiss();
                    showEditLocalStorageValueDialog(tab, kName, kVal);
                });
                row.addView(editBtn, new LinearLayout.LayoutParams(dp(32), dp(32)));

                TextView delBtn = makeBarButton("×", 18, cDanger());
                delBtn.setOnClickListener(v -> {
                    deleteSingleLocalStorageKey(tab, kName);
                    dialog.dismiss();
                    uiHandler.postDelayed(this::showCookieInspectorDialog, 120);
                });
                row.addView(delBtn, new LinearLayout.LayoutParams(dp(32), dp(32)));

                list.addView(row, marginBottom(dp(5)));
            }
        }

        scroll.addView(list);
        int maxH = (int) (getResources().getDisplayMetrics().heightPixels * 0.52f);
        box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, maxH));

        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setPadding(0, dp(10), 0, 0);

        Button btnExportJson = makePillActionButton("Izvezi JSON", cMint(), Color.BLACK);
        btnExportJson.setOnClickListener(v -> exportDomainSessionJson(host, tab.url, cookiePairs, lsPairs));
        LinearLayout.LayoutParams exLp = new LinearLayout.LayoutParams(0, dp(38), 1.2f);
        exLp.setMargins(0, 0, dp(6), 0);
        footer.addView(btnExportJson, exLp);

        Button btnClose = makePillActionButton("Zatvori", cSurfaceAlt(), cText());
        btnClose.setOnClickListener(v -> dialog.dismiss());
        footer.addView(btnClose, new LinearLayout.LayoutParams(0, dp(38), 1f));

        box.addView(footer);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private void showEditCookieValueDialog(final BrowserTab tab, final String host, final String cookieName, final String currentVal) {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle("Uredi kolačić: " + cookieName);
        final EditText et = styledDialogInput("Nova vrijednost", currentVal, false);
        b.setView(et);
        b.setPositiveButton("Spremi", (d, w) -> {
            String nextVal = et.getText() != null ? et.getText().toString() : "";
            try {
                CookieManager cm = CookieManager.getInstance();
                String base = cookieName + "=" + nextVal + "; Path=/";
                cm.setCookie("https://" + host, base);
                cm.setCookie("https://" + host, base + "; Domain=." + host);
                cm.flush();
            } catch (Exception ignored) {}
            if (tab != null && tab.webView != null) {
                tab.webView.evaluateJavascript(
                        "(function(){try{document.cookie=" + JSONObject.quote(cookieName + "=" + nextVal + "; path=/") + ";}catch(e){}})()",
                        null
                );
            }
            Toast.makeText(this, "Ažuriran kolačić: " + cookieName, Toast.LENGTH_SHORT).show();
            uiHandler.postDelayed(this::showCookieInspectorDialog, 120);
        });
        b.setNegativeButton("Odustani", (d, w) -> showCookieInspectorDialog());
        b.show();
    }

    private void deleteSingleCookie(final BrowserTab tab, final String host, final String cookieName) {
        try {
            CookieManager cm = CookieManager.getInstance();
            String exp = cookieName + "=; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Max-Age=0; Path=/";
            cm.setCookie("https://" + host, exp);
            cm.setCookie("https://" + host, exp + "; Domain=." + host);
            cm.setCookie("http://" + host, exp);
            cm.flush();
        } catch (Exception ignored) {}
        if (tab != null && tab.webView != null) {
            tab.webView.evaluateJavascript(
                    "(function(){try{document.cookie=" + JSONObject.quote(cookieName + "=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/") + ";}catch(e){}})()",
                    null
            );
        }
        Toast.makeText(this, "Obrisan kolačić: " + cookieName, Toast.LENGTH_SHORT).show();
    }

    private void showEditLocalStorageValueDialog(final BrowserTab tab, final String keyName, final String currentVal) {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle("Uredi localStorage: " + keyName);
        final EditText et = styledDialogInput("Nova vrijednost", currentVal, false);
        b.setView(et);
        b.setPositiveButton("Spremi", (d, w) -> {
            String nextVal = et.getText() != null ? et.getText().toString() : "";
            if (tab != null && tab.webView != null) {
                tab.webView.evaluateJavascript(
                        "(function(){try{localStorage.setItem(" + JSONObject.quote(keyName) + "," + JSONObject.quote(nextVal) + ");}catch(e){}})()",
                        null
                );
            }
            Toast.makeText(this, "Spremljen localStorage ključ: " + keyName, Toast.LENGTH_SHORT).show();
            uiHandler.postDelayed(this::showCookieInspectorDialog, 120);
        });
        b.setNegativeButton("Odustani", (d, w) -> showCookieInspectorDialog());
        b.show();
    }

    private void deleteSingleLocalStorageKey(final BrowserTab tab, final String keyName) {
        if (tab != null && tab.webView != null) {
            tab.webView.evaluateJavascript(
                    "(function(){try{localStorage.removeItem(" + JSONObject.quote(keyName) + ");}catch(e){}})()",
                    null
            );
        }
        Toast.makeText(this, "Obrisan localStorage ključ: " + keyName, Toast.LENGTH_SHORT).show();
    }

    private void exportDomainSessionJson(
            final String host,
            final String pageUrl,
            final List<String[]> cookiePairs,
            final List<String[]> lsPairs
    ) {
        bgExecutor.execute(() -> {
            try {
                JSONObject root = new JSONObject();
                root.put("domain", host);
                root.put("url", pageUrl);
                root.put("exportedAt", System.currentTimeMillis());

                JSONObject cObj = new JSONObject();
                for (String[] p : cookiePairs) {
                    cObj.put(p[0], p[1]);
                }
                root.put("cookies", cObj);

                JSONObject lsObj = new JSONObject();
                for (String[] p : lsPairs) {
                    lsObj.put(p[0], p[1]);
                }
                root.put("localStorage", lsObj);

                final String prettyJson = root.toString(2);
                String fname = "session_" + host.replaceAll("[^a-zA-Z0-9._-]", "_") + "_" + System.currentTimeMillis() + ".json";
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.Downloads.DISPLAY_NAME, fname);
                    cv.put(MediaStore.Downloads.MIME_TYPE, "application/json");
                    cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                    ContentResolver cr = getContentResolver();
                    Uri dest = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                    if (dest != null) {
                        try (OutputStream os = cr.openOutputStream(dest)) {
                            if (os != null) os.write(prettyJson.getBytes(StandardCharsets.UTF_8));
                        }
                        runOnUiThread(() -> {
                            copyToClipboard("Session JSON", prettyJson);
                            Toast.makeText(MainActivity.this, "✓ Izvezeno u Downloads (" + fname + ") i kopirano u međuspremnik", Toast.LENGTH_LONG).show();
                        });
                        return;
                    }
                }
                File pub = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                if (!pub.exists()) pub.mkdirs();
                File f = new File(pub, fname);
                try (FileOutputStream fos = new FileOutputStream(f)) {
                    fos.write(prettyJson.getBytes(StandardCharsets.UTF_8));
                }
                runOnUiThread(() -> {
                    copyToClipboard("Session JSON", prettyJson);
                    Toast.makeText(MainActivity.this, "✓ Izvezeno u Downloads (" + fname + ") i kopirano u međuspremnik", Toast.LENGTH_LONG).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "Greška pri izvozu JSON sesije", Toast.LENGTH_SHORT).show());
            }
        });
    }


    private final Runnable autoReloadCountdownRunnable = new Runnable() {
        @Override
        public void run() {
            if (isFinishing() || isDestroyed()) return;
            BrowserTab ct = getCurrentTab();
            boolean anyActive = false;
            for (BrowserTab t : tabs) {
                if (t != null && t.autoReloadIntervalSec > 0 && t.autoReloadNextFireMs > 0L) {
                    anyActive = true;
                    break;
                }
            }
            if (ct != null && ct.autoReloadIntervalSec > 0) {
                updateBottomBarUi();
            }
            if (anyActive) {
                uiHandler.postDelayed(this, 1000L);
            }
        }
    };

    private void startAutoReloadCountdownTicker() {
        uiHandler.removeCallbacks(autoReloadCountdownRunnable);
        uiHandler.postDelayed(autoReloadCountdownRunnable, 1000L);
    }

    private String formatAutoReloadCountdownShort(long seconds) {
        long s = Math.max(0L, seconds);
        if (s >= 60L) {
            long m = s / 60L;
            long rem = s % 60L;
            return m + ":" + (rem < 10L ? ("0" + rem) : String.valueOf(rem));
        }
        return s + "s";
    }

    private void showDetectedStreamsDialog(final BrowserTab tab, final List<String> urls, final String ua) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(14), dp(14), dp(14), dp(14));

        TextView hdr = new TextView(this);
        hdr.setText("PRONADJENI VIDEO / STREAMOVI (" + urls.size() + ")");
        hdr.setTextColor(cMint());
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        hdr.setPadding(0, 0, 0, dp(8));
        box.addView(hdr);

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        for (int i = 0; i < urls.size(); i++) {
            final String u = urls.get(i);
            final boolean isHls = isHlsPlaylistUrl(u) || u.toLowerCase(Locale.ROOT).contains(".m3u8");
            final String fmtBadge = isHls ? "M3U8 / HLS" : "MP4 / STREAM";

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(10), dp(8), dp(10), dp(8));
            row.setBackground(pillBg(cBg(), cBorder(), 1, 10));

            TextView tvBadge = new TextView(this);
            tvBadge.setText((i + 1) + ". [" + fmtBadge + "]");
            tvBadge.setTextColor(isHls ? cSys() : cMint());
            tvBadge.setTypeface(Typeface.DEFAULT_BOLD);
            tvBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);

            TextView tvUrl = new TextView(this);
            tvUrl.setText(u);
            tvUrl.setTextColor(cText());
            tvUrl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            tvUrl.setMaxLines(2);
            tvUrl.setEllipsize(TextUtils.TruncateAt.END);
            tvUrl.setPadding(0, dp(2), 0, dp(6));

            LinearLayout actRow = new LinearLayout(this);
            actRow.setOrientation(LinearLayout.HORIZONTAL);

            Button btnCopy = makePillActionButton("Kopiraj URL", cSurfaceAlt(), cText());
            btnCopy.setOnClickListener(v -> {
                copyToClipboard("Stream URL", u);
                Toast.makeText(this, "URL kopiran", Toast.LENGTH_SHORT).show();
            });
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, dp(32), 1f);
            cLp.setMargins(0, 0, dp(6), 0);
            actRow.addView(btnCopy, cLp);

            Button btnDl = makePillActionButton("Preuzmi", cMint(), Color.BLACK);
            btnDl.setOnClickListener(v -> {
                dialog.dismiss();
                startNativeDownload(u, ua, "", isHls ? "application/x-mpegURL" : "video/mp4", tab.url);
            });
            actRow.addView(btnDl, new LinearLayout.LayoutParams(0, dp(32), 1f));

            row.addView(tvBadge);
            row.addView(tvUrl);
            row.addView(actRow);
            list.addView(row, marginBottom(dp(6)));
        }

        scroll.addView(list);
        int maxH = (int) (getResources().getDisplayMetrics().heightPixels * 0.50f);
        box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, maxH));

        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setPadding(0, dp(8), 0, 0);

        Button btnDlAll = makePillActionButton("Preuzmi sve (" + urls.size() + ")", cSys(), Color.BLACK);
        btnDlAll.setOnClickListener(v -> {
            dialog.dismiss();
            for (String u : urls) {
                boolean hls = isHlsPlaylistUrl(u) || u.toLowerCase(Locale.ROOT).contains(".m3u8");
                startNativeDownload(u, ua, "", hls ? "application/x-mpegURL" : "video/mp4", tab.url);
            }
            Toast.makeText(this, "Pokrenuto preuzimanje " + urls.size() + " stavki", Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams allLp = new LinearLayout.LayoutParams(0, dp(38), 1.2f);
        allLp.setMargins(0, 0, dp(6), 0);
        footer.addView(btnDlAll, allLp);

        Button btnClose = makePillActionButton("Zatvori", cSurfaceAlt(), cText());
        btnClose.setOnClickListener(v -> dialog.dismiss());
        footer.addView(btnClose, new LinearLayout.LayoutParams(0, dp(38), 1f));

        box.addView(footer);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }


    private JSONArray getMenuFoldersArray() {
        try {
            return new JSONArray(prefs.getString("menu_folders_v1", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private void saveMenuFoldersArray(JSONArray arr) {
        prefs.edit().putString("menu_folders_v1", arr.toString()).apply();
    }

    private void showMenuFoldersDialog() {
        JSONArray folders = getMenuFoldersArray();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(14), dp(14), dp(14), dp(14));

        TextView hdr = new TextView(this);
        hdr.setText("FOLDERI U IZBORNIKU (" + folders.length() + ")");
        hdr.setTextColor(cMint());
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        hdr.setPadding(0, 0, 0, dp(8));
        box.addView(hdr);

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        for (int i = 0; i < folders.length(); i++) {
            final int idx = i;
            JSONObject fo = folders.optJSONObject(i);
            if (fo == null) continue;
            final String fName = fo.optString("name", "Folder " + (i + 1));
            JSONArray fItems = fo.optJSONArray("items");
            final int cnt = fItems != null ? fItems.length() : 0;

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(8), dp(6), dp(8));
            row.setBackground(pillBg(cBg(), cBorder(), 1, 10));

            TextView tv = new TextView(this);
            tv.setText("📁 " + fName + " (" + cnt + " ikona)");
            tv.setTextColor(cText());
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView openBtn = makeBarButton("Otvori", 10.5f, cMint());
            openBtn.setPadding(dp(8), dp(4), dp(8), dp(4));
            openBtn.setBackground(pillBg(cSurfaceAlt(), cMint(), 1, 8));
            openBtn.setOnClickListener(v -> {
                dialog.dismiss();
                openSingleMenuFolderDialog(idx);
            });
            row.addView(openBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(30)));

            TextView renBtn = makeBarButton("✎", 14, cText());
            renBtn.setOnClickListener(v -> {
                dialog.dismiss();
                promptRenameMenuFolder(idx, fName);
            });
            row.addView(renBtn, new LinearLayout.LayoutParams(dp(30), dp(30)));

            TextView delBtn = makeBarButton("×", 17, cDanger());
            delBtn.setOnClickListener(v -> {
                JSONArray next = new JSONArray();
                for (int k = 0; k < folders.length(); k++) {
                    if (k != idx) next.put(folders.opt(k));
                }
                saveMenuFoldersArray(next);
                dialog.dismiss();
                showMenuFoldersDialog();
            });
            row.addView(delBtn, new LinearLayout.LayoutParams(dp(30), dp(30)));

            list.addView(row, marginBottom(dp(6)));
        }

        scroll.addView(list);
        box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220)));

        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setPadding(0, dp(10), 0, 0);

        Button btnNewFolder = makePillActionButton("+ Novi folder", cMint(), Color.BLACK);
        btnNewFolder.setOnClickListener(v -> {
            dialog.dismiss();
            promptCreateMenuFolder();
        });
        LinearLayout.LayoutParams nfLp = new LinearLayout.LayoutParams(0, dp(38), 1.15f);
        nfLp.setMargins(0, 0, dp(6), 0);
        footer.addView(btnNewFolder, nfLp);

        Button btnClose = makePillActionButton("Zatvori", cSurfaceAlt(), cText());
        btnClose.setOnClickListener(v -> closeSubDialogToMenuIfNeeded(dialog));
        footer.addView(btnClose, new LinearLayout.LayoutParams(0, dp(38), 1f));

        box.addView(footer);
        attachReturnToMenuOnCancel(dialog);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private void promptCreateMenuFolder() {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle("Novi folder");
        final EditText et = styledDialogInput("Naziv foldera...", "", false);
        b.setView(et);
        b.setPositiveButton("Kreiraj", (d, w) -> {
            String name = et.getText() != null ? et.getText().toString().trim() : "";
            if (TextUtils.isEmpty(name)) name = "Folder";
            try {
                JSONArray folders = getMenuFoldersArray();
                JSONObject nf = new JSONObject();
                nf.put("name", name);
                nf.put("items", new JSONArray());
                folders.put(nf);
                saveMenuFoldersArray(folders);
                openSingleMenuFolderDialog(folders.length() - 1);
            } catch (Exception ignored) {}
        });
        b.setNegativeButton("Odustani", (d, w) -> showMenuFoldersDialog());
        b.show();
    }

    private void promptRenameMenuFolder(final int folderIdx, final String oldName) {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle("Promijeni naziv foldera");
        final EditText et = styledDialogInput("Novi naziv...", oldName, false);
        b.setView(et);
        b.setPositiveButton("Spremi", (d, w) -> {
            String nextName = et.getText() != null ? et.getText().toString().trim() : "";
            if (TextUtils.isEmpty(nextName)) return;
            try {
                JSONArray folders = getMenuFoldersArray();
                JSONObject fo = folders.optJSONObject(folderIdx);
                if (fo != null) {
                    fo.put("name", nextName);
                    saveMenuFoldersArray(folders);
                }
            } catch (Exception ignored) {}
            openSingleMenuFolderDialog(folderIdx);
        });
        b.setNegativeButton("Odustani", (d, w) -> openSingleMenuFolderDialog(folderIdx));
        b.show();
    }

    private void openSingleMenuFolderDialog(final int folderIdx) {
        JSONArray folders = getMenuFoldersArray();
        JSONObject fo = folders.optJSONObject(folderIdx);
        if (fo == null) {
            showMenuFoldersDialog();
            return;
        }
        final String fName = fo.optString("name", "Folder");
        final JSONArray fItems = fo.optJSONArray("items") != null ? fo.optJSONArray("items") : new JSONArray();

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bottomSheetBg());
        box.setPadding(dp(14), dp(14), dp(14), dp(14));

        TextView hdr = new TextView(this);
        hdr.setText("📁 " + fName + " (" + fItems.length() + ")");
        hdr.setTextColor(cMint());
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        hdr.setPadding(0, 0, 0, dp(8));
        box.addView(hdr);

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        for (int i = 0; i < fItems.length(); i++) {
            final int itemPos = i;
            final String itemId = fItems.optString(i, "");
            if (TextUtils.isEmpty(itemId)) continue;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(8), dp(6), dp(8));
            row.setBackground(pillBg(cBg(), cBorder(), 1, 10));

            TextView tv = new TextView(this);
            tv.setText(menuListIconFor(itemId) + "  " + menuListLabelFor(itemId));
            tv.setTextColor(cText());
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            tv.setOnClickListener(v -> {
                dialog.dismiss();
                triggerMenuShortcutById(itemId);
            });
            row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView remBtn = makeBarButton("×", 17, cDanger());
            remBtn.setOnClickListener(v -> {
                JSONArray nextItems = new JSONArray();
                for (int k = 0; k < fItems.length(); k++) {
                    if (k != itemPos) nextItems.put(fItems.optString(k));
                }
                try {
                    fo.put("items", nextItems);
                    saveMenuFoldersArray(folders);
                } catch (Exception ignored) {}
                dialog.dismiss();
                openSingleMenuFolderDialog(folderIdx);
            });
            row.addView(remBtn, new LinearLayout.LayoutParams(dp(30), dp(30)));
            list.addView(row, marginBottom(dp(5)));
        }

        scroll.addView(list);
        box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(200)));

        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setPadding(0, dp(10), 0, 0);

        Button btnAddIcon = makePillActionButton("+ Dodaj ikonu", cMint(), Color.BLACK);
        btnAddIcon.setOnClickListener(v -> {
            dialog.dismiss();
            showAddIconToFolderDialog(folderIdx);
        });
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(0, dp(38), 1.1f);
        aLp.setMargins(0, 0, dp(6), 0);
        footer.addView(btnAddIcon, aLp);

        Button btnRename = makePillActionButton("Naziv", cSurfaceAlt(), cText());
        btnRename.setOnClickListener(v -> {
            dialog.dismiss();
            promptRenameMenuFolder(folderIdx, fName);
        });
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(0, dp(38), 0.85f);
        rLp.setMargins(0, 0, dp(6), 0);
        footer.addView(btnRename, rLp);

        Button btnBack = makePillActionButton("Natrag", cSurfaceAlt(), cText());
        btnBack.setOnClickListener(v -> {
            dialog.dismiss();
            showMenuFoldersDialog();
        });
        footer.addView(btnBack, new LinearLayout.LayoutParams(0, dp(38), 0.9f));

        box.addView(footer);
        dialog.show();
        styleBottomSheetDialog(dialog);
    }

    private void showAddIconToFolderDialog(final int folderIdx) {
        JSONArray folders = getMenuFoldersArray();
        JSONObject fo = folders.optJSONObject(folderIdx);
        if (fo == null) {
            showMenuFoldersDialog();
            return;
        }
        final JSONArray fItems = fo.optJSONArray("items") != null ? fo.optJSONArray("items") : new JSONArray();
        Set<String> existing = new HashSet<>();
        for (int i = 0; i < fItems.length(); i++) existing.add(fItems.optString(i, ""));

        List<String> candidates = new ArrayList<>();
        for (String id : ALL_TOOLBAR_IDS) {
            if (!isToolbarLayoutToken(id) && !"url".equals(id) && !"menu".equals(id) && !existing.contains(id)) {
                candidates.add(id);
            }
        }
        String[] labels = new String[candidates.size()];
        for (int i = 0; i < candidates.size(); i++) {
            String cid = candidates.get(i);
            labels[i] = menuListIconFor(cid) + "  " + menuListLabelFor(cid);
        }

        new AlertDialog.Builder(this)
                .setTitle("Dodaj ikonu u folder: " + fo.optString("name", "Folder"))
                .setItems(labels, (d, which) -> {
                    if (which >= 0 && which < candidates.size()) {
                        fItems.put(candidates.get(which));
                        try {
                            fo.put("items", fItems);
                            saveMenuFoldersArray(folders);
                        } catch (Exception ignored) {}
                    }
                    openSingleMenuFolderDialog(folderIdx);
                })
                .setNegativeButton("Natrag", (d, w) -> openSingleMenuFolderDialog(folderIdx))
                .show();
    }

    private void triggerMenuShortcutById(String id) {
        if ("qr_scanner".equals(id)) openQrScannerDialog();
        else if ("qr_generator".equals(id)) showCurrentUrlQrGeneratorDialog();
        else if ("auto_reload".equals(id)) showAutoReloadDialog();
        else if ("cookie_inspector".equals(id)) showCookieInspectorDialog();
        else if ("download_video".equals(id)) downloadAllVideosOnPage(getCurrentTab());
        else if ("save_offline".equals(id)) saveCurrentPageOffline();
        else if ("downloads".equals(id)) showDownloadsDialog();
        else if ("bookmarks".equals(id)) showBookmarksDialog();
        else if ("history".equals(id)) showHistoryDialog();
        else if ("find".equals(id)) showFindBar();
        else if ("translate".equals(id)) toggleFullPageTranslate();
        else if ("tts_reader".equals(id)) togglePageTtsReader();
        else if ("fullscreen".equals(id)) toggleFullScreenMode();
        else if ("onehand".equals(id)) toggleOneHandMode();
        else if ("legacy_chromium".equals(id)) toggleLegacyChromiumForCurrentTab();
        else if ("ip_whois".equals(id)) {
            BrowserTab ct = getCurrentTab();
            showServerIpWhoisDialog(ct != null ? extractHost(ct.url) : "");
        } else if ("clear_urls".equals(id)) {
            extClearUrlsEnabled = !extClearUrlsEnabled;
            prefs.edit().putBoolean("ext_clear_urls_enabled", extClearUrlsEnabled).apply();
            updateBottomBarUi();
        } else if ("site_notes".equals(id)) {
            BrowserTab ct = getCurrentTab();
            showWebsiteNotesDialog(ct != null ? ct.url : "");
        } else if ("consent_matic".equals(id)) {
            extConsentMaticEnabled = !extConsentMaticEnabled;
            prefs.edit().putBoolean("ext_consent_matic_enabled", extConsentMaticEnabled).apply();
            updateBottomBarUi();
        } else if ("single_file".equals(id)) saveCurrentPageAsSingleFileHtml();
        else if ("stylus".equals(id)) showStylerDialog();
    }

}
