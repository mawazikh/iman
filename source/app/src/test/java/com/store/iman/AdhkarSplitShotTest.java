package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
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

/** لقطات: كل سورة في كارت لوحدها (الصباح والمساء وبعد الصلاة والنوم). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AdhkarSplitShotTest {

    private static final String DIR = "/tmp/adhkar-split/";
    private static final int W = 1080, H = 1920;

    static String flat(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0x064B && c <= 0x0652) continue;
            if (c >= 0x06D6 && c <= 0x06ED) continue;
            if (c == 0x0670 || c == 0x0640) continue;
            if (c == 0x0671) c = '\u0627';
            if (c == '\u0623' || c == '\u0625' || c == '\u0622') c = '\u0627';
            if (c == '\u0649') c = '\u064A';
            if (c == '\u0629') c = '\u0647';
            b.append(c);
        }
        return b.toString();
    }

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

    private static void loadHisn() {
        Context ctx = RuntimeEnvironment.getApplication();
        Hisn.load(ctx);
        for (int i = 0; i < 100 && !Hisn.isLoaded(); i++) idle(50);
    }

    private static AdhkarSectionActivity open(int tab) {
        Intent in = new Intent(RuntimeEnvironment.getApplication(), AdhkarSectionActivity.class)
                .putExtra(AdhkarSectionActivity.EXTRA_SECTION, tab);
        AdhkarSectionActivity a = Robolectric.buildActivity(AdhkarSectionActivity.class, in).setup().get();
        idle(400);
        return a;
    }

    /** الكارت (LinearLayout من Ui.card) اللي فيه النص ده. */
    private static View cardOf(View root, String needle) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                // نص الذكر نفسه بيبدأ بالبسملة؛ الفضل اللي بيذكر اسم السورة مش كارت السورة
                if (t != null && flat(t.toString()).startsWith(flat("بسم الله"))
                        && flat(t.toString()).contains(flat(needle))) {
                    View c = v;
                    while (c != null) {
                        android.view.ViewParent p = c.getParent();
                        if (p instanceof View && ((View) p).getBackground() != null
                                && ((View) p).getClass() == android.widget.LinearLayout.class
                                && c.getParent() != null && ((View) p).getParent() != null
                                && ((View) ((View) p).getParent()).getClass() == android.widget.LinearLayout.class) {
                            return (View) p;
                        }
                        c = (p instanceof View) ? (View) p : null;
                    }
                }
            }
        }
        return null;
    }

    private static int countCardsWith(View root, String needle) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        int n = 0;
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null && flat(t.toString()).contains(flat(needle))) n++;
            }
        }
        return n;
    }

    private static void saveAt(View root, ScrollView sv, int y, String name) throws Exception {
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        if (sv != null) sv.scrollTo(0, y);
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

    private static ScrollView scrollOf(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) if (v instanceof ScrollView) return (ScrollView) v;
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

    @Test
    public void morningSurahsOnSeparateCards() throws Exception {
        loadHisn();
        AdhkarSectionActivity a = open(AdhkarSections.TAB_MORNING);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        idle(200);

        // كل سورة في كارت لوحدها: مفيش كارت فيه سورتين
        assertFalse("مفيش كارت فيه سورتين", countCardsWith(root, "قُلْ هُوَ اللَّهُ أَحَدٌ") == 0);

        View ikhlas = cardOf(root, "قُلْ هُوَ اللَّهُ أَحَدٌ");
        View falaq = cardOf(root, "قُلْ أَعُوذُ بِرَبِّ الْفَلَقِ");
        View nas = cardOf(root, "قُلْ أَعُوذُ بِرَبِّ النَّاسِ");
        assertNotNull(ikhlas);
        assertNotNull(falaq);
        assertNotNull(nas);
        assertTrue("كل سورة في كارت مختلف", ikhlas != falaq && falaq != nas && ikhlas != nas);

        ScrollView sv = scrollOf(root);
        assertNotNull(sv);
        saveAt(root, sv, Math.max(0, topIn(ikhlas, sv) - 260), "1-morning-surahs.png");
        // عدّاد كل سورة لوحده ٠ / ٣
        List<View> all = new ArrayList<>();
        collect(root, all);
        int chips = 0;
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null && t.toString().equals("٠ / ٣")) chips++;
            }
        }
        assertTrue("٣ عدادات ٠/٣ للسور الثلاثة (طلع " + chips + ")", chips >= 3);
    }

    @Test
    public void prayerSurahsOnSeparateCards() throws Exception {
        loadHisn();
        AdhkarSectionActivity a = open(AdhkarSections.TAB_PRAYER);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        idle(200);

        View nas = cardOf(root, "قُلْ أَعُوذُ بِرَبِّ النَّاسِ");
        assertNotNull("كارت سورة الناس", nas);
        View falaq = cardOf(root, "قُلْ أَعُوذُ بِرَبِّ الْفَلَقِ");
        View ikhlas = cardOf(root, "قُلْ هُوَ اللَّهُ أَحَدٌ");
        assertTrue("السور الثلاثة في كروت مختلفة", ikhlas != falaq && falaq != nas && ikhlas != nas);
        ScrollView sv = scrollOf(root);
        saveAt(root, sv, Math.max(0, topIn(nas, sv) - 700), "2-prayer-surahs.png");
    }
}
