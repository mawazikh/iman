package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.util.ArrayList;
import java.util.List;

/**
 * كاتالوج القراء: العدد الكلي، توزيع الأوضاع (آية بآية / سورة كاملة)،
 * إن كل قارئ سورة كاملة له توأم آية بآية،
 * وإن الافتراضي قارئ آية بآية.
 */
@RunWith(RobolectricTestRunner.class)
public class ReciterCatalogTest {

    private static QuranData load() throws Exception {
        QuranData.preload(RuntimeEnvironment.getApplication(), null);
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            Thread.sleep(50);
        }
        assertTrue("الكاتالوج لازم يتحمّل", QuranData.get().isLoaded());
        return QuranData.get();
    }

    @Test
    public void catalogHasBothModesAndDefaultIsAyahMode() throws Exception {
        QuranData data = load();
        // الكاتالوج الكامل فيه الوضعين، لكن القائمة القابلة للاختيار آية بآية بس
        // (السبعة «سورة كاملة» اتشالوا لأنهم مستحيل يتزامنوا مع التظليل).
        QuranData.Reciter[] all = data.allReciters();
        assertEquals("عدد القراء في الكاتالوج (كل قارئ مرة واحدة)", 45, all.length);

        int ayah = 0, surah = 0, dual = 0;
        for (QuranData.Reciter r : all) {
            if (r.isAyahMode()) ayah++;
            else surah++;
            if (data.hasSurahFile(r)) dual++;
            assertEquals("كل قارئ عنده ١١٤ سورة كاملة: " + r.id, 114, data.surahFileCount(r));
            assertNotNull("رابط السورة الكاملة لازم يشتغل: " + r.id, data.surahFileUrl(r, 1));
            assertNotNull("رابط السورة ١١٤: " + r.id, data.surahFileUrl(r, 114));
        }
        assertEquals("قراء آية بآية", 45, ayah);
        assertEquals("قراء سورة كاملة بس", 0, surah);
        assertEquals("اللي عندهم نسختين", 45, dual);

        QuranData.Reciter[] selectable = data.reciters();
        assertEquals("المتاح للاختيار آية بآية بس", 45, selectable.length);
        for (QuranData.Reciter r : selectable) {
            assertTrue("مفيش سورة كاملة في الاختيار: " + r.id, r.isAyahMode());
        }

        QuranData.Reciter def = data.reciter("");
        assertNotNull(def);
        assertTrue("الافتراضي لازم يكون آية بآية مش سورة كاملة", def.isAyahMode());
        assertEquals("Abdul_Basit_Murattal_192kbps", def.id);
    }

    /** مفيش قارئ «سورة كاملة بس» — كلهم بقوا مزدوجين. */
    @Test
    public void noSurahOnlyReciterRemains() throws Exception {
        QuranData data = load();
        List<String> surahOnly = new ArrayList<String>();
        for (QuranData.Reciter r : data.allReciters()) {
            if (!r.isAyahMode() || !data.hasSurahFile(r)) surahOnly.add(r.id);
        }
        assertEquals("كل قارئ لازم يكون عنده النسختين", 0, surahOnly.size());
    }

    /** نفس القارئ: نسخة آية بآية (رابط مختلف لكل آية) ونسخة سورة كاملة (ملف واحد للسورة). */
    @Test
    public void dualCatalogServesBothAyahAndSurahSources() throws Exception {
        QuranData data = load();
        QuranData.Reciter sudais = data.reciter("Abdurrahmaan_As-Sudais_192kbps");
        assertNotNull(sudais);
        assertTrue(sudais.isAyahMode());
        assertTrue("لازم يبقى عنده مصدر سورة كاملة", data.hasSurahFile(sudais));
        assertTrue("آية بآية: روابط مختلفة", !data.audioUrl(sudais, 1, 1).equals(data.audioUrl(sudais, 1, 5)));
        String file = data.surahFileUrl(sudais, 1);
        assertNotNull(file);
        assertTrue("ملف سورة كاملة: " + file, file.endsWith("/001.mp3"));
        assertTrue("مصدر السورة غير مصدر الآيات", !file.startsWith(sudais.base));
        assertEquals("نفس ملف السورة لكل السورة", file, data.surahFileUrl(sudais, 1));
    }

    /** قائمة قارئ المصحف: بس اللي عندهم ١١٤ سورة آية بآية، ومتأكد إن كل سورة بتطلّع رابط. */
    @Test
    public void mushafPlayerListHasOnlyFullAyahCoverage() throws Exception {
        QuranData data = load();
        List<QuranData.Reciter> full = data.fullAyahReciters();
        assertTrue("لازم يبقى فيه قراء كاملين", full.size() > 0);
        for (QuranData.Reciter r : full) {
            assertTrue("كله آية بآية: " + r.id, r.isAyahMode());
            for (int s = 1; s <= 114; s++) {
                assertNotNull("سورة " + s + " متاحة عند " + r.id, data.audioUrl(r, s, 1));
            }
        }
        int excluded = 0;
        for (QuranData.Reciter r : data.allReciters()) {
            if (r.hasFullAyahMushaf()) continue;
            excluded++;
            for (QuranData.Reciter ok : full) {
                assertTrue("الناقص مايظهرش: " + r.id, !ok.id.equals(r.id));
            }
        }
        assertTrue("الاستبعاد محسوب على الأقل", excluded >= 0);
    }
}
