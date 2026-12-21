package com.store.iman;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Looper;
import android.view.View;
import android.widget.ImageView;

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

/**
 * لقطات من التطبيق نفسه لصفحتين: ١٤٢ (فيها كارتوش الحزب في الهامش) و١٤٣ (من غيرها)،
 * عشان يبان إن الإطار الداخلي وحجم الخط بقوا واحد.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PageSizeShotTest {

    private static final String DIR = "/tmp/page-size-shot/";

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void shot(Activity a, String name) throws Exception {
        View root = a.getWindow().getDecorView();
        int w = 1080, h = 2280;
        for (int k = 0; k < 3; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, w, h);
            idle();
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File d = new File(DIR);
        if (!d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(new File(d, name));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }

    private void capture(int page, String name) throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, page);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle();
        Field f = MushafActivity.class.getDeclaredField("img");
        f.setAccessible(true);
        View pv = (View) f.get(a);
        for (int k = 0; k < 80; k++) {
            idle();
            boolean ready = false;
            if (pv != null) {
                try {
                    java.lang.reflect.Field pf = pv.getClass().getDeclaredField("page");
                    pf.setAccessible(true);
                    ready = pf.get(pv) != null;
                } catch (Throwable ignored) {
                }
            }
            if (ready) break;
            Thread.sleep(200);
        }
        for (int k = 0; k < 8; k++) idle();
        Field ib = MushafActivity.class.getDeclaredField("inkBox");
        ib.setAccessible(true);
        float[] box = (float[]) ib.get(a);
        if (box != null) {
            System.out.println("FRAME " + name + " box=" + box[0] + "," + box[1] + "," + box[2] + "," + box[3]
                    + " aspect=" + ((box[2] - box[0]) * 1816f) / ((box[3] - box[1]) * 2609f));
        }
        shot(a, name);
        a.finish();
    }

    @Test
    public void pages142And143() throws Exception {
        // نص المصحف لازم يكون محمّل عشان أسماء السور والجزء
        final boolean[] ready = {false};
        QuranData.preload(RuntimeEnvironment.getApplication(), new QuranData.Ready() {
            @Override
            public void onReady(boolean ok) {
                ready[0] = ok;
            }
        });
        for (int k = 0; k < 100 && !ready[0]; k++) {
            idle();
            Thread.sleep(100);
        }
        System.out.println("QURANDATA ready=" + ready[0]);
        capture(142, "p142.png");
        capture(143, "p143.png");
    }
}
