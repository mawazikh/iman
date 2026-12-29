package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * قرار ٢٩ ديسمبر: استعلام Overpass الحيّ اتشال. المساجد بتيجي من الباك المضمّن
 * (مصر ٢٤٤٥) أو باك البلد المنزّل بس، ومفيش أي محاولة شبكة من near().
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class MosqueRepoNoLiveTest {

    @Test
    public void egyptBundleIsComplete() {
        Context c = RuntimeEnvironment.getApplication();
        assertEquals("عدد المساجد في الباك المضمّن", 2445, MosqueRepo.rows(c, "eg").size());
    }

    @Test
    public void cairoReturnsNearbyFromBundle() {
        Context c = RuntimeEnvironment.getApplication();
        MosqueRepo.Result r = MosqueRepo.near(c, 30.0380, 31.2100, 5000, 20);
        assertTrue("فيه مساجد جوه ٥ كم من القاهرة", r.list.size() > 0);
        assertFalse("مفيش استعلام حيّ", r.live);
        assertFalse("مفيش فشل استعلام حيّ", r.liveFailed);
        for (MosqueRepo.M m : r.list) {
            assertTrue("كل النتايج جوه النطاق: " + m.dist, m.dist <= 5000);
        }
    }

    @Test
    public void outsideCoverageIsEmptyWithoutNetworkAttempt() {
        Context c = RuntimeEnvironment.getApplication();
        MosqueRepo.Result r = MosqueRepo.near(c, 48.8566, 2.3522, 5000, 20);
        assertEquals("مفيش نتايج من غير باك", 0, r.list.size());
        assertFalse("مفيش استعلام حيّ", r.live);
        assertFalse("مفيش فشل استعلام حيّ (مفيش محاولة أصلًا)", r.liveFailed);
    }
}
