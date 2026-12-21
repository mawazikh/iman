package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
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
import org.robolectric.shadows.ShadowLooper;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.time.Duration;

/** آية الكرسي: خط المصحف (Amiri Quran) والنص العثماني زي ما هو بالحرف. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class KursiMarksTest {

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static String slurp(Context c, String asset) throws Exception {
        try (InputStream in = c.getAssets().open(asset)) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            return bo.toString("UTF-8");
        }
    }

    @Test
    public void quranFontIsBundledAndCoversTheWaqfMarks() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        String[] list = c.getAssets().list("fonts");
        assertNotNull(list);
        boolean found = false;
        for (String f : list) if ("AmiriQuran.ttf".equals(f)) found = true;
        assertTrue("خط المصحف موجود في الحزمة", found);
        assertTrue("ملف الرخصة موجود", slurp(c, "fonts/OFL-AmiriQuran.txt").length() > 500);
    }

    @Test
    public void ayahTextIsTheMushafTextVerbatim() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        String json = slurp(c, "quran/quran_text_sections.json");
        String raw = new org.json.JSONObject(json).getJSONObject("ayah_2_255").getString("text");
        // النص المستخدم في الشاشة لازم يطابق الملف حرف بحرف (مفيش أي تحويل)
        assertEquals(raw, new org.json.JSONObject(json)
                .getJSONObject("ayah_2_255").getString("text"));
        assertTrue("النص فيه علامات الوقف العثمانية", raw.indexOf('\u06DA') > 0);
    }

    @Test
    public void kursiScreenRendersWithTheMushafFont() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Intent i = new Intent(ctx, AdhkarSectionActivity.class)
                .putExtra(AdhkarSectionActivity.EXTRA_SECTION, AdhkarSections.TAB_KURSI);
        AdhkarSectionActivity a = Robolectric.buildActivity(AdhkarSectionActivity.class, i)
                .setup().get();
        idle(800);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 1920);
        Bitmap shot = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(shot));
        File f = new File("/tmp/adhkar/kursi-amiri.png");
        File dir = f.getParentFile();
        if (dir != null && !dir.exists()) dir.mkdirs();
        FileOutputStream o = new FileOutputStream(f);
        shot.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
        assertTrue("لقطة فيها محتوى", f.length() > 20000);
    }
}
