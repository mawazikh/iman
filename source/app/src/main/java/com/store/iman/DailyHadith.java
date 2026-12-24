package com.store.iman;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * حديث اليوم: نصوص منقولة حرفيًا من sunnah.com (رياض الصالحين للإمام النووي)،
 * كل حديث برقمه وبابه وتخريجه. التبديل بالتاريخ: نفس اليوم = نفس الحديث على كل الأجهزة.
 */
public class DailyHadith {

    public static class Item {
        public int number;
        public String chapter, text, takhrij;

        /** «رياض الصالحين — حديث ١٣» */
        public String label() {
            return "رياض الصالحين — حديث " + Text.num(number);
        }

        /**
         * نص الحديث زي ما بيتعرض في الكارت: بادئة «قال ﷺ» بس لو النص مش فيه «قال» أصلاً.
         * النص المنقول فيه سنده، فما نكررش النسبة فوقه.
         */
        public String cardText() {
            String t = text == null ? "" : text.trim();
            return t.contains("قال") ? t : "قال ﷺ: " + t;
        }
    }

    private static List<Item> sItems = null;
    private static String sSource;

    public static synchronized void load(Context context) {
        if (sItems != null || context == null) return;
        try {
            InputStream in = context.getResources().openRawResource(R.raw.daily_hadiths);
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int n;
            while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
            in.close();
            JSONObject root = new JSONObject(new String(buf.toByteArray(), "UTF-8"));
            sSource = root.optString("source", "");
            List<Item> out = new ArrayList<>();
            JSONArray arr = root.optJSONArray("hadiths");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    Item it = new Item();
                    it.number = o.optInt("number", 0);
                    it.chapter = o.optString("chapter", "");
                    it.text = o.optString("text", "");
                    it.takhrij = o.optString("takhrij", "");
                    if (it.text.length() > 0) out.add(it);
                }
            }
            sItems = out;
        } catch (Throwable ignored) {
            sItems = new ArrayList<>();
        }
    }

    public static List<Item> all() {
        return sItems == null ? new ArrayList<Item>() : sItems;
    }

    public static boolean isLoaded() {
        return sItems != null && !sItems.isEmpty();
    }

    public static String source() {
        return sSource;
    }

    /** أقصى طول لنص الحديث في كارت اليوم. */
    public static final int CARD_MAX_CHARS = 120;

    /**
     * حديث اليوم الموحّد: نفس الاختيار في كارت الرئيسية وشاشة التفاصيل وإشعار الصبح.
     * المحتوى هو اللي بيتغيّر، مش مقاس الخط.
     */
    public static Item today() {
        return todayFitting(CARD_MAX_CHARS);
    }

    /** حديث اليوم بالترتيب الأصلي، من غير اختيار القصير. */
    public static Item todayFull() {
        return forMillis(System.currentTimeMillis());
    }

    /**
     * حديث اليوم لو نصه دخل في مساحة الكارت، وإلا أول حديث قصير بعده بنفس الترتيب.
     */
    public static Item todayFitting(int maxChars) {
        return fittingForMillis(System.currentTimeMillis(), maxChars);
    }

    /** الأحاديث اللي نصها يدخل في الكارت — بتتبني مرة واحدة. */
    private static List<Item> sFit = null;
    private static int sFitMax = -1;

    private static synchronized List<Item> fitItems(int maxChars) {
        if (sFit != null && sFitMax == maxChars) return sFit;
        List<Item> out = new ArrayList<Item>();
        for (Item it : all()) {
            if (it.text != null && it.text.length() <= maxChars) out.add(it);
        }
        sFit = out;
        sFitMax = maxChars;
        return sFit;
    }

    /** رقم اليوم المطلق — يوم واحد بيزيد بواحد كل يوم. */
    static int dayKey(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        return c.get(Calendar.YEAR) * 400 + c.get(Calendar.DAY_OF_YEAR);
    }

    /**
     * حديث اليوم القصير: بنختار من الأحاديث اللي تدخل في الكارت بالتاريخ،
     * فالحديث بيتغيّر كل يوم فعلاً — بدل ما المشي على الترتيب يوقف على نفس الحديث أيام.
     */
    public static Item fittingForMillis(long millis, int maxChars) {
        List<Item> fit = fitItems(maxChars);
        if (fit == null || fit.size() < 2) return forMillis(millis);
        return fit.get(Math.floorMod(dayKey(millis), fit.size()));
    }

    public static Item forMillis(long millis) {
        List<Item> items = all();
        if (items.isEmpty()) return null;
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        int key = c.get(Calendar.YEAR) * 400 + c.get(Calendar.DAY_OF_YEAR);
        // رقم مختلف عن ترتيب آية اليوم عشان الاتنين ما يتحركوش مع بعض
        return items.get(Math.floorMod(key * 7 + 3, items.size()));
    }
}
