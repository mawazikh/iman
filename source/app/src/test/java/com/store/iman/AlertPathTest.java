package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * مسار التنبيه الموحّد بعد إعادة البناء: قناة ساكتة عالية الأهمية، حل مصدر لكل نوع،
 * وفشل نوع مايلمسش علامة نوع تاني.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AlertPathTest {

    private Context ctx;

    @Before
    public void setUp() {
        ctx = RuntimeEnvironment.getApplication();
        Prefs p = new Prefs(ctx);
        p.setGeo("EG", "الجيزة", 30.0131, 31.2089);
        AlertReceiver.SYNC_FOR_TESTS = true;
    }

    /** فشل الإقامة مايمسحش علامة إن أذان نفس الصلاة اشتغل. */
    @Test
    public void failedIqamaDoesNotClearTheAdhanClaim() {
        long at = System.currentTimeMillis();
        assertTrue("حجزنا الأذان", Alerts.claimFired(ctx, PrayerTimes.DHUHR));
        assertTrue(Alerts.isFired(ctx, PrayerTimes.DHUHR));

        Alerts.PlayAttempt failing = new Alerts.PlayAttempt() {
            @Override
            public boolean play(Context c, String kind, int prayer, long t, String adhanId) {
                return false;
            }
        };
        boolean ok = Alerts.deliverAlert(ctx, Notifications.KIND_IQAMA, PrayerTimes.DHUHR, at, null, failing);
        assertFalse("الإقامة فشلت", ok);
        assertTrue("علامة الأذان لازم تفضل", Alerts.isFired(ctx, PrayerTimes.DHUHR));
    }

    /** قناة الخدمة الأمامية: عالية الأهمية وساكتة بقصد — الصوت من المشغل. */
    @Test
    public void serviceChannelIsHighAndSilent() {
        Notifications.ensureChannels(ctx, AdhanCatalog.DEFAULT_ID);
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel ch = nm.getNotificationChannel(Notifications.CHANNEL_ALERT_V6);
        assertNotNull("قناة alert_v6 موجودة", ch);
        assertEquals(NotificationManager.IMPORTANCE_HIGH, ch.getImportance());
        assertTrue("قناة الخدمة ساكتة (الصوت من المشغل)", ch.getSound() == null);
    }

    /** قناة الإقامة بقت ببصمة الصوت في الـid — قناة قديمة ساكتة مايتقفلش عليها. */
    @Test
    public void iqamaChannelCarriesTheSoundTag() {
        String id = Notifications.iqamaChannel(ctx);
        assertTrue("اسم القناة فيه v5 — " + id, id.startsWith("iqama_v5_"));
        String rawName = IqamaCatalog.rawNameFor(ctx, new Prefs(ctx).getIqamaSoundId());
        assertTrue("فيه اسم الملف — " + id, id.contains(rawName));
        assertTrue("فيه بصمة الصوت — " + id, id.length() > ("iqama_v5_" + rawName + "_").length());
    }

    /** كل نوع بيحل مصدره: الإقامة والشروق والسحور من res/raw، والأذان ممكن ملف/بث/مضمّن. */
    @Test
    public void everyKindResolvesASource() {
        String[] kinds = {Notifications.KIND_IQAMA, Notifications.KIND_SUNRISE, Notifications.KIND_SUHOOR};
        for (String k : kinds) {
            AlertSource.Resolved r = AlertSource.resolve(ctx, k, PrayerTimes.FAJR, null);
            assertNotNull("مصدر " + k, r.primary);
            assertTrue("مصدر " + k + " من res/raw", r.primary.toString().startsWith("android.resource://"));
        }
        AlertSource.Resolved adhan = AlertSource.resolve(ctx, Notifications.KIND_ADHAN,
                PrayerTimes.FAJR, AdhanCatalog.PREFERRED_DEFAULT_ID);
        assertNotNull("مصدر الأذان", adhan.primary);
    }

    /** المسار التاني اللي طلبه: أذان ملفه محمّل على الجهاز (مش مضمّن) — يتفتح كملف. */
    @Test
    public void downloadedAdhanResolvesToAFile() throws Exception {
        String id = null;
        String file = null;
        for (AdhanCatalog.Adhan a : AdhanCatalog.all(ctx)) {
            if (a.adhanFile == null) continue;
            if (AdhanCatalog.rawId(ctx, a.adhanFile) != 0) continue;
            id = a.id;
            file = a.adhanFile;
            break;
        }
        assertNotNull("فيه أذان بيتحمّل في الكاتالوج", id);
        java.io.File dir = new java.io.File(ctx.getFilesDir(), "adhan");
        assertTrue(dir.exists() || dir.mkdirs());
        java.io.File f = writeFakeMp3(dir, file + ".mp3");

        AlertSource.Resolved r = AlertSource.resolve(ctx, Notifications.KIND_ADHAN, PrayerTimes.FAJR, id);
        assertNotNull("فيه مصدر", r.primary);
        assertTrue("المصدر ملف محمّل — " + r.primary, "file".equals(r.primary.getScheme()));
        assertTrue("الوصف بيقول محمّل — " + r.label, r.label.contains("محمّل"));
        assertNotNull("وفيه بديل مضمّن", r.fallback);
    }

    /** ملف mp3 صالح للفحص: هيدر ID3 + حشو لحد الحد الأدنى. */
    static java.io.File writeFakeMp3(java.io.File dir, String fileName) throws Exception {
        if (!dir.exists()) dir.mkdirs();
        java.io.File f = new java.io.File(dir, fileName);
        java.io.FileOutputStream out = new java.io.FileOutputStream(f);
        byte[] head = new byte[] {'I', 'D', '3', 4, 0, 0, 0, 0, 0, 0};
        out.write(head);
        out.write(new byte[(int) AdhanDownloads.MIN_BYTES + 1024]);
        out.close();
        return f;
    }
}
