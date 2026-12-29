package com.store.iman;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.RectF;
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

/**
 * تشخيص تظليل الآية: بنفتح صفحة ٤ على الآية ٢:٢٢ وبنطبع:
 *  - حدود المسار (نسب الصفحة)
 *  - صندوق الصفحة جوه الـView
 *  - المستطيل اللي اتـرسم فعلًا لما نرسم التظليل لوحده على خلفية بيضا
 *  وبنحفظ صورتين: الشاشة كاملة، والتظليل لوحده.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class HighlightProbeTest {

    private static final String DIR = "/tmp/hl-probe/";

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void save(Bitmap bmp, String name) throws Exception {
        File dir = new File(DIR);
        if (!dir.exists()) dir.mkdirs();
        File out = new File(dir, name);
        FileOutputStream fo = new FileOutputStream(out);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, fo);
        fo.close();
        System.out.println("SHOT=" + out.getAbsolutePath() + " " + out.length());
    }

    @Test
    public void probePageFourAyah22() throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, 4);
        i.putExtra(MushafActivity.EXTRA_AYAH_S, 2);
        i.putExtra(MushafActivity.EXTRA_AYAH_A, 21);
        i.putExtra(MushafActivity.EXTRA_SEARCH_TERM, "من");
        i.putExtra(MushafActivity.EXTRA_SEARCH_TEXT,
                "يَٰٓأَيُّهَا ٱلنَّاسُ ٱعْبُدُوا۟ رَبَّكُمُ ٱلَّذِى خَلَقَكُمْ وَٱلَّذِينَ مِن قَبْلِكُمْ لَعَلَّكُمْ تَتَّقُونَ");
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle();

        Field f = MushafActivity.class.getDeclaredField("img");
        f.setAccessible(true);
        MushafActivity.PageView img = (MushafActivity.PageView) f.get(a);
        for (int k = 0; k < 80; k++) {
            idle();
            Object d = img == null ? null : img.getPage();
            if (d != null) break;
            Thread.sleep(200);
        }
        for (int k = 0; k < 10; k++) idle();

        View root = a.getWindow().getDecorView();
        int w = 1080, h = 1920;
        for (int k = 0; k < 3; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, w, h);
            idle();
        }

        Field hr = MushafActivity.class.getDeclaredField("hlRects");
        hr.setAccessible(true);
        float[][] rects = (float[][]) hr.get(a);
        System.out.println("HL_RECTS=" + (rects == null ? -1 : rects.length));
        if (rects != null) for (float[] r : rects)
            System.out.println("HL_RECT=" + r[0] + "," + r[1] + "," + r[2] + "," + r[3]);

        Field hu = MushafActivity.class.getDeclaredField("hlUnder");
        hu.setAccessible(true);
        Object under = hu.get(a);
        if (under instanceof AyahHighlight) {
            AyahHighlight hl = (AyahHighlight) under;
            Field pth = AyahHighlight.class.getDeclaredField("path");
            pth.setAccessible(true);
            Path path = (Path) pth.get(hl);
            RectF b = new RectF();
            path.computeBounds(b, true);
            System.out.println("PATH=" + b.left + "," + b.top + "," + b.right + "," + b.bottom);
            for (String fld : new String[]{"ox", "oy", "iw", "ih"}) {
                Field q = AyahHighlight.class.getDeclaredField(fld);
                q.setAccessible(true);
                System.out.println("BOX_" + fld + "=" + q.get(hl));
            }
            int vw = hl.getWidth(), vh = hl.getHeight();
            System.out.println("VIEW=" + vw + "x" + vh);
            if (vw > 0 && vh > 0) {
                Bitmap solo = Bitmap.createBitmap(vw, vh, Bitmap.Config.ARGB_8888);
                Canvas cc = new Canvas(solo);
                cc.drawColor(Color.WHITE);
                hl.draw(cc);
                int minX = vw, minY = vh, maxX = -1, maxY = -1;
                for (int y = 0; y < vh; y += 2) {
                    for (int x = 0; x < vw; x += 2) {
                        if (solo.getPixel(x, y) != Color.WHITE) {
                            if (x < minX) minX = x;
                            if (y < minY) minY = y;
                            if (x > maxX) maxX = x;
                            if (y > maxY) maxY = y;
                        }
                    }
                }
                System.out.println("SOLO=" + minX + "," + minY + "," + maxX + "," + maxY);
                save(solo, "solo-highlight.png");
            }
        }


        // كل طبقات الصفحة: مين فين — عشان نعرف مين بيرسم البلوك الصغير
        Field pl = MushafActivity.class.getDeclaredField("pageLayer");
        pl.setAccessible(true);
        android.view.ViewGroup layer = (android.view.ViewGroup) pl.get(a);
        if (layer != null) {
            for (int k = 0; k < layer.getChildCount(); k++) {
                View ch = layer.getChildAt(k);
                System.out.println("LAYER" + k + "=" + ch.getClass().getSimpleName()
                        + " " + ch.getLeft() + "," + ch.getTop() + "," + ch.getRight() + "," + ch.getBottom()
                        + " vis=" + ch.getVisibility());
            }
        }

        // رندر ثابت: بنرسم صورة الصفحة وبعدها التظليل على نفس الكانفس بنفس ترتيب الطبقات
        if (under instanceof AyahHighlight && img != null) {
            AyahHighlight hl2 = (AyahHighlight) under;
            int vw2 = hl2.getWidth(), vh2 = hl2.getHeight();
            Bitmap stack = Bitmap.createBitmap(vw2, vh2, Bitmap.Config.ARGB_8888);
            Canvas sc = new Canvas(stack);
            sc.drawColor(0xFF10302A);
            img.draw(sc);
            hl2.draw(sc);
            save(stack, "stack-word.png");
        }
        Bitmap full = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(full));
        save(full, "screen.png");
    }
}
