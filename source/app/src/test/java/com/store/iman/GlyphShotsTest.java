package com.store.iman;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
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

/** زر التشغيل/الإيقاف في مشغّل الاستماع: الحالتين، مقصوصين ٣×. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class GlyphShotsTest {

    private static void idle() { Shadows.shadowOf(Looper.getMainLooper()).idle(); }

    private static void shot(QuranPlayerActivity a, String name) throws Exception {
        View root = a.getWindow().getDecorView();
        for (int k = 0; k < 3; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, 1080, 1920);
            idle();
        }
        Bitmap full = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(full));
        new File("/tmp/glyph/").mkdirs();
        FileOutputStream os = new FileOutputStream(new File("/tmp/glyph/" + name + "-screen.png"));
        full.compress(Bitmap.CompressFormat.PNG, 100, os);
        os.close();
        Field f = QuranPlayerActivity.class.getDeclaredField("playBtn");
        f.setAccessible(true);
        ImageView b = (ImageView) f.get(a);
        int[] xy = new int[2];
        b.getLocationInWindow(xy);
        int pad = 10;
        int l = Math.max(0, xy[0] - pad), t = Math.max(0, xy[1] - pad);
        int r = Math.min(1080, xy[0] + b.getWidth() + pad), bo = Math.min(1920, xy[1] + b.getHeight() + pad);
        Bitmap crop = Bitmap.createBitmap(full, l, t, r - l, bo - t);
        Bitmap big = Bitmap.createScaledBitmap(crop, (r - l) * 3, (bo - t) * 3, true);
        FileOutputStream o2 = new FileOutputStream(new File("/tmp/glyph/" + name + "-btn.png"));
        big.compress(Bitmap.CompressFormat.PNG, 100, o2);
        o2.close();
        System.out.println("GLYPH|" + name + "|btn " + b.getWidth() + "x" + b.getHeight()
                + " pad " + b.getPaddingTop() + " desc " + b.getContentDescription());
    }

    @Test
    public void bothStates() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        QuranPlayerActivity a = Robolectric.buildActivity(QuranPlayerActivity.class,
                new Intent(c, QuranPlayerActivity.class)).setup().get();
        idle();
        a.showPlayState(false);
        idle();
        shot(a, "stopped");
        a.showPlayState(true);
        idle();
        shot(a, "playing");
    }
}
