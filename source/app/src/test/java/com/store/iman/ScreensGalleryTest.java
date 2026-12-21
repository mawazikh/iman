package com.store.iman;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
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

/** لقطات حقيقية من شاشات التطبيق، لقطة لكل شاشة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ScreensGalleryTest {

    private static final String DIR = "/tmp/gallery/";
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

    private static View byDesc(View root, String desc) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            CharSequence d = v.getContentDescription();
            if (d != null && d.toString().equals(desc)) return v;
        }
        return null;
    }

    private static boolean hasText(View root, String want) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null && t.toString().equals(want)) return true;
            }
        }
        return false;
    }

    private static void shot(Activity a, String name) throws Exception {
        shot(a, name, false);
    }

    /** scrollToEnd: اللقطة توري آخر الشاشة (زي نتيجة الحاسبة). */
    private static void shot(Activity a, String name, boolean scrollToEnd) throws Exception {
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        if (scrollToEnd) {
            List<View> all = new ArrayList<>();
            collect(root, all);
            for (View v : all) {
                if (v instanceof android.widget.ScrollView) {
                    android.widget.ScrollView sv = (android.widget.ScrollView) v;
                    sv.scrollTo(0, sv.getChildCount() > 0
                            ? sv.getChildAt(0).getHeight() : 0);
                }
            }
        }
        idle(250);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }

    private static <T extends Activity> T open(Class<T> cls) {
        Context c = RuntimeEnvironment.getApplication();
        T a = Robolectric.buildActivity(cls, new Intent(c, cls)).setup().get();
        idle(300);
        return a;
    }

    @Test
    public void allScreens() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        QuranData.preload(c, null);
        for (int i = 0; i < 100 && !QuranData.get().isLoaded(); i++) {
            idle(50);
            Thread.sleep(20);
        }

        shot(open(MainActivity.class), "01-home.png");
        shot(open(PrayerTimesActivity.class), "02-prayer-times.png");
        shot(open(QuranHomeActivity.class), "03-quran.png");
        shot(open(AdhkarActivity.class), "04-adhkar.png");
        shot(open(QiblaActivity.class), "05-qibla.png");
        shot(open(DuasActivity.class), "06-duas.png");
        shot(open(AsmaActivity.class), "07-asma.png");

        // الفقه: بحث شامل — نكتب كلمة ونستنى النتايج، وبعدين نصور
        FiqhActivity f = open(FiqhActivity.class);
        View froot = f.getWindow().getDecorView();
        View fbox = f.searchForTest();
        assertNotNull("مربع بحث الفقه", fbox);
        ((EditText) fbox).setText("زكاة الفطر");
        for (int i = 0; i < 60; i++) {
            idle(100);
            Thread.sleep(20);
            List<View> now = new ArrayList<>();
            collect(froot, now);
            boolean ready = false;
            for (View v : now) {
                CharSequence d = v.getContentDescription();
                if (d != null && "نتايج البحث".equals(d.toString())) ready = true;
            }
            if (ready) break;
        }
        shot(f, "09-fiqh-search.png");

        // الزكاة: نكتب أرقام حقيقية ونحسب، عشان اللقطة توري نتيجة مش شاشة فاضية
        ZakatActivity z = open(ZakatActivity.class);
        View zroot = z.getWindow().getDecorView();
        fill(zroot, "النقد والحسابات البنكية (جنيه)", "50000");
        fill(zroot, "فلوس ليك عند الناس (جنيه)", "10000");
        fill(zroot, "ديون عليك حلّ أجلها (جنيه)", "5000");
        fill(zroot, "الوزن (جرام)", "20");
        fill(zroot, "سعر جرام الذهب (جنيه)", "4000");
        idle(100);
        View silver = byDesc(zroot, "نصاب الفضة مختار");
        assertNotNull("نصاب الفضة هو الافتراضي", silver);
        // سعر الفضة مش مكتوب → لازم يقول ناقص إيه
        View calc = byDesc(zroot, "احسب الزكاة");
        if (calc == null) {
            List<View> all = new ArrayList<>();
            collect(zroot, all);
            for (View v : all) if (v instanceof TextView && "احسب الزكاة".equals(
                    ((TextView) v).getText().toString())) calc = v;
        }
        assertNotNull("زر الحساب", calc);
        calc.performClick();
        idle(150);
        assertTrue("بيطلب سعر الفضة", hasText(zroot, "اكتب سعر جرام الفضة عشان نحسب النصاب."));

        fill(zroot, "سعر جرام الفضة (جنيه)", "40");
        calc.performClick();
        idle(150);
        // الصافي = ٥٠٠٠٠+١٠٠٠٠+٨٠٠٠٠−٥٠٠٠ = ١٣٥٠٠٠، والنصاب ٢٣٨٠٠ → الزكاة ٣٣٧٥
        assertTrue("الزكاة ٣٣٧٥", hasText(zroot, "٣,٣٧٥ جنيه"));
        shot(z, "08-zakat.png", true);
    }

    private static void fill(View root, String desc, String value) {
        View v = byDesc(root, desc);
        assertNotNull("حقل: " + desc, v);
        ((EditText) v).setText(value);
    }
}
