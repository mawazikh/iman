package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.ClipboardManager;
import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

/** زرار الاتجاهات: سلسلة بدائل، وآخر حل نسخ الإحداثيات بدل رسالة «مفيش تطبيق». */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class DirectionsTest {

    @Test
    public void geoUriCarriesThePointAndTheName() {
        String u = Directions.geoUri(30.0459, 31.2243, "مسجد الحسين");
        assertTrue("geo: " + u, u.startsWith("geo:30.0459,31.2243?q=30.0459,31.2243("));
        assertTrue("فيه الاسم", u.contains("%D9%85"));
    }

    @Test
    public void browserUrlsAreRealDirectionsLinks() {
        assertTrue(Directions.googleUrl(30.0, 31.0).startsWith("https://www.google.com/maps/dir/?api=1&destination=30.0,31.0"));
        assertTrue(Directions.osmUrl(30.0, 31.0).contains("openstreetmap.org/directions"));
    }

    @Test
    public void withNothingInstalledItCopiesTheCoordinates() {
        Context ctx = RuntimeEnvironment.getApplication();
        // ولا تطبيق ولا متصفح: أي intent هيرجع null
        Shadows.shadowOf((android.app.Application) ctx).checkActivities(true);
        Activity a = Robolectric.buildActivity(android.app.Activity.class).setup().get();
        int result = Directions.open(a, 30.0459, 31.2243, "مسجد");
        assertEquals("آخر حل = نسخ الإحداثيات", Directions.CLIPBOARD, result);
        ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
        assertNotNull("الـclipboard شغال", cm);
        assertNotNull("فيه محتوى", cm.getPrimaryClip());
        String text = cm.getPrimaryClip().getItemAt(0).coerceToText(ctx).toString();
        assertEquals("30.0459,31.2243", text);
    }
}
