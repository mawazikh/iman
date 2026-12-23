package com.store.iman;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.util.List;

/** إيه اللي بيتعرض فعلاً في قايمة القراء: الأعداد والتدقيق لكل قارئ. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class RecitersRuntimeTest {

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
    public void dumpLists() throws Exception {
        QuranData data = load();
        QuranData.Reciter[] all = data.allReciters();
        QuranData.Reciter[] selectable = data.reciters();
        List<QuranData.Reciter> full = data.fullAyahReciters();
        System.out.println("COUNTS|all=" + all.length + "|selectable=" + selectable.length
                + "|fullAyah=" + full.size());

        int failing = 0;
        for (QuranData.Reciter r : selectable) {
            QuranData.Audit a = data.audit(r);
            if (!a.complete()) {
                failing++;
                System.out.println("FAILAUDIT|" + r.id + "|expected=" + a.expected + "|found=" + a.found
                        + "|missing=" + a.missing + "|mismatched=" + a.mismatched);
            }
        }
        System.out.println("FAILAUDIT_COUNT|" + failing);

        QuranData.Reciter tun = null;
        for (QuranData.Reciter r : all) if ("khalefa_al_tunaiji_64kbps".equals(r.id)) tun = r;
        assertNotNull("الطنيجي في الكاتالوج", tun);
        QuranData.Audit au = data.audit(tun);
        System.out.println("TUNAIJI|inFullAyah=" + full.contains(tun)
                + "|expected=" + au.expected + "|found=" + au.found
                + "|missing=" + au.missing + "|mismatched=" + au.mismatched
                + "|complete=" + au.complete());
        // سورة ١٤: كل آية لازم تروح لملفها هي بالظبط (01400n)، مش الملف اللي قبلها.
        // الفحص بالخريطة نفسها مش بحالة الـHTTP — الـ200 على الملف الغلط هو اللي دارى العيب.
        int bad14 = 0;
        StringBuilder map = new StringBuilder();
        for (int a = 1; a <= 52; a++) {
            String u = data.audioUrl(tun, 14, a);
            String want = String.format(java.util.Locale.US, tun.pattern, 14, a);
            boolean ok = u != null && u.endsWith(want);
            if (!ok) bad14++;
            map.append("S14MAP|").append(a).append("|")
               .append(u == null ? "null" : u.substring(u.lastIndexOf('/') + 1))
               .append(ok ? "|OK" : "|WRONG want=" + want).append("\n");
        }
        System.out.print(map);
        org.junit.Assert.assertEquals("سورة ١٤: كل آية لازم تروح لملفها هي", 0, bad14);

        // القارئ لازم يعدّي التدقيق ويظهر في قايمة «قارئ المصحف» (آية بآية)
        org.junit.Assert.assertTrue("الطنيجي لازم يعدّي التدقيق", au.complete());
        org.junit.Assert.assertTrue("الطنيجي لازم يظهر في قايمة آية بآية", full.contains(tun));
        org.junit.Assert.assertEquals("مفيش قارئ بيفشل في التدقيق", 0, failing);
    }
}
