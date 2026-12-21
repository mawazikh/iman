package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** بحث الفقه الشامل: الفهرس المبني وقت البيلد + البحث + الأرقام الحقيقية. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class FiqhSearchTest {

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static boolean contains(View root, String part) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null && t.toString().contains(part)) return true;
            }
        }
        return false;
    }

    @Test
    public void indexHasAllTopicsAndSearchIsFast() {
        Context c = RuntimeEnvironment.getApplication();
        FiqhSearch.load(c);
        assertTrue("الفهرس اتحمّل", FiqhSearch.isLoaded());
        assertEquals("١٠١١ موضوع", 1011, FiqhSearch.topicsCount());

        long loadMs = FiqhSearch.lastLoadMs;
        System.out.println("FIQH index load ms = " + loadMs);

        // ٢٠ كلمة بحث مختلفة، ونقيس المتوسط
        String[] queries = {"زكاة", "صلاة", "وضوء", "صيام", "حج", "نكاح", "طلاق", "ميراث",
                "بيع", "ربا", "أضحية", "عقيقة", "جنائز", "جمعة", "اعتكاف", "تيمم",
                "مسح", "أذان", "إمامة", "نفقة"};
        long total = 0;
        int withResults = 0;
        for (String q : queries) {
            List<FiqhSearch.Match> r = FiqhSearch.search(c, q, 50);
            total += FiqhSearch.lastQueryMs;
            if (!r.isEmpty()) withResults++;
        }
        long avg = total / queries.length;
        System.out.println("FIQH search avg ms = " + avg + " over " + queries.length + " queries");
        assertTrue("كل الكلمات ليها نتايج: " + withResults, withResults == queries.length);
        assertTrue("التحميل أقل من ٣ ثواني: " + loadMs, loadMs < 3000);
        assertTrue("متوسط البحث أقل من ٢٠٠ مللي: " + avg, avg < 200);
    }

    @Test
    public void matchesWholeWordsAndPutsTheFullPhraseFirst() {
        Context c = RuntimeEnvironment.getApplication();
        FiqhSearch.load(c);

        // «الفطر» لازم تتطابق ككلمة كاملة، مش جوه «الفطرة»
        List<FiqhSearch.Match> single = FiqhSearch.search(c, "الفطر", 50);
        for (FiqhSearch.Match m : single) {
            assertFalse("«الفطر» جوه «الفطرة»: " + m.name,
                    m.name.contains("الفطرة") || m.name.contains("ما يسن عند الاحتضار"));
        }

        // جملة من كلمتين: اللي فيها الجملة كاملة الأول، والترتيب مايل لتحت
        List<FiqhSearch.Match> r = FiqhSearch.search(c, "زكاة الفطر", 50);
        assertFalse("فيه نتايج لـ«زكاة الفطر»", r.isEmpty());
        assertEquals("الأول فيه الجملة كاملة", 2, r.get(0).rank);
        assertTrue("اسم أول نتيجة: " + r.get(0).name, r.get(0).name.contains("زكاة الفطر"));
        for (int i = 1; i < r.size(); i++) {
            assertTrue("الترتيب مايل: " + r.get(i - 1).rank + " قبل " + r.get(i).rank,
                    r.get(i - 1).rank >= r.get(i).rank);
        }

        // الجملة كاملة بتقفل الباب على الحشو: كل النتايج فيها الجملة (مش كلمات متفرقة)
        for (FiqhSearch.Match m : r) {
            assertTrue("نتيجة فيها الجملة كاملة: " + m.name, m.rank >= 1);
        }
        assertFalse("مش بحث كلمات متفرقة", FiqhSearch.lastQueryLoose);

        // كلمة مش موجودة: مفيش نتايج خالص (مش حشو)
        assertTrue("مفيش نتايج لـ«زكاة البطيخ»", FiqhSearch.search(c, "زكاة البطيخ", 50).isEmpty());
    }

    @Test
    public void findsTheRightTopicAndOpensIt() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        FiqhSearch.load(c);

        List<FiqhSearch.Match> r = FiqhSearch.search(c, "زكاة الفطر", 50);
        assertFalse("فيه نتايج", r.isEmpty());
        assertNotNull(r.get(0).chapterName);

        // الشاشة: نكتب في المربع والنتايج تظهر، ودوسة تفتح الموضوع
        FiqhActivity a = Robolectric.buildActivity(FiqhActivity.class).setup().get();
        idle(300);
        View root = a.getWindow().getDecorView();
        EditText box = a.searchForTest();
        assertNotNull("مربع البحث فوق الأبواب", box);
        box.setText("زكاة الفطر");
        View resultsBox = null;
        for (int i = 0; i < 60 && resultsBox == null; i++) {
            idle(100);
            Thread.sleep(20);
            List<View> now = new ArrayList<>();
            collect(root, now);
            for (View v : now) {
                CharSequence d = v.getContentDescription();
                if (d != null && "نتايج البحث".equals(d.toString())) resultsBox = v;
            }
        }
        assertNotNull("صندوق النتايج", resultsBox);
        ViewGroup rowsBox = (ViewGroup) resultsBox;
        assertTrue("فيه سطور نتايج: " + rowsBox.getChildCount(), rowsBox.getChildCount() > 0);
        View firstRow = rowsBox.getChildAt(0);
        assertTrue("السطر بيفتح الموضوع", firstRow.isClickable());
        // لقطة للشاشة وهي بتعرض نتايج البحث
        // اللقطة: الشاشة زي ما هي متبنية من الـsetup، من غير أي measure يدوي
        idle(300);
        android.graphics.Bitmap bmp = com.store.iman.Visual.draw(root);
        java.io.File f = new java.io.File("/tmp/fiqh/fiqh-search.png");
        f.getParentFile().mkdirs();
        java.io.FileOutputStream out = new java.io.FileOutputStream(f);
        bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
        out.close();

        firstRow.performClick();
        Intent next = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull("فتح شاشة الموضوع", next);
        assertEquals(FiqhTopicActivity.class.getName(), next.getComponent().getClassName());
        assertTrue("بياخد رقم الباب", next.hasExtra(FiqhTopicActivity.EXTRA_CHAPTER));
        assertTrue("بياخد رقم الموضوع", next.hasExtra(FiqhTopicActivity.EXTRA_TOPIC));
    }
}
