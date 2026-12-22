package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/** البحث لازم يرجّع كل النتايج (مش أول ٦٠) وبمطابقة كلمة كاملة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class QuranSearchCountTest {

    private static QuranData load() throws Exception {
        QuranData.preload(RuntimeEnvironment.getApplication(), null);
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            Thread.sleep(50);
        }
        assertTrue("الكاتالوج لازم يتحمّل", QuranData.get().isLoaded());
        return QuranData.get();
    }

    @Test
    public void countsAreComplete() throws Exception {
        QuranData data = load();

        long t0 = System.currentTimeMillis();
        List<QuranData.Hit> allah = data.searchAll("\u0627\u0644\u0644\u0647");
        long t1 = System.currentTimeMillis();
        System.out.println("ALLAH_AYAHS|" + allah.size() + "|ms=" + (t1 - t0));

        long t2 = System.currentTimeMillis();
        List<QuranData.Hit> moh = data.searchAll("\u0645\u062d\u0645\u062f");
        long t3 = System.currentTimeMillis();
        StringBuilder where = new StringBuilder();
        for (QuranData.Hit h : moh) where.append(h.surah).append(":").append(h.ayah).append(" ");
        System.out.println("MOHAMMED|" + moh.size() + "|ms=" + (t3 - t2) + "|at=" + where.toString().trim());

        // تفصيل «الله»: كلمة لوحدها / مع واو العطف (اللي البحث الحالي بيعدّيها) / مجموع التكرارات
        int plainAyahs = 0, wawAyahs = 0, occurrences = 0;
        for (int s = 1; s <= 114; s++) {
            QuranData.Surah su = data.surah(s);
            if (su == null) continue;
            for (int k = 0; k < su.count; k++) {
                String n = QuranData.norm(su.ayat[k], 0);
                String[] w = n.split(" ");
                int plain = 0, waw = 0;
                for (String x : w) {
                    if (x.equals("\u0627\u0644\u0644\u0647")) plain++;
                    else if (x.equals("\u0648\u0627\u0644\u0644\u0647")) waw++;
                }
                if (plain > 0) plainAyahs++;
                if (waw > 0) wawAyahs++;
                occurrences += plain;
            }
        }
        System.out.println("ALLAH_PLAIN|ayahs=" + plainAyahs + "|occurrences=" + occurrences);
        System.out.println("ALLAH_WAW|ayahs=" + wawAyahs);
        System.out.println("OLD_LIMIT_60|" + data.search("\u0627\u0644\u0644\u0647", 60).size());

        assertTrue("البحث ما يقصّش النتايج عند ٦٠ (طلع " + allah.size() + ")", allah.size() > 1000);
        assertEquals("عدد مرات «محمد»", 4, moh.size());
        List<String> got = new ArrayList<String>();
        for (QuranData.Hit h : moh) got.add(h.surah + ":" + h.ayah);
        assertTrue("مواضع «محمد»: ٣:١٤٤ و٣٣:٤٠ و٤٧:٢ و٤٨:٢٩ — طلع " + got,
                got.contains("3:144") && got.contains("33:40") && got.contains("47:2") && got.contains("48:29"));
    }
}
