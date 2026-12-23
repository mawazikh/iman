package com.store.iman;

import static org.junit.Assert.assertTrue;

import android.content.Context;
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
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;

/** شاشة المصحف العادي: صفحة ٤٢ من غير تظليل، وبنفس الصفحة وآية ٢:٢٥٥ متظللة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MushafMarkShotTest {

    private static final String DIR = "/tmp/taf-shots/";
    private static final int W = 1080, H = 1920;

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static void shot(View root, String name) throws Exception {
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        idle(200);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        assertTrue("اللقطة فيها محتوى", f.length() > 20000);
    }

    private static void preload(Context c) throws Exception {
        QuranData.preload(c, new QuranData.Ready() {
            @Override
            public void onReady(boolean ok) {
            }
        });
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            idle(50);
            Thread.sleep(50);
        }
    }

    private static void render(Context c, int s, int a, String name) throws Exception {
        Intent i = new Intent(c, MushafActivity.class).putExtra(MushafActivity.EXTRA_PAGE, 42);
        if (s > 0) {
            i.putExtra(MushafActivity.EXTRA_AYAH_S, s);
            i.putExtra(MushafActivity.EXTRA_AYAH_A, a);
        }
        MushafActivity act = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle(2500);
        shot(act.getWindow().getDecorView(), name);
    }

    @Test
    public void markedOnly() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        long t0 = System.currentTimeMillis();
        preload(c);
        System.out.println("preload ms " + (System.currentTimeMillis() - t0));
        render(c, 2, 255, "mushaf-42-marked.png");
        System.out.println("render ms " + (System.currentTimeMillis() - t0));
    }
}
