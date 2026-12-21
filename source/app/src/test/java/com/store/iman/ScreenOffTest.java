package com.store.iman;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** دوسة واحدة على الباور وقت الأذان = إيقاف فورًا، لكل الأنواع (قرار المستخدم). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class ScreenOffTest {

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

    private AlertService service() {
        return Robolectric.buildService(AlertService.class).create().get();
    }

    private void press(Context ctx, String action) {
        ctx.sendBroadcast(new Intent(action));
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
    }

    @Test
    public void singlePressStopsPlayback() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        AlertService svc = service();
        call(svc, "registerScreenOff");
        assertTrue("المستمع اتسجل", (Boolean) field(svc, "screenOffRegistered"));

        press(ctx, Intent.ACTION_SCREEN_OFF);

        assertTrue("دوسة واحدة على الباور لازم توقف الصوت", (Boolean) field(svc, "finished"));
        assertFalse("المستمع لازم يتشال بعد الإيقاف", (Boolean) field(svc, "screenOffRegistered"));
    }

    @Test
    public void screenOnAloneDoesNotStop() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        AlertService svc = service();
        call(svc, "registerScreenOff");

        press(ctx, Intent.ACTION_SCREEN_ON);

        assertFalse("فتح الشاشة مش إيقاف", (Boolean) field(svc, "finished"));
        assertTrue("المستمع لسه شغال", (Boolean) field(svc, "screenOffRegistered"));
    }
}
