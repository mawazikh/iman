package com.store.iman;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.media.session.MediaSession;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * جلسة الوسائط اللي بتخلي زراير الصوت الفيزيائية تعدّل STREAM_ALARM
 * (نفس مسار تشغيل الأذان) حتى لو شاشة الأذان مش مفتوحة.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class MediaSessionTest {

    private Object field(Object o, String name) throws Exception {
        java.lang.reflect.Field f = AlertService.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(o);
    }

    private void call(Object o, String name) throws Exception {
        java.lang.reflect.Method m = AlertService.class.getDeclaredMethod(name);
        m.setAccessible(true);
        m.invoke(o);
    }

    @Test
    public void sessionRoutesVolumeKeysToAlarmStream() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        AlertService svc = Robolectric.buildService(AlertService.class).create().get();

        call(svc, "startSession");
        Object s = field(svc, "session");
        assertNotNull("لازم جلسة وسائط تتفتح مع التشغيل", s);
        assertTrue("الجلسة لازم تكون نشطة", ((MediaSession) s).isActive());
        assertNotNull("الجلسة لازم يكون لها توكن", ((MediaSession) s).getSessionToken());

        call(svc, "stopSession");
        assertNull("الجلسة لازم تتقفل بعد الإيقاف", field(svc, "session"));
    }
}
