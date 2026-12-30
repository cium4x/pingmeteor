package com.fatkhur.bozz;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.View;

/**
 * Satu sampai dua puluh meteor hijau transparan yang tersebar merata
 * dan mengelilingi tepi area overlay searah jarum jam: atas kiri ke
 * kanan, kanan atas ke bawah, bawah kanan ke kiri, lalu kiri bawah ke
 * atas. Tepi atas berada tepat di bawah status
 * bar karena jendela overlay dibatasi bingkai dekor sistem. Relnya
 * hampir transparan penuh; hanya kepala hijau-putih terang dan ekor
 * gradasi yang terlihat sebagai tanda ping berhasil. OverlayService
 * menyembunyikan view ini sepenuhnya saat ping gagal/timeout. Animasi
 * dijadwalkan Handler sekitar 15 fps (bukan busy loop) dan berhenti
 * maju saat layar mati. View ini non-touchable dari sisi WindowManager,
 * jadi sentuhan tembus ke aplikasi di bawahnya.
 */
public class RunningLineView extends View {

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint segmentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint headPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF trackRect = new RectF();
    private final float[] startPoint = new float[3];
    private final float[] endPoint = new float[3];
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final PowerManager powerManager;
    private float phase = 0f;
    private float thicknessPx;
    private int meteorCount = PanelStyle.DEFAULT_METEOR_COUNT;
    private int meteorHue = PanelStyle.DEFAULT_METEOR_COLOR_HUE;
    private float meteorSaturation = 1f;
    private boolean lineShown = false;
    private boolean animating = false;
    // Strip tepi: view ini hanya jendela tipis di satu sisi layar,
    // tetapi menggambar keliling virtual penuh yang digeser offset,
    // jadi tengah layar tidak tertutup jendela overlay sama sekali.
    private float virtualWidth = 0f;
    private float virtualHeight = 0f;
    private float offsetX = 0f;
    private float offsetY = 0f;

    private final Runnable frame = new Runnable() {
        @Override
        public void run() {
            if (!animating) return;
            if (powerManager != null && !powerManager.isInteractive()) {
                // Layar mati: jangan gerakkan/redraw komet, cek lagi nanti.
                handler.postDelayed(this, 1000);
                return;
            }
            phase = PanelStyle.linePhaseAtTime(SystemClock.uptimeMillis());
            invalidate();
            handler.postDelayed(this, PanelStyle.LINE_FRAME_MS);
        }
    };

    public RunningLineView(Context context) {
        super(context);
        powerManager = (PowerManager) context.getSystemService(
                Context.POWER_SERVICE);
        thicknessPx = PanelStyle.DEFAULT_LINE_THICKNESS_DP
                * getResources().getDisplayMetrics().density;
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeJoin(Paint.Join.ROUND);
        segmentPaint.setStyle(Paint.Style.STROKE);
        segmentPaint.setStrokeCap(Paint.Cap.ROUND);
        segmentPaint.setStrokeJoin(Paint.Join.ROUND);
        headPaint.setStyle(Paint.Style.FILL);
        updateColorPaints();
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setVisibility(GONE);
    }

    /** Ketebalan komet dalam piksel; perubahan langsung digambar ulang. */
    public void setLineThicknessPx(float thicknessPx) {
        float safeThickness = Math.max(1f, thicknessPx);
        if (Math.abs(this.thicknessPx - safeThickness) < 0.01f) return;
        this.thicknessPx = safeThickness;
        invalidate();
    }

    /** Jumlah meteor 1..20; perubahan langsung digambar ulang. */
    public void setMeteorCount(int count) {
        int safeCount = PanelStyle.normalizeMeteorCount(count);
        if (meteorCount == safeCount) return;
        meteorCount = safeCount;
        invalidate();
    }

    public int getMeteorCount() {
        return meteorCount;
    }

    /** Atur bingkai virtual penuh + offset strip ini di dalamnya. */
    public void setStripFrame(float frameWidth, float frameHeight,
                              float stripOffsetX, float stripOffsetY) {
        virtualWidth = frameWidth;
        virtualHeight = frameHeight;
        offsetX = stripOffsetX;
        offsetY = stripOffsetY;
        invalidate();
    }

    /** Warna meteor dari preset/hue khusus; langsung digambar ulang. */
    public void setMeteorColor(int preset, int customHue) {
        int safeHue = PanelStyle.meteorColorHue(preset, customHue);
        float safeSaturation = PanelStyle.meteorColorSaturation(preset);
        if (meteorHue == safeHue
                && Math.abs(meteorSaturation - safeSaturation) < 0.001f) {
            return;
        }
        meteorHue = safeHue;
        meteorSaturation = safeSaturation;
        updateColorPaints();
        invalidate();
    }

    private void updateColorPaints() {
        int trackRgb = PanelStyle.meteorColorRgb(
                meteorHue, meteorSaturation, 0.55f);
        // Alpha sangat rendah: rel tidak tampak sebagai garis penuh.
        trackPaint.setColor(Color.argb(PanelStyle.LINE_TRACK_ALPHA,
                Color.red(trackRgb), Color.green(trackRgb),
                Color.blue(trackRgb)));
        int headRgb = PanelStyle.meteorColorRgb(
                meteorHue, meteorSaturation, 1f);
        headPaint.setColor(Color.argb(255,
                Color.red(headRgb), Color.green(headRgb),
                Color.blue(headRgb)));
    }

    /**
     * Tampilkan/sembunyikan komet mengikuti status ping. Saat tampil,
     * animasi berjalan; saat hilang, animasi berhenti dan tidak ada
     * sisa garis yang digambar.
     */
    public void setLineShown(boolean shown) {
        if (lineShown == shown) {
            if (shown) startAnimation();
            return;
        }
        lineShown = shown;
        setVisibility(shown ? VISIBLE : GONE);
        if (shown) {
            startAnimation();
            invalidate();
        } else {
            stopAnimation();
        }
    }

    public boolean isLineShown() {
        return lineShown;
    }

    public void startAnimation() {
        if (animating || !lineShown) return;
        animating = true;
        handler.removeCallbacks(frame);
        handler.postDelayed(frame, PanelStyle.LINE_FRAME_MS);
    }

    public void stopAnimation() {
        animating = false;
        handler.removeCallbacks(frame);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (lineShown) startAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopAnimation();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onSizeChanged(int width, int height,
                                 int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        // Rotasi/ukuran berubah: fase yang sama dipetakan ulang ke
        // keliling baru oleh PanelStyle saat frame berikutnya digambar.
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!lineShown) return;
        phase = PanelStyle.linePhaseAtTime(SystemClock.uptimeMillis());
        float width = virtualWidth > 0f ? virtualWidth : getWidth();
        float height = virtualHeight > 0f ? virtualHeight : getHeight();
        canvas.translate(-offsetX, -offsetY);
        if (width <= thicknessPx || height <= thicknessPx) return;

        float inset = thicknessPx / 2f;
        trackRect.set(inset, inset, width - inset, height - inset);
        trackPaint.setStrokeWidth(thicknessPx);
        canvas.drawRect(trackRect, trackPaint);

        float perimeter = PanelStyle.linePerimeterLength(
                width, height, thicknessPx);
        float cometLength = PanelStyle.lineCometLength(
                width, height, thicknessPx, meteorCount);
        if (perimeter <= 0f || cometLength <= 0f) return;

        segmentPaint.setStrokeWidth(thicknessPx);
        int segments = PanelStyle.meteorSegments(meteorCount);
        float headRadius = Math.max(thicknessPx * 0.72f, 1.5f);
        // Semua meteor memakai fase dasar yang sama dengan offset merata
        // i/jumlah, jadi mereka mengelilingi empat sisi bersama-sama
        // searah jarum jam tanpa saling menumpuk.
        for (int meteor = 0; meteor < meteorCount; meteor++) {
            float meteorPhase = PanelStyle.meteorPhase(
                    phase, meteor, meteorCount);
            float headDistance = PanelStyle.lineCometHeadDistance(
                    meteorPhase, width, height, thicknessPx);
            float tailDistance = headDistance - cometLength;
            for (int i = 0; i < segments; i++) {
                float startFraction = i / (float) segments;
                float endFraction = (i + 1) / (float) segments;
                float middleFraction = (startFraction + endFraction) / 2f;
                PanelStyle.linePerimeterPoint(
                        tailDistance + cometLength * startFraction,
                        width, height, thicknessPx, startPoint);
                PanelStyle.linePerimeterPoint(
                        tailDistance + cometLength * endFraction,
                        width, height, thicknessPx, endPoint);
                segmentPaint.setColor(cometColorAt(middleFraction));
                canvas.drawLine(startPoint[0], startPoint[1],
                        endPoint[0], endPoint[1], segmentPaint);
            }

            // Kepala kecil hijau-putih. Radiusnya hanya sedikit di atas
            // setengah ketebalan agar meteor tetap tipis, termasuk 2dp.
            PanelStyle.linePerimeterPoint(
                    headDistance, width, height, thicknessPx, endPoint);
            canvas.drawCircle(endPoint[0], endPoint[1],
                    headRadius, headPaint);
        }
    }

    /** Warna+alpha gradasi pada posisi relatif ekor (0) ke kepala (1). */
    private int cometColorAt(float relativePosition) {
        float position = Math.max(0f, Math.min(1f, relativePosition));
        int rgb = PanelStyle.meteorColorRgb(
                meteorHue, meteorSaturation, position);
        return Color.argb(PanelStyle.lineCometAlphaAt(position),
                Color.red(rgb), Color.green(rgb), Color.blue(rgb));
    }
}
