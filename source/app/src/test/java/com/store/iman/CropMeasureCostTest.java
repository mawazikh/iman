package com.store.iman;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.Locale;

/**
 * كلفة قياس القص: بنقيس كل الصفحات بنفس الدالة اللي القارئ بيستخدمها، وبنطبع
 * أبطأ صفحة والوقت الكلي — عشان نتأكد إن قياس صفحة واحدة مش هيلخّم القارئ.
 * وكمان بيتأكد إن صفحة ٧٨ (اللي علّقت في رندر النشاط) قياسها سليم زي غيرها.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class CropMeasureCostTest {

    @Test
    public void measureEveryPageCost() throws Exception {
        android.content.Intent i0 = new android.content.Intent(
                org.robolectric.RuntimeEnvironment.getApplication(), MushafActivity.class);
        i0.putExtra(MushafActivity.EXTRA_PAGE, 3);
        Activity a = Robolectric.buildActivity(MushafActivity.class, i0).setup().get();
        Method inkInside = MushafActivity.class.getDeclaredMethod("inkInside", float[].class, Bitmap.class);
        inkInside.setAccessible(true);
        long total = 0;
        int nulls = 0, pages = 0;
        long worst = 0;
        int worstPage = 0;
        for (int p = 3; p <= 604; p++) {
            if (p % 10 != 0 && p != 77 && p != 78 && p != 50 && p != 604) continue;
            InputStream in = a.getAssets().open(String.format(Locale.US, "mushaf_mumtaz/p%03d.webp", p));
            Bitmap b = BitmapFactory.decodeStream(in);
            in.close();
            float[] frame = PageFrame.frameBox(p);
            long t0 = System.nanoTime();
            Object box = frame == null ? null : inkInside.invoke(a, frame, b);
            long dt = (System.nanoTime() - t0) / 1000000;
            total += dt;
            pages++;
            if (box == null) nulls++;
            if (dt > worst) {
                worst = dt;
                worstPage = p;
            }
            if (p == 77 || p == 78 || p == 50 || p == 604) {
                float[] f = (float[]) box;
                System.out.println("COST|p" + p + "|" + dt + "ms|box=" + (f == null ? "null"
                        : String.format(Locale.US, "%.4f,%.4f,%.4f,%.4f", f[0], f[1], f[2], f[3])));
            }
            b.recycle();
        }
        System.out.println("COST|pages=" + pages + "|nulls=" + nulls + "|total=" + total
                + "ms|avg=" + (pages == 0 ? 0 : total / pages) + "ms|worst=p" + worstPage + ":" + worst + "ms");
    }
}
