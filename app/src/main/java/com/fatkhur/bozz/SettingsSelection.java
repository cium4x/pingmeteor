package com.fatkhur.bozz;

/**
 * Logika pilihan pengaturan halaman utama PingMeteor, tanpa dependensi Android
 * supaya bisa diuji di JVM: target cepat, mode, interval, dan label
 * ringkas untuk chip pilihan.
 */
public final class SettingsSelection {

    public static final String[] PRESET_TARGETS = {
            "8.8.8.8", "1.1.1.1", "google.com"};
    public static final int[] INTERVALS_MS = {1000, 2000, 5000};
    public static final String[] MODE_VALUES = {
            PingEngine.MODE_AUTO, PingEngine.MODE_ICMP, PingEngine.MODE_TCP};
    public static final String[] MODE_SHORT_LABELS = {
            "Otomatis", "ICMP", "TCP"};

    private SettingsSelection() {
    }

    /** Indeks chip target cepat yang cocok, atau -1 bila target manual. */
    public static int presetIndex(String target) {
        if (target == null) return -1;
        String trimmed = target.trim();
        for (int i = 0; i < PRESET_TARGETS.length; i++) {
            if (PRESET_TARGETS[i].equalsIgnoreCase(trimmed)) return i;
        }
        return -1;
    }

    /** Indeks chip interval; nilai tak dikenal jatuh ke 2 detik. */
    public static int intervalIndex(int intervalMs) {
        for (int i = 0; i < INTERVALS_MS.length; i++) {
            if (INTERVALS_MS[i] == intervalMs) return i;
        }
        return 1;
    }

    public static int intervalAt(int index) {
        if (index < 0 || index >= INTERVALS_MS.length) {
            return 2000; // sama dengan OverlayService.DEFAULT_INTERVAL_MS
        }
        return INTERVALS_MS[index];
    }

    public static String intervalLabel(int intervalMs) {
        return (intervalMs / 1000) + " detik";
    }

    /** Indeks chip mode; nilai tak dikenal jatuh ke Otomatis. */
    public static int modeIndex(String mode) {
        String normalized = PingEngine.normalizeMode(mode);
        for (int i = 0; i < MODE_VALUES.length; i++) {
            if (MODE_VALUES[i].equals(normalized)) return i;
        }
        return 0;
    }

    public static String modeAt(int index) {
        if (index < 0 || index >= MODE_VALUES.length) {
            return PingEngine.MODE_AUTO;
        }
        return MODE_VALUES[index];
    }

    /** Indeks chip kepekatan; nilai tak dikenal jatuh ke 75%. */
    public static int alphaIndex(int percent) {
        for (int i = 0; i < PanelStyle.ALPHA_PERCENTS.length; i++) {
            if (PanelStyle.ALPHA_PERCENTS[i] == percent) return i;
        }
        return 1;
    }

    public static int alphaAt(int index) {
        if (index < 0 || index >= PanelStyle.ALPHA_PERCENTS.length) {
            return PanelStyle.DEFAULT_ALPHA_PERCENT;
        }
        return PanelStyle.ALPHA_PERCENTS[index];
    }

    /** Indeks chip ketebalan garis; nilai tak dikenal jatuh ke 2dp. */
    public static int lineThicknessIndex(int thicknessDp) {
        for (int i = 0; i < PanelStyle.LINE_THICKNESS_DP.length; i++) {
            if (PanelStyle.LINE_THICKNESS_DP[i] == thicknessDp) return i;
        }
        return 0;
    }

    public static int lineThicknessAt(int index) {
        if (index < 0 || index >= PanelStyle.LINE_THICKNESS_DP.length) {
            return PanelStyle.DEFAULT_LINE_THICKNESS_DP;
        }
        return PanelStyle.LINE_THICKNESS_DP[index];
    }

    public static String lineThicknessLabel(int thicknessDp) {
        return PanelStyle.normalizeLineThicknessDp(thicknessDp) + " dp";
    }

    /** Jumlah meteor dari posisi slider 0..19 menjadi nilai 1..20. */
    public static int meteorCountAtProgress(int progress) {
        return PanelStyle.normalizeMeteorCount(progress + 1);
    }

    /** Posisi slider 0..19 untuk jumlah meteor tersimpan. */
    public static int meteorProgressForCount(int count) {
        return PanelStyle.normalizeMeteorCount(count) - 1;
    }

    /** Naik/turunkan jumlah meteor dengan stepper, tetap dalam 1..20. */
    public static int stepMeteorCount(int count, int delta) {
        return PanelStyle.normalizeMeteorCount(count + delta);
    }

    public static String meteorCountLabel(int count) {
        return PanelStyle.normalizeMeteorCount(count) + " meteor";
    }

    public static final String[] METEOR_COLOR_LABELS = {
            "Hijau", "Toska", "Biru", "Ungu",
            "Pink", "Oranye", "Emas", "Putih"};

    public static String meteorColorLabel(int preset) {
        int safePreset = PanelStyle.normalizeMeteorColorPreset(preset);
        if (safePreset == PanelStyle.METEOR_COLOR_CUSTOM) {
            return "Khusus";
        }
        return METEOR_COLOR_LABELS[safePreset];
    }

    public static String meteorHueLabel(int hue) {
        return "Warna khusus: "
                + PanelStyle.normalizeMeteorHue(hue) + "°";
    }

    /** Label chip ukuran; Super Mikro ditandai paling kecil. */
    public static String sizeChipLabel(int size) {
        if (PanelStyle.normalizeSize(size) == PanelStyle.SIZE_SUPER_MIKRO) {
            return "Super Mikro";
        }
        return PanelStyle.sizeLabel(size);
    }
}
