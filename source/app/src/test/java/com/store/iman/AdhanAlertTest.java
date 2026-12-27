package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

/** شاشة وقت الأذان: بتظهر لكل الأنواع، والصوت مش بيتوقف غير بزرار «إيقاف». */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AdhanAlertTest {

    private AdhanAlertActivity open(String kind, int prayer) {
        Context ctx = RuntimeEnvironment.getApplication();
        Shadows.shadowOf((android.app.Application) ctx)
                .grantPermissions("android.permission.POST_NOTIFICATIONS");
        Intent intent = AdhanAlertActivity.intent(ctx, kind, prayer, 1700000000000L);
        return Robolectric.buildActivity(AdhanAlertActivity.class, intent).setup().get();
    }

    private static boolean hasText(View v, String text) {
        if (v instanceof TextView && text.contentEquals(((TextView) v).getText())) return true;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                if (hasText(g.getChildAt(i), text)) return true;
            }
        }
        return false;
    }

    @Test
    public void adhanScreenShowsPrayerNameAndStopButton() {
        AdhanAlertActivity a = open(Notifications.KIND_ADHAN, PrayerTimes.ASR);
        View root = a.getWindow().getDecorView();
        assertTrue("اسم الصلاة", hasText(root, PrayerTimes.NAMES[PrayerTimes.ASR]));
        assertTrue("زرار الإيقاف", hasText(root, "إيقاف"));
        assertTrue("مفيش تكبير على الشاشة", !hasText(root, "الله أكبر"));
        assertTrue("مفيش سطر زايد فوق", !hasText(root, "حان الآن وقت صلاة"));
    }

    @Test
    public void sunriseHasItsOwnTitle() {
        assertTrue(hasText(open(Notifications.KIND_SUNRISE, PrayerTimes.SUNRISE).getWindow().getDecorView(), "الشروق"));
    }

    // مقسومة لاختبار لكل شاشة: بناء شاشة أذان واحدة بياخد ~٤٠ ثانية في Robolectric،
    // فالاختبار الواحد لازم يفتح شاشة واحدة بس عشان يخلص جوّه سقف الجلسة.
    @Test
    public void suhoorHasItsOwnTitle() {
        assertTrue(hasText(open(Notifications.KIND_SUHOOR, PrayerTimes.FAJR).getWindow().getDecorView(), "السحور"));
    }

    @Test
    public void iqamaHasItsOwnTitle() {
        View iqama = open(Notifications.KIND_IQAMA, PrayerTimes.MAGHRIB).getWindow().getDecorView();
        // شاشة الإقامة: «قد قامت الصلاة» فوق، واسم الصلاة بخط صغير تحتها، ومن غير كلمة «الإقامة».
        assertTrue("نص الإقامة", hasText(iqama, Notifications.IQAMA_LINE));
        assertTrue("اسم الصلاة", hasText(iqama, PrayerTimes.NAMES[PrayerTimes.MAGHRIB]));
        assertFalse("مفيش كلمة الإقامة", hasText(iqama, "الإقامة"));
    }

    @Test
    public void notificationOpensTheAlertScreenAndHasAFullScreenIntent() {
        Context ctx = RuntimeEnvironment.getApplication();
        Shadows.shadowOf((android.app.Application) ctx)
                .grantPermissions("android.permission.POST_NOTIFICATIONS");
        Notification n = Notifications.build(ctx, Notifications.KIND_ADHAN, PrayerTimes.ASR,
                System.currentTimeMillis(), AdhanCatalog.DEFAULT_ID, true, true);

        assertNotNull("لازم full-screen intent", n.fullScreenIntent);
        assertTrue("الإشعار لازم يبقى مستمر", (n.flags & Notification.FLAG_ONGOING_EVENT) != 0);
        assertTrue("مايتقفلش لوحده", (n.flags & Notification.FLAG_AUTO_CANCEL) == 0);
        assertNotNull("أزرار الإشعار", n.actions);
        // زرار واحد بس: إيقاف
        assertEquals(1, n.actions.length);
        assertEquals("إيقاف", String.valueOf(n.actions[0].title));
        assertNotNull("الضغط على الإشعار بيفتح شاشة الأذان", n.contentIntent);
    }

    @Test
    public void iqamaAlarmsAreScheduledToo() {
        Context ctx = RuntimeEnvironment.getApplication();
        Shadows.shadowOf((android.app.Application) ctx)
                .grantPermissions("android.permission.POST_NOTIFICATIONS");
        Prefs prefs = new Prefs(ctx);
        prefs.setGeo("EG", "الجيزة", 30.0131, 31.2089);
        for (int i = 0; i < 5; i++) {
            prefs.setAdhanEnabled(i, true);
            prefs.setIqamaEnabled(i, true);
        }
        PrayerTimes pt = PrayerTimes.compute(java.util.Calendar.getInstance(),
                prefs.getLat(), prefs.getLon(),
                PrayerTimes.method(prefs.getPrayerMethod()), prefs.isHanafiAsr());
        // بنقيس الخطة نفسها من أول اليوم، مش الساعة الحقيقية: الجدولة يوم واحد بس،
        // فبعد العشا مفيش إقامة لسه جاية النهاردة.
        long beforeFajr = pt.timeMillis[PrayerTimes.FAJR] - 3600L * 1000L;
        int iqama = 0;
        for (long[] x : PrayerScheduler.plan(prefs, pt, beforeFajr)) {
            if (x[0] == 1) iqama++;
        }
        assertEquals("لازم يبقى فيه ٥ منبهات إقامة في خطة اليوم", 5, iqama);
    }

    @Test
    public void previewNotificationHasNoFullScreenIntent() {
        Context ctx = RuntimeEnvironment.getApplication();
        Shadows.shadowOf((android.app.Application) ctx)
                .grantPermissions("android.permission.POST_NOTIFICATIONS");
        Notification n = Notifications.build(ctx, Notifications.KIND_ADHAN, PrayerTimes.ASR,
                System.currentTimeMillis(), AdhanCatalog.DEFAULT_ID, true, false);
        assertNull("المعاينة مالهاش شاشة ملغ الشاشة", n.fullScreenIntent);
    }

    @Test
    public void stopReceiverCancelsTheNotification() {
        Context ctx = RuntimeEnvironment.getApplication();
        Shadows.shadowOf((android.app.Application) ctx)
                .grantPermissions("android.permission.POST_NOTIFICATIONS");
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        Notifications.post(ctx, Notifications.KIND_ADHAN, PrayerTimes.ASR,
                System.currentTimeMillis(), AdhanCatalog.DEFAULT_ID, true, true);
        assertEquals(1, Shadows.shadowOf(nm).getAllNotifications().size());

        new StopAlertReceiver().onReceive(ctx, new Intent(StopAlertReceiver.ACTION_STOP_ALERT)
                .putExtra(StopAlertReceiver.EXTRA_KIND, Notifications.KIND_ADHAN));

        assertEquals("الإشعار لازم يتمسح", 0, Shadows.shadowOf(nm).getAllNotifications().size());
    }

    @Test
    public void iqamaCatalogHasTheFiveDeliveredShortSounds() {
        Context ctx = RuntimeEnvironment.getApplication();
        Shadows.shadowOf((android.app.Application) ctx)
                .grantPermissions("android.permission.POST_NOTIFICATIONS");
        java.util.List<IqamaCatalog.Sound> all = IqamaCatalog.all(ctx);
        assertEquals(5, all.size());
        String[] expected = {"مشاري العفاسي", "فاروق حضراوي · مكة", "ماجد عباس · مكة",
                "أحمد بسنوي · مكة", "عصام علي خان · مكة"};
        for (int i = 0; i < expected.length; i++) {
            assertEquals(expected[i], all.get(i).label);
            assertTrue("ملف الصوت موجود: " + all.get(i).rawName,
                    IqamaCatalog.rawId(ctx, all.get(i).id) != 0);
        }
    }

    @Test
    public void backdropImageIsInTheAssets() throws Exception {
        android.content.Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
        Shadows.shadowOf((android.app.Application) ctx)
                .grantPermissions("android.permission.POST_NOTIFICATIONS");
        String[] files = ctx.getAssets().list("adhan_bg");
        assertNotNull(files);
        boolean found = false;
        for (String f : files) {
            if (f.toLowerCase(java.util.Locale.US).endsWith(".png")) found = true;
        }
        assertTrue("لازم تبقى فيه صورة خلفية في assets/adhan_bg", found);
    }

    @Test
    public void aboutScreenShowsTheAppNameAndVersion() {
        AboutActivity a = Robolectric.buildActivity(AboutActivity.class).setup().get();
        View root = a.getWindow().getDecorView();
        assertTrue("اسم التطبيق", hasText(root, "إيمان"));
        assertTrue("الإصدار", hasText(root, BuildConfig.VERSION_NAME));
    }
}
