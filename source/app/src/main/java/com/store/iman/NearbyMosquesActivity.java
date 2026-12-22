package com.store.iman;

import android.content.Context;
import android.content.Intent;
import android.location.Location;
import android.location.LocationManager;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * «المساجد القريبة»: قايمة (مش خريطة) مرتبة بالمسافة من موقع المستخدم، وكل سطر فيه اسم
 * المسجد أو «مسجد بدون اسم» مع الشارع لو موجود في OSM، والمسافة على الخط المستقيم،
 * وسهم بيشاور من المستخدم على المسجد. الأسماء والمسافات من بيانات OSM المسجّلة في الأصل.
 */
public class NearbyMosquesActivity extends BaseActivity {

    /** نقطة الموقع اللي بنحسب منها — الاختبار بيمرّرها، والتطبيق بياخدها من الجهاز. */
    public static final String EXTRA_LAT = "lat";
    public static final String EXTRA_LON = "lon";

    private static final int[] RADII = {2000, 5000, 15000};
    private static final int LIMIT = 12;

    private int radius = RADII[0];
    private double lat, lon;
    private boolean havePoint;
    private final List<M> all = new ArrayList<M>();

    /** مسجد واحد من الملف: اسمه وشارعه وإحداثياته. */
    static class M {
        String n;
        String s;
        double lat, lon;
        double dist;
    }

    @Override
    protected String screenTitle() {
        return "المساجد القريبة";
    }

    @Override
    protected void build(LinearLayout body) {
        load();
        findPoint();
        render();
    }

    private void load() {
        if (!all.isEmpty()) return;
        try {
            InputStream in = getAssets().open("mosques_dokki.json");
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int k;
            while ((k = in.read(buf)) > 0) bo.write(buf, 0, k);
            in.close();
            JSONArray arr = new JSONArray(new String(bo.toByteArray(), "UTF-8"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                M m = new M();
                m.n = o.optString("n", "");
                m.s = o.optString("s", "");
                m.lat = o.optDouble("lat");
                m.lon = o.optDouble("lon");
                all.add(m);
            }
        } catch (Throwable ignored) {
        }
    }

    /** الموقع: اللي جاي مع الأمر، وإلا آخر موقع معروف من الجهاز. */
    private void findPoint() {
        Intent it = getIntent();
        if (it != null && it.hasExtra(EXTRA_LAT) && it.hasExtra(EXTRA_LON)) {
            lat = it.getDoubleExtra(EXTRA_LAT, 0);
            lon = it.getDoubleExtra(EXTRA_LON, 0);
            havePoint = true;
            return;
        }
        try {
            LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
            Location best = null;
            for (String p : new String[]{LocationManager.GPS_PROVIDER,
                    LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER}) {
                Location l = lm.getLastKnownLocation(p);
                if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
            }
            if (best != null) {
                lat = best.getLatitude();
                lon = best.getLongitude();
                havePoint = true;
            }
        } catch (Throwable ignored) {
        }
    }

    private void render() {
        body.removeAllViews();
        if (!havePoint) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.text(this, "محتاجين موقعك عشان نعرض المساجد القريبة", 15f, Ui.TEXT, true));
            body.addView(card);
            return;
        }

        List<M> near = new ArrayList<M>();
        for (M m : all) {
            m.dist = distance(lat, lon, m.lat, m.lon);
            if (m.dist <= radius) near.add(m);
        }
        Collections.sort(near, new Comparator<M>() {
            @Override
            public int compare(M a, M b) {
                return Double.compare(a.dist, b.dist);
            }
        });

        LinearLayout head = Ui.card(this);
        head.addView(Ui.text(this, "أقرب المساجد لموقعك", 16f, Ui.PRIMARY, true));
        TextView sub = Ui.text(this, "المسافات على الخط المستقيم، مش مسافة مشي. النطاق "
                + km(radius), 12f, Ui.MUTED, false);
        sub.setPadding(0, dp(4), 0, 0);
        head.addView(sub);
        body.addView(head);

        if (near.isEmpty()) {
            emptyState();
            return;
        }

        int shown = Math.min(LIMIT, near.size());
        for (int i = 0; i < shown; i++) body.addView(rowView(near.get(i)));

        TextView foot = Ui.text(this, "المسافات والبيانات من OpenStreetMap", 11f, Ui.MUTED, false);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, dp(6), 0, 0);
        body.addView(foot);
    }

    /** حالة التغطية القليلة: سطر واضح + توسيع النطاق، مفيش شاشة فاضية ولا طريق مسدود. */
    private void emptyState() {
        LinearLayout card = Ui.card(this);
        TextView msg = Ui.text(this, "لم نعثر على مساجد مسجلة بالقرب منك", 15f, Ui.TEXT, true);
        card.addView(msg);
        TextView hint = Ui.text(this, "وسّع النطاق:", 12.5f, Ui.MUTED, false);
        hint.setPadding(0, dp(8), 0, dp(8));
        card.addView(hint);

        LinearLayout chips = Ui.row(this);
        chips.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        for (int i = 0; i < RADII.length; i++) {
            final int r = RADII[i];
            boolean on = r == radius;
            TextView c = Ui.text(this, km(r), 13f, on ? 0xFF0E2B26 : Ui.PRIMARY, true);
            c.setGravity(Gravity.CENTER);
            c.setBackground(Ui.bgStroke(on ? Ui.PRIMARY : 0x331E4A40,
                    on ? Ui.PRIMARY : 0x59D9BA74, 18f, this));
            c.setPadding(dp(16), dp(7), dp(16), dp(7));
            c.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    radius = r;
                    render();
                    scroll.scrollTo(0, 0);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = dp(8);
            c.setLayoutParams(lp);
            chips.addView(c);
        }
        card.addView(chips);
        body.addView(card);
    }

    /** سطر مسجد: الاسم (أو «مسجد بدون اسم» + الشارع)، المسافة، والسهم ناحية المسجد. */
    private View rowView(final M m) {
        LinearLayout card = Ui.card(this);
        LinearLayout row = Ui.row(this);

        LinearLayout col = Ui.column(this);
        String name = m.n == null || m.n.trim().length() == 0 ? "مسجد بدون اسم" : m.n.trim();
        boolean unnamed = name.equals("مسجد بدون اسم");
        TextView t = Ui.text(this, name, 15.5f, unnamed ? Ui.TEXT : Ui.PRIMARY, true);
        col.addView(t);
        String street = m.s == null ? "" : m.s.trim();
        if (street.length() > 0) {
            TextView s = Ui.text(this, street, 12f, Ui.MUTED, false);
            s.setPadding(0, dp(3), 0, 0);
            col.addView(s);
        }
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        col.setLayoutParams(clp);
        row.addView(col);

        TextView dist = Ui.text(this, ArabicNum.of((int) Math.round(m.dist)) + " م", 13f,
                Ui.MUTED, false);
        dist.setPadding(0, 0, dp(6), 0);
        row.addView(dist);

        row.addView(arrow(bearing(lat, lon, m.lat, m.lon)));
        card.addView(row);
        return card;
    }

    /** دايرة صغيرة فيها سهم بيتلف على اتجاه المسجد من المستخدم. */
    private View arrow(double deg) {
        FrameLayout box = new FrameLayout(this);
        box.setBackground(Ui.bgStroke(0x1AF1E9D6, 0x59D9BA74, 17f, this));
        TextView a = Ui.text(this, "\u2191", 15f, Ui.PRIMARY, true);
        a.setGravity(Gravity.CENTER);
        a.setRotation((float) deg);
        box.addView(a, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(34), dp(34));
        lp.leftMargin = dp(10);
        box.setLayoutParams(lp);
        return box;
    }

    private String km(int metres) {
        return ArabicNum.of(metres / 1000) + " كم";
    }

    private static double distance(double la1, double lo1, double la2, double lo2) {
        double r = 6371000d;
        double p1 = Math.toRadians(la1), p2 = Math.toRadians(la2);
        double dp = p2 - p1, dl = Math.toRadians(lo2 - lo1);
        double a = Math.sin(dp / 2) * Math.sin(dp / 2)
                + Math.cos(p1) * Math.cos(p2) * Math.sin(dl / 2) * Math.sin(dl / 2);
        return 2 * r * Math.asin(Math.sqrt(a));
    }

    private static double bearing(double la1, double lo1, double la2, double lo2) {
        double p1 = Math.toRadians(la1), p2 = Math.toRadians(la2);
        double dl = Math.toRadians(lo2 - lo1);
        double y = Math.sin(dl) * Math.cos(p2);
        double x = Math.cos(p1) * Math.sin(p2) - Math.sin(p1) * Math.cos(p2) * Math.cos(dl);
        return (Math.toDegrees(Math.atan2(y, x)) + 360d) % 360d;
    }
}
