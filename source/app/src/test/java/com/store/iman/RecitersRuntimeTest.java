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
        // الآيات اللي بيفشل فيها التدقيق في سورة ١٤
        int bad = 0;
        for (int a = 1; a <= 52; a++) {
            String u = data.audioUrl(tun, 14, a);
            String want = String.format(java.util.Locale.US, tun.pattern, 14, a);
            if (u == null || !u.endsWith(want)) {
                bad++;
                if (bad <= 4) System.out.println("S14|ayah=" + a + "|url=" + u + "|want=" + want);
            }
        }
        System.out.println("S14_BAD|" + bad + "/52");

        // القارئ لازم يعدّي التدقيق ويظهر في قايمة «قارئ المصحف» (آية بآية)
        org.junit.Assert.assertTrue("الطنيجي لازم يعدّي التدقيق", au.complete());
        org.junit.Assert.assertTrue("الطنيجي لازم يظهر في قايمة آية بآية", full.contains(tun));
        org.junit.Assert.assertEquals("مفيش قارئ بيفشل في التدقيق", 0, failing);
    }
}
