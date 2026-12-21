package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.os.Looper;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;

/**
 * ترتيب الطابور لازم يكون ترتيب المصحف: كل جزء بيدّي سوره بالترتيب الصاعد،
 * وأول سورة في الجزء هي بدايته وآخرها اللي قبل بداية الجزء اللي بعده.
 */
@RunWith(RobolectricTestRunner.class)
public class QuranPlaylistOrderTest {

    private void idle() {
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
    public void juzStartsAreInMushafOrder() throws Exception {
        QuranData d = load();
        QuranData.Juz[] juzs = d.juzs();
        assertEquals("٣٠ جزء", 30, juzs.length);
        for (int i = 0; i < juzs.length; i++) {
            assertEquals("ترتيب الجزء", i + 1, juzs[i].n);
            if (i > 0) {
                QuranData.Juz prev = juzs[i - 1];
                QuranData.Juz cur = juzs[i];
                assertTrue("بداية الجزء " + (i + 1) + " بعد اللي قبله",
                        cur.surah > prev.surah
                                || (cur.surah == prev.surah && cur.ayah > prev.ayah));
            }
        }
    }

    @Test
    public void defaultQueueIsWholeMushafInOrder() throws Exception {
        int[] q = QuranPlayerActivity.fullMushaf();
        assertEquals("114 سورة", 114, q.length);
        assertEquals("من الفاتحة", 1, q[0]);
        assertEquals("لآخر الناس", 114, q[113]);
        for (int i = 1; i < q.length; i++) {
            assertEquals("ترتيب المصحف بخطوة واحدة", q[i - 1] + 1, q[i]);
        }
    }

    @Test
    public void surahOrJuzIsAStartPointInsideTheWholeMushaf() throws Exception {
        QuranData d = load();
        QuranData.Juz[] juzs = d.juzs();
        int[] q = QuranPlayerActivity.fullMushaf();
        assertEquals("من غير اختيار: الفاتحة", 0, QuranPlayerActivity.startPos(d, 0, 0));
        assertEquals("اختيار سورة 36", 35, QuranPlayerActivity.startPos(d, 36, 0));
        for (int j = 1; j <= 30; j++) {
            int pos = QuranPlayerActivity.startPos(d, 0, j);
            assertEquals("بداية الجزء " + j + " جوه الطابور الكامل",
                    juzs[j - 1].surah - 1, pos);
            assertEquals("السورة عند الموضع ده هي أول سورة في الجزء " + j,
                    juzs[j - 1].surah, q[pos]);
        }
        int from = QuranPlayerActivity.startPos(d, 0, 30);
        assertTrue("الجزء 30 بيوصل لآخر المصحف", from < 114);
        for (int i = from + 1; i < q.length; i++) {
            assertEquals("الترتيب بعد نقطة البداية", q[i - 1] + 1, q[i]);
        }
    }

    /** بداية الجزء: آية-بآية تبدأ من أول آية في الجزء، وملف السورة من أول السورة. */
    @Test
    public void juzStartAyahMatchesTheAyahReciterOnly() throws Exception {
        QuranData d = load();
        QuranData.Juz[] juzs = d.juzs();
        // جزء ٢ بيبدأ عند ٢:١٤٢
        org.junit.Assert.assertEquals(2, juzs[1].surah);
        org.junit.Assert.assertEquals(142, juzs[1].ayah);
        org.junit.Assert.assertEquals("قارئ آية-بآية: أول آية في الجزء",
                142, QuranPlayerActivity.startAyah(d, 0, 2, true));
        org.junit.Assert.assertEquals("قارئ ملف سورة: من أول السورة",
                1, QuranPlayerActivity.startAyah(d, 0, 2, false));
        org.junit.Assert.assertEquals("اختيار سورة: من أولها",
                1, QuranPlayerActivity.startAyah(d, 5, 0, true));
        org.junit.Assert.assertEquals("من غير اختيار",
                1, QuranPlayerActivity.startAyah(d, 0, 0, true));
        for (int j = 1; j <= 30; j++) {
            org.junit.Assert.assertEquals("أول آية في الجزء " + j,
                    juzs[j - 1].ayah, QuranPlayerActivity.startAyah(d, 0, j, true));
            org.junit.Assert.assertEquals("الموضع بيشاور على سورة الجزء " + j,
                    juzs[j - 1].surah, QuranPlayerActivity.fullMushaf()[QuranPlayerActivity.startPos(d, 0, j)]);
        }
    }
}
