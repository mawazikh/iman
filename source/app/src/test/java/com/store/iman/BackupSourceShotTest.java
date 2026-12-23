package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.net.Uri;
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
import org.robolectric.shadows.ShadowMediaPlayer;
import org.robolectric.shadows.util.DataSource;

import java.io.File;
import java.io.FileOutputStream;

/**
 * لقطة حقيقية من شاشة السجل بعد محاكاة فشل المصدر الأساسي: السطر بيقول السورة والآية
 * والقارئ وسبب الفشل واسم المصدر البديل اللي اشتغل — من جوه التطبيق، من غير أي رسم.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class BackupSourceShotTest {

    private static final String DIR = "/tmp/backup-test/";

    private static Context ctx() {
        return RuntimeEnvironment.getApplication();
    }

    private static void idle(int rounds) throws Exception {
        for (int i = 0; i < rounds; i++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(30);
        }
    }

    @Test
    public void logShowsPrimaryFailureAndBackup() throws Exception {
        QuranData.preload(ctx(), null);
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) idle(1);
        assertTrue("الكاتالوج لازم يتحمّل", QuranData.get().isLoaded());
        QuranData d = QuranData.get();
        QuranData.Reciter rec = d.reciter("Alafasy_128kbps");
        String primary = d.audioUrl(rec, 53, 8);
        String backup1 = d.backupUrl(rec, 53, 8, 0, false);
        assertNotNull(backup1);
        ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(ctx(), Uri.parse(backup1)),
                new ShadowMediaPlayer.MediaInfo(1000, 0));

        QuranPlaybackService.FAIL_URLS_FOR_TEST.add(primary);
        Intent i = new Intent(ctx(), QuranPlaybackService.class)
                .setAction(QuranPlaybackService.ACTION_PLAY)
                .putExtra("surah", 53)
                .putExtra("ayah", 8)
                .putExtra("end_surah", 53)
                .putExtra("end_ayah", 8)
                .putExtra("reciter", "Alafasy_128kbps");
        org.robolectric.android.controller.ServiceController<QuranPlaybackService> ctl =
                Robolectric.buildService(QuranPlaybackService.class, i).create();
        QuranPlaybackService svc = ctl.startCommand(0, 0).get();
        idle(30);
        System.out.println("SHOT_FAILOVER urls0=" + svc.urlsForTest().get(0)
                + " ayah=" + QuranPlaybackService.ayahNo + " stats=" + SourceStats.summary());
        assertEquals("البديل اشتغل على نفس الآية", backup1, svc.urlsForTest().get(0));
        assertEquals(8, QuranPlaybackService.ayahNo);
        QuranPlaybackService.FAIL_URLS_FOR_TEST.clear();
        ctl.destroy();

        Activity a = Robolectric.buildActivity(AlarmLogActivity.class).setup().get();
        View root = a.getWindow().getDecorView();
        int w = 1080, h = 1920;
        for (int n = 0; n < 3; n++) {
            idle(1);
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, w, h);
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File(DIR);
        if (!dir.exists()) dir.mkdirs();
        File f = new File(dir, "backup-log.png");
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        System.out.println("SHOT " + f.getAbsolutePath());
        assertTrue("لقطة فيها محتوى", f.length() > 20000);
    }
}
