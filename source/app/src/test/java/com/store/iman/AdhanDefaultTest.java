package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * الافتراضي أذان مكي حقيقي مضمّن، ومفيش مؤذن في القايمة من غير صوت خالص.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AdhanDefaultTest {

    @Test
    public void defaultIsTheMakkahAdhanAndBundled() {
        Context ctx = RuntimeEnvironment.getApplication();
        AdhanCatalog.Adhan def = AdhanCatalog.find(ctx, AdhanCatalog.DEFAULT_ID);
        assertNotNull("فيه مدخل افتراضي", def);
        assertEquals("الافتراضي = مؤذن الحرم المكي (٢)",
                "haram_makkah_2", AdhanCatalog.PREFERRED_DEFAULT_ID);
        int defRaw = AdhanCatalog.rawIdFor(ctx, AdhanCatalog.DEFAULT_ID, PrayerTimes.FAJR);
        assertTrue("الافتراضي له ملف مضمّن", defRaw != 0);
        assertEquals("نفس ملف المكي المضمّن", defRaw,
                AdhanCatalog.rawIdFor(ctx, "haram_makkah_2", PrayerTimes.FAJR));
        assertTrue("الليبل واضح: " + def.label, def.label.contains("الأذان المكي (افتراضي)"));
        assertFalse("الليبل مابقاش «نغمة منبه»", def.label.contains("نغمة المنبه"));
    }

    @Test
    public void defaultResolvesToRealAudioNotSilence() {
        Context ctx = RuntimeEnvironment.getApplication();
        AlertSource.Resolved r = AlertSource.resolve(ctx, Notifications.KIND_ADHAN,
                PrayerTimes.DHUHR, AdhanCatalog.DEFAULT_ID);
        assertNotNull("الافتراضي لازم يطلع صوت، مش null", r.primary);
        assertTrue("مصدر مضمّن مش بديل: " + r.label, r.label.contains("مضمّن"));
    }

    @Test
    public void everyMuezzinHasABundledFileOrADownloadUrl() {
        Context ctx = RuntimeEnvironment.getApplication();
        int checked = 0;
        for (AdhanCatalog.Adhan a : AdhanCatalog.all(ctx)) {
            if (AdhanCatalog.DEFAULT_ID.equals(a.id)) continue;
            boolean bundled = AdhanCatalog.rawIdFor(ctx, a.id, PrayerTimes.DHUHR) != 0;
            boolean downloadable = a.adhanUrl != null && a.adhanUrl.length() > 0;
            assertTrue("المؤذن " + a.id + " مالوش صوت خالص (لا مضمّن ولا رابط)", bundled || downloadable);
            assertNotNull("المؤذن " + a.id + " مالوش اسم", a.label);
            checked++;
        }
        assertTrue("الكتالوج فيه مؤذنين فعلًا: " + checked, checked >= 10);
    }

    @Test
    public void firstBackupIsTheDefaultMakkahAdhan() {
        Context ctx = RuntimeEnvironment.getApplication();
        java.util.List<android.net.Uri> backups = AlertSource.backups(ctx, PrayerTimes.ISHA,
                null, null);
        assertFalse("فيه بدائل", backups.isEmpty());
        assertEquals("أول بديل = الأذان المكي المضمّن",
                AlertSource.raw(ctx, AdhanCatalog.rawIdFor(ctx, AdhanCatalog.PREFERRED_DEFAULT_ID,
                        PrayerTimes.ISHA)), backups.get(0));
    }
}
