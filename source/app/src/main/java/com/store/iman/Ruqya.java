package com.store.iman;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * الرقية الشرعية: آيات وأذكار وصفة الرقية، منقولة حرفيًا من القرآن ومن كتب السنة
 * المذكورة في كل نص، مع تخريج كل ذكر (res/raw/ruqya.json). مفيش أي شرح مضاف.
 */
public class Ruqya {

    public static class Item {
        public String title;      // عنوان أو اسم السورة
        public String text;
        public String reference;  // «سورة الفاتحة ١-٧» أو رقم الحديث
        public String chapter;    // الكتاب/الباب عند أهل السنة
        public String repeat;     // «مرة»، «٣ مرات»
        public String usage;      // «عند المرض»
        /** عنوان الآية المرتبطة في قسم الآيات — الخطوة بتشاور على النص بدل ما تكرره. */
        public String linkTo;
    }

    public static class Group {
        public String id, label;
        /** مصدر القسم (زي رابط الفتوى لصفة الرقية). */
        public String source;
        public final List<Item> items = new ArrayList<>();
    }

    private static List<Group> sGroups = null;
    private static String sPolicy, sQuranSource, sHadithSource;

    public static synchronized void load(Context context) {
        if (sGroups != null || context == null) return;
        try {
            InputStream in = context.getResources().openRawResource(R.raw.ruqya);
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int n;
            while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
            in.close();

            JSONObject root = new JSONObject(new String(buf.toByteArray(), "UTF-8"));
            sPolicy = root.optString("policy", "");
            sQuranSource = root.optString("quranSource", "");
            sHadithSource = root.optString("hadithSource", "");

            List<Group> out = new ArrayList<>();
            JSONArray groups = root.optJSONArray("groups");
            if (groups != null) {
                for (int i = 0; i < groups.length(); i++) {
                    JSONObject g = groups.getJSONObject(i);
                    Group grp = new Group();
                    grp.id = g.optString("id", "");
                    grp.label = g.optString("label", "");
                    grp.source = g.optString("source", "");
                    JSONArray items = g.optJSONArray("items");
                    if (items != null) {
                        for (int k = 0; k < items.length(); k++) {
                            JSONObject o = items.getJSONObject(k);
                            Item it = new Item();
                            it.title = o.optString("title", o.optString("label", ""));
                            it.text = o.optString("text", "");
                            it.reference = o.optString("reference", o.optString("source", ""));
                            it.chapter = o.optString("chapter", "");
                            it.repeat = o.optString("repeat", "");
                            it.usage = o.optString("usage", "");
                            it.linkTo = o.optString("linkTo", "");
                            // الخطوة ممكن يكون نصها في قسم الآيات (linkTo) — مش لازم نص مكرر.
                            if (it.text.length() > 0 || it.linkTo.length() > 0
                                    || it.reference.length() > 0) grp.items.add(it);
                        }
                    }
                    if (!grp.items.isEmpty()) out.add(grp);
                }
            }
            // الخطوات اللي ليها linkTo بتاخد نصها من قسم الآيات نفسه (نفس الملف،
            // من غير تكرار في البيانات) — والعرض في الشاشة بيبقى النص كامل.
            java.util.Map<String, Item> byTitle = new java.util.HashMap<String, Item>();
            for (Group g : out) {
                if ("method".equals(g.id)) continue;   // خطوات الصفة نفسها مش مصدر نص
                for (Item it : g.items) {
                    if (it.title != null && it.title.length() > 0 && it.text.length() > 0) {
                        byTitle.put(it.title, it);
                    }
                }
            }
            for (Group g : out) {
                if (!"method".equals(g.id)) continue;
                for (Item it : g.items) {
                    if (it.text != null && it.text.length() > 0) continue;
                    if (it.linkTo == null || it.linkTo.length() == 0) continue;
                    StringBuilder body = new StringBuilder();
                    StringBuilder refs = new StringBuilder();
                    for (String part : it.linkTo.split("\\|")) {
                        Item src = byTitle.get(part.trim());
                        if (src == null || src.text == null || src.text.length() == 0) continue;
                        if (body.length() > 0) body.append("\n\n");
                        body.append(src.text);
                        if (src.reference != null && src.reference.length() > 0) {
                            if (refs.length() > 0) refs.append(" · ");
                            refs.append(src.reference);
                        }
                    }
                    if (body.length() > 0) {
                        it.text = body.toString();
                        if (refs.length() > 0) it.reference = refs.toString();
                    }
                }
            }
            sGroups = out;
        } catch (Throwable ignored) {
            sGroups = new ArrayList<>();
        }
    }

    public static List<Group> groups() {
        return sGroups == null ? new ArrayList<Group>() : sGroups;
    }

    public static boolean isLoaded() {
        return sGroups != null && !sGroups.isEmpty();
    }

    public static String policy() {
        return sPolicy;
    }

    public static String quranSource() {
        return sQuranSource;
    }

    public static String hadithSource() {
        return sHadithSource;
    }
}
