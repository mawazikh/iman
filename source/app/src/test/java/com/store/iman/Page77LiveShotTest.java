package com.store.iman;

import static org.junit.Assert.assertNotNull;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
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
import java.io.FileWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * لقطة من الشاشة الحقيقية: نشاط المصحف نفسه، صفحة ٧٧، بعد الدوس على زرار
 * «شاشة كاملة» (اللي بقى بيفعّل وضع النص فقط)، وتظليل آية واحدة بس.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Page77LiveShotTest {

    private static final String DIR = "/tmp/p77-live/";
    private static final int W = 1080, H = 2400;
    private static final int PAGE = Integer.parseInt(System.getenv().getOrDefault("SHOT_PAGE", "77"));
    private static final int SURAH = Integer.parseInt(System.getenv().getOrDefault("SHOT_SURAH", "4"));
    private static final String AYAHS = System.getenv().getOrDefault("SHOT_AYAHS", "1");

    private static void mark(String s) {
        try {
            File f = new File(DIR + "progress.txt");
            File d = f.getParentFile();
            if (d != null && !d.exists()) d.mkdirs();
            FileWriter w = new FileWriter(f, true);
            w.write(System.currentTimeMillis() + " " + s + "\n");
            w.close();
        } catch (Throwable ignored) {
        }
    }

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static Object field(Activity a, String name) throws Exception {
        Field f = MushafActivity.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(a);
    }

    @Test
    public void liveFullscreenTextOnly() throws Exception {
        mark("start");
        for (String part : AYAHS.split(",")) {
            int ayah = Integer.parseInt(part.trim());
            QuranPlaybackService.active = true;
            QuranPlaybackService.playing = true;
            QuranPlaybackService.surahNo = SURAH;
            QuranPlaybackService.ayahNo = ayah;
            Intent i = new Intent(RuntimeEnvironment.getApplication(), MushafActivity.class);
            i.putExtra(MushafActivity.EXTRA_PAGE, PAGE);
            mark("build ayah " + ayah);
            Activity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
            mark("built");
            Field f = MushafActivity.class.getDeclaredField("img");
            f.setAccessible(true);
            MushafActivity.PageView img = (MushafActivity.PageView) f.get(a);
            for (int k = 0; k < 40 && img.getPage() == null; k++) {
                idle();
                if (img.getPage() == null) Thread.sleep(150);
            }
            mark("page=" + (img.getPage() != null));
            assertNotNull("صفحة ٧٧ اتحمّلت", img.getPage());

            // الزرار الحقيقي بتاع الشاشة الكاملة
            Method toggle = MushafActivity.class.getDeclaredMethod("toggleChrome");
            toggle.setAccessible(true);
            toggle.invoke(a);
            mark("toggled fsMode=" + field(a, "fsMode") + " chrome=" + field(a, "chromeHidden"));
            // toggleChrome بيبعت applyPageCrop في runnable، وطابور الروبوفيليك بيعلّق
            // لو فرّغناه. فبننادي القص مباشرة — نفس الدالة اللي الرابطة بتناديها.
            // الأول بنحط الشاشة على مقاسها النهائي (الأشرطة مخفية)، وبعدين بنقصّ،
            // وبعدين بنعيد التخطيط — نفس الترتيب اللي بيحصل في التطبيق الحقيقي.
            View root0 = a.getWindow().getDecorView();
            root0.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root0.layout(0, 0, W, H);
            Method crop = MushafActivity.class.getDeclaredMethod("applyPageCrop");
            crop.setAccessible(true);
            crop.invoke(a);
            Object ms = field(a, "marginSurah");
            Object mj = field(a, "marginJuz");
            Object mn = field(a, "marginNum");
            StringBuilder dbg = new StringBuilder();
            for (Object o : new Object[]{ms, mj, mn}) {
                if (o instanceof android.widget.TextView) {
                    android.widget.TextView tv = (android.widget.TextView) o;
                    android.view.ViewGroup.LayoutParams lp = tv.getLayoutParams();
                    dbg.append("[").append(tv.getText()).append(" vis=").append(tv.getVisibility())
                       .append(" w=").append(lp == null ? -1 : lp.width)
                       .append(" h=").append(lp == null ? -1 : lp.height)
                       .append(" top=").append(lp instanceof android.widget.FrameLayout.LayoutParams
                               ? ((android.widget.FrameLayout.LayoutParams) lp).topMargin : -9)
                       .append("]");
                } else dbg.append("[null]");
            }
            mark("cropped boxW=" + field(a,"shownBoxW") + " boxH=" + field(a,"shownBoxH") + " " + dbg);
            // مفيش idle() هنا: toggleChrome بيبعت runnable بيعيد جدولة نفسه، فتفريغ
            // الطابور بيلفّ للأبد. الرسم نفسه بيحسب الهندسة في onLayout/onDraw.
            Thread.sleep(150);
            mark("after toggle");

            View root = a.getWindow().getDecorView();
            // تخطيط بمقاس مختلف شوية الأول، وبعدين المقاس النهائي: القص بيغيّر
            // بارامترات الطبقة، والتخطيط لازم يتحسب من جديد فعلًا مش يفضل على القديم.
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H - 2, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H - 2);
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            // التخطيط بيرجّع الصفحة لحالة تانية (الصورة بتتحمّل من جديد)، فبنعيد القص
            // بعد التخطيط — في التطبيق الحقيقي ده بيحصل لوحده مع أول رسم.
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            StringBuilder geo = new StringBuilder();
            for (Object o : new Object[]{field(a,"marginSurah"), field(a,"marginJuz"), field(a,"marginNum")}) {
                if (o instanceof android.view.View) {
                    android.view.View v = (android.view.View) o;
                    String txt = (v instanceof android.widget.TextView)
                            ? String.valueOf(((android.widget.TextView) v).getText()) : "";
                    geo.append("[").append(v.getLeft()).append(",").append(v.getTop())
                       .append(" ").append(v.getWidth()).append("x").append(v.getHeight())
                       .append(" vis=").append(v.getVisibility())
                       .append(" shown=").append(v.isShown())
                       .append(" txt=").append(txt).append("]");
                }
            }
            mark("laid out boxW=" + field(a,"shownBoxW") + " boxH=" + field(a,"shownBoxH") + " " + geo);
            StringBuilder kids = new StringBuilder();
            Object pa = field(a, "pageAreaView");
            if (pa instanceof android.view.ViewGroup) {
                android.view.ViewGroup g = (android.view.ViewGroup) pa;
                for (int ci = 0; ci < g.getChildCount(); ci++) {
                    android.view.View ch = g.getChildAt(ci);
                    kids.append(ci).append(":").append(ch.getClass().getSimpleName())
                        .append("(").append(ch.getLeft()).append(",").append(ch.getTop())
                        .append(" ").append(ch.getWidth()).append("x").append(ch.getHeight())
                        .append(" v=").append(ch.getVisibility()).append(") ");
                }
            }
            mark("children " + kids);

            Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            root.draw(new Canvas(bmp));
            mark("drawn");
            File out = new File(DIR + "p" + PAGE + "-" + SURAH + "-" + ayah + ".png");
            FileOutputStream os = new FileOutputStream(out);
            bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
            os.close();
            mark("saved " + out.getAbsolutePath());
            a.finish();
            mark("finished " + ayah);
        }
        QuranPlaybackService.active = false;
        QuranPlaybackService.playing = false;
    }
}
