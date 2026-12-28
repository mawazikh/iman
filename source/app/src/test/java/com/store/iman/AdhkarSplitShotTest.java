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

/**
 * كل سورة في كارت لوحدها.
 *
 * الشاشة بقت بتعرض ذكر واحد في الصفحة (عدّاد «الذكر ١ من ٢٥» وأسهم)، فالفحص
 * بيمشي على الصفحات لحد ما يوصل لصفحة السورة، مش بيدوّر في الشجرة كلها زي ما
 * كان وقت ما كانت الشاشة قائمة سكرول.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AdhkarSplitShotTest {

    private static final String DIR = "/tmp/adhkar-split/";
    private static final int W = 1080, H = 1920;

    private static final String IKHlas = "قل هو الله احد";
    private static final String FALAQ = "قل اعوذ برب الفلق";
    private static final String NAS = "قل اعوذ برب الناس";
    private static final String BASMALA = "بسم الله الرحمن الرحيم";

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
        idle(500);
        return a;
    }

    /** نص الذكر المعروض دلوقتي: أطول TextView بيبدأ بالبسملة. */
    private static String currentDhikr(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        String best = null;
        for (View v : all) {
            if (!(v instanceof TextView)) continue;
            CharSequence t = ((TextView) v).getText();
            if (t == null) continue;
            String f = flat(t.toString());
            if (f.startsWith(BASMALA) && (best == null || f.length() > best.length())) best = f;
        }
        return best;
    }

    private static String counter(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (!(v instanceof TextView)) continue;
            CharSequence t = ((TextView) v).getText();
            if (t != null && t.toString().startsWith("الذكر ")) return t.toString();
        }
        return "";
    }

    /** بيضغط زر «›» اللي بيفعّل الصفحة اللي بعده، ويرجّع true لو الصفحة اتغيّرت. */
    private static boolean next(View root) {
        String before = counter(root);
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (!(v instanceof TextView)) continue;
            CharSequence t = ((TextView) v).getText();
            if (t == null || !t.toString().equals("›")) continue;
            v.performClick();
            idle(250);
            if (!counter(root).equals(before)) return true;
        }
        return false;
    }

    private static void save(View root, String name) throws Exception {
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        idle(150);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File(DIR);
        if (!dir.exists()) dir.mkdirs();
        File out = new File(dir, name);
        FileOutputStream os = new FileOutputStream(out);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
        os.close();
        assertTrue("اللقطة فيها محتوى: " + name, out.length() > 20000);
    }

    /** في البيانات: كل سورة ذكر لوحده، ومفيش ذكر فيه سورتين. */
    private static void dataSplit(int chapterIdx) {
        Hisn.Chapter ch = Hisn.chapters().get(chapterIdx);
        int ikhlas = 0, falaq = 0, nas = 0, both = 0;
        for (Hisn.Dhikr d : ch.adhkar) {
            String f = flat(d.text);
            boolean a = f.contains(IKHlas), b = f.contains(FALAQ), c = f.contains(NAS);
            if (a) ikhlas++;
            if (b) falaq++;
            if (c) nas++;
            if ((a ? 1 : 0) + (b ? 1 : 0) + (c ? 1 : 0) > 1) both++;
        }
        assertEquals("ذكر واحد للإخلاص في الباب " + chapterIdx, 1, ikhlas);
        assertEquals("ذكر واحد للفلق في الباب " + chapterIdx, 1, falaq);
        assertEquals("ذكر واحد للناس في الباب " + chapterIdx, 1, nas);
        assertEquals("مفيش ذكر فيه سورتين في الباب " + chapterIdx, 0, both);
    }

    /** في الشاشة: بنمشي على الصفحات لحد سورة، ونتأكد إن الصفحة فيها سورة واحدة بس. */
    private static void screenSplit(int tab, String surah, String other1, String other2, String shot)
            throws Exception {
        AdhkarSectionActivity a = open(tab);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        idle(300);

        String found = null;
        for (int i = 0; i < 30; i++) {
            String cur = currentDhikr(root);
            if (cur != null && cur.contains(surah)) {
                found = cur;
                break;
            }
            if (!next(root)) break;
        }
        assertNotNull("وصلت لصفحة السورة على الشاشة: " + surah, found);
        assertFalse("الصفحة فيها سورة واحدة بس", found.contains(other1));
        assertFalse("الصفحة فيها سورة واحدة بس", found.contains(other2));
        save(root, shot);
        System.out.println("SPLIT tab=" + tab + " counter=" + counter(root)
                + " len=" + found.length());
    }

    @Test
    public void morningSurahsOnSeparateCards() throws Exception {
        loadHisn();
        dataSplit(26);
        screenSplit(AdhkarSections.TAB_MORNING, IKHlas, FALAQ, NAS, "1-morning-ikhlas.png");
    }

    @Test
    public void prayerSurahsOnSeparateCards() throws Exception {
        loadHisn();
        dataSplit(24);
        screenSplit(AdhkarSections.TAB_PRAYER, NAS, IKHlas, FALAQ, "2-prayer-nas.png");
    }
}
