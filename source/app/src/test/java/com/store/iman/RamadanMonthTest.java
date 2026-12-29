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
import android.view.ViewGroup;
import android.widget.TextView;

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

/** الإمساكية بتعرض الشهر كامل، وعدد الأيام زي ما الهجري بيقول. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class RamadanMonthTest {

    private static final String DIR = "/tmp/ramadan/";
    private static final int W = 1080, H = 1920;

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static boolean contains(View root, String part) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null && t.toString().contains(part)) return true;
            }
        }
        return false;
    }

    @Test
    public void wholeMonthIsShown() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        HijriDate.init(c);
        RamadanActivity a = Robolectric.buildActivity(RamadanActivity.class,
                new Intent(c, RamadanActivity.class)).setup().get();
        idle(400);
        View root = a.getWindow().getDecorView();
        List<View> all = new ArrayList<>();
        collect(root, all);

        int[] today = HijriDate.parts(System.currentTimeMillis());
        int hYear = today[0];
        long ramadanStart = HijriDate.startOfMonth(hYear, 9);
        int days = HijriDate.daysInMonth(hYear, 9);
        assertTrue("رمضان ٢٩ أو ٣٠ يوم: " + days, days == 29 || days == 30);

        // آخر يوم في الشهر لازم يكون موجود في الجدول
        String lastDay = Text.num(days) + " رمضان";
        boolean found = false;
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null && t.toString().equals(lastDay)) found = true;
            }
        }
        assertTrue("آخر يوم ظاهر: " + lastDay, found);

        // العنوان فيه سنة رمضان
        boolean yearInTitle = false;
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null && t.toString().contains("إمساكية رمضان " + Text.num(hYear))) {
                    yearInTitle = true;
                }
            }
        }
        assertTrue("العنوان فيه السنة الهجرية", yearInTitle);

        // تنبيه الرؤية فاضل تحت الجدول
        // الصياغة الرسمية (كوميت fe9ad45): «وليست تأكيدًا لرؤية الهلال» — مش العامية القديمة.
        assertTrue("فيه تنبيه الرؤية", contains(root, "ليست تأكيدًا لرؤية الهلال"));

        // وكارت العدّاد وسطر «الشهر كامل» اتشالوا بطلب المستخدم
        assertTrue("مفيش كارت العدّاد", !contains(root, "العدّاد"));
        assertTrue("مفيش «فاضل للإفطار»", !contains(root, "فاضل للإفطار"));
        assertTrue("مفيش سطر «الشهر كامل»", !contains(root, "الشهر كامل"));

        // ومفيش عنوان «أول ٧ أيام» خلاص
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                assertNotNull(t);
                assertTrue("مفيش «أول ٧ أيام»", !t.toString().contains("أول ٧"));
            }
        }

        // لقطة للشهر كامل (من أول الجدول)
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        android.widget.ScrollView sv = null;
        for (View v : all) if (v instanceof android.widget.ScrollView) sv = (android.widget.ScrollView) v;
        if (sv != null) sv.scrollTo(0, sv.getChildCount() > 0 ? sv.getChildAt(0).getHeight() : 0);
        idle(200);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + "ramadan-month.png");
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }
}
