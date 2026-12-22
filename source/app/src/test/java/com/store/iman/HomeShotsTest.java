package com.store.iman;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.ScrollView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** لقطة الرئيسية + تأكيد إن المربعات اللي اتشالت مش موجودة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class HomeShotsTest {

    private static final String DIR = "/tmp/home-shots/";
    private static final int W = 1080, H = 1920;

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.runUiThreadTasksIncludingDelayedTasks();
        sl.idle();
    }

    private static ScrollView findScroll(View v) {
        if (v instanceof ScrollView) return (ScrollView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                ScrollView r = findScroll(g.getChildAt(i));
                if (r != null) return r;
            }
        }
        return null;
    }

    private static void saveTall(View root, String name) throws Exception {
        int th = 2700;
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(th, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, th);
        ScrollView sv = findScroll(root);
        if (sv != null && sv.getChildCount() > 0) {
            int inner = sv.getChildAt(0).getHeight();
            if (inner > 0) {
                th = root.getHeight() - sv.getHeight() + inner + 40;
                root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(th, View.MeasureSpec.EXACTLY));
                root.layout(0, 0, W, th);
            }
        }
        Bitmap bmp = Bitmap.createBitmap(W, th, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }

    private static void save(View root, String name) throws Exception {
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }

    private static void collectTexts(View v, List<String> out) {
        if (v instanceof TextView) {
            CharSequence t = ((TextView) v).getText();
            if (t != null) out.add(t.toString());
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectTexts(g.getChildAt(i), out);
        }
    }

    @Test
    public void homeHasNoRemovedSquares() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle(400);
        // بيانات المصحف في بيئة الرندر: من غيرها الكارت بيفضل من غير آية
        QuranData.preload(a, null);
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            idle(50);
            Thread.sleep(20);
        }
        idle(600);
        save(a.getWindow().getDecorView(), "home.png");
        saveTall(a.getWindow().getDecorView(), "home-full.png");

        List<String> texts = new ArrayList<String>();
        collectTexts(a.getWindow().getDecorView(), texts);
        String all = texts.toString();
        assertFalse("ودجت المواقيت اتشال — " + all, all.contains("ودجت المواقيت"));
        assertFalse("تتبع الصلوات اتشال — " + all, all.contains("تتبع الصلوات"));
        assertFalse("مشاركة كصورة اتشالت — " + all, all.contains("مشاركة كصورة"));
        assertFalse("مربع الموقع اتشال — " + all, texts.contains("الموقع"));
        assertTrue("الرئيسية فيها محتوى", texts.size() > 5);

        // الودجت نفسه مش مسجل، فمش هيبان في قائمة ودجتس اللانشر.
        Context c = RuntimeEnvironment.getApplication();
        Intent probe = new Intent("android.appwidget.action.APPWIDGET_UPDATE");
        List<ResolveInfo> hits = c.getPackageManager().queryBroadcastReceivers(probe, 0);
        boolean widgetStillThere = false;
        for (ResolveInfo ri : hits) {
            if (ri.activityInfo != null && ri.activityInfo.name != null
                    && ri.activityInfo.name.contains("TimesWidgetProvider")) widgetStillThere = true;
        }
        assertFalse("ودجت المواقيت لسه متسجل في المانيفست", widgetStillThere);
    }

    @Test
    public void quranSectionShotA() throws Exception {
        QuranHomeActivity q = Robolectric.buildActivity(QuranHomeActivity.class).setup().get();
        idle(500);
        save(q.getWindow().getDecorView(), "quran-b.png");
        saveTall(q.getWindow().getDecorView(), "quran-b-full.png");
    }

    @Test
    public void adhkarSectionShot() throws Exception {
        AdhkarActivity a = Robolectric.buildActivity(AdhkarActivity.class).setup().get();
        idle(400);
        save(a.getWindow().getDecorView(), "adhkar.png");
    }

    @Test
    public void readScreenShot() throws Exception {
        QuranReadActivity r = Robolectric.buildActivity(QuranReadActivity.class).setup().get();
        idle(500);
        save(r.getWindow().getDecorView(), "quran-read.png");
        saveTall(r.getWindow().getDecorView(), "quran-read-full.png");
    }

    private static QuranReadActivity readVariant(int v) {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), QuranReadActivity.class);
        i.putExtra(QuranReadActivity.EXTRA_VARIANT, v);
        return Robolectric.buildActivity(QuranReadActivity.class, i).setup().get();
    }

    @Test
    public void readVariantA() throws Exception {
        QuranReadActivity r = readVariant(0);
        idle(500);
        save(r.getWindow().getDecorView(), "read-a.png");
    }

    @Test
    public void readVariantB() throws Exception {
        QuranReadActivity r = readVariant(1);
        idle(500);
        save(r.getWindow().getDecorView(), "read-b.png");
    }

    @Test
    public void readVariantC() throws Exception {
        QuranReadActivity r = readVariant(2);
        idle(500);
        save(r.getWindow().getDecorView(), "read-c.png");
    }

    @Test
    public void readFinal() throws Exception {
        new Prefs(RuntimeEnvironment.getApplication()).setMushafPage(40);
        QuranReadActivity r = readVariant(0);
        idle(500);
        save(r.getWindow().getDecorView(), "read-final.png");
    }

    private static void indexShot(String browse, String out) throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), QuranIndexActivity.class);
        i.putExtra(QuranIndexActivity.EXTRA_MODE, QuranIndexActivity.MODE_READ);
        i.putExtra(QuranIndexActivity.EXTRA_BROWSE, browse);
        QuranIndexActivity a = Robolectric.buildActivity(QuranIndexActivity.class, i).setup().get();
        idle(1500);
        save(a.getWindow().getDecorView(), out);
    }

    @Test
    public void indexSurahShot() throws Exception {
        indexShot(QuranIndexActivity.BROWSE_SURAH, "index-surah.png");
    }

    @Test
    public void indexJuzShot() throws Exception {
        indexShot(QuranIndexActivity.BROWSE_JUZ, "index-juz.png");
    }

    @Test
    public void listenShot() throws Exception {
        QuranData.preload(RuntimeEnvironment.getApplication(), null);
        idle(1500);
        QuranListenActivity a = Robolectric.buildActivity(QuranListenActivity.class).setup().get();
        idle(800);
        save(a.getWindow().getDecorView(), "listen-final.png");
    }
}
