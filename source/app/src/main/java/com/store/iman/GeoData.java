package com.store.iman;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/** بيانات الأماكن من GeoNames (CC BY 4.0)، مقروءة بالتدريج من assets/geo. */
public class GeoData {

    public static class Country {
        public String iso;
        public String en;
        public String ar;
        public int count;

        public String display() {
            return ar != null && ar.length() > 0 ? ar : en;
        }
    }

    public static class City {
        public String name;
        public String en;
        public double lat;
        public double lon;
        public String adminKey;
        public int pop;
    }

    private static List<Country> countries;
    private static String loadedIso;
    private static Map<String, String> admins = new LinkedHashMap<String, String>();
    private static List<City> cities = new ArrayList<City>();

    public static synchronized List<Country> countries(Context c) {
        if (countries != null) return countries;
        List<Country> out = new ArrayList<Country>();
        try {
            JSONObject root = new JSONObject(read(c, "geo/countries.json.gz"));
            JSONArray arr = root.getJSONArray("countries");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Country co = new Country();
                co.iso = o.getString("iso");
                co.en = o.optString("en", co.iso);
                co.ar = o.optString("ar", "");
                co.count = o.optInt("n", 0);
                if (co.count > 0) out.add(co);
            }
        } catch (Throwable ignored) {
        }
        countries = out;
        return out;
    }

    public static synchronized boolean load(Context c, String iso) {
        if (iso == null) return false;
        if (iso.equals(loadedIso) && !cities.isEmpty()) return true;
        try {
            JSONObject root = new JSONObject(read(c, "geo/" + iso + ".json.gz"));
            Map<String, String> adm = new LinkedHashMap<String, String>();
            JSONObject a = root.optJSONObject("adm");
            if (a != null) {
                java.util.Iterator<String> it = a.keys();
                while (it.hasNext()) {
                    String k = it.next();
                    adm.put(k, a.optString(k, k));
                }
            }
            List<City> list = new ArrayList<City>();
            JSONArray arr = root.getJSONArray("cities");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                City city = new City();
                city.name = o.optString("n", "");
                city.en = o.optString("e", "");
                city.lat = o.optDouble("lat", 0);
                city.lon = o.optDouble("lon", 0);
                city.adminKey = o.optString("k", iso);
                city.pop = o.optInt("p", 0);
                list.add(city);
            }
            admins = adm;
            cities = list;
            loadedIso = iso;
            return true;
        } catch (Throwable t) {
            admins = new LinkedHashMap<String, String>();
            cities = new ArrayList<City>();
            loadedIso = iso;
            return false;
        }
    }

    public static Map<String, String> admins() {
        return admins;
    }

    public static List<City> cities() {
        return cities;
    }

    public static String loadedIso() {
        return loadedIso;
    }

    public static List<City> search(String query, String adminKey, int limit) {
        List<City> out = new ArrayList<City>();
        String q = QuranData.norm(query == null ? "" : query).trim();
        String qEn = (query == null ? "" : query).trim().toLowerCase();
        for (City c : cities) {
            if (adminKey != null && !adminKey.equals(c.adminKey)) continue;
            if (q.length() > 0) {
                boolean hit = QuranData.norm(c.name).contains(q)
                        || c.en.toLowerCase().contains(qEn);
                if (!hit) continue;
            }
            out.add(c);
            if (out.size() >= limit) break;
        }
        return out;
    }

    private static String read(Context c, String path) throws Exception {
        java.io.InputStream src;
        try {
            src = c.getAssets().open(path.endsWith(".gz") ? path.substring(0, path.length() - 3) : path);
        } catch (Exception e) {
            src = c.getAssets().open(path);
        }
        java.io.BufferedInputStream bin = new java.io.BufferedInputStream(src);
        bin.mark(2);
        int b1 = bin.read();
        int b2 = bin.read();
        bin.reset();
        java.io.InputStream in = (b1 == 0x1f && b2 == 0x8b) ? new GZIPInputStream(bin) : bin;
        BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        StringBuilder sb = new StringBuilder();
        char[] buf = new char[8192];
        int n;
        while ((n = r.read(buf)) > 0) sb.append(buf, 0, n);
        r.close();
        return sb.toString();
    }
}
