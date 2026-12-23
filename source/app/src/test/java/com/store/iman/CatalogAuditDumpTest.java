package com.store.iman;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.PrintWriter;
import java.util.List;

/**
 * تدقيق كامل للكتالوج: لكل قارئ ولكل آية من ٦٢٣٦، الرابط اللي التطبيق هيطلبه فعلاً
 * ولازم يكون اسم ملفه SSSAAA مطابق للآية نفسها (مش اللي قبلها). وكل السور الـ١١٤.
 * المخرَج ملف نصي بيتقرأ برّه للتدقيق على الشبكة.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class CatalogAuditDumpTest {

    private static void idle() {
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
    }

    @Test
    public void dump() throws Exception {
        QuranData.preload(RuntimeEnvironment.getApplication(), null);
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            idle();
            Thread.sleep(50);
        }
        QuranData d = QuranData.get();
        List<QuranData.Reciter> all = java.util.Arrays.asList(d.allReciters());
        File out = new File(System.getProperty("audit.out", "/tmp/catalog-audit.txt"));
        PrintWriter w = new PrintWriter(out, "UTF-8");
        QuranData.Surah[] surahs = d.surahs();
        for (QuranData.Reciter r : all) {
            boolean surahSource = d.hasSurahFile(r);
            w.println("RECITER|" + r.id + "|" + r.name + "|mode=" + (r.isAyahMode() ? "ayah" : "surah")
                    + "|base=" + r.base + "|surahBase=" + (r.surahBase == null ? "-" : r.surahBase)
                    + "|surahSource=" + surahSource);
            int bad = 0, nulls = 0;
            for (QuranData.Surah su : surahs) {
                int s = su.n;
                int n = su.count;
                for (int a = 1; a <= n; a++) {
                    String u = d.audioUrl(r, s, a);
                    if (u == null) {
                        nulls++;
                        if (nulls <= 5) w.println("NULLAYAH|" + s + ":" + a);
                        continue;
                    }
                    if (!u.endsWith(String.format(java.util.Locale.US, "%03d%03d.mp3", s, a))
                            && !u.endsWith(String.format(java.util.Locale.US, "%03d.mp3", s))
                            && !u.endsWith(String.format(java.util.Locale.US, "%03d000.mp3", s))) {
                        bad++;
                        if (bad <= 5) w.println("BADMAP|" + s + ":" + a + "|" + u);
                    }
                }
            }
            w.println("AYAHRESULT|" + r.id + "|badmap=" + bad + "|nulls=" + nulls);
            if (surahSource) {
                for (int s = 1; s <= 114; s++) {
                    String u = d.surahFileUrl(r, s);
                    w.println("SURAH|" + r.id + "|" + s + "|" + (u == null ? "null" : u));
                }
            }
        }
        w.close();
        System.out.println("DUMPED|" + out.getAbsolutePath() + "|reciters=" + all.size());
    }
}
