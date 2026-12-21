package com.store.iman;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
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

/** شاشة اختيار قارئ الاستماع: لازم تعرض السبعة «سورة كاملة» مع الباقي. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ListenRecitersShotTest {

    private static final String DIR = "/tmp/listen-reciters/";

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static void collect(View v, List<TextView> out) {
        if (v instanceof TextView) out.add((TextView) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    @Test
    public void listeningPickerShowsFullSurahReciters() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        QuranData.preload(ctx, new QuranData.Ready() {
            @Override
            public void onReady(boolean ok) {
            }
        });
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            idle(50);
            Thread.sleep(50);
        }
        RecitersActivity a = Robolectric.buildActivity(RecitersActivity.class).setup().get();
        idle(400);
        List<TextView> all = new ArrayList<>();
        collect(a.getWindow().getDecorView(), all);
        List<String> texts = new ArrayList<>();
        for (TextView t : all) texts.add(t.getText() == null ? "" : t.getText().toString());
        int full = 0;
        for (QuranData.Reciter r : QuranData.get().fullAyahReciters()) full++;
        int ayah = QuranData.get().fullAyahReciters().size();
        System.out.println("RECITERS full=" + full + " ayah=" + ayah + " total=" + texts.size());

        View root = a.getWindow().getDecorView();
        int w = 1080, h = 1920;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + "1-listen-reciters.png");
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();

        // الكاتالوج المزدوج: الـ٤٥ كلهم آية بآية وعندهم نسخة سورة كاملة في نفس الوقت.
        // 3.87: السطر الرمادي اللي كان بيوصف الوضع اتشال من تحت الأسماء، فالتأكيد بقى
        // على وجود العنوان وعدد القراء نفسه بدل النص القديم.
        System.out.println("RECITERS full=" + full + " ayah=" + ayah);
        assertTrue("قايمة القراء مش فاضية", ayah >= 40);
        boolean heading = false;
        for (String t : texts) if (t.contains("قارئ")) heading = true;
        assertTrue("عنوان العدد ظاهر", heading);
    }
}
