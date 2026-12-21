package com.store.iman;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

/** قراءة الموقع من GPS أو الشبكة عند توفر الإذن فقط. */
public class LocationHelper {

    public interface Callback {
        void onLocation(double lat, double lon);

        void onError(String message);
    }

    public static final int REQ_LOCATION = 11;

    /** يطلب الإذن من المستخدم لو مش متاح (من أندرويد ٦ لازم طلب وقت التشغيل). */
    public static void askPermission(Activity activity) {
        activity.requestPermissions(new String[]{
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOCATION);
    }

    /** هل الـGPS مفتوح في إعدادات الموبايل؟ */
    /** اسم المكان من الإحداثيات: مدينة — حي/منطقة، ولو مش متاح نرجع الإحداثيات. */
    public static void reverseGeocode(final android.content.Context c, final double lat, final double lon,
                                      final LabelCallback cb) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                String label = null;
                try {
                    android.location.Geocoder g = new android.location.Geocoder(c, java.util.Locale.forLanguageTag("ar"));
                    java.util.List<android.location.Address> list = g.getFromLocation(lat, lon, 1);
                    if (list != null && !list.isEmpty()) {
                        android.location.Address a = list.get(0);
                        String city = a.getLocality() != null ? a.getLocality() : a.getSubAdminArea();
                        String area = a.getSubLocality() != null ? a.getSubLocality() : a.getThoroughfare();
                        if (city == null) city = a.getAdminArea();
                        if (city != null && area != null && !area.equals(city)) label = city + " — " + area;
                        else if (city != null) label = city;
                        else if (area != null) label = area;
                    }
                } catch (Throwable ignored) {
                }
                if (label == null || label.trim().isEmpty()) {
                    label = String.format(java.util.Locale.US, "%.3f, %.3f", lat, lon);
                }
                final String out = label;
                new Handler(Looper.getMainLooper()).post(new Runnable() {
                    @Override
                    public void run() {
                        cb.onLabel(out);
                    }
                });
            }
        }, "reverse-geo").start();
    }

    public interface LabelCallback {
        void onLabel(String label);
    }

    public static boolean isGpsEnabled(Context c) {
        try {
            LocationManager lm = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
            return lm != null && lm.isProviderEnabled(LocationManager.GPS_PROVIDER);
        } catch (Throwable t) {
            return false;
        }
    }

    /** يفتح إعدادات الموقع مباشرة، ومعاه بديل لو الشاشة دي مش موجودة. */
    public static void openGpsSettings(Activity a) {
        try {
            a.startActivity(new android.content.Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS));
            return;
        } catch (Throwable ignored) {
        }
        try {
            a.startActivity(new android.content.Intent(android.provider.Settings.ACTION_SETTINGS));
        } catch (Throwable ignored) {
        }
    }

    /** رسالة بتفتح إعدادات الموقع في الموبايل. */
    public static void showGpsSettingsDialog(final Activity a) {
        new android.app.AlertDialog.Builder(a)
                .setMessage("الـGPS مقفول في الموبايل. تحب تفتح إعدادات الموقع؟")
                .setPositiveButton("افتح الإعدادات", new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int w) {
                        try {
                            a.startActivity(new android.content.Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS));
                        } catch (Throwable ignored) {
                        }
                    }
                })
                .setNegativeButton("بعدين", null)
                .show();
    }

    public static boolean hasPermission(Context context) {
        return context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    /** يحاول قراءة آخر موقع محفوظ، ثم يطلب تحديثًا واحدًا لمدة ٢٥ ثانية. */
    public static void requestOnce(Activity activity, final Callback callback) {
        if (!hasPermission(activity)) {
            callback.onError("لا يوجد إذن للموقع، اختَر المحافظة والمدينة يدويًا.");
            return;
        }
        final LocationManager lm = (LocationManager) activity.getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) {
            callback.onError("خدمة الموقع غير متاحة على الجهاز.");
            return;
        }

        Location best = null;
        try {
            for (String provider : lm.getProviders(true)) {
                Location l = lm.getLastKnownLocation(provider);
                if (l != null && (best == null || l.getTime() > best.getTime())) {
                    best = l;
                }
            }
        } catch (SecurityException ignored) {
            // تجاهل: سنحاول الطلب المباشر
        }

        if (best != null && System.currentTimeMillis() - best.getTime() < 10 * 60 * 1000L) {
            callback.onLocation(best.getLatitude(), best.getLongitude());
            return;
        }

        final boolean[] delivered = new boolean[]{false};
        final Handler handler = new Handler(Looper.getMainLooper());
        final LocationListener listener = new LocationListener() {
            @Override
            public void onLocationChanged(Location location) {
                if (delivered[0]) return;
                delivered[0] = true;
                try {
                    lm.removeUpdates(this);
                } catch (SecurityException ignored) {
                    // لا شيء
                }
                callback.onLocation(location.getLatitude(), location.getLongitude());
            }

            @Override
            public void onStatusChanged(String provider, int status, Bundle extras) {
                // لا شيء
            }

            @Override
            public void onProviderEnabled(String provider) {
                // لا شيء
            }

            @Override
            public void onProviderDisabled(String provider) {
                // لا شيء
            }
        };

        boolean requested = false;
        try {
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestSingleUpdate(LocationManager.GPS_PROVIDER, listener, Looper.getMainLooper());
                requested = true;
            }
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestSingleUpdate(LocationManager.NETWORK_PROVIDER, listener, Looper.getMainLooper());
                requested = true;
            }
        } catch (SecurityException ignored) {
            requested = false;
        }

        if (!requested) {
            callback.onError("تحديد الموقع مقفول في إعدادات الجهاز، اختَر المدينة يدويًا.");
            return;
        }

        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (delivered[0]) return;
                delivered[0] = true;
                try {
                    lm.removeUpdates(listener);
                } catch (SecurityException ignored) {
                    // لا شيء
                }
                callback.onError("ما وصلش إشارة GPS. جرّب في مكان مكشوف أو اختَر المدينة يدويًا.");
            }
        }, 25000L);
    }

    // ---------------- قراءة موقع جديدة فعليًا ----------------

    public static final String ERR_NO_PERMISSION = "no_permission";
    public static final String ERR_SERVICES_OFF = "services_off";
    public static final String ERR_TIMEOUT = "timeout";

    public interface FreshCallback {
        void onLocation(double lat, double lon);

        void onError(String code, String message);
    }

    /**
     * قراءة موقع جديدة من الشبكة/الـGPS — من غير أي اعتماد على آخر موقع محفوظ.
     * بتستنى ٢٠ ثانية بالكتير، وبتاخد أول قراءة توصل.
     */
    public static void requestFresh(final Activity activity, final FreshCallback cb) {
        if (!hasPermission(activity)) {
            cb.onError(ERR_NO_PERMISSION, "محتاج إذن الموقع.");
            return;
        }
        final LocationManager lm = (LocationManager) activity.getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) {
            cb.onError(ERR_SERVICES_OFF, "خدمة الموقع غير متاحة على الجهاز.");
            return;
        }
        boolean gps = false;
        boolean net = false;
        try {
            gps = lm.isProviderEnabled(LocationManager.GPS_PROVIDER);
            net = lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER);
        } catch (Throwable ignored) {
        }
        if (!gps && !net) {
            cb.onError(ERR_SERVICES_OFF, "خدمات الموقع مقفولة في إعدادات الجهاز.");
            return;
        }

        final boolean[] done = new boolean[]{false};
        final Handler handler = new Handler(Looper.getMainLooper());
        final LocationListener listener = new LocationListener() {
            @Override
            public void onLocationChanged(Location location) {
                if (done[0] || location == null) return;
                done[0] = true;
                try { lm.removeUpdates(this); } catch (Throwable ignored) { }
                cb.onLocation(location.getLatitude(), location.getLongitude());
            }

            @Override
            public void onStatusChanged(String provider, int status, Bundle extras) { }

            @Override
            public void onProviderEnabled(String provider) { }

            @Override
            public void onProviderDisabled(String provider) { }
        };

        try {
            if (gps) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 0L, 0f, listener, Looper.getMainLooper());
            }
            if (net) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 0L, 0f, listener, Looper.getMainLooper());
            }
        } catch (Throwable t) {
            cb.onError(ERR_SERVICES_OFF, "مش قادر أقرأ الموقع: " + t.getClass().getSimpleName());
            return;
        }

        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (done[0]) return;
                done[0] = true;
                try { lm.removeUpdates(listener); } catch (Throwable ignored) { }
                cb.onError(ERR_TIMEOUT, "ما وصلش إشارة موقع. جرّب في مكان مكشوف أو اتأكد إن الـGPS مفتوح.");
            }
        }, 20000L);
    }

    /** المسافة بالكيلومتر بين نقطتين. */
    public static double distanceKm(double lat1, double lon1, double lat2, double lon2) {
        double r = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * r * Math.asin(Math.min(1.0, Math.sqrt(a)));
    }
}
