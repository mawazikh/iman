package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** صوت المؤذن المختار: «جاهز» لازم يعني ملف حقيقي، مش مجرد اسم ملف موجود. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AdhanReadinessTest {

    private static java.io.File dir(Context c) {
        return new java.io.File(c.getFilesDir(), "adhan");
    }

    @Test
    public void truncatedDownloadIsNotReady() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        AdhanCatalog.Adhan a = AdhanCatalog.find(ctx, "naji");
        new Prefs(ctx).setAdhanIdShared(a.id);
        java.io.File dir = dir(ctx);
        if (!dir.exists()) dir.mkdirs();
        java.io.File f = new java.io.File(dir, a.adhanFile + ".mp3");
        java.io.FileOutputStream out = new java.io.FileOutputStream(f);
        out.write(new byte[]{0x49, 0x44, 0x33, 0, 0, 0});   // هيدر وبس — تنزيل مقطوع
        out.close();

        assertNull("ملف مقطوع مايتحسبش جاهز", AdhanCatalog.localFile(ctx, a.adhanFile));
        assertNotEquals("ومش جاهز في فحص الصلاة", AdhanReadiness.READY,
                AdhanReadiness.state(ctx, PrayerTimes.FAJR));
    }

    @Test
    public void validMp3IsReady() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        AdhanCatalog.Adhan a = AdhanCatalog.find(ctx, "naji");
        new Prefs(ctx).setAdhanIdShared(a.id);
        java.io.File f = AdhanPreviewTest.writeFakeMp3(dir(ctx), a.adhanFile + ".mp3");
        assertTrue(f.exists());
        assertTrue("ملف سليم لازم يبقى جاهز", AdhanCatalog.localFile(ctx, a.adhanFile) != null);
        assertEquals(AdhanReadiness.READY, AdhanReadiness.state(ctx, PrayerTimes.FAJR));
    }

    @Test
    public void bundledMuezzinIsAlwaysReady() {
        Context ctx = RuntimeEnvironment.getApplication();
        new Prefs(ctx).setAdhanIdShared("alafasy_hejaz2010");
        assertEquals(AdhanReadiness.READY, AdhanReadiness.state(ctx, PrayerTimes.DHUHR));
    }

    @Test
    public void defaultChoiceIsReady() {
        Context ctx = RuntimeEnvironment.getApplication();
        new Prefs(ctx).setAdhanIdShared(AdhanCatalog.DEFAULT_ID);
        assertEquals(AdhanReadiness.READY, AdhanReadiness.state(ctx, PrayerTimes.ASR));
    }
}
