package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** الفرق اللي جاي من مطابقة الرؤية لازم يفضل محفوظ ومطبّق حتى بعد ما النت يقطع. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class HijriSightingTest {

    private Context ctx;
    private Prefs prefs;

    @Before
    public void setUp() {
        ctx = RuntimeEnvironment.getApplication();
        prefs = new Prefs(ctx);
        prefs.setHijriOnline(true);
        prefs.clearManualHijriOffset();
        prefs.clearHijriSync();
        HijriDate.init(ctx);
    }

    @Test
    public void offsetFromTodaySyncApplies() {
        prefs.setHijriSync(HijriDate.todayKey(), 1, HijriSync.PROVIDER);
        HijriDate.applyOffset(prefs);
        assertEquals(1, HijriDate.offsetDays());
    }

    @Test
    public void offsetStaysAfterTheSyncDayPasses() {
        // مطابقة نجحت يوم تاني: مفتاح التاريخ مش بتاع النهاردة
        prefs.setHijriSync("2020-01-01", -1, HijriSync.PROVIDER);
        HijriDate.applyOffset(prefs);
        assertEquals("الفرق المحفوظ لازم يفضل مطبّق مش يرجع صفر", -1, HijriDate.offsetDays());
    }

    @Test
    public void baseCountryOffsetStillAdds() {
        prefs.setHijriOffset(2);
        prefs.setHijriSync("2020-01-01", 1, HijriSync.PROVIDER);
        HijriDate.applyOffset(prefs);
        assertEquals(3, HijriDate.offsetDays());
    }

    @Test
    public void clearingSyncGoesBackToBase() {
        prefs.setHijriSync(HijriDate.todayKey(), 1, HijriSync.PROVIDER);
        HijriDate.applyOffset(prefs);
        prefs.clearHijriSync();
        HijriDate.applyOffset(prefs);
        assertEquals(0, HijriDate.offsetDays());
    }

    @Test
    public void offlineToggleIgnoresSavedDelta() {
        prefs.setHijriSync(HijriDate.todayKey(), 1, HijriSync.PROVIDER);
        prefs.setHijriOnline(false);
        HijriDate.applyOffset(prefs);
        assertEquals(0, HijriDate.offsetDays());
    }

    @Test
    public void todayMovesOneDayWithSavedDelta() {
        long now = System.currentTimeMillis();
        HijriDate.applyOffset(prefs);
        int[] before = HijriDate.parts(now);
        prefs.setHijriSync("2020-01-01", 1, HijriSync.PROVIDER);
        HijriDate.applyOffset(prefs);
        int[] after = HijriDate.parts(now);
        assertEquals("التاريخ الهجري بيتقدّم يوم بالفرق المحفوظ", 1, HijriDate.dayDiff(after, before));
    }

    @Test
    public void labelSaysSavedDelta() {
        prefs.setHijriSync("2020-01-01", 1, HijriSync.PROVIDER);
        HijriDate.applyOffset(prefs);
        String label = HijriSync.sourceLabel(ctx);
        assertTrue(label, label.contains("فرق محفوظ"));
        assertTrue(label, label.contains("مقدّم"));
    }
}
