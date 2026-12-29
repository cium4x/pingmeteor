package com.fatkhur.bozz;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.view.View;

/**
 * Globe kecil orisinal yang digambar Canvas dan berputar pelan.
 * Garis meridian berubah lebar mengikuti sudut, ditambah penanda kecil
 * yang bergerak di ekuator, sehingga putarannya terlihat walau ukurannya
 * hanya sekitar 10dp pada Super Mikro. Animasi dijadwalkan Handler
 * sekitar 15 fps (bukan busy loop) dan berhenti maju saat layar mati.
 */
public class GlobeView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final PowerManager powerManager;
    private int color = Color.rgb(158, 158, 158);
    private int angleDegrees = 0;
    private boolean animating = false;

    private final Runnable frame = new Runnable() {
        @Override
        public void run() {
            if (!animating) return;
            if (powerManager != null && !powerManager.isInteractive()) {
                // Layar mati: jangan putar/globe redraw, cek lagi nanti.
                handler.postDelayed(this, 1000);
                return;
            }
            angleDegrees = PanelStyle.advanceAngle(angleDegrees, 1);
            invalidate();
            handler.postDelayed(this, PanelStyle.GLOBE_FRAME_MS);
        }
    };

    public GlobeView(Context context) {
        super(context);
        powerManager = (PowerManager) context.getSystemService(
                Context.POWER_SERVICE);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    public void setGlobeColor(int newColor) {
        if (color != newColor) {
            color = newColor;
            invalidate();
        }
    }

    public void startAnimation() {
        if (animating) return;
        animating = true;
        handler.removeCallbacks(frame);
        handler.postDelayed(frame, PanelStyle.GLOBE_FRAME_MS);
    }

    public void stopAnimation() {
        animating = false;
        handler.removeCallbacks(frame);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopAnimation();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float width = getWidth();
        float height = getHeight();
        if (width <= 0 || height <= 0) return;
        float density = getResources().getDisplayMetrics().density;
        float stroke = Math.max(1f, density * 0.9f);
        float radius = Math.min(width, height) / 2f - stroke;
        if (radius <= 1f) return;
        float cx = width / 2f;
        float cy = height / 2f;

        paint.setColor(color);
        paint.setStrokeWidth(stroke);
        paint.setStyle(Paint.Style.STROKE);

        // Lingkaran luar globe.
        canvas.drawCircle(cx, cy, radius, paint);

        // Ekuator.
        oval.set(cx - radius, cy - radius * 0.34f,
                cx + radius, cy + radius * 0.34f);
        canvas.drawOval(oval, paint);

        // Tiga meridian; lebarnya berubah mengikuti sudut putaran.
        int[] offsets = {0, 60, 120};
        for (int offset : offsets) {
            float rx = radius * Math.max(0.08f,
                    PanelStyle.meridianRadiusFactor(angleDegrees, offset));
            oval.set(cx - rx, cy - radius, cx + rx, cy + radius);
            canvas.drawOval(oval, paint);
        }

        // Penanda kecil bergerak mengelilingi ekuator agar arah putaran
        // jelas terlihat pada ukuran sangat kecil.
        double radians = Math.toRadians(angleDegrees);
        float markerX = cx + radius * (float) Math.sin(radians);
        float markerY = cy + radius * 0.34f * (float) Math.cos(radians);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(markerX, markerY,
                Math.max(1.2f, radius * 0.16f), paint);
        paint.setStyle(Paint.Style.STROKE);
    }
}
