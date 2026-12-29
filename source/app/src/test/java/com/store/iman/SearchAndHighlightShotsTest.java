package com.store.iman;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;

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
 * لقطتين من رندر التطبيق نفسه (مش رسم):
 * ١) صفحة ٤ بالمصحف وآية ٢:٢٢ متظللة بعد بحث — لازم تطلع بلوك واحد متواصل.
 * ٢) صفحة نتايج البحث عن «من» بعد قاعدة الكلمة المستقلة + حرف بادئة واحد.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SearchAndHighlightShotsTest {

    private static final String DIR = "/tmp/shots-search/";

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void shot(View root, String name) throws Exception {
        int w = 1080, h = 1920;
        for (int k = 0; k < 3; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, w, h);
            idle();
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File(DIR);
        if (!dir.exists()) dir.mkdirs();
        File out = new File(dir, name);
        FileOutputStream fo = new FileOutputStream(out);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, fo);
        fo.close();
        System.out.println("SHOT=" + out.getAbsolutePath() + " " + out.length());
    }

    @Test
    public void pageFourWithAyahHighlight() throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, 4);
        i.putExtra(MushafActivity.EXTRA_AYAH_S, 2);
        i.putExtra(MushafActivity.EXTRA_AYAH_A, 17);
        i.putExtra(MushafActivity.EXTRA_SEARCH_TERM, "الله");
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
        for (int k = 0; k < 8; k++) idle();
        Field hr = MushafActivity.class.getDeclaredField("hlRects");
        hr.setAccessible(true);
        float[][] rects = (float[][]) hr.get(a);
        System.out.println("HL_RECTS_PAGE4=" + (rects == null ? -1 : rects.length));
        // نسخة تانية بدون AyahHighlight (العرض بيرسم hlRects بنفسه) للمقارنة
        Field hu = MushafActivity.class.getDeclaredField("hlUnder");
        hu.setAccessible(true);
        Object under = hu.get(a);
        if (under instanceof AyahHighlight) {
            AyahHighlight h = (AyahHighlight) under;
            java.lang.reflect.Field pth = AyahHighlight.class.getDeclaredField("path");
            pth.setAccessible(true);
            android.graphics.Path path = (android.graphics.Path) pth.get(h);
            android.graphics.RectF b = new android.graphics.RectF();
            path.computeBounds(b, true);
            System.out.println("HL_PATH_BOUNDS=" + b.left + "," + b.top + "," + b.right + "," + b.bottom
                    + " empty=" + path.isEmpty());
            for (String fld : new String[]{"ox", "oy", "iw", "ih"}) {
                java.lang.reflect.Field q = AyahHighlight.class.getDeclaredField(fld);
                q.setAccessible(true);
                System.out.println("HL_BOX_" + fld + "=" + q.get(h));
            }
            System.out.println("HL_VIEW=" + h.getWidth() + "x" + h.getHeight());
        }
        shot(a.getWindow().getDecorView(), "page4-ayah-2-17.png");

        Intent j = new Intent(RuntimeEnvironment.getApplication(), MushafActivity.class);
        j.putExtra(MushafActivity.EXTRA_PAGE, 4);
        MushafActivity b = Robolectric.buildActivity(MushafActivity.class, j).setup().get();
        idle();
        Field f2 = MushafActivity.class.getDeclaredField("img");
        f2.setAccessible(true);
        MushafActivity.PageView img2 = (MushafActivity.PageView) f2.get(b);
        for (int k = 0; k < 80; k++) {
            idle();
            Object d = img2 == null ? null : img2.getPage();
            if (d != null) break;
            Thread.sleep(200);
        }
        for (int k = 0; k < 8; k++) idle();
        shot(b.getWindow().getDecorView(), "page4-no-highlight.png");

        Intent k2 = new Intent(RuntimeEnvironment.getApplication(), MushafActivity.class);
        k2.putExtra(MushafActivity.EXTRA_PAGE, 4);
        k2.putExtra(MushafActivity.EXTRA_AYAH_S, 2);
        k2.putExtra(MushafActivity.EXTRA_AYAH_A, 22);
        k2.putExtra(MushafActivity.EXTRA_SEARCH_TERM, "الله");
        MushafActivity c2 = Robolectric.buildActivity(MushafActivity.class, k2).setup().get();
        idle();
        Field f3 = MushafActivity.class.getDeclaredField("img");
        f3.setAccessible(true);
        MushafActivity.PageView img3 = (MushafActivity.PageView) f3.get(c2);
        for (int k = 0; k < 80; k++) {
            idle();
            Object d = img3 == null ? null : img3.getPage();
            if (d != null) break;
            Thread.sleep(200);
        }
        for (int k = 0; k < 8; k++) idle();
        Field hu2 = MushafActivity.class.getDeclaredField("hlUnder");
        hu2.setAccessible(true);
        hu2.set(c2, null);
        for (int k = 0; k < 4; k++) idle();
        shot(c2.getWindow().getDecorView(), "page4-no-under.png");
    }

    @Test
    public void searchResultsForMin() throws Exception {
        QuranHomeActivity a = Robolectric.buildActivity(QuranHomeActivity.class).setup().get();
        idle();
        // استنى الفهرس
        for (int k = 0; k < 40; k++) {
            idle();
            if (QuranData.get().isLoaded()) break;
            Thread.sleep(200);
        }
        Field ff = QuranHomeActivity.class.getDeclaredField("field");
        ff.setAccessible(true);
        EditText field = (EditText) ff.get(a);
        if (field == null) {
            System.out.println("SHOT_SKIP=no field");
            return;
        }
        field.setText("من");
        Method m = QuranHomeActivity.class.getDeclaredMethod("executeSearch", String.class);
        m.setAccessible(true);
        m.invoke(a, "من");
        for (int k = 0; k < 40; k++) {
            idle();
            Thread.sleep(100);
        }
        shot(a.getWindow().getDecorView(), "search-min.png");
    }
}
