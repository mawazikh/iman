package com.store.iman;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;

/** فهرس الفقه ونصوصه: الفهرس في fiqh_index.json، ونص كل باب في ملف مضغوط لوحده. */
public class FiqhData {

    public static class Topic {
        public String name;
        public String page;
        public String text;
        public List<String> subs = new ArrayList<String>();
    }

    public static class Chapter {
        public String name;
        public String page;
        public String text;
        public List<Topic> topics = new ArrayList<Topic>();
    }

    public static final String BOOK = "فقه السنة";
    public static final String AUTHOR = "السيد سابق";
    public static final String URL = "https://shamela.ws/book/9486";

    private static List<String> names;
    private static final List<Chapter> cache = new ArrayList<Chapter>();
    private static final int CACHE_SIZE = 3;

    /** أسماء الأبواب وعدد مواضيعها، من غير تحميل أي نص. */
    public static synchronized List<String[]> index(Context c) {
        if (names != null) return listCache;
        List<String[]> out = new ArrayList<String[]>();
        try {
            JSONObject root = new JSONObject(readAsset(c, "fiqh/fiqh_index.json", false));
            JSONArray arr = root.getJSONArray("chapters");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                JSONArray t = o.optJSONArray("topics");
                out.add(new String[]{o.optString("name"), String.valueOf(t == null ? 0 : t.length())});
            }
        } catch (Throwable ignored) {
        }
        listCache = out;
        names = new ArrayList<String>();
        for (String[] r : out) names.add(r[0]);
        return out;
    }

    private static List<String[]> listCache;
    public static String lastError = "";

    /** تحميل باب كامل بنصوصه (lazy). */
    public static synchronized Chapter chapter(Context c, int index) {
        for (Chapter ch : cache) {
            if (ch != null && ch.name != null && index < index(c).size()
                    && ch.name.equals(index(c).get(index)[0])) return ch;
        }
        try {
            JSONObject o = new JSONObject(readAsset(c, String.format(java.util.Locale.US, "fiqh/ch_%02d.json.gz", index), true));
            Chapter ch = new Chapter();
            ch.name = o.optString("name");
            ch.page = o.optString("page");
            ch.text = o.optString("text", "");
            JSONArray arr = o.optJSONArray("topics");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject t = arr.getJSONObject(i);
                    Topic tp = new Topic();
                    tp.name = t.optString("name");
                    tp.page = t.optString("page");
                    tp.text = t.optString("text", "");
                    JSONArray s = t.optJSONArray("subs");
                    if (s != null) for (int k = 0; k < s.length(); k++) tp.subs.add(s.optString(k));
                    ch.topics.add(tp);
                }
            }
            cache.add(0, ch);
            while (cache.size() > CACHE_SIZE) cache.remove(cache.size() - 1);
            return ch;
        } catch (Throwable t) {
            lastError = t.toString();
            return null;
        }
    }

    private static String readAsset(Context c, String path, boolean gzip) throws Exception {
        InputStream raw;
        if (gzip && path.endsWith(".gz")) {
            // بعض أدوات البناء بتفك الـ.gz وتشيل الامتداد، فبنجرب الاتنين
            try {
                raw = c.getAssets().open(path.substring(0, path.length() - 3));
            } catch (Exception e) {
                raw = c.getAssets().open(path);
            }
        } else {
            raw = c.getAssets().open(path);
        }
        java.io.BufferedInputStream bin = new java.io.BufferedInputStream(raw);
        bin.mark(2);
        int b1 = bin.read();
        int b2 = bin.read();
        bin.reset();
        InputStream in = (gzip && b1 == 0x1f && b2 == 0x8b) ? new GZIPInputStream(bin) : bin;
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        byte[] chunk = new byte[8192];
        int n;
        while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
        in.close();
        return new String(buf.toByteArray(), "UTF-8");
    }
}
