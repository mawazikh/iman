package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * سجل الأحداث المرقّم: معرّف واحد لكل تنبيه، وكل مرحلة بتتسجل بالترتيب،
 * والأحداث اللي بتسكّت كل حاجة (تغيير وقت/منطقة/تاريخ، ريستارت، تحديث، سحب إذن) بتتسجل كمان.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AlarmLogTest {

    private Context ctx;

    @Before
    public void setUp() {
        AlertReceiver.SYNC_FOR_TESTS = true;
        ctx = RuntimeEnvironment.getApplication();
        AlarmLog.clearEvents(ctx);
    }

    @Test
    public void alertIdIsStableAndDistinctPerPrayerAndKind() {
        long at = 1766000000000L;
        String a = AlarmLog.alertId(Notifications.KIND_ADHAN, PrayerTimes.FAJR, at);
        String b = AlarmLog.alertId(Notifications.KIND_ADHAN, PrayerTimes.FAJR, at);
        String c = AlarmLog.alertId(Notifications.KIND_ADHAN, PrayerTimes.ASR, at);
        String d = AlarmLog.alertId(Notifications.KIND_IQAMA, PrayerTimes.FAJR, at);
        assertEquals("نفس المدخلات = نفس المعرّف", a, b);
        assertNotEquals("صلاة مختلفة = معرّف مختلف", a, c);
        assertNotEquals("نوع مختلف = معرّف مختلف", a, d);
    }

    @Test
    public void everyStageIsRecordedInOrder() {
        long at = System.currentTimeMillis();
        String id = AlarmLog.alertId(Notifications.KIND_ADHAN, PrayerTimes.DHUHR, at);
        String[] stages = {AlarmLog.ST_SCHEDULED, AlarmLog.ST_RECEIVED, AlarmLog.ST_REQUEST_SERVICE,
                AlarmLog.ST_SERVICE_CREATED, AlarmLog.ST_SERVICE_STARTED, AlarmLog.ST_PLAYER_CREATED,
                AlarmLog.ST_PLAYER_PREPARED, AlarmLog.ST_PLAY_REQUESTED, AlarmLog.ST_PLAYING,
                AlarmLog.ST_DONE};
        for (String st : stages) AlarmLog.event(ctx, id, st, "");

        String dump = AlarmLog.eventsDump(ctx);
        assertTrue("المعرّف موجود في العرض", dump.contains(id));
        int last = -1;
        for (String st : stages) {
            int at2 = dump.indexOf(st);
            assertTrue("المرحلة مسجلة: " + st, at2 >= 0);
            assertTrue("الترتيب صح عند: " + st, at2 > last);
            last = at2;
        }
        assertEquals("عدد الأحداث", stages.length, AlarmLog.eventCount(ctx));
    }

    @Test
    public void startedIsNotProofItWasHeard() {
        long at = System.currentTimeMillis();
        AlarmLog.event(ctx, AlarmLog.alertId(Notifications.KIND_ADHAN, PrayerTimes.FAJR, at),
                AlarmLog.ST_PLAYING, "بدأ — مش دليل إن حد سمعه");
        assertTrue("السجل بيقول إن «بدأ» مش دليل السماع",
                AlarmLog.eventsDump(ctx).contains("مش دليل إن حد سمعه"));
    }

    @Test
    public void eachEventCarriesDeviceTimezoneAndScreenState() {
        AlarmLog.event(ctx, "A0-0101-0101", AlarmLog.ST_SERVICE_STARTED, "");
        String dump = AlarmLog.eventsDump(ctx);
        assertTrue("حالة الشاشة مسجلة", dump.contains("شاشة"));
        assertTrue("مستوى صوت المنبه مسجل", dump.contains("صوت المنبه"));
        assertTrue("المنطقة الزمنية مسجلة", dump.contains(java.util.TimeZone.getDefault().getID()));
    }

    @Test
    public void systemEventsAreRecorded() {
        Intent i = new Intent(ctx, BootReceiver.class)
                .setAction(Intent.ACTION_TIMEZONE_CHANGED);
        BootReceiver.SYNC_FOR_TESTS = true;
        new BootReceiver().onReceive(ctx, i);
        String dump = AlarmLog.eventsDump(ctx);
        assertTrue("حدث النظام مسجل", dump.contains(AlarmLog.ST_SYSTEM));
        assertTrue("السبب مسجل", dump.contains("TIMEZONE_CHANGED"));
    }

    @Test
    public void receiverChainLeavesReceivedAndServiceRequest() {
        long at = System.currentTimeMillis();
        Intent i = new Intent(ctx, AlertReceiver.class)
                .setAction(PrayerScheduler.ACTION_ADHAN)
                .putExtra(PrayerScheduler.EXTRA_PRAYER, PrayerTimes.ASR)
                .putExtra(PrayerScheduler.EXTRA_TIME, at);
        new AlertReceiver().onReceive(ctx, i);
        String dump = AlarmLog.eventsDump(ctx);
        assertTrue("التطبيق استقبل المنبه", dump.contains(AlarmLog.ST_RECEIVED));
        assertTrue("طلب تشغيل الخدمة", dump.contains(AlarmLog.ST_REQUEST_SERVICE));
        assertTrue("نفس معرّف التنبيه للاتنين",
                dump.contains(AlarmLog.alertId(Notifications.KIND_ADHAN, PrayerTimes.ASR, at)));
    }

    @Test
    public void eventsKeepTheWholeDayNotFourHundredLines() {
        // الاحتفاظ بقى بالوقت (٢٤ ساعة) مش بعدد أسطر: ٤٥٠ سطر في نفس اليوم
        // لازم يفضلوا كلهم، وإلا أحداث الصبح كانت تختفي قبل الضهر.
        for (int i = 0; i < 450; i++) {
            AlarmLog.event(ctx, "A0-0101-000" + (i % 10), AlarmLog.ST_SCHEDULED, "t" + i);
        }
        assertEquals("كل أسطر اليوم محفوظة", 450, AlarmLog.eventCount(ctx));
    }
}
