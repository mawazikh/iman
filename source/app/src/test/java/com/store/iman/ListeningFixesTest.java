package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.SeekBar;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * مشاكل الاستماع اللي المالك قالها:
 * ١) الدوسة المطوّلة على تقديم/تأخير ١٠ ثواني بتنقّل مستمر.
 * ٢) شريط التقدم بيتسحب (seek).
 * ٣) تغيير القارئ بيشتغل في نفس الشاشة، من غير شاشة تانية.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class ListeningFixesTest {

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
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

    private static View byDesc(View root, String desc) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            CharSequence d = v.getContentDescription();
            if (d != null && d.toString().equals(desc)) return v;
        }
        return null;
    }

    private static <T> T first(View root, Class<T> type) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) if (type.isInstance(v)) return type.cast(v);
        return null;
    }

    private static QuranPlayerActivity openPlayer() {
        Context c = RuntimeEnvironment.getApplication();
        QuranPlayerActivity a = Robolectric.buildActivity(QuranPlayerActivity.class,
                new Intent(c, QuranPlayerActivity.class)).setup().get();
        idle(400);
        return a;
    }

    private static Application app() {
        return (Application) RuntimeEnvironment.getApplication();
    }

    /** يفرّغ أوامر الخدمة اللي اتبعتت ويرجّع الأفعال بس. */
    private static List<Intent> drain() {
        List<Intent> out = new ArrayList<>();
        Intent i;
        while ((i = Shadows.shadowOf(app()).getNextStartedService()) != null) out.add(i);
        return out;
    }

    @Test
    public void longPressOnForwardRepeatsTheSeek() {
        QuranPlayerActivity a = openPlayer();
        View root = a.getWindow().getDecorView();
        View fwd = byDesc(root, "تقديم ١٠ ثواني");
        assertNotNull("زر التقديم", fwd);
        drain();

        assertTrue("الدوسة المطوّلة اتقبلت", fwd.performLongClick());
        idle(700);
        int first = 0;
        for (Intent i : drain()) {
            if (QuranPlaybackService.ACTION_SEEK.equals(i.getAction())
                    && i.getIntExtra(QuranPlaybackService.EXTRA_SEEK_MS, 0) == 10000) first++;
        }
        System.out.println("HOLD|seeks=" + first);
        assertTrue("الدوسة المطوّلة كرّرت التقديم (" + first + " مرة)", first >= 2);

        // الإصبع اتشال: التكرار يقف
        long t = SystemClock.uptimeMillis();
        fwd.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_UP, 10, 10, 0));
        idle(700);
        assertEquals("بعد ما الإصبع يتشال مفيش تنقّل زيادة", 0, drain().size());
    }

    @Test
    public void longPressOnBackRepeatsTheSeekBackwards() {
        QuranPlayerActivity a = openPlayer();
        View back = byDesc(a.getWindow().getDecorView(), "تأخير ١٠ ثواني");
        assertNotNull("زر التأخير", back);
        drain();
        back.performLongClick();
        idle(700);
        int n = 0;
        for (Intent i : drain()) {
            if (QuranPlaybackService.ACTION_SEEK.equals(i.getAction())
                    && i.getIntExtra(QuranPlaybackService.EXTRA_SEEK_MS, 0) == -10000) n++;
        }
        assertTrue("الدوسة المطوّلة رجّعت أكتر من مرة (" + n + ")", n >= 2);
        long t = SystemClock.uptimeMillis();
        back.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_UP, 10, 10, 0));
    }

    /** شريط التقدم بيتسحب: السحب بيبعت seek للنقطة اللي الإصبع عليها. */
    @Test
    public void draggingTheBarSeeks() {
        QuranPlayerActivity a = openPlayer();
        View root = a.getWindow().getDecorView();
        SeekBar bar = first(root, SeekBar.class);
        assertNotNull("شريط التقدم موجود", bar);
        QuranPlaybackService.active = true;
        QuranPlaybackService.playing = true;
        QuranPlaybackService.durationMs = 100000;
        QuranPlaybackService.positionMs = 0;
        idle(300);
        bar.layout(0, 0, 300, 40);
        drain();

        long t = SystemClock.uptimeMillis();
        bar.onTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, 150, 20, 0));
        bar.onTouchEvent(MotionEvent.obtain(t, t + 40, MotionEvent.ACTION_UP, 150, 20, 0));
        idle(100);
        int ms = -1;
        for (Intent i : drain()) {
            if (QuranPlaybackService.ACTION_SEEK_TO.equals(i.getAction())) {
                ms = i.getIntExtra(QuranPlaybackService.EXTRA_SEEK_MS, -1);
            }
        }
        System.out.println("DRAG|progress=" + bar.getProgress() + "|seekMs=" + ms);
        assertTrue("السحب بعت seek للنص تقريبًا (" + ms + " من ١٠٠٠٠٠)", ms > 25000 && ms < 75000);
        QuranPlaybackService.active = false;
        QuranPlaybackService.playing = false;
        QuranPlaybackService.durationMs = 0;
    }

    /** اسم القارئ في شاشة الاستماع بيفتح اختيار القارئ. */
    @Test
    public void reciterNameOpensThePicker() {
        QuranPlayerActivity a = openPlayer();
        View name = byDesc(a.getWindow().getDecorView(), "تغيير القارئ");
        assertNotNull("اسم القارئ زرار", name);
        name.performClick();
        idle(100);
        Intent i = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull("فتح شاشة اختيار القارئ", i);
        assertEquals(RecitersActivity.class.getName(), i.getComponent().getClassName());
    }

    /** اختيار قارئ جديد وإحنا شغالين: أمر تبديل للمشغّل في نفس الشاشة. */
    @Test
    public void choosingAReciterSwitchesTheRunningPlaybackInPlace() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        QuranData.preload(ctx, new QuranData.Ready() {
            @Override
            public void onReady(boolean ok) {
            }
        });
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            idle(50);
            Thread.sleep(25);
        }
        List<QuranData.Reciter> all = QuranData.get().fullAyahReciters();
        assertTrue("في قراء", all.size() >= 2);
        QuranData.Reciter pick = all.get(1);
        Prefs prefs = new Prefs(ctx);
        prefs.setQuranReciter(all.get(0).id);
        QuranPlaybackService.active = true;
        drain();

        RecitersActivity a = Robolectric.buildActivity(RecitersActivity.class).setup().get();
        idle(400);
        List<View> views = new ArrayList<>();
        collect(a.getWindow().getDecorView(), views);
        View name = null;
        for (View v : views) {
            if (v instanceof TextView && pick.name.contentEquals(((TextView) v).getText())) {
                name = v;
                break;
            }
        }
        assertNotNull("صف القارئ " + pick.name + " ظاهر", name);
        View row = name;
        while (row != null && !row.isClickable()) {
            row = (row.getParent() instanceof View) ? (View) row.getParent() : null;
        }
        assertNotNull("الصف نفسه بيتدوس", row);
        row.performClick();
        idle(100);

        String action = null;
        String rid = null;
        for (Intent i : drain()) {
            if (QuranPlaybackService.ACTION_SET_RECITER.equals(i.getAction())) {
                action = i.getAction();
                rid = i.getStringExtra("reciter");
            }
        }
        System.out.println("RECITER|pick=" + pick.id + "|sent=" + rid);
        assertEquals("تبديل القارئ اتبعت للمشغّل", QuranPlaybackService.ACTION_SET_RECITER, action);
        assertEquals("القارئ الجديد هو اللي اتبعت", pick.id, rid);
        assertEquals("الاختيار اتحفظ", pick.id, prefs.getQuranReciter());
        QuranPlaybackService.active = false;
    }
}
