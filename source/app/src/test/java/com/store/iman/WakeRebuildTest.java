package com.store.iman;

import static org.junit.Assert.assertTrue;

import android.app.AlarmManager;
import android.content.Context;
import android.content.Intent;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

/**
 * فتح الشاشة = إعادة بناء الجدولة. ده اللي بيعالج تأجيل النظام للمنبهات في النوم العميق
 * (منبه منتصف الليل ضرب ٦:٥٩ ص بدل ١٢:٠٠ ص على جهاز المالك).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class WakeRebuildTest {

    private Context ctx;

    @Before
    public void setUp() {
        ctx = RuntimeEnvironment.getApplication();
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        Shadows.shadowOf(am).setCanScheduleExactAlarms(true);
        Shadows.shadowOf(am).getScheduledAlarms().clear();
        Prefs p = new Prefs(ctx);
        p.setGeo("EG", "الجيزة", 30.0131, 31.2089);
        for (int i = 0; i < 5; i++) {
            p.setAdhanEnabled(i, true);
            p.setIqamaEnabled(i, true);
        }
    }

    @Test
    public void unlockRebuildsTheSchedule() {
        // شيلنا أي جدولة: مفيش منبهات
        new PrefsAlarmLedger(ctx).clear();
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        Shadows.shadowOf(am).getScheduledAlarms().clear();
        assertTrue("البداية من غير منبهات",
                Alarms.sync(ctx).pending(System.currentTimeMillis()).isEmpty());

        Intent i = new Intent(Intent.ACTION_USER_PRESENT);
        new WakeRebuildReceiver().onReceive(ctx, i);

        int pending = Alarms.sync(ctx).pending(System.currentTimeMillis()).size();
        assertTrue("بعد فتح الشاشة الجدولة اتبنت: " + pending, pending > 0);
        assertTrue("فيه منبهات مسلّحة عند النظام",
                Shadows.shadowOf(am).getScheduledAlarms().size() > 0);
    }

    @Test
    public void otherActionsAreIgnored() {
        new PrefsAlarmLedger(ctx).clear();
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        Shadows.shadowOf(am).getScheduledAlarms().clear();

        new WakeRebuildReceiver().onReceive(ctx, new Intent(Intent.ACTION_SCREEN_ON));

        assertTrue("أكشن تاني ما بيعملش حاجة",
                Alarms.sync(ctx).pending(System.currentTimeMillis()).isEmpty());
    }
}
