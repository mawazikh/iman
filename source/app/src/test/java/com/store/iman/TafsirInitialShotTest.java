package com.store.iman;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;

/** شاشة المصحف المفسر زي ما بتفتح بالظبط: من غير تظليل والتفسير مخفي. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class TafsirInitialShotTest {

    private static final String DIR = System.getProperty("shot.dir", "/tmp/taf-init/");
    private static final int W = 1080, H = 1920;

    @Test
    public void initialScreen() throws Exception {
        QuranData.preload(RuntimeEnvironment.getApplication(), null);
        for (int k = 0; k < 200 && !QuranData.get().isLoaded(); k++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(30);
        }
        android.content.Intent in = new android.content.Intent(
                RuntimeEnvironment.getApplication(), TafsirActivity.class)
                .putExtra(TafsirActivity.EXTRA_PAGE, 1)
                .putExtra(TafsirActivity.EXTRA_SURAH, 1)
                .putExtra(TafsirActivity.EXTRA_AYAH, 1);
        TafsirActivity a = Robolectric.buildActivity(TafsirActivity.class, in).setup().get();
        for (int k = 0; k < 12; k++) Shadows.shadowOf(Looper.getMainLooper()).idle();
        View root = a.getWindow().getDecorView();
        for (int k = 0; k < 4; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
        Field pf = TafsirActivity.class.getDeclaredField("panel");
        pf.setAccessible(true);
        View panel = (View) pf.get(a);
        System.out.println("PANEL|height=" + (panel == null ? -1 : panel.getHeight())
                + "|visible=" + (panel != null && panel.getVisibility() == View.VISIBLE));
        Field plf = TafsirActivity.class.getDeclaredField("pageLayer");
        plf.setAccessible(true);
        View pl = (View) plf.get(a);
        int hl = 0;
        if (pl instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) pl;
            for (int i = 0; i < g.getChildCount(); i++) {
                String n = g.getChildAt(i).getClass().getSimpleName();
                if (n.toLowerCase().contains("highlight") || n.toLowerCase().contains("mark")) hl++;
            }
        }
        System.out.println("HIGHLIGHTVIEWS|" + hl);
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        File d = new File(DIR);
        if (!d.exists()) d.mkdirs();
        FileOutputStream o = new FileOutputStream(new File(d, "tafsir-initial.png"));
        b.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
        System.out.println("SHOT|tafsir-initial.png");
    }

    @Test
    public void panelOpenNoHighlight() throws Exception {
        QuranData.preload(RuntimeEnvironment.getApplication(), null);
        for (int k = 0; k < 200 && !QuranData.get().isLoaded(); k++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(30);
        }
        android.content.Intent in = new android.content.Intent(
                RuntimeEnvironment.getApplication(), TafsirActivity.class)
                .putExtra(TafsirActivity.EXTRA_PAGE, 1)
                .putExtra(TafsirActivity.EXTRA_SURAH, 1)
                .putExtra(TafsirActivity.EXTRA_AYAH, 1);
        TafsirActivity a = Robolectric.buildActivity(TafsirActivity.class, in).setup().get();
        for (int k = 0; k < 10; k++) Shadows.shadowOf(Looper.getMainLooper()).idle();
        // نفس مسار التطبيق اللي بيفتح اللوحة (الدوس بينده عليه) — بس من غير اختيار آية
        java.lang.reflect.Method m = TafsirActivity.class.getDeclaredMethod("openTafsir");
        m.setAccessible(true);
        m.invoke(a);
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(800));
        View root = a.getWindow().getDecorView();
        for (int k = 0; k < 4; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
        Field pf = TafsirActivity.class.getDeclaredField("panel");
        pf.setAccessible(true);
        View panel = (View) pf.get(a);
        Field kf = TafsirActivity.class.getDeclaredField("picked");
        kf.setAccessible(true);
        System.out.println("OPENPANEL|height=" + panel.getHeight() + "|picked=" + kf.get(a));
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        File d = new File(DIR);
        if (!d.exists()) d.mkdirs();
        FileOutputStream o = new FileOutputStream(new File(d, "tafsir-open-nohl.png"));
        b.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
        System.out.println("SHOT|tafsir-open-nohl.png");
    }

    private static View findText(View v, String t) {
        if (v instanceof android.widget.TextView
                && t.contentEquals(((android.widget.TextView) v).getText())) return v;
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View r = findText(g.getChildAt(i), t);
                if (r != null) return r;
            }
        }
        return null;
    }

    @Test
    public void closeButtonCollapsesPanel() throws Exception {
        QuranData.preload(RuntimeEnvironment.getApplication(), null);
        for (int k = 0; k < 200 && !QuranData.get().isLoaded(); k++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(30);
        }
        android.content.Intent in = new android.content.Intent(
                RuntimeEnvironment.getApplication(), TafsirActivity.class)
                .putExtra(TafsirActivity.EXTRA_PAGE, 1)
                .putExtra(TafsirActivity.EXTRA_SURAH, 1)
                .putExtra(TafsirActivity.EXTRA_AYAH, 1);
        TafsirActivity a = Robolectric.buildActivity(TafsirActivity.class, in).setup().get();
        for (int k = 0; k < 10; k++) Shadows.shadowOf(Looper.getMainLooper()).idle();
        java.lang.reflect.Method m = TafsirActivity.class.getDeclaredMethod("openTafsir");
        m.setAccessible(true);
        m.invoke(a);
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(800));
        View root = a.getWindow().getDecorView();
        for (int k = 0; k < 3; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
        Field pf = TafsirActivity.class.getDeclaredField("panel");
        pf.setAccessible(true);
        View panel = (View) pf.get(a);
        int openH = panel.getHeight();
        View close = findText(root, "\u00d7");
        System.out.println("CLOSE|found=" + (close != null) + "|openH=" + openH);
        if (close != null) close.performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(900));
        for (int k = 0; k < 3; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
        System.out.println("CLOSE|afterH=" + panel.getHeight());
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        File d = new File(DIR);
        if (!d.exists()) d.mkdirs();
        FileOutputStream o = new FileOutputStream(new File(d, "tafsir-after-close.png"));
        b.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
        System.out.println("SHOT|tafsir-after-close.png");
    }
}
