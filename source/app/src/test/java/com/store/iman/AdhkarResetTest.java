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

        // ٢) قسم الصلاة: عدّ لـ٣/٣
        AdhkarSectionActivity sec1 = prayerSection();
        TextView zero = textIs(sec1.getWindow().getDecorView(), "٠ / ٣");
        assertNotNull("counter 0/3", zero);
        for (int i = 0; i < 3; i++) {
            zero.performClick();
            idle(80);
        }
        TextView done = textIs(sec1.getWindow().getDecorView(), "٣ / ٣");
        assertNotNull("counter 3/3", done);
        String before = done.getText().toString();

        // ٣) رجوع: القسم بيتقفل، والشاشة الرئيسية بتتقفل زي الرجوع للرئيسية
        sec1.finish();
        idle(150);
        assertTrue("section finished", sec1.isFinishing());
        main1.finish();
        idle(150);

        // ٤) الدخول تاني على الأذكار ثم القسم
        AdhkarActivity main2 = Robolectric.buildActivity(AdhkarActivity.class).setup().get();
        idle(300);
        AdhkarSectionActivity sec2 = prayerSection();
        TextView again = textIs(sec2.getWindow().getDecorView(), "٠ / ٣");
        assertNotNull("counter back to 0/3", again);
        String after = again.getText().toString();
        assertTrue("٣ / ٣ مش المفروض تفضل", textIs(sec2.getWindow().getDecorView(), "٣ / ٣") == null);

        System.out.println("RESET-TEST before=" + before + " after_reentry=" + after);
        assertEquals("٣ / ٣", before);
        assertEquals("٠ / ٣", after);
    }
}
