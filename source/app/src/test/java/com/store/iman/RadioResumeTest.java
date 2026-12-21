package com.store.iman;

import android.content.Context;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * رجوع الراديو بعد التنبيه: الحالات اللي اتفق عليها كلها.
 * البث مباشر، فالرجوع معناه اتصال جديد — الحالة بتوصل LOADING على طول،
 * ومفيش استكمال من مكان التوقف.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class RadioResumeTest {

    private Context ctx;

    @Before
    public void setUp() throws Exception {
        ctx = RuntimeEnvironment.getApplication();
        Radio.setDemo(-1);
        // نفس المسار الحقيقي: قراءة مفتاح radio.streams من ملف التحديث
        Radio.absorb(new org.json.JSONObject(
                "{\"radio\":{\"streams\":[\"https://stream.example/1.mp3\"]}}"), ctx);
        Radio.stop();                 // نبدأ من واقف
        Radio.setDemo(-1);
        // ميديا بلاير مزوّف بيتقبل اللينك، عشان نقدر نقيس إنه فتحه فعلًا
        try {
            org.robolectric.shadows.ShadowMediaPlayer.addMediaInfo(
                    org.robolectric.shadows.util.DataSource.toDataSource("https://stream.example/1.mp3"),
                    new org.robolectric.shadows.ShadowMediaPlayer.MediaInfo(60000, 10));
        } catch (Throwable ignored) {
        }
    }

    /** المفتاح اللي في version.json بيتقرا فعلًا، واللينك اللي جوّاه هو اللي بيتفتح. */
    @Test
    public void streamsComeFromUpdateFile() {
        java.util.List<String> s = Radio.streams(ctx);
        assertEquals(1, s.size());
        assertEquals("https://stream.example/1.mp3", s.get(0));
    }

    /** من غير مفتاح في version.json: اللينك الافتراضي المبني في التطبيق، مفيش «تعذّر التشغيل». */
    @Test
    public void noConfig_fallsBackToBuiltInStream() {
        ctx.getSharedPreferences("radio", Context.MODE_PRIVATE).edit().clear().commit();
        java.util.List<String> s = Radio.streams(ctx);
        assertEquals(1, s.size());
        assertEquals(Radio.DEFAULT_STREAM, s.get(0));
        try {
            org.robolectric.shadows.ShadowMediaPlayer.addMediaInfo(
                    org.robolectric.shadows.util.DataSource.toDataSource(Radio.DEFAULT_STREAM),
                    new org.robolectric.shadows.ShadowMediaPlayer.MediaInfo(60000, 10));
        } catch (Throwable ignored) {
        }
        Radio.start(ctx);
        assertEquals(Radio.LOADING, Radio.state());   // بيحاول يتصل، مش خطأ
    }

    /** المفتاح في version.json يغلب الافتراضي ويستبدله. */
    @Test
    public void configOverridesBuiltInStream() throws Exception {
        Radio.absorb(new org.json.JSONObject(
                "{\"radio\":{\"streams\":[\"https://other.example/2.mp3\"]}}"), ctx);
        java.util.List<String> s = Radio.streams(ctx);
        assertEquals(1, s.size());
        assertEquals("https://other.example/2.mp3", s.get(0));
    }

    /** ١) كان شغال → التنبيه بدأ → التنبيه خلص: يرجع. */
    @Test
    public void playingThenAlertThenFinish_resumes() {
        Radio.start(ctx);
        assertEquals(Radio.LOADING, Radio.state());
        Radio.stopForAlert();
        assertEquals(Radio.IDLE, Radio.state());
        assertTrue(Radio.resumePending());
        Radio.resumeAfterAlert(ctx);
        assertEquals(Radio.LOADING, Radio.state());
    }

    /** ٢) كان واقف → التنبيه: يفضل واقف، مفيش تشغيل تلقائي. */
    @Test
    public void idleThenAlert_staysIdle() {
        assertEquals(Radio.IDLE, Radio.state());
        Radio.stopForAlert();
        assertFalse(Radio.resumePending());
        Radio.resumeAfterAlert(ctx);
        assertEquals(Radio.IDLE, Radio.state());
    }

    /** ٣) المستخدم وقف الراديو بنفسه وقت التنبيه → ميرجعش. */
    @Test
    public void userStopsDuringAlert_doesNotResume() {
        Radio.start(ctx);
        Radio.stopForAlert();
        assertTrue(Radio.resumePending());
        Radio.stop();                 // المستخدم دوس وقف
        assertFalse(Radio.resumePending());
        Radio.resumeAfterAlert(ctx);
        assertEquals(Radio.IDLE, Radio.state());
    }

    /** ٤) التنبيه فشل يشتغل خالص → الراديو يرجع على طول. */
    @Test
    public void alertFails_radioComesBackImmediately() {
        Radio.start(ctx);
        assertEquals(Radio.LOADING, Radio.state());
        // نفس مسار التنبيه الحقيقي بمحاولة تشغيل بتفشل
        boolean ok = Alerts.deliverAlert(ctx, Notifications.KIND_ADHAN, 0,
                System.currentTimeMillis(), "test-adhan",
                new Alerts.PlayAttempt() {
                    @Override
                    public boolean play(Context c, String kind, int prayer, long at, String adhanId) {
                        return false;
                    }
                });
        assertFalse(ok);
        assertEquals(Radio.LOADING, Radio.state());
    }

    /** ٥) الرجوع مرة واحدة بس — التنبيه اللي بعده مايعملش تشغيل تاني من غير سبب. */
    @Test
    public void resumeHappensOnce() {
        Radio.start(ctx);
        Radio.stopForAlert();
        Radio.resumeAfterAlert(ctx);
        assertEquals(Radio.LOADING, Radio.state());
        Radio.stop();                 // المستخدم وقف بعد الرجوع
        Radio.resumeAfterAlert(ctx);  // مفيش تنبيه جديد
        assertEquals(Radio.IDLE, Radio.state());
    }
}
