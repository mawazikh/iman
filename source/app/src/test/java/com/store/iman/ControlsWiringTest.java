package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowApplication;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.nio.file.Files;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * كل زرار في صف التحكم لازم ينفّذ فعلته هو: السابق للسابق، التالي للتالي،
 * والتشغيل بيشغّل والإيقاف بيوقف. واتجاه الأسهم في واجهة عربية (RTL) كمان.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class ControlsWiringTest {

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static void loadQuran(Context ctx) throws Exception {
        QuranData.preload(ctx, new QuranData.Ready() {
            @Override
            public void onReady(boolean ok) {
            }
        });
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            idle(50);
            Thread.sleep(50);
        }
        assertTrue("بيانات القرآن اتحمّلت", QuranData.get().isLoaded());
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static View byDesc(View root, String desc) {
        List<View> all = new ArrayList<View>();
        collect(root, all);
        for (View v : all) {
            CharSequence d = v.getContentDescription();
            if (d != null && desc.contentEquals(d)) return v;
        }
        return null;
    }

    private static View byText(View root, String text) {
        List<View> all = new ArrayList<View>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null && text.contentEquals(t)) return v;
            }
        }
        return null;
    }

    private static List<String> drainServices() {
        ShadowApplication sa = Shadows.shadowOf((Application) RuntimeEnvironment.getApplication());
        List<String> actions = new ArrayList<String>();
        Intent i;
        int guard = 0;
        while ((i = sa.getNextStartedService()) != null && guard++ < 50) {
            actions.add(i.getAction() == null ? "" : i.getAction());
        }
        return actions;
    }

    @Test
    public void playerControlsInvokeTheirOwnAction() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        loadQuran(ctx);
        QuranPlaybackService.active = true;
        QuranPlaybackService.playing = false;
        QuranPlayerActivity a = Robolectric.buildActivity(QuranPlayerActivity.class).setup().get();
        idle(600);
        View root = a.getWindow().getDecorView();

        View next = byDesc(root, "التالي");
        View prev = byDesc(root, "السابق");
        assertNotNull("زرار التالي موجود", next);
        assertNotNull("زرار السابق موجود", prev);

        drainServices();
        next.performClick();
        assertEquals("زرار التالي بيبعت أمر التالي", QuranPlaybackService.ACTION_NEXT,
                drainServices().get(0));

        prev.performClick();
        assertEquals("زرار السابق بيبعت أمر السابق", QuranPlaybackService.ACTION_PREV,
                drainServices().get(0));

        // وهو واقف: أيقونة تشغيل، ودوسة واحدة تبعت إيقاف مؤقت؟ لأ — تبعت تشغيل.
        View play = byDesc(root, "تشغيل");
        assertNotNull("زرار التشغيل موجود", play);
        drainServices();
        play.performClick();
        List<String> sent = drainServices();
        assertEquals("دوسة التشغيل بتبعت أمر واحد", 1, sent.size());
        assertEquals("دوسة التشغيل بتبعت «تشغيل/إيقاف» للخدمة", QuranPlaybackService.ACTION_TOGGLE,
                sent.get(0));

        // الخدمة بقت شغّالة: الأيقونة تتغيّر فورًا لـ«إيقاف»، والدوسة الجاية توقف.
        QuranPlaybackService.playing = true;
        idle(600);
        View pause = byDesc(root, "إيقاف مؤقت");
        assertNotNull("الأيقونة بقت «إيقاف مؤقت» والسورة شغّالة", pause);
        drainServices();
        pause.performClick();
        assertEquals("دوسة الإيقاف بتبعت أمر الإيقاف المؤقت", QuranPlaybackService.ACTION_TOGGLE,
                drainServices().get(0));

        save(root, "/tmp/controls/player.png");
    }

    private static void save(View root, String path) throws Exception {
        int w = 1080, h = 1920;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(w, h,
                android.graphics.Bitmap.Config.ARGB_8888);
        root.draw(new android.graphics.Canvas(bmp));
        File f = new File(path);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        java.io.FileOutputStream o = new java.io.FileOutputStream(f);
        bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o);
        o.close();
        assertTrue("لقطة فيها محتوى", f.length() > 20000);
    }

    @Test
    public void mushafPageControlsMoveTheRightWay() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        loadQuran(ctx);
        Intent i = new Intent(ctx, MushafActivity.class).putExtra(MushafActivity.EXTRA_PAGE, 221);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle(600);
        View root = a.getWindow().getDecorView();

        View next = byText(root, "التالية ‹");
        View prev = byText(root, "› السابقة");
        assertNotNull("زرار التالية موجود", next);
        assertNotNull("زرار السابقة موجود", prev);

        java.lang.reflect.Field pf = MushafActivity.class.getDeclaredField("page");
        pf.setAccessible(true);
        assertEquals(221, pf.getInt(a));

        next.performClick();
        idle(400);
        assertEquals("«التالية» بتقدّم صفحة", 222, pf.getInt(a));

        prev.performClick();
        idle(400);
        assertEquals("«السابقة» بترجّع صفحة", 221, pf.getInt(a));
    }

    /** في واجهة عربية السابق بيشاور لليمين والتالي بيشاور للشمال. */
    @Test
    public void arrowIconsPointTheRightWayForRtl() throws Exception {
        assertTrue("بار السهم الشمال في ic_media_prev على اليمين (x>12)",
                barX(read("ic_media_prev.xml")) > 12f);
        assertTrue("بار السهم في ic_media_next على الشمال (x<12)",
                barX(read("ic_media_next.xml")) < 12f);
    }

    private static String read(String name) throws Exception {
        File f = new File("src/main/res/drawable/" + name);
        assertTrue("ملف موجود: " + f.getAbsolutePath(), f.isFile());
        return new String(Files.readAllBytes(f.toPath()), "UTF-8");
    }

    /** أول نقطة في أول مسار = بداية شريط السهم. */
    private static float barX(String xml) {
        int k = xml.indexOf("pathData=\"M");
        String rest = xml.substring(k + 11);
        String num = rest.substring(0, rest.indexOf(','));
        return Float.parseFloat(num);
    }
}
