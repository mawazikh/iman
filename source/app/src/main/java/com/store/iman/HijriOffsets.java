package com.store.iman;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/** جدول الفرق المعتاد لكل دولة عن الحساب الفلكي (أم القرى)، مدمج في assets/hijri_offsets.json. */
public class HijriOffsets {

    private static JSONObject offsets;
    private static JSONObject lowConfidence;
    private static JSONArray unknown;
    private static String updated = "";

    /** بعد تحديث الجدول من ملف أونلاين، نقرأ الملف المحفوظ من جديد. */
    public static synchronized void reload() {
        offsets = null;
        lowConfidence = null;
        unknown = null;
        updated = "";
    }

    private static synchronized void load(Context c) {
        if (offsets != null) return;
        JSONObject off = new JSONObject();
        JSONObject low = new JSONObject();
        JSONArray unk = new JSONArray();
        try {
            String local = read(c);
            String json = local;
            try {
                java.io.File remote = new java.io.File(c.getApplicationContext().getFilesDir(), FILE_REMOTE);
                if (remote.exists()) {
                    String remoteJson = readFile(remote);
                    String a = stamp(local);
                    String b = stamp(remoteJson);
                    // الملف الأونلاين بياخد الأولوية بس لو تاريخ تحديثه أحدث
                    if (b.length() >= 10 && b.compareTo(a) > 0) json = remoteJson;
                }
            } catch (Throwable ignored) {
            }
            JSONObject root = new JSONObject(json);
            off = root.optJSONObject("offsets");
            if (off == null) off = new JSONObject();
            low = root.optJSONObject("low_confidence");
            if (low == null) low = new JSONObject();
            unk = root.optJSONArray("unknown");
            if (unk == null) unk = new JSONArray();
            updated = root.optString("updated", "");
        } catch (Throwable ignored) {
        }
        offsets = off;
        lowConfidence = low;
        unknown = unk;
    }

    /** تاريخ آخر تحديث للجدول بصيغة yyyy-MM-dd. */
    public static String updated(Context c) {
        load(c);
        return updated;
    }

    /** الجدول بقاله أكتر من ٦٠ يوم من غير تحديث. */
    public static boolean isStale(Context c) {
        return isStale(updated(c), System.currentTimeMillis());
    }

    public static boolean isStale(String date, long now) {
        long t = parse(date);
        if (t <= 0) return false;
        return (now - t) > 60L * 86400000L;
    }

    private static long parse(String date) {
        if (date == null || date.length() < 10) return -1;
        try {
            int y = Integer.parseInt(date.substring(0, 4));
            int m = Integer.parseInt(date.substring(5, 7));
            int d = Integer.parseInt(date.substring(8, 10));
            java.util.Calendar c = java.util.Calendar.getInstance();
            c.clear();
            c.set(y, m - 1, d, 0, 0, 0);
            return c.getTimeInMillis();
        } catch (Throwable t) {
            return -1;
        }
    }

    /** الفرق التلقائي للدولة (٠ لو مش موجودة في الجدول). */
    public static int auto(Context c, String iso) {
        if (iso == null) return 0;
        load(c);
        if (offsets.has(iso)) return offsets.optInt(iso, 0);
        if (lowConfidence.has(iso)) return lowConfidence.optInt(iso, 0);
        return 0;
    }

    /** الدولة مش في الجدول — الفرق صفر لحد ما تتراجع. */
    public static boolean isUnknown(Context c, String iso) {
        if (iso == null) return true;
        load(c);
        if (offsets.has(iso) || lowConfidence.has(iso)) return false;
        for (int i = 0; i < unknown.length(); i++) {
            if (iso.equals(unknown.optString(i))) return true;
        }
        return true;
    }

    /** الفرق من الجدول من غير أي تعديل يدوي. */
    public static boolean isLowConfidence(Context c, String iso) {
        if (iso == null) return false;
        load(c);
        return lowConfidence.has(iso);
    }

    public static final String FILE_REMOTE = "hijri_offsets_remote.json";

    private static String stamp(String json) {
        try {
            return new JSONObject(json).optString("updated", "");
        } catch (Throwable t) {
            return "";
        }
    }

    private static String readFile(java.io.File f) throws Exception {
        java.io.FileInputStream in = new java.io.FileInputStream(f);
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        int n;
        while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
        in.close();
        return new String(buf.toByteArray(), "UTF-8");
    }

    private static String read(Context c) throws Exception {
        InputStream in = c.getAssets().open("hijri_offsets.json");
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        int n;
        while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
        in.close();
        return new String(buf.toByteArray(), "UTF-8");
    }
}
