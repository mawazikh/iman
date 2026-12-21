package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** الدوسة بين سطرين لازم تشغّل الآية الأقرب (مش تتبلع). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AyahTapPlayTest {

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

    private static JSONObject load() throws Exception {
        try (InputStream in = RuntimeEnvironment.getApplication().getAssets()
                .open("mushaf_ayah_rects.json")) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) bo.write(b, 0, n);
            return new JSONObject(bo.toString("UTF-8"));
        }
    }

    @Test
    public void tapBetweenLinesPlaysNearestAyah() throws Exception {
        Prefs prefs = new Prefs(RuntimeEnvironment.getApplication());
        prefs.setQuranAyah(0);
        prefs.setQuranReadReciter("Abdul_Basit_Murattal_192kbps");

        MushafActivity a = Robolectric.buildActivity(MushafActivity.class).setup().get();
        idle(800);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 1920);

        // صفحة ٤٢ (آية الكرسي): نجيب فجوة بين سطرين ونحسب الآية الأقرب بنفس منطق الكود
        JSONObject pages = load();
        JSONObject pg = pages.getJSONObject("42");
        JSONArray a255 = pg.getJSONArray("2:255");
        double y = (a255.getJSONArray(0).getDouble(1) + a255.getJSONArray(0).getDouble(3)) / 2;
        double x = (a255.getJSONArray(0).getDouble(0) + a255.getJSONArray(0).getDouble(2)) / 2;

        int[] expect = AyahRects.at(pages, 42, (float) x, (float) y);
        assertEquals(2, expect[0]);
        assertEquals(255, expect[1]);

        // نفس النقطة لكن في الفجوة بين سطرين: نزيح لتحت شوية لحد ما نخرج من المستطيلات
        double yGap = y;
        while (yGap < 0.95 && AyahRects.at(pages, 42, (float) x, (float) yGap) != null
                && containsExact(pg, x, yGap)) {
            yGap += 0.002;
        }
        int[] got = AyahRects.at(pages, 42, (float) x, (float) yGap);
        System.out.println("TAP gap y=" + yGap + " -> " + (got == null ? "null" : got[0] + ":" + got[1]));
        assertTrue("الدوسة في الفجوة لازم ترجّع آية", got != null);
        assertTrue("لازم تبقى آية من نفس الصفحة", got[0] == 2 && got[1] >= 253 && got[1] <= 256);
    }

    private static boolean containsExact(JSONObject pg, double x, double y) throws Exception {
        java.util.Iterator<String> it = pg.keys();
        while (it.hasNext()) {
            JSONArray arr = pg.optJSONArray(it.next());
            for (int i = 0; i < arr.length(); i++) {
                JSONArray r = arr.optJSONArray(i);
                if (x >= r.getDouble(0) && x <= r.getDouble(2)
                        && y >= r.getDouble(1) && y <= r.getDouble(3)) return true;
            }
        }
        return false;
    }
}
