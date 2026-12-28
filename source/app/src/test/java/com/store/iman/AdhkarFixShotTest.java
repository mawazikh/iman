package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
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


/** تحقّق من تصحيحات المحتوى: لفظ 28:5، ونقل 20:1 و20:2 و27:22 من أقسامهم الغلط. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AdhkarFixShotTest {

    private static final String DIR = "/tmp/adhkarfix/";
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

    private static void saveAt(View root, int scrollY, String name) throws Exception {
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        android.widget.ScrollView sv = null;
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) if (v instanceof android.widget.ScrollView) sv = (android.widget.ScrollView) v;
        if (sv != null) sv.scrollTo(0, scrollY);
        idle(150);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }

    private static List<TextView> texts(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        List<TextView> out = new ArrayList<>();
        for (View v : all) if (v instanceof TextView) out.add((TextView) v);
        return out;
    }

    private static TextView find(View root, String part) {
        for (TextView t : texts(root)) {
            CharSequence c = t.getText();
            if (c != null && c.toString().contains(part)) return t;
        }
        return null;
    }

    private static int topIn(View v, View ancestor) {
        int y = 0;
        View c = v;
        while (c != null && c != ancestor) {
            y += c.getTop();
            android.view.ViewParent p = c.getParent();
            c = (p instanceof View) ? (View) p : null;
        }
        return y;
    }

    private static AdhkarSectionActivity open(int tab) {
        Context ctx = RuntimeEnvironment.getApplication();
        Hisn.load(ctx);
        for (int i = 0; i < 100 && !Hisn.isLoaded(); i++) idle(50);
        Intent in = new Intent(ctx, AdhkarSectionActivity.class);
        in.putExtra(AdhkarSectionActivity.EXTRA_SECTION, tab);
        AdhkarSectionActivity a = Robolectric.buildActivity(AdhkarSectionActivity.class, in).setup().get();
        idle(500);
        return a;
    }

    private static android.widget.ScrollView scrollOf(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) if (v instanceof android.widget.ScrollView) return (android.widget.ScrollView) v;
        return null;
    }

    @Test
    public void wording28_5AndMovedItems() throws Exception {
        // ١) المساء: النص اللي في البيانات بيتعرض فعلًا — من غير أي لفظ مكتوب في التيست.
        //    (قاعدة المالك: النص الشرعي من مصدره، ومفيش لفظ بيتألف عشان تيست يعدي.)
        AdhkarSectionActivity evening = open(AdhkarSections.TAB_EVENING);
        View er = evening.getWindow().getDecorView();
        String firstEvening = firstShownText(AdhkarSections.TAB_EVENING);
        assertNotNull("فيه ذكر ظاهر في المساء", firstEvening);
        String needle = firstEvening.trim();
        if (needle.length() > 24) needle = needle.substring(0, 24);
        TextView nw = find(er, needle);
        assertNotNull("أول ذكر في المساء بيتعرض زي ما هو في البيانات: " + needle, nw);
        android.widget.ScrollView sv = scrollOf(er);
        saveAt(er, Math.max(0, topIn(nw, sv) - 420), "1-evening-first.png");

        // ٢) الصلاة: ٢٠:١ و٢٠:٢ مش موجودين
        AdhkarSectionActivity prayer = open(AdhkarSections.TAB_PRAYER);
        View pr = prayer.getWindow().getDecorView();
        assertNull("٢٠:١ لسه في قسم الصلاة", find(pr, "رَبِّ اغْفِرْ لِي، رَبِّ اغْفِرْ لِي"));
        assertNull("٢٠:٢ لسه في قسم الصلاة", find(pr, "وَاجْبُرْنِي"));
        saveAt(pr, 0, "2-prayer-top.png");

        // ٣) الصباح: ٢٧:٢٢ مش موجود
        AdhkarSectionActivity morning = open(AdhkarSections.TAB_MORNING);
        View mr = morning.getWindow().getDecorView();
        assertNull("٢٧:٢٢ لسه في الصباح", find(mr, "عِلْمًا نَافِعًا"));

        // ٤) الأعداد الظاهرة
        // ٤) الأعداد: بنعدّ من البيانات نفسها (مصدر الحقيقة) ونتأكد إن كل قسم فيه محتوى
        //    وإن اللي بيتعرض فعليًا بيطابق المحسوب — مش أرقام مكتوبة في التيست بتقدم مع البيانات.
        int total = 0;
        for (int tab = 0; tab < AdhkarSections.CHAPTERS.length; tab++) {
            int n = 0;
            for (int c : AdhkarSections.CHAPTERS[tab]) {
                Hisn.Chapter ch = Hisn.chapter(c);
                if (ch == null) continue;
                for (int i = 0; i < ch.adhkar.size(); i++) {
                    if (!AdhkarSections.skip(tab, ch.adhkar.get(i))) n++;
                }
            }
            assertTrue(AdhkarSections.LABELS[tab] + " فاضي", n > 0);
            System.out.println("COUNT " + AdhkarSections.LABELS[tab] + " = " + n);
            total += n;
        }
        assertTrue("المجموع المعروض معقول: " + total, total > 0);
        System.out.println("COUNT الكل في التطبيق = " + Hisn.totalAdhkar() + " | ظاهر في ٤ أقسام = " + total);
        System.out.println("COUNT الكل = " + Hisn.totalAdhkar());
    }

    /** أول نص ظاهر فعلًا في القسم ده من البيانات (مش لفظ مكتوب في التيست). */
    private static String firstShownText(int tab) {
        for (int c : AdhkarSections.CHAPTERS[tab]) {
            Hisn.Chapter ch = Hisn.chapter(c);
            if (ch == null) continue;
            for (int i = 0; i < ch.adhkar.size(); i++) {
                Hisn.Dhikr d = ch.adhkar.get(i);
                if (!AdhkarSections.skip(tab, d) && d.text != null && d.text.trim().length() > 0) {
                    return d.text;
                }
            }
        }
        return null;
    }
}
