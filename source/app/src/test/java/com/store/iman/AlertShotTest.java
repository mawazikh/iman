package com.store.iman;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** لقطات حقيقية لشاشة التنبيه كاملة (خلفية + كتابة) بترسم من الكود نفسه. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AlertShotTest {

    private static final String DIR = "/tmp/alert-shots/";

    @After
    public void clearBitmapCaches() {
        try {
            java.lang.reflect.Field f = AdhanAlertActivity.class.getDeclaredField("BACKDROP_CACHE");
            f.setAccessible(true);
            Object cache = f.get(null);
            if (cache instanceof java.util.Map) ((java.util.Map) cache).clear();
        } catch (Throwable ignored) {
        }
        System.gc();
    }

    private static void shot(Activity a, String name, int w, int h) throws Exception {
        View root = a.getWindow().getDecorView();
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

    private AdhanAlertActivity open(String kind, int prayer) {
        Context ctx = RuntimeEnvironment.getApplication();
        Intent intent = AdhanAlertActivity.intent(ctx, kind, prayer, 1700000000000L);
        return Robolectric.buildActivity(AdhanAlertActivity.class, intent).setup().get();
    }

    private void render(String kind, int prayer, String name) throws Exception {
        shot(open(kind, prayer), name, 1080, 1920);
        clearBitmapCaches();
    }

    @Test public void fajr() throws Exception { render(Notifications.KIND_ADHAN, PrayerTimes.FAJR, "alert-fajr.png"); }
    @Test public void dhuhr() throws Exception { render(Notifications.KIND_ADHAN, PrayerTimes.DHUHR, "alert-dhuhr.png"); }
    @Test public void asr() throws Exception { render(Notifications.KIND_ADHAN, PrayerTimes.ASR, "alert-asr.png"); }
    @Test public void maghrib() throws Exception { render(Notifications.KIND_ADHAN, PrayerTimes.MAGHRIB, "alert-maghrib.png"); }
    @Test public void isha() throws Exception { render(Notifications.KIND_ADHAN, PrayerTimes.ISHA, "alert-isha.png"); }
    @Test public void sunrise() throws Exception { render(Notifications.KIND_SUNRISE, PrayerTimes.SUNRISE, "alert-sunrise.png"); }
    @Test public void suhoor() throws Exception { render(Notifications.KIND_SUHOOR, PrayerTimes.FAJR, "alert-suhoor.png"); }
    @Test public void iqamaMaghrib() throws Exception { render(Notifications.KIND_IQAMA, PrayerTimes.MAGHRIB, "alert-iqama-maghrib.png"); }
    @Test public void iqamaFajr() throws Exception { render(Notifications.KIND_IQAMA, PrayerTimes.FAJR, "alert-iqama-fajr.png"); }
    @Test public void iqamaDhuhr() throws Exception { render(Notifications.KIND_IQAMA, PrayerTimes.DHUHR, "alert-iqama-dhuhr.png"); }
    @Test public void iqamaAsr() throws Exception { render(Notifications.KIND_IQAMA, PrayerTimes.ASR, "alert-iqama-asr.png"); }
    @Test public void iqamaIsha() throws Exception { render(Notifications.KIND_IQAMA, PrayerTimes.ISHA, "alert-iqama-isha.png"); }
}
