package com.store.iman;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Looper;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.InputStream;
import java.time.Duration;

/** قياس تكلفة تجهيز صفحة المصحف: فك الصورة، قياس حدود الحبر، وتلوين الورق. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PagePerfTest {

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static Bitmap decode(Context c, int p) throws Exception {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inPreferredConfig = Bitmap.Config.RGB_565;
        try (InputStream in = c.getAssets().open(MushafPages.assetPath(p))) {
            return BitmapFactory.decodeStream(in, null, o);
        }
    }

    private static Object call(Object target, String name, Class<?>[] types, Object... args)
            throws Exception {
        java.lang.reflect.Method m = MushafActivity.class.getDeclaredMethod(name, types);
        m.setAccessible(true);
        return m.invoke(target, args);
    }

    @Test
    public void measurePagePreparationCost() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        QuranData.preload(c, new QuranData.Ready() {
            @Override
            public void onReady(boolean ok) {
            }
        });
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            idle(50);
            Thread.sleep(50);
        }
        Bitmap b = decode(c, 221);
        System.out.println("PERF size=" + b.getWidth() + "x" + b.getHeight()
                + " config=" + b.getConfig());

        Intent i = new Intent(c, MushafActivity.class).putExtra(MushafActivity.EXTRA_PAGE, 221);
        long t2 = System.nanoTime();
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle(800);
        long t3 = System.nanoTime();
        System.out.println("PERF activity create+first page = " + (t3 - t2) / 1000000 + " ms");

        // التكلفة القديمة = اللي كان بيتعمل على الـmain thread مع كل تقليبة:
        // measureInkBox (إطار + حبر + شريط) + tintFor (نسخة كاملة وتلوين ٤٫٧ مليون بكسل).
        long t0 = System.nanoTime();
        Object prep = call(a, "computePrep", new Class<?>[]{int.class, Bitmap.class}, 221, b);
        long t1 = System.nanoTime();
        System.out.println("PERF old_main_cost(computePrep) = " + (t1 - t0) / 1000000 + " ms");

        // التكلفة الجديدة على الـmain thread: تطبيق النتيجة + القص بس (مفيش بكسلات).
        long t4 = System.nanoTime();
        call(a, "applyPrep", new Class<?>[]{prep.getClass()}, prep);
        long t5 = System.nanoTime();
        System.out.println("PERF new_main_cost(applyPrep) = " + (t5 - t4) / 1000000 + " ms");

        long t6 = System.nanoTime();
        call(a, "applyPageCrop", new Class<?>[]{});
        long t7 = System.nanoTime();
        System.out.println("PERF applyPageCrop = " + (t7 - t6) / 1000000 + " ms");

        // التكلفة على الـmain thread بعد الإصلاح = applyPrep + crop
        long after = (t5 - t4) + (t7 - t6);
        System.out.println("PERF BEFORE_MAIN=" + (t1 - t0) / 1000000
                + "ms AFTER_MAIN=" + after / 1000000 + "ms");
        org.junit.Assert.assertTrue("القص الجديد على الـmain thread لازم يبقى أرخص من التجهيز",
                after < (t1 - t0));
    }
}
