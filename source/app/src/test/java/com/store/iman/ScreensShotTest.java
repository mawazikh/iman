package com.store.iman;

import android.app.Activity;
import android.content.Intent;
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

/** لقطات من شاشات حقيقية: خطب ودروس، والمساجد القريبة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ScreensShotTest {

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void shot(Activity a, String name) throws Exception {
        for (int k = 0; k < 8; k++) {
            idle();
            Thread.sleep(150);
            a.getWindow().getDecorView().measure(
                    View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY));
            a.getWindow().getDecorView().layout(0, 0, 1080, 2400);
        }
        Bitmap bmp = Bitmap.createBitmap(1080, 2400, Bitmap.Config.ARGB_8888);
        a.getWindow().getDecorView().draw(new Canvas(bmp));
        File dir = new File("/tmp/screens-shot/");
        dir.mkdirs();
        File out = new File(dir, name + ".png");
        FileOutputStream fo = new FileOutputStream(out);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, fo);
        fo.close();
        System.out.println("SHOT " + out.getAbsolutePath());
    }


    @Test
    public void lectures() throws Exception {
        Activity a = Robolectric.buildActivity(LecturesActivity.class).setup().get();
        shot(a, "lectures");
    }

    @Test
    public void mosques() throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), NearbyMosquesActivity.class);
        i.putExtra(NearbyMosquesActivity.EXTRA_LAT, 30.0131);
        i.putExtra(NearbyMosquesActivity.EXTRA_LON, 31.2089);
        Activity a = Robolectric.buildActivity(NearbyMosquesActivity.class, i).setup().get();
        shot(a, "mosques");
    }

    @Test
    public void mosqueMap() throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), MosqueMapActivity.class);
        i.putExtra(MosqueMapActivity.EXTRA_NAME, "مسجد الرحمن");
        i.putExtra(MosqueMapActivity.EXTRA_STREET, "شارع الهرم");
        i.putExtra(MosqueMapActivity.EXTRA_LAT, 30.0131);
        i.putExtra(MosqueMapActivity.EXTRA_LON, 31.2089);
        i.putExtra(MosqueMapActivity.EXTRA_USER_LAT, 30.0050);
        i.putExtra(MosqueMapActivity.EXTRA_USER_LON, 31.2200);
        Activity a = Robolectric.buildActivity(MosqueMapActivity.class, i).setup().get();
        shot(a, "mosque-map");
    }

    @Test
    public void tafsirHome() throws Exception {
        Activity a = Robolectric.buildActivity(TafsirHomeActivity.class).setup().get();
        shot(a, "tafsir-home");
    }

    @Test
    public void tafsirSurahList() throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), QuranIndexActivity.class);
        i.putExtra(QuranIndexActivity.EXTRA_MODE, QuranIndexActivity.MODE_TAFSIR);
        i.putExtra(QuranIndexActivity.EXTRA_BROWSE, QuranIndexActivity.BROWSE_SURAH);
        Activity a = Robolectric.buildActivity(QuranIndexActivity.class, i).setup().get();
        shot(a, "tafsir-surahs");
    }

    @Test
    public void ramadan() throws Exception {
        Activity a = Robolectric.buildActivity(RamadanActivity.class).setup().get();
        shot(a, "ramadan");
    }

    @Test
    public void home() throws Exception {
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        shot(a, "home");
    }
}
