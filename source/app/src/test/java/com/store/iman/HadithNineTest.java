package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Looper;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;
import java.util.List;

/**
 * القاعدة الجديدة (تسع مجموعات، ترقيم المطبوع): بناء القاعدة من الأصل، أرقام حقيقية
 * للبناء والبحث، والدرجات زي ما المصدر نشرها.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class HadithNineTest {

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    @Test
    public void buildsNewBaseMeasuresAndShootsTheScreen() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        File f = c.getDatabasePath("hadith.db");
        if (f.exists()) f.delete();

        HadithDb db = new HadithDb(c);
        long t0 = System.currentTimeMillis();
        db.build(null);
        long buildMs = System.currentTimeMillis() - t0;
        System.out.println("HADITH build ms = " + buildMs);
        System.out.println("HADITH db bytes = " + c.getDatabasePath("hadith.db").length());

        assertEquals(31826, db.count());
        List<HadithDb.Book> books = db.books();
        assertEquals(9, books.size());
        assertEquals("bukhari", books.get(0).key);
        assertEquals(7563, books.get(0).count);
        assertEquals(3033, books.get(1).count);
        assertEquals(40, books.get(8).count);

        // البحث: متوسط حقيقي على عشر كلمات
        String[] queries = {"الصلاة خير من النوم", "زكاة الفطر", "بر الوالدين",
                "صيام رمضان", "الحج إلى بيت الله", "البيع", "الربا", "الطلاق", "الجهاد", "الوضوء"};
        long total = 0;
        int found = 0;
        for (String q : queries) {
            long s0 = System.currentTimeMillis();
            List<HadithDb.Row> r = db.search(q, 20);
            total += System.currentTimeMillis() - s0;
            if (!r.isEmpty()) found++;
        }
        long avg = total / queries.length;
        System.out.println("HADITH search avg ms = " + avg + " over " + queries.length);
        assertTrue("كل كلمة ليها نتايج: " + found, found == queries.length);
        assertTrue("البحث أقل من ثانية: " + avg, avg < 1000);

        // نص من جوّه حديث طويل لازم يتلقى
        assertFalse(db.search("إنما الأعمال بالنيات", 5).isEmpty());

        // الدرجات زي المصدر: ضعيف بيظهر ضعيف، وفاضي بيظهر «بدون درجة»
        List<HadithDb.Row> rows = db.byBook("muwatta", 1, 0);
        assertEquals("بدون درجة", HadithActivity.verdictOf("muwatta", "موطأ مالك", rows.get(0).gradesJson, null));
        List<HadithDb.Row> abu = db.byBook("abudawud", 200, 0);
        boolean sawWeak = false;
        for (HadithDb.Row r : abu) {
            if ("ضعيف".equals(HadithActivity.verdictOf("abudawud", "سنن أبي داود", r.gradesJson, null))) sawWeak = true;
        }
        assertTrue("فيه ضعيف في أبي داود", sawWeak);

        // لقطة شاشة لقايمة الكتب
        HadithActivity a = Robolectric.buildActivity(HadithActivity.class).setup().get();
        for (int i = 0; i < 40; i++) {
            idle(200);
            Thread.sleep(20);
        }
        idle(500);
        Bitmap bmp = com.store.iman.Visual.draw(a.getWindow().getDecorView());
        File out = new File("/tmp/hadith/1-books.png");
        out.getParentFile().mkdirs();
        FileOutputStream os = new FileOutputStream(out);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
        os.close();
        assertNotNull(bmp);

        // ٢: قايمة أحاديث كتاب (البخاري)
        java.lang.reflect.Method openBook = HadithActivity.class
                .getDeclaredMethod("openBook", String.class, String.class);
        openBook.setAccessible(true);
        openBook.invoke(a, "bukhari", "صحيح البخاري");
        idle(400);
        shoot(a, "/tmp/hadith/2-book-list.png");

        // ٣: كارت حديث من سنن أبي داود (فيه حكم)
        java.lang.reflect.Method openDetail = HadithActivity.class
                .getDeclaredMethod("openDetail", long.class);
        openDetail.setAccessible(true);
        long weakId = -1;
        for (HadithDb.Row r : db.byBook("abudawud", 400, 0)) {
            if ("ضعيف".equals(HadithActivity.verdictOf("abudawud", "سنن أبي داود", r.gradesJson, null))) {
                weakId = r.id;
                break;
            }
        }
        assertTrue("لقيت حديث ضعيف في أبي داود", weakId > 0);
        openDetail.invoke(a, weakId);
        idle(400);
        shoot(a, "/tmp/hadith/3-detail-weak.png");

        // ٤: بحث في كل الأحاديث
        // شاشة جديدة من الجذر: البحث في كل الكتب
        a = Robolectric.buildActivity(HadithActivity.class).setup().get();
        idle(800);
        android.widget.EditText box = null;
        java.util.List<android.view.View> all = new java.util.ArrayList<android.view.View>();
        collect(a.getWindow().getDecorView(), all);
        for (android.view.View v : all) {
            if (v instanceof android.widget.EditText) box = (android.widget.EditText) v;
        }
        assertNotNull("مربع البحث", box);
        box.setText("زكاة الفطر");
        // البحث على خيط خلفي: بنستنى نتيجة حقيقية مش مجرد idle
        boolean gotResults = false;
        for (int i = 0; i < 60 && !gotResults; i++) {
            Thread.sleep(100);
            idle(100);
            java.util.List<android.view.View> now = new java.util.ArrayList<android.view.View>();
            collect(a.getWindow().getDecorView(), now);
            for (android.view.View v : now) {
                if (v instanceof android.widget.TextView) {
                    CharSequence tx = ((android.widget.TextView) v).getText();
                    if (tx != null && tx.toString().contains("نتيجة")) gotResults = true;
                }
            }
        }
        assertTrue("البحث رجّع نتايج على الشاشة", gotResults);
        shoot(a, "/tmp/hadith/4-search.png");
    }

    private static void collect(android.view.View v, java.util.List<android.view.View> out) {
        out.add(v);
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static void shoot(android.app.Activity a, String path) throws Exception {
        Bitmap b = com.store.iman.Visual.draw(a.getWindow().getDecorView());
        File f = new File(path);
        f.getParentFile().mkdirs();
        FileOutputStream os = new FileOutputStream(f);
        b.compress(Bitmap.CompressFormat.PNG, 100, os);
        os.close();
    }
}
