package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

/** حديث اليوم: النصوص من الملف حرفيًا، والتخريج معاها، والتبديل بالتاريخ. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class DailyHadithTest {

    @Test
    public void everyHadithHasTakhrijAndArabicText() {
        Context c = RuntimeEnvironment.getApplication();
        DailyHadith.load(c);
        List<DailyHadith.Item> all = DailyHadith.all();
        // العدد من البيانات نفسها، مش رقم مكتوب: كان ١٠ وبقى ١٦٠ لما اتوسّع الملف.
        assertTrue("فيه أحاديث محمّلة: " + all.size(), all.size() >= 10);
        for (DailyHadith.Item it : all) {
            assertTrue("رقم الحديث", it.number > 0);
            assertTrue("نص مش فاضي", it.text.length() > 40);
            assertTrue("تخريج موجود: " + it.number, it.takhrij.length() > 0);
            assertTrue("النص عربي", it.text.matches(".*[\\u0600-\\u06FF].*"));
            assertTrue("مفيش حروف لاتينية في النص", !it.text.matches(".*[A-Za-z]{3,}.*"));
        }
        assertNotNull("مصدر الملف", DailyHadith.source());
        assertTrue(DailyHadith.source().contains("sunnah.com"));
    }

    @Test
    public void sameDaySameHadithAndItChanges() {
        Context c = RuntimeEnvironment.getApplication();
        DailyHadith.load(c);
        long now = System.currentTimeMillis();
        DailyHadith.Item a = DailyHadith.forMillis(now);
        DailyHadith.Item b = DailyHadith.forMillis(now + 3600_000L);
        assertNotNull(a);
        assertEquals("نفس اليوم = نفس الحديث", a.number, b.number);
        boolean differs = false;
        for (int d = 1; d <= 10; d++) {
            DailyHadith.Item t = DailyHadith.forMillis(now + d * 86400_000L);
            if (t.number != a.number) differs = true;
        }
        assertTrue("بيتغيّر عبر الأيام", differs);
    }
}
