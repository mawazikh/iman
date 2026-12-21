package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.os.Looper;
import android.widget.ImageView;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * الشكل اللي التطبيق بيرسمه = اللي في الملف بالحرف: مستطيلات الآية الحالية بس،
 * بنفس العدد وبنفس الإحداثيات، ومفيش أي مستطيل لجارة ولا إزاحة.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class MushafRectsShapeTest {

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static Activity open(int page) {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, page);
        return Robolectric.buildActivity(MushafActivity.class, i).setup().get();
    }

    private static void waitForPage(Activity a) throws Exception {
        Field f = MushafActivity.class.getDeclaredField("img");
        f.setAccessible(true);
        MushafActivity.PageView img = (MushafActivity.PageView) f.get(a);
        for (int i = 0; i < 60; i++) {
            idle();
            Object d = img.getPage();
            if (d != null) return;
            Thread.sleep(200);
        }
        throw new AssertionError("الصفحة ماحملتش");
    }

    private static Object field(Activity a, String name) throws Exception {
        Field f = MushafActivity.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(a);
    }

    private static JSONArray fileRects(int page, String key) throws Exception {
        File f = new File("src/main/assets/mushaf_ayah_rects.json");
        if (!f.isFile()) f = new File("app/src/main/assets/mushaf_ayah_rects.json");
        assertTrue("ملف المستطيلات", f.isFile());
        JSONObject all = new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
        return all.getJSONObject(String.valueOf(page)).getJSONArray(key);
    }

    private void check(int page, int surah, int ayah) throws Exception {
        QuranPlaybackService.active = true;
        QuranPlaybackService.playing = true;
        QuranPlaybackService.surahNo = surah;
        QuranPlaybackService.ayahNo = ayah;
        Activity a = open(page);
        waitForPage(a);
        idle();
        float[][] drawn = (float[][]) field(a, "hlRects");
        JSONArray want = fileRects(page, surah + ":" + ayah);
        assertNotNull("فيه مستطيلات مرسومة", drawn);
        assertEquals("عدد المستطيلات المرسومة = عدد اللي في الملف (ص" + page + " " + surah + ":" + ayah + ")",
                want.length(), drawn.length);
        for (int i = 0; i < want.length(); i++) {
            JSONArray r = want.getJSONArray(i);
            for (int k = 0; k < 4; k++) {
                assertEquals("إحداثي " + k + " للمستطيل " + i,
                        r.getDouble(k), drawn[i][k], 0.0002);
            }
        }
        a.finish();
    }

    @Test
    public void page77Ayah1DrawsExactlyItsOwnRects() throws Exception {
        check(77, 4, 1);
    }

    @Test
    public void page104Ayah163DrawsExactlyItsOwnRects() throws Exception {
        check(104, 4, 163);
    }
}
