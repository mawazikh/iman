package com.store.iman;

import static org.junit.Assert.assertNotNull;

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

/** حالتين لنفس الكارت: ببوكس ومن غير بوكس — الدايرة كاملة في الاتنين. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AdhkarPreview4Test {

    private static final String DIR = "/tmp/sample4/";
    private static final int W = 1080, H = 1920;

    static final String BODY = "\u0648\u064e\u0625\u0650\u0630\u064e\u0627 \u0623\u064e\u0635\u0652\u0628\u064e\u062d\u064e \u0642\u064e\u0627\u0644\u064e \u0630\u064e\u0644\u0650\u0643\u064e \u0623\u064e\u064a\u0652\u0636\u064b\u0627 \" \u0623\u064e\u0635\u0652\u0628\u064e\u062d\u0652\u0646\u064e\u0627 \u0648\u064e\u0623\u064e\u0635\u0652\u0628\u064e\u062d\u064e \u0627\u0644\u0652\u0645\u064f\u0644\u0652\u0643\u064f \u0644\u0650\u0644\u0651\u064e\u0647";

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

    private static void save(View root, String name) throws Exception {
        for (int pass = 0; pass < 6; pass++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            idle(60);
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

    private static View byDesc(View root, String desc) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            CharSequence d = v.getContentDescription();
            if (d != null && d.toString().equals(desc)) return v;
        }
        return null;
    }

    private static View openCard(int index) {
        AdhkarActivity main = Robolectric.buildActivity(AdhkarActivity.class).setup().get();
        idle(350);
        View tile = byDesc(main.getWindow().getDecorView(), "الصباح");
        assertNotNull(tile);
        tile.performClick();
        idle(200);
        Intent in = Shadows.shadowOf(main).getNextStartedActivity();
        AdhkarSectionActivity sec = Robolectric.buildActivity(AdhkarSectionActivity.class, in).setup().get();
        idle(600);
        View root = sec.getWindow().getDecorView();
        for (int i = 0; i < index; i++) {
            View nx = byDesc(root, "التالي");
            assertNotNull(nx);
            nx.performClick();
            idle(220);
        }
        return root;
    }

    @Test
    public void twoStates() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Hisn.load(ctx);
        for (int i = 0; i < 100 && !Hisn.isLoaded(); i++) idle(50);

        AdhkarSectionActivity.PREVIEW_KEY = "27:4";
        AdhkarSectionActivity.PREVIEW_SRC = "صحيح مسلم (٢٧٢٣)";

        AdhkarSectionActivity.PREVIEW_BODY = BODY;
        AdhkarSectionActivity.PREVIEW_REF_LINE = false;
        save(openCard(5), "r-box.png");

        AdhkarSectionActivity.PREVIEW_BODY = "";
        AdhkarSectionActivity.PREVIEW_REF_LINE = false;
        save(openCard(5), "r-nobox.png");

        AdhkarSectionActivity.PREVIEW_KEY = "00:none";
        save(openCard(0), "r-long-nobox.png");
    }
}
