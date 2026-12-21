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

/** عيّنة الـ٣ كروت: كارت بفضل، كارت بمرجع حديث من غير فضل، كارت آية قرآنية. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AdhkarSample3Test {

    private static final String DIR = "/tmp/sample3/";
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

    private static View byDesc(View root, String desc) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            CharSequence d = v.getContentDescription();
            if (d != null && d.toString().equals(desc)) return v;
        }
        return null;
    }

    private static String pageLabel(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof TextView) {
                String t = ((TextView) v).getText() == null ? "" : ((TextView) v).getText().toString();
                t = t.replace("\u202A", "").replace("\u202C", "").replace("\u200E", "").trim();
                if (t.startsWith("من ")) return t;
            }
        }
        return "";
    }

    private static void next(View root) {
        View nx = byDesc(root, "التالي");
        assertNotNull("سهم التالي", nx);
        nx.performClick();
        idle(200);
    }

    @Test
    public void threeSampleCards() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Hisn.load(ctx);
        for (int i = 0; i < 100 && !Hisn.isLoaded(); i++) idle(50);

        AdhkarActivity main = Robolectric.buildActivity(AdhkarActivity.class).setup().get();
        idle(400);
        View tiles = main.getWindow().getDecorView();
        View tile = byDesc(tiles, "الصباح");
        assertNotNull("مربع الصباح", tile);
        tile.performClick();
        idle(200);
        Intent in = Shadows.shadowOf(main).getNextStartedActivity();
        AdhkarSectionActivity sec = Robolectric.buildActivity(AdhkarSectionActivity.class, in).setup().get();
        idle(500);
        View root = sec.getWindow().getDecorView();

        // ١) كارت فيه فضل — الذكر ١ (٢٧:١)
        save(root, "s1-fadl.png");
        System.out.println("SAMPLE1 label=" + pageLabel(root));

        // ٢) كارت آية قرآنية — الذكر ٣ (٢٧:٣، أول السور)
        next(root);
        next(root);
        save(root, "s3-ayah.png");
        System.out.println("SAMPLE3 label=" + pageLabel(root));

        // ٣) كارت بمرجع حديث من غير فضل — الذكر ٤ (٢٧:٤، مسلم ٤/٢٠٨٨)
        next(root);
        next(root);
        next(root);
        save(root, "s2-refonly.png");
        System.out.println("SAMPLE2 label=" + pageLabel(root));
    }
}
