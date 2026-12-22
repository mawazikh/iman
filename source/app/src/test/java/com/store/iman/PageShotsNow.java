package com.store.iman;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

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
import java.lang.reflect.Field;

/** لقطات صفحات ١ و٢ و٣ من شاشة المصحف نفسها. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PageShotsNow {

    private static final String DIR = "/tmp/mushaf-shot/";

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void capture(int page, String name) throws Exception {
        QuranPlaybackService.active = false;
        QuranPlaybackService.playing = false;
        Intent i = new Intent(RuntimeEnvironment.getApplication(), MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, page);
        Activity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        Field f = MushafActivity.class.getDeclaredField("img");
        f.setAccessible(true);
        MushafActivity.PageView img = (MushafActivity.PageView) f.get(a);
        assertNotNull("فيه ImageView للصفحة", img);
        boolean ok = false;
        for (int k = 0; k < 40; k++) {
            idle();
            if (img.getPage() != null) { ok = true; break; }
            Thread.sleep(200);
        }
        assertTrue("صورة الصفحة " + page + " ماحملتش", ok);
        idle();
        View root = a.getWindow().getDecorView();
        for (int k = 0; k < 3; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, 1080, 1920);
            idle();
        }
        Bitmap bmp = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File(DIR);
        if (!dir.exists()) dir.mkdirs();
        File out = new File(dir, name);
        FileOutputStream os = new FileOutputStream(out);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
        os.close();
        System.out.println("SHOT|" + out.getAbsolutePath() + "|" + out.length());
        a.finish();
    }

    @Test public void p1() throws Exception { capture(1, "n-p001.png"); }
    @Test public void p2() throws Exception { capture(2, "n-p002.png"); }
    @Test public void p3() throws Exception { capture(3, "n-p003.png"); }
}
