package com.store.iman;

import android.content.Context;
import android.content.Intent;
import android.os.Looper;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.time.Duration;

/**
 * بوابة الشاشات الخفيفة: المشغل، صفحة أذكار (كروت السور + الفضل)، شاشة إقامة،
 * وسجل المنبهات. كل لقطة بتتقارن بمرجع معتمد.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class GateScreensTest {

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static void loadQuran() throws Exception {
        QuranData.preload(RuntimeEnvironment.getApplication(), new QuranData.Ready() {
            @Override
            public void onReady(boolean ok) {
            }
        });
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            idle(50);
            Thread.sleep(50);
        }
    }

    @Test
    public void playerControls() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        loadQuran();
        Intent i = new Intent(c, QuranPlayerActivity.class)
                .putExtra(QuranPlayerActivity.EXTRA_SURAH, 36);
        QuranPlayerActivity a = Robolectric.buildActivity(QuranPlayerActivity.class, i).setup().get();
        idle(600);
        Visual.check(a.getWindow().getDecorView(), "player-controls");
    }

    @Test
    public void adhkarMorning() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Hisn.load(c);
        for (int i = 0; i < 100 && !Hisn.isLoaded(); i++) idle(50);
        Intent i = new Intent(c, AdhkarSectionActivity.class)
                .putExtra(AdhkarSectionActivity.EXTRA_SECTION, AdhkarSections.TAB_MORNING);
        AdhkarSectionActivity a = Robolectric.buildActivity(AdhkarSectionActivity.class, i).setup().get();
        idle(400);
        View root = a.getWindow().getDecorView();
        // ننزل لكروت المعوذات اللي فيها الفضل
        Visual.check(root, "adhkar-morning-top");
        android.widget.ScrollView sv = null;
        java.util.List<View> all = new java.util.ArrayList<>();
        collect(root, all);
        for (View v : all) if (v instanceof android.widget.ScrollView) { sv = (android.widget.ScrollView) v; break; }
        if (sv != null) {
            sv.scrollTo(0, 1500);
            idle(150);
            Visual.check(root, "adhkar-morning-surahs");
        }
    }

    private static void collect(View v, java.util.List<View> out) {
        out.add(v);
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    @Test
    public void iqamaAlert() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Intent i = AdhanAlertActivity.intent(c, Notifications.KIND_IQAMA, PrayerTimes.ASR, 1700000000000L);
        AdhanAlertActivity a = Robolectric.buildActivity(AdhanAlertActivity.class, i).setup().get();
        idle(400);
        Visual.check(a.getWindow().getDecorView(), "iqama-alert");
    }

    @Test
    public void alarmLog() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        c.getSharedPreferences("islami_alarm_log", Context.MODE_PRIVATE).edit().clear().commit();
        // أوقات ثابتة عشان اللقطة تبقى ثابتة بين التشغيلات
        long now = 1766000000000L;
        long iqamaAt = now - 3600_000L;
        AlarmLog.record(c, Notifications.KIND_IQAMA, PrayerTimes.ASR, iqamaAt, true);
        AlarmLog.event(c, AlarmLog.alertId(Notifications.KIND_IQAMA, PrayerTimes.ASR, iqamaAt),
                AlarmLog.ST_RECEIVED, "المنبه وصل للتطبيق");
        AlarmLog.event(c, AlarmLog.alertId(Notifications.KIND_IQAMA, PrayerTimes.ASR, iqamaAt),
                AlarmLog.ST_PLAYING, "الصوت بدأ");
        long dhuhrAt = now - 7200_000L;
        AlarmLog.record(c, Notifications.KIND_ADHAN, PrayerTimes.DHUHR, dhuhrAt, false);
        AlarmLog.event(c, AlarmLog.alertId(Notifications.KIND_ADHAN, PrayerTimes.DHUHR, dhuhrAt),
                AlarmLog.ST_RECEIVED, "المنبه وصل للتطبيق");
        AlarmLogActivity a = Robolectric.buildActivity(AlarmLogActivity.class).setup().get();
        idle(300);
        Visual.check(a.getWindow().getDecorView(), "alarm-log");
    }
}
