package com.store.iman;

import static org.junit.Assert.assertNotNull;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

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

/** البوكس في تلات حالات: فضل قصير، فضل طويل، وذكر طويل بيسكرول. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AdhkarBoxFinalTest {

    private static final String DIR = "/tmp/boxfinal/";
    private static final int W = 1080, H = 1920;

    static final String SHORT = "من صلّى عليّ صلاةً صلّى الله عليه بها عشرًا";
    static final String LONG = "مَنْ سَأَلَ اللَّهَ الجَنَّةَ ثَلَاثَ مَرَّاتٍ قَالَتِ الجَنَّةُ: "
            + "اللَّهُمَّ أَدْخِلْهُ الجَنَّةَ، وَمَنِ اسْتَجَارَ مِنَ النَّارِ ثَلَاثَ مَرَّاتٍ "
            + "قَالَتِ النَّارُ: اللَّهُمَّ أَجِرْهُ مِنَ النَّارِ";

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

    /** يقيس البوكس: ارتفاعه، ارتفاع أبنائه، الفراغ الداخلي، وزر «عدّ». */
    private static void measureBox(View root, String tag) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        View box = null;
        View add = null;
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null && t.toString().contains("فضل الذكر")) box = (View) v.getParent();
                if (t != null && t.toString().equals("عدّ")) add = v;
            }
        }
        if (box == null) { System.out.println("BOX " + tag + " NOT FOUND"); return; }
        int inner = 0;
        StringBuilder kids = new StringBuilder();
        ViewGroup g = (ViewGroup) box;
        for (int i = 0; i < g.getChildCount(); i++) {
            View c = g.getChildAt(i);
            inner += c.getHeight();
            kids.append(c.getHeight()).append(c instanceof TextView ? "t " : " ");
        }
        int[] loc = new int[2];
        box.getLocationInWindow(loc);
        System.out.println("BOX " + tag + " h=" + box.getHeight() + " w=" + box.getWidth()
                + " inner=" + inner + " gap=" + (box.getHeight() - inner)
                + " x=" + loc[0] + " y=" + loc[1] + " kids=" + kids.toString().trim());
        if (add != null) {
            int[] al = new int[2];
            add.getLocationInWindow(al);
            System.out.println("ADD " + tag + " x=" + al[0] + " y=" + al[1]
                    + " w=" + add.getWidth() + " h=" + add.getHeight());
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

    @Test
    public void threeCases() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Hisn.load(ctx);
        for (int i = 0; i < 100 && !Hisn.isLoaded(); i++) idle(50);

        // ١) فضل قصير
        AdhkarSectionActivity.PREVIEW_KEY = "*";
        AdhkarSectionActivity.PREVIEW_BODY = SHORT;
        AdhkarSectionActivity.PREVIEW_SRC = "صحيح مسلم (٤٠٨)";
        View r1 = openCard(0);
        measureBox(r1, "short");
        save(r1, "box-short.png");

        // ٢) فضل طويل — نفس الكارت
        AdhkarSectionActivity.PREVIEW_BODY = LONG;
        AdhkarSectionActivity.PREVIEW_SRC = "أخرجه الترمذي والنسائي (٥٥٢١)";
        View r2 = openCard(0);
        measureBox(r2, "long");
        save(r2, "box-long.png");

        // ٣) ذكر طويل بيسكرول — من غير أي معاينة
        AdhkarSectionActivity.PREVIEW_KEY = null;
        AdhkarSectionActivity.PREVIEW_BODY = null;
        AdhkarSectionActivity.PREVIEW_SRC = null;
        int bestI = -1, bestLen = 0;
        View bestRoot = null;
        for (int i = 0; i < 25; i++) {
            View rr = openCard(i);
            List<View> all = new ArrayList<>();
            collect(rr, all);
            int len = 0;
            for (View v : all) {
                if (v instanceof TextView) {
                    CharSequence t = ((TextView) v).getText();
                    if (t != null && t.length() > len) len = t.length();
                }
            }
            System.out.println("CARD " + i + " len=" + len);
            if (len > bestLen) { bestLen = len; bestI = i; bestRoot = rr; }
        }
        System.out.println("BEST card " + bestI + " len=" + bestLen);
        measureBox(bestRoot, "scroll");
        save(bestRoot, "box-scroll.png");
    }
}
