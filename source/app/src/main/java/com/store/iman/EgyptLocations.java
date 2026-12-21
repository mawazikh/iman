package com.store.iman;

import java.util.ArrayList;
import java.util.List;

/** محافظات مصر ومدنها مع الإحداثيات، تُستخدم عند رفض إذن الموقع أو تعطّله. */
public class EgyptLocations {

    public static class City {
        public final String gov;
        public final String name;
        public final double lat;
        public final double lon;

        City(String gov, String name, double lat, double lon) {
            this.gov = gov;
            this.name = name;
            this.lat = lat;
            this.lon = lon;
        }

        public String id() {
            return gov + "|" + name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    private static java.util.Map<String, List<City>> markazCache;

    /** مراكز وأقسام كل محافظة (من بيانات جغرافية عامة). */
    public static synchronized List<City> markazOf(android.content.Context c, String gov) {
        if (markazCache == null) {
            markazCache = new java.util.HashMap<String, List<City>>();
            try {
                java.io.InputStream in = c.getAssets().open("geo/egypt_markaz.json");
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                in.close();
                org.json.JSONObject root = new org.json.JSONObject(bo.toString("UTF-8"));
                java.util.Iterator<String> keys = root.keys();
                while (keys.hasNext()) {
                    String g = keys.next();
                    org.json.JSONArray arr = root.getJSONArray(g);
                    List<City> list = new ArrayList<City>();
                    for (int i = 0; i < arr.length(); i++) {
                        org.json.JSONObject o = arr.getJSONObject(i);
                        list.add(new City(g, o.getString("n"), o.getDouble("lat"), o.getDouble("lon")));
                    }
                    markazCache.put(g, list);
                }
            } catch (Throwable ignored) {
                // مفيش ملف المراكز: نكمل بالمدن الأساسية
            }
        }
        List<City> out = markazCache.get(gov);
        return out == null ? new ArrayList<City>() : out;
    }

    /** المدن الأساسية + كل المراكز، من غير تكرار. */
    public static List<City> allOf(android.content.Context c, String gov) {
        List<City> out = new ArrayList<City>(citiesOf(gov));
        java.util.Set<String> seen = new java.util.HashSet<String>();
        for (City x : out) seen.add(x.name);
        for (City x : markazOf(c, gov)) if (seen.add(x.name)) out.add(x);
        return out;
    }

    /** بحث في كل المدن والمراكز بالاسم. */
    public static List<City> searchAll(android.content.Context c, String q, int limit) {
        List<City> out = new ArrayList<City>();
        String needle = q.trim();
        if (needle.isEmpty()) return out;
        for (City x : ALL) {
            if (x.name.contains(needle)) {
                out.add(x);
                if (out.size() >= limit) return out;
            }
        }
        for (String gov : governorates()) {
            for (City x : allOf(c, gov)) {
                if (x.name.contains(needle) && !out.contains(x)) {
                    out.add(x);
                    if (out.size() >= limit) return out;
                }
            }
        }
        return out;
    }

    private static final City[] ALL = {
            new City("القاهرة", "القاهرة", 30.0444, 31.2357),
            new City("القاهرة", "مدينة نصر", 30.0626, 31.3300),
            new City("القاهرة", "المعادي", 29.9603, 31.2569),
            new City("القاهرة", "حلوان", 29.8414, 31.3008),
            new City("القاهرة", "شبرا الخيمة", 30.1286, 31.2422),

            new City("الجيزة", "الجيزة", 30.0131, 31.2089),
            new City("الجيزة", "6 أكتوبر", 29.9285, 30.9188),
            new City("الجيزة", "الشيخ زايد", 30.0131, 30.9770),
            new City("الجيزة", "الحوامدية", 29.9000, 31.2500),

            new City("الإسكندرية", "الإسكندرية", 31.2001, 29.9187),
            new City("الإسكندرية", "برج العرب", 30.9167, 29.5333),
            new City("الإسكندرية", "العامرية", 31.0167, 29.7833),

            new City("القليوبية", "بنها", 30.4667, 31.1833),
            new City("القليوبية", "القناطر الخيرية", 30.1933, 31.1292),
            new City("القليوبية", "شبين القناطر", 30.3167, 31.3000),

            new City("الشرقية", "الزقازيق", 30.5877, 31.5020),
            new City("الشرقية", "العاشر من رمضان", 30.3035, 31.7435),
            new City("الشرقية", "بلبيس", 30.4167, 31.5667),
            new City("الشرقية", "فاقوس", 30.7333, 31.8000),

            new City("الدقهلية", "المنصورة", 31.0409, 31.3785),
            new City("الدقهلية", "ميت غمر", 30.7167, 31.2500),
            new City("الدقهلية", "طلخا", 31.0500, 31.3667),
            new City("الدقهلية", "المنزلة", 31.1667, 31.9333),

            new City("البحيرة", "دمنهور", 31.0341, 30.4682),
            new City("البحيرة", "كفر الدوار", 31.1339, 30.1292),
            new City("البحيرة", "رشيد", 31.4000, 30.4167),
            new City("البحيرة", "إيتاي البارود", 30.9667, 30.5333),

            new City("المنوفية", "شبين الكوم", 30.5543, 31.0090),
            new City("المنوفية", "منوف", 30.4667, 30.9333),
            new City("المنوفية", "أشمون", 30.3000, 30.9667),

            new City("الغربية", "طنطا", 30.7865, 31.0004),
            new City("الغربية", "المحلة الكبرى", 30.9706, 31.1667),
            new City("الغربية", "كفر الزيات", 30.8167, 30.8167),
            new City("الغربية", "زفتى", 30.7167, 31.2500),

            new City("كفر الشيخ", "كفر الشيخ", 31.1107, 30.9388),
            new City("كفر الشيخ", "دسوق", 31.1333, 30.6500),
            new City("كفر الشيخ", "بلطيم", 31.5833, 31.0833),

            new City("دمياط", "دمياط", 31.4165, 31.8133),
            new City("دمياط", "رأس البر", 31.5167, 31.8333),

            new City("بورسعيد", "بورسعيد", 31.2653, 32.3019),

            new City("الإسماعيلية", "الإسماعيلية", 30.5965, 32.2715),
            new City("الإسماعيلية", "فايد", 30.3167, 32.3000),

            new City("السويس", "السويس", 29.9668, 32.5498),

            new City("شمال سيناء", "العريش", 31.1316, 33.7984),
            new City("شمال سيناء", "بئر العبد", 31.0167, 33.0167),

            new City("جنوب سيناء", "الطور", 28.2411, 33.6225),
            new City("جنوب سيناء", "شرم الشيخ", 27.9158, 34.3299),
            new City("جنوب سيناء", "دهب", 28.5000, 34.5167),

            new City("بني سويف", "بني سويف", 29.0661, 31.0994),
            new City("بني سويف", "الواسطى", 29.3333, 31.2333),

            new City("الفيوم", "الفيوم", 29.3084, 30.8428),
            new City("الفيوم", "سنورس", 29.4167, 30.8667),

            new City("المنيا", "المنيا", 28.1099, 30.7503),
            new City("المنيا", "ملوي", 28.1667, 30.7500),
            new City("المنيا", "بني مزار", 28.5000, 30.8000),

            new City("أسيوط", "أسيوط", 27.1809, 31.1837),
            new City("أسيوط", "أبنوب", 27.2667, 31.1500),

            new City("سوهاج", "سوهاج", 26.5591, 31.6957),
            new City("سوهاج", "جرجا", 26.3333, 31.8833),
            new City("سوهاج", "طهطا", 26.7667, 31.5000),

            new City("قنا", "قنا", 26.1551, 32.7160),
            new City("قنا", "نجع حمادي", 26.0500, 32.2500),

            new City("الأقصر", "الأقصر", 25.6872, 32.6396),
            new City("الأقصر", "إسنا", 25.3000, 32.5500),

            new City("أسوان", "أسوان", 24.0889, 32.8998),
            new City("أسوان", "كوم أمبو", 24.4667, 32.9333),

            new City("البحر الأحمر", "الغردقة", 27.2579, 33.8116),
            new City("البحر الأحمر", "سفاجا", 26.7333, 33.9333),
            new City("البحر الأحمر", "مرسى علم", 25.0667, 34.9000),

            new City("الوادي الجديد", "الخارجة", 25.4514, 30.5464),
            new City("الوادي الجديد", "الداخلة", 25.5000, 29.1667),

            new City("مطروح", "مرسى مطروح", 31.3543, 27.2373),
            new City("مطروح", "سيوة", 29.2032, 25.5195),
    };

    public static List<String> governorates() {
        List<String> out = new ArrayList<>();
        for (City c : ALL) {
            if (!out.contains(c.gov)) out.add(c.gov);
        }
        return out;
    }

    public static List<City> citiesOf(String gov) {
        List<City> out = new ArrayList<>();
        for (City c : ALL) {
            if (c.gov.equals(gov)) out.add(c);
        }
        return out;
    }

    public static City find(String id) {
        for (City c : ALL) {
            if (c.id().equals(id)) return c;
        }
        return null;
    }

    public static City defaultCity() {
        for (City c : ALL) {
            if (c.gov.equals("الجيزة") && c.name.equals("الجيزة")) return c;
        }
        return ALL[0];
    }
}
