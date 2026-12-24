package com.store.iman;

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

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * فحص صفحتي ١ و٢ بعد النسختين المتناظرتين: دوسة على كلمة ظاهرة في الصفحة،
 * وتظليل الآية اللي التطبيق بيرجّعها، عادي وبالشاشة الكاملة — من نفس مسار
 * الرسم في التطبيق (MushafActivity + AyahHighlight) من غير أي تعديل عليه.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MushafSymCheckTest {

    private static final String DIR = System.getProperty("shot.dir", "/tmp/sym-shots/");
    private static final int W = 1080, H = 2400;

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void layout(View root) {
        for (int k = 0; k < 4; k++) {
            idle();
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
        }
    }

    private static void save(View root, String name) throws Exception {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        File d = new File(DIR);
        if (!d.exists()) d.mkdirs();
        FileOutputStream o = new FileOutputStream(new File(d, name));
        b.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
        System.out.println("SHOT|" + name);
    }

    /** أول سطر نص ظاهر في الصفحة: أول شريط فيه حبر جوه الحقل، وأول عمود حبر فيه. */
    private static int[] firstWordPoint(Bitmap bmp) {
        int w = bmp.getWidth(), h = bmp.getHeight();
        int[] px = new int[w * h];
        bmp.getPixels(px, 0, w, 0, 0, w, h);
        int x0 = (int) (w * 0.30f), x1 = (int) (w * 0.70f);
        int y0 = (int) (h * 0.28f), y1 = (int) (h * 0.45f);
        int bandTop = -1, bandBot = -1;
        for (int y = y0; y < y1; y++) {
            int cnt = 0;
            for (int x = x0; x < x1; x += 2) {
                if ((px[y * w + x] >>> 24) > 60) cnt++;
            }
            if (cnt > 8) {
                if (bandTop < 0) bandTop = y;
                bandBot = y;
            } else if (bandTop >= 0 && y - bandBot > 12) {
                break;
            }
        }
        if (bandTop < 0) return null;
        int firstX = -1;
        for (int x = x0; x < x1; x++) {
            for (int y = bandTop; y <= bandBot; y++) {
                if ((px[y * w + x] >>> 24) > 60) { firstX = x; break; }
            }
            if (firstX >= 0) break;
        }
        if (firstX < 0) return null;
        int cy = (bandTop + bandBot) / 2;
        return new int[]{firstX + 18, cy, firstX, bandTop, bandBot};
    }

    private void check(int page, String tag) throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, page);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle();
        Field fImg = MushafActivity.class.getDeclaredField("img");
        fImg.setAccessible(true);
        MushafActivity.PageView pv = (MushafActivity.PageView) fImg.get(a);
        for (int k = 0; k < 120; k++) {
            idle();
            if (pv != null && pv.getPage() != null) break;
            Thread.sleep(200);
        }
        if (pv == null || pv.getPage() == null) {
            System.out.println("CHECK|" + tag + "|page=" + page + "|NO_PAGE");
            a.finish();
            return;
        }
        Bitmap bmp = pv.getPage();
        layout(a.getWindow().getDecorView());

        // دوسة على أول كلمة ظاهرة: نقطة نسبية من الصفحة
        int[] wp = firstWordPoint(bmp);
        int[] hit = null;
        float nx = 0.5f, ny = 0.5f;
        if (wp != null) {
            nx = wp[0] / (float) bmp.getWidth();
            ny = wp[1] / (float) bmp.getHeight();
            Method ayahAt = MushafActivity.class.getDeclaredMethod("ayahAt", float.class, float.class);
            ayahAt.setAccessible(true);
            hit = (int[]) ayahAt.invoke(a, nx, ny);
        }
        System.out.println("CHECK|" + tag + "|page=" + page
                + "|pageBmp=" + bmp.getWidth() + "x" + bmp.getHeight()
                + "|tapNorm=" + nx + "," + ny
                + "|tapPx=" + (wp == null ? "?" : wp[0] + "," + wp[1])
                + "|firstWordInkPx=" + (wp == null ? "?" : wp[2] + "," + wp[3] + ".." + wp[4])
                + "|ayahAt=" + (hit == null ? "null" : hit[0] + ":" + hit[1]));

        // نفس نداءات التطبيق في updateHighlight()
        Field fHl = MushafActivity.class.getDeclaredField("hlUnder");
        fHl.setAccessible(true);
        AyahHighlight hl = (AyahHighlight) fHl.get(a);
        int s = hit != null ? hit[0] : (page == 1 ? 1 : 2);
        int ay = hit != null ? hit[1] : 1;
        if (page == 1) { s = 1; ay = 6; }
        if (page == 3) { s = 2; ay = 7; }
        hl.setPage(bmp, page);
        hl.setAyah(s, ay);
        layout(a.getWindow().getDecorView());
        save(a.getWindow().getDecorView(), tag + "-normal.png");

        // الشاشة الكاملة
        Method toggle = MushafActivity.class.getDeclaredMethod("toggleChrome");
        toggle.setAccessible(true);
        toggle.invoke(a);
        layout(a.getWindow().getDecorView());
        hl.setPage(pv.getPage(), page);
        hl.setAyah(s, ay);
        layout(a.getWindow().getDecorView());
        save(a.getWindow().getDecorView(), tag + "-full.png");
        System.out.println("CHECK|" + tag + "|highlight=" + s + ":" + ay + "|fullscreen page=" + pv.getPage().getWidth());
        a.finish();
    }

    @Test
    public void page1() throws Exception {
        check(1, "p001");
    }

    @Test
    public void page2() throws Exception {
        check(2, "p002");
    }

    @Test
    public void page3() throws Exception {
        check(3, "p003");
    }
}
