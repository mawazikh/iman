package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

/**
 * زر البحث عن مساجد على Google Maps (قرار ٢٩ ديسمبر):
 * geo:latitude,longitude?q=mosques، والبديل رابط ويب **بإحداثيات المستخدم**،
 * وتحقق من الإحداثيات قبل تكوين أي رابط (نطاق · NaN · Infinity · ٠/٠ = مفيش موقع).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class MosqueMapsTest {

    private static final double LAT = 30.038;
    private static final double LON = 31.21;

    @Test
    public void geoIntentIsExact() {
        Intent i = MosqueMaps.geo(LAT, LON);
        assertEquals(Intent.ACTION_VIEW, i.getAction());
        assertNotNull(i.getData());
        assertEquals("geo:30.038,31.21?q=mosques", i.getData().toString());
    }

    /** الرابط البديل موثّق وبيحافظ على الإحداثيات (مش بحث عام في الفراغ). */
    @Test
    public void webFallbackKeepsCoordinates() {
        Intent i = MosqueMaps.web(LAT, LON);
        assertEquals(Intent.ACTION_VIEW, i.getAction());
        assertEquals("https://www.google.com/maps/search/mosques/@30.038,31.21,15z",
                i.getData().toString());
        assertTrue("فيه بحث مساجد", i.getData().toString().contains("/maps/search/mosques/@"));
        assertTrue("فيه إحداثيات المستخدم", i.getData().toString().contains("30.038,31.21"));
    }

    @Test
    public void pickFallsBackWhenNoAppCanOpenGeo() {
        Context c = RuntimeEnvironment.getApplication();
        Intent picked = MosqueMaps.pick(c, LAT, LON);
        assertNotNull(picked);
        assertEquals("https://www.google.com/maps/search/mosques/@30.038,31.21,15z",
                picked.getData().toString());
    }

    @Test
    public void pickUsesGeoWhenAnAppHandlesIt() {
        Context c = RuntimeEnvironment.getApplication();
        // بنسجّل معالج لنفس الـintent بالظبط اللي التطبيق بيبنيه
        Shadows.shadowOf(c.getPackageManager()).addResolveInfoForIntent(
                MosqueMaps.geo(LAT, LON), new android.content.pm.ResolveInfo());
        Intent picked = MosqueMaps.pick(c, LAT, LON);
        assertEquals("geo:30.038,31.21?q=mosques", picked.getData().toString());
    }

    @Test
    public void openStartsTheIntent() {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        assertTrue("الزر بيفتح حاجة", MosqueMaps.open(a, LAT, LON));
        Intent started = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull(started);
        assertEquals(Intent.ACTION_VIEW, started.getAction());
    }

    // ---------------- التحقق من الإحداثيات ----------------

    @Test
    public void outOfRangeCoordinatesAreRejected() {
        double[][] bad = {
                {90.0001, 31.0}, {-90.0001, 31.0},     // خط العرض
                {30.0, 180.0001}, {30.0, -180.0001},   // خط الطول
        };
        for (double[] p : bad) {
            assertFalse("مرفوض: " + p[0] + "," + p[1], MosqueMaps.valid(p[0], p[1]));
            assertFalse(MosqueMaps.hasLocation(p[0], p[1]));
            assertNull("مفيش رابط: " + p[0] + "," + p[1], MosqueMaps.pick(null, p[0], p[1]));
            try {
                MosqueMaps.geo(p[0], p[1]);
                fail("geo كان لازم يرفض: " + p[0] + "," + p[1]);
            } catch (IllegalArgumentException expected) {
                // تمام
            }
            try {
                MosqueMaps.web(p[0], p[1]);
                fail("الرابط كان لازم يرفض: " + p[0] + "," + p[1]);
            } catch (IllegalArgumentException expected) {
                // تمام
            }
        }
    }

    @Test
    public void edgesOfTheRangeAreAccepted() {
        assertEquals("geo:90.0,180.0?q=mosques", MosqueMaps.geo(90.0, 180.0).getData().toString());
        assertEquals("geo:-90.0,-180.0?q=mosques", MosqueMaps.geo(-90.0, -180.0).getData().toString());
    }

    @Test
    public void nanAndInfinityAreRejected() {
        double[][] bad = {
                {Double.NaN, 31.0}, {30.0, Double.NaN},
                {Double.POSITIVE_INFINITY, 31.0}, {30.0, Double.NEGATIVE_INFINITY},
        };
        for (double[] p : bad) {
            assertFalse("مرفوض", MosqueMaps.valid(p[0], p[1]));
            assertFalse(MosqueMaps.hasLocation(p[0], p[1]));
            assertNull(MosqueMaps.pick(null, p[0], p[1]));
        }
    }

    /** ٠/٠ معناها «مفيش موقع» — قرار صريح، مش إحداثي حقيقي. */
    @Test
    public void zeroZeroMeansNoLocation() {
        assertTrue("صحيحة رياضيًا", MosqueMaps.valid(0.0, 0.0));
        assertFalse("بس مش موقع", MosqueMaps.hasLocation(0.0, 0.0));
        assertNull("ومفيش رابط", MosqueMaps.pick(null, 0.0, 0.0));
    }

    @Test
    public void openWithInvalidCoordinatesStartsNothing() {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        assertFalse("٠/٠ مش موقع", MosqueMaps.open(a, 0.0, 0.0));
        assertFalse("NaN مرفوض", MosqueMaps.open(a, Double.NaN, 31.0));
        assertFalse("خارج النطاق مرفوض", MosqueMaps.open(a, 91.0, 31.0));
        assertNull("مفيش أي intent اتفتح", Shadows.shadowOf(a).getNextStartedActivity());
    }

    @Test
    public void openWithNullActivityIsFalse() {
        assertFalse(MosqueMaps.open(null, LAT, LON));
    }
}
