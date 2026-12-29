package com.fatkhur.bozz;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.provider.Settings;
import android.service.quicksettings.TileService;

/** Titik kontrol bersama untuk UI, receiver boot/update, dan tile QS. */
public final class PingControl {

    public static final String EXTRA_OPEN_OVERLAY_SETTINGS =
            "open_overlay_settings";

    private static final int PERMISSION_NOTIF_ID = 1002;
    private static final String PERMISSION_CHANNEL_ID = "bozz_permission";

    private PingControl() {
    }

    public static boolean isAutoEnabled(Context context) {
        return prefs(context).getBoolean(OverlayService.KEY_AUTO_START, true);
    }

    public static void setAutoEnabled(Context context, boolean enabled) {
        prefs(context).edit()
                .putBoolean(OverlayService.KEY_AUTO_START, enabled)
                .apply();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(OverlayService.PREFS,
                Context.MODE_PRIVATE);
    }

    /** Panel dan meteor independen; start baru perlu salah satu aktif. */
    public static boolean hasVisualEnabled(Context context) {
        SharedPreferences prefs = prefs(context);
        boolean panelEnabled = prefs.getBoolean(
                OverlayService.KEY_PANEL_ENABLED,
                PanelStyle.DEFAULT_PANEL_ENABLED);
        boolean meteorEnabled = prefs.getBoolean(
                OverlayService.KEY_LINE_ENABLED,
                PanelStyle.DEFAULT_LINE_ENABLED);
        return PanelStyle.anyVisualEnabled(panelEnabled, meteorEnabled);
    }

    /** Mulai PingMeteor memakai target/interval/mode/visual tersimpan. */
    public static boolean start(Context context) {
        if (!Settings.canDrawOverlays(context)
                || !hasVisualEnabled(context)) {
            return false;
        }
        Intent intent = new Intent(context, OverlayService.class);
        intent.setAction(OverlayService.ACTION_START);
        try {
            context.startForegroundService(intent);
            return true;
        } catch (RuntimeException e) {
            // Mis. ColorOS menolak start dari latar: jangan crash.
            return false;
        }
    }

    /** Hentikan sesi sekarang saja; saklar otomatis tidak diubah. */
    public static void stop(Context context) {
        context.stopService(new Intent(context, OverlayService.class));
        requestTileUpdate(context);
    }

    public static void handleAutoEvent(Context context, String action) {
        if (!hasVisualEnabled(context)) {
            // Panel dan meteor sama-sama mati: jangan hidupkan service
            // tak terlihat dan jangan ganggu dengan notifikasi izin.
            return;
        }
        AutoStartPolicy.Decision decision = AutoStartPolicy.decideForEvent(
                action, isAutoEnabled(context),
                Settings.canDrawOverlays(context));
        if (decision == AutoStartPolicy.Decision.START) {
            if (!start(context)) {
                notifyPermissionNeeded(context);
            }
        } else if (decision == AutoStartPolicy.Decision.NOTIFY_PERMISSION) {
            notifyPermissionNeeded(context);
        }
    }

    public static void notifyPermissionNeeded(Context context) {
        NotificationManager nm = (NotificationManager)
                context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (nm.getNotificationChannel(PERMISSION_CHANNEL_ID) == null) {
            NotificationChannel channel = new NotificationChannel(
                    PERMISSION_CHANNEL_ID, "Izin PingMeteor otomatis",
                    NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription(
                    "Pengingat sekali untuk mengaktifkan panel ping otomatis");
            channel.setShowBadge(false);
            nm.createNotificationChannel(channel);
        }

        Intent openIntent = new Intent(context, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        openIntent.putExtra(EXTRA_OPEN_OVERLAY_SETTINGS, true);
        PendingIntent openPi = PendingIntent.getActivity(
                context, 2, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE);

        Notification notification = new Notification.Builder(
                context, PERMISSION_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("PingMeteor otomatis belum aktif")
                .setContentText("Ketuk untuk memberi izin tampil di atas aplikasi lain")
                .setContentIntent(openPi)
                .setAutoCancel(true)
                .build();
        try {
            nm.notify(PERMISSION_NOTIF_ID, notification);
        } catch (RuntimeException ignored) {
            // Izin notifikasi belum ada: diam saja, UI tetap bisa dibuka manual.
        }
    }

    public static void requestTileUpdate(Context context) {
        try {
            TileService.requestListeningState(context,
                    new ComponentName(context, PingTileService.class));
        } catch (RuntimeException ignored) {
        }
    }
}
