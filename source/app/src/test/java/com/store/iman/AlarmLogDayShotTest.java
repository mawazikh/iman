package com.store.iman;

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
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * «سجل المنبهات» بعد يوم منبهات حقيقي: بنسجّل بنفس دوال التطبيق
 * (AlarmLog.record + AlarmLog.event اللي الـreceiver بيكتبها) وبأوقات
 * الصلوات اللي التطبيق نفسه بيحسبها للجيزة النهاردة، وبناخد لقطة للشاشة كاملة.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AlarmLogDayShotTest {

    private static final String DIR = "/downloads/screens/";
    private static final int W = 1080, H = 1920;

    private static void idle(long ms) {
        ShadowLooper sl = org.robolectric.Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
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

    private static List<String> texts(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        List<String> out = new ArrayList<>();
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null && t.toString().trim().length() > 0) out.add(t.toString());
            }
        }
        return out;
    }

    @Test
    public void aFullDayOfAlarmsIsShown() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        c.getSharedPreferences("islami_alarm_log", Context.MODE_PRIVATE).edit().clear().commit();

        Prefs p = new Prefs(c);
        p.setGeo("EG", "الجيزة", 30.0131, 31.2089);
        p.setPrayerMethod("egypt");
        int iqamaMin = p.getIqamaMinutesShared();

        PrayerTimes t = PrayerTimes.compute(Calendar.getInstance(), p.getLat(), p.getLon(),
                PrayerTimes.method(p.getPrayerMethod()), false);
        // «دلوقتي» بتتثبت على آخر اليوم مش على الساعة الحقيقية: التست ده كان
        // بيفشل لو اتشغّل قبل الفجر (مفيش صلاة حصلت بعد، فالسجل فاضي) — مش عطل
        // في التطبيق. تثبيت الوقت بيخلي التست مستقل عن ساعة الجهاز.
        long now = t.timeMillis[PrayerTimes.ASR] + 3L * 60L * 60L * 1000L;

        // أذان + إقامة لكل صلاة، بأوقات التطبيق نفسها، لحد دلوقتي بس (زي جهاز حقيقي).
        recordPair(c, t.timeMillis[PrayerTimes.FAJR], iqamaMin, PrayerTimes.FAJR, true, true, now);
        recordSunrise(c, t.timeMillis[PrayerTimes.SUNRISE], now);
        recordPair(c, t.timeMillis[PrayerTimes.DHUHR], iqamaMin, PrayerTimes.DHUHR, true, true, now);
        recordPair(c, t.timeMillis[PrayerTimes.ASR], iqamaMin, PrayerTimes.ASR, true, false, now);

        AlarmLogActivity a = Robolectric.buildActivity(AlarmLogActivity.class).setup().get();
        idle(500);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        idle(400);

        assertTrue("السجل مش فاضي", !hasText(root, "لسه مفيش تنبيهات"));
        assertTrue("فيه أذان الفجر", hasText(root, "أذان الفجر"));
        assertTrue("فيه إقامة الفجر", hasText(root, "إقامة الفجر"));
        assertTrue("فيه الشروق", hasText(root, "الشروق"));
        assertTrue("فيه أذان الظهر", hasText(root, "أذان الظهر"));
        assertTrue("فيه إقامة الظهر", hasText(root, "إقامة الظهر"));

        System.out.println("=== LOG TEXTS ===");
        for (String s : texts(root)) System.out.println("  " + s);
        System.out.println("=== IQAMA MIN = " + iqamaMin);

        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + "alarm-log.png");
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        a.finish();
    }

    /** أذان الصلاة وإقامتها، بنفس المسار اللي الـreceiver بيكتب بيه السطور. */
    private void recordPair(Context c, long prayerAt, int iqamaMin, int prayer,
                            boolean adhanPlayed, boolean iqamaPlayed, long now) {
        if (prayerAt <= now) {
            AlarmLog.record(c, Notifications.KIND_ADHAN, prayer, prayerAt, true);
            if (adhanPlayed) {
                AlarmLog.event(c, AlarmLog.alertId(Notifications.KIND_ADHAN, prayer, prayerAt),
                        AlarmLog.ST_RECEIVED, "المنبه وصل للتطبيق");
                AlarmLog.event(c, AlarmLog.alertId(Notifications.KIND_ADHAN, prayer, prayerAt),
                        AlarmLog.ST_PLAYING, "الصوت بدأ");
            } else {
                AlarmLog.event(c, AlarmLog.alertId(Notifications.KIND_ADHAN, prayer, prayerAt),
                        AlarmLog.ST_RECEIVED, "المنبه وصل للتطبيق");
            }
        }
        long iqamaAt = prayerAt + iqamaMin * 60_000L;
        if (iqamaAt <= now) {
            AlarmLog.record(c, Notifications.KIND_IQAMA, prayer, iqamaAt, true);
            AlarmLog.event(c, AlarmLog.alertId(Notifications.KIND_IQAMA, prayer, iqamaAt),
                    AlarmLog.ST_RECEIVED, "المنبه وصل للتطبيق");
            if (iqamaPlayed) {
                AlarmLog.event(c, AlarmLog.alertId(Notifications.KIND_IQAMA, prayer, iqamaAt),
                        AlarmLog.ST_PLAYING, "الصوت بدأ");
            }
        }
    }

    private void recordSunrise(Context c, long at, long now) {
        if (at > now) return;
        AlarmLog.record(c, Notifications.KIND_SUNRISE, PrayerTimes.SUNRISE, at, false);
    }
}
