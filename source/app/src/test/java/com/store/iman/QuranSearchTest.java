package com.store.iman;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.util.List;

import android.os.Looper;

/**
 * بحث المصحف بمطابقة الكلمة كاملة: «مع» ماتجيبش «معهم» ولا «جمع».
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class QuranSearchTest {

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private QuranData load() throws Exception {
        final boolean[] ok = {false};
        QuranData.preload(RuntimeEnvironment.getApplication(), new QuranData.Ready() {
            @Override
            public void onReady(boolean ready) {
                ok[0] = ready;
            }
        });
        for (int i = 0; i < 200 && !ok[0]; i++) {
            idle();
            Thread.sleep(50);
        }
        return QuranData.get();
    }

    @Test
    public void wholeWordOnly() throws Exception {
        QuranData data = load();
        assertTrue("النص اتحمّل", data != null && data.isLoaded());
        List<QuranData.Hit> hits = data.search("مع", 200);
        assertTrue("فيه نتايج", !hits.isEmpty());
        for (QuranData.Hit h : hits) {
            String norm = ArabicNormalize.normalize(h.text);
            assertTrue("«مع» لازم تيجي كلمة لوحدها: " + h.surah + ":" + h.ayah + " — " + norm,
                    QuranData.hasWord(norm, "مع"));
            assertFalse("مش المفروض تطابق «معهم» لوحدها: " + h.surah + ":" + h.ayah,
                    norm.replace("مع", "").trim().isEmpty() && norm.indexOf("معهم") >= 0);
        }
    }

    @Test
    public void longerWordIsFoundOnItsOwn() throws Exception {
        QuranData data = load();
        assertTrue("النص اتحمّل", data != null && data.isLoaded());
        List<QuranData.Hit> hits = data.search("معهم", 50);
        assertTrue("«معهم» ليها نتايج", !hits.isEmpty());
        for (QuranData.Hit h : hits) {
            String norm = ArabicNormalize.normalize(h.text);
            assertTrue("«معهم» كلمة كاملة", QuranData.hasWord(norm, "معهم"));
        }
    }

    @Test
    public void hasWordRespectsBoundaries() {
        assertTrue(QuranData.hasWord("إن الله مع الصابرين", "مع"));
        assertFalse(QuranData.hasWord("إن الله معهم", "مع"));
        assertFalse(QuranData.hasWord("جمع المال", "مع"));
        assertTrue(QuranData.hasWord("مع", "مع"));
        assertTrue(QuranData.hasWord("وكان مع", "مع"));
        assertFalse(QuranData.hasWord("معاوية", "مع"));
    }
}
