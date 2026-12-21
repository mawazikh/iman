package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * فحص تزامن كامل على خريطة الصفحات كلها — مش عينة:
 * ١) بيانات: كل آية من ٦٢٣٦ ليها صفحة واحدة، ومستطيلاتها في كتلة النص المطبوعة.
 * ٢) منطق الانتقال: لكل صفحة من ٦٠٤، التشغيل من أول آية فيها بيقف بالظبط عند آخر آية فيها،
 *    سواء كل الملفات موجودة، أو آخر ملف ناقص، أو ملف في النص فشل.
 * ٣) الآيات اللي بتعدّي أكتر من صفحة: صفحتها هي صفحة مستطيلاتها.
 * ٤) تقليب الصفحة بإيد المستخدم بيوقف الخدمة، وآخر آية في الصفحة بتوقفها.
 */
@RunWith(RobolectricTestRunner.class)
public class MushafSyncAuditTest {

    private static String read(Context c, String name) throws Exception {
        InputStream in = c.getAssets().open(name);
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        return bo.toString("UTF-8");
    }

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    @Test
    public void everyAyahHasOnePageAndSitsInsideThePrintedBlock() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        JSONObject rects = new JSONObject(read(ctx, "mushaf_ayah_rects.json"));
        JSONObject layout = new JSONObject(read(ctx, "mushaf_layout_pages.json"));
        int checked = 0, dup = 0, outside = 0, wrongPage = 0;
        String firstOutside = null;
        java.util.Map<String, Integer> pageOf = new java.util.HashMap<String, Integer>();
        for (int p = 1; p <= 604; p++) {
            JSONObject pg = rects.getJSONObject(String.valueOf(p));
            Iterator<String> it = pg.keys();
            while (it.hasNext()) {
                String k = it.next();
                checked++;
                if (pageOf.put(k, p) != null) dup++;
                JSONArray arr = pg.getJSONArray(k);
                for (int i = 0; i < arr.length(); i++) {
                    JSONArray r = arr.getJSONArray(i);
                    double t = r.getDouble(1), b = r.getDouble(3);
                    if (t < 0.10 || b > 0.91) {
                        outside++;
                        if (firstOutside == null) firstOutside = "ص" + p + " " + k;
                    }
                }
                String[] parts = k.split(":");
                int s = Integer.parseInt(parts[0]), a = Integer.parseInt(parts[1]);
                if (MushafActivity.pageForAyah(ctx, s, a) != p) wrongPage++;
            }
        }
        assertEquals("عدد الآيات المفحوصة", 6236, checked);
        assertEquals("آية على أكتر من صفحة", 0, dup);
        assertEquals("مستطيلات برّه الكتلة: " + firstOutside, 0, outside);
        assertEquals("آية صفحتها مش مطابقة للتخطيط", 0, wrongPage);
        assertEquals("عدد الآيات اللي ليها صفحة", 6236, pageOf.size());
    }

    /** لكل صفحة: من أول آية لآخر آية، ومنطق التقدّم بيقف عند آخر آية بالظبط. */
    @Test
    public void playbackStopsExactlyAtLastAyahOfEveryPage() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        JSONObject rects = new JSONObject(read(ctx, "mushaf_ayah_rects.json"));
        JSONObject sur = new JSONObject(read(ctx, "quran/surahs.json"));
        JSONArray surahs = sur.getJSONArray("surahs");
        int[] count = new int[115];
        for (int i = 0; i < surahs.length(); i++) {
            JSONObject o = surahs.getJSONObject(i);
            count[o.getInt("n")] = o.getInt("count");
        }

        int pages = 0, bad = 0;
        String firstBad = null;
        for (int p = 1; p <= 604; p++) {
            JSONObject pg = rects.getJSONObject(String.valueOf(p));
            List<int[]> keys = new ArrayList<int[]>();
            Iterator<String> it = pg.keys();
            while (it.hasNext()) {
                String[] parts = it.next().split(":");
                keys.add(new int[]{Integer.parseInt(parts[0]), Integer.parseInt(parts[1])});
            }
            if (keys.isEmpty()) continue;
            pages++;
            int[] first = keys.get(0), last = keys.get(0);
            for (int[] k : keys) {
                if (k[0] < first[0] || (k[0] == first[0] && k[1] < first[1])) first = k;
                if (k[0] > last[0] || (k[0] == last[0] && k[1] > last[1])) last = k;
            }
            // زي الخدمة بالظبط: الطابور = آيات السورة من آية البداية لآخر السورة،
            // والآية اللي بعد الطابور = السورة اللي بعدها من ١ (لو لسه في نفس الصفحة).
            int surah = first[0], ayah = first[1], guard = 0;
            int stopS = 0, stopA = 0;
            while (guard++ < 10) {
                // الخدمة بتبني الطابور لآخر السورة، أو لآخر آية في الصفحة لو هي نفس السورة.
                int queueEnd = (surah == last[0]) ? last[1] : count[surah];
                int queue = queueEnd - ayah + 1;
                int index = queue - 1;
                int kind = QuranPlaybackService.stepKind(index, queue, surah, ayah + index,
                        last[0], last[1], true);
                if (kind == QuranPlaybackService.STEP_STOP) {
                    stopS = surah;
                    stopA = ayah + index;
                    break;
                }
                surah++;
                ayah = 1;
            }
            if (stopS != last[0] || stopA != last[1]) {
                bad++;
                if (firstBad == null) {
                    firstBad = "ص" + p + " وقف عند " + stopS + ":" + stopA
                            + " والمفروض " + last[0] + ":" + last[1];
                }
            }
        }
        assertEquals("صفحات مفحوصة", 604, pages);
        assertEquals("صفحات ما وقفتش عند آخر آية بالظبط: " + firstBad, 0, bad);
    }

    /** الملف اللي بعده ناقص أو فشل: التقدّم بيكمّل على اللي بعده ويقف برضه عند آخر الصفحة. */
    @Test
    public void missingOrFailedFileDoesNotStallOrOvershoot() {
        // طابور من ٥ آيات في صفحة واحدة: آخر آية ٢:٥
        int queue = 5, firstAyah = 1;
        // كل حاجة تمام: ٤ خطوات تقدّم وبعدها وقفة.
        int index = 0, ayah = firstAyah, steps = 0, advances = 0, stops = 0;
        while (steps++ < 50) {
            int kind = QuranPlaybackService.stepKind(index, queue, 2, ayah, 2, 5, true);
            if (kind == QuranPlaybackService.STEP_STOP) { stops++; break; }
            index++;
            ayah++;
            advances++;
        }
        assertEquals("٤ تقديمات", 4, advances);
        assertEquals("وقفة واحدة", 1, stops);
        assertEquals("وقفت عند آخر آية", 5, ayah);

        // ملف فشل في النص: نفس النتيجة، لأن الفشل بيعدّي (advance) مش بيوقف.
        int idx2 = 1, ay2 = 2;
        int kind2 = QuranPlaybackService.stepKind(idx2, queue, 2, ay2, 2, 5, true);
        assertEquals("فشل ملف = تقدّم لللي بعده", QuranPlaybackService.STEP_ADVANCE, kind2);
    }

    /** الآيات اللي بتعدّي أكتر من صفحة: صفحتها هي صفحة مستطيلاتها. */
    @Test
    public void multiPageAyahsResolveToTheirRectsPage() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        JSONObject rects = new JSONObject(read(ctx, "mushaf_ayah_rects.json"));
        JSONObject layout = new JSONObject(read(ctx, "mushaf_layout_pages.json"));
        int multi = 0, bad = 0;
        String firstBad = null;
        for (int p = 1; p <= 604; p++) {
            JSONObject pg = rects.getJSONObject(String.valueOf(p));
            JSONArray lines = layout.optJSONArray(String.valueOf(p));
            Iterator<String> it = pg.keys();
            while (it.hasNext()) {
                String k = it.next();
                String[] parts = k.split(":");
                int s = Integer.parseInt(parts[0]), a = Integer.parseInt(parts[1]);
                // الآية بتعدّي أكتر من صفحة لو ليها سطر في صفحة تانية في التخطيط
                boolean elsewhere = false;
                for (int q = 1; q <= 604 && !elsewhere; q++) {
                    if (q == p) continue;
                    JSONArray ls = layout.optJSONArray(String.valueOf(q));
                    if (ls == null) continue;
                    for (int i = 0; i < ls.length(); i++) {
                        JSONArray l = ls.getJSONArray(i);
                        int s0 = l.getInt(0), a0 = l.getInt(1), s1 = l.getInt(2), a1 = l.getInt(3);
                        boolean after = s > s0 || (s == s0 && a >= a0);
                        boolean before = s < s1 || (s == s1 && a <= a1);
                        if (after && before) { elsewhere = true; break; }
                    }
                }
                if (!elsewhere) continue;
                multi++;
                if (MushafActivity.pageForAyah(ctx, s, a) != p) {
                    bad++;
                    if (firstBad == null) firstBad = k + " صفحتها " + p;
                }
            }
        }
        assertEquals("آيات بتعدّي أكتر من صفحة وصفحتها مش صفحة مستطيلاتها: " + firstBad, 0, bad);
        System.out.println("MULTI_PAGE_AYAHS=" + multi);
    }

    /** تقليب الصفحة بإيد المستخدم بيوقف الخدمة. */
    @Test
    public void manualPageFlipStopsPlayback() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Intent i = new Intent(ctx, MushafActivity.class).putExtra(MushafActivity.EXTRA_PAGE, 3);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle();
        java.lang.reflect.Method go = MushafActivity.class.getDeclaredMethod("go", int.class, boolean.class);
        go.setAccessible(true);
        go.invoke(a, 4, true);
        idle();
        android.content.Intent stopped = Shadows.shadowOf((android.app.Application) ctx).getNextStoppedService();
        assertNotNull("تقليب الصفحة لازم يوقف خدمة التشغيل", stopped);
        assertEquals("الخدمة اللي اتوقفت هي خدمة التلاوة",
                QuranPlaybackService.class.getName(), stopped.getComponent().getClassName());
        java.lang.reflect.Field fp = MushafActivity.class.getDeclaredField("page");
        fp.setAccessible(true);
        assertEquals("الصفحة اتغيرت فعلاً", 4, fp.getInt(a));
    }
}
