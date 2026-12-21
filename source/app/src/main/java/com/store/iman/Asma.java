package com.store.iman;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * أسماء الله الحسنى التسعة والتسعون ومعانيها، من «المقصد الأسنى» للغزالي
 * (res/raw/asma.json). الشرح مقتبس حرفيًا من الكتاب، ومفيش أي تأليف.
 */
public class Asma {

    public static class Name {
        public final int number;
        public final String name;
        public final String meaning;

        Name(int number, String name, String meaning) {
            this.number = number;
            this.name = name;
            this.meaning = meaning;
        }
    }

    /** بيانات المصدر والتنبيه اللي بيتعرضوا أعلى الشاشة. */
    public static class Source {
        public final String title, author, section, url, note;

        Source(String title, String author, String section, String url, String note) {
            this.title = title;
            this.author = author;
            this.section = section;
            this.url = url;
            this.note = note;
        }
    }

    private static List<Name> sNames = null;
    private static Source sSource = null;

    public static synchronized void load(Context context) {
        if (sNames != null || context == null) return;
        try {
            InputStream in = context.getResources().openRawResource(R.raw.asma);
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int n;
            while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
            in.close();

            JSONObject root = new JSONObject(new String(buf.toByteArray(), "UTF-8"));
            JSONObject src = root.optJSONObject("source");
            sSource = src == null ? null : new Source(
                    src.optString("title", ""),
                    src.optString("author", ""),
                    src.optString("section", ""),
                    src.optString("url", ""),
                    src.optString("note", ""));

            JSONArray arr = root.optJSONArray("names");
            List<Name> out = new ArrayList<>();
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    String name = o.optString("name", "");
                    String meaning = o.optString("meaning", "");
                    if (name.length() == 0) continue;
                    out.add(new Name(o.optInt("number", i + 1), name, meaning));
                }
            }
            sNames = out;
        } catch (Throwable ignored) {
            // ملف مش مقروء: الشاشة بتوري رسالة بدل ما تقع
            sNames = new ArrayList<>();
            sSource = null;
        }
    }

    public static List<Name> names() {
        return sNames == null ? new ArrayList<Name>() : sNames;
    }

    public static Source source() {
        return sSource;
    }

    public static boolean isLoaded() {
        return sNames != null && !sNames.isEmpty();
    }
}
