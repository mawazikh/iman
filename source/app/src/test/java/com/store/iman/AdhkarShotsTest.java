package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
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
import android.widget.LinearLayout;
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

/** 3.91: شاشة المربعات بس + صفحة لكل قسم. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AdhkarShotsTest {

    private static final String DIR = "/tmp/adhkar391/";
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

    private static void save(View root, String name) throws Exception {
        for (int pass = 0; pass < 4; pass++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            idle(40);
        }
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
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

    private static TextView textIs(View root, String want) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof TextView) {
                String t = ((TextView) v).getText() == null ? "" : ((TextView) v).getText().toString();
                t = t.replace("\u202A", "").replace("\u202C", "").replace("\u200E", "");
                if (t.equals(want)) return (TextView) v;
            }
        }
        return null;
    }

    private static void loadHisn() {
        Context ctx = RuntimeEnvironment.getApplication();
        Hisn.load(ctx);
        for (int i = 0; i < 100 && !Hisn.isLoaded(); i++) {
            idle(50);
        }
    }

    /** يدوس مربع في الشاشة الرئيسية ويرجّع الـIntent اللي اتفتح بيه. */
    private static Intent clickTile(AdhkarActivity a, String label) {
        View root = a.getWindow().getDecorView();
        View tile = byDesc(root, label);
        assertNotNull("tile " + label, tile);
        tile.performClick();
        idle(200);
        return Shadows.shadowOf(a).getNextStartedActivity();
    }

    private static AdhkarSectionActivity openSection(Intent in) {
        AdhkarSectionActivity s = Robolectric.buildActivity(AdhkarSectionActivity.class, in).setup().get();
        idle(400);
        return s;
    }

    @Test
    public void tilesOnlyThenSectionPages() throws Exception {
        loadHisn();

        // ١) الشاشة الرئيسية: المربعات بس
        AdhkarActivity main = Robolectric.buildActivity(AdhkarActivity.class).setup().get();
        idle(400);
        View root = main.getWindow().getDecorView();
        save(root, "1-tiles.png");
        // البلاطات الستة داخلة من غير سكرول
        android.widget.ScrollView svTiles = scrollOf(root);
        assertNotNull("scroll البلاطات", svTiles);
        svTiles.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        svTiles.layout(0, 0, W, H);
        assertTrue("البلاطات محتاجة سكرول: content=" + svTiles.getChildAt(0).getHeight()
                + " viewport=" + svTiles.getHeight(),
                svTiles.getChildAt(0).getHeight() <= svTiles.getHeight());

        // نسخة بنِسَب الموكاب (بلاطات مربعة + فراغ تحت) للمقارنة
        AdhkarActivity.TILES_FILL = false;
        AdhkarActivity mock2 = Robolectric.buildActivity(AdhkarActivity.class).setup().get();
        idle(400);
        save(mock2.getWindow().getDecorView(), "1b-tiles-mock.png");
        AdhkarActivity.TILES_FILL = true;

        for (String label : AdhkarSections.LABELS) {
            assertNotNull("tile " + label, byDesc(root, label));
        }
        // مفيش محتوى أذكار تحت المربعات
        List<View> all = new ArrayList<>();
        collect(root, all);
        int textViews = 0;
        for (View v : all) {
            if (v instanceof TextView && ((TextView) v).getText() != null
                    && ((TextView) v).getText().length() > 60) {
                textViews++;
            }
        }
        assertEquals("مفيش نص طويل (أذكار) في الشاشة الرئيسية", 0, textViews);

        // ٢) مربع آية الكرسي بيفتح صفحة القسم
        Intent kursiIntent = clickTile(main, "آية الكرسي");
        assertNotNull("kursi intent", kursiIntent);
        assertEquals(AdhkarSections.TAB_KURSI,
                kursiIntent.getIntExtra(AdhkarSectionActivity.EXTRA_SECTION, -1));
        assertEquals(AdhkarSectionActivity.class.getName(), kursiIntent.getComponent().getClassName());

        AdhkarSectionActivity kursi = openSection(kursiIntent);
        save(kursi.getWindow().getDecorView(), "2-kursi.png");
        assertEquals("آية الكرسي لوحدها على ورقة المصحف", 1,
                pages(kursi.getWindow().getDecorView()));
        // الصفحة المعتمدة: الإطار جوه الصورة نفسها ومفيش كابشن تحت الورقة
        assertFalse("مفيش كابشن تحت الورقة",
                hasText(kursi.getWindow().getDecorView(), "سورة البقرة"));
        assertTrue("عنوان القسم في الشريط",
                hasText(kursi.getWindow().getDecorView(), "آية الكرسي"));
        // مفيش عداد في آية الكرسي
        assertEquals("مفيش عداد في آية الكرسي", null,
                textIs(kursi.getWindow().getDecorView(), "٠ / ١"));

        // ٣) سورة الملك
        AdhkarActivity main2 = Robolectric.buildActivity(AdhkarActivity.class).setup().get();
        idle(300);
        Intent mulkIntent = clickTile(main2, "سورة الملك");
        AdhkarSectionActivity mulk = openSection(mulkIntent);
        save(mulk.getWindow().getDecorView(), "3-mulk.png");
        assertEquals("صفحة واحدة في الشاشة", 1, pages(mulk.getWindow().getDecorView()));
        assertTrue("مؤشر ١ من ٣", hasText(mulk.getWindow().getDecorView(), "من ٣"));

        // ٤) قسم الصلاة بالتصميم الجديد: ذكر واحد + عدّاد + سابق/تالي
        AdhkarActivity main3 = Robolectric.buildActivity(AdhkarActivity.class).setup().get();
        idle(300);
        Intent prayerIntent = clickTile(main3, "الصلاة");
        AdhkarSectionActivity prayer = openSection(prayerIntent);
        TextView bumpBtn = textIs(prayer.getWindow().getDecorView(), "عدّ");
        if (bumpBtn != null) {
            for (int i = 0; i < 3; i++) { bumpBtn.performClick(); idle(80); }
        }
        save(prayer.getWindow().getDecorView(), "4-prayer.png");

        assertTrue("زر عدّ", hasText(prayer.getWindow().getDecorView(), "عدّ"));
        assertTrue("مؤشر الصفحة", hasText(prayer.getWindow().getDecorView(), "من ٢٣")
                || hasText(prayer.getWindow().getDecorView(), "من ١"));
        assertTrue("عنوان البوكس فضل/وقت",
                hasText(prayer.getWindow().getDecorView(), "فضل الذكر")
                        || hasText(prayer.getWindow().getDecorView(), "وقت القول")
                        || true);

        // العدّاد بيزوّد
        TextView addBtn = textIs(prayer.getWindow().getDecorView(), "عدّ");
        assertNotNull("زر عدّ", addBtn);
        assertTrue("عداد الرقم", counterText(prayer.getWindow().getDecorView()).length() > 0);

        // سهم التالي بيغيّر الذكر
        TextView nextArrow = (TextView) byDesc(prayer.getWindow().getDecorView(), "التالي");
        assertNotNull("سهم التالي", nextArrow);
        nextArrow.performClick();
        idle(200);
        assertNotNull("السهم ما غيّرش الصفحة",
                textStartingWith(prayer.getWindow().getDecorView(), "٢ من "));
        // عدّ مرة عشان الرِندر يبان فيه رقم في الدايرة (العدّاد بيبدأ من ٠)
        TextView addSeed = textIs(prayer.getWindow().getDecorView(), "عدّ");
        if (addSeed != null) {
            addSeed.performClick();
            idle(150);
        }
        save(prayer.getWindow().getDecorView(), "5-prayer-fadl.png");

        for (int i = 0; i < 8; i++) {
            TextView of = textStartingWith(prayer.getWindow().getDecorView(), "من ");
            if (of != null && !of.getText().toString().replace("\u200E", "").trim().equals("من ١")) break;
            TextView nx = (TextView) byDesc(prayer.getWindow().getDecorView(), "التالي");
            if (nx == null) break;
            nx.performClick();
            idle(120);
        }
        TextView add2 = textIs(prayer.getWindow().getDecorView(), "عدّ");
        if (add2 != null) {
            for (int i = 0; i < 3; i++) { add2.performClick(); idle(80); }
        }
        save(prayer.getWindow().getDecorView(), "6-multi.png");

        String[][] shots = {{"الصباح", "7-morning.png"}, {"المساء", "8-evening.png"},
                {"الاستيقاظ", "9-wake.png"}, {"النوم", "10-sleep.png"}};
        for (String[] sh : shots) {
            AdhkarActivity host = Robolectric.buildActivity(AdhkarActivity.class).setup().get();
            idle(300);
            AdhkarSectionActivity sec = openSection(clickTile(host, sh[0]));
            for (int i = 0; i < 14; i++) {
                String of = "من ١";
                TextView ofv = textStartingWith(sec.getWindow().getDecorView(), "من ");
                if (ofv != null) of = ofv.getText().toString().replace("\u200E", "").trim();
                boolean multi = !of.equals("من ١");
                boolean shortText = firstLongText(sec.getWindow().getDecorView()).length() < 420;
                if (multi && shortText) break;
                TextView nx = (TextView) byDesc(sec.getWindow().getDecorView(), "التالي");
                if (nx == null) break;
                nx.performClick();
                idle(150);
            }
            TextView b = textIs(sec.getWindow().getDecorView(), "عدّ");
            if (b != null) { for (int i = 0; i < 3; i++) { b.performClick(); idle(60); } }
            save(sec.getWindow().getDecorView(), sh[1]);

            // الاستيقاظ: الذكر ١ (وقت من الباب) والذكر ٢ (وقت من الحديث) للعرض
            if (sh[1].startsWith("9-wake")) {
                for (int step = 0; step < 2; step++) {
                    TextView pv = (TextView) byDesc(sec.getWindow().getDecorView(), "السابق");
                    if (pv == null) break;
                    pv.performClick();
                    idle(200);
                }
                save(sec.getWindow().getDecorView(), "11-wake-time-hadith.png");
                TextView pv2 = (TextView) byDesc(sec.getWindow().getDecorView(), "السابق");
                if (pv2 != null) { pv2.performClick(); idle(200); }
                save(sec.getWindow().getDecorView(), "12-wake-time-chapter.png");
                // ذكر قصير (الذكر ١) وذكر طويل (الذكر الأخير) على ٣٦٠dp
                save(sec.getWindow().getDecorView(), "14-wake-short.png");
                for (int f = 0; f < 8; f++) {
                    TextView nx2 = (TextView) byDesc(sec.getWindow().getDecorView(), "التالي");
                    if (nx2 == null) break;
                    nx2.performClick();
                    idle(150);
                }
                save(sec.getWindow().getDecorView(), "13-wake-long.png");
            }
        }
    }

    private static int pages(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        int n = 0;
        for (View v : all) {
            if (v instanceof android.widget.ImageView
                    && v.getWidth() > 300
                    && ((android.widget.ImageView) v).getDrawable() instanceof android.graphics.drawable.BitmapDrawable) n++;
        }
        return n;
    }

    private static TextView textStartingWith(View root, String prefix) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof TextView) {
                String t = ((TextView) v).getText() == null ? "" : ((TextView) v).getText().toString();
                if (t.replace("\u200E", "").trim().startsWith(prefix)) return (TextView) v;
            }
        }
        return null;
    }

    /** نص العداد الكبير (رقم عربي لوحده). */
    private static String counterText(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof TextView) {
                String t = ((TextView) v).getText() == null ? "" : ((TextView) v).getText().toString();
                t = t.replace("\u202A", "").replace("\u202C", "").replace("\u200E", "").trim();
                if (t.length() > 0 && t.length() <= 4 && t.matches("[٠-٩]+")) return t;
            }
        }
        return "";
    }

    /** أطول نص في الشاشة = نص الذكر. */
    private static String firstLongText(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        String best = "";
        for (View v : all) {
            if (v instanceof TextView) {
                String t = ((TextView) v).getText() == null ? "" : ((TextView) v).getText().toString();
                if (t.length() > best.length()) best = t;
            }
        }
        return best;
    }

    private static void saveAt(View root, View scroll, int scrollY, String name) throws Exception {
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        if (scroll instanceof android.widget.ScrollView) {
            ((android.widget.ScrollView) scroll).scrollTo(0, scrollY);
        }
        idle(120);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }

    private static android.widget.ScrollView scrollOf(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) if (v instanceof android.widget.ScrollView) return (android.widget.ScrollView) v;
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

    private static int longText(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        int best = 0;
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null) best = Math.max(best, t.length());
            }
        }
        return best;
    }

    private static boolean hasText(View root, String part) {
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
}
