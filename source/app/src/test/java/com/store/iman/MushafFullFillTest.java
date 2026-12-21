package com.store.iman;

import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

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
import java.util.ArrayList;
import java.util.List;

/**
 * قياس تكبير الشاشة الكاملة: بنطبع مقاس الصفحة المعروضة والمساحة المتاحة،
 * وبنحفظ لقطتين (عادي / شاشة كاملة) للمعاينة.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MushafFullFillTest {

    private static final String DIR = "/tmp/mushaf-fullfill/";

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static void collect(View v, Class<?> type, List<View> out) {
        if (type.isInstance(v)) out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), type, out);
        }
    }

    private static void collectPage(View v, List<View> out) {
        if (v.getClass().getSimpleName().equals("PageView")) out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectPage(g.getChildAt(i), out);
        }
    }

    /** أكبر صورة صفحة (أكبر عرض) = الصفحة نفسها. */
    private static View pageImg(View root) {
        List<View> imgs = new ArrayList<>();
        collectPage(root, imgs);
        View best = null;
        for (View v : imgs) if (best == null || v.getWidth() > best.getWidth()) best = v;
        return best;
    }

    private static void shotH(View root, String name, int hh) throws Exception {
        Bitmap bmp = Bitmap.createBitmap(1080, hh, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }

    private static void shot(View root, String name) throws Exception {
        Bitmap bmp = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        assertTrue("لقطة فيها محتوى", f.length() > 20000);
    }

    private static void report(MushafActivity a, String tag) throws Exception {
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 1920);
        idle(300);
        View img = pageImg(root);
        java.lang.reflect.Field fArea = MushafActivity.class.getDeclaredField("pageAreaView");
        fArea.setAccessible(true);
        View area = (View) fArea.get(a);
        java.lang.reflect.Field fW = MushafActivity.class.getDeclaredField("shownBoxW");
        fW.setAccessible(true);
        java.lang.reflect.Field fH = MushafActivity.class.getDeclaredField("shownBoxH");
        fH.setAccessible(true);
        int bw = (Integer) fW.get(a), bh = (Integer) fH.get(a);
        int ml = (area.getWidth() - bw) / 2, mt = (area.getHeight() - bh) / 2;
        String line = "FULLFILL " + tag
                + " box=" + bw + "x" + bh
                + " area=" + area.getWidth() + "x" + area.getHeight()
                + " margins L=" + ml + " R=" + (area.getWidth() - bw - ml)
                + " T=" + mt + " B=" + (area.getHeight() - bh - mt)
                + " img=" + img.getWidth() + "x" + img.getHeight() + "\n";
        try {
            java.lang.reflect.Field fIb = MushafActivity.class.getDeclaredField("inkBounds");
            fIb.setAccessible(true);
            float[] ib = (float[]) fIb.get(a);
            java.lang.reflect.Field fPage = MushafActivity.class.getDeclaredField("inkBoundsPage");
            fPage.setAccessible(true);
            Object ibp = fPage.get(a);
            java.lang.reflect.Field fCw = MushafActivity.class.getDeclaredField("cropW");
            fCw.setAccessible(true);
            java.lang.reflect.Field fCh = MushafActivity.class.getDeclaredField("cropH");
            fCh.setAccessible(true);
            android.graphics.drawable.Drawable dr = ((android.widget.ImageView) img).getDrawable();
            String bm = "null";
            if (dr instanceof android.graphics.drawable.BitmapDrawable) {
                android.graphics.Bitmap bb = ((android.graphics.drawable.BitmapDrawable) dr).getBitmap();
                bm = bb.getWidth() + "x" + bb.getHeight();
            }
            if (dr instanceof android.graphics.drawable.BitmapDrawable) {
                android.graphics.Bitmap bb = ((android.graphics.drawable.BitmapDrawable) dr).getBitmap();
                FileOutputStream bo = new FileOutputStream(new File(DIR + "drawable-" + tag + ".png"));
                bb.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, bo);
                bo.close();
            }
            line += "DBG inkBoundsPx=" + (ib == null ? "null" : (ib[0] * 1816) + "," + (ib[1] * 2609) + "," + (ib[2] * 1816) + "," + (ib[3] * 2609))
                    + " page=" + ibp + " cropW=" + fCw.get(a) + " cropH=" + fCh.get(a) + " drawable=" + bm + "\n";
        } catch (Throwable t) {
            line += "DBG fail " + t + "\n";
        }
        System.out.println(line);
        File gf = new File(DIR + "geom.txt");
        File gd = gf.getParentFile();
        if (gd != null && !gd.exists()) gd.mkdirs();
        FileOutputStream go = new FileOutputStream(gf, true);
        go.write(line.getBytes("UTF-8"));
        go.close();
        shot(root, tag + ".png");
    }

    @Test
    public void measureFullScreenFill() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        QuranData.preload(ctx, new QuranData.Ready() {
            @Override
            public void onReady(boolean ok) {
            }
        });
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            idle(50);
            Thread.sleep(50);
        }
        android.content.Intent it = new android.content.Intent(ctx, MushafActivity.class);
        it.putExtra(MushafActivity.EXTRA_PAGE, 142);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, it).setup().get();
        idle(600);
        report(a, "normal");
        a.toggleChrome();
        idle(600);
        report(a, "fullscreen");

    }

    @Test
    public void uiShots() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        QuranData.preload(ctx, new QuranData.Ready() {
            @Override
            public void onReady(boolean ok) {
            }
        });
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            idle(50);
            Thread.sleep(50);
        }
        int[] pages = new int[]{1, 142, 142};
        String[] tags = new String[]{"ui-p1", "ui-p142", "ui-p142-tall"};
        int[] heights = new int[]{1920, 1920, 2400};
        for (int k = 0; k < pages.length; k++) {
            android.content.Intent it = new android.content.Intent(ctx, MushafActivity.class);
            it.putExtra(MushafActivity.EXTRA_PAGE, pages[k]);
            MushafActivity a = Robolectric.buildActivity(MushafActivity.class, it).setup().get();
            idle(900);
            View root = a.getWindow().getDecorView();
            int hh = heights[k];
            root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(hh, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, 1080, hh);
            idle(400);
            shotH(root, tags[k] + ".png", hh);
            a.finish();
            idle(200);
        }
    }
}
