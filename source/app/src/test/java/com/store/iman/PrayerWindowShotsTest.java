package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Notification;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.widget.FrameLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;

/**
 * لقطات نوافذ الاستيقاظ: إشعار الخدمة زي ما أندرويد بيرسمه، وسطر النافذة
 * وسطر «النظام مسمّعش» في سجل المنبهات.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PrayerWindowShotsTest {

    private static final String DIR = "/tmp/prayer-window/";
    private static final int W = 1080, H = 900;

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static void save(View v, String name, int w, int h) throws Exception {
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.AT_MOST));
        v.layout(0, 0, w, v.getMeasuredHeight());
        Bitmap bmp = Bitmap.createBitmap(w, Math.max(1, v.getMeasuredHeight()), Bitmap.Config.ARGB_8888);
        bmp.eraseColor(0xFF1B2A26);
        v.draw(new Canvas(bmp));
        File dir = new File(DIR);
        if (!dir.exists()) dir.mkdirs();
        File out = new File(dir, name);
        FileOutputStream os = new FileOutputStream(out);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
        os.close();
        assertTrue("اللقطة فيها محتوى: " + name, out.length() > 5000);
    }

    @Test
    public void windowNotificationIsSilentAndOngoing() throws Exception {
        // شكل الإشعار في شريط النظام مينفعش يترسم هنا (الرسم ده عند النظام نفسه)،
        // فالفحص بيتأكد من محتواه الفعلي: العنوان، النص، إنه مستمر، وإنه ساكت.
        Context ctx = RuntimeEnvironment.getApplication();
        Notification n = PrayerWindowService.buildNotification(ctx, "قبل المغرب");
        assertNotNull("الإشعار اتبنى", n);
        CharSequence title = n.extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence text = n.extras.getCharSequence(Notification.EXTRA_TEXT);
        assertEquals("عنوان الإشعار", "قبل المغرب", String.valueOf(title));
        assertTrue("نص الإشعار بيقول إن التطبيق صاحي",
                String.valueOf(text).contains("صاحي"));
        assertTrue("الإشعار مستمر", (n.flags & Notification.FLAG_ONGOING_EVENT) != 0);
        assertEquals("أهمية منخفضة", Notification.PRIORITY_LOW, n.priority);
        System.out.println("WINDOW_NOTIF title=" + title + " | text=" + text
                + " | ongoing=" + ((n.flags & Notification.FLAG_ONGOING_EVENT) != 0)
                + " | prio=" + n.priority);
    }

    @Test
    public void alarmLogShowsWindowAndMissedLines() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        // سطر نافذة بدأت، وسطر «النظام مسمّعش» — زي ما بيتكتبوا في السجل فعلًا.
        // السجل بيعرض: سطور الأحداث (event) وملاحظات التشخيص (note). بنحط الاتنين
        // بنفس النص اللي الكود بيكتبه فعلًا.
        AlarmLog.event(ctx, "window-2", AlarmLog.ST_SCHEDULED, "نافذة الصلاة بدأت");
        AlarmLog.event(ctx, AlarmLog.alertId("adhan", PrayerTimes.DHUHR, System.currentTimeMillis() - 600_000L),
                AlarmLog.ST_MISSED, "النظام مسمّعش — تأخير ٦٠٠ث، والمسموح ١٢٠ث");
        AlarmLog.note(ctx, "نافذة الصلاة بدأت (قبل المغرب) — التطبيق صاحي");
        AlarmLog.note(ctx, "النظام مسمّعش: adhan:2:20261228 — تأخير ٦٠٠ث أكتر من نافذة النوع، فمفيش تشغيل");

        AlarmLogActivity a = Robolectric.buildActivity(AlarmLogActivity.class).setup().get();
        idle(600);
        View root = a.getWindow().getDecorView();
        save(root, "2-alarm-log-window.png", W, 1920);
        System.out.println("LOG_SHOT saved");
    }
}
