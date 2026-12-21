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

/** الدفعة الأولى: نص الحديث باللفظ في بوكس «فضل الذكر» + المرجع. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AdhkarBatch1Test {

    private static final String DIR = "/tmp/batch1/";
    private static final int W = 1080, H = 1920;

    static final String[][] CARDS = {
        {"27:4", "الصباح", "5", "\u0623\u064e\u0635\u0652\u0628\u064e\u062d\u0652\u0646\u064e\u0627 \u0648\u064e\u0623\u064e\u0635\u0652\u0628\u064e\u062d\u064e \u0627\u0644\u0652\u0645\u064f\u0644\u0652\u0643\u064f \u0644\u0650\u0644\u0651\u064e\u0647", "\u0635\u062d\u064a\u062d \u0645\u0633\u0644\u0645 (2723)"},
        {"27:5", "الصباح", "6", "\u0623\u064e\u0646\u0651\u064e\u0647\u064f \u0643\u064e\u0627\u0646\u064e \u064a\u064e\u0642\u064f\u0648\u0644\u064f \u0625\u0650\u0630\u064e\u0627 \u0623\u064e\u0635\u0652\u0628\u064e\u062d\u064e: \u00ab\u0627\u0644\u0644\u0651\u064e\u0647\u064f\u0645\u0651\u064e \u0628\u0650\u0643\u064e \u0623\u064e\u0635\u0652\u0628\u064e\u062d\u0652\u0646\u064e\u0627\u060c \u0648\u064e\u0628\u0650\u0643\u064e \u0623\u064e\u0645\u0652\u0633\u064e\u064a\u0652\u0646\u064e\u0627\u060c \u0648\u064e\u0628\u0650\u0643\u064e \u0646\u064e\u062d\u0652\u064a\u064e\u0627\u060c \u0648\u064e\u0628\u0650\u0643\u064e \u0646\u064e\u0645\u064f\u0648\u062a\u064f\u060c \u0648\u064e\u0625\u0650\u0644\u064e\u064a\u0652\u0643\u064e \u0627\u0644\u0646\u0651\u064f\u0634\u064f\u0648\u0631", "\u0633\u0646\u0646 \u0623\u0628\u064a \u062f\u0627\u0648\u062f (5068)"},
        {"27:11", "الصباح", "11", "\u0644\u064e\u0645\u0652 \u064a\u064e\u0643\u064f\u0646\u0652 \u0631\u064e\u0633\u064f\u0648\u0644\u064f \u0627\u0644\u0644\u0651\u064e\u0647\u0650 \ufdfa \u064a\u064e\u062f\u064e\u0639\u064f \u0647\u064e\u0624\u064f\u0644\u064e\u0627\u0621\u0650 \u0627\u0644\u062f\u0651\u064e\u0639\u064e\u0648\u064e\u0627\u062a\u0650 \u062d\u0650\u064a\u0646\u064e \u064a\u064f\u0645\u0652\u0633\u0650\u064a\u060c \u0648\u064e\u062d\u0650\u064a\u0646\u064e \u064a\u064f\u0635\u0652\u0628\u0650\u062d", "\u0633\u0646\u0646 \u0627\u0628\u0646 \u0645\u0627\u062c\u0647 (3871)"},
        {"28:4", "المساء", "5", "\u0623\u064e\u0645\u0652\u0633\u064e\u064a\u0652\u0646\u064e\u0627 \u0648\u064e\u0623\u064e\u0645\u0652\u0633\u064e\u0649 \u0627\u0644\u0652\u0645\u064f\u0644\u0652\u0643\u064f \u0644\u0650\u0644\u0651\u064e\u0647", "\u0635\u062d\u064a\u062d \u0645\u0633\u0644\u0645 (2723)"},
        {"28:11", "المساء", "11", "\u0644\u064e\u0645\u0652 \u064a\u064e\u0643\u064f\u0646\u0652 \u0631\u064e\u0633\u064f\u0648\u0644\u064f \u0627\u0644\u0644\u0651\u064e\u0647\u0650 \ufdfa \u064a\u064e\u062f\u064e\u0639\u064f \u0647\u064e\u0624\u064f\u0644\u064e\u0627\u0621\u0650 \u0627\u0644\u062f\u0651\u064e\u0639\u064e\u0648\u064e\u0627\u062a\u0650 \u062d\u0650\u064a\u0646\u064e \u064a\u064f\u0645\u0652\u0633\u0650\u064a\u060c \u0648\u064e\u062d\u0650\u064a\u0646\u064e \u064a\u064f\u0635\u0652\u0628\u0650\u062d", "\u0633\u0646\u0646 \u0627\u0628\u0646 \u0645\u0627\u062c\u0647 (3871)"},
        {"27:9", "الصباح", "9", "\u0627\u0644\u0644\u0651\u064e\u0647\u064f\u0645\u0651\u064e \u0639\u064e\u0627\u0641\u0650\u0646\u0650\u064a \u0641\u0650\u064a \u0633\u064e\u0645\u0652\u0639\u0650\u064a\u060c \u0627\u0644\u0644\u0651\u064e\u0647\u064f\u0645\u0651\u064e \u0639\u064e\u0627\u0641\u0650\u0646\u0650\u064a \u0641\u0650\u064a \u0628\u064e\u0635\u064e\u0631\u0650\u064a\u060c \u0644\u064e\u0627 \u0625\u0650\u0644\u064e\u0647\u064e \u0625\u0650\u0644\u0651\u064e\u0627 \u0623\u064e\u0646\u0652\u062a\u064e\u060c \u062a\u064f\u0639\u0650\u064a\u062f\u064f\u0647\u064e\u0627 \u062b\u064e\u0644\u064e\u0627\u062b\u064b\u0627\u060c \u062d\u0650\u064a\u0646\u064e \u062a\u064f\u0635\u0652\u0628\u0650\u062d\u064f\u060c \u0648\u064e\u062b\u064e\u0644\u064e\u0627\u062b\u064b\u0627 \u062d\u0650\u064a\u0646\u064e \u062a\u064f\u0645\u0652\u0633\u0650\u064a", "\u0633\u0646\u0646 \u0623\u0628\u064a \u062f\u0627\u0648\u062f (5090)"},
        {"28:9", "المساء", "9", "\u0627\u0644\u0644\u0651\u064e\u0647\u064f\u0645\u0651\u064e \u0639\u064e\u0627\u0641\u0650\u0646\u0650\u064a \u0641\u0650\u064a \u0633\u064e\u0645\u0652\u0639\u0650\u064a\u060c \u0627\u0644\u0644\u0651\u064e\u0647\u064f\u0645\u0651\u064e \u0639\u064e\u0627\u0641\u0650\u0646\u0650\u064a \u0641\u0650\u064a \u0628\u064e\u0635\u064e\u0631\u0650\u064a\u060c \u0644\u064e\u0627 \u0625\u0650\u0644\u064e\u0647\u064e \u0625\u0650\u0644\u0651\u064e\u0627 \u0623\u064e\u0646\u0652\u062a\u064e\u060c \u062a\u064f\u0639\u0650\u064a\u062f\u064f\u0647\u064e\u0627 \u062b\u064e\u0644\u064e\u0627\u062b\u064b\u0627\u060c \u062d\u0650\u064a\u0646\u064e \u062a\u064f\u0635\u0652\u0628\u0650\u062d\u064f\u060c \u0648\u064e\u062b\u064e\u0644\u064e\u0627\u062b\u064b\u0627 \u062d\u0650\u064a\u0646\u064e \u062a\u064f\u0645\u0652\u0633\u0650\u064a", "\u0633\u0646\u0646 \u0623\u0628\u064a \u062f\u0627\u0648\u062f (5090)"},
    };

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
        File dd = f.getParentFile();
        if (dd != null && !dd.exists()) dd.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }

    private static View byDesc(View root, String desc) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            CharSequence cd = v.getContentDescription();
            if (cd != null && cd.toString().equals(desc)) return v;
        }
        return null;
    }

    @Test
    public void firstBatch() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Hisn.load(ctx);
        for (int i = 0; i < 100 && !Hisn.isLoaded(); i++) idle(50);
        for (String[] c : CARDS) {
            AdhkarSectionActivity.PREVIEW_KEY = c[0];
            AdhkarSectionActivity.PREVIEW_BODY = c[3];
            AdhkarSectionActivity.PREVIEW_SRC = c[4];
            AdhkarActivity main = Robolectric.buildActivity(AdhkarActivity.class).setup().get();
            idle(350);
            View tile = byDesc(main.getWindow().getDecorView(), c[1]);
            assertNotNull("tile", tile);
            tile.performClick();
            idle(200);
            Intent in = Shadows.shadowOf(main).getNextStartedActivity();
            AdhkarSectionActivity sec = Robolectric.buildActivity(AdhkarSectionActivity.class, in).setup().get();
            idle(500);
            View root = sec.getWindow().getDecorView();
            int n = Integer.parseInt(c[2]);
            for (int i = 0; i < n; i++) {
                View nx = byDesc(root, "التالي");
                assertNotNull(nx);
                nx.performClick();
                idle(220);
            }
            save(root, c[0].replace(':', '-') + ".png");
        }
    }
}
