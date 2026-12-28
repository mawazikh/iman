package com.store.iman;

import static org.junit.Assert.assertEquals;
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
import org.robolectric.shadows.ShadowLooper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * تصفير العدادات: الدخول على شاشة الأذكار (المربعات) بيصفّر،
 * فالعدّ لـ٣/٣ في قسم الصلاة، الخروج للرئيسية، الدخول تاني على الأذكار، فتح القسم → ٠/٣.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class AdhkarResetTest {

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

    private static TextView textIs(View root, String want) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof TextView) {
                String t = ((TextView) v).getText() == null ? "" : ((TextView) v).getText().toString();
                if (t.equals(want)) return (TextView) v;
            }
        }
        return null;
    }

    private static AdhkarSectionActivity prayerSection() {
        Intent in = new Intent(RuntimeEnvironment.getApplication(), AdhkarSectionActivity.class);
        in.putExtra(AdhkarSectionActivity.EXTRA_SECTION, AdhkarSections.TAB_PRAYER);
        AdhkarSectionActivity a = Robolectric.buildActivity(AdhkarSectionActivity.class, in).setup().get();
        idle(400);
        return a;
    }

    /** أول عداد في القسم: TextView نصه رقم عربي جوه أب قابل للضغط. */
    private static TextView firstCounter(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (!(v instanceof TextView)) continue;
            String t = ((TextView) v).getText() == null ? "" : ((TextView) v).getText().toString();
            if (!t.matches("[٠-٩]+")) continue;
            View p = (View) v.getParent();
            if (p != null && p.isClickable()) return (TextView) v;
        }
        return null;
    }

    @Test
    public void counterResetsOnReentry() {
        Context ctx = RuntimeEnvironment.getApplication();
        Hisn.load(ctx);
        for (int i = 0; i < 100 && !Hisn.isLoaded(); i++) {
            idle(50);
        }

        // ١) دخول على شاشة الأذكار (المربعات) — بيصفّر
        AdhkarActivity main1 = Robolectric.buildActivity(AdhkarActivity.class).setup().get();
        idle(400);

        // ٢) قسم الصلاة: نضغط العداد لحد آخره
        AdhkarSectionActivity sec1 = prayerSection();
        TextView counter = firstCounter(sec1.getWindow().getDecorView());
        assertNotNull("فيه عداد في قسم الصلاة", counter);
        assertEquals("العداد بيبدأ من صفر", "٠", counter.getText().toString());
        View bump = (View) counter.getParent();
        int clicks = 0;
        for (int i = 0; i < 60; i++) {
            String before = counter.getText().toString();
            bump.performClick();
            idle(40);
            if (counter.getText().toString().equals(before)) break;   // خلص عدّاده
            clicks++;
        }
        assertTrue("العداد بيزيد بالضغط: " + clicks, clicks > 0);
        String before = counter.getText().toString();
        System.out.println("RESET-TEST clicks=" + clicks + " final=" + before);

        // ٣) رجوع: القسم بيتقفل، والشاشة الرئيسية بتتقفل
        sec1.finish();
        idle(150);
        assertTrue("section finished", sec1.isFinishing());
        main1.finish();
        idle(150);

        // ٤) الدخول تاني: العداد رجع صفر
        AdhkarActivity main2 = Robolectric.buildActivity(AdhkarActivity.class).setup().get();
        idle(300);
        AdhkarSectionActivity sec2 = prayerSection();
        TextView again = firstCounter(sec2.getWindow().getDecorView());
        assertNotNull("فيه عداد بعد الدخول التاني", again);
        assertEquals("العداد رجع صفر بعد الدخول التاني", "٠", again.getText().toString());
        assertTrue("العداد مش فاضل على آخر قيمة", !again.getText().toString().equals(before));
    }
}
