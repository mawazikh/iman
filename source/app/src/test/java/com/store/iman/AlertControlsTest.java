package com.store.iman;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.SeekBar;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * شاشة الأذان: لمس الشاشة مايوقفش الصوت، مفيش أي widget للصوت، وزرار الصوت بيتستهلك
 * وبيوقف الأذان من غير ما يعدّل مستوى أي مسار.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AlertControlsTest {

    private AdhanAlertActivity open() {
        Context ctx = RuntimeEnvironment.getApplication();
        Intent intent = AdhanAlertActivity.intent(ctx, Notifications.KIND_ADHAN, PrayerTimes.ASR, 1700000000000L);
        return Robolectric.buildActivity(AdhanAlertActivity.class, intent).setup().get();
    }

    /** بيفرّغ أي خدمات اتبعتت قبل اللحظة دي، وبعدها يقولنا هل اتبعت ACTION_STOP. */
    private boolean stopSent(Context ctx) {
        boolean stop = false;
        Intent i;
        while ((i = Shadows.shadowOf((android.app.Application) ctx).getNextStartedService()) != null) {
            if (AlertService.ACTION_STOP.equals(i.getAction())) stop = true;
        }
        return stop;
    }

    @Test
    public void touchingTheScreenDoesNotStopTheAdhan() {
        Context ctx = RuntimeEnvironment.getApplication();
        AdhanAlertActivity a = open();
        stopSent(ctx); // تنظيف اللي اتبعت أثناء الفتح

        View root = a.getWindow().getDecorView();
        long t = android.os.SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, 100f, 120f, 0);
        MotionEvent up = MotionEvent.obtain(t, t + 40, MotionEvent.ACTION_UP, 100f, 120f, 0);
        root.dispatchTouchEvent(down);
        root.dispatchTouchEvent(up);
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        down.recycle();
        up.recycle();

        assertFalse("لمسة الشاشة مايوقفش الأذان", a.isFinishing());
        assertFalse("لمسة الشاشة مابتبعتش أمر إيقاف", stopSent(ctx));
    }

    @Test
    public void alertScreenHasNoVolumeWidget() {
        AdhanAlertActivity a = open();
        String found = scan(a.getWindow().getDecorView());
        assertTrue("مفيش أي widget صوت في شاشة الأذان: " + found, found.isEmpty());
    }

    private static String scan(View v) {
        if (v instanceof SeekBar) return "SeekBar";
        if (v instanceof TextView) {
            String s = String.valueOf(((TextView) v).getText());
            if (s.contains("الصوت") || s.contains("مستوى")) return "نص صوت: " + s;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                String r = scan(g.getChildAt(i));
                if (!r.isEmpty()) return r;
            }
        }
        return "";
    }

    @Test
    public void volumeKeyIsConsumedAndStopsTheAdhan() {
        Context ctx = RuntimeEnvironment.getApplication();
        AdhanAlertActivity a = open();
        stopSent(ctx);

        long t = android.os.SystemClock.uptimeMillis();
        KeyEvent k = new KeyEvent(t, t, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_UP, 0);
        boolean handled = a.dispatchKeyEvent(k);

        assertTrue("زرار الصوت لازم يتستهلك عشان النظام مايعدّلش المستوى", handled);
        assertTrue("زرار الصوت بيوقف الأذان", a.isFinishing());
        assertTrue("بيتبعت أمر إيقاف للخدمة", stopSent(ctx));
    }

    @Test
    public void mainSourcesNeverTouchTheStreamVolume() throws Exception {
        File dir = new File("src/main/java");
        if (!dir.isDirectory()) dir = new File("app/src/main/java");
        assertTrue("مفيش مجلد السورس", dir.isDirectory());
        StringBuilder hits = new StringBuilder();
        walk(dir, hits);
        String bad = hits.toString();
        assertFalse("ممنوع setStreamVolume/adjustStreamVolume/setVolumeControlStream: " + bad, bad.contains("setStreamVolume"));
        assertFalse("ممنوع adjustStreamVolume: " + bad, bad.contains("adjustStreamVolume"));
        assertFalse("ممنوع setVolumeControlStream: " + bad, bad.contains("setVolumeControlStream"));
    }

    private static void walk(File f, StringBuilder hits) throws Exception {
        File[] kids = f.listFiles();
        if (kids == null) return;
        for (File k : kids) {
            if (k.isDirectory()) {
                walk(k, hits);
            } else if (k.getName().endsWith(".java")) {
                String s = new String(Files.readAllBytes(k.toPath()), StandardCharsets.UTF_8);
                if (s.contains("setStreamVolume") || s.contains("adjustStreamVolume")
                        || s.contains("setVolumeControlStream")) {
                    hits.append(k.getPath()).append(' ');
                }
            }
        }
    }
}
