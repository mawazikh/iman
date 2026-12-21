package com.store.iman;

/** اتجاه القبلة والمسافة إلى الكعبة. */
public class Qibla {

    public static final double KAABA_LAT = 21.4224779;
    public static final double KAABA_LON = 39.8251832;
    private static final double EARTH_RADIUS_KM = 6371.0088;

    /** زاوية القبلة بالدرجات من الشمال الحقيقي (٠ = شمال، باتجاه عقارب الساعة). */
    public static double bearing(double lat, double lon) {
        double latRad = Math.toRadians(lat);
        double kaabaLatRad = Math.toRadians(KAABA_LAT);
        double dLon = Math.toRadians(KAABA_LON - lon);
        double y = Math.sin(dLon);
        double x = Math.cos(latRad) * Math.tan(kaabaLatRad) - Math.sin(latRad) * Math.cos(dLon);
        double deg = Math.toDegrees(Math.atan2(y, x));
        return (deg + 360.0) % 360.0;
    }

    /** المسافة بالكيلومترات (هافرساين). */
    public static double distanceKm(double lat, double lon) {
        double lat1 = Math.toRadians(lat);
        double lat2 = Math.toRadians(KAABA_LAT);
        double dLat = lat2 - lat1;
        double dLon = Math.toRadians(KAABA_LON - lon);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(lat1) * Math.cos(lat2) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_KM * c;
    }
}
