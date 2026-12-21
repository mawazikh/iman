package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.Context;
import android.content.Intent;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** حارس المنبهات: كل نص ساعة، نداء متكرر آمن، وبيتقوم بعد الريستارت. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AlarmKeeperTest {

    private static final long HALF_HOUR = 30L * 60L * 1000L;

    private static JobScheduler js(Context c) {
        return (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
    }

    private static JobInfo keeper(Context c) {
        for (JobInfo j : js(c).getAllPendingJobs()) {
            if (j.getId() == AlarmKeeperService.JOB_ID) return j;
        }
        return null;
    }

    private static int keeperCount(Context c) {
        int n = 0;
        for (JobInfo j : js(c).getAllPendingJobs()) if (j.getId() == AlarmKeeperService.JOB_ID) n++;
        return n;
    }

    @Test
    public void ensureIsIdempotentAndHalfHourly() {
        Context c = RuntimeEnvironment.getApplication();
        AlarmKeeperService.ensure(c);
        AlarmKeeperService.ensure(c);
        AlarmKeeperService.ensure(c);
        assertEquals("مهمة واحدة بس مهما نادينا", 1, keeperCount(c));
        JobInfo j = keeper(c);
        assertNotNull(j);
        assertEquals("كل نص ساعة", HALF_HOUR, j.getIntervalMillis());
        assertTrue("بتفضل بعد الريستارت", j.isPersisted());
        assertEquals("من غير شبكة", JobInfo.NETWORK_TYPE_NONE, j.getNetworkType());
    }

    @Test
    public void oldSixHourJobIsUpgraded() {
        Context c = RuntimeEnvironment.getApplication();
        js(c).schedule(new JobInfo.Builder(AlarmKeeperService.JOB_ID,
                new android.content.ComponentName(c, AlarmKeeperService.class))
                .setPeriodic(6L * 60L * 60L * 1000L)
                .setPersisted(true)
                .build());
        AlarmKeeperService.ensure(c);
        assertEquals(1, keeperCount(c));
        assertEquals("المدى القديم بيتشال", HALF_HOUR, keeper(c).getIntervalMillis());
    }

    @Test
    public void bootReceiverRearmsKeeper() {
        Context c = RuntimeEnvironment.getApplication();
        assertEquals("مفيش حارس قبل الريستارت", 0, keeperCount(c));
        BootReceiver.SYNC_FOR_TESTS = true;
        new BootReceiver().onReceive(c, new Intent(Intent.ACTION_BOOT_COMPLETED));
        JobInfo j = keeper(c);
        assertNotNull("الحارس رجع بعد الريستارت", j);
        assertEquals(HALF_HOUR, j.getIntervalMillis());
        assertTrue(j.isPersisted());
    }
}
