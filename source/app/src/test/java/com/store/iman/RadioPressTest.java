package com.store.iman;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;

/** ضغطة على زرار الإذاعة لازم توصل للـlistener وتبدأ التشغيل (أو تدخل حالة خطأ). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class RadioPressTest {

    private static void idle(int rounds) throws Exception {
        for (int i = 0; i < rounds; i++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(30);
        }
    }

    /** آخر عنصر في شريط الإذاعة هو دايرة التشغيل/الإيقاف. */
    private static View playButton(View v) {
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = g.getChildCount() - 1; i >= 0; i--) {
                View found = playButton(g.getChildAt(i));
                if (found != null) return found;
            }
        }
        return v != null && v.isClickable() ? v : null;
    }

    @Test
    public void pressingTheRadioButtonStartsPlayback() throws Exception {
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle(6);

        Field f = MainActivity.class.getDeclaredField("radioBarBox");
        f.setAccessible(true);
        ViewGroup bar = (ViewGroup) f.get(a);
        assertNotNull("شريط الإذاعة موجود", bar);

        int before = Radio.state();
        System.out.println("BEFORE|state=" + before + "|children=" + bar.getChildCount());

        View btn = bar.getChildAt(bar.getChildCount() - 1);
        assertTrue("آخر عنصر في الشريط هو زرار التشغيل", btn.isClickable());
        btn.performClick();
        idle(10);

        int after = Radio.state();
        System.out.println("AFTER|state=" + after);
        assertTrue("الضغطة وصلت وبدأت التشغيل (LOADING أو PLAYING أو ERROR بدل ما تفضل واقفة)",
                after == Radio.LOADING || after == Radio.PLAYING || after == Radio.ERROR);
    }
}
