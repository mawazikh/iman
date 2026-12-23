package com.store.iman;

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

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MarkShots2Test {
    private static final String DIR = "/tmp/mark2/";
    private static final int W = 1080, H = 1920;

    private void shot(int page, int s, int a, String name) throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, page);
        i.putExtra(MushafActivity.EXTRA_AYAH_S, s);
        i.putExtra(MushafActivity.EXTRA_AYAH_A, a);
        MushafActivity act = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        for (int k = 0; k < 30; k++) { Shadows.shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(100); }
        View root = act.getWindow().getDecorView();
        for (int k = 0; k < 3; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        File d = new File(DIR); if (!d.exists()) d.mkdirs();
        FileOutputStream o = new FileOutputStream(new File(d, name));
        b.compress(Bitmap.CompressFormat.PNG, 100, o); o.close();
        System.out.println("SHOT|" + name);
        act.finish();
    }

    @Test
    public void shots() throws Exception {
        shot(1, 1, 7, "p1-last-ayah.png");
        shot(42, 2, 255, "p42-255.png");
    }
}
