package com.store.iman;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

/**
 * البحث عن مساجد على Google Maps: قصد geo: بالشكل اللي حدده المالك
 * (geo:latitude,longitude?q=mosques)، وبديل رابط ويب لو مفيش تطبيق يفتحه.
 *
 * <p><b>التحقق من الإحداثيات</b> بيحصل قبل تكوين أي رابط وقبل أي فتح:
 * {@code lat} بين −٩٠ و٩٠، {@code lon} بين −١٨٠ و١٨٠، و`NaN`/`Infinity` مرفوضين.
 * <b>(٠٫٠ / ٠٫٠) معناها «مفيش موقع محفوظ»</b> — قرار صريح مكتوب في {@link #NO_LOCATION}
 * مش سلوك ضمني.
 *
 * <p><b>الرابط البديل</b>: {@code /maps/search/mosques/@<lat>,<lon>,15z} — صيغة Maps قياسية
 * شغالة في المتصفح، **مش موثّقة** في Google Maps URLs API. اختارها المالك بعد تجربة
 * في متصفح لأنها الوحيدة اللي بتعرض **أقرب** المساجد (الموثّقة بترتّب بالصيت).
 *
 * <p>مفيش أي استدعاء شبكة هنا — بنجهّز الـIntent بس، والتحقق من وجود تطبيق
 * بيحصل بـresolveActivity قبل أي startActivity.
 */
public final class MosqueMaps {

    /** قرار صريح: (٠٫٠ / ٠٫٠) = مفيش موقع، مش إحداثي حقيقي. */
    public static final double NO_LOCATION = 0.0;

    private MosqueMaps() {
    }

    /** نطاق صالح؟ (بيسيب ٠/٠ صالحة رياضيًا — معناها بيتحدد في {@link #hasLocation}). */
    public static boolean valid(double lat, double lon) {
        if (Double.isNaN(lat) || Double.isNaN(lon)) return false;
        if (Double.isInfinite(lat) || Double.isInfinite(lon)) return false;
        if (lat < -90.0 || lat > 90.0) return false;
        if (lon < -180.0 || lon > 180.0) return false;
        return true;
    }

    /** إحداثيات صالحة **وفيها موقع فعلي** — (٠/٠) مش موقع. */
    public static boolean hasLocation(double lat, double lon) {
        if (!valid(lat, lon)) return false;
        return !(lat == NO_LOCATION && lon == NO_LOCATION);
    }

    /**
     * بحث حوالين إحداثيات المستخدم بالشكل المطلوب بالحرف.
     *
     * @throws IllegalArgumentException لو الإحداثيات غير صالحة (NaN/Infinity/خارج النطاق).
     */
    public static Intent geo(double lat, double lon) {
        if (!valid(lat, lon)) {
            throw new IllegalArgumentException("إحداثيات غير صالحة: " + lat + "," + lon);
        }
        // Double.toString بتكتب النقطة العشرية دايمًا، فمفيش مشكلة لغة.
        String uri = "geo:" + lat + "," + lon + "?q=mosques";
        return new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
    }

    /**
     * البديل لو الـgeo مالقاش تطبيق يفتحه: رابط Google Maps الموثّق، **بإحداثيات المستخدم**.
     *
     * @throws IllegalArgumentException لو الإحداثيات غير صالحة.
     */
    public static Intent web(double lat, double lon) {
        if (!valid(lat, lon)) {
            throw new IllegalArgumentException("إحداثيات غير صالحة: " + lat + "," + lon);
        }
        // الصيغة دي **مش موثّقة** في Google Maps URLs API. اختارها المالك بناءً على تجربة
        // فعلية في متصفح: الموثّقة (search/?api=1&query=mosques+near+lat,lon) بتدوّر مساجد
        // حول الإحداثيات بس مرتبة بالصيت مش بالأقرب، والصيغة دي هي الوحيدة اللي بتعرض
        // **أقرب** المساجد. **السلوك على أندرويد غير مضمون ومحتاج تجربة على جهاز.**
        // لو فشلت، البديل هو الموثّقة (search/?api=1&query=mosques+near+<lat>,<lon>).
        return new Intent(Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/maps/search/mosques/@" + lat + "," + lon + ",15z"));
    }

    /**
     * geo لو فيه تطبيق يفتحه، وإلا الرابط.
     *
     * @return {@code null} لو مفيش موقع صالح (إحداثيات غلط أو ٠/٠) — مفيش رابط يتفتح.
     */
    public static Intent pick(Context c, double lat, double lon) {
        if (!hasLocation(lat, lon)) return null;
        Intent g = geo(lat, lon);
        if (c != null && c.getPackageManager() != null
                && c.getPackageManager().resolveActivity(g, 0) != null) {
            return g;
        }
        return web(lat, lon);
    }

    /** بيفتح الخريطة، ولو مفيش حاجة تفتحها بيرجع false (الشاشة بتفضل زي ما هي). */
    public static boolean open(android.app.Activity a, double lat, double lon) {
        if (a == null || !hasLocation(lat, lon)) return false;
        try {
            a.startActivity(pick(a, lat, lon));
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            // مفيش تطبيق يفتح الـgeo أو الصلاحية اتمنعت → الرابط البديل.
            return startWeb(a, lat, lon);
        } catch (IllegalArgumentException e) {
            // إحداثيات غلط (اتفحصت فوق، بس لو حصل) — مفيش رابط يتفتح.
            return false;
        }
    }

    private static boolean startWeb(android.app.Activity a, double lat, double lon) {
        try {
            a.startActivity(web(lat, lon));
            return true;
        } catch (ActivityNotFoundException | SecurityException | IllegalArgumentException e) {
            return false;
        }
    }
}
