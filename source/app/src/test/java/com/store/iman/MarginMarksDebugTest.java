package com.store.iman;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.InputStream;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MarginMarksDebugTest {

    @Test
    public void dump() throws Exception {
        for (int p : new int[]{77, 604, 106}) {
            Bitmap b = null;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPreferredConfig = Bitmap.Config.RGB_565;
            try (InputStream in = RuntimeEnvironment.getApplication().getAssets()
                    .open(MushafPages.assetPath(p))) {
                b = BitmapFactory.decodeStream(in, null, o);
            } catch (Exception ignored) {
            }
            if (b == null) {
                System.out.println("MARKS p=" + p + " bitmap=null");
                continue;
            }
            int W = b.getWidth(), H = b.getHeight();
            int topEnd = (int) (0.156f * H);
            int[] top = new int[W * topEnd];
            b.getPixels(top, 0, W, 0, 0, W, topEnd);
            int ink = 0;
            long sum = 0;
            for (int i = 0; i < top.length; i += 7) {
                int q = top[i];
                int luma = (((q >> 16) & 0xff) * 299 + ((q >> 8) & 0xff) * 587 + (q & 0xff) * 114) / 1000;
                sum += luma;
                if (luma < 236) ink++;
            }
            MarginMarks.Marks m = MarginMarks.extract(b);
            System.out.println("MARKS p=" + p + " " + W + "x" + H
                    + " meanLuma=" + (sum / (top.length / 7 + 1))
                    + " inkFrac=" + String.format("%.4f", ink / (double) (top.length / 7 + 1))
                    + " surah=" + (m == null || m.surah == null ? "null" : m.surah.getWidth() + "x" + m.surah.getHeight())
                    + " juz=" + (m == null || m.juz == null ? "null" : m.juz.getWidth() + "x" + m.juz.getHeight())
                    + " num=" + (m == null || m.number == null ? "null" : m.number.getWidth() + "x" + m.number.getHeight()));
        }
    }
}
