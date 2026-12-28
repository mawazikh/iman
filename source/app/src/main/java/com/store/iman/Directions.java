package com.store.iman;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

/**
 * فتح الاتجاهات لمكان: مش كل جهاز عنده تطبيق خرائط (جهاز المالك مش عنده)،
 * فبنعمل سلسلة بدائل لحد ما حاجة تفتح — وآخر حل بنسخ الإحداثيات بدل ما نسيب
 * المستخدم في الهوا برسالة «مفيش تطبيق».
 */
public final class Directions {

    /** نتيجة المحاولة — للتستات والرسالة للمستخدم. */
    public static final int MAPS_APP = 0;      // تطبيق خرائط بالـgeo:
    public static final int BROWSER_GOOGLE = 1; // المتصفح على خرائط جوجل
    public static final int BROWSER_OSM = 2;    // المتصفح على OpenStreetMap
    public static final int CLIPBOARD = 3;      // مفيش أي متصفح: نسخنا الإحداثيات
    public static final int FAILED = 4;         // حتى النسخ فشل

    private Directions() {
    }

    public static String geoUri(double lat, double lon, String label) {
        String name = label == null || label.length() == 0 ? "مكان" : label;
        return "geo:" + lat + "," + lon + "?q=" + lat + "," + lon
                + "(" + Uri.encode(name) + ")";
    }

    public static String googleUrl(double lat, double lon) {
        return "https://www.google.com/maps/dir/?api=1&destination=" + lat + "," + lon;
    }

    public static String osmUrl(double lat, double lon) {
        return "https://www.openstreetmap.org/directions?to=" + lat + "%2C" + lon;
    }

    /** بيفتح الاتجاهات بأول طريقة متاحة، ويرجّع اللي اشتغل. */
    public static int open(Activity a, double lat, double lon, String label) {
        if (a == null) return FAILED;
        // ١) تطبيق خرائط مثبّت
        if (tryOpen(a, new Intent(Intent.ACTION_VIEW, Uri.parse(geoUri(lat, lon, label))))) {
            return MAPS_APP;
        }
        // ٢) المتصفح على خرائط جوجل
        if (tryOpen(a, new Intent(Intent.ACTION_VIEW, Uri.parse(googleUrl(lat, lon))))) {
            toast(a, "هيفتح في المتصفح");
            return BROWSER_GOOGLE;
        }
        // ٣) المتصفح على OpenStreetMap
        if (tryOpen(a, new Intent(Intent.ACTION_VIEW, Uri.parse(osmUrl(lat, lon))))) {
            toast(a, "هيفتح في المتصفح");
            return BROWSER_OSM;
        }
        // ٤) مفيش حتى متصفح: ننسخ الإحداثيات
        if (copy(a, lat + "," + lon)) {
            toast(a, "الإحداثيات اتنسخت، الصقها في أي تطبيق خرائط");
            return CLIPBOARD;
        }
        toast(a, "مش قادرين نفتح الخرائط على الجهاز ده");
        return FAILED;
    }

    /** بيجرّب يفتح الـintent، ويرجّع true بس لو اتفتح فعلًا. */
    static boolean tryOpen(Context c, Intent i) {
        try {
            if (i == null) return false;
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (i.resolveActivity(c.getPackageManager()) == null) return false;
            c.startActivity(i);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    static boolean copy(Context c, String text) {
        try {
            ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null) return false;
            cm.setPrimaryClip(ClipData.newPlainText("إحداثيات", text));
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static void toast(Context c, String msg) {
        try {
            Toast.makeText(c, msg, Toast.LENGTH_LONG).show();
        } catch (Throwable ignored) {
        }
    }
}
