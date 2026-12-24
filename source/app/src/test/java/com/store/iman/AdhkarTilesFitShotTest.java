package com.store.iman;

import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * السبعة بلاطات لازم يبانوا كلهم من غير تمرير ومفيش حاجة مستخبية تحت الشريط السفلي —
 * على مقاس صغير (٩٠٠×١٦٠٠) وعلى مقاس شاشة المالك (١٢٨٠×٢٨٠٠).
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AdhkarTilesFitShotTest {

    private static final String DIR = "/tmp/adhkar-fit/";

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.runUiThreadTasksIncludingDelayedTasks();
        sl.idle();
    }

    private static <T> T find(View v, Class<T> cls, List<T> out) {
        if (cls.isInstance(v)) out.add(cls.cast(v));
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) find(g.getChildAt(i), cls, out);
        }
        return out.isEmpty() ? null : out.get(0);
    }

    private void shot(String name) throws Exception {
        AdhkarActivity a = Robolectric.buildActivity(AdhkarActivity.class).setup().get();
        idle(300);
        View root = a.getWindow().getDecorView();
        // مقاس الشاشة الحقيقي من الكواليفايرز — من غير أي قص
        int W = root.getWidth(), H = root.getHeight();
        for (int pass = 0; pass < 4; pass++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            idle(60);
        }

        List<ScrollView> sv = new ArrayList<>();
        find(root, ScrollView.class, sv);
        ScrollView scroll = sv.get(0);
        LinearLayout body = (LinearLayout) scroll.getChildAt(0);
        // الشريط السفلي آخر ولد في الجذر
        LinearLayout content = (LinearLayout) scroll.getParent();
        View bar = content.getChildAt(content.getChildCount() - 1);
        int barTop = content.getHeight() - bar.getHeight();
        int bodyBottom = scroll.getTop() + body.getHeight();
        int lastRowBottom = scroll.getTop();
        for (int i = 0; i < body.getChildCount(); i++) {
            View c = body.getChildAt(i);
            if (c instanceof LinearLayout) lastRowBottom = Math.max(lastRowBottom, scroll.getTop() + c.getBottom());
        }
        View top0 = content.getChildAt(0);
        System.out.println("GEO|" + name + "|decor=" + root.getWidth() + "x" + root.getHeight()
                + "|content=" + content.getWidth() + "x" + content.getHeight()
                + "|contentTop=" + content.getTop()
                + "|topBar=" + top0.getWidth() + "x" + top0.getHeight()
                + "|scrollTop=" + scroll.getTop() + "|scrollH=" + scroll.getHeight()
                + "|barH=" + bar.getHeight());
        System.out.println("FIT|" + name + "|viewport=" + W + "x" + H
                + "|scroll=" + scroll.getHeight()
                + "|body=" + body.getHeight()
                + "|rows=" + body.getChildCount()
                + "|lastRowBottom=" + lastRowBottom
                + "|barTop=" + barTop
                + "|needsScroll=" + (body.getHeight() > scroll.getHeight()));

        assertTrue("الصفوف أطول من منطقة التمرير: " + name, body.getHeight() <= scroll.getHeight());
        assertTrue("آخر صف داخل تحت الشريط السفلي: " + name, lastRowBottom <= barTop);

        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        System.out.println("SHOT|" + DIR + name);
        a.finish();
        idle(50);
    }

    @Test
    @Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
    public void compactViewport() throws Exception {
        shot("tiles-1080x1920.png");
    }

    @Test
    @Config(sdk = 33, qualifiers = "w427dp-h933dp-xxhdpi")
    public void ownerViewport() throws Exception {
        shot("tiles-1281x2799.png");
    }
}
