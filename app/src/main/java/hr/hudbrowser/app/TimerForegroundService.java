package hr.hudbrowser.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;

import androidx.core.app.NotificationCompat;

import org.json.JSONObject;

import java.util.Locale;
import java.util.Set;

public class TimerForegroundService extends Service {

    public interface UiListener {
        void onServiceStateChanged(String stateJson);
        void onServiceTtsState(boolean speaking);
    }

    public static final String CHANNEL_ID = "hud_browser_timer_channel_v20";
    public static final String ACTION_START = "hr.hudbrowser.app.TIMER_START";
    public static final String ACTION_PAUSE = "hr.hudbrowser.app.TIMER_PAUSE";
    public static final String ACTION_STOP = "hr.hudbrowser.app.TIMER_STOP";
    public static final String ACTION_UPDATE_SETTINGS = "hr.hudbrowser.app.TIMER_UPDATE_SETTINGS";

    public static final String EXTRA_MODE = "mode";
    public static final String EXTRA_TOTAL_MS = "total_ms";
    public static final String EXTRA_CURRENT_MS = "current_ms";
    public static final String EXTRA_INTERVAL_SEC = "interval_sec";
    public static final String EXTRA_LANG = "lang";
    public static final String EXTRA_GENDER = "gender";
    public static final String EXTRA_MUTED = "muted";
    public static final String EXTRA_BG_VOICE = "bg_voice";

    public static volatile boolean sAppInForeground = false;
    public static volatile boolean sActive = false;
    public static volatile boolean sRunning = false;
    public static volatile String sMode = "countdown";
    public static volatile long sTotalMs = 0L;
    public static volatile long sCurrentMs = 0L;
    public static volatile int sAnnounceIntervalSec = 15;
    public static volatile String sVoiceLang = "hr";
    public static volatile String sVoiceGender = "female";
    public static volatile boolean sMuted = false;
    public static volatile boolean sBgVoiceEnabled = true;

    private static volatile UiListener sUiListener;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private long lastTickMs = 0L;

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            if (!sRunning) return;
            long now = System.currentTimeMillis();
            long delta = lastTickMs > 0L ? (now - lastTickMs) : 1000L;
            lastTickMs = now;

            if ("stopwatch".equals(sMode)) {
                sCurrentMs += delta;
            } else {
                sCurrentMs = Math.max(0L, sCurrentMs - delta);
                if (sCurrentMs == 0L) {
                    sRunning = false;
                }
            }

            notifyStateChanged();
            updateNotification();

            if (sRunning) {
                handler.postDelayed(this, 1000L);
            }
        }
    };

    public static void setUiListener(UiListener listener) {
        sUiListener = listener;
    }

    public static AudioAttributes buildSpeechAudioAttributes() {
        return new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build();
    }

    public static boolean selectVoiceForGender(TextToSpeech tts, Locale locale, String gender) {
        if (tts == null || locale == null) return false;
        try {
            Set<Voice> voices = tts.getVoices();
            if (voices == null || voices.isEmpty()) return false;
            boolean wantMale = "male".equalsIgnoreCase(gender);
            String targetLang = locale.getLanguage();
            Voice langFallback = null;
            for (Voice v : voices) {
                if (v == null || v.getLocale() == null) continue;
                if (!targetLang.equalsIgnoreCase(v.getLocale().getLanguage())) continue;
                if (langFallback == null) langFallback = v;
                String name = v.getName() != null ? v.getName().toLowerCase(Locale.ROOT) : "";
                boolean looksMale = name.contains("male") || name.contains("-m-") || name.endsWith("_m")
                        || name.contains("iom") || name.contains("sfg") || name.contains("gba");
                boolean looksFemale = name.contains("female") || name.contains("-f-") || name.endsWith("_f")
                        || name.contains("iof") || name.contains("sfb");
                if ((wantMale && looksMale) || (!wantMale && looksFemale)) {
                    tts.setVoice(v);
                    return true;
                }
            }
            if (langFallback != null) {
                tts.setVoice(langFallback);
            }
        } catch (Exception ignored) {}
        return false;
    }

    public static String buildStateJson(boolean includeMeta) {
        try {
            JSONObject o = new JSONObject();
            o.put("active", sActive);
            o.put("running", sRunning);
            o.put("mode", sMode);
            o.put("totalMs", sTotalMs);
            o.put("currentMs", sCurrentMs);
            o.put("remainingSeconds", sCurrentMs / 1000L);
            o.put("announceIntervalSec", sAnnounceIntervalSec);
            o.put("voiceLang", sVoiceLang);
            o.put("voiceGender", sVoiceGender);
            o.put("muted", sMuted);
            o.put("bgVoiceEnabled", sBgVoiceEnabled);
            o.put("appInForeground", sAppInForeground);
            return o.toString();
        } catch (Exception e) {
            return "{\"active\":false,\"running\":false,\"currentMs\":0}";
        }
    }

    private static void notifyStateChanged() {
        UiListener l = sUiListener;
        if (l != null) {
            l.onServiceStateChanged(buildStateJson(false));
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            String act = intent.getAction();
            if (ACTION_START.equals(act)) {
                if (intent.hasExtra(EXTRA_MODE)) sMode = intent.getStringExtra(EXTRA_MODE);
                if (intent.hasExtra(EXTRA_TOTAL_MS)) sTotalMs = intent.getLongExtra(EXTRA_TOTAL_MS, sTotalMs);
                if (intent.hasExtra(EXTRA_CURRENT_MS)) sCurrentMs = intent.getLongExtra(EXTRA_CURRENT_MS, sCurrentMs);
                if (intent.hasExtra(EXTRA_INTERVAL_SEC)) sAnnounceIntervalSec = Math.max(5, intent.getIntExtra(EXTRA_INTERVAL_SEC, sAnnounceIntervalSec));
                if (intent.hasExtra(EXTRA_LANG)) sVoiceLang = intent.getStringExtra(EXTRA_LANG);
                if (intent.hasExtra(EXTRA_GENDER)) sVoiceGender = intent.getStringExtra(EXTRA_GENDER);
                if (intent.hasExtra(EXTRA_MUTED)) sMuted = intent.getBooleanExtra(EXTRA_MUTED, sMuted);
                if (intent.hasExtra(EXTRA_BG_VOICE)) sBgVoiceEnabled = intent.getBooleanExtra(EXTRA_BG_VOICE, sBgVoiceEnabled);

                sActive = true;
                sRunning = true;
                lastTickMs = System.currentTimeMillis();
                startForeground(2020, buildNotification());
                notifyStateChanged();
                handler.removeCallbacks(tickRunnable);
                handler.postDelayed(tickRunnable, 1000L);
            } else if (ACTION_PAUSE.equals(act)) {
                sRunning = false;
                handler.removeCallbacks(tickRunnable);
                notifyStateChanged();
                updateNotification();
                stopForeground(false);
            } else if (ACTION_UPDATE_SETTINGS.equals(act)) {
                if (intent.hasExtra(EXTRA_INTERVAL_SEC)) sAnnounceIntervalSec = Math.max(5, intent.getIntExtra(EXTRA_INTERVAL_SEC, sAnnounceIntervalSec));
                if (intent.hasExtra(EXTRA_LANG)) sVoiceLang = intent.getStringExtra(EXTRA_LANG);
                if (intent.hasExtra(EXTRA_GENDER)) sVoiceGender = intent.getStringExtra(EXTRA_GENDER);
                if (intent.hasExtra(EXTRA_MUTED)) sMuted = intent.getBooleanExtra(EXTRA_MUTED, sMuted);
                if (intent.hasExtra(EXTRA_BG_VOICE)) sBgVoiceEnabled = intent.getBooleanExtra(EXTRA_BG_VOICE, sBgVoiceEnabled);
                notifyStateChanged();
            } else if (ACTION_STOP.equals(act)) {
                sRunning = false;
                sActive = false;
                sCurrentMs = 0L;
                handler.removeCallbacks(tickRunnable);
                notifyStateChanged();
                stopForeground(true);
                stopSelf();
            }
        }
        return START_STICKY;
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                NotificationChannel ch = new NotificationChannel(
                        CHANNEL_ID,
                        "Web Browser v20 Timer",
                        NotificationManager.IMPORTANCE_LOW
                );
                nm.createNotificationChannel(ch);
            }
        }
    }

    private void updateNotification() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.notify(2020, buildNotification());
            }
        } catch (Exception ignored) {}
    }

    private Notification buildNotification() {
        Intent openIntent = new Intent(this, MainActivity.class);
        openIntent.setAction("hr.hudbrowser.app.OPEN_TIMER");
        openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(
                this, 20, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        long totalSec = Math.max(0L, sCurrentMs / 1000L);
        long m = totalSec / 60L;
        long s = totalSec % 60L;
        String timeStr = String.format(Locale.US, "%02d:%02d", m, s);
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("Timer • " + timeStr)
                .setContentText("Web Browser v20")
                .setContentIntent(pi)
                .setOngoing(sRunning)
                .build();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
