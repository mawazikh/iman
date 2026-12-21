package com.store.iman;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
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
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** شاشة «سجل المنبهات»: كل تنبيه بسطر مفهوم، الأحدث الأول، وحالة فاضية. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AlarmLogScreenShotTest {

    private static final String DIR = "/tmp/alarm-log/";
    private static final int W = 1080, H = 1920;

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static void save(View root, String name) throws Exception {
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        assertTrue("اللقطة فيها محتوى", f.length() > 20000);
    }

    private static boolean hasText(View root, String part) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null && t.toString().contains(part)) return true;
            }
        }
        return false;
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    @Test
    public void emptyState() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        c.getSharedPreferences("islami_alarm_log", Context.MODE_PRIVATE).edit().clear().commit();
        AlarmLogActivity a = Robolectric.buildActivity(AlarmLogActivity.class).setup().get();
        idle(300);
        View root = a.getWindow().getDecorView();
        assertTrue("حالة فاضية", hasText(root, "لسه مفيش تنبيهات"));
        save(root, "0-empty.png");
    }

    @Test
    public void rowsWithStates() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        c.getSharedPreferences("islami_alarm_log", Context.MODE_PRIVATE).edit().clear().commit();
        long now = System.currentTimeMillis();
        // إقامة العصر: المنبه وصل والصوت اشتغل
        long iqamaAt = now - 3600_000L;
        AlarmLog.record(c, Notifications.KIND_IQAMA, PrayerTimes.ASR, iqamaAt, true);
        AlarmLog.event(c, AlarmLog.alertId(Notifications.KIND_IQAMA, PrayerTimes.ASR, iqamaAt),
                AlarmLog.ST_RECEIVED, "المنبه وصل للتطبيق");
        AlarmLog.event(c, AlarmLog.alertId(Notifications.KIND_IQAMA, PrayerTimes.ASR, iqamaAt),
                AlarmLog.ST_PLAYING, "الصوت بدأ");
        // أذان الظهر: المنبه وصل بس الصوت ماشتغلش، والإشعارات كانت مقفولة
        long dhuhrAt = now - 7200_000L;
        AlarmLog.record(c, Notifications.KIND_ADHAN, PrayerTimes.DHUHR, dhuhrAt, false);
        AlarmLog.event(c, AlarmLog.alertId(Notifications.KIND_ADHAN, PrayerTimes.DHUHR, dhuhrAt),
                AlarmLog.ST_RECEIVED, "المنبه وصل للتطبيق");

        AlarmLogActivity a = Robolectric.buildActivity(AlarmLogActivity.class).setup().get();
        idle(300);
        View root = a.getWindow().getDecorView();
        assertTrue("سطر إقامة العصر", hasText(root, "إقامة العصر"));
        assertTrue("اشتغل", hasText(root, "اشتغل"));
        assertTrue("وصل بس الصوت ماشتغلش", hasText(root, "المنبه وصل بس الصوت ماشتغلش"));
        assertTrue("الإشعارات مقفولة", hasText(root, "الإشعارات وقتها: مقفولة"));
        assertTrue("الإشعارات مسموحة", hasText(root, "الإشعارات وقتها: مسموحة"));
        save(root, "1-rows.png");
    }
}
