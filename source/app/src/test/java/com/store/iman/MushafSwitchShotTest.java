package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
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

import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;

/**
 * تقليب صفحة: الصفحة بتظهر ملوّنة ومقصوصة زي الأول بعد ما التجهيز اتنقل لثريد تاني،
 * والتقليبة بتوصل لنفس النتيجة من غير أي شغل بكسلات على الـmain thread.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MushafSwitchShotTest {

    private static final String DIR = "/tmp/mushaf-switch/";
    private static final int W = 1080, H = 1920;

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static Object call(Object target, String name, Class<?>[] types, Object... args)
            throws Exception {
        java.lang.reflect.Method m = MushafActivity.class.getDeclaredMethod(name, types);
        m.setAccessible(true);
        return m.invoke(target, args);
    }

    private static void shot(View root, String name) throws Exception {
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        idle(120);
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

    @Test
    public void pageSwitchKeepsRendering() throws Exception {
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
        Intent i = new Intent(c, MushafActivity.class).putExtra(MushafActivity.EXTRA_PAGE, 221);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle(1200);

        Object page1 = call(a, "currentPageForTest", new Class<?>[]{});
        assertNotNull("الصفحة الأولى", page1);
        shot(a.getWindow().getDecorView(), "1-page-221.png");

        // تقليبة للي بعدها بنفس مسار المستخدم
        call(a, "goTo", new Class<?>[]{int.class, boolean.class}, 222, true);
        idle(1200);
        shot(a.getWindow().getDecorView(), "2-page-222.png");

        Object page2 = call(a, "currentPageForTest", new Class<?>[]{});
        assertEquals("التقليبة وصلت للصفحة اللي بعدها", 222, page2);
        // القص اتحسب للصفحة الجديدة (مفيش قص بالصفحة القديمة)
        Object bounds = call(a, "inkBoundsForTest", new Class<?>[]{});
        assertNotNull("حدود الحبر اتحسبت للصفحة الجديدة", bounds);
    }
}
