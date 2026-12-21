package com.store.iman;

import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class LocationTest {

    @Test
    public void distanceBetweenCairoAndAlexandria() {
        double d = LocationHelper.distanceKm(30.0444, 31.2357, 31.2001, 29.9187);
        assertTrue("Cairo-Alexandria ≈ ١٨٠ كم، طلع " + d, d > 160 && d < 200);
    }

    @Test
    public void gizaToElAlameinIsOverFifty() {
        double d = LocationHelper.distanceKm(30.0131, 31.2089, 30.8372, 28.9550);
        assertTrue("Giza-ElAlamein لازم يبقى > ٥٠ كم، طلع " + d, d > 200);
    }

    @Test
    public void samePointIsZero() {
        assertTrue(LocationHelper.distanceKm(30.0, 31.0, 30.0, 31.0) < 0.001);
    }
}
