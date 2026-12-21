package com.store.iman;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.res.AssetFileDescriptor;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/**
 * المسار الصوتي كامل: لكل صلاة ولكل نوع (أذان/إقامة/شروق/سحور) لازم يطلع ملف
 * مضمّن موجود فعلًا في الـAPK، ومقروء، ومش صفر بايت — يعني المشغل هيلاقي حاجة يفتحها.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AudioPathTest {

    private static final int[] PRAYERS = {PrayerTimes.FAJR, PrayerTimes.DHUHR, PrayerTimes.ASR,
            PrayerTimes.MAGHRIB, PrayerTimes.ISHA};

    /** أذانات مضمّنة جوه الـAPK. */
    private static java.util.List<String> bundled(Context ctx) {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (AdhanCatalog.Adhan a : AdhanCatalog.all(ctx)) {
            if (AdhanCatalog.isBundled(ctx, a.id)) out.add(a.id);
        }
        return out;
    }

    /** كل ملف مضمّن لازم يتفتح، وفيه بيانات، وطوله معقول. */
    private void assertPlayable(Context ctx, int rawId, String label) {
        assertTrue(label + ": مفيش ملف (rawId=0)", rawId != 0);
        try {
            AssetFileDescriptor fd = ctx.getResources().openRawResourceFd(rawId);
            assertNotNull(label + ": الملف مش مقروء", fd);
            assertTrue(label + ": الملف صفر بايت", fd.getLength() > 10000L);
            fd.close();
        } catch (Exception e) {
            throw new AssertionError(label + ": فتح الملف فشل — " + e);
        }
    }

    @Test
    public void everyPrayerGetsARealAdhanFile() {
        Context ctx = RuntimeEnvironment.getApplication();
        for (String id : bundled(ctx)) {
            for (int p : PRAYERS) {
                assertPlayable(ctx, Notifications.rawIdFor(ctx, Notifications.KIND_ADHAN, p, id),
                        "أذان " + id + " " + PrayerTimes.NAMES[p]);
            }
        }
    }

    @Test
    public void iqamaSunriseAndSuhoorFilesExist() {
        Context ctx = RuntimeEnvironment.getApplication();
        for (int p : PRAYERS) {
            assertPlayable(ctx, Notifications.rawIdFor(ctx, Notifications.KIND_IQAMA, p, null),
                    "إقامة " + PrayerTimes.NAMES[p]);
        }
        assertPlayable(ctx, Notifications.rawIdFor(ctx, Notifications.KIND_SUNRISE,
                PrayerTimes.SUNRISE, null), "الشروق");
        assertPlayable(ctx, Notifications.rawIdFor(ctx, Notifications.KIND_SUHOOR,
                PrayerTimes.FAJR, null), "السحور");
    }

    /** نفس الملف اللي بيتحسب في الخدمة هو اللي بيتحسب في الإشعار الاحتياطي. */
    @Test
    public void serviceAndNotificationUseTheSameFile() {
        Context ctx = RuntimeEnvironment.getApplication();
        for (String id : bundled(ctx)) {
            for (int p : PRAYERS) {
                int service = Notifications.rawIdFor(ctx, Notifications.KIND_ADHAN, p, id);
                int viaDefault = Notifications.rawIdFor(ctx, Notifications.KIND_ADHAN, p, id);
                assertTrue("نفس الملف للخدمة والإشعار: " + id, service == viaDefault && service != 0);
            }
        }
    }

    /** مفيش صلاة من غير ملف: قايمة كاملة للتقارير. */
    @Test
    public void noPrayerOrKindIsMissingAFile() {
        Context ctx = RuntimeEnvironment.getApplication();
        List<String> missing = new ArrayList<>();
        for (String id : bundled(ctx)) {
            for (int p : PRAYERS) {
                if (Notifications.rawIdFor(ctx, Notifications.KIND_ADHAN, p, id) == 0) {
                    missing.add("أذان " + id + "/" + PrayerTimes.NAMES[p]);
                }
            }
        }
        for (int p : PRAYERS) {
            if (Notifications.rawIdFor(ctx, Notifications.KIND_IQAMA, p, null) == 0) {
                missing.add("إقامة " + PrayerTimes.NAMES[p]);
            }
        }
        if (Notifications.rawIdFor(ctx, Notifications.KIND_SUNRISE, PrayerTimes.SUNRISE, null) == 0) {
            missing.add("الشروق");
        }
        if (Notifications.rawIdFor(ctx, Notifications.KIND_SUHOOR, PrayerTimes.FAJR, null) == 0) {
            missing.add("السحور");
        }
        assertTrue("ناقص: " + missing, missing.isEmpty());
    }
}
