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

/** قياس حدود النص المقاسة من صفحة المصحف نفسها (تشخيص). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MushafBoxProbeTest {

    private Bitmap page(int p) throws Exception {
        try (InputStream in = RuntimeEnvironment.getApplication().getAssets()
                .open(MushafPages.assetPath(p))) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPreferredConfig = Bitmap.Config.ARGB_8888;
            return BitmapFactory.decodeStream(in, null, o);
        }
    }

    @Test
    public void probe() throws Exception {
        for (int p : new int[]{42, 562, 563, 564}) {
            Bitmap b = page(p);
            float[] fb = MushafPages.frameBox(b);
            float[] tb = MushafPages.textBox(b);
            System.out.println("PROBE page=" + p + " size=" + b.getWidth() + "x" + b.getHeight()
                    + " frame=" + java.util.Arrays.toString(fb)
                    + " text=" + java.util.Arrays.toString(tb));
        }
    }
}
