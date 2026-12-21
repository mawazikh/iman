package com.store.iman;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;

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
import java.util.ArrayList;
import java.util.List;

/** نفس الصفحة مرتين: بالبادج ومن غيره — عشان فرق البكسلات يبقى على نفس مسار الرسم بالظبط. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class BadgeDiffShotsTest {

    private static final String DIR = "/tmp/badge-diff/";
    private static final int W = 1080, H = 1920;

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static View byDesc(View root, String desc) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            CharSequence d = v.getContentDescription();
            if (d != null && d.toString().equals(desc)) return v;
        }
        return null;
    }

    private static void save(View root, String name) throws Exception {
        for (int pass = 0; pass < 4; pass++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            idle(40);
        }
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }

    private AdhkarSectionActivity open(AdhkarActivity a, String label) {
        View root = a.getWindow().getDecorView();
        View tile = byDesc(root, label);
        if (tile == null) throw new AssertionError("مربع " + label + " مش موجود");
        tile.performClick();
        idle(200);
        Intent in = Shadows.shadowOf(a).getNextStartedActivity();
        AdhkarSectionActivity s = Robolectric.buildActivity(AdhkarSectionActivity.class, in).setup().get();
        idle(400);
        return s;
    }

    @Test
    public void kursiAndMulkWithAndWithoutBadge() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Hisn.load(ctx);
        for (int i = 0; i < 100 && !Hisn.isLoaded(); i++) idle(50);

        AdhkarSectionActivity kursi = open(
                Robolectric.buildActivity(AdhkarActivity.class).setup().get(), "آية الكرسي");
        save(kursi.getWindow().getDecorView(), "kursi-with.png");
        AdhkarSectionActivity.DEBUG_NO_BADGE = true;
        AdhkarSectionActivity kursi2 = open(
                Robolectric.buildActivity(AdhkarActivity.class).setup().get(), "آية الكرسي");
        save(kursi2.getWindow().getDecorView(), "kursi-without.png");
        AdhkarSectionActivity.DEBUG_NO_BADGE = false;

        AdhkarSectionActivity mulk = open(
                Robolectric.buildActivity(AdhkarActivity.class).setup().get(), "سورة الملك");
        save(mulk.getWindow().getDecorView(), "mulk-with.png");
        AdhkarSectionActivity.DEBUG_NO_BADGE = true;
        AdhkarSectionActivity mulk2 = open(
                Robolectric.buildActivity(AdhkarActivity.class).setup().get(), "سورة الملك");
        save(mulk2.getWindow().getDecorView(), "mulk-without.png");
        AdhkarSectionActivity.DEBUG_NO_BADGE = false;
    }
}
