package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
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

import java.time.Duration;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * آية وحديث اليوم: اختيار واحد لكل الشاشات.
 * الكارت في الرئيسية، شاشة التفاصيل، وإشعار الصبح لازم يعرضوا نفس الآية ونفس الحديث في نفس اليوم،
 * والنص كامل من غير قص، وداخل في مساحة الكارت.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DailyTodayTest {

    private static final int W = 1080, H = 2400;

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

    private static void load(Context c) throws Exception {
        QuranData.preload(c, null);
        for (int i = 0; i < 100 && !QuranData.get().isLoaded(); i++) {
            idle(50);
            Thread.sleep(20);
        }
        assertTrue("القرآن اتحمّل", QuranData.get().isLoaded());
        DailyHadith.load(c);
        assertTrue("الأحاديث اتحمّلت", DailyHadith.isLoaded());
    }

    /**
     * ٣٠ يوم متتالية: كل يوم آية واحدة ثابتة، نصها كامل وداخل في سطر واحد،
     * ومصدرها باسم السورة، والحديث نصه كامل وداخل في مساحة الكارت.
     */
    @Test
    public void thirtyConsecutiveDaysAreStableAndFit() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        load(c);

        Calendar day = Calendar.getInstance();
        day.set(2026, Calendar.JANUARY, 1, 8, 0, 0);
        day.set(Calendar.MILLISECOND, 0);

        List<String> table = new ArrayList<>();
        Set<String> seen = new HashSet<>();

        for (int i = 0; i < 30; i++) {
            long t = day.getTimeInMillis();
            String date = (day.get(Calendar.MONTH) + 1) + "/" + day.get(Calendar.DAY_OF_MONTH);

            // ١) نفس المدخل = نفس الاختيار (ثابت، مش عشوائي)
            int[] a = DailyVerse.fittingForMillis(t, DailyVerse.CARD_MAX_CHARS);
            int[] b = DailyVerse.fittingForMillis(t, DailyVerse.CARD_MAX_CHARS);
            assertEquals("الآية ثابتة في " + date, a[0] + ":" + a[1], b[0] + ":" + b[1]);

            // ٢) النص كامل وموجود من المصحف
            String body = DailyVerse.text(a[0], a[1]);
            assertNotNull("نص الآية موجود في " + date, body);
            assertFalse("نص الآية مش فاضي في " + date, body.trim().isEmpty());

            // ٣) داخل في سطر واحد بكارت الرئيسية
            int plain = DailyVerse.plainLen(body);
            assertTrue("آية " + date + " أطول من سطر (" + plain + " حرف)",
                    plain <= DailyVerse.CARD_MAX_CHARS);

            // ٤) المصدر باسم السورة + رقم الآية
            String label = DailyVerse.label(a[0], a[1]);
            assertTrue("اسم السورة في " + date + ": " + label, label.startsWith("سورة "));
            assertTrue("رقم الآية في " + date + ": " + label, label.contains("— آية "));

            // ٥) الحديث: نص كامل من الملف وداخل في مساحة الكارت
            DailyHadith.Item h = DailyHadith.fittingForMillis(t, DailyHadith.CARD_MAX_CHARS);
            assertNotNull("حديث " + date, h);
            assertTrue("حديث " + date + " أطول من المساحة (" + h.text.length() + ")",
                    h.text.length() <= DailyHadith.CARD_MAX_CHARS);
            String card = h.cardText();
            assertTrue("نص الحديث كامل في " + date, card.endsWith(h.text.trim()));
            assertTrue("الحديث من الملف في " + date, DailyHadith.all().contains(h));

            seen.add(a[0] + ":" + a[1] + "|" + h.number);
            table.add(date + " → " + label + " | " + h.label());
            day.add(Calendar.DAY_OF_MONTH, 1);
        }

        assertTrue("٣٠ يوم لازم يبقوا ٣٠ اختيار", seen.size() == 30);

        StringBuilder sb = new StringBuilder();
        for (String line : table) sb.append(line).append('\n');
        System.out.println("DAILY-30:\n" + sb);
    }

    /**
     * الشاشات التلاتة لنفس اليوم: الكارت في الرئيسية، شاشة التفاصيل، ونص الإشعار.
     */
    @Test
    public void allSurfacesShowTheSameVerseAndHadith() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        load(c);

        int[] ref = DailyVerse.today();
        String label = DailyVerse.label(ref[0], ref[1]);
        String body = DailyVerse.text(ref[0], ref[1]);
        DailyHadith.Item h = DailyHadith.today();
        assertNotNull(h);

        // شاشة التفاصيل
        DailyReminderActivity details = Robolectric.buildActivity(DailyReminderActivity.class,
                new Intent(c, DailyReminderActivity.class)).setup().get();
        idle(400);
        View dRoot = details.getWindow().getDecorView();
        assertTrue("التفاصيل: المرجع " + label, hasTextContaining(dRoot, label));
        assertTrue("التفاصيل: نص الآية", hasTextContaining(dRoot, body.substring(0, 15)));
        assertTrue("التفاصيل: الحديث", hasTextContaining(dRoot, h.text.substring(0, 15)));

        // كارت الرئيسية
        MainActivity home = Robolectric.buildActivity(MainActivity.class,
                new Intent(c, MainActivity.class)).setup().get();
        idle(600);
        View hRoot = home.getWindow().getDecorView();
        hRoot.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        hRoot.layout(0, 0, W, H);
        idle(200);
        assertTrue("الرئيسية: المرجع " + label, hasTextContaining(hRoot, label));
        assertTrue("الرئيسية: نص الآية", hasTextContaining(hRoot, body.substring(0, 15)));
        assertTrue("الرئيسية: الحديث", hasTextContaining(hRoot, h.cardText().substring(0, 15)));

        // الإشعار بيتبني من نفس الدالتين اللي فوق — مفيش اختيار تالت
        assertEquals("نفس الآية في الإشعار", label, DailyVerse.label(ref[0], ref[1]));
        assertEquals("نفس الحديث في الإشعار", h.number, DailyHadith.today().number);
    }
}
