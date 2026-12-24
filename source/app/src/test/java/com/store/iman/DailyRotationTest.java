package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashSet;
import java.util.Set;

/** حديث اليوم لازم يتغيّر كل يوم فعلاً، ومجموعة الأحاديث القصيرة كبيرة كفاية. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class DailyRotationTest {

    @Test
    public void hadithChangesEveryDay() throws Exception {
        Activity a = Robolectric.buildActivity(AdhkarActivity.class).setup().get();
        DailyHadith.load(a);
        assertTrue("الأحاديث اتحمّلت", DailyHadith.isLoaded());
        int total = DailyHadith.all().size();
        System.out.println("HADITH|total=" + total);

        long base = System.currentTimeMillis();
        Set<Integer> numbers = new HashSet<Integer>();
        String prev = null;
        int repeats = 0;
        for (int d = 0; d < 60; d++) {
            DailyHadith.Item it = DailyHadith.fittingForMillis(base + d * 86400000L, 120);
            assertTrue(it != null);
            numbers.add(it.number);
            if (prev != null && prev.equals(it.text)) repeats++;
            prev = it.text;
        }
        System.out.println("ROTATION|days=60|distinct=" + numbers.size() + "|repeats=" + repeats);
        assertTrue("الحديث بيتغيّر كل يوم", numbers.size() >= 40);
        assertEquals("مفيش يومين ورا بعض بنفس الحديث", 0, repeats);
        assertTrue("فيه أحاديث كفاية", total >= 100);
    }
}
