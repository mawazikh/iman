package com.store.iman;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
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

/**
 * لقطات حقيقية لشاشة القرآن: المربعين (قراءة + أيقونة التشغيل)، وحالة البحث.
 * الرسم بالبكسل من الكود نفسه، مش موك.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class QuranHomeShotTest {

    private static final String DIR = "/tmp/quran-home-shots/";

    private static void shot(Activity a, String name) throws Exception {
        View root = a.getWindow().getDecorView();
        int w = 1080;
        int h = 1920;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        root.draw(canvas);
        File f = new File(DIR + name);
        File dir = f.getParentFile();
        if (dir != null && !dir.exists()) dir.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        assertTrue("اللقطة لازم يبقى فيها محتوى", f.length() > 20000);
    }

    private static void collect(View v, Class<?> type, List<View> out) {
        if (type.isInstance(v)) out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), type, out);
        }
    }

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    @Test
    public void captureQuranHome() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        QuranData.preload(ctx, null);
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            idle(50);
        }
        QuranHomeActivity a = Robolectric.buildActivity(QuranHomeActivity.class).setup().get();
        idle(200);

        View root = a.getWindow().getDecorView();
        List<View> icons = new ArrayList<>();
        collect(root, ImageView.class, icons);
        List<View> texts = new ArrayList<>();
        collect(root, TextView.class, texts);

        // كلمة «استماع» تحت الأيقونة زي «قراءة» بالظبط.
        boolean hasListenLabel = false;
        StringBuilder dbg = new StringBuilder();
        for (View t : texts) {
            String s = ((TextView) t).getText() == null ? "" : ((TextView) t).getText().toString();
            dbg.append("[").append(s).append("]");
            if ("استماع".equals(s.trim())) hasListenLabel = true;
        }
        System.out.println("HOME_TEXTS=" + dbg);
        assertTrue("كلمة «استماع» تحت أيقونة المربع التاني", hasListenLabel);
        assertTrue("فيه أيقونات في الشاشة", !icons.isEmpty());

        shot(a, "1-quran-home.png");

        // البحث: نكتب «محمد» ونستنى النتيجة تظهر.
        List<View> edits = new ArrayList<>();
        collect(root, EditText.class, edits);
        assertTrue("فيه مربع بحث", !edits.isEmpty());
        EditText field = (EditText) edits.get(0);
        field.setText("محمد");

        // البحث بيشتغل على ثريد تاني (`scanner.execute`) ويرجّع بـ`ui.post`، فلازم
        // وقت حقيقي مش ساعة وهمية بس. بنستنى لحد ما السطور تظهر، بحد أقصى ١٠ ثواني.
        int resultRows = 0;
        long deadline = System.currentTimeMillis() + 10_000L;
        for (int i = 0; i < 400 && resultRows < 2 && System.currentTimeMillis() < deadline; i++) {
            idle(250);
            try { Thread.sleep(25L); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
            List<View> now = new ArrayList<>();
            collect(root, TextView.class, now);
            resultRows = 0;
            for (View t : now) {
                String s = ((TextView) t).getText() == null ? "" : ((TextView) t).getText().toString();
                if (s.contains("سورة ") && s.contains("آية")) resultRows++;
            }
        }
        System.out.println("SEARCH_ROWS=" + resultRows);
        shot(a, "2-quran-search.png");
        assertTrue("البحث ما رجّعش نتايج في ١٠ ثواني (SEARCH_ROWS=" + resultRows + ")",
                resultRows >= 2);
    }
}
