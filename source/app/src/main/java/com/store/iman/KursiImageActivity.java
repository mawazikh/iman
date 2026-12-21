package com.store.iman;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;

import java.io.InputStream;

/** صفحة الكرسي من صورة المرجع نفسها (بعد شيل شريط السورة) — شاشة إثبات. */
public class KursiImageActivity extends Activity {

    static class PageView extends View {
        Bitmap bm;
        int targetW = 860;
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);

        PageView(Context c) {
            super(c);
            try {
                InputStream in = c.getAssets().open("mushaf_mumtaz/kursi_ref.png");
                bm = BitmapFactory.decodeStream(in);
                in.close();
            } catch (Exception ignored) {
            }
        }

        Paint frame = new Paint(Paint.ANTI_ALIAS_FLAG);

        @Override
        protected void onDraw(Canvas cv) {
            cv.drawColor(Color.rgb(14, 43, 38));
            if (bm == null) return;
            int w = bm.getWidth();
            int h = bm.getHeight();
            int l = (getWidth() - w) / 2;
            int t = (getHeight() - h) / 2;
            cv.drawBitmap(bm, l, t, p);
            // إطار المصحف الذهبي زي صفحات المطبوعة: ٣ بكسل على الأربع جهات
            frame.setStyle(Paint.Style.STROKE);
            frame.setStrokeWidth(3f);
            frame.setColor(Color.rgb(201, 164, 92));
            cv.drawRect(l - 1.5f, t - 1.5f, l + w + 1.5f, t + h + 1.5f, frame);
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        setTheme(android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(b);
        getWindow().setFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN,
                android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
        FrameLayout root = new FrameLayout(this);
        PageView pv = new PageView(this);
        root.addView(pv, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);
    }
}
