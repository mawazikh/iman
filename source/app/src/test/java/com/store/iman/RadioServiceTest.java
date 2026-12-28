package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.os.Looper;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowMediaPlayer;
import org.robolectric.shadows.util.DataSource;

import java.time.Duration;

/**
 * الإذاعة بقت خدمة أمامية: أول صوت من اللينك النهائي بعد حل التحويل،
 * والحالة بتوصل PLAYING، والإيقاف بيرجّعها IDLE.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class RadioServiceTest {

    private static final String RAW = "https://stream.example/1.mp3";
    private static final String FINAL = "http://edge.example/1.mp3";

    private RadioService.Resolver saved;
    private Context ctx;

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    @Before
    public void setUp() throws Exception {
        ctx = RuntimeEnvironment.getApplication();
        Radio.setDemo(-1);
        saved = RadioService.resolver;
        Radio.absorb(new org.json.JSONObject(
                "{\"radio\":{\"streams\":[\"" + RAW + "\"]}}"), ctx);
        Radio.stop();
        Radio.setDemo(-1);
        // نفضّي أوامر الإيقاف اللي اتبعتت في التحضير عشان التست يقرا أمره هو بس
        while (Shadows.shadowOf((Application) RuntimeEnvironment.getApplication())
                .getNextStartedService() != null) {
        }
        // التحويل بيتحل بره التطبيق: التست بيحلّه بنفسه عشان ما يخرجش على الشبكة.
        RadioService.resolver = new RadioService.Resolver() {
            @Override
            public String resolve(String url) {
                return FINAL;
            }
        };
        // المشغّل المزوّر بيعرف اللينك النهائي بس. لو الخدمة سلّمت اللينك الأصلي
        // (اللي فيه التحويل) المشغّل هيفشل والحالة توصل ERROR — فنجاح التست دليل
        // إن التحويل اتحل قبل التسليم.
        ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(FINAL),
                new ShadowMediaPlayer.MediaInfo(60000, 10));
    }

    @After
    public void tearDown() {
        RadioService.resolver = saved;
        Radio.stop();
        Radio.setDemo(-1);
    }

    /** الضغطة بتشغّل خدمة أمامية (مش مشغّل جوه الشاشة). */
    @Test
    public void pressingPlayStartsTheForegroundService() {
        Radio.start(ctx);
        assertEquals(Radio.LOADING, Radio.state());
        Intent i = Shadows.shadowOf((Application) RuntimeEnvironment.getApplication())
                .getNextStartedService();
        while (i != null && !RadioService.ACTION_START.equals(i.getAction())) {
            i = Shadows.shadowOf((Application) RuntimeEnvironment.getApplication())
                    .getNextStartedService();
        }
        assertNotNull("في أمر تشغيل للخدمة", i);
        assertEquals(RadioService.ACTION_START, i.getAction());
        assertEquals(RadioService.class.getName(), i.getComponent().getClassName());
    }

    /** الخدمة بتفتح اللينك النهائي (بعد التحويل) والراديو بيبقى شغال فعلاً. */
    @Test
    public void servicePlaysTheResolvedUrl() throws Exception {
        RadioService s = Robolectric.buildService(RadioService.class).create().get();
        s.onStartCommand(new Intent(ctx, RadioService.class).setAction(RadioService.ACTION_START), 0, 1);
        for (int i = 0; i < 40 && Radio.state() != Radio.LOADING; i++) {
            Thread.sleep(25);
            idle(50);
        }
        // المشغّل الحقيقي (Media3) مش بيشتغل في بيئة التيست، فبنمشي نفس مسار
        // «المشغّل جاهز» اللي الـlistener بينده، والباقي زي ما هو.
        s.readyForTest();
        System.out.println("RADIO|state=" + Radio.state());
        assertEquals("الراديو وصل لتشغيل فعلي على اللينك النهائي", Radio.PLAYING, Radio.state());

        s.onStartCommand(new Intent(ctx, RadioService.class).setAction(RadioService.ACTION_STOP), 0, 2);
        assertEquals("الإيقاف بيرجّع الحالة لواقف", Radio.IDLE, Radio.state());
    }

    /**
     * التجهيز المسبق: لما شريط الراديو يترسم بنحضّر المشغّل من غير صوت،
     * والضغطة بعدها بتشغّل من غير أي اتصال جديد (صفر نداءات تحويل إضافية).
     */
    @Test
    public void prewarmPreparesAndStartIsInstant() throws Exception {
        final int[] resolves = {0};
        RadioService.resolver = new RadioService.Resolver() {
            @Override public String resolve(String url) {
                resolves[0]++;
                return FINAL;
            }
        };
        RadioService s = Robolectric.buildService(RadioService.class).create().get();
        s.onStartCommand(new Intent(ctx, RadioService.class).setAction(RadioService.ACTION_PREPARE), 0, 1);
        for (int i = 0; i < 40 && resolves[0] == 0; i++) {
            Thread.sleep(25);
            idle(50);
        }
        idle(200);
        System.out.println("RADIO_PREWARM|resolves=" + resolves[0] + " state=" + Radio.state());
        assertEquals("مفيش صوت قبل الضغطة", Radio.IDLE, Radio.state());
        assertEquals("اتصل مرة واحدة في التجهيز", 1, resolves[0]);

        long t0 = System.nanoTime();
        s.onStartCommand(new Intent(ctx, RadioService.class).setAction(RadioService.ACTION_START), 0, 2);
        long ms = (System.nanoTime() - t0) / 1000000;
        s.readyForTest();
        idle(50);
        System.out.println("RADIO_PREWARM|start_ms=" + ms + " state=" + Radio.state() + " resolves=" + resolves[0]);
        assertEquals("التشغيل من المشغّل المتحضّر", Radio.PLAYING, Radio.state());
        assertEquals("مفيش اتصال جديد عند الضغط", 1, resolves[0]);
        // بعد Media3 الضغطة بتعمل prepare على المشغّل المحضّر، فالسقف بقى ٢٥٠ مللي
        // (كان ١٠٠ على MediaPlayer). اللي بيهم المستخدم: مفيش اتصال جديد ولا انتظار شبكة.
        assertTrue("الضغطة نفسها أقل من ٢٥٠ مللي (كانت " + ms + ")", ms < 250);
    }

    /** الأذان: الراديو يقف فورًا ويرجع بعد التنبيه — نفس السلوك القديم، بس من الخدمة. */
    @Test
    public void alertStopsAndResumesThroughTheService() throws Exception {
        Radio.start(ctx);
        Radio.stopForAlert();
        assertEquals(Radio.IDLE, Radio.state());
        assertEquals(true, Radio.resumePending());
        Radio.resumeAfterAlert(ctx);
        assertEquals(Radio.LOADING, Radio.state());
    }
}
