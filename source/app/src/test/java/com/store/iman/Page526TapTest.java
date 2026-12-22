package com.store.iman;

import static org.junit.Assert.assertNotNull;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * لمس حقيقي محاكى على صفحة ٥٢٦: بنبعت DOWN/UP على الشاشة عند مركز مستطيل آية
 * معروفة (من ملف المستطيلات نفسه) وبنقرا الآية اللي التطبيق اختارها.
 * ونطلع لقطة والتظليل على الآية اللي اللمس اختارها.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Page526TapTest {

    private static final int W = 1080, H = 1920;
    private static final String DIR = "/tmp/mushaf-tap/";

    private static void idle() { Shadows.shadowOf(Looper.getMainLooper()).idle(); }

    private static JSONObject pageRects() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        try (InputStream in = c.getAssets().open("mushaf_ayah_rects.json")) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) bo.write(b, 0, n);
            return new JSONObject(bo.toString("UTF-8")).getJSONObject("526");
        }
    }

    @Test
    public void taps() throws Exception {
        QuranData.preload(RuntimeEnvironment.getApplication(), new QuranData.Ready() {
            @Override public void onReady(boolean ok) { }
        });
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) { idle(); Thread.sleep(50); }

        Intent i = new Intent(RuntimeEnvironment.getApplication(), MushafActivity.class)
                .putExtra(MushafActivity.EXTRA_PAGE, 526);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle();

        Field imgF = MushafActivity.class.getDeclaredField("img");
        imgF.setAccessible(true);
        MushafActivity.PageView img = (MushafActivity.PageView) imgF.get(a);
        assertNotNull(img);
        for (int n = 0; n < 60; n++) { idle(); if (img.getPage() != null) break; Thread.sleep(200); }

        View root = a.getWindow().getDecorView();
        for (int k = 0; k < 6; k++) {
            idle();
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
        }
        Thread.sleep(400);
        idle();

        Field fOffX = MushafActivity.class.getDeclaredField("cropOffX"); fOffX.setAccessible(true);
        Field fOffY = MushafActivity.class.getDeclaredField("cropOffY"); fOffY.setAccessible(true);
        Field fCropW = MushafActivity.class.getDeclaredField("cropW"); fCropW.setAccessible(true);
        Field fCropH = MushafActivity.class.getDeclaredField("cropH"); fCropH.setAccessible(true);
        Field fLayer = MushafActivity.class.getDeclaredField("pageLayer"); fLayer.setAccessible(true);
        Field fPrefs = MushafActivity.class.getDeclaredField("prefs"); fPrefs.setAccessible(true);
        Field fPage = MushafActivity.class.getDeclaredField("page"); fPage.setAccessible(true);

        float offX = fOffX.getFloat(a), offY = fOffY.getFloat(a);
        int cropW = fCropW.getInt(a), cropH = fCropH.getInt(a);
        View pageLayer = (View) fLayer.get(a);
        Prefs prefs = (Prefs) fPrefs.get(a);
        int page = fPage.getInt(a);
        View outer = (View) pageLayer.getParent();
        System.out.println("GEOM page=" + page + " offX=" + offX + " offY=" + offY
                + " cropW=" + cropW + " cropH=" + cropH
                + " layerL=" + pageLayer.getLeft() + " layerT=" + pageLayer.getTop()
                + " outerW=" + outer.getWidth() + " outerH=" + outer.getHeight());

        JSONObject rects = pageRects();
        int ok = 0, bad = 0;
        String lastKey = null;
        for (String key : new String[]{"53:1", "53:4", "53:8", "53:13", "53:20", "53:26", "53:8"}) {
            JSONArray arr = rects.getJSONArray(key);
            JSONArray r = arr.getJSONArray(0);
            float cx = (float) ((r.getDouble(0) + r.getDouble(2)) / 2);
            float cy = (float) ((r.getDouble(1) + r.getDouble(3)) / 2);
            float sx = pageLayer.getLeft() + offX + cx * cropW;
            float sy = pageLayer.getTop() + offY + cy * cropH;
            long t = SystemClock.uptimeMillis();
            MotionEvent down = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, sx, sy, 0);
            MotionEvent up = MotionEvent.obtain(t, t + 40, MotionEvent.ACTION_UP, sx, sy, 0);
            outer.dispatchTouchEvent(down);
            outer.dispatchTouchEvent(up);
            down.recycle();
            up.recycle();
            idle();
            int gotS = prefs.getQuranSurah(), gotA = prefs.getQuranAyah();
            String got = gotS + ":" + gotA;
            boolean hit = got.equals(key);
            if (hit) ok++; else bad++;
            lastKey = got;
            System.out.println("TAP want=" + key + " at=(" + Math.round(sx) + "," + Math.round(sy)
                    + ") got=" + got + " " + (hit ? "OK" : "MISMATCH"));
        }
        System.out.println("TAPSUMMARY ok=" + ok + " bad=" + bad + " last=" + lastKey);

        // التظليل على الآية اللي اللمس اختارها فعلاً
        QuranData.Reciter rec = QuranData.get().reciter("Alafasy_128kbps");
        QuranPlaybackService.active = true;
        QuranPlaybackService.playing = true;
        QuranPlaybackService.surahNo = prefs.getQuranSurah();
        QuranPlaybackService.ayahNo = prefs.getQuranAyah();
        QuranPlaybackService.surahName = rec != null ? "النجم" : "النجم";
        QuranPlaybackService.reciterName = rec != null ? rec.name : "مشاري راشد العفاسي";
        Method upd = MushafActivity.class.getDeclaredMethod("updateHighlight");
        upd.setAccessible(true);
        upd.invoke(a);
        Method ref = MushafActivity.class.getDeclaredMethod("refreshPlayer");
        ref.setAccessible(true);
        ref.invoke(a);
        idle();
        Thread.sleep(300);
        idle();
        for (int k = 0; k < 4; k++) {
            idle();
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
        }
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File(DIR);
        if (!dir.exists()) dir.mkdirs();
        File f = new File(dir, "p526-tap.png");
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        System.out.println("SHOT " + f.getAbsolutePath());
        QuranPlaybackService.active = false;
        QuranPlaybackService.playing = false;
        a.finish();
    }
}
