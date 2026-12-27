package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowNotificationManager;

/** ضغطة الإشعار لازم تفتح الشاشة الصح، مش الرئيسية. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class NotificationTapTest {

    private Context ctx;

    @Before
    public void setUp() {
        ctx = RuntimeEnvironment.getApplication();
        Shadows.shadowOf((android.app.Application) ctx)
                .grantPermissions("android.permission.POST_NOTIFICATIONS");
        Notifications.ensureChannels(ctx, AdhanCatalog.DEFAULT_ID);
        ((NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE)).cancelAll();
    }

    /** بيدوّر على الإشعار بعنوانه ويرجّع الشاشة اللي هيقفلها الضغط. */
    private String tapTarget(String title) {
        ShadowNotificationManager snm = Shadows.shadowOf(
                (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE));
        for (Notification n : snm.getAllNotifications()) {
            if (n.extras == null) continue;
            CharSequence t = n.extras.getCharSequence(Notification.EXTRA_TITLE);
            if (t == null || !title.contentEquals(t)) continue;
            assertNotNull("الإشعار " + title + " مالوش contentIntent", n.contentIntent);
            Intent saved = Shadows.shadowOf(n.contentIntent).getSavedIntent();
            assertNotNull("الـintent المحفوظ فاضي", saved);
            assertNotNull("الـintent مالوش component", saved.getComponent());
            return saved.getComponent().getClassName();
        }
        throw new AssertionError("مفيش إشعار بعنوان " + title);
    }

    private Intent tapIntent(String title) {
        ShadowNotificationManager snm = Shadows.shadowOf(
                (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE));
        for (Notification n : snm.getAllNotifications()) {
            if (n.extras == null) continue;
            CharSequence t = n.extras.getCharSequence(Notification.EXTRA_TITLE);
            if (t == null || !title.contentEquals(t)) continue;
            return Shadows.shadowOf(n.contentIntent).getSavedIntent();
        }
        throw new AssertionError("مفيش إشعار بعنوان " + title);
    }

    @Test
    public void adhkarMorningOpensTheAdhkarSectionScreen() {
        Notifications.showAdhkar(ctx, PrayerTimes.FAJR, System.currentTimeMillis());
        assertEquals(AdhkarSectionActivity.class.getName(), tapTarget("أذكار الصباح"));
        assertEquals(AdhkarSections.TAB_MORNING,
                tapIntent("أذكار الصباح").getIntExtra(AdhkarSectionActivity.EXTRA_SECTION, -1));
    }

    @Test
    public void adhkarEveningOpensTheEveningSection() {
        Notifications.showAdhkar(ctx, PrayerTimes.ASR, System.currentTimeMillis());
        assertEquals(AdhkarSectionActivity.class.getName(), tapTarget("أذكار المساء"));
        assertEquals(AdhkarSections.TAB_EVENING,
                tapIntent("أذكار المساء").getIntExtra(AdhkarSectionActivity.EXTRA_SECTION, -1));
    }

    @Test
    public void dailyVerseOpensItsOwnScreen() {
        Notifications.showDaily(ctx, "سورة البقرة ٢٥٥", "آية", "حديث");
        assertEquals(DailyReminderActivity.class.getName(), tapTarget("آية وحديث اليوم"));
    }

    @Test
    public void fastingReminderOpensTheFastingScreen() {
        Notifications.showFasting(ctx, "الاثنين");
        assertEquals(FastingActivity.class.getName(), tapTarget("بكرة صيام"));
    }
}
