package com.store.iman;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * إيجاد الآية تحت الإصبع على صفحة المصحف.
 *
 * المستطيلات في الملف بتغطي سطور النص بس، والمسافات بين السطور والهوامش مش مغطّاة.
 * عشان كده الدوس بين سطرين كان بيرجّع «مفيش آية» والضغطة تتحوّل لتبديل الشريط بدل
 * ما تشغّل الآية. هنا: أول حاجة بحث دقيق، وبعدين أقرب آية لو الضغطة بين السطور.
 */
public final class AyahRects {

    /** أقصى مسافة (بنسبة من الصفحة) نقبلها عشان نعتبر الضغطة على السطر الأقرب. */
    private static final double MAX_SNAP = 0.10;

    private AyahRects() {
    }

    /** يرجّع {سورة، آية} للآية اللي تحت النقطة (0..1)، أو null لو مفيش حاجة قريبة. */
    public static int[] at(JSONObject pages, int page, float x, float y) {
        if (pages == null) return null;
        JSONObject pgObj = pages.optJSONObject(String.valueOf(page));
        if (pgObj == null) return null;

        int[] best = null;
        double bestDist = Double.MAX_VALUE;
        java.util.Iterator<String> it = pgObj.keys();
        while (it.hasNext()) {
            String k = it.next();
            JSONArray arr = pgObj.optJSONArray(k);
            if (arr == null) continue;
            int[] ayah = parseKey(k);
            if (ayah == null) continue;
            for (int i = 0; i < arr.length(); i++) {
                JSONArray r = arr.optJSONArray(i);
                if (r == null || r.length() < 4) continue;
                double x0 = r.optDouble(0), y0 = r.optDouble(1);
                double x1 = r.optDouble(2), y1 = r.optDouble(3);
                // دقيق: النقطة جوه المستطيل
                if (x >= x0 && x <= x1 && y >= y0 && y <= y1) return ayah;
                // أقرب: المسافة من النقطة لحدود المستطيل
                double dx = x < x0 ? x0 - x : (x > x1 ? x - x1 : 0);
                double dy = y < y0 ? y0 - y : (y > y1 ? y - y1 : 0);
                double d = Math.hypot(dx, dy);
                if (d < bestDist) {
                    bestDist = d;
                    best = ayah;
                }
            }
        }
        return bestDist <= MAX_SNAP ? best : null;
    }

    private static int[] parseKey(String k) {
        int c = k.indexOf(':');
        if (c <= 0) return null;
        try {
            return new int[]{Integer.parseInt(k.substring(0, c)), Integer.parseInt(k.substring(c + 1))};
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
