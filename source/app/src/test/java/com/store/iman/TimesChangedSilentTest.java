package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.app.NotificationManager;
import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.util.Calendar;

/** 3.89: تغيّر مواعيد الصلاة بيتحدّث في الخلفية من غير أي إشعار للمستخدم. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class TimesChangedSilentTest {

    @Test
    public void timesChangeIsSilent() {
        Context ctx = RuntimeEnvironment.getApplication();
        Prefs p = new Prefs(ctx);
        p.setTimesFingerprint("1,2,3,4,5,6");
        PrayerTimes pt = PrayerTimes.compute(Calendar.getInstance(), 30.0444, 31.2357,
                PrayerTimes.method(p.getPrayerMethod()), p.isHanafiAsr());
        assertNotNull("times computed", pt);
        PrayerScheduler.notifyIfTimesChanged(ctx, p, pt);

        NotificationManager nm =
                (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        int posted = Shadows.shadowOf(nm).getAllNotifications().size();
        System.out.println("TIMESCHANGED posted=" + posted);
        assertEquals("no notification after times change", 0, posted);
        assertEquals(PrayerScheduler.fingerprint(pt), p.getTimesFingerprint());
    }
}
