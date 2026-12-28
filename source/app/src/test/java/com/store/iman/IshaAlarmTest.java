package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.AlarmManager;
import android.content.Context;
import android.content.SharedPreferences;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlarmManager;

import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/** يتأكد إن منبهات أذان العشاء والإقامة بتتسجل فعلًا، وإن صوت الإقامة بيتحل. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class IshaAlarmTest {

    private static final double GIZA_LAT = 30.0131;
    private static final double GIZA_LON = 31.2089;

    private static void seed(Context c) {
        SharedPreferences sp = c.getSharedPreferences("islami", Context.MODE_PRIVATE);
        sp.edit()
                .putBoolean("setup_done", true)
                .putString("loc_label", "الجيزة")
                .putString("lat", String.valueOf(GIZA_LAT))
                .putString("lon", String.valueOf(GIZA_LON))
                .apply();
        new Prefs(c).setGeo("EG", "الجيزة", GIZA_LAT, GIZA_LON);
        for (int i = 0; i < 6; i++) {
            new Prefs(c).setAdhanEnabled(i, true);
            new Prefs(c).setIqamaEnabled(i, true);
        }
    }

    @Test
    public void ishaAdhanAndIqamaAreScheduled() {
        Context c = RuntimeEnvironment.getApplication();
        seed(c);

        Calendar day = Calendar.getInstance(TimeZone.getDefault());
        PrayerTimes pt = PrayerTimes.compute(day, GIZA_LAT, GIZA_LON,
                PrayerTimes.method(new Prefs(c).getPrayerMethod()), new Prefs(c).isHanafiAsr());
        assertTrue("المواقيت محسوبة", pt.isValid());
        System.out.println("ISHA_TODAY=" + pt.timeMillis[PrayerTimes.ISHA]
                + " (" + new java.util.Date(pt.timeMillis[PrayerTimes.ISHA]) + ")");

        ShadowAlarmManager sam = Shadows.shadowOf((AlarmManager) c.getSystemService(Context.ALARM_SERVICE));
        // بيئة الاختبار بتحاكي جهاز من غير إذن «منبهات دقيقة»؛ بندّيه صريح عشان نقيس الجدولة نفسها.
        sam.setCanScheduleExactAlarms(true);

        PrayerScheduler.rescheduleAll(c);
        List<ShadowAlarmManager.ScheduledAlarm> all = sam.getScheduledAlarms();
        int adhanIsha = 0, iqamaIsha = 0, total = 0;
        long now = System.currentTimeMillis();
        for (ShadowAlarmManager.ScheduledAlarm a : all) {
            if (a == null || a.operation == null) continue;
            total++;
            android.content.Intent saved = Shadows.shadowOf(a.operation).getSavedIntent();
            String action = saved == null ? "" : String.valueOf(saved.getAction());
            int prayer = saved == null ? -1 : saved.getIntExtra(PrayerScheduler.EXTRA_PRAYER, -1);
            if (PrayerScheduler.ACTION_ADHAN.equals(action) && prayer == PrayerTimes.ISHA) adhanIsha++;
            if (PrayerScheduler.ACTION_IQAMA.equals(action) && prayer == PrayerTimes.ISHA) iqamaIsha++;
        }
        System.out.println("SCHEDULED_TOTAL=" + total + " ISHA_ADHAN=" + adhanIsha + " ISHA_IQAMA=" + iqamaIsha);
        assertTrue("فيه منبهات متسجلة", total > 0);
        assertTrue("أذان العشاء متسجل على أفق ٣ أيام", adhanIsha >= com.store.iman.sched.AlarmPlanner.HORIZON_DAYS - 1);
        assertTrue("إقامة العشاء متسجلة على أفق ٣ أيام", iqamaIsha >= com.store.iman.sched.AlarmPlanner.HORIZON_DAYS - 1);
    }

    @Test
    public void iqamaAudioResolvesForEveryClip() {
        Context c = RuntimeEnvironment.getApplication();
        for (IqamaCatalog.Sound s : IqamaCatalog.all(c)) {
            int id = IqamaCatalog.rawId(c, s.id);
            assertTrue("ملف الإقامة موجود: " + s.id, id != 0);
            String name = IqamaCatalog.rawNameFor(c, s.id);
            assertNotNull(name);
            System.out.println("IQAMA_CLIP " + s.id + " -> " + name + " res=" + id);
        }
    }

    @Test
    /**
     * الافتراضي بقى الأذان المكي المضمَّن (`haram_makkah_2`) بدل نغمة منبه التليفون —
     * تغيير متعمد بقرار المالك بتاريخ ٢٨ ديسمبر ٢٠٢٦ (`AdhanCatalog.DEFAULT_IS_BUNDLED_RECORDING`).
     * وتسجيل عبد الباسط لسه اختيار عادي في الكاتالوج.
     */
    public void defaultIsBundledMakkahAndBasitChoiceExists() {
        Context c = RuntimeEnvironment.getApplication();
        AdhanCatalog.Adhan def = AdhanCatalog.find(c, AdhanCatalog.DEFAULT_ID);
        assertNotNull("الافتراضي موجود في الكاتالوج", def);
        assertTrue("الافتراضي ملف مضمَّن زي قرار المالك",
                AdhanCatalog.DEFAULT_IS_BUNDLED_RECORDING);
        int id = AdhanCatalog.rawIdFor(c, AdhanCatalog.DEFAULT_ID, PrayerTimes.ISHA);
        System.out.println("ADHAN_DEFAULT=" + AdhanCatalog.DEFAULT_ID
                + " file=" + def.adhanFile + " res=" + id);
        assertTrue("الافتراضي ليه ملف مضمَّن", id != 0);
        assertTrue("الافتراضي هو الأذان المكي " + AdhanCatalog.PREFERRED_DEFAULT_ID
                        + " (طلع " + def.adhanFile + ")",
                def.adhanFile != null && def.adhanFile.contains(AdhanCatalog.PREFERRED_DEFAULT_ID));
        AdhanCatalog.Adhan basit = AdhanCatalog.find(c, "abdulbasit");
        assertNotNull("تسجيل عبد الباسط لازم يفضل موجود", basit);
        assertTrue("تسجيل عبد الباسط مضمَّن كاختيار",
                AdhanCatalog.rawId(c, basit.adhanFile) != 0);
    }
}
