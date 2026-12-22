package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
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

/** تخطيط واحد لكل الصفحات: ١٤٢ و١٤٣ لازم يكونوا متطابقين في مكان وحجم الإطار بالبكسل. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MushafLayoutMatchTest {

    @org.junit.Before
    public void noPrefetch() {
        MushafActivity.testNoPrefetch = true;
    }


    private static final String DIR = "/tmp/mushaf-layout/";

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static Bitmap render(Activity a) {
        View root = a.getWindow().getDecorView();
        int w = 1080, h = 1920;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        return bmp;
    }

    private static void save(Bitmap bmp, String name) throws Exception {
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }

    /** حدود الإطار الداخلي (الخط الغامق حوالين النص) بالبكسل. */
    private static int[] frameBox(Bitmap bmp) {
        int w = bmp.getWidth(), h = bmp.getHeight();
        int[] darkRow = new int[h];
        int[] darkCol = new int[w];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x += 2) {
                int c = bmp.getPixel(x, y);
                int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
                int lum = (r * 299 + g * 587 + b * 114) / 1000;
                if (lum < 90) {
                    darkRow[y]++;
                    darkCol[x]++;
                }
            }
        }
        int half = w / 2;
        int y0 = -1, y1 = -1, x0 = -1, x1 = -1;
        for (int y = 0; y < h; y++) {
            if (darkRow[y] > half * 0.6) {
                if (y0 < 0) y0 = y;
                y1 = y;
            }
        }
        int colNeed = h / 4;
        for (int x = 0; x < w; x++) {
            if (darkCol[x] > colNeed) {
                if (x0 < 0) x0 = x;
                x1 = x;
            }
        }
        return new int[]{x0, y0, x1, y1};
    }

    private MushafActivity open(Context ctx, int page) throws Exception {
        android.content.Intent i = new android.content.Intent(ctx, MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, page);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle(700);
        return a;
    }

    @Test
    public void page142And143HaveIdenticalFrame() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        QuranData.preload(ctx, new QuranData.Ready() {
            @Override
            public void onReady(boolean ok) {
            }
        });
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            idle(50);
            Thread.sleep(50);
        }
        Bitmap b142 = render(open(ctx, 142));
        Bitmap b143 = render(open(ctx, 143));
        save(b142, "142.png");
        save(b143, "143.png");
        int[] f142 = frameBox(b142);
        int[] f143 = frameBox(b143);
        System.out.println("FRAME142=" + f142[0] + "," + f142[1] + "," + f142[2] + "," + f142[3]);
        System.out.println("FRAME143=" + f143[0] + "," + f143[1] + "," + f143[2] + "," + f143[3]);
        assertEquals("نفس اليسار", f142[0], f143[0]);
        assertEquals("نفس الأعلى", f142[1], f143[1]);
        assertEquals("نفس اليمين", f142[2], f143[2]);
        assertEquals("نفس الأسفل", f142[3], f143[3]);
        assertTrue("الإطار موجود", f142[2] > f142[0]);
    }
}
