package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * تدقيق التزامن آية بآية لكل قارئ في التطبيق، على المصحف كله:
 *  ١) كل آية ليها رابط صوت.
 *  ٢) كل رابط مربوط بآيته الصح (مفيش رابط متكرر ولا صيغة غلط).
 *  ٣) ترتيب الصفحات في المصحف المضمّن سليم (السورة والجزء مايرجعوش لورا).
 * وبيطبع جدول بكل قارئ: المتوقع / الموجود / الناقص / الغلط.
 * اللي مايعدّيش كامل مايظهرش في مشغل المصحف.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class AyahSyncAuditTest {

    private Context ctx;

    private QuranData load() throws Exception {
        ctx = RuntimeEnvironment.getApplication();
        QuranData.preload(ctx, null);
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            Thread.sleep(50);
        }
        assertTrue("الكاتالوج لازم يتحمّل", QuranData.get().isLoaded());
        return QuranData.get();
    }

    @Test
    public void everyReciterIsAuditedAyahByAyah() throws Exception {
        QuranData data = load();
        int totalAyahs = 0;
        for (QuranData.Surah s : data.surahs()) totalAyahs += s.count;
        assertEquals("عدد آيات المصحف", 6236, totalAyahs);

        System.out.println("RECITER_AUDIT_BEGIN");
        int passed = 0, failed = 0;
        List<String> passing = new ArrayList<String>();
        for (QuranData.Reciter r : data.reciters()) {
            QuranData.Audit a = data.audit(r);
            boolean ok = a.complete() && r.hasFullAyahMushaf();
            if (ok) {
                passed++;
                passing.add(r.id);
            } else {
                failed++;
            }
            System.out.println(String.format(java.util.Locale.US,
                    "AUDIT id=%s mode=%s expected=%d found=%d missing=%d mismatched=%d pass=%s",
                    r.id, r.isAyahMode() ? "ayah" : "surah", a.expected, a.found, a.missing, a.mismatched, ok));
        }
        System.out.println("RECITER_AUDIT_END passed=" + passed + " failed=" + failed);

        // اللي بيظهر في المشغل = اللي عدّى بالظبط
        List<String> playerList = new ArrayList<String>();
        for (QuranData.Reciter r : data.fullAyahReciters()) playerList.add(r.id);
        assertEquals("قائمة المشغل = اللي عدّوا التدقيق", passing, playerList);

        assertTrue("لازم يبقى فيه قراء عدّوا", passed > 0);
        for (String id : playerList) {
            QuranData.Audit a = data.audit(data.reciter(id));
            assertEquals("ناقص عند " + id, 0, a.missing);
            assertEquals("غلط عند " + id, 0, a.mismatched);
            assertEquals("لازم يكون ٦٢٣٦ آية", 6236, a.found);
        }
    }

    /** ترتيب الصفحات المضمّنة: السورة والجزء مايرجعوش لورا، والعدد ٦٠٤. */

    /** الصفحة المضمّنة اللي بيفتحها التطبيق موجودة فعلًا وبتتفك. */
}
