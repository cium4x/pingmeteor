package com.fatkhur.bozz;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Debug;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Foreground service panel ping mikro PingMeteor: globe Canvas kecil berputar
 * pelan plus satu baris ringkas "66ms" tanpa tanda × (metode ICMP/TCP
 * hanya di detail panel dan notifikasi), satu thread ping ber-stack
 * kecil, update teks digabung (coalesced) dan hanya bila teks berubah,
 * detail+RAM hanya dibangun saat panel diketuk. Animasi globe sekitar
 * 15 fps dan berhenti saat layar mati. Panel tidak bisa masuk status
 * bar; posisi awal kanan atas tepat di bawahnya. Overlay kedua berupa
 * meteor tipis yang mengelilingi empat tepi area overlay searah
 * jarum jam hanya saat ping terakhir berhasil, hilang saat gagal.
 */
public class OverlayService extends Service {

    public static final String ACTION_START = "com.fatkhur.bozz.START";
    public static final String ACTION_STOP = "com.fatkhur.bozz.STOP";
    public static final String ACTION_APPLY_STYLE =
            "com.fatkhur.bozz.APPLY_STYLE";
    public static final String EXTRA_TARGET = "target";
    public static final String EXTRA_INTERVAL_MS = "interval_ms";
    public static final String EXTRA_MODE = "mode";
    public static final String EXTRA_SIZE = "size";
    public static final String EXTRA_ALPHA = "alpha_percent";
    public static final String EXTRA_PANEL_ENABLED = "panel_enabled";
    public static final String EXTRA_PANEL_LOCKED = "panel_locked";
    public static final String EXTRA_LINE_ENABLED = "line_enabled";
    public static final String EXTRA_LINE_THICKNESS_DP = "line_thickness_dp";
    public static final String EXTRA_METEOR_COUNT = "meteor_count";
    public static final String EXTRA_METEOR_COLOR_PRESET =
            "meteor_color_preset";
    public static final String EXTRA_METEOR_COLOR_HUE = "meteor_color_hue";

    public static final String PREFS = "bozz";
    public static final String KEY_TARGET = "target";
    public static final String KEY_INTERVAL = "interval_ms";
    public static final String KEY_MODE = "mode";
    public static final String KEY_POS_X = "pos_x";
    public static final String KEY_POS_Y = "pos_y";
    public static final String KEY_EXPANDED = "expanded";
    public static final String KEY_AUTO_START = "auto_start";
    public static final String KEY_SIZE = "panel_size";
    public static final String KEY_ALPHA = "panel_alpha_percent";
    public static final String KEY_PANEL_ENABLED = "panel_enabled";
    public static final String KEY_PANEL_LOCKED = "panel_locked";
    public static final String KEY_LINE_ENABLED = "line_enabled";
    public static final String KEY_LINE_THICKNESS_DP = "line_thickness_dp";
    public static final String KEY_METEOR_COUNT = "meteor_count";
    public static final String KEY_METEOR_COLOR_PRESET =
            "meteor_color_preset";
    public static final String KEY_METEOR_COLOR_HUE = "meteor_color_hue";

    /** Interval bawaan instalasi baru; pilihan lama pengguna tidak ditimpa. */
    public static final int DEFAULT_INTERVAL_MS = 2000;

    private static final int NOTIF_ID = 1001;
    private static final String CHANNEL_ID = "bozz_overlay";

    // Keadaan bersama untuk dibaca MainActivity (proses yang sama).
    public static volatile boolean running = false;
    public static volatile boolean currentPanelEnabled = true;
    public static volatile boolean currentPanelLocked = false;
    public static volatile boolean currentMeteorEnabled = true;
    public static volatile int currentMeteorCount = 1;
    public static volatile int currentMeteorColorPreset = 0;
    public static volatile int currentMeteorColorHue = 145;
    public static volatile String currentTarget = "";
    public static volatile String currentMode = PingEngine.MODE_AUTO;
    public static volatile String lastDisplay = "—";
    public static volatile String lastMethod = "";
    public static volatile String statsSummary = "Belum ada data";

    private WindowManager windowManager;
    private NotificationManager notificationManager;
    private PowerManager powerManager;
    private LinearLayout panel;
    private GlobeView globeView;
    private TextView panelText;
    private WindowManager.LayoutParams params;
    private final RunningLineView[] lineViews = new RunningLineView[4];
    private final WindowManager.LayoutParams[] lineParams =
            new WindowManager.LayoutParams[4];
    private float density = 1f;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Thread pingThread;
    private volatile boolean loopActive = false;
    private volatile int loopGeneration = 0;
    private volatile String target = "8.8.8.8";
    private volatile int intervalMs = DEFAULT_INTERVAL_MS;
    private volatile String mode = PingEngine.MODE_AUTO;
    private boolean expanded = false;
    private int panelSize = PanelStyle.DEFAULT_SIZE;
    private int alphaPercent = PanelStyle.DEFAULT_ALPHA_PERCENT;
    private boolean panelEnabled = PanelStyle.DEFAULT_PANEL_ENABLED;
    private boolean panelLocked = PanelStyle.DEFAULT_PANEL_LOCKED;
    private boolean lineEnabled = PanelStyle.DEFAULT_LINE_ENABLED;
    private int lineThicknessDp = PanelStyle.DEFAULT_LINE_THICKNESS_DP;
    private int meteorCount = PanelStyle.DEFAULT_METEOR_COUNT;
    private int meteorColorPreset =
            PanelStyle.DEFAULT_METEOR_COLOR_PRESET;
    private int meteorColorHue = PanelStyle.DEFAULT_METEOR_COLOR_HUE;
    private PingEngine.Result lastResult;
    private PingEngine.Session session = new PingEngine.Session(PingEngine.MODE_AUTO);

    // Notifikasi dipakai ulang; hanya diperbarui berkala bila teks berubah.
    private Notification.Builder notifBuilder;
    private long lastNotifUpdate = 0;
    private String lastNotifText = "";

    // Update UI digabung: satu Runnable dipakai ulang, hasil terakhir saja.
    private volatile PingEngine.Result pendingResult;
    private volatile boolean uiUpdatePending = false;
    private final Runnable uiUpdater = new Runnable() {
        @Override
        public void run() {
            uiUpdatePending = false;
            PingEngine.Result result = pendingResult;
            if (result != null) {
                // Panel boleh mati sementara meteor tetap harus mengikuti
                // hasil ping, jadi render tidak bergantung panel != null.
                renderPanel(result);
            }
        }
    };

    // Teks panel terakhir, untuk menghindari setText/redraw yang sama.
    private String lastPanelText = "";
    private int lastGlobeColor = 0;
    private RelativeSizeSpan detailSpan =
            new RelativeSizeSpan(PanelStyle.detailScale(PanelStyle.DEFAULT_SIZE));

    // RAM proses (PSS), dibaca hemat hanya untuk detail panel.
    private final Debug.MemoryInfo memoryInfo = new Debug.MemoryInfo();
    private long lastRamRead = 0;
    private String cachedRamText = "— MB";

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        notificationManager =
                (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        powerManager = (PowerManager) getSystemService(Context.POWER_SERVICE);
        density = getResources().getDisplayMetrics().density;
        createChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (ACTION_APPLY_STYLE.equals(action)) {
            // Ubah tampilan yang sedang berjalan saja; jangan reset sesi
            // ping, statistik, atau target. Panel boleh sedang mati
            // sementara meteor hidup, dan sebaliknya.
            if (!running) {
                startForegroundCompat(buildNotification(
                        "PingMeteor berhenti"));
                stopSelf();
                return START_NOT_STICKY;
            }
            panelSize = PanelStyle.normalizeSize(intent.getIntExtra(
                    EXTRA_SIZE, panelSize));
            alphaPercent = PanelStyle.normalizeAlphaPercent(
                    intent.getIntExtra(EXTRA_ALPHA, alphaPercent));
            if (intent.hasExtra(EXTRA_PANEL_ENABLED)) {
                panelEnabled = intent.getBooleanExtra(
                        EXTRA_PANEL_ENABLED, panelEnabled);
            }
            if (intent.hasExtra(EXTRA_PANEL_LOCKED)) {
                panelLocked = intent.getBooleanExtra(
                        EXTRA_PANEL_LOCKED, panelLocked);
            }
            if (intent.hasExtra(EXTRA_LINE_ENABLED)) {
                lineEnabled = intent.getBooleanExtra(
                        EXTRA_LINE_ENABLED, lineEnabled);
            }
            if (intent.hasExtra(EXTRA_LINE_THICKNESS_DP)) {
                lineThicknessDp = PanelStyle.normalizeLineThicknessDp(
                        intent.getIntExtra(
                                EXTRA_LINE_THICKNESS_DP, lineThicknessDp));
            }
            if (intent.hasExtra(EXTRA_METEOR_COUNT)) {
                meteorCount = PanelStyle.normalizeMeteorCount(
                        intent.getIntExtra(
                                EXTRA_METEOR_COUNT, meteorCount));
            }
            if (intent.hasExtra(EXTRA_METEOR_COLOR_PRESET)) {
                meteorColorPreset = PanelStyle.normalizeMeteorColorPreset(
                        intent.getIntExtra(EXTRA_METEOR_COLOR_PRESET,
                                meteorColorPreset));
            }
            if (intent.hasExtra(EXTRA_METEOR_COLOR_HUE)) {
                meteorColorHue = PanelStyle.normalizeMeteorHue(
                        intent.getIntExtra(EXTRA_METEOR_COLOR_HUE,
                                meteorColorHue));
            }
            publishVisualState();
            syncPanelOverlay(getSharedPreferences(PREFS, MODE_PRIVATE));
            applyPanelStyle();
            syncLineOverlay();
            renderPanel(null);
            updateNotificationNow();
            PingControl.requestTileUpdate(this);
            return START_STICKY;
        }

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        if (intent != null && intent.hasExtra(EXTRA_TARGET)) {
            target = intent.getStringExtra(EXTRA_TARGET);
            intervalMs = intent.getIntExtra(EXTRA_INTERVAL_MS, DEFAULT_INTERVAL_MS);
            mode = PingEngine.normalizeMode(intent.getStringExtra(EXTRA_MODE));
            panelSize = PanelStyle.normalizeSize(
                    intent.getIntExtra(EXTRA_SIZE, PanelStyle.DEFAULT_SIZE));
            alphaPercent = PanelStyle.normalizeAlphaPercent(
                    intent.getIntExtra(EXTRA_ALPHA,
                            PanelStyle.DEFAULT_ALPHA_PERCENT));
            panelEnabled = intent.getBooleanExtra(EXTRA_PANEL_ENABLED,
                    prefs.getBoolean(KEY_PANEL_ENABLED,
                            PanelStyle.DEFAULT_PANEL_ENABLED));
            panelLocked = intent.getBooleanExtra(EXTRA_PANEL_LOCKED,
                    prefs.getBoolean(KEY_PANEL_LOCKED,
                            PanelStyle.DEFAULT_PANEL_LOCKED));
            lineEnabled = intent.getBooleanExtra(EXTRA_LINE_ENABLED,
                    prefs.getBoolean(KEY_LINE_ENABLED,
                            PanelStyle.DEFAULT_LINE_ENABLED));
            lineThicknessDp = PanelStyle.normalizeLineThicknessDp(
                    intent.getIntExtra(EXTRA_LINE_THICKNESS_DP,
                            prefs.getInt(KEY_LINE_THICKNESS_DP,
                                    PanelStyle.DEFAULT_LINE_THICKNESS_DP)));
            meteorCount = PanelStyle.normalizeMeteorCount(
                    intent.getIntExtra(EXTRA_METEOR_COUNT,
                            prefs.getInt(KEY_METEOR_COUNT,
                                    PanelStyle.DEFAULT_METEOR_COUNT)));
            meteorColorPreset = PanelStyle.normalizeMeteorColorPreset(
                    intent.getIntExtra(EXTRA_METEOR_COLOR_PRESET,
                            prefs.getInt(KEY_METEOR_COLOR_PRESET,
                                    PanelStyle.DEFAULT_METEOR_COLOR_PRESET)));
            meteorColorHue = PanelStyle.normalizeMeteorHue(
                    intent.getIntExtra(EXTRA_METEOR_COLOR_HUE,
                            prefs.getInt(KEY_METEOR_COLOR_HUE,
                                    PanelStyle.DEFAULT_METEOR_COLOR_HUE)));
        } else {
            target = prefs.getString(KEY_TARGET, "8.8.8.8");
            intervalMs = prefs.getInt(KEY_INTERVAL, DEFAULT_INTERVAL_MS);
            mode = PingEngine.normalizeMode(prefs.getString(KEY_MODE, PingEngine.MODE_AUTO));
            panelSize = PanelStyle.normalizeSize(
                    prefs.getInt(KEY_SIZE, PanelStyle.DEFAULT_SIZE));
            alphaPercent = PanelStyle.normalizeAlphaPercent(
                    prefs.getInt(KEY_ALPHA, PanelStyle.DEFAULT_ALPHA_PERCENT));
            // Pengguna lama belum punya kunci-kunci ini: panel aktif,
            // posisi tidak terkunci, meteor aktif, dan jumlahnya 1,
            // sehingga tampilan lama tidak berubah setelah update.
            panelEnabled = prefs.getBoolean(KEY_PANEL_ENABLED,
                    PanelStyle.DEFAULT_PANEL_ENABLED);
            panelLocked = prefs.getBoolean(KEY_PANEL_LOCKED,
                    PanelStyle.DEFAULT_PANEL_LOCKED);
            lineEnabled = prefs.getBoolean(KEY_LINE_ENABLED,
                    PanelStyle.DEFAULT_LINE_ENABLED);
            lineThicknessDp = PanelStyle.normalizeLineThicknessDp(
                    prefs.getInt(KEY_LINE_THICKNESS_DP,
                            PanelStyle.DEFAULT_LINE_THICKNESS_DP));
            meteorCount = PanelStyle.normalizeMeteorCount(
                    prefs.getInt(KEY_METEOR_COUNT,
                            PanelStyle.DEFAULT_METEOR_COUNT));
            meteorColorPreset = PanelStyle.normalizeMeteorColorPreset(
                    prefs.getInt(KEY_METEOR_COLOR_PRESET,
                            PanelStyle.DEFAULT_METEOR_COLOR_PRESET));
            meteorColorHue = PanelStyle.normalizeMeteorHue(
                    prefs.getInt(KEY_METEOR_COLOR_HUE,
                            PanelStyle.DEFAULT_METEOR_COLOR_HUE));
        }
        if (intervalMs < 500) intervalMs = 500;
        if (PingEngine.validateTarget(target) != null) {
            target = "8.8.8.8";
        }
        expanded = prefs.getBoolean(KEY_EXPANDED, false);

        publishVisualState();
        startForegroundCompat(buildNotification("Memulai ping ke " + target + "…"));

        if (!PanelStyle.anyVisualEnabled(panelEnabled, lineEnabled)) {
            // Start baru dengan panel dan meteor sama-sama mati tidak
            // menjalankan service tak terlihat. Pengguna memilih salah
            // satu saklar di aplikasi, lalu menekan Mulai PingMeteor.
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!Settings.canDrawOverlays(this)) {
            // Izin overlay dicabut: tidak bisa menampilkan visual PingMeteor.
            stopSelf();
            return START_NOT_STICKY;
        }

        currentTarget = target;
        currentMode = mode;
        session = new PingEngine.Session(mode);
        statsSummary = session.currentMethod() + " • " + session.stats().summary();
        lastDisplay = "…";
        lastMethod = "";
        lastPanelText = "";
        pendingResult = null;
        lastResult = null;

        running = true;
        syncPanelOverlay(prefs);
        applyPanelStyle();
        syncLineOverlay();
        renderPanel(null);
        updateNotificationNow();
        PingControl.requestTileUpdate(this);
        startLoop();
        return START_STICKY;
    }

    private void startForegroundCompat(Notification notification) {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIF_ID, notification);
        }
    }

    private void createChannel() {
        if (notificationManager != null
                && notificationManager.getNotificationChannel(CHANNEL_ID) == null) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "PingMeteor mengambang",
                    NotificationManager.IMPORTANCE_LOW);
            channel.setDescription(
                    "Menampilkan panel dan/atau meteor ping di atas aplikasi lain");
            channel.setShowBadge(false);
            notificationManager.createNotificationChannel(channel);
        }
    }

    private Notification buildNotification(String text) {
        if (notifBuilder == null) {
            Intent openIntent = new Intent(this, MainActivity.class);
            openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent openPi = PendingIntent.getActivity(
                    this, 0, openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            Intent stopIntent = new Intent(this, OverlayService.class);
            stopIntent.setAction(ACTION_STOP);
            PendingIntent stopPi = PendingIntent.getService(
                    this, 1, stopIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            notifBuilder = new Notification.Builder(this, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentIntent(openPi)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .addAction(new Notification.Action.Builder(
                            android.R.drawable.ic_menu_close_clear_cancel,
                            "Berhenti", stopPi).build());
        }
        lastNotifText = text;
        return notifBuilder.setContentTitle(notificationTitle())
                .setContentText(text).build();
    }

    private void publishVisualState() {
        currentPanelEnabled = panelEnabled;
        currentPanelLocked = panelLocked;
        currentMeteorEnabled = lineEnabled;
        currentMeteorCount = meteorCount;
        currentMeteorColorPreset = meteorColorPreset;
        currentMeteorColorHue = meteorColorHue;
    }

    private String notificationTitle() {
        if (panelEnabled && lineEnabled) {
            return "PingMeteor — panel + " + meteorCount + " meteor";
        }
        if (panelEnabled) return "PingMeteor — panel mengambang";
        if (lineEnabled) {
            return "PingMeteor — " + meteorCount + " meteor keliling";
        }
        return "PingMeteor siap — panel & meteor mati";
    }

    /** Perbarui judul/isi notifikasi seketika setelah saklar berubah. */
    private void updateNotificationNow() {
        if (notificationManager == null) return;
        String text = lastNotifText;
        if (text == null || text.isEmpty()) {
            text = "Memulai ping ke " + target + "…";
        }
        if (!panelEnabled && !lineEnabled) {
            text = "Ping tetap siap; nyalakan panel/meteor di aplikasi "
                    + "atau tekan Berhenti";
        }
        lastNotifUpdate = System.currentTimeMillis();
        notificationManager.notify(NOTIF_ID, buildNotification(text));
    }

    /** Perbarui notifikasi paling cepat tiap 5 detik dan hanya bila berubah. */
    private void maybeUpdateNotification(PingEngine.Result result) {
        long now = System.currentTimeMillis();
        if (now - lastNotifUpdate < 5000) return;
        String text = target + " → " + result.display()
                + " (" + result.methodLabel() + ")";
        if (text.equals(lastNotifText)) return;
        lastNotifUpdate = now;
        if (notificationManager != null) {
            notificationManager.notify(NOTIF_ID, buildNotification(text));
        }
    }

    private int dp(int value) {
        return Math.round(value * density);
    }

    /** Terapkan globe, ukuran huruf, padding, sudut, dan kepekatan. */
    private void applyPanelStyle() {
        if (panel == null) return;
        if (panelText != null) {
            panelText.setTextSize(PanelStyle.textSp(panelSize));
        }
        if (globeView != null) {
            int globePx = dp(PanelStyle.globeDiameterDp(panelSize));
            LinearLayout.LayoutParams globeParams =
                    new LinearLayout.LayoutParams(globePx, globePx);
            globeParams.gravity = Gravity.CENTER_VERTICAL;
            globeParams.rightMargin = dp(PanelStyle.globeGapDp(panelSize));
            globeView.setLayoutParams(globeParams);
        }
        int padH = dp(PanelStyle.padHorizontalDp(panelSize));
        int padV = dp(PanelStyle.padVerticalDp(panelSize));
        panel.setPadding(padH, padV, padH, padV);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(PanelStyle.cornerRadiusDp(panelSize)));
        bg.setColor(Color.argb(PanelStyle.alphaByte(alphaPercent), 10, 38, 31));
        bg.setStroke(dp(1), Color.argb(110, 47, 191, 155));
        panel.setBackground(bg);
        detailSpan = new RelativeSizeSpan(PanelStyle.detailScale(panelSize));
        lastPanelText = "";
        if (windowManager != null && params != null
                && panel.getParent() != null) {
            try {
                windowManager.updateViewLayout(panel, params);
            } catch (RuntimeException ignored) {
                // Panel mungkin baru dilepas; gaya berikutnya tetap dipakai.
            }
        }
    }

    /**
     * Samakan panel globe+ms dengan saklarnya, terpisah dari meteor.
     * Mematikan panel tidak menghentikan ping/meteor; menyalakannya lagi
     * memakai posisi tersimpan yang sama.
     */
    private void syncPanelOverlay(SharedPreferences prefs) {
        if (!panelEnabled || !running) {
            removePanelOverlay();
            return;
        }
        if (panel == null) {
            createPanel(prefs);
        }
    }

    private void removePanelOverlay() {
        if (panel == null) return;
        savePanelState();
        if (globeView != null) globeView.stopAnimation();
        if (windowManager != null && panel.getParent() != null) {
            try {
                windowManager.removeView(panel);
            } catch (IllegalArgumentException ignored) {
            }
        }
        panel = null;
        globeView = null;
        panelText = null;
        lastPanelText = "";
        lastGlobeColor = 0;
    }

    private void createPanel(SharedPreferences prefs) {
        if (panel != null) return;
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.HORIZONTAL);
        panel.setGravity(Gravity.CENTER_VERTICAL);

        globeView = new GlobeView(this);
        panel.addView(globeView);

        panelText = new TextView(this);
        panelText.setTextColor(Color.WHITE);
        panelText.setTypeface(Typeface.DEFAULT_BOLD);
        panelText.setIncludeFontPadding(false);
        panelText.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        textParams.gravity = Gravity.CENTER_VERTICAL;
        panel.addView(panelText, textParams);
        applyPanelStyle();

        params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        // Jangkar kanan atas: panel tumbuh ke kiri saat teks memanjang,
        // dan posisi awal tepat di bawah status bar dekat ikon VPN/baterai.
        // Aplikasi biasa tidak bisa masuk ke dalam status bar.
        params.gravity = Gravity.TOP | Gravity.END;
        params.x = prefs.getInt(KEY_POS_X, dp(8));
        params.y = prefs.getInt(KEY_POS_Y, dp(2));

        panel.setOnTouchListener(new DragTouchListener());
        try {
            windowManager.addView(panel, params);
        } catch (RuntimeException e) {
            // Izin overlay mungkin baru dicabut; meteor/service tetap jalan.
            if (globeView != null) globeView.stopAnimation();
            panel = null;
            globeView = null;
            panelText = null;
        }
    }

    /**
     * Samakan overlay meteor dengan saklar/ketebalan/status ping.
     * Meteor digambar sebagai empat strip tepi tipis (atas/kanan/bawah/
     * kiri), BUKAN satu jendela full-screen: jendela full-screen
     * FLAG_NOT_TOUCHABLE dengan alpha 1,0 membuat Android/ColorOS
     * memblokir sentuhan ke aplikasi di bawahnya (untrusted touch,
     * opacity gabungan di atas 0,8), apalagi bila dua aplikasi meteor
     * berjalan bersamaan. Strip hanya menutup tepi layar, alpha
     * jendelanya 0,8, dan tengah layar bebas overlay sama sekali,
     * jadi ketukan di aplikasi lain selalu tembus. Setiap strip
     * menggambar keliling virtual yang sama dengan offset berbeda dan
     * fase dari jam sistem, jadi meteor tetap menyambung di sudut.
     */
    private void syncLineOverlay() {
        if (!lineEnabled || !running) {
            removeLineOverlay();
            return;
        }
        int stripPx = dp(PanelStyle.meteorStripDp(lineThicknessDp));
        int[] frame = overlayFrame();
        int frameWidth = frame[2];
        int frameHeight = frame[3];
        // Strip men-tile bingkai tanpa tumpang tindih di sudut (strip
        // atas/bawah memiliki sudut, kiri/kanan di antaranya) dan semua
        // diposisikan eksplisit dari kiri-atas bingkai. Gravity BOTTOM/
        // END lama menempel ke dasar/kanan layar termasuk area nav bar,
        // tidak cocok dengan bingkai virtual, sehingga segmen bawah
        // melayang dan sudut tergambar dua kali seperti bracket.
        int[][] rects = PanelStyle.stripRects(
                frameWidth, frameHeight, stripPx);
        for (int i = 0; i < lineViews.length; i++) {
            if (lineViews[i] == null) {
                lineViews[i] = new RunningLineView(this);
                lineParams[i] = new WindowManager.LayoutParams(
                        rects[i][2], rects[i][3],
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                        PixelFormat.TRANSLUCENT);
                lineParams[i].gravity = Gravity.TOP | Gravity.START;
                lineParams[i].x = rects[i][0];
                lineParams[i].y = frame[1] + rects[i][1];
                lineParams[i].alpha = PanelStyle.OVERLAY_WINDOW_ALPHA;
                try {
                    windowManager.addView(lineViews[i], lineParams[i]);
                } catch (RuntimeException e) {
                    // Izin overlay mungkin baru dicabut; panel tetap jalan.
                    lineViews[i] = null;
                    lineParams[i] = null;
                    continue;
                }
            } else if (lineParams[i] != null) {
                lineParams[i].width = rects[i][2];
                lineParams[i].height = rects[i][3];
                lineParams[i].gravity = Gravity.TOP | Gravity.START;
                lineParams[i].x = rects[i][0];
                lineParams[i].y = frame[1] + rects[i][1];
                lineParams[i].flags =
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
                lineParams[i].alpha = PanelStyle.OVERLAY_WINDOW_ALPHA;
                if (lineViews[i].getParent() != null) {
                    try {
                        windowManager.updateViewLayout(
                                lineViews[i], lineParams[i]);
                    } catch (RuntimeException ignored) {
                    }
                }
            }
            lineViews[i].setLineThicknessPx(dp(lineThicknessDp));
            lineViews[i].setMeteorCount(meteorCount);
            lineViews[i].setMeteorColor(meteorColorPreset, meteorColorHue);
            lineViews[i].setStripFrame(frameWidth, frameHeight,
                    rects[i][0], rects[i][1]);
        }
        updateLineVisibility(lastResult);
    }

    /**
     * Bingkai meteor dalam koordinat layar fisik: tepat di bawah status
     * bar sampai tepat di atas nav/gesture bar. Ukuran diambil dari
     * Display.getRealSize (layar fisik penuh), bukan
     * DisplayMetrics.heightPixels yang sudah merupakan tinggi area
     * pakai tanpa kedua bar; menguranginya lagi membuat strip bawah
     * jatuh di tengah-bawah layar (bug 2026-12-30). Strip memakai
     * FLAG_LAYOUT_IN_SCREEN agar x/y dihitung dari sudut fisik layar,
     * dan y strip digeser setinggi status bar.
     */
    private int[] overlayFrame() {
        Point real = new Point();
        try {
            windowManager.getDefaultDisplay().getRealSize(real);
        } catch (RuntimeException ignored) {
        }
        if (real.x <= 0 || real.y <= 0) {
            real.x = getResources().getDisplayMetrics().widthPixels;
            real.y = getResources().getDisplayMetrics().heightPixels
                    + systemBarHeight("status_bar_height")
                    + systemBarHeight("navigation_bar_height");
        }
        return PanelStyle.frameRect(real.x, real.y,
                systemBarHeight("status_bar_height"),
                systemBarHeight("navigation_bar_height"));
    }

    private int systemBarHeight(String resourceName) {
        int id = getResources().getIdentifier(
                resourceName, "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : 0;
    }

    private void updateLineVisibility(PingEngine.Result result) {
        boolean shown = PanelStyle.lineVisible(lineEnabled, result);
        for (RunningLineView view : lineViews) {
            if (view != null) view.setLineShown(shown);
        }
    }

    private void removeLineOverlay() {
        for (int i = 0; i < lineViews.length; i++) {
            if (lineViews[i] != null) {
                lineViews[i].stopAnimation();
                if (windowManager != null
                        && lineViews[i].getParent() != null) {
                    try {
                        windowManager.removeView(lineViews[i]);
                    } catch (IllegalArgumentException ignored) {
                    }
                }
                lineViews[i] = null;
                lineParams[i] = null;
            }
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        density = getResources().getDisplayMetrics().density;
        // Rotasi/ukuran layar berubah: strip meteor dihitung ulang dari
        // bingkai baru, keliling virtual mengikuti ukuran baru.
        syncLineOverlay();
        applyPanelStyle();
    }

    private String ramText() {
        long now = System.currentTimeMillis();
        if (now - lastRamRead >= 5000) {
            lastRamRead = now;
            Debug.getMemoryInfo(memoryInfo);
            cachedRamText = PingEngine.formatPssMb(memoryInfo.getTotalPss());
        }
        return cachedRamText;
    }

    /**
     * Gambar teks panel di samping globe berputar. Baris utama sangat
     * ringkas: globe + "66ms" tanpa kata metode dan tanpa tanda ×.
     * Ketuk untuk detail (target, metode ICMP/TCP yang jujur, statistik,
     * RAM). setText dilewati bila teks dan warna globe tidak berubah;
     * putaran globe ditangani GlobeView sendiri.
     */
    private void renderPanel(PingEngine.Result last) {
        if (last != null) lastResult = last;
        PingEngine.Result shown = last != null ? last : lastResult;
        updateLineVisibility(shown);
        if (panel == null || panelText == null) return;
        int globeColor = colorFor(shown);
        if (globeView != null) globeView.setGlobeColor(globeColor);
        StringBuilder sb = new StringBuilder(expanded ? 192 : 24);
        sb.append(PanelStyle.compactText(shown));
        int detailStart = -1;
        if (expanded) {
            detailStart = sb.length();
            String method = shown == null
                    ? session.currentMethod() : shown.methodLabel();
            PingEngine.Stats st = session.stats();
            sb.append("\nTarget ").append(target)
                    .append(" • ").append(method)
                    .append(" • ").append(PingEngine.modeLabel(mode));
            if (st.received() == 0) {
                sb.append("\nRata-rata — • Min — • Maks —");
            } else {
                sb.append("\nRata-rata ").append(PingEngine.formatMs(st.avg()))
                        .append(" • Min ").append(PingEngine.formatMs(st.min()))
                        .append(" • Maks ").append(PingEngine.formatMs(st.max()));
            }
            sb.append("\nLoss ").append(Math.round(st.lossPercent()))
                    .append("% (").append(st.sent() - st.received())
                    .append('/').append(st.sent()).append(')')
                    .append(" • RAM ").append(ramText());
            if (session.switchedToTcp()) {
                sb.append("\nICMP timeout (VPN?) → TCP lewat VPN, itu normal.");
            }
            sb.append(panelLocked
                    ? "\nKetuk: tutup • Posisi terkunci • Tekan lama: berhenti"
                    : "\nKetuk: tutup • Geser: pindah • Tekan lama: berhenti");
        }
        String text = sb.toString();
        if (text.equals(lastPanelText) && globeColor == lastGlobeColor) {
            return;
        }
        lastPanelText = text;
        lastGlobeColor = globeColor;
        SpannableStringBuilder spanned = new SpannableStringBuilder(text);
        if (detailStart >= 0 && detailStart < text.length()) {
            spanned.setSpan(detailSpan, detailStart, text.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        panelText.setText(spanned, TextView.BufferType.SPANNABLE);
    }

    private static int colorFor(PingEngine.Result r) {
        switch (PanelStyle.statusKind(r)) {
            case PanelStyle.STATUS_FAST:
                return Color.rgb(76, 217, 100);                  // hijau
            case PanelStyle.STATUS_MEDIUM:
                return Color.rgb(255, 193, 7);                   // kuning
            case PanelStyle.STATUS_SLOW:
                return Color.rgb(255, 152, 0);                   // oranye
            case PanelStyle.STATUS_FAILED:
                return Color.rgb(244, 67, 54);                   // merah
            default:
                return Color.rgb(158, 158, 158);                 // abu awal
        }
    }

    private void startLoop() {
        stopLoop();
        loopActive = true;
        final int generation = ++loopGeneration;
        final String loopTarget = target;
        final int loopInterval = intervalMs;
        final PingEngine.Session loopSession = session;
        // Satu-satunya thread ping; stack kecil karena tanpa rekursi dalam.
        pingThread = new Thread(null, new Runnable() {
            @Override
            public void run() {
                while (loopActive && generation == loopGeneration) {
                    // Hemat baterai: jangan ping saat layar mati.
                    if (powerManager != null && !powerManager.isInteractive()) {
                        sleepQuietly(2000);
                        continue;
                    }
                    long started = System.currentTimeMillis();
                    int timeout = Math.max(1000, Math.min(4000, loopInterval * 2));
                    PingEngine.Result result =
                            loopSession.ping(loopTarget, timeout);
                    if (!loopActive || generation != loopGeneration) break;
                    lastDisplay = result.display();
                    lastMethod = result.methodLabel();
                    statsSummary = loopSession.currentMethod() + " • "
                            + loopSession.stats().summary();
                    pendingResult = result;
                    if (!uiUpdatePending) {
                        uiUpdatePending = true;
                        mainHandler.post(uiUpdater);
                    }
                    maybeUpdateNotification(result);
                    long rest = loopInterval
                            - (System.currentTimeMillis() - started);
                    if (rest > 0) {
                        sleepQuietly(rest);
                    }
                }
            }
        }, "bozz-ping-loop", 256 * 1024);
        pingThread.setDaemon(true);
        pingThread.start();
    }

    private void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void stopLoop() {
        loopActive = false;
        loopGeneration++;
        mainHandler.removeCallbacks(uiUpdater);
        uiUpdatePending = false;
        if (pingThread != null) {
            pingThread.interrupt();
            pingThread = null;
        }
    }

    private void savePanelState() {
        SharedPreferences.Editor editor =
                getSharedPreferences(PREFS, MODE_PRIVATE).edit();
        if (params != null) {
            editor.putInt(KEY_POS_X, params.x);
            editor.putInt(KEY_POS_Y, params.y);
        }
        editor.putBoolean(KEY_EXPANDED, expanded);
        editor.apply();
    }

    @Override
    public void onDestroy() {
        stopLoop();
        removeLineOverlay();
        removePanelOverlay();
        savePanelState();
        running = false;
        PingControl.requestTileUpdate(this);
        super.onDestroy();
    }

    /**
     * Geser panel; ketukan singkat membuka/menutup detail, sedangkan
     * tekan lama yang benar-benar diam menghentikan sesi. Tidak ada
     * tanda × atau zona berhenti terlihat di panel. Jangkar END:
     * menggeser ke kanan mengurangi params.x.
     */
    private final class DragTouchListener implements View.OnTouchListener {
        private int startX;
        private int startY;
        private float touchX;
        private float touchY;
        private float lastDxDp;
        private float lastDyDp;
        private long downTime;
        private boolean moved;
        private boolean longPressFired;

        private final Runnable longPressStop = new Runnable() {
            @Override
            public void run() {
                long elapsed = SystemClock.uptimeMillis() - downTime;
                if (PanelGesture.shouldFireLongPress(
                        elapsed, moved, lastDxDp, lastDyDp)) {
                    longPressFired = true;
                    stopSelf();
                }
            }
        };

        @Override
        public boolean onTouch(View v, MotionEvent event) {
            if (panel == null || params == null) return false;
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    startX = params.x;
                    startY = params.y;
                    touchX = event.getRawX();
                    touchY = event.getRawY();
                    lastDxDp = 0f;
                    lastDyDp = 0f;
                    downTime = event.getEventTime();
                    moved = false;
                    longPressFired = false;
                    mainHandler.removeCallbacks(longPressStop);
                    mainHandler.postDelayed(
                            longPressStop, PanelGesture.LONG_PRESS_MS);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    int dx = (int) (event.getRawX() - touchX);
                    int dy = (int) (event.getRawY() - touchY);
                    lastDxDp = dx / density;
                    lastDyDp = dy / density;
                    // Gerakan awal yang kecil pun membatalkan tekan lama,
                    // jadi memulai geseran perlahan tidak mematikan panel.
                    if (PanelGesture.cancelsLongPress(lastDxDp, lastDyDp)) {
                        mainHandler.removeCallbacks(longPressStop);
                    }
                    if (!moved && PanelGesture.isDrag(lastDxDp, lastDyDp)) {
                        moved = true;
                    }
                    // Kunci posisi hanya menahan koordinat panel. Gerakan
                    // jari tetap membatalkan ketuk/tekan lama seperti biasa,
                    // sedangkan ketuk diam dan tekan lama diam tetap jalan.
                    if (moved && PanelStyle.canDragPanel(panelLocked)) {
                        params.x = Math.max(-dp(16), startX - dx);
                        params.y = Math.max(0, startY + dy);
                        try {
                            windowManager.updateViewLayout(panel, params);
                        } catch (IllegalArgumentException ignored) {
                        }
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    mainHandler.removeCallbacks(longPressStop);
                    if (longPressFired) return true;
                    long elapsed = event.getEventTime() - downTime;
                    if (PanelGesture.isTap(elapsed, moved, longPressFired)) {
                        expanded = !expanded;
                        lastPanelText = "";
                        renderPanel(lastResult);
                        savePanelState();
                    } else if (moved && PanelStyle.canDragPanel(panelLocked)) {
                        savePanelState();
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    mainHandler.removeCallbacks(longPressStop);
                    return true;
                default:
                    return false;
            }
        }
    }

}
