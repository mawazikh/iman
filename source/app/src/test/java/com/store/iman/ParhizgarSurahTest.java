package com.store.iman;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class ParhizgarSurahTest {
    @Test
    public void allSurahsResolve() throws Exception {
        QuranData.preload(RuntimeEnvironment.getApplication(), null);
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            Thread.sleep(50);
        }
        QuranData d = QuranData.get();
        QuranData.Reciter par = null;
        for (QuranData.Reciter r : d.allReciters()) if ("Parhizgar_48kbps".equals(r.id)) par = r;
        org.junit.Assert.assertNotNull(par);
        int ok = 0, bad = 0;
        for (int s = 1; s <= 114; s++) {
            String u = d.surahFileUrl(par, s);
            String want = par.surahFiles.get(s);
            boolean good = u != null && want != null && u.equals(want) && u.contains(String.format(java.util.Locale.US, "-%03d-", s));
            if (good) ok++; else { bad++; System.out.println("BAD|" + s + "|" + u); }
        }
        System.out.println("PARHIZGAR|surahs=" + par.surahFiles.size() + "|ok=" + ok + "|bad=" + bad
                + "|hasSurahSource=" + d.hasSurahFile(par));
        org.junit.Assert.assertEquals("كل الـ١١٤ سورة لازم تتحل لملفها", 114, ok);
    }
}
