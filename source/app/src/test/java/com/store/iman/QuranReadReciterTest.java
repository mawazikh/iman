package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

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

/**
 * اختيار القارئ في القراءة منفصل عن الاستماع:
 * شاشة القراءة بتحفظ قارئها في مفتاح لوحده، واختيار الاستماع ما بيتغيّرش،
 * وقايمة القراءة فيها القراء آية بآية بس (محمد رفعت مش فيها).
 */
@RunWith(RobolectricTestRunner.class)
public class QuranReadReciterTest {

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void collect(View v, java.util.List<TextView> out) {
        if (v instanceof TextView) out.add((TextView) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    @Test
    public void readingPickerKeepsItsOwnReciter() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        QuranData.preload(ctx, null);
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            idle();
            Thread.sleep(50);
        }
        assertNotNull(QuranData.get().reciter("Abdul_Basit_Murattal_192kbps"));

        Prefs prefs = new Prefs(ctx);
        prefs.setQuranReciter("off_muaiqly");   // اختيار الاستماع
        prefs.setQuranReadReciter("");         // لسه مفيش اختيار للقراءة

        Intent i = new Intent(ctx, RecitersActivity.class)
                .putExtra(RecitersActivity.EXTRA_ONLY_FULL, true);
        RecitersActivity a = Robolectric.buildActivity(RecitersActivity.class, i).setup().get();
        idle();

        java.util.List<TextView> all = new java.util.ArrayList<>();
        collect(a.getWindow().getDecorView(), all);

        TextView refaat = null, basit = null;
        for (TextView t : all) {
            CharSequence s = t.getText();
            if (s == null) continue;
            if ("محمد رفعت".contentEquals(s)) refaat = t;
            if (basit == null && "عبد الباسط عبد الصمد (مرتل)".contentEquals(s)) basit = t;
        }
        assertNull("محمد رفعت مالوش آية بآية، المفروض مايظهرش في قايمة القراءة", refaat);
        assertNotNull("قارئ آية بآية ظاهر في القايمة", basit);

        ((View) basit.getParent().getParent()).performClick();
        idle();

        assertEquals("قارئ القراءة اتسجّل لوحده",
                "Abdul_Basit_Murattal_192kbps", prefs.getQuranReadReciter());
        assertEquals("اختيار الاستماع ما اتغيّرش", "off_muaiqly", prefs.getQuranReciter());
    }
}
