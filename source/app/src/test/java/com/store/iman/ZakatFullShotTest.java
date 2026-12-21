package com.store.iman;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ScrollView;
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

/** لقطة طويلة لحاسبة الزكاة: الشاشة كلها من فوق لتحت في صورة واحدة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ZakatFullShotTest {

    private static final String DIR = "/tmp/zakatfull/";
    private static final int W = 1080;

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

    @Test
    public void fullScreenInOneImage() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        ZakatActivity a = Robolectric.buildActivity(ZakatActivity.class,
                new Intent(c, ZakatActivity.class)).setup().get();
        idle(300);
        View decor = a.getWindow().getDecorView();
        // نقيس الشاشة على مقاس الجهاز الأول عشان الحقول تتبني
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, 1920);

        View root = decor;
        fill(root, "النقد والحسابات البنكية (جنيه)", "50000");
        fill(root, "فلوس ليك عند الناس (جنيه)", "10000");
        fill(root, "ديون عليك حلّ أجلها (جنيه)", "5000");
        fill(root, "الوزن (جرام)", "20");
        fill(root, "سعر جرام الذهب (جنيه)", "4000");
        fill(root, "سعر جرام الفضة (جنيه)", "40");
        idle(100);

        List<View> all = new ArrayList<>();
        collect(root, all);
        View calc = null;
        for (View v : all) {
            if (v instanceof TextView && "احسب الزكاة".equals(((TextView) v).getText().toString())) calc = v;
        }
        assertNotNull("زر الحساب", calc);
        calc.performClick();
        idle(200);
        assertTrue("النتيجة ظاهرة", contains(root, "٣,٣٧٥ جنيه"));

        // نلاقي الـScrollView ونرسم المحتوى كله بمقاسه الطبيعي
        ScrollView sv = null;
        for (View v : all) if (v instanceof ScrollView) sv = (ScrollView) v;
        assertNotNull("فيه ScrollView", sv);
        View content = sv.getChildAt(0);
        content.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int h = content.getMeasuredHeight();
        assertTrue("الطول معقول: " + h, h > 1500 && h < 20000);
        content.layout(0, 0, W, h);
        idle(150);

        // شريط التطبيق فوق + المحتوى كله تحته في صورة واحدة
        int topH = Math.max(0, decor.getHeight() - sv.getHeight());
        Bitmap bmp = Bitmap.createBitmap(W, h + topH, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        canvas.drawColor(Ui.BG);
        canvas.save();
        canvas.clipRect(0, 0, W, topH);
        decor.draw(canvas);
        canvas.restore();
        canvas.translate(0, topH);
        content.draw(canvas);
        File f = new File(DIR + "zakat-full.png");
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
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

    private static void fill(View root, String desc, String value) {
        View v = byDesc(root, desc);
        assertNotNull("حقل: " + desc, v);
        ((EditText) v).setText(value);
    }
}
