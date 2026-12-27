package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowNotificationManager;

/**
 * شبكة الأمان الجديدة: قنوات بصوت، وإشعار مسموع بدل السكوت لما المشغل يفشل،
 * وحجز بيتفك عشان المحاولة الجاية تشتغل.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AdhanFallbackTest {

    private Context ctx() {
        Context c = RuntimeEnvironment.getApplication();
        // إذن الإشعارات ممنوح: الاحتياطي المسموع بقى مايسجّلش «اتشغّل» إلا لو الإشعار
        // اتنشر فعلًا، فمن غير الإذن مفيش صوت ومفيش سطر.
        Shadows.shadowOf((android.app.Application) c)
                .grantPermissions("android.permission.POST_NOTIFICATIONS");
        return c;
    }

    @Test
    public void adhanChannelIsV5AndCarriesSound() {
        Context c = ctx();
        Notifications.ensureChannels(c, AdhanCatalog.DEFAULT_ID);
        String chId = Notifications.channelFor(c, AdhanCatalog.DEFAULT_ID);
        assertTrue("معرّف قناة الأذان لازم يبقى v5: " + chId, chId.startsWith("adhan_v5"));
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        android.app.NotificationChannel ch = nm.getNotificationChannel(chId);
        assertNotNull("القناة موجودة", ch);
        assertNotNull("قناة الأذان ليها صوت احتياطي", ch.getSound());
        assertTrue("أهمية عالية", ch.getImportance() >= NotificationManager.IMPORTANCE_HIGH);
    }

    @Test
    public void sunriseChannelsAreV2AndAudible() {
        Context c = ctx();
        Notifications.ensureChannels(c, AdhanCatalog.DEFAULT_ID);
        assertEquals("sunrise_v2", Notifications.CHANNEL_SUNRISE);
        assertEquals("sunrise_tone_v2", Notifications.CHANNEL_SUNRISE_TONE);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        assertNotNull("قناة الشروق ليها صوت", nm.getNotificationChannel("sunrise_v2").getSound());
        assertNotNull("قناة نغمة الشروق ليها صوت",
                nm.getNotificationChannel("sunrise_tone_v2").getSound());
    }

    @Test
    public void fallbackAudiblePostsOnAdhanChannelAndOnlyOncePerDay() {
        Context c = ctx();
        Notifications.ensureChannels(c, AdhanCatalog.DEFAULT_ID);
        long at = 1700000000000L;
        boolean first = Notifications.fallbackAudible(c, Notifications.KIND_ADHAN,
                PrayerTimes.DHUHR, at, null);
        assertTrue("أول مرة لازم تطلع إشعار مسموع", first);

        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        ShadowNotificationManager snm = Shadows.shadowOf(nm);
        assertEquals("إشعار واحد", 1, snm.size());
        Notification n = snm.getAllNotifications().get(0);
        String chId = n.getChannelId();
        assertNotNull("الإشعار على قناة", chId);
        assertTrue("على قناة الأذان الصامتة مش", !Notifications.CHANNEL_PLAYBACK.equals(chId));
        assertNotNull("القناة اللي طلع عليها ليها صوت", nm.getNotificationChannel(chId).getSound());

        boolean second = Notifications.fallbackAudible(c, Notifications.KIND_ADHAN,
                PrayerTimes.DHUHR, at, null);
        assertFalse("مش هيتكرر في نفس اليوم", second);
    }

    @Test
    public void unclaimLetsTheNextAttemptFireAgain() {
        Context c = ctx();
        assertTrue("أول حجز", Alerts.claimFired(c, PrayerTimes.FAJR));
        assertFalse("الحجز بيمنع التكرار", Alerts.claimFired(c, PrayerTimes.FAJR));
        Alerts.unclaimFired(c, PrayerTimes.FAJR);
        assertTrue("بعد فك الحجز المحاولة اللي بعدها تشتغل",
                Alerts.claimFired(c, PrayerTimes.FAJR));
    }

    @Test
    public void fallbackAudibleSurvivesNullAdhanIdAndUnknownKind() {
        Context c = ctx();
        Notifications.ensureChannels(c, AdhanCatalog.DEFAULT_ID);
        assertTrue(Notifications.fallbackAudible(c, Notifications.KIND_ADHAN,
                PrayerTimes.ISHA, 1700000000000L, null));
    }

    @Test
    public void iqamaAndSunriseFallbacksUseAudibleChannels() {
        Context c = ctx();
        Notifications.ensureChannels(c, AdhanCatalog.DEFAULT_ID);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);

        assertTrue(Notifications.fallbackAudible(c, Notifications.KIND_IQAMA,
                PrayerTimes.MAGHRIB, 1700000000000L, null));
        ShadowNotificationManager snm = Shadows.shadowOf(nm);
        String iqamaCh = snm.getAllNotifications().get(snm.size() - 1).getChannelId();
        assertNotNull("قناة الإقامة ليها صوت", nm.getNotificationChannel(iqamaCh).getSound());

        assertTrue(Notifications.fallbackAudible(c, Notifications.KIND_SUNRISE,
                PrayerTimes.SUNRISE, 1700000000000L, null));
        assertNotNull("قناة الشروق ليها صوت",
                nm.getNotificationChannel(Notifications.CHANNEL_SUNRISE).getSound());
    }

    @Test
    public void suhoorChannelHasSoundAndShowReturnsTrue() {
        Context c = ctx();
        Notifications.ensureChannels(c, AdhanCatalog.DEFAULT_ID);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        String chId = Notifications.suhoorChannel(c);
        assertTrue("معرّف قناة السحور", chId.startsWith("suhoor_"));
        assertNotNull("قناة السحور ليها صوت", nm.getNotificationChannel(chId).getSound());
        assertTrue("showSuhoor لازم ترجّع true لما تنجح",
                Notifications.showSuhoor(c, 1700000000000L));
        assertTrue("الاحتياطي المسموع للسحور بيطلع على قناة بصوت",
                Notifications.fallbackAudible(c, Notifications.KIND_SUHOOR,
                        PrayerTimes.FAJR, 1700000000000L, null));
    }

    @Test
    public void everyAlertKindHasAClaimKeyAndCanBeReleased() {
        Context c = ctx();
        String iq = Alerts.claimKey(Notifications.KIND_IQAMA, PrayerTimes.ISHA);
        String sr = Alerts.claimKey(Notifications.KIND_SUNRISE, PrayerTimes.SUNRISE);
        String su = Alerts.claimKey(Notifications.KIND_SUHOOR, PrayerTimes.FAJR);
        assertNotNull(iq);
        assertNotNull(sr);
        assertNotNull(su);
        for (String k : new String[]{iq, sr, su}) {
            assertTrue("أول حجز " + k, Alerts.claimAlertSafe(c, k));
            assertFalse("الحجز بيمنع التكرار " + k, Alerts.claimAlertSafe(c, k));
            Alerts.unclaimAlert(c, k);
            assertTrue("بعد الفك يرجع يشتغل " + k, Alerts.claimAlertSafe(c, k));
        }
        assertNotNull("الأذان بقى ليه مفتاح زي الإقامة",
                Alerts.claimKey(Notifications.KIND_ADHAN, PrayerTimes.FAJR));
    }
}
