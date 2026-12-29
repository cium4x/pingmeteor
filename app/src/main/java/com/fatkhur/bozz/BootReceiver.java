package com.fatkhur.bozz;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Menyalakan panel setelah boot/update bila saklar otomatis aktif. */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        try {
            PingControl.handleAutoEvent(context, intent.getAction());
        } catch (RuntimeException ignored) {
            // Receiver tidak boleh membuat aplikasi crash saat HP menyala.
        }
    }
}
