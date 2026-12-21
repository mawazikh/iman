package com.store.iman;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** عدّ الأذكار في كل قسم — عشان نعرف العناصر اتنقلت ولا اتشالت. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class HisnCountsProbeTest {

    @Test
    public void countsPerTab() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Hisn.load(c);
        for (int i = 0; i < 100 && !Hisn.isLoaded(); i++) Thread.sleep(50);
        int total = 0;
        for (int tab = 0; tab < AdhkarSections.COUNT; tab++) {
            int n = 0;
            StringBuilder chs = new StringBuilder();
            for (int ch : AdhkarSections.CHAPTERS[tab]) {
                Hisn.Chapter chapter = Hisn.chapter(ch);
                if (chapter == null) { chs.append(ch).append("(missing) "); continue; }
                chs.append(ch).append("(").append(chapter.adhkar.size()).append(") ");
                for (int i = 0; i < chapter.adhkar.size(); i++) {
                    if (!AdhkarSections.skip(tab, chapter.adhkar.get(i))) n++;
                }
            }
            total += n;
            System.out.println("TAB " + tab + " " + AdhkarSections.LABELS[tab] + " count=" + n
                    + " chapters=" + chs.toString().trim());
        }
        System.out.println("TOTAL=" + total);
    }
}
