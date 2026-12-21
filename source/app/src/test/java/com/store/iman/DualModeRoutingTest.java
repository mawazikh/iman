package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** الوضع بيتحدد من الشاشة: الاستماع = ملف السورة الكاملة، المصحف = طابور آيات عشان التظليل. */
@RunWith(RobolectricTestRunner.class)
public class DualModeRoutingTest {

    private static QuranData load() throws Exception {
        QuranData.preload(RuntimeEnvironment.getApplication(), null);
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper();
            Thread.sleep(50);
        }
        assertTrue(QuranData.get().isLoaded());
        return QuranData.get();
    }

    @Test
    public void listeningUsesSurahFileAndMushafUsesAyahFiles() throws Exception {
        QuranData d = load();
        QuranData.Reciter r = d.reciter("Abdurrahmaan_As-Sudais_192kbps");
        assertNotNull(r);
        assertTrue(d.hasSurahFile(r));

        assertTrue("الاستماع لازم يستخدم ملف السورة",
                QuranPlaybackService.wantsSurahFile(r, 0, 0, true, d.hasSurahFile(r)));

        assertFalse("المصحف لازم يمشي آية بآية",
                QuranPlaybackService.wantsSurahFile(r, 144, 6, false, d.hasSurahFile(r)));
        String a1 = d.audioUrl(r, 6, 1);
        String a2 = d.audioUrl(r, 6, 2);
        assertNotNull(a1);
        assertNotNull(a2);
        assertTrue("كل آية ليها ملف لوحدها عشان التظليل", !a1.equals(a2));

        // الجزء: من شاشة الاستماع بس بطابور آيات (بيبدأ وينتهي في نص سورة).
        assertFalse("الجزء لازم يمشي آية بآية",
                QuranPlaybackService.wantsSurahFile(r, 0, 0, false, d.hasSurahFile(r)));

        String file = d.surahFileUrl(r, 6);
        assertNotNull(file);
        assertTrue("ملف السورة مش من مصدر الآيات", !file.startsWith(r.base));
        assertEquals("نفس ملف السورة لكل آية في السورة", file, d.surahFileUrl(r, 6));
    }
}
