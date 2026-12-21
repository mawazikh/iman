package com.store.iman;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;

/**
 * خلفية شاشة الأذان الافتراضية لما مفيش صورة في assets/adhan_bg:
 * تدرّج داكن + نمط زخرفي بسيط (نجوم ثمانية باهتة).
 */
public class AdhanBackdrop extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private LinearGradient gradient;

    public AdhanBackdrop(Context context) {
        super(context);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        gradient = new LinearGradient(0, 0, 0, Math.max(1, h),
                0xFF10233A, 0xFF06101B, Shader.TileMode.CLAMP);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (gradient != null) {
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(gradient);
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(null);
        }

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1f));
        paint.setColor(0x1FFFFFFF);
        float step = dp(54f);
        for (float y = step / 2f; y < h; y += step) {
            for (float x = step / 2f; x < w; x += step) {
                star(canvas, x, y, step * 0.26f);
            }
        }
    }

    /** نجمة ثمانية بخطوط رفيعة. */
    private void star(Canvas canvas, float cx, float cy, float r) {
        Path path = new Path();
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * i / 4.0;
            float px = cx + (float) Math.cos(a) * r;
            float py = cy + (float) Math.sin(a) * r;
            if (i == 0) path.moveTo(px, py);
            else path.lineTo(px, py);
        }
        path.close();
        canvas.drawPath(path, paint);
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }
}
