package com.store.iman;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * أرقام الإشعارات — السلوك مش الأرقام: إشعارين مختلفين لازم يبقوا موجودين مع بعض،
 * مش واحد يمسح التاني. وكل الأرقام الثابتة مختلفة.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class NotificationIdsTest {

    private Context ctx;
    private NotificationManager nm;

    @Before
    public void setUp() {
        ctx = RuntimeEnvironment.getApplication();
        nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        Shadows.shadowOf(nm).setNotificationsEnabled(true);
    }

    private static int field(Class<?> c, String name) throws Exception {
        Field f = c.getDeclaredField(name);
        f.setAccessible(true);
        return f.getInt(null);
    }

    private static Notification n() {
        return new Notification.Builder(RuntimeEnvironment.getApplication(),
                Notifications.CHANNEL_ALERT_V6).setSmallIcon(android.R.drawable.ic_dialog_info).build();
    }

    /** الشروق والهجري بقوا رقمين مختلفين: إشعارين، مش واحد بيمسح التاني. */
    @Test
    public void sunriseAndHijriAlertsCoexist() throws Exception {
        nm.notify(Notifications.ID_SUNRISE, n());
        nm.notify(field(HijriAlert.class, "ID"), n());
        assertEquals("لازم يبقوا إشعارين منفصلين",
                2, Shadows.shadowOf(nm).getAllNotifications().size());
    }

    /** الإذاعة وتنزيل الأذان بقوا رقمين مختلفين. */
    @Test
    public void radioAndAdhanDownloadCoexist() throws Exception {
        nm.notify(field(AdhanDownloads.class, "NOTIF_ID"), n());
        nm.notify(field(RadioService.class, "NOTIF_ID"), n());
        assertEquals("لازم يبقوا إشعارين منفصلين",
                2, Shadows.shadowOf(nm).getAllNotifications().size());
    }

    @Test
    public void allFixedIdsAreUnique() throws Exception {
        Set<Integer> seen = new HashSet<Integer>();
        int[] ids = {
                Notifications.ID_ADHAN, Notifications.ID_IQAMA, Notifications.ID_SUHOOR,
                Notifications.ID_SUNRISE, Notifications.ID_FASTING, Notifications.ID_DAILY,
                Notifications.ID_OCCASION, Notifications.ID_SCHEDULE_DROP,
                field(HijriAlert.class, "ID"),
                field(Updater.class, "ID_UPDATE"),
                field(QuranPlaybackService.class, "NOTIF_ID"),
                field(AdhanDownloads.class, "NOTIF_ID"),
                field(RadioService.class, "NOTIF_ID"),
                field(QuranDownloads.class, "NOTIF_ID"),
                field(UpdateService.class, "NOTIF_PROGRESS"),
                field(UpdateService.class, "NOTIF_READY"),
        };
        for (int id : ids) {
            assertTrue("الرقم " + id + " متكرر", seen.add(id));
        }
    }
}
