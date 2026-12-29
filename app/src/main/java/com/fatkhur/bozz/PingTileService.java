package com.fatkhur.bozz;

import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** Tile Quick Settings untuk menyalakan/mematikan PingMeteor tanpa membuka UI. */
public class PingTileService extends TileService {

    @Override
    public void onTileAdded() {
        super.onTileAdded();
        updateTile();
    }

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTile();
    }

    @Override
    public void onClick() {
        super.onClick();
        if (OverlayService.running) {
            PingControl.stop(this);
            updateTile(false);
            return;
        }
        if (!Settings.canDrawOverlays(this)) {
            openAppForPermission();
            updateTile(false);
            return;
        }
        if (!PingControl.hasVisualEnabled(this)) {
            openApp();
            updateTile(false);
            return;
        }
        boolean started = PingControl.start(this);
        updateTile(started);
        if (!started) {
            openAppForPermission();
        }
    }

    private void updateTile() {
        updateTile(OverlayService.running);
    }

    private void updateTile(boolean running) {
        Tile tile = getQsTile();
        if (tile == null) return;
        boolean overlayGranted = Settings.canDrawOverlays(this);
        tile.setLabel("PingMeteor");
        tile.setState(running ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        if (Build.VERSION.SDK_INT >= 29) {
            String subtitle;
            if (running && OverlayService.currentPanelEnabled
                    && OverlayService.currentMeteorEnabled) {
                subtitle = "Panel + " + OverlayService.currentMeteorCount
                        + " meteor";
            } else if (running && OverlayService.currentPanelEnabled) {
                subtitle = "Panel jalan";
            } else if (running && OverlayService.currentMeteorEnabled) {
                subtitle = OverlayService.currentMeteorCount
                        + " meteor jalan";
            } else if (running) {
                subtitle = "Siap, visual mati";
            } else if (!overlayGranted) {
                subtitle = "Perlu izin overlay";
            } else if (!PingControl.hasVisualEnabled(this)) {
                subtitle = "Pilih panel/meteor";
            } else {
                subtitle = "PingMeteor mati";
            }
            tile.setSubtitle(subtitle);
        }
        tile.updateTile();
    }

    private void openAppForPermission() {
        openApp(true);
    }

    private void openApp() {
        openApp(false);
    }

    private void openApp(boolean forPermission) {
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if (forPermission) {
            intent.putExtra(PingControl.EXTRA_OPEN_OVERLAY_SETTINGS, true);
        }
        if (Build.VERSION.SDK_INT >= 34) {
            PendingIntent pendingIntent = PendingIntent.getActivity(
                    this, 3, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT
                            | PendingIntent.FLAG_IMMUTABLE);
            startActivityAndCollapse(pendingIntent);
        } else {
            startActivityAndCollapse(intent);
        }
    }
}
