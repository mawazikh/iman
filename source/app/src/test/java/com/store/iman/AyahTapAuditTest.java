package com.store.iman;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * فحص الضغط على الآية: لكل صفحة من الـ٦٠٤، نجرّب نقاط كتير جوه مساحة النص
 * ونتأكد إن كل نقطة بترجّع آية — قبل الإصلاح كانت النقاط بين السطور بترجّع null.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class AyahTapAuditTest {

    private static JSONObject load() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        try (InputStream in = c.getAssets().open("mushaf_ayah_rects.json")) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) bo.write(b, 0, n);
            return new JSONObject(bo.toString("UTF-8"));
        }
    }

    /** بحث دقيق بس (السلوك القديم) — للمقارنة. */
    private static int[] exact(JSONObject pages, int page, float x, float y) {
        JSONObject pg = pages.optJSONObject(String.valueOf(page));
        if (pg == null) return null;
        java.util.Iterator<String> it = pg.keys();
        while (it.hasNext()) {
            String k = it.next();
            JSONArray arr = pg.optJSONArray(k);
            if (arr == null) continue;
            for (int i = 0; i < arr.length(); i++) {
                JSONArray r = arr.optJSONArray(i);
                if (r == null || r.length() < 4) continue;
                if (x >= r.optDouble(0) && x <= r.optDouble(2)
                        && y >= r.optDouble(1) && y <= r.optDouble(3)) {
                    String[] p = k.split(":");
                    return new int[]{Integer.parseInt(p[0]), Integer.parseInt(p[1])};
                }
            }
        }
        return null;
    }

    @Test
    public void everyTapOnTextFindsAnAyah() throws Exception {
        JSONObject pages = load();
        long total = 0, oldHit = 0, newHit = 0;
        List<String> failures = new ArrayList<>();
        List<String> gaps = new ArrayList<>();

        for (int page = 1; page <= 604; page++) {
            JSONObject pg = pages.optJSONObject(String.valueOf(page));
            assertNotNull("صفحة " + page + " بدون مستطيلات", pg);
            // حدود مساحة النص في الصفحة
            double minX = 1, maxX = 0, minY = 1, maxY = 0;
            java.util.Iterator<String> it = pg.keys();
            while (it.hasNext()) {
                JSONArray arr = pg.optJSONArray(it.next());
                for (int i = 0; i < arr.length(); i++) {
                    JSONArray r = arr.optJSONArray(i);
                    minX = Math.min(minX, r.optDouble(0));
                    maxX = Math.max(maxX, r.optDouble(2));
                    minY = Math.min(minY, r.optDouble(1));
                    maxY = Math.max(maxY, r.optDouble(3));
                }
            }
            // شبكة نقاط: ٤١ صف × ٣ أعمدة جوه مساحة النص
            for (int yi = 0; yi <= 40; yi++) {
                double y = minY + (maxY - minY) * yi / 40.0;
                for (int xi = 0; xi < 3; xi++) {
                    double x = minX + (maxX - minX) * (0.15 + 0.35 * xi);
                    total++;
                    if (exact(pages, page, (float) x, (float) y) != null) oldHit++;
                    if (AyahRects.at(pages, page, (float) x, (float) y) != null) newHit++;
                    else if (failures.size() < 10) failures.add(page + " x=" + x + " y=" + y);
                }
            }
            // الفجوات الرأسية بين السطور: نشوف أكبر فراغ
            java.util.List<double[]> lines = new ArrayList<>();
            it = pg.keys();
            while (it.hasNext()) {
                JSONArray arr = pg.optJSONArray(it.next());
                for (int i = 0; i < arr.length(); i++) {
                    JSONArray r = arr.optJSONArray(i);
                    lines.add(new double[]{r.optDouble(1), r.optDouble(3)});
                }
            }
            lines.sort((a, b) -> Double.compare(a[0], b[0]));
            double worst = 0;
            double lastBottom = -1;
            for (double[] l : lines) {
                if (lastBottom >= 0 && l[0] > lastBottom) worst = Math.max(worst, l[0] - lastBottom);
                lastBottom = Math.max(lastBottom, l[1]);
            }
            if (worst > 0.10 && gaps.size() < 10) gaps.add("صفحة " + page + " فراغ " + Math.round(worst * 100) + "%");
        }

        System.out.println("AYAH-TAP total=" + total + " exact_hit=" + oldHit
                + " (" + (100 * oldHit / total) + "%) with_snap=" + newHit
                + " (" + (100 * newHit / total) + "%)");
        System.out.println("AYAH-TAP big_gaps=" + gaps);
        assertTrue("نقاط مش لاقية آية: " + failures, failures.isEmpty());
    }
}
