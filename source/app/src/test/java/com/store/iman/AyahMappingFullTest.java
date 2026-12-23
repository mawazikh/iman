package com.store.iman;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

/** تدقيق الإسناد لكل آية لكل قارئ: اسم الملف لازم يكون SSSAAA لنفس السورة والآية. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AyahMappingFullTest {
    @Test
    public void allAyahs() throws Exception {
        QuranData.preload(RuntimeEnvironment.getApplication(), null);
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            Thread.sleep(50);
        }
        QuranData d = QuranData.get();
        QuranData.Surah[] surahs = d.surahs();
        java.io.PrintWriter w = new java.io.PrintWriter("/tmp/ayah-map-full.txt", "UTF-8");
        for (QuranData.Reciter r : d.allReciters()) {
            int total = 0, ok = 0, bad = 0;
            StringBuilder badList = new StringBuilder();
            for (QuranData.Surah s : surahs) {
                for (int a = 1; a <= s.count; a++) {
                    total++;
                    String u = d.audioUrl(r, s.n, a);
                    String want = String.format(java.util.Locale.US, "%03d%03d.mp3", s.n, a);
                    boolean good = u != null && u.endsWith(want);
                    if (good) ok++;
                    else {
                        bad++;
                        if (bad <= 10) badList.append(s.n).append(":").append(a).append("=").append(u).append(" ");
                    }
                    w.println(r.id + "|" + s.n + "|" + a + "|" + (u == null ? "null" : u) + "|" + (good ? "OK" : "BAD"));
                }
            }
            System.out.println("MAP|" + r.id + "|total=" + total + "|ok=" + ok + "|bad=" + bad
                    + (bad > 0 ? "|" + badList : ""));
        }
        w.close();
    }
}
