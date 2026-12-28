package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;

/**
 * مسار الطريق: تحليل رد OSRM، صياغة المسافة/الوقت، ورسم الخط جوه خريطة التطبيق.
 * كل الفحص من غير شبكة — الرد الجاهز بيتغذّى للتحليل، والمسار بيتحط في الكاش.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class RouteTest {

    // مسار قريب من المسجد (عشان يبان في اللقطة) وفيه لفّة واضحة: شرق ثم شمال.
    private static final String OSRM = "{\"code\":\"Ok\",\"routes\":[{\"distance\":3107.9,"
            + "\"duration\":317.1,\"geometry\":{\"type\":\"LineString\",\"coordinates\":"
            + "[[31.235500,30.044900],[31.236300,30.044900],[31.236300,30.045900],"
            + "[31.235500,30.045900]]}}]}";

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    @Test
    public void parsesOsrmResponse() {
        Route.Path p = Route.parse(OSRM);
        assertNotNull("المسار اتفهم", p);
        assertEquals("عدد النقاط", 4, p.points.size());
        assertEquals("أول نقطة lat", 30.044900, p.points.get(0)[0], 0.000001);
        assertEquals("أول نقطة lon", 31.235500, p.points.get(0)[1], 0.000001);
        assertEquals("المسافة", 3107.9, p.meters, 0.01);
        assertEquals("الوقت", 317.1, p.seconds, 0.01);
        assertTrue("مسار صالح", p.valid());
    }

    @Test
    public void brokenResponseIsNullNotACrash() {
        assertNull(Route.parse(null));
        assertNull(Route.parse("مش JSON"));
        assertNull(Route.parse("{\"code\":\"NoRoute\"}"));
        assertNull(Route.parse("{\"code\":\"Ok\",\"routes\":[]}"));
    }

    @Test
    public void summaryIsDistanceAndTimeInArabic() {
        String s = Route.summary(3107.9, 317.1);
        assertEquals("٣٫١ كم · حوالي ٥ دقيقة", s);
        assertEquals("٤٥٠ متر · حوالي ٣ دقيقة", Route.summary(448, 180));
    }

    @Test
    public void routeIsDrawnInsideTheAppMap() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Route.Path p = Route.parse(OSRM);
        assertNotNull(p);
        double ulat = 30.0449, ulon = 31.2355, lat = 30.0459, lon = 31.2355;
        Route.putForTest(ulat, ulon, lat, lon, p);

        Intent i = new Intent(ctx, MosqueMapActivity.class)
                .putExtra(MosqueMapActivity.EXTRA_NAME, "مسجد الاختبار")
                .putExtra(MosqueMapActivity.EXTRA_LAT, lat)
                .putExtra(MosqueMapActivity.EXTRA_LON, lon)
                .putExtra(MosqueMapActivity.EXTRA_USER_LAT, ulat)
                .putExtra(MosqueMapActivity.EXTRA_USER_LON, ulon);
        MosqueMapActivity a = Robolectric.buildActivity(MosqueMapActivity.class, i).setup().get();
        idle(900);

        View root = a.getWindow().getDecorView();
        int W = 1080, H = 1920;
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        idle(300);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        bmp.eraseColor(0xFF0E2B26);
        root.draw(new Canvas(bmp));
        File dir = new File("/tmp/route/");
        if (!dir.exists()) dir.mkdirs();
        File out = new File(dir, "1-mosque-route.png");
        FileOutputStream os = new FileOutputStream(out);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
        os.close();
        assertTrue("اللقطة فيها محتوى", out.length() > 5000);
        System.out.println("ROUTE_SHOT " + out + " bytes=" + out.length());
    }
}
