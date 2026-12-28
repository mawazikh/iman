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
 * بوابة المصحف: القص والخلفية والتظليل.
 * - صفحة ٢٢١ وصفحة ٢٢٢: الإطار كامل على الجهتين والخلفية كريمي.
 * - صفحة ٢٢١ بتظليل آية معروفة: المستطيل على الآية.
 * كل لقطة بتتقارن بمرجع معتمد في res/visual.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class GateMushafTest {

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

    private static Object field(Object o, String name) throws Exception {
        java.lang.reflect.Field f = MushafActivity.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(o);
    }

    /** يفتح صفحة ويستنى لحد ما تجهيزها يتطبق فعلًا (التجهيز بقى على ثريد تاني). */
    private static MushafActivity open(int page) throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        loadQuran();
        Intent i = new Intent(c, MushafActivity.class).putExtra(MushafActivity.EXTRA_PAGE, page);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle(800);
        View img = (View) field(a, "img");
        java.lang.reflect.Method getPage = img.getClass().getDeclaredMethod("getPage");
        getPage.setAccessible(true);
        for (int n = 0; n < 60; n++) {
            idle(100);
            Object bp = field(a, "inkBoundsPage");
            Object pg = getPage.invoke(img);
            if (bp instanceof Integer && ((Integer) bp) == page && pg != null) break;
        }
        img.animate().cancel();
        img.setTranslationX(0f);
        idle(250);
        return a;
    }

    /** يستنى لحد ما الصفحة تثبت على مقياس واحد (التجهيز على ثريد تاني) قبل اللقطة. */
    private static void settle(View root) throws Exception {
        byte[] prev = null;
        for (int i = 0; i < 15; i++) {
            android.graphics.Bitmap b = Visual.draw(root);
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, bo);
            byte[] cur = bo.toByteArray();
            if (prev != null && java.util.Arrays.equals(prev, cur)) return;
            prev = cur;
            idle(200);
        }
    }

    @Test
    public void page221Crop() throws Exception {
        MushafActivity a = open(221);
        settle(a.getWindow().getDecorView());
        Visual.check(a.getWindow().getDecorView(), "mushaf-221");
        a.finish();
    }

    @Test
    public void page222Crop() throws Exception {
        MushafActivity a = open(222);
        settle(a.getWindow().getDecorView());
        Visual.check(a.getWindow().getDecorView(), "mushaf-222");
        a.finish();
    }

    @Test
    public void page221Highlight() throws Exception {
        MushafActivity a = open(221);
        QuranPlaybackService.active = true;
        QuranPlaybackService.playing = true;
        QuranPlaybackService.surahNo = 10;
        QuranPlaybackService.ayahNo = 107;
        java.lang.reflect.Method upd = MushafActivity.class.getDeclaredMethod("updateHighlight");
        upd.setAccessible(true);
        upd.invoke(a);
        idle(400);
        settle(a.getWindow().getDecorView());
        Visual.check(a.getWindow().getDecorView(), "mushaf-221-highlight");
        a.finish();
        QuranPlaybackService.active = false;
        QuranPlaybackService.playing = false;
    }
}
