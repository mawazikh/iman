package com.store.iman;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** اختيار الموقع: دولة ← محافظة/ولاية ← مدينة، مع بحث وتحديد تلقائي. */
public class LocationActivity extends BaseActivity {

    private TextView countryValue;
    private TextView adminValue;
    private LinearLayout adminBox;
    private LinearLayout cityBox;
    private EditText search;
    private String iso = "EG";
    private String adminKey = null;
    private String countryName = "";
    private TextView gpsStatus;
    private TextView gpsBtn;
    private boolean locating;
    private boolean receiverOn;

    /** أول ما الـGPS يتفتح أو الإذن يتوفر، بنحدد الموقع لوحدنا من غير أي دوس. */
    private final android.content.BroadcastReceiver gpsWatcher = new android.content.BroadcastReceiver() {
        @Override
        public void onReceive(android.content.Context c, android.content.Intent i) {
            locateNow();
        }
    };

    @Override
    protected void onResume() {
        super.onResume();
        if (!receiverOn) {
            try {
                registerReceiver(gpsWatcher, new android.content.IntentFilter(
                        android.location.LocationManager.PROVIDERS_CHANGED_ACTION));
                receiverOn = true;
            } catch (Throwable ignored) {
            }
        }
        locateNow();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (receiverOn) {
            try {
                unregisterReceiver(gpsWatcher);
            } catch (Throwable ignored) {
            }
            receiverOn = false;
        }
    }

    /** تحديد الموقع تلقائيًا: الحالة بتظهر في الكارت، والزرار مخفي وهو شغال. */
    private void locateNow() {
        if (locating) return;
        if (!LocationHelper.hasPermission(this)) {
            if (gpsStatus != null) gpsStatus.setText("محتاج إذن الموقع عشان أحدد المدينة والمواقيت لوحدي.");
            if (gpsBtn != null) gpsBtn.setText("اسمح بالوصول للموقع");
            return;
        }
        locating = true;
        if (gpsStatus != null) gpsStatus.setText("بيحدد موقعك…");
        if (gpsBtn != null) gpsBtn.setVisibility(View.GONE);
        LocationHelper.requestOnce(this, new LocationHelper.Callback() {
            @Override
            public void onLocation(double lat, double lon) {
                locating = false;
                prefs.setUseGps(true);
                prefs.setGpsCoords(lat, lon);
                PrayerScheduler.rescheduleAll(LocationActivity.this,
                        com.store.iman.sched.AlarmSync.Reason.LOCATION_CHANGED);
                LocationHelper.reverseGeocode(LocationActivity.this, lat, lon, new LocationHelper.LabelCallback() {
                    @Override
                    public void onLabel(String label) {
                        prefs.setGpsLabel(label);
                        if (gpsStatus != null) gpsStatus.setText(label);
                        if (gpsBtn != null) gpsBtn.setVisibility(View.VISIBLE);
                        PrayerScheduler.rescheduleAll(LocationActivity.this,
                                com.store.iman.sched.AlarmSync.Reason.LOCATION_CHANGED);
                    }
                });
            }

            @Override
            public void onError(String message) {
                locating = false;
                if (gpsStatus != null) {
                    gpsStatus.setText("مش قادر أحدد موقعك دلوقتي. اتأكد إن الـGPS مفتوح وجرّب تاني.");
                }
                if (gpsBtn != null) {
                    gpsBtn.setText("إعادة المحاولة");
                    gpsBtn.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    @Override
    protected String screenTitle() {
        return "الموقع";
    }

    @Override
    protected void build(LinearLayout body) {
        iso = prefs.getGeoIso();
        if (iso == null || iso.length() == 0) iso = "EG";

        LinearLayout current = Ui.card(this);
        current.addView(Ui.heading(this, "الموقع الحالي"));
        gpsStatus = Ui.paragraph(this, prefs.getLocationLabel());
        current.addView(gpsStatus);
        gpsBtn = Ui.button(this, "حدّد موقعي تلقائيًا (GPS)");
        gpsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!LocationHelper.hasPermission(LocationActivity.this)) {
                    LocationHelper.askPermission(LocationActivity.this);
                    return;
                }
                locateNow();
            }
        });
        current.addView(gpsBtn);
        body.addView(current);

        LinearLayout countryCard = Ui.card(this);
        countryCard.addView(Ui.heading(this, "الدولة"));
        LinearLayout crow = Ui.row(this);
        countryValue = Ui.text(this, "—", 15f, Ui.TEXT, true);
        countryValue.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView arrow = Ui.text(this, "▾", 15f, Ui.PRIMARY, false);
        crow.addView(countryValue);
        crow.addView(arrow);
        countryCard.addView(crow);
        countryCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickCountry();
            }
        });
        body.addView(countryCard);

        LinearLayout adminCard = Ui.card(this);
        adminCard.addView(Ui.heading(this, "المحافظة / الولاية"));
        adminValue = Ui.note(this, "الكل");
        adminCard.addView(adminValue);
        adminBox = Ui.column(this);
        adminCard.addView(adminBox);
        body.addView(adminCard);

        LinearLayout cityCard = Ui.card(this);
        cityCard.addView(Ui.heading(this, "المدينة"));
        search = new EditText(this);
        search.setHint("ابحث بالعربي أو الإنجليزي");
        search.setHintTextColor(Ui.MUTED);
        search.setTextColor(Ui.TEXT);
        search.setTextSize(15f);
        search.setSingleLine(true);
        search.setBackground(Ui.bgStroke(Ui.BG, Ui.DIVIDER, 10f, this));
        int p = dp(10);
        search.setPadding(p, p, p, p);
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                fillCities(s == null ? "" : s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        cityCard.addView(search);
        cityBox = Ui.column(this);
        cityCard.addView(cityBox);
        body.addView(cityCard);

        loadCountry();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code == LocationHelper.REQ_LOCATION) {
            if (LocationHelper.hasPermission(this)) {
                locateNow();
            } else {
                new AlertDialog.Builder(this)
                        .setMessage("مفيش إذن للموقع. مش مشكلة — اختار المحافظة والمدينة من تحت.")
                        .setPositiveButton("تمام", null).show();
            }
        }
    }

    private void pickCountry() {
        final List<GeoData.Country> list = GeoData.countries(this);
        String[] labels = new String[list.size()];
        for (int i = 0; i < list.size(); i++) labels[i] = list.get(i).display();
        new AlertDialog.Builder(this)
                .setTitle("اختار الدولة")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        iso = list.get(which).iso;
                        countryName = list.get(which).display();
                        adminKey = null;
                        prefs.setPrayerMethod(PrayerTimes.defaultMethodFor(iso));
                        loadCountry();
                    }
                })
                .show();
    }

    private void loadCountry() {
        GeoData.load(this, iso);
        for (GeoData.Country c : GeoData.countries(this)) {
            if (c.iso.equals(iso)) {
                countryName = c.display();
                break;
            }
        }
        if (countryName == null || countryName.length() == 0) countryName = iso;
        countryValue.setText(countryName);
        fillAdmins();
        fillCities("");
    }

    private void fillAdmins() {
        adminBox.removeAllViews();
        adminValue.setText(adminKey == null ? "الكل" : String.valueOf(GeoData.admins().get(adminKey)));
        LinearLayout allRow = Ui.row(this);
        allRow.setPadding(0, dp(8), 0, dp(8));
        TextView all = Ui.text(this, "كل المحافظات", 14f, adminKey == null ? Ui.PRIMARY : Ui.TEXT, adminKey == null);
        allRow.addView(all);
        allRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                adminKey = null;
                fillAdmins();
                fillCities(search.getText().toString());
            }
        });
        adminBox.addView(allRow);
        for (final Map.Entry<String, String> e : GeoData.admins().entrySet()) {
            LinearLayout row = Ui.row(this);
            row.setPadding(0, dp(8), 0, dp(8));
            boolean sel = e.getKey().equals(adminKey);
            TextView t = Ui.text(this, e.getValue(), 14f, sel ? Ui.PRIMARY : Ui.TEXT, sel);
            t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(t);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    adminKey = e.getKey();
                    fillAdmins();
                    fillCities(search.getText().toString());
                }
            });
            adminBox.addView(row);
            adminBox.addView(Ui.divider(this));
        }
    }

    private void fillCities(String query) {
        if (cityBox == null) return;
        cityBox.removeAllViews();
        List<GeoData.City> list = GeoData.search(query, adminKey, 80);
        if (list.isEmpty()) {
            cityBox.addView(Ui.note(this, "مفيش نتائج"));
            return;
        }
        for (final GeoData.City c : list) {
            LinearLayout row = Ui.row(this);
            row.setPadding(0, dp(10), 0, dp(10));
            LinearLayout col = Ui.column(this);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            col.addView(Ui.text(this, c.name, 15f, Ui.TEXT, true));
            String admin = GeoData.admins().get(c.adminKey);
            col.addView(Ui.text(this, (admin != null ? admin + " · " : "") + c.en, 11.5f, Ui.MUTED, false));
            row.addView(col);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    String admin = GeoData.admins().get(c.adminKey);
                    String label = c.name + (admin != null ? "، " + admin : "") + "، " + countryName;
                    prefs.setGeo(iso, label, c.lat, c.lon);
                    prefs.setUseGps(false);
                    PrayerScheduler.rescheduleAll(LocationActivity.this,
                            com.store.iman.sched.AlarmSync.Reason.LOCATION_CHANGED);
                    finish();
                }
            });
            cityBox.addView(row);
            cityBox.addView(Ui.divider(this));
        }
    }
}
