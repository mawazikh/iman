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
@Config(sdk = 33)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class FrameBoxDumpTest {
    @Test
    public void dump() throws Exception {
        for (int p : new int[]{1, 2, 3}) {
            String path = MushafPages.assetPath(p);
            Bitmap b = null;
            try (InputStream in = RuntimeEnvironment.getApplication().getAssets().open(path)) {
                b = BitmapFactory.decodeStream(in);
            } catch (Exception e) {
                System.out.println("FRAMEBOX|" + p + "|ERR|" + e);
                continue;
            }
            float[] box = MushafPages.frameBox(b);
            StringBuilder sb = new StringBuilder("FRAMEBOX|" + p + "|" + b.getWidth() + "x" + b.getHeight() + "|");
            if (box == null) sb.append("null");
            else for (float v : box) sb.append(String.format(java.util.Locale.US, "%.5f ", v));
            System.out.println(sb);
        }
    }
}
