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

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * حُلي الزينة: اختيار «زينة» بيعرض الرأيين (الجمهور / الحنفية) ويخلي المستخدم يختار،
 * ونفس المدخلات باختيارين مختلفين لازم تطلع نتيجتين مختلفتين (طلب المهندس).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ZakatJewelryOpinionsShotTest {

    private static final String DIR = "/tmp/zakat/";
    private static final int W = 1080;

    private static void idle(long ms) {
        org.robolectric.shadows.ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(java.time.Duration.ofMillis(ms));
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

    private static void fill(View root, String desc, String value) {
        View v = byDesc(root, desc);
        assertNotNull("حقل: " + desc, v);
        ((EditText) v).setText(value);
    }

    private static List<String> texts(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        List<String> out = new ArrayList<>();
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null && t.length() > 0) out.add(t.toString());
            }
        }
        return out;
    }

    private static boolean contains(View root, String part) {
        for (String t : texts(root)) if (t.contains(part)) return true;
        return false;
    }

    private static void clickText(View root, String label) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null && t.toString().equals(label)) {
                    v.performClick();
                    return;
                }
            }
        }
        throw new AssertionError("مفيش عنصر بالاسم: " + label);
    }

    /** رقم الزكاة الظاهر في أول سطر كبير تحت «النتيجة» (نص زي «١٠٬٠٠٠ جنيه»). */
    private static String zakatLine(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        boolean afterHeading = false;
        for (View v : all) {
            if (!(v instanceof TextView)) continue;
            String t = ((TextView) v).getText() == null ? "" : ((TextView) v).getText().toString();
            if (t.equals("النتيجة")) { afterHeading = true; continue; }
            if (afterHeading && t.endsWith(" جنيه")) return t;
        }
        return "";
    }

    private static void shotTall(android.app.Activity a, String name) throws Exception {
        View decor = a.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, 1920);
        idle(100);
        List<View> all = new ArrayList<>();
        collect(decor, all);
        ScrollView sv = null;
        for (View v : all) if (v instanceof ScrollView) sv = (ScrollView) v;
        assertNotNull("فيه ScrollView", sv);
        View content = sv.getChildAt(0);
        content.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int h = content.getMeasuredHeight();
        content.layout(0, 0, W, h);
        idle(150);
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
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        System.out.println("SHOT|" + f.getAbsolutePath() + "|" + f.length());
    }

    private static ZakatGoldActivity open() {
        Context c = RuntimeEnvironment.getApplication();
        ZakatGoldActivity a = Robolectric.buildActivity(ZakatGoldActivity.class,
                new Intent(c, ZakatGoldActivity.class)).setup().get();
        idle(300);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, 1920);
        return a;
    }

    @Test
    public void jewelryShowsBothOpinionsAndTheChoiceChangesTheResult() throws Exception {
        ZakatGoldActivity a = open();
        View root = a.getWindow().getDecorView();
        fill(root, "سعر جرام الذهب عيار ٢١", "4000");
        fill(root, "سعر جرام الفضة", "40");
        fill(root, "الوزن (جرام)", "100");
        fill(root, "بداية الحول (هجري)", "٢٠ رجب ١٤٤٧");
        idle(150);

        // اختيار «زينة» → لازم يظهر الرأيان
        clickText(root, "زينة");
        idle(150);
        assertTrue("رأي الجمهور ظاهر", contains(root, "رأي الجمهور"));
        assertTrue("رأي الحنفية ظاهر", contains(root, "رأي الحنفية"));

        // ١) الجمهور: لا زكاة في حُلي الزينة
        clickText(root, "رأي الجمهور: لا زكاة في حُلي الزينة");
        idle(150);
        clickText(root, "احسب الزكاة");
        idle(300);
        String jumhur = zakatLine(root);
        System.out.println("JUMHUR=" + jumhur + " TEXTS=" + texts(root));
        shotTall(a, "7-zina-jumhur.png");
        // الجمهور: الحُلي مستبعدة → مفيش مال زكوي، والرسالة لازم تقول السبب الصح.
        assertTrue("رسالة الجمهور بتقول إن الحُلي مستبعدة",
                contains(root, "حُلي الزينة مستبعدة"));

        // ٢) الحنفية: تجب — نفس المدخلات بالحرف
        clickText(root, "رأي الحنفية: تجب");
        idle(300);
        String hanafi = zakatLine(root);
        System.out.println("HANAFI=" + hanafi);
        shotTall(a, "8-zina-hanafi.png");
        assertTrue("فيه رقم تحت النتيجة (الحنفية): " + hanafi, hanafi.contains("جنيه"));
        assertTrue("الرقم اتغيّر مع اختيار الرأي — الجمهور=" + jumhur + " الحنفية=" + hanafi,
                !jumhur.equals(hanafi));
    }
}
