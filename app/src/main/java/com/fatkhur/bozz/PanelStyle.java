package com.fatkhur.bozz;

/**
 * Logika tampilan panel mikro PingMeteor, tanpa dependensi Android supaya bisa
 * diuji di JVM: ukuran panel, globe kecil berputar, transparansi latar,
 * status warna, dan teks ringkas satu baris ("66ms") tanpa kata metode
 * besar dan tanpa tanda ×.
 */
public final class PanelStyle {

    // Nilai 0/1/2 adalah nilai tersimpan sejak v1.0 dan tidak boleh
    // digeser, supaya pilihan pengguna lama tidak berubah setelah update.
    // Super Mikro memakai nilai baru 3, tetapi ditampilkan paling atas.
    public static final int SIZE_MIKRO = 0;
    public static final int SIZE_KECIL = 1;
    public static final int SIZE_NORMAL = 2;
    public static final int SIZE_SUPER_MIKRO = 3;
    public static final int DEFAULT_SIZE = SIZE_MIKRO;

    /** Urutan pilihan di UI, dari yang paling kecil. */
    public static final int[] SIZE_ORDER = {
            SIZE_SUPER_MIKRO, SIZE_MIKRO, SIZE_KECIL, SIZE_NORMAL};

    /** Pilihan kepekatan latar dalam persen. */
    public static final int[] ALPHA_PERCENTS = {55, 75, 90};
    public static final int DEFAULT_ALPHA_PERCENT = 75;

    // Globe berputar pelan dan hemat baterai: sekitar 15 fps, 6 derajat
    // per frame, satu putaran penuh kira-kira 4 detik. Tidak ada busy loop;
    // OverlayService/GlobeView menjadwalkan frame dengan Handler.
    public static final int GLOBE_FRAME_MS = 66;
    public static final int GLOBE_DEGREES_PER_FRAME = 6;

    // Meteor transparan mengelilingi tepi area overlay searah jarum
    // jam: atas kiri ke kanan, kanan atas ke bawah, bawah kanan ke kiri,
    // lalu kiri bawah ke atas. Rel hampir tidak terlihat, hanya kepala
    // terang dan ekor gradasi yang bergerak saat ping terakhir berhasil.
    // Animasi sekitar 15 fps, sama hematnya dengan globe.
    public static final int[] LINE_THICKNESS_DP = {2, 3, 4};
    // Bawaan paling kecil (2dp) sesuai permintaan Fatkhur, tetap terlihat.
    public static final int DEFAULT_LINE_THICKNESS_DP = 2;
    public static final boolean DEFAULT_LINE_ENABLED = true;
    /** Panel globe+ms aktif secara bawaan, sama seperti sebelum v1.8. */
    public static final boolean DEFAULT_PANEL_ENABLED = true;
    /** Posisi panel tidak terkunci secara bawaan, sama seperti lama. */
    public static final boolean DEFAULT_PANEL_LOCKED = false;
    /** Jumlah meteor yang bisa dipilih pengguna, tersebar merata. */
    public static final int MIN_METEOR_COUNT = 1;
    public static final int MAX_METEOR_COUNT = 20;
    public static final int DEFAULT_METEOR_COUNT = 1;
    /**
     * Warna meteor siap pakai. Indeks tersimpan 0..7 untuk preset dan
     * -1 untuk hue khusus dari geseran. Putih memakai saturasi 0.
     */
    public static final int METEOR_COLOR_CUSTOM = -1;
    public static final int DEFAULT_METEOR_COLOR_PRESET = 0;
    public static final int[] METEOR_COLOR_PRESET_HUES = {
            145, 185, 215, 270, 330, 30, 48, 0};
    public static final float[] METEOR_COLOR_PRESET_SATURATIONS = {
            1f, 1f, 1f, 1f, 1f, 1f, 1f, 0f};
    public static final int DEFAULT_METEOR_COLOR_HUE =
            METEOR_COLOR_PRESET_HUES[DEFAULT_METEOR_COLOR_PRESET];
    public static final int LINE_FRAME_MS = 66;
    /** Alpha rel latar: sangat rendah agar tidak tampak garis penuh. */
    public static final int LINE_TRACK_ALPHA = 8;
    /** Panjang ekor+kepala komet sebagai fraksi sisi terpanjang. */
    public static final float LINE_COMET_FRACTION = 0.34f;
    // Sisi keliling searah jarum jam, mulai dari tepi atas.
    public static final int LINE_SIDE_TOP = 0;
    public static final int LINE_SIDE_RIGHT = 1;
    public static final int LINE_SIDE_BOTTOM = 2;
    public static final int LINE_SIDE_LEFT = 3;
    /** Alias lama untuk lebar segmen/komet. */
    public static final float LINE_SEGMENT_FRACTION = LINE_COMET_FRACTION;
    /** Posisi gradasi dari ujung ekor (0) sampai kepala komet (1). */
    public static final float[] LINE_COMET_GRADIENT_POSITIONS = {
            0f, 0.45f, 0.72f, 0.90f, 0.97f, 1f};
    /** Alpha gradasi: ekor transparan, kepala hijau-putih paling terang. */
    public static final int[] LINE_COMET_ALPHAS = {
            0, 24, 82, 180, 248, 255};
    /**
     * Kemajuan fase per frame; satu putaran keliling penuh kira-kira
     * 15,7 detik pada 66ms/frame, proporsional dan tidak terlalu cepat.
     */
    public static final float LINE_PHASE_PER_FRAME = 0.0042f;
    /**
     * Alpha jendela overlay meteor. Android 12+ memblokir sentuhan yang
     * menembus jendela FLAG_NOT_TOUCHABLE bila opacity gabungannya di
     * atas 0,8 (untrusted touch), jadi alpha jendela dibatasi 0,8 dan
     * meteor digambar sebagai strip tepi tipis, bukan jendela
     * full-screen, agar tengah layar bebas overlay sama sekali.
     */
    public static final float OVERLAY_WINDOW_ALPHA = 0.8f;
    /** Batas opacity gabungan agar sentuhan tembus tidak diblokir. */
    public static final float MAX_OBSCURING_OPACITY = 0.8f;

    /** Opacity gabungan dua jendela overlay yang bertumpuk. */
    public static float combinedOpacity(float first, float second) {
        float a = Math.max(0f, Math.min(1f, first));
        float b = Math.max(0f, Math.min(1f, second));
        return 1f - (1f - a) * (1f - b);
    }

    /** Lebar strip tepi meteor (dp): cukup untuk kepala+glow tipis. */
    public static int meteorStripDp(int thicknessDp) {
        return normalizeLineThicknessDp(thicknessDp) * 4 + 8;
    }

    /**
     * Empat persegi strip tepi {x, y, lebar, tinggi} urutan atas, kanan,
     * bawah, kiri, yang men-tile bingkai TANPA tumpang tindih: strip
     * atas/bawah selebar bingkai dan memiliki sudutnya, strip kiri/kanan
     * hanya di antara keduanya. Tumpang tindih di sudut membuat glow,
     * rel, dan kepala tergambar dua kali sehingga tampak kotak/bracket
     * terang di sudut. Karena tiap strip menggambar keliling virtual
     * penuh yang ter-clip jendelanya sendiri, glow yang menyeberangi
     * batas strip tetap diteruskan strip tetangga dan menyambung mulus.
     * Dasar strip bawah tepat di dasar bingkai (di atas nav bar).
     */
    public static int[][] stripRects(int frameWidth, int frameHeight,
                                     int stripPx) {
        int width = Math.max(1, frameWidth);
        int height = Math.max(1, frameHeight);
        int strip = Math.max(1, Math.min(stripPx,
                Math.min(width, height) / 2));
        int sideHeight = Math.max(1, height - 2 * strip);
        return new int[][]{
                {0, 0, width, strip},
                {width - strip, strip, strip, sideHeight},
                {0, height - strip, width, strip},
                {0, strip, strip, sideHeight}};
    }

    /**
     * Bingkai meteor {x, y, lebar, tinggi} dalam koordinat layar FISIK:
     * mulai tepat di bawah status bar dan berakhir tepat di atas nav/
     * gesture bar. Ukuran masukan harus ukuran fisik layar penuh
     * (Display.getRealSize), BUKAN DisplayMetrics.heightPixels: metrik
     * itu sudah tinggi area pakai (tanpa status+nav bar), jadi
     * menguranginya lagi dengan tinggi kedua bar membuat bingkai
     * terlalu pendek dan strip bawah melintas di tengah-bawah layar
     * (bug screenshot 2026-12-30, strip bawah di ~87% layar).
     */
    public static int[] frameRect(int realWidth, int realHeight,
                                  int statusBarPx, int navBarPx) {
        int width = Math.max(1, realWidth);
        int status = Math.max(0, Math.min(statusBarPx, realHeight / 2));
        int nav = Math.max(0, Math.min(navBarPx, realHeight / 2));
        int height = Math.max(1, realHeight - status - nav);
        return new int[]{0, status, width, height};
    }

    /** Fase meteor dari jam sistem agar semua strip tetap sinkron. */
    public static float linePhaseAtTime(long uptimeMs) {
        double loopMs = LINE_FRAME_MS / (double) LINE_PHASE_PER_FRAME;
        double wrapped = (uptimeMs % (long) loopMs) / loopMs;
        return normalizeLinePhase((float) wrapped);
    }

    // Status warna globe.
    public static final int STATUS_INITIAL = 0;
    public static final int STATUS_FAST = 1;
    public static final int STATUS_MEDIUM = 2;
    public static final int STATUS_SLOW = 3;
    public static final int STATUS_FAILED = 4;

    private PanelStyle() {
    }

    public static int normalizeSize(int size) {
        if (size == SIZE_SUPER_MIKRO || size == SIZE_KECIL
                || size == SIZE_NORMAL) {
            return size;
        }
        return SIZE_MIKRO;
    }

    /** Nilai ukuran untuk posisi pilihan di UI. */
    public static int sizeAtPosition(int position) {
        if (position < 0 || position >= SIZE_ORDER.length) {
            return DEFAULT_SIZE;
        }
        return SIZE_ORDER[position];
    }

    /** Posisi UI untuk nilai ukuran tersimpan, termasuk nilai v1.0. */
    public static int positionForSize(int size) {
        int normalized = normalizeSize(size);
        for (int i = 0; i < SIZE_ORDER.length; i++) {
            if (SIZE_ORDER[i] == normalized) return i;
        }
        return positionForSize(DEFAULT_SIZE);
    }

    public static String sizeLabel(int size) {
        switch (normalizeSize(size)) {
            case SIZE_SUPER_MIKRO:
                return "Super Mikro";
            case SIZE_KECIL:
                return "Kecil";
            case SIZE_NORMAL:
                return "Normal";
            default:
                return "Mikro";
        }
    }

    /** Ukuran huruf baris utama dalam sp. */
    public static int textSp(int size) {
        switch (normalizeSize(size)) {
            case SIZE_SUPER_MIKRO:
                return 9;
            case SIZE_KECIL:
                return 13;
            case SIZE_NORMAL:
                return 15;
            default:
                return 11;
        }
    }

    /** Padding horizontal panel dalam dp. */
    public static int padHorizontalDp(int size) {
        switch (normalizeSize(size)) {
            case SIZE_SUPER_MIKRO:
                return 4;
            case SIZE_KECIL:
                return 9;
            case SIZE_NORMAL:
                return 11;
            default:
                return 7;
        }
    }

    /** Padding vertikal panel dalam dp (panel sengaja tipis). */
    public static int padVerticalDp(int size) {
        switch (normalizeSize(size)) {
            case SIZE_SUPER_MIKRO:
                return 1;
            case SIZE_KECIL:
                return 3;
            case SIZE_NORMAL:
                return 6;
            default:
                return 2;
        }
    }

    public static int cornerRadiusDp(int size) {
        switch (normalizeSize(size)) {
            case SIZE_SUPER_MIKRO:
                return 7;
            case SIZE_KECIL:
                return 11;
            case SIZE_NORMAL:
                return 15;
            default:
                return 10;
        }
    }

    /** Diameter globe dalam dp untuk tiap ukuran panel. */
    public static int globeDiameterDp(int size) {
        switch (normalizeSize(size)) {
            case SIZE_SUPER_MIKRO:
                return 10;
            case SIZE_KECIL:
                return 14;
            case SIZE_NORMAL:
                return 16;
            default:
                return 12;
        }
    }

    /** Jarak globe ke angka ms dalam dp. */
    public static int globeGapDp(int size) {
        return normalizeSize(size) == SIZE_SUPER_MIKRO ? 2 : 3;
    }

    /** Normalisasi sudut putaran ke rentang 0..359 derajat. */
    public static int normalizeAngle(int angleDegrees) {
        int angle = angleDegrees % 360;
        return angle < 0 ? angle + 360 : angle;
    }

    /** Majukan sudut globe sejumlah frame, tetap dalam 0..359. */
    public static int advanceAngle(int angleDegrees, int frames) {
        return normalizeAngle(angleDegrees
                + frames * GLOBE_DEGREES_PER_FRAME);
    }

    /**
     * Faktor lebar meridian pada sudut tertentu (0..1). Nilai berubah
     * mengikuti putaran sehingga garis meridian tampak bergerak.
     */
    public static float meridianRadiusFactor(int angleDegrees,
                                             int offsetDegrees) {
        double radians = Math.toRadians(angleDegrees + offsetDegrees);
        return (float) Math.abs(Math.cos(radians));
    }

    /** Status warna globe dari hasil ping terakhir. */
    public static int statusKind(PingEngine.Result result) {
        if (result == null) return STATUS_INITIAL;
        if (!result.success) return STATUS_FAILED;
        if (result.ms < 50) return STATUS_FAST;
        if (result.ms < 120) return STATUS_MEDIUM;
        return STATUS_SLOW;
    }

    /** Ketebalan garis yang diizinkan; nilai lain jatuh ke 2dp. */
    public static int normalizeLineThicknessDp(int thicknessDp) {
        for (int allowed : LINE_THICKNESS_DP) {
            if (allowed == thicknessDp) return thicknessDp;
        }
        return DEFAULT_LINE_THICKNESS_DP;
    }

    /** Jumlah meteor selalu dibatasi ke rentang pilihan 1..20. */
    public static int normalizeMeteorCount(int count) {
        if (count < MIN_METEOR_COUNT) return MIN_METEOR_COUNT;
        if (count > MAX_METEOR_COUNT) return MAX_METEOR_COUNT;
        return count;
    }

    /**
     * Meteor hanya tampil bila saklarnya aktif dan hasil ping terakhir
     * berhasil. Awal memeriksa (belum ada hasil) dan timeout/gagal
     * membuat semua meteor hilang sepenuhnya.
     */
    public static boolean lineVisible(boolean enabled,
                                      PingEngine.Result result) {
        return enabled && result != null && result.success;
    }

    /** Alias yang lebih jelas untuk saklar Meteor keliling. */
    public static boolean meteorVisible(boolean enabled,
                                        PingEngine.Result result) {
        return lineVisible(enabled, result);
    }

    /** Panel dan meteor independen; keduanya boleh mati bersamaan. */
    public static boolean anyVisualEnabled(boolean panelEnabled,
                                           boolean meteorEnabled) {
        return panelEnabled || meteorEnabled;
    }

    /**
     * Kunci hanya melarang perubahan posisi. Ketuk detail dan tekan
     * lama berhenti tetap ditangani PanelGesture seperti biasa.
     */
    public static boolean canDragPanel(boolean panelLocked) {
        return !panelLocked;
    }

    /**
     * Fase meteor ke-index dari count meteor. Offset i/count membuat
     * semua kepala tersebar merata di keliling dan bergerak bersama
     * searah jarum jam mengikuti fase dasar yang sama.
     */
    public static float meteorPhase(float basePhase, int index, int count) {
        int safeCount = normalizeMeteorCount(count);
        int safeIndex = Math.max(0, Math.min(safeCount - 1, index));
        return normalizeLinePhase(basePhase + safeIndex / (float) safeCount);
    }

    /** Jarak antar kepala meteor berurutan sepanjang keliling. */
    public static float meteorSpacing(float width, float height,
                                      float thickness, int count) {
        return linePerimeterLength(width, height, thickness)
                / normalizeMeteorCount(count);
    }

    /**
     * Jumlah segmen gambar per meteor. Dikurangi saat meteor banyak
     * agar total garis Canvas per frame tetap ringan pada 15 fps.
     */
    public static int meteorSegments(int count) {
        int safeCount = normalizeMeteorCount(count);
        if (safeCount <= 2) return 64;
        if (safeCount <= 5) return 40;
        if (safeCount <= 10) return 28;
        return 18;
    }

    /** Preset warna valid 0..7, atau -1 untuk hue khusus. */
    public static int normalizeMeteorColorPreset(int preset) {
        if (preset == METEOR_COLOR_CUSTOM) return preset;
        if (preset >= 0 && preset < METEOR_COLOR_PRESET_HUES.length) {
            return preset;
        }
        return DEFAULT_METEOR_COLOR_PRESET;
    }

    /** Hue khusus selalu dibungkus ke 0..359 derajat. */
    public static int normalizeMeteorHue(int hue) {
        int wrapped = hue % 360;
        return wrapped < 0 ? wrapped + 360 : wrapped;
    }

    /** Hue efektif: preset memakai hue preset, khusus memakai geseran. */
    public static int meteorColorHue(int preset, int customHue) {
        int safePreset = normalizeMeteorColorPreset(preset);
        if (safePreset == METEOR_COLOR_CUSTOM) {
            return normalizeMeteorHue(customHue);
        }
        return METEOR_COLOR_PRESET_HUES[safePreset];
    }

    /** Saturasi efektif; preset putih netral, warna lain penuh. */
    public static float meteorColorSaturation(int preset) {
        int safePreset = normalizeMeteorColorPreset(preset);
        if (safePreset == METEOR_COLOR_CUSTOM) return 1f;
        return METEOR_COLOR_PRESET_SATURATIONS[safePreset];
    }

    /**
     * Warna RGB meteor pada posisi ekor (0) sampai kepala (1).
     * Saturasi turun dan kecerahan naik menuju kepala, sehingga kepala
     * selalu lebih terang/keputihan dan ekor mengikuti hue pilihan.
     * Hasil dikemas 0xRRGGBB tanpa alpha; alpha gradasi terpisah.
     */
    public static int meteorColorRgb(int hue, float saturationScale,
                                     float relativePosition) {
        float position = Math.max(0f, Math.min(1f, relativePosition));
        float scale = Math.max(0f, Math.min(1f, saturationScale));
        float saturation = (0.98f + (0.12f - 0.98f) * position) * scale;
        float value = 0.75f + 0.25f * position;
        return hsvToRgb(normalizeMeteorHue(hue), saturation, value);
    }

    /** Konversi HSV sederhana tanpa dependensi Android, hasil 0xRRGGBB. */
    public static int hsvToRgb(int hue, float saturation, float value) {
        float h = normalizeMeteorHue(hue) / 60f;
        float s = Math.max(0f, Math.min(1f, saturation));
        float v = Math.max(0f, Math.min(1f, value));
        float chroma = v * s;
        float x = chroma * (1f - Math.abs(h % 2f - 1f));
        float match = v - chroma;
        float red;
        float green;
        float blue;
        if (h < 1f) {
            red = chroma; green = x; blue = 0f;
        } else if (h < 2f) {
            red = x; green = chroma; blue = 0f;
        } else if (h < 3f) {
            red = 0f; green = chroma; blue = x;
        } else if (h < 4f) {
            red = 0f; green = x; blue = chroma;
        } else if (h < 5f) {
            red = x; green = 0f; blue = chroma;
        } else {
            red = chroma; green = 0f; blue = x;
        }
        int r = Math.round((red + match) * 255f);
        int g = Math.round((green + match) * 255f);
        int b = Math.round((blue + match) * 255f);
        return (r << 16) | (g << 8) | b;
    }

    /** Normalisasi fase garis ke rentang 0..1 (1 dibungkus ke 0). */
    public static float normalizeLinePhase(float phase) {
        float wrapped = phase - (float) Math.floor(phase);
        return wrapped >= 1f ? 0f : wrapped;
    }

    /** Majukan fase garis sejumlah frame, tetap dalam 0..1. */
    public static float advanceLinePhase(float phase, int frames) {
        return normalizeLinePhase(phase + frames * LINE_PHASE_PER_FRAME);
    }

    /** Lebar garis tengah keliling setelah inset setengah ketebalan. */
    public static float linePerimeterInnerWidth(float width,
                                                float thickness) {
        return Math.max(0f, width - Math.max(0f, thickness));
    }

    /** Tinggi garis tengah keliling setelah inset setengah ketebalan. */
    public static float linePerimeterInnerHeight(float height,
                                                 float thickness) {
        return Math.max(0f, height - Math.max(0f, thickness));
    }

    /** Panjang keliling garis tengah empat sisi area overlay. */
    public static float linePerimeterLength(float width, float height,
                                            float thickness) {
        return 2f * (linePerimeterInnerWidth(width, thickness)
                + linePerimeterInnerHeight(height, thickness));
    }

    /**
     * Panjang kepala+ekor satu meteor: 34% sisi terpanjang, dibatasi
     * agar tidak mendominasi seluruh keliling pada layar yang hampir
     * persegi. Ini mempertahankan tampilan v1.7 untuk jumlah 1.
     */
    public static float lineCometLength(float width, float height,
                                        float thickness) {
        return lineCometLength(width, height, thickness,
                DEFAULT_METEOR_COUNT);
    }

    /**
     * Panjang kepala+ekor untuk count meteor. Saat meteor banyak, ekor
     * dipendekkan sampai paling banyak 72% jarak antar kepala, sehingga
     * selalu ada celah transparan dan keliling tidak menjadi garis penuh.
     */
    public static float lineCometLength(float width, float height,
                                        float thickness, int count) {
        float innerWidth = linePerimeterInnerWidth(width, thickness);
        float innerHeight = linePerimeterInnerHeight(height, thickness);
        float perimeter = linePerimeterLength(width, height, thickness);
        float length = LINE_COMET_FRACTION
                * Math.max(innerWidth, innerHeight);
        length = Math.min(length, perimeter * 0.45f);
        float maxForCount = meteorSpacing(width, height, thickness, count)
                * 0.72f;
        return Math.min(length, maxForCount);
    }

    /** Jarak kepala komet dari sudut kiri atas mengikuti fase 0..1. */
    public static float lineCometHeadDistance(float phase, float width,
                                              float height,
                                              float thickness) {
        return normalizeLinePhase(phase)
                * linePerimeterLength(width, height, thickness);
    }

    /**
     * Petakan jarak sepanjang keliling ke titik garis tengah dan sisinya.
     * Arahnya searah jarum jam: atas kiri ke kanan, kanan atas ke bawah,
     * bawah kanan ke kiri, kiri bawah ke atas. Jarak negatif/lebih dari
     * keliling dibungkus, sehingga ekor yang melewati sudut tetap halus.
     * Hasil ditulis ke out[0]=x, out[1]=y, out[2]=sisi.
     */
    public static void linePerimeterPoint(float distance, float width,
                                          float height, float thickness,
                                          float[] out) {
        float safeThickness = Math.max(0f, thickness);
        float left = safeThickness / 2f;
        float top = safeThickness / 2f;
        float innerWidth = linePerimeterInnerWidth(width, safeThickness);
        float innerHeight = linePerimeterInnerHeight(height, safeThickness);
        float right = left + innerWidth;
        float bottom = top + innerHeight;
        float perimeter = 2f * (innerWidth + innerHeight);
        if (perimeter <= 0f) {
            out[0] = left;
            out[1] = top;
            out[2] = LINE_SIDE_TOP;
            return;
        }
        float d = distance - (float) Math.floor(distance / perimeter)
                * perimeter;
        if (d >= perimeter) d = 0f;
        if (d < innerWidth) {
            out[0] = left + d;
            out[1] = top;
            out[2] = LINE_SIDE_TOP;
        } else if (d < innerWidth + innerHeight) {
            out[0] = right;
            out[1] = top + (d - innerWidth);
            out[2] = LINE_SIDE_RIGHT;
        } else if (d < innerWidth * 2f + innerHeight) {
            out[0] = right - (d - innerWidth - innerHeight);
            out[1] = bottom;
            out[2] = LINE_SIDE_BOTTOM;
        } else {
            out[0] = left;
            out[1] = bottom - (d - innerWidth * 2f - innerHeight);
            out[2] = LINE_SIDE_LEFT;
        }
    }

    /** Bentuk praktis linePerimeterPoint yang mengalokasikan hasil baru. */
    public static float[] linePerimeterPoint(float distance, float width,
                                             float height, float thickness) {
        float[] out = new float[3];
        linePerimeterPoint(distance, width, height, thickness, out);
        return out;
    }

    /**
     * Posisi ujung ekor komet sebagai fraksi lebar layar. Pada fase 0
     * komet baru masuk dari tepi kiri; pada fase mendekati 1 seluruh
     * ekor keluar di tepi kanan, lalu berulang dari kiri lagi.
     */
    public static float lineCometTailFraction(float phase) {
        return -LINE_COMET_FRACTION
                + normalizeLinePhase(phase) * (1f + LINE_COMET_FRACTION);
    }

    /** Posisi kepala komet (ujung kanan/terang) sebagai fraksi layar. */
    public static float lineCometHeadFraction(float phase) {
        return lineCometTailFraction(phase) + LINE_COMET_FRACTION;
    }

    /** Alias lama: posisi awal segmen = ujung ekor komet. */
    public static float lineSegmentStartFraction(float phase) {
        return lineCometTailFraction(phase);
    }

    /** Alias lama: posisi akhir segmen = kepala komet. */
    public static float lineSegmentEndFraction(float phase) {
        return lineCometHeadFraction(phase);
    }

    /**
     * Alpha komet pada posisi relatif 0 (ujung ekor) sampai 1 (kepala),
     * diinterpolasi halus dari titik gradasi. Hasil selalu naik menuju
     * kepala supaya ekor memudar dan kepala paling terang.
     */
    public static int lineCometAlphaAt(float relativePosition) {
        float position = Math.max(0f, Math.min(1f, relativePosition));
        for (int i = 1; i < LINE_COMET_GRADIENT_POSITIONS.length; i++) {
            float endPosition = LINE_COMET_GRADIENT_POSITIONS[i];
            if (position <= endPosition) {
                float startPosition = LINE_COMET_GRADIENT_POSITIONS[i - 1];
                float span = endPosition - startPosition;
                float fraction = span <= 0f ? 1f
                        : (position - startPosition) / span;
                int startAlpha = LINE_COMET_ALPHAS[i - 1];
                int endAlpha = LINE_COMET_ALPHAS[i];
                return Math.round(startAlpha
                        + (endAlpha - startAlpha) * fraction);
            }
        }
        return LINE_COMET_ALPHAS[LINE_COMET_ALPHAS.length - 1];
    }

    /**
     * Perkiraan lebar panel tertutup untuk teks angka saja (mis. "66ms")
     * ditambah globe, jarak, dan padding, dalam dp. Ini hanya estimasi
     * dokumentasi/test: lebar nyata mengikuti metrik font perangkat.
     * Globe 10dp pada Super Mikro menggantikan titik+spasi lama, jadi
     * panel "66ms" tetap kira-kira 44dp dan tidak membengkak.
     */
    public static int estimatedPanelWidthDp(int size, String displayText) {
        int length = displayText == null ? 0 : displayText.length();
        float textWidth = length * textSp(size) * 0.66f;
        return Math.round(textWidth + globeDiameterDp(size)
                + globeGapDp(size) + padHorizontalDp(size) * 2f);
    }

    /** Perkiraan tinggi panel tertutup dalam dp. */
    public static int estimatedPanelHeightDp(int size) {
        int textHeight = textSp(size) + padVerticalDp(size) * 2 + 3;
        int globeHeight = globeDiameterDp(size) + padVerticalDp(size) * 2;
        return Math.max(textHeight, globeHeight);
    }

    /** Skala huruf detail terhadap baris utama saat panel diketuk. */
    public static float detailScale(int size) {
        // Detail tetap terbaca walau baris utama super mikro/mikro:
        // 9sp x 1,15 dan 11sp x 1,0 sama-sama sekitar 10-11sp.
        int normalized = normalizeSize(size);
        if (normalized == SIZE_SUPER_MIKRO) return 1.15f;
        return normalized == SIZE_MIKRO ? 1.0f : 0.85f;
    }

    public static int normalizeAlphaPercent(int percent) {
        for (int allowed : ALPHA_PERCENTS) {
            if (allowed == percent) return percent;
        }
        return DEFAULT_ALPHA_PERCENT;
    }

    /** Persen kepekatan -> nilai alpha 0..255 untuk warna latar. */
    public static int alphaByte(int percent) {
        int p = normalizeAlphaPercent(percent);
        return Math.round(p * 255f / 100f);
    }

    /**
     * Teks ringkas satu baris tanpa globe (globe digambar Canvas
     * terpisah): mis. "94ms", "3.8ms", "timeout", "…".
     * Metode (ICMP/TCP) sengaja tidak ditampilkan di sini; ia tampil di
     * detail panel dan notifikasi agar tetap jujur.
     */
    public static String compactText(PingEngine.Result result) {
        if (result == null) return "…";
        if (result.success) {
            return PingEngine.formatMs(result.ms) + "ms";
        }
        return shortError(result.error);
    }

    /** Pesan gagal versi sangat pendek untuk panel mikro. */
    public static String shortError(String error) {
        if (error == null || error.isEmpty()) return "gagal";
        if ("timeout".equals(error)) return "timeout";
        if (error.contains("tidak dikenal")) return "host?";
        if (error.contains("tidak terjangkau")) return "putus";
        if (error.contains("ditolak") || error.contains("tidak tersedia")) {
            return "ICMP!";
        }
        if (error.contains("port")) return "port!";
        if (error.contains("dibatalkan")) return "…";
        return "gagal";
    }
}
