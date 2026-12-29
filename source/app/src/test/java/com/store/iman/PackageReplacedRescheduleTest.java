package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.AlarmManager;
import android.content.Context;
import android.content.Intent;

import com.store.iman.sched.AlarmEntry;
import com.store.iman.sched.AlarmState;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.util.List;

/**
 * تحديث التطبيق (APK جديد) لازم يعيد بناء الجدولة فورًا — مش يستنى منتصف الليل
 * ومش يستنى المستخدم يفتح التطبيق. التست بيرمي البroadcast الحقيقي
 * (MY_PACKAGE_REPLACED) وبيتأكد إن المنبهات اتسلحت فعلًا وإن السطر اتكتب بالعدد.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class PackageReplacedRescheduleTest {

    private Context ctx;
    private AlarmManager am;

    @Before
    public void setUp() {
        ctx = RuntimeEnvironment.getApplication();
        Prefs prefs = new Prefs(ctx);
        am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        Shadows.shadowOf(am).setCanScheduleExactAlarms(true);
        Shadows.shadowOf(am).getScheduledAlarms().clear();
        prefs.setGeo("EG", "الجيزة", 30.0131, 31.2089);
        for (int i = 0; i < 5; i++) {
            prefs.setAdhanEnabled(i, true);
            prefs.setIqamaEnabled(i, true);
        }
        prefs.setSunriseAlertEnabled(true);
        BootReceiver.SYNC_FOR_TESTS = true;
    }

    @Test
    public void packageReplacedReschedulesImmediately() {
        new BootReceiver().onReceive(ctx, new Intent(Intent.ACTION_MY_PACKAGE_REPLACED));

        assertTrue("المنبهات اتسلحت على النظام فورًا",
                Shadows.shadowOf(am).getScheduledAlarms().size() > 0);

        int scheduled = 0;
        PrefsAlarmLedger ledger = new PrefsAlarmLedger(ctx);
        ledger.reload();   // المدخلات بتتقري من التخزين بالـreload، مش في الذاكرة
        List<AlarmEntry> entries = ledger.entries();
        for (AlarmEntry e : entries) {
            if (e.state() == AlarmState.SCHEDULED) scheduled++;
        }
        assertTrue("الليدجر فيه منبهات متسلحة بعد التحديث", scheduled > 0);

        StringBuilder dump = new StringBuilder();
        for (String[] n : AlarmLog.notesWithTime(ctx)) dump.append(n[1]).append("\n");
        assertTrue("السطر بيقول اتسلح كام: " + dump, dump.indexOf("إعادة جدولة بعد التحديث") >= 0);
    }

    @Test
    public void updateReasonIsUpdateNotManual() {
        assertEquals("سبب إعادة البناء بعد التحديث مسجّل باسمه",
                com.store.iman.sched.AlarmSync.Reason.UPDATE,
                BootReceiver.reason(Intent.ACTION_MY_PACKAGE_REPLACED));
        assertNotNull("ومفيش سقوط على MANUAL",
                BootReceiver.reason(Intent.ACTION_MY_PACKAGE_REPLACED));
    }
}
