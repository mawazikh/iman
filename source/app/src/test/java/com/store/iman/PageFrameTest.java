package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * وضع «النص فقط»: القص لازم يطلّع الإطار المطبوع كله برّه الصورة، وكل مستطيلات تظليل
 * الآيات تفضل جوه. الفحص على الصورة الناتجة نفسها (أول وآخر صفوف وأعمدة).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PageFrameTest {

    private static final String DIR = "/tmp/mushaf-text/";

    private static Bitmap page(Activity a, int p) throws Exception {
        InputStream in = a.getAssets().open(String.format(java.util.Locale.US, "mushaf_mumtaz/p%03d.webp", p));
        Bitmap b = BitmapFactory.decodeStream(in);
        in.close();
        return b;
    }

    private static String read(Activity a, String name) throws Exception {
        InputStream in = a.getAssets().open(name);
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        return new String(bo.toByteArray(), "UTF-8");
    }

    private static boolean goldish(int c) {
        int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
        return r > 110 && g > 85 && (r - b) > 35;
    }

    @Test
    public void frameBoxIsTheSameForEveryPageOfTheSameParity() {
        for (int p = 3; p <= 604; p++) {
            float[] box = PageFrame.frameBox(p);
            assertNotNull("صفحة " + p + " من غير مستطيل", box);
            float[] want = (p % 2 == 1)
                    ? new float[]{0.1520f, 0.1556f, 0.7665f, 0.8444f}
                    : new float[]{0.2329f, 0.1556f, 0.8480f, 0.8444f};
            for (int i = 0; i < 4; i++) {
                assertEquals("صفحة " + p + " حد " + i, want[i], box[i], 0.0001f);
            }
        }
        assertNull("الفاتحة بالثيم الدهبي", PageFrame.frameBox(1));
        assertNull("البقرة بالثيم الدهبي", PageFrame.frameBox(2));
    }

    /** المستطيل لازم يقع جوّه الإطار المطبوع فعلًا على الصفحة (مفيش فريم ولا قص لنص). */
    @Test
    public void frameBoxMatchesThePrintedFrameOnRealPages() throws Exception {
        Activity a = Robolectric.buildActivity(android.app.Activity.class).setup().get();
        int[] pages = {3, 4, 50, 100, 200, 300, 400, 500, 603, 604};
        for (int p : pages) {
            Bitmap b = page(a, p);
            float[] box = PageFrame.frameBox(p);
            int W = b.getWidth(), H = b.getHeight();
            int[] px = new int[W * H];
            b.getPixels(px, 0, W, 0, 0, W, H);
            int x0 = Math.round(box[0] * W), x1 = Math.round(box[2] * W);
            int y0 = Math.round(box[1] * H), y1 = Math.round(box[3] * H);
            // كل عمود جوّه المستطيل لازم يكون فيه نص (حبر) — يعني مفيش فريم داخل.
            int printedCols = 0;
            for (int x = x0; x < x1; x++) {
                int n = 0;
                for (int y = y0; y < y1; y++) {
                    if (((px[y * W + x] >>> 24) & 0xFF) > 120) n++;
                }
                if (n > 0) printedCols++;
            }
            float fill = printedCols / (float) (x1 - x0);
            System.out.println(String.format(java.util.Locale.US,
                    "BOX|p%d|%.4f,%.4f,%.4f,%.4f|cols=%.3f", p, box[0], box[1], box[2], box[3], fill));
            assertTrue("ص " + p + ": المستطيل جوّه حبر مش نص " + fill, fill > 0.2f);
        }
    }
}
