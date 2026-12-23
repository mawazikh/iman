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
public class SyncDebugTest {
    private static final int W = 1080, H = 1920;

    private static int[] bbox(Bitmap b) {
        int x0 = 9999, x1 = -1, y0 = 9999, y1 = -1;
        for (int y = 0; y < b.getHeight(); y++) {
            for (int x = 0; x < b.getWidth(); x++) {
                int c = b.getPixel(x, y);
                int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, bl = c & 0xFF;
                if (Math.abs(r - 41) < 6 && Math.abs(g - 99) < 6 && Math.abs(bl - 85) < 6) {
                    if (x < x0) x0 = x; if (x > x1) x1 = x;
                    if (y < y0) y0 = y; if (y > y1) y1 = y;
                }
            }
        }
        return x1 < 0 ? null : new int[]{x0, x1, y0, y1};
    }

    private static Bitmap draw(View root) {
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        return b;
    }

    @Test
    public void highlightFollowsPlayer() throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, 42);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        for (int k = 0; k < 25; k++) { Shadows.shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(100); }
        QuranPlaybackService.active = true;
        QuranPlaybackService.playing = true;
        QuranPlaybackService.surahNo = 2;
        QuranPlaybackService.ayahNo = 255;
        for (int k = 0; k < 10; k++) { Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(200)); }
        View root = a.getWindow().getDecorView();
        Bitmap b1 = draw(root);
        System.out.println("BBOX255|" + java.util.Arrays.toString(bbox(b1)));
        File d = new File("/tmp/sync/"); if (!d.exists()) d.mkdirs();
        FileOutputStream o1 = new FileOutputStream(new File(d, "sync-255.png"));
        b1.compress(Bitmap.CompressFormat.PNG, 100, o1); o1.close();

        QuranPlaybackService.ayahNo = 256;
        for (int k = 0; k < 12; k++) { Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(200)); }
        Bitmap b2 = draw(root);
        System.out.println("BBOX256|" + java.util.Arrays.toString(bbox(b2)));
        FileOutputStream o2 = new FileOutputStream(new File(d, "sync-256.png"));
        b2.compress(Bitmap.CompressFormat.PNG, 100, o2); o2.close();
        QuranPlaybackService.active = false; QuranPlaybackService.playing = false;
    }
}
