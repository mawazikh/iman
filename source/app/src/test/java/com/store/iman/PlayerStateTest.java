package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** شريط المشغل: كل زر بفعلته الصح، والاسم بيتحدّث لوحده مع تغيّر الحالة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class PlayerStateTest {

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

    private static boolean hasText(View root, String want) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null && t.toString().equals(want)) return true;
            }
        }
        return false;
    }

    private static QuranPlayerActivity open() {
        Context c = RuntimeEnvironment.getApplication();
        QuranPlayerActivity a = Robolectric.buildActivity(QuranPlayerActivity.class,
                new Intent(c, QuranPlayerActivity.class)).setup().get();
        idle(400);
        return a;
    }

    @Test
    public void buttonsCarryTheRightSign() {
        QuranPlayerActivity a = open();
        View root = a.getWindow().getDecorView();

        View back = byDesc(root, "تأخير ١٠ ثواني");
        View fwd = byDesc(root, "تقديم ١٠ ثواني");
        assertNotNull("زر التأخير", back);
        assertNotNull("زر التقديم", fwd);

        back.performClick();
        idle(50);
        Intent i1 = Shadows.shadowOf((android.app.Application) RuntimeEnvironment.getApplication())
                .getNextStartedService();
        assertNotNull("التأخير بيبعت أمر للمشغّل", i1);
        assertEquals(QuranPlaybackService.ACTION_SEEK, i1.getAction());
        assertEquals("التأخير = سالب", -10000, i1.getIntExtra(QuranPlaybackService.EXTRA_SEEK_MS, 0));

        fwd.performClick();
        idle(50);
        Intent i2 = Shadows.shadowOf((android.app.Application) RuntimeEnvironment.getApplication())
                .getNextStartedService();
        assertNotNull("التقديم بيبعت أمر للمشغّل", i2);
        assertEquals(QuranPlaybackService.ACTION_SEEK, i2.getAction());
        assertEquals("التقديم = موجب", 10000, i2.getIntExtra(QuranPlaybackService.EXTRA_SEEK_MS, 0));
    }

    @Test
    public void titleFollowsTheServiceWithoutTouchingAButton() {
        QuranPlayerActivity a = open();
        View root = a.getWindow().getDecorView();

        QuranPlaybackService.active = true;
        QuranPlaybackService.playing = false;
        QuranPlaybackService.surahName = "الفاتحة";
        QuranPlaybackService.reciterName = "قارئ";
        QuranPlaybackService.durationMs = 60000;
        QuranPlaybackService.positionMs = 1000;

        // ولا دوسة زر: الـtick الدوري هو اللي بيحدّث الشاشة
        idle(700);
        assertTrue("اسم السورة الأولى", hasText(root, "الفاتحة"));

        // تغيير السورة جوه الخدمة لازم يظهر لوحده
        QuranPlaybackService.surahName = "البقرة";
        idle(700);
        assertTrue("الاسم اتحدّث للسورة الجديدة", hasText(root, "البقرة"));
        assertTrue("الاسم القديم مشي", !hasText(root, "الفاتحة"));

        QuranPlaybackService.active = false;
        QuranPlaybackService.surahName = "";
        idle(700);
    }

    /** الباج اللي كان مستخبي: الـtick معرّف ومش متجدول. لازم يتجدول في onResume ويتشال في onPause. */
    @Test
    public void tickIsScheduledOnResumeAndStopsOnPause() {
        Context c = RuntimeEnvironment.getApplication();
        ActivityController<QuranPlayerActivity> ctl =
                Robolectric.buildActivity(QuranPlayerActivity.class,
                        new Intent(c, QuranPlayerActivity.class));
        ctl.setup();
        QuranPlayerActivity a = ctl.get();
        idle(400);
        View root = a.getWindow().getDecorView();

        QuranPlaybackService.active = true;
        QuranPlaybackService.playing = false;
        QuranPlaybackService.durationMs = 60000;
        QuranPlaybackService.positionMs = 1000;
        QuranPlaybackService.surahName = "الفاتحة";
        QuranPlaybackService.reciterName = "قارئ";

        idle(700);
        assertTrue("الشاشة بتتحدّث وهي ظاهرة", hasText(root, "الفاتحة"));

        ctl.pause();
        QuranPlaybackService.surahName = "البقرة";
        idle(1500);
        assertFalse("وهي متوقفة مفيش تحديث", hasText(root, "البقرة"));

        ctl.resume();
        idle(700);
        assertTrue("رجع يحدّث مع الرجوع", hasText(root, "البقرة"));

        QuranPlaybackService.active = false;
        QuranPlaybackService.surahName = "";
        idle(700);
    }

    /** أزمنة التشغيل بتتسجّل وبتطلع كنص فيه أرقام حقيقية بالمللي ثانية. */
    @Test
    public void playTimingRecordsRealDurations() {
        Context c = RuntimeEnvironment.getApplication();
        PlayTiming.tap();
        idle(25);
        PlayTiming.begin();
        idle(120);
        PlayTiming.mark(PlayTiming.OPEN);
        idle(30);
        PlayTiming.mark(PlayTiming.OPENED);
        idle(200);
        PlayTiming.mark(PlayTiming.PREPARED);
        idle(40);
        PlayTiming.mark(PlayTiming.PLAYING);
        PlayTiming.save(c);

        String s = PlayTiming.summary(c);
        assertNotNull("فيه ملخص", s);
        assertTrue("فيه رقم بالمللي: " + s, s.contains("ms"));
        assertTrue("فيه الإجمالي: " + s, s.contains("الإجمالي"));
        assertTrue("فيه الوقت بين الدوسة والأمر: " + s, s.contains("دوسة → أمر"));
    }

    /** مفتاح التشغيل المتواصل: بيتقلب ويتحفظ. */
    @Test
    public void continuousToggleRemovedFromScreenButPrefStillWorks() {
        // المفتاح اتشال من شاشة المشغّل بطلب المالك (commit 9c23510)، والسلوك
        // نفسه لسه موجود في التفضيلات والسيرفس — فالفحص بقى يتأكد من الاتنين.
        QuranPlayerActivity a = open();
        View root = a.getWindow().getDecorView();
        Prefs prefs = new Prefs(RuntimeEnvironment.getApplication());
        prefs.setQuranContinuous(false);

        assertNull("مفيش مفتاح تشغيل متواصل مقفول على الشاشة",
                byDesc(root, "افتح التشغيل المتواصل"));
        assertNull("مفيش مفتاح تشغيل متواصل مفتوح على الشاشة",
                byDesc(root, "اقفل التشغيل المتواصل"));

        // التفضيل نفسه لسه بيحفظ وبيتقرأ
        prefs.setQuranContinuous(true);
        assertTrue("محفوظ", new Prefs(RuntimeEnvironment.getApplication()).isQuranContinuous());
        prefs.setQuranContinuous(false);
        assertFalse("مقفول ومحفوظ", new Prefs(RuntimeEnvironment.getApplication()).isQuranContinuous());
    }
}
