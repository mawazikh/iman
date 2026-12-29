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

/**
 * «المساجد القريبة»: قايمة (مش خريطة) مرتبة بالمسافة من موقع المستخدم. البيانات من
 * باكندل مصر جوه التطبيق، أو باك البلد المنزّل — مفيش استعلام حيّ على الشبكة
 * يكون بره المغطّى — وكل الحالات بتعرض نفس الشاشة.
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
    private MosqueRepo.Result result;
    private boolean loading;

    @Override
    protected String screenTitle() {
        return "المساجد القريبة";
    }

    @Override
    protected void build(LinearLayout body) {
        findPoint();
        render();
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

    private void load() {
        if (loading) return;
        loading = true;
        final double la = lat, lo = lon;
        final int r = radius;
        new Thread(new Runnable() {
            @Override
            public void run() {
                final MosqueRepo.Result res = MosqueRepo.near(NearbyMosquesActivity.this, la, lo, r, LIMIT);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        loading = false;
                        result = res;
                        render();
                    }
                });
            }
        }).start();
    }

    /** فحص نسخة البيانات مرة في اليوم، في الخلفية، من غير ما الشاشة تستنى. */
    private void refreshQuietly() {
        final double la = lat, lo = lon;
        new Thread(new Runnable() {
            @Override
            public void run() {
                MosqueRepo.refreshIfDue(NearbyMosquesActivity.this, la, lo);
            }
        }).start();
    }

    private void render() {
        body.removeAllViews();
        if (!havePoint) {
            LinearLayout card = Ui.card(this);
            // حالة «مفيش موقع» صريحة: مفيش زرار خرائط أصلاً (مفيش رابط بإحداثيات وهمية).
            card.addView(Ui.text(this, "مفيش موقع محدد — محتاجين موقعك عشان نعرض المساجد القريبة "
                    + "ونفتح الخريطة على مساجد حواليك.", 15f, Ui.TEXT, true));
            body.addView(card);
            return;
        }

        if (result == null) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.text(this, "بنجيب المساجد القريبة…", 15f, Ui.MUTED, false));
            body.addView(card);
            load();
            return;
        }

        LinearLayout head = Ui.card(this);
        head.addView(Ui.text(this, "أقرب المساجد لموقعك", 16f, Ui.PRIMARY, true));
        TextView sub = Ui.text(this, "المسافات على الخط المستقيم، مش مسافة مشي. النطاق "
                + km(radius), 12f, Ui.MUTED, false);
        sub.setPadding(0, dp(4), 0, 0);
        head.addView(sub);
        head.addView(mapsButton());
        body.addView(head);

        if (result.list.isEmpty()) {
            emptyState();
            return;
        }

        for (MosqueRepo.M m : result.list) body.addView(rowView(m));

        String foot = result.live ? "بيانات مباشرة من OpenStreetMap"
                : "المسافات والبيانات من OpenStreetMap";
        TextView f = Ui.text(this, foot, 11f, Ui.MUTED, false);
        f.setGravity(Gravity.CENTER);
        f.setPadding(0, dp(6), 0, 0);
        body.addView(f);
    }

    /**
     * زر البحث عن مساجد على Google Maps — بيفتح بحث حوالين إحداثيات المستخدم
     * (geo:lat,lon?q=mosques)، ولو مفيش تطبيق يفتحه بيروح لرابط الويب.
     * شغال دايمًا، حتى من غير إنترنت: تطبيق الخرائط مش محتاج نت عشان يفتح.
     */
    private View mapsButton() {
        // نفس الإحداثيات اللي الشاشة بتحسب بيها المسافات — مش قيمة تانية.
        boolean have = lat != 0.0 || lon != 0.0;
        final double la = have ? lat : prefs.getLat();
        final double lo = have ? lon : prefs.getLon();
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        if (!MosqueMaps.hasLocation(la, lo)) {
            // مفيش موقع محدد (٠/٠ أو غير صالح): مفيش زرار بيفتح رابط بإحداثيات وهمية.
            TextView none = Ui.note(this, "مفيش موقع محدد — محتاجين موقعك عشان نفتح الخريطة على مساجد حواليك.");
            none.setContentDescription("مفيش موقع محدد");
            none.setLayoutParams(lp);
            return none;
        }
        android.widget.Button b = Ui.button(this, "البحث عن مساجد على Google Maps");
        b.setLayoutParams(lp);
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!MosqueMaps.open(NearbyMosquesActivity.this, la, lo)) {
                    AlarmLog.note(NearbyMosquesActivity.this,
                            "زر خرائط المساجد: مفيش تطبيق يفتح الخريطة");
                }
            }
        });
        return b;
    }

    /** حالة التغطية القليلة: سطر واضح + توسيع النطاق، مفيش شاشة فاضية ولا طريق مسدود. */
    private void emptyState() {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.text(this, "لم نعثر على مساجد مسجلة بالقرب منك", 15f, Ui.TEXT, true));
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
                    result = null;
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
    private View rowView(final MosqueRepo.M m) {
        LinearLayout card = Ui.card(this);
        LinearLayout row = Ui.row(this);

        LinearLayout col = Ui.column(this);
        String name = m.n == null || m.n.trim().length() == 0 ? "مسجد بدون اسم" : m.n.trim();
        boolean unnamed = name.equals("مسجد بدون اسم");
        col.addView(Ui.text(this, name, 15.5f, unnamed ? Ui.TEXT : Ui.PRIMARY, true));
        String street = m.s == null ? "" : m.s.trim();
        if (street.length() > 0) {
            TextView s = Ui.text(this, street, 12f, Ui.MUTED, false);
            s.setPadding(0, dp(3), 0, 0);
            col.addView(s);
        }
        col.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(col);

        TextView dist = Ui.text(this, ArabicNum.of((int) Math.round(m.dist)) + " م", 13f,
                Ui.MUTED, false);
        dist.setPadding(0, 0, dp(6), 0);
        row.addView(dist);

        row.addView(arrow(bearing(lat, lon, m.lat, m.lon)));
        card.addView(row);

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent it = new Intent(NearbyMosquesActivity.this, MosqueMapActivity.class);
                it.putExtra(MosqueMapActivity.EXTRA_NAME, m.n == null ? "" : m.n);
                it.putExtra(MosqueMapActivity.EXTRA_STREET, m.s == null ? "" : m.s);
                it.putExtra(MosqueMapActivity.EXTRA_LAT, m.lat);
                it.putExtra(MosqueMapActivity.EXTRA_LON, m.lon);
                it.putExtra(MosqueMapActivity.EXTRA_USER_LAT, lat);
                it.putExtra(MosqueMapActivity.EXTRA_USER_LON, lon);
                startActivity(it);
            }
        });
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

    private static double bearing(double la1, double lo1, double la2, double lo2) {
        double p1 = Math.toRadians(la1), p2 = Math.toRadians(la2);
        double dl = Math.toRadians(lo2 - lo1);
        double y = Math.sin(dl) * Math.cos(p2);
        double x = Math.cos(p1) * Math.sin(p2) - Math.sin(p1) * Math.cos(p2) * Math.cos(dl);
        return (Math.toDegrees(Math.atan2(y, x)) + 360d) % 360d;
    }
}
