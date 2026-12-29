package com.fatkhur.bozz;

/**
 * Aturan gestur panel PingMeteor, tanpa dependensi Android supaya bisa diuji
 * di JVM. Ketuk singkat membuka/menutup detail, geser memindah panel,
 * dan tekan lama yang benar-benar diam menghentikan sesi.
 */
public final class PanelGesture {

    /** Ketukan harus selesai sebelum batas ini agar dianggap tap. */
    public static final long TAP_MAX_MS = 400L;

    /** Tekan lama sengaja lebih lama dari tap agar tidak mudah salah picu. */
    public static final long LONG_PRESS_MS = 800L;

    /** Gerakan melewati ambang ini mulai dianggap drag. */
    public static final float DRAG_SLOP_DP = 5f;

    /**
     * Gerakan kecil melewati ambang ini sudah membatalkan tekan lama,
     * walaupun belum cukup jauh untuk mulai menggeser panel. Ini memberi
     * ruang aman saat pengguna baru mulai menggeser perlahan.
     */
    public static final float LONG_PRESS_SLOP_DP = 3f;

    private PanelGesture() {
    }

    public static boolean isDrag(float dxDp, float dyDp) {
        return Math.abs(dxDp) > DRAG_SLOP_DP
                || Math.abs(dyDp) > DRAG_SLOP_DP;
    }

    public static boolean cancelsLongPress(float dxDp, float dyDp) {
        return Math.abs(dxDp) > LONG_PRESS_SLOP_DP
                || Math.abs(dyDp) > LONG_PRESS_SLOP_DP;
    }

    public static boolean shouldFireLongPress(long elapsedMs, boolean moved,
                                              float dxDp, float dyDp) {
        return elapsedMs >= LONG_PRESS_MS
                && !moved
                && !cancelsLongPress(dxDp, dyDp);
    }

    public static boolean isTap(long elapsedMs, boolean moved,
                                boolean longPressFired) {
        return elapsedMs < TAP_MAX_MS && !moved && !longPressFired;
    }
}
