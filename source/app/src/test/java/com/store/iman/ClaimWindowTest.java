package com.store.iman;

import android.content.Context;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * الحجز الخمس دقايق بعد دورة فشل: الفكّ بـremove مش putBoolean،
 * فالحجز بيفضل فعّال (مش بيلغي نفسه بـClassCastException).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class ClaimWindowTest {

    private static final String DAY = "20270430";
    private static final int PRAYER = PrayerTimes.FAJR;
    private static final String KEY = "fired_" + DAY + "_" + PRAYER;

    private Context ctx;
    private Prefs prefs;

    @Before
    public void setUp() {
        ctx = RuntimeEnvironment.getApplication();
        prefs = new Prefs(ctx);
        ctx.getSharedPreferences("islami_prefs", Context.MODE_PRIVATE).edit().clear().commit();
    }

    @Test
    public void releaseRemovesKeyInsteadOfWritingBoolean() {
        assertTrue("الحجز الأول", prefs.claimAlert(KEY));
        prefs.clearPrayerFired(DAY, PRAYER);
        assertNull("المفتاح لازم يتشال خالص (remove) مش يتحول boolean",
                ctx.getSharedPreferences("islami_prefs", Context.MODE_PRIVATE)
                        .getAll().get(KEY));
    }

    @Test
    public void claimStillWorksAfterFailureCycle() {
        assertTrue(prefs.claimAlert(KEY));
        prefs.clearPrayerFired(DAY, PRAYER);      // فشل → فكّ
        assertTrue("التعافي: بعد الفكّ الحجز بيتقبل", prefs.claimAlert(KEY));
        assertFalse("والحجز الخمس دقايق فعّال بعد الفشل", prefs.claimAlert(KEY));
    }
}
