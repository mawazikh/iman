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
import java.util.Calendar;
import java.util.List;

/** آية اليوم: مرجع ثابت لكل يوم، والنص من مصحف التطبيق نفسه. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DailyVerseTest {

    private static final String DIR = "/tmp/daily/";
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

    private static boolean hasTextContaining(View root, String part) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null && t.toString().contains(part)) return true;
            }
        }
        return false;
    }

    private static void loadQuran(Context c) throws Exception {
        QuranData.preload(c, null);
        for (int i = 0; i < 100 && !QuranData.get().isLoaded(); i++) {
            idle(50);
            Thread.sleep(20);
        }
        assertTrue("القرآن اتحمّل", QuranData.get().isLoaded());
    }

    @Test
    public void sameDayGivesSameVerseAndItChangesTomorrow() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        loadQuran(c);

        long now = System.currentTimeMillis();
        int[] a = DailyVerse.forMillis(now);
        int[] b = DailyVerse.forMillis(now + 3600_000L);
        assertEquals("نفس اليوم = نفس الآية", a[0], b[0]);
        assertEquals(a[1], b[1]);

        int[] tomorrow = DailyVerse.forMillis(now + 86400_000L);
        boolean differs = tomorrow[0] != a[0] || tomorrow[1] != a[1];
        assertTrue("بكرة آية تانية", differs);

        // المصحف كله: أول آية، آخر آية، وكل فهرس بيرجع آية موجودة فعلًا
        int[] first = DailyVerse.byIndex(0);
        assertEquals(1, first[0]);
        assertEquals(1, first[1]);
        int[] last = DailyVerse.byIndex(DailyVerse.TOTAL_AYAHS - 1);
        assertEquals("آخر آية في المصحف = الناس ٦", 114, last[0]);
        assertEquals(6, last[1]);
        for (int i = 0; i < DailyVerse.TOTAL_AYAHS; i += 97) {
            int[] r = DailyVerse.byIndex(i);
            assertNotNull("نص موجود للفهرس " + i, DailyVerse.text(r[0], r[1]));
        }

        String text = DailyVerse.text(a[0], a[1]);
        assertNotNull("نص الآية موجود", text);
        assertTrue("النص مش فاضي", text.length() > 10);
        // النص لازم يكون هو نفسه اللي في المصحف بالحرف
        assertEquals("النص من المصحف بالحرف", QuranData.get().surah(a[0]).ayat[a[1] - 1], text);
    }

    @Test
    public void screenShowsTodayVerseWithItsReference() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        loadQuran(c);
        DailyReminderActivity a = Robolectric.buildActivity(DailyReminderActivity.class,
                new Intent(c, DailyReminderActivity.class)).setup().get();
        idle(400);
        View root = a.getWindow().getDecorView();

        int[] ref = DailyVerse.today();
        String label = DailyVerse.label(ref[0], ref[1]);
        assertTrue("المرجع ظاهر: " + label, hasTextContaining(root, label));
        String verse = DailyVerse.text(ref[0], ref[1]);
        assertTrue("نص الآية ظاهر", hasTextContaining(root, verse.substring(0, 20)));
        assertTrue("فيه سطر المصدر", hasTextContaining(root, "tanzil.net"));

        // حديث اليوم: نص من الملف بالحرف + تخريجه + مصدره
        assertTrue("فيه حديث", hasTextContaining(root, "رياض الصالحين"));
        DailyHadith.Item h = DailyHadith.today();
        assertNotNull("حديث اليوم موجود", h);
        assertTrue("نص الحديث ظاهر", hasTextContaining(root, h.text.substring(0, 25)));
        if (h.takhrij.length() > 0) {
            assertTrue("التخريج ظاهر: " + h.takhrij, hasTextContaining(root, h.takhrij));
        }
        assertTrue("مصدر الحديث ظاهر", hasTextContaining(root, "sunnah.com"));

        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        idle(200);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + "daily.png");
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }
}
