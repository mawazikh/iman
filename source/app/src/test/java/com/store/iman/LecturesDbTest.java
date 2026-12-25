package com.store.iman;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * كتالوج خطب ودروس: بناء القاعدة من الملف المضغوط، عدد الصفوف في كل جدول،
 * والبحث العربي في العناوين (بالتطبيع: ة/ه، التشكيل، الهمزات).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class LecturesDbTest {

    private static LecturesDb built() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        LecturesDb db = new LecturesDb(c);
        if (!db.isReady()) db.build(null);
        return db;
    }

    @Test
    public void buildsAndCounts() throws Exception {
        LecturesDb db = built();
        System.out.println("COUNTS " + db.counts());
        assertEquals("أقسام", 15, db.count("sections"));
        assertEquals("شيوخ", 33, db.count("sheikhs"));
        assertEquals("فيديوهات", 171, db.count("videos"));
        assertEquals("ربط أقسام", 171, db.count("video_sections"));
        assertEquals("بحث FTS", 171, db.count("video_fts"));

        int has = 0, none = 0;
        for (LecturesDb.Sheikh s : db.sheikhs()) {
            if ("has_content".equals(s.status)) has++; else none++;
        }
        System.out.println("SHEIKHS has_content=" + has + " no_content=" + none);
        assertEquals("اللي عندهم محتوى", 19, has);
        assertEquals("اللي مالهمش", 14, none);

        List<LecturesDb.Section> secs = db.sections();
        assertEquals("اسم أول قسم", "خطب الجمعة والخطب العامة", secs.get(0).name);
        System.out.println("SECTION1 count=" + secs.get(0).count);
        assertEquals("فيديوهات القسم الأول", 171, secs.get(0).count);
    }

    @Test
    public void arabicSearchWorks() throws Exception {
        LecturesDb db = built();

        List<LecturesDb.Video> a = db.search("خطبة", 50);
        System.out.println("SEARCH «خطبة» = " + a.size());
        assertTrue("«خطبة» لازم تلاقي نتايج", a.size() > 0);
        for (int i = 0; i < Math.min(3, a.size()); i++) {
            LecturesDb.Video v = a.get(i);
            System.out.println("  · " + v.title + " — " + v.sheikh + " · " + v.duration + "ث · " + v.published);
        }

        // التطبيع: «خطبه» بالهاء لازم تلاقي «خطبة» بالتاء المربوطة.
        List<LecturesDb.Video> b = db.search("خطبه", 50);
        System.out.println("SEARCH «خطبه» = " + b.size());
        assertEquals("خطبه = خطبة بعد التطبيع", a.size(), b.size());

        // التشكيل بيتشال.
        List<LecturesDb.Video> c = db.search("الخطبة", 50);
        System.out.println("SEARCH «الخطبة» = " + c.size());
        assertTrue("«الخطبة» لازم تلاقي نتايج", c.size() > 0);

        // كلمتين: لازم يكونوا الاتنين في العنوان.
        List<LecturesDb.Video> d = db.search("خطبة الجمعة", 50);
        System.out.println("SEARCH «خطبة الجمعة» = " + d.size());
        assertTrue(d.size() > 0);
        assertTrue("البحث بكلمتين أدق من كلمة", d.size() <= a.size());

        // كلمة مش موجودة.
        List<LecturesDb.Video> e = db.search("زززززز", 10);
        System.out.println("SEARCH «زززززز» = " + e.size());
        assertEquals("مفيش نتايج لكلمة وهمية", 0, e.size());
    }
}
