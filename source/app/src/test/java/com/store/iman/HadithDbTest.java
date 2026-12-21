package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

/** يبني قاعدة الأحاديث الحقيقية من الأصول ويجرّب البحث عليها. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class HadithDbTest {

    private static HadithDb built;

    private HadithDb db() throws Exception {
        if (built == null) {
            Context ctx = RuntimeEnvironment.getApplication();
            HadithDb d = new HadithDb(ctx);
            if (!d.isReady()) d.build(null);
            built = d;
        }
        return built;
    }

    @Test
    public void buildsAllHadithsAndBooks() throws Exception {
        HadithDb d = db();
        assertEquals(31826, d.count());
        assertTrue(d.books().size() >= 9);
        // الطبعة موجودة لكل كتاب (من collections_meta.json)
        for (HadithDb.Book b : d.books()) {
            assertFalse("طبعة الكتاب: " + b.key, b.edition == null || b.edition.trim().isEmpty());
        }
    }

    @Test
    public void bookPageLoads() throws Exception {
        List<HadithDb.Row> rows = db().byBook("bukhari", 5, 0);
        assertEquals(5, rows.size());
        assertEquals("صحيح البخاري", rows.get(0).bookName);
        assertFalse(rows.get(0).text.trim().isEmpty());
    }

    @Test
    public void searchFindsPhraseWithoutTashkeel() throws Exception {
        List<HadithDb.Row> rows = db().search("الصلاة خير من النوم", 20);
        assertFalse("لازم تكون فيه نتائج", rows.isEmpty());
        for (HadithDb.Row r : rows) {
            String norm = ArabicNormalize.normalize(r.text);
            assertTrue(norm.contains("الصلاه"));
            assertTrue(norm.contains("خير"));
            assertTrue(norm.contains("النوم"));
        }
    }

    @Test
    public void searchIgnoresTashkeelInQuery() throws Exception {
        int plain = db().search("الرحمن", 20).size();
        int vocalized = db().search("الرَّحْمَٰن", 20).size();
        assertTrue(plain > 0);
        assertEquals(plain, vocalized);
    }

    @Test
    public void searchRequiresAllWords() throws Exception {
        int both = db().search("الصلاة الزكاة", 20).size();
        int one = db().search("الصلاة", 20).size();
        assertTrue(one > 0);
        assertTrue("AND لازم يقلل النتائج", both <= one);
    }

    @Test
    public void searchRanksByOccurrence() throws Exception {
        List<HadithDb.Row> rows = db().search("الصلاة", 10);
        assertTrue(rows.size() > 1);
        for (int i = 1; i < rows.size(); i++) {
            assertTrue(rows.get(i - 1).score >= rows.get(i).score);
        }
    }

    @Test
    public void detailHasGrades() throws Exception {
        List<HadithDb.Row> rows = db().byBook("bukhari", 1, 0);
        HadithDb.Row full = db().byId(rows.get(0).id);
        assertTrue(full.text.length() > 20);
        assertTrue("الدرجة من المصدر: " + full.gradesJson, full.gradesJson.contains("صحيح"));
    }
}
