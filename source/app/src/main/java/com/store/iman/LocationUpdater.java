package com.store.iman;

import android.app.Activity;

/** قراءة موقع جديدة وحفظها (إحداثيات + اسم المدينة) وإعادة جدولة المواقيت. */
public class LocationUpdater {

    public interface Done {
        void onSaved(String label);

        void onError(String code, String message);
    }

    /** أقل مسافة تستاهل إعادة جدولة: كيلومتر واحد. */
    private static final double MIN_MOVE_METERS = 1000.0;

    /** اتغيّر المكان بشكل يستاهل إعادة بناء الأسبوع؟ */
    static boolean movedEnough(Prefs prefs, double lat, double lon) {
        if (!prefs.hasScheduledCoords()) return true;
        double dLat = Math.toRadians(lat - prefs.getScheduledLat());
        double dLon = Math.toRadians(lon - prefs.getScheduledLon());
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(prefs.getScheduledLat()))
                * Math.cos(Math.toRadians(lat))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double meters = 2 * 6371000.0 * Math.asin(Math.min(1.0, Math.sqrt(a)));
        return meters >= MIN_MOVE_METERS;
    }

    public static void update(final Activity activity, final Prefs prefs, final Done done) {
        LocationHelper.requestFresh(activity, new LocationHelper.FreshCallback() {
            @Override
            public void onLocation(final double lat, final double lon) {
                prefs.setUseGps(true);
                prefs.setGpsCoords(lat, lon);
                // إعادة جدولة واحدة لكل انتقال ساكن: لو المكان اتغيّر فعلاً بس.
                // تحرّك أقل من كيلومتر (أو أول قراية) = مفيش داعي نلمس الجدولة.
                if (movedEnough(prefs, lat, lon)) {
                    PrayerScheduler.rescheduleAll(activity,
                            com.store.iman.sched.AlarmSync.Reason.LOCATION_CHANGED);
                    prefs.setScheduledCoords(lat, lon);
                }
                LocationHelper.reverseGeocode(activity, lat, lon, new LocationHelper.LabelCallback() {
                    @Override
                    public void onLabel(String label) {
                        // الاسم مش بيدخل في حساب المواقيت: مفيش إعادة جدولة تانية هنا.
                        prefs.setGpsLabel(label);
                        done.onSaved(label);
                    }
                });
            }

            @Override
            public void onError(String code, String message) {
                done.onError(code, message);
            }
        });
    }
}
