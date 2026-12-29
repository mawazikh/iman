package com.store.iman;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * ربط زر خرائط المساجد (طلب المهندس):
 * ١) مفيش زرار بيفتح رابط بإحداثيات وهمية لما مفيش موقع محدد — بيبان سطر واضح بداله.
 * ٢) الـmanifest بيعرّف {@code <queries>} لـ{@code geo:} عشان اكتشاف التطبيقات يشتغل
 *    على أندرويد ١١+، **من غير أي صلاحية جديدة**.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class MosqueMapsWiringTest {

    private static final String BUTTON = "البحث عن مساجد على Google Maps";
    private static final String NO_LOCATION = "مفيش موقع محدد";

    private static List<View> all(View v) {
        List<View> out = new ArrayList<>();
        collect(v, out);
        return out;
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static boolean hasText(View root, String want) {
        for (View v : all(root)) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null && t.toString().contains(want)) return true;
            }
        }
        return false;
    }

    private static NearbyMosquesActivity open() {
        Context c = RuntimeEnvironment.getApplication();
        NearbyMosquesActivity a = Robolectric.buildActivity(NearbyMosquesActivity.class,
                new Intent(c, NearbyMosquesActivity.class)).setup().get();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        return a;
    }

    /** مفيش موقع محدد → سطر واضح، ومفيش زرار، ومفيش أي intent بيتفتح. */
    @Test
    public void withoutLocationThereIsNoButtonAndNoBogusLink() {
        Context c = RuntimeEnvironment.getApplication();
        new Prefs(c).setGeo("EG", "", 0.0, 0.0);   // ٠/٠ = مفيش موقع
        NearbyMosquesActivity a = open();
        View root = a.getWindow().getDecorView();
        assertTrue("السطر بيقول إن مفيش موقع محدد", hasText(root, NO_LOCATION));
        assertFalse("مفيش زرار بيفتح رابط", hasText(root, BUTTON));
        assertNull("مفيش أي intent اتفتح", Shadows.shadowOf(a).getNextStartedActivity());
    }

    /** prefs فيها قيمة تالفة (NaN) → مفيش زرار ومفيش رابط بإحداثيات وهمية. */
    @Test
    public void corruptPrefsCoordinatesDoNotOpenALink() {
        Context c = RuntimeEnvironment.getApplication();
        new Prefs(c).setGeo("EG", "", Double.NaN, Double.NaN);
        NearbyMosquesActivity a = open();
        View root = a.getWindow().getDecorView();
        assertFalse("مفيش زرار بإحداثيات NaN", hasText(root, BUTTON));
        assertNull("مفيش أي intent اتفتح", Shadows.shadowOf(a).getNextStartedActivity());
    }

    /** prefs فيها قيمة خارج النطاق (٩١) → نفس الحماية. */
    @Test
    public void outOfRangePrefsCoordinatesDoNotOpenALink() {
        Context c = RuntimeEnvironment.getApplication();
        new Prefs(c).setGeo("EG", "", 91.0, 31.0);
        NearbyMosquesActivity a = open();
        View root = a.getWindow().getDecorView();
        assertFalse("مفيش زرار بإحداثيات خارج النطاق", hasText(root, BUTTON));
        assertNull("مفيش أي intent اتفتح", Shadows.shadowOf(a).getNextStartedActivity());
    }

    /** الـmanifest: <queries> لـgeo + حزمة Maps، ومن غير QUERY_ALL_PACKAGES أو صلاحية جديدة. */
    @Test
    public void manifestDeclaresQueriesForGeoWithoutNewPermissions() throws Exception {
        File f = new File("src/main/AndroidManifest.xml");
        assertTrue("لاقيت الـmanifest: " + f.getAbsolutePath(), f.exists());
        String xml = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
        assertTrue("فيه <queries>", xml.contains("<queries>"));
        assertTrue("فيه intent VIEW", xml.contains("android.intent.action.VIEW"));
        assertTrue("فيه scheme=geo", xml.contains("android:scheme=\"geo\""));
        assertTrue("فيه حزمة Google Maps", xml.contains("com.google.android.apps.maps"));
        assertFalse("مفيش QUERY_ALL_PACKAGES", xml.contains("QUERY_ALL_PACKAGES"));
        // الصلاحيات زي ما هي: مفيش أي صلاحية جديدة اتضافت مع التعديل ده.
        int perms = 0;
        int idx = 0;
        while ((idx = xml.indexOf("<uses-permission", idx)) >= 0) {
            perms++;
            idx++;
        }
        System.out.println("USES_PERMISSION_COUNT=" + perms);
        assertTrue("عدد الصلاحيات زي ما هو (١٨): " + perms, perms == 18);
    }
}
