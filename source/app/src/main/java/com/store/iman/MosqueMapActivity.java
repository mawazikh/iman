package com.store.iman;

import android.content.ActivityNotFoundException;
import android.graphics.Canvas;
import android.graphics.Point;
import android.graphics.drawable.Drawable;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.preference.PreferenceManager;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.osmdroid.config.Configuration;
import org.osmdroid.config.IConfigurationProvider;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Overlay;
import org.osmdroid.views.overlay.Polyline;

/**
 * خريطة مسجد واحد: مكانه وموقع المستخدم والمسافة بينهم، وزرار «الاتجاهات» بيسلّم
 * الأمر لتطبيق الخرائط المثبّت على الجهاز. البلاطات من OpenStreetMap بمعرّف التطبيق
 * وبتتخزّن على الجهاز، فالشاشة بتفضل شغالة بعد أول فتح من غير نت.
 */
public class MosqueMapActivity extends BaseActivity {

    public static final String EXTRA_NAME = "name";
    public static final String EXTRA_STREET = "street";
    public static final String EXTRA_LAT = "lat";
    public static final String EXTRA_LON = "lon";
    public static final String EXTRA_USER_LAT = "ulat";
    public static final String EXTRA_USER_LON = "ulon";

    private String name = "";
    private String street = "";
    private double lat, lon;
    private double ulat, ulon;
    private boolean haveUser;

    @Override
    protected String screenTitle() {
        return "موقع المسجد";
    }

    @Override
    protected void build(LinearLayout body) {
        Intent it = getIntent();
        if (it != null) {
            name = it.getStringExtra(EXTRA_NAME) == null ? "" : it.getStringExtra(EXTRA_NAME);
            street = it.getStringExtra(EXTRA_STREET) == null ? "" : it.getStringExtra(EXTRA_STREET);
            lat = it.getDoubleExtra(EXTRA_LAT, 0);
            lon = it.getDoubleExtra(EXTRA_LON, 0);
            ulat = it.getDoubleExtra(EXTRA_USER_LAT, 0);
            ulon = it.getDoubleExtra(EXTRA_USER_LON, 0);
            haveUser = it.hasExtra(EXTRA_USER_LAT) && it.hasExtra(EXTRA_USER_LON);
        }
        body.addView(mapCard());
        body.addView(infoCard());
        loadRoute();   // المسار جوه الخريطة، والخط المستقيم بديل لو فشل
    }

    /** الخريطة في كارت بنفس شكل باقي الشاشة، بارتفاع ثابت جوه التمرير. */
    private View mapCard() {
        FrameLayout frame = new FrameLayout(this);
        frame.setBackground(Ui.bgStroke(Ui.CARD, Ui.DIVIDER, 14f, this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(380));
        lp.bottomMargin = dp(12);
        frame.setLayoutParams(lp);

        try {
            // معرّف التطبيق في هيدر البلاطات: شرط سياسة استخدام بلاطات OSM.
            IConfigurationProvider cfg = Configuration.getInstance();
            SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(this);
            cfg.load(this, sp);
            cfg.setUserAgentValue(getPackageName() + "/" + BuildConfig.VERSION_NAME);
            // الكاش على الجهاز: أول فتح بيحمّل، وبعدها الشاشة بتفتح من غير نت.
            cfg.setTileFileSystemCacheMaxBytes(200L * 1024 * 1024);

            MapView map = new MapView(this);
            map.setTileSource(TileSourceFactory.MAPNIK);
            map.setMultiTouchControls(true);
            map.setTilesScaledToDpi(true);
            map.getController().setZoom(16.5d);
            map.getController().setCenter(new GeoPoint(lat, lon));

            map.getOverlays().add(new Pin(new GeoPoint(lat, lon),
                    getResources().getDrawable(R.drawable.ic_mosque_pin), true));

            this.map = map;
            if (haveUser) {
                map.getOverlays().add(new Pin(new GeoPoint(ulat, ulon),
                        getResources().getDrawable(R.drawable.ic_me_dot), false));

                // خط مستقيم على طول: ده اللي بيبان لو المسار ماوصلش.
                straight = new Polyline(map);
                straight.setPoints(java.util.Arrays.asList(
                        new GeoPoint(ulat, ulon), new GeoPoint(lat, lon)));
                straight.getOutlinePaint().setColor(0xFFD9BA74);
                straight.getOutlinePaint().setStrokeWidth(dp(2));
                map.getOverlays().add(0, straight);
            }

            frame.addView(map, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } catch (Throwable t) {
            t.printStackTrace();
            // لو الخريطة نفسها وقعت (جهاز قديم أو بلاطات مش متاحة) بنقولها بصراحة.
            TextView note = Ui.text(this, "الخريطة مش متاحة على الجهاز ده", 13f, Ui.MUTED, false);
            note.setGravity(Gravity.CENTER);
            frame.addView(note, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        return frame;
    }

    private View infoCard() {
        LinearLayout card = Ui.card(this);
        String title = name.length() == 0 ? "مسجد بدون اسم" : name;
        card.addView(Ui.text(this, title, 16f, name.length() == 0 ? Ui.TEXT : Ui.PRIMARY, true));
        if (street.length() > 0) {
            TextView s = Ui.text(this, street, 12.5f, Ui.MUTED, false);
            s.setPadding(0, dp(3), 0, 0);
            card.addView(s);
        }
        if (haveUser) {
            int m = (int) Math.round(distance(ulat, ulon, lat, lon));
            distanceLine = Ui.text(this, "المسافة " + ArabicNum.of(m) + " م على الخط المستقيم",
                    12.5f, Ui.MUTED, false);
            distanceLine.setPadding(0, dp(6), 0, 0);
            card.addView(distanceLine);
        }

        TextView go = Ui.text(this, "الاتجاهات", 15f, 0xFF0E2B26, true);
        go.setGravity(Gravity.CENTER);
        go.setBackground(Ui.bg(Ui.PRIMARY, 12f, this));
        go.setPadding(dp(18), dp(12), dp(18), dp(12));
        go.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                directions();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        go.setLayoutParams(lp);
        card.addView(go);
        return card;
    }

    /**
     * «الاتجاهات» بقت جوه التطبيق: بتكبّر الخريطة على المسار المرسوم (أو على
     * النقطتين لو المسار لسه مجاش). مفيش تطبيق خرائط خارجي بيتفتح، ومفيش خروج
     * من التطبيق خالص.
     */
    private void directions() {
        if (map == null) return;
        java.util.List<GeoPoint> pts = new java.util.ArrayList<GeoPoint>();
        if (routeLine != null) pts.addAll(routeLine.getActualPoints());
        if (pts.size() < 2) {
            if (haveUser) pts.add(new GeoPoint(ulat, ulon));
            pts.add(new GeoPoint(lat, lon));
        }
        if (pts.size() < 2) return;
        org.osmdroid.util.BoundingBox bb =
                org.osmdroid.util.BoundingBox.fromGeoPoints(pts).increaseByScale(1.35f);
        map.getController().animateTo(bb.getCenterWithDateLine());
        map.zoomToBoundingBox(bb, true, dp(28));
        map.invalidate();
        if (distanceLine != null && routeLine == null && route == null) {
            distanceLine.setText("المسافة " + ArabicNum.of(
                    (int) Math.round(distance(ulat, ulon, lat, lon)))
                    + " م على الخط المستقيم — المسار مش متاح دلوقتي");
        }
    }

    /** دبوس على الخريطة برمز من موارد التطبيق — مش رمز المكتبة الافتراضي. */
    private MapView map;
    private Polyline straight;
    /** آخر مسار مرسوم جوه الخريطة (لو المصدر رجّع مسار). */
    private Polyline routeLine;
    private Route.Path route;
    private TextView distanceLine;

    /**
     * بيطلب مسار الطريق من OSRM ويرسمه جوه الخريطة (خط دهبي أتخن من المستقيم).
     * لو فشل أو عدّى الوقت: بيسيب الخط المستقيم والمسافة زي ما هم — مفيش تطبيق
     * خرائط بيتفتح، ومفيش شاشة بتعلّق.
     */
    private void loadRoute() {
        if (!haveUser || map == null) return;
        final Route.Path hit = Route.cached(ulat, ulon, lat, lon);
        if (hit != null) {
            showRoute(hit);
            return;
        }
        if (distanceLine != null) {
            distanceLine.setText("بنجهّز المسار…");
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                final Route.Path p = Route.fetch(ulat, ulon, lat, lon);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (p == null) {
                            if (distanceLine != null) {
                                distanceLine.setText("المسافة " + ArabicNum.of(
                                        (int) Math.round(distance(ulat, ulon, lat, lon)))
                                        + " م على الخط المستقيم — المسار مش متاح دلوقتي");
                            }
                            return;
                        }
                        showRoute(p);
                    }
                });
            }
        }, "route").start();
    }

    private void showRoute(Route.Path p) {
        if (map == null || p == null || !p.valid()) return;
        if (straight != null) map.getOverlays().remove(straight);
        route = p;
        Polyline line = new Polyline(map);
        java.util.List<GeoPoint> pts = new java.util.ArrayList<GeoPoint>();
        for (double[] xy : p.points) pts.add(new GeoPoint(xy[0], xy[1]));
        line.setPoints(pts);
        line.getOutlinePaint().setColor(0xFFD9BA74);
        line.getOutlinePaint().setStrokeWidth(dp(4));
        map.getOverlays().add(0, line);
        routeLine = line;
        map.invalidate();
        if (distanceLine != null) distanceLine.setText(Route.summary(p.meters, p.seconds));
    }

    private static class Pin extends Overlay {
        private final GeoPoint at;
        private final Drawable icon;
        private final boolean above;

        Pin(GeoPoint at, Drawable icon, boolean above) {
            this.at = at;
            this.icon = icon;
            this.above = above;
        }

        @Override
        public void draw(final Canvas canvas, final MapView map, final boolean shadow) {
            if (shadow || icon == null) return;
            Point px = new Point();
            map.getProjection().toPixels(at, px);
            int w = icon.getIntrinsicWidth() > 0 ? icon.getIntrinsicWidth() : 28;
            int h = icon.getIntrinsicHeight() > 0 ? icon.getIntrinsicHeight() : 36;
            if (above) {
                icon.setBounds(px.x - w / 2, px.y - h, px.x + w / 2, px.y);
            } else {
                icon.setBounds(px.x - w / 2, px.y - h / 2, px.x + w / 2, px.y + h / 2);
            }
            icon.draw(canvas);
        }
    }

    private static double distance(double la1, double lo1, double la2, double lo2) {
        double r = 6371000d;
        double p1 = Math.toRadians(la1), p2 = Math.toRadians(la2);
        double dp = p2 - p1, dl = Math.toRadians(lo2 - lo1);
        double a = Math.sin(dp / 2) * Math.sin(dp / 2)
                + Math.cos(p1) * Math.cos(p2) * Math.sin(dl / 2) * Math.sin(dl / 2);
        return 2 * r * Math.asin(Math.sqrt(a));
    }
}
