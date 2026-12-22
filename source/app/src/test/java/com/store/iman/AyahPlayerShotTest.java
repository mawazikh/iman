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
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * لقطة حقيقية من شاشة قراءة المصحف وشريط المشغّل ظاهر مع آية متظللة:
 * نفس الأكتيفيتي ونفس كود الرسم، من غير أي تعديل على التطبيق.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AyahPlayerShotTest {

    private static final String DIR = "/tmp/mushaf-shot/";

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void shot(Activity a, String name, int w, int h) throws Exception {
        View root = a.getWindow().getDecorView();
        for (int i = 0; i < 4; i++) {
            idle();
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, w, h);
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File(DIR);
        if (!dir.exists()) dir.mkdirs();
        File f = new File(dir, name + ".png");
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        System.out.println("SHOT " + f.getAbsolutePath());
    }

    @Test
    public void mushafWithPlayerAndLitAyah() throws Exception {
        QuranData.preload(RuntimeEnvironment.getApplication(), new QuranData.Ready() {
            @Override
            public void onReady(boolean ok) {
            }
        });
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            idle();
            Thread.sleep(50);
        }
        Intent i = new Intent(RuntimeEnvironment.getApplication(), MushafActivity.class)
                .putExtra(MushafActivity.EXTRA_PAGE, 526);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle();
        Field imgF = MushafActivity.class.getDeclaredField("img");
        imgF.setAccessible(true);
        MushafActivity.PageView img = (MushafActivity.PageView) imgF.get(a);
        assertNotNull("فيه PageView", img);
        for (int n = 0; n < 60; n++) {
            idle();
            if (img.getPage() != null) break;
            Thread.sleep(200);
        }
        Thread.sleep(400);
        idle();

        // حالة تشغيل حقيقية: نفس الحقول اللي الشاشة بتقرا منها.
        QuranData.Reciter rec = QuranData.get().reciter("Alafasy_128kbps");
        QuranPlaybackService.active = true;
        QuranPlaybackService.playing = true;
        QuranPlaybackService.surahNo = 53;
        QuranPlaybackService.ayahNo = 8;
        QuranPlaybackService.surahName = rec != null ? "النجم" : "النجم";
        QuranPlaybackService.reciterName = rec != null ? rec.name : "مشاري راشد العفاسي";

        Method upd = MushafActivity.class.getDeclaredMethod("updateHighlight");
        upd.setAccessible(true);
        upd.invoke(a);
        Method ref = MushafActivity.class.getDeclaredMethod("refreshPlayer");
        ref.setAccessible(true);
        ref.invoke(a);
        idle();
        Thread.sleep(300);
        idle();
        shot(a, "mushaf-player-53-8", 1080, 1920);
        QuranPlaybackService.active = false;
        QuranPlaybackService.playing = false;
        a.finish();
    }
}
