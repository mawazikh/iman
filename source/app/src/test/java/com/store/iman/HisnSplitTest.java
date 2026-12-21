package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.Looper;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.time.Duration;
import java.util.List;

/** كل سورة في كارت لوحدها في كل أقسام الأذكار. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class HisnSplitTest {

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }


    /** نص بلا تشكيل للمقارنة (الملف فيه تشكيل كامل). */
    static String flat(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0x064B && c <= 0x0652) continue;
            if (c >= 0x06D6 && c <= 0x06ED) continue;
            if (c == 0x0670 || c == 0x0640) continue;
            if (c == 0x0671) c = '\u0627';
            if (c == '\u0623' || c == '\u0625' || c == '\u0622') c = '\u0627';
            if (c == '\u0649') c = '\u064A';
            if (c == '\u0629') c = '\u0647';
            b.append(c);
        }
        return b.toString();
    }

    private static Hisn.Chapter chapter(int n) {
        Hisn.Chapter c = Hisn.chapter(n);
        assertNotNull("chapter " + n, c);
        return c;
    }

    private static int count(int... numbers) {
        int n = 0;
        for (int c : numbers) n += chapter(c).adhkar.size();
        return n;
    }

    /** نص فيه أكتر من بسملة معناه إن فيه أكتر من سورة في نفس الكارت. */
    private static boolean oneSurah(Hisn.Dhikr d) {
        return Hisn.splitSurahs(d.text).size() == 1;
    }

    @Test
    public void movedItemsLeaveTheirOldSection() {
        Context ctx = RuntimeEnvironment.getApplication();
        Hisn.load(ctx);
        for (int i = 0; i < 100 && !Hisn.isLoaded(); i++) idle(50);
        assertTrue(Hisn.isLoaded());
        // الاستيقاظ بقى باب ١ لوحده (٤)، والنوم باب ٢٩ بقى قسم مستقل (١٧) — العناصر اتنقلت مش اتشالت
        int[] want = {25, 24, 13, 4, 17};
        for (int tab = 0; tab < AdhkarSections.CHAPTERS.length; tab++) {
            int n = 0;
            for (int c : AdhkarSections.CHAPTERS[tab]) {
                Hisn.Chapter ch = chapter(c);
                for (int i = 0; i < ch.adhkar.size(); i++) if (!AdhkarSections.skip(tab, ch.adhkar.get(i))) n++;
            }
            assertEquals(AdhkarSections.LABELS[tab], want[tab], n);
        }
    }

    @Test
    public void surahsAreSeparateCards() {
        Context ctx = RuntimeEnvironment.getApplication();
        Hisn.load(ctx);
        for (int i = 0; i < 100 && !Hisn.isLoaded(); i++) idle(50);
        assertTrue(Hisn.isLoaded());

        // الأعداد اللي اتغيّرت: المعوذات كانت ٣ سور في ذكر واحد في ٤ أبواب
        assertEquals("أذكار الصباح", 26, count(27));
        assertEquals("أذكار المساء", 24, count(28));
        assertEquals("أذكار الصلاة", 15, count(20, 23, 25, 43));
        assertEquals("أذكار النوم", 21, count(1, 29));
        assertEquals("كل الأبواب", 310, Hisn.totalAdhkar());

        // مفيش ذكر فيه أكتر من سورة بعد التقسيم
        for (Hisn.Chapter c : Hisn.chapters()) {
            for (Hisn.Dhikr d : c.adhkar) {
                assertTrue("باب " + c.number + " فيه ذكر لسه فيه أكتر من سورة: " + d.text.substring(0, Math.min(40, d.text.length())),
                        oneSurah(d));
            }
        }

        // المعوذات في الصباح: ٣ كروت، كل واحدة بسورة، والتكرار والمرجع زي الأصل
        Hisn.Chapter morning = chapter(27);
        String[][] want = {
                {"قُلْ هُوَ اللَّهُ أَحَدٌ", "27:3"},
                {"قُلْ أَعُوذُ بِرَبِّ الْفَلَقِ", "27:3#2"},
                {"قُلْ أَعُوذُ بِرَبِّ النَّاسِ", "27:3#3"},
        };
        for (int i = 0; i < 3; i++) {
            Hisn.Dhikr d = morning.adhkar.get(2 + i);
            assertTrue("سورة " + i + " نصها: " + d.text.substring(0, 30), flat(d.text).contains(flat(want[i][0])));
            assertTrue("سورة " + i + " فيها بسملة", flat(d.text).contains("بسم الله"));
            assertEquals("تكرار سورة " + i, 3, d.repeat);
            assertTrue("مرجع سورة " + i, d.reference.contains("أبو داود"));
            assertEquals("مفتاح الفضل", want[i][1], d.fadlKey);
        }

        // أذكار النوم: نص «يجمع كفيه» بيفضل مع السورة الأولى، و«ثم يمسح» مع الأخيرة
        List<Hisn.Dhikr> sleep = chapter(29).adhkar;
        assertTrue("مقدمة أذكار النوم", flat(sleep.get(0).text).contains("يجمع كفيه"));
        assertTrue("السورة الأولى", flat(sleep.get(0).text).contains(flat("قل هو الله أحد")));
        assertFalse("مقدمة النوم مكررة", flat(sleep.get(1).text).contains("يجمع كفيه"));
        assertTrue("خاتمة النوم", flat(sleep.get(2).text).contains("ثم يمسح بهما"));
        assertEquals("تكرار أذكار النوم", 3, sleep.get(2).repeat);

        // ذكر مفيهوش سور مبيتغيّرش ومفتاحه زي الأول
        Hisn.Dhikr kursi = morning.adhkar.get(1);
        assertTrue(flat(kursi.text).contains("الله لا اله الا هو"));
        assertEquals("27:2", kursi.fadlKey);
    }

    @Test
    public void plainDhikrIsUntouched() {
        List<String> one = Hisn.splitSurahs("سُبْحَانَ اللَّهِ وَبِحَمْدِهِ");
        assertEquals(1, one.size());
        assertEquals("سُبْحَانَ اللَّهِ وَبِحَمْدِهِ", one.get(0));
    }
}
