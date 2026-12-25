package com.store.iman;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * التفسير في مكوّن واحد يستخدمه المصحف (وضع المفسر) وأي شاشة تانية.
 * مفيش نسختين من قراءة الملف ولا من اسم السورة.
 */
public final class TafsirData {

    private static final String ASSET = "tafsir_saddi.json";

    private static JSONObject cache;
    private static java.util.Map<Integer, String> names;

    private TafsirData() {
    }

    public static synchronized JSONObject all(Context c) {
        if (cache == null && c != null) {
            try {
                InputStream in = c.getApplicationContext().getAssets().open(ASSET);
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                in.close();
                cache = new JSONObject(new String(bo.toByteArray(), "UTF-8"));
            } catch (Throwable t) {
                cache = new JSONObject();
            }
        }
        return cache;
    }

    /** نص الآية والتفسير مع بعض، أو null لو الآية مش موجودة في النسخة. */
    public static JSONObject of(Context c, int surah, int ayah) {
        JSONObject o = all(c);
        return o == null ? null : o.optJSONObject(surah + ":" + ayah);
    }

    public static String tafsirOf(Context c, int surah, int ayah) {
        JSONObject o = of(c, surah, ayah);
        if (o == null) return null;
        String t = o.optString("tafsir");
        return t == null || t.trim().isEmpty() ? null : t;
    }

    /** اسم السورة من ملف السور — مش محتاج QuranData تكون اتحمّلت. */
    public static synchronized String surahName(Context c, int n) {
        if (names == null && c != null) {
            names = new java.util.HashMap<Integer, String>();
            try {
                InputStream in = c.getApplicationContext().getAssets().open("quran/surahs.json");
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int r;
                while ((r = in.read(buf)) > 0) bo.write(buf, 0, r);
                in.close();
                JSONObject root = new JSONObject(new String(bo.toByteArray(), "UTF-8"));
                JSONArray arr = root.getJSONArray("surahs");
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject s = arr.getJSONObject(i);
                    names.put(s.optInt("n", s.optInt("number", i + 1)), s.optString("name"));
                }
            } catch (Throwable ignored) {
            }
        }
        String v = names == null ? null : names.get(n);
        return v == null ? ("سورة " + n) : v;
    }
}
