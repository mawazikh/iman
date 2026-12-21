package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** نص العدّاد + إن زرار «سجل المنبهات» اتشال من الإعدادات (قرار المستخدم). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class PrayerCountdownTest {

    private static long h(int hours, int minutes) {
        return hours * 3600000L + minutes * 60000L;
    }

    @Test
    public void wholeHoursHaveNoZeroMinutes() {
        String s = MainActivity.countdownText(h(2, 0));
        System.out.println("COUNT 2h -> " + s);
        assertEquals("٢ ساعة", s);
        assertEquals("١ ساعة", MainActivity.countdownText(h(1, 0)));
        assertEquals("٣ ساعة", MainActivity.countdownText(h(3, 0)));
    }

    @Test
    public void hoursWithMinutesStayAsBefore() {
        assertEquals("٢ ساعة و٥ دقيقة", MainActivity.countdownText(h(2, 5)));
        assertEquals("١ ساعة و٥٩ دقيقة", MainActivity.countdownText(h(1, 59)));
    }

    @Test
    public void minutesOnly() {
        assertEquals("٤٥ دقيقة", MainActivity.countdownText(45 * 60000L));
        assertEquals("١ دقيقة", MainActivity.countdownText(60000L));
        assertEquals("٥٩ دقيقة", MainActivity.countdownText(59 * 60000L));
    }

    @Test
    public void lastMinuteCountsSeconds() {
        assertEquals("٥٩ ثانية", MainActivity.countdownText(59000L));
        assertEquals("٤٥ ثانية", MainActivity.countdownText(45000L));
        assertEquals("١ ثانية", MainActivity.countdownText(1000L));
        assertEquals("١ ثانية", MainActivity.countdownText(1L));
        assertEquals("١ ثانية", MainActivity.countdownText(0L));
        for (long ms = 0; ms < 60000L; ms += 1000L) {
            String s = MainActivity.countdownText(ms);
            assertTrue("الثانية الأخيرة لازم تكون بالثواني: " + s, s.contains("ثانية"));
        }
    }

    @Test
    public void alarmLogButtonStaysInSettings() {
        SettingsActivity a = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        View root = a.getWindow().getDecorView();
        String found = findButton(root, "سجل المنبهات");
        System.out.println("SETTINGS_ALARM_LOG_BUTTON=" + (found == null ? "absent" : found));
        assertNotNull("زرار «سجل المنبهات» اتشال — قرار المستخدم إنه يفضل", found);
    }

    private String findButton(View v, String label) {
        if (v instanceof Button) {
            CharSequence t = ((Button) v).getText();
            if (t != null && t.toString().contains(label)) return t.toString();
        }
        if (v instanceof TextView && !(v instanceof Button)) {
            CharSequence t = ((TextView) v).getText();
            if (t != null && t.toString().contains(label)) return t.toString();
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                String r = findButton(g.getChildAt(i), label);
                if (r != null) return r;
            }
        }
        return null;
    }
}
