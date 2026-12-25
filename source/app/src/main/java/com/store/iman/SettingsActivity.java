package com.store.iman;

import android.content.Intent;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** الإعدادات: الموقع، الأذان، الإقامة، السحور، الوضع الليلي. */
public class SettingsActivity extends BaseActivity {

    private TextView status;
    private android.widget.CheckBox guardBox;
    private TextView countryValue;
    private TextView govValue;
    private TextView cityValue;
    private TextView soundValue;
    private TextView iqamaValue;
    private TextView hijriValue;
    private TextView hijriPreview;
    private TextView hijriSource;

    private List<String> govs;
    private int govIndex;

    private Button gpsBtn;
    /** صف «الإشعارات»: حالته بتعكس الواقع (مفتاح المستخدم + حالة النظام) مش المفتاح بس. */
    private CheckBox notifBox;
    private boolean locating;
    private boolean receiverOn;
    private final android.content.BroadcastReceiver gpsWatcher = new android.content.BroadcastReceiver() {
        @Override
        public void onReceive(android.content.Context c, android.content.Intent i) {
            askGps();
        }
    };

    private interface Pick {
        void onPick(int index);
    }

    @Override
    protected String screenTitle() {
        return "الإعدادات";
    }

    @Override
    protected void build(LinearLayout body) {
        body.addView(locationCard());
        body.addView(methodCard());
        body.addView(hijriCard());
        body.addView(generalCard());
    }

    private View locationCard() {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.heading(this, "الموقع"));
        status = Ui.note(this, prefs.getLocationLabel());
        card.addView(status);

        gpsBtn = Ui.button(this, "إعادة المحاولة");
        gpsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!LocationHelper.hasPermission(SettingsActivity.this)) {
                    LocationHelper.askPermission(SettingsActivity.this);
                    return;
                }
                if (!LocationHelper.isGpsEnabled(SettingsActivity.this)) {
                    LocationHelper.openGpsSettings(SettingsActivity.this);
                    return;
                }
                askGps();
            }
        });
        gpsBtn.setVisibility(View.GONE);
        card.addView(gpsBtn);
        // شاشة الموقع نفسها اتشالت من شبكة الرئيسية، فبقت بتتفتح من هنا.
        android.widget.Button open = Ui.button(this, "اختيار المدينة والموقع");
        open.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(SettingsActivity.this, LocationActivity.class));
            }
        });
        card.addView(open);
        return card;
    }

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
        askGps();
        // الرجوع من إعدادات النظام: الصف لازم يعكس الواقع الجديد مش الحالة القديمة.
        if (notifBox != null) {
            boolean on = notificationsReallyOn();
            if (notifBox.isChecked() != on) notifBox.setChecked(on);
        }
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

    private void applyCity(EgyptLocations.City city) {
        prefs.setUseGps(false);
        prefs.setCityId(city.id());
        afterChange();
    }

    private void askGps() {
        if (locating) return;
        if (!LocationHelper.hasPermission(this)) {
            status.setText("محتاج إذن الموقع عشان أحدد المدينة والمواقيت لوحدي.");
            gpsBtn.setText("اسمح بالوصول للموقع");
            gpsBtn.setVisibility(View.VISIBLE);
            return;
        }
        if (!LocationHelper.isGpsEnabled(this)) {
            status.setText("الـGPS مقفول في الموبايل. أول ما تفتحه هحدد موقعك لوحدي.");
            gpsBtn.setText("افتح إعدادات الموقع");
            gpsBtn.setVisibility(View.VISIBLE);
            return;
        }
        locating = true;
        gpsBtn.setVisibility(View.GONE);
        status.setText("بيحدد موقعك…");
        LocationHelper.requestOnce(this, new LocationHelper.Callback() {
            @Override
            public void onLocation(final double lat, final double lon) {
                prefs.setUseGps(true);
                prefs.setGpsCoords(lat, lon);
                status.setText("جاري تحديد اسم المكان…");
                LocationHelper.reverseGeocode(SettingsActivity.this, lat, lon, new LocationHelper.LabelCallback() {
                    @Override
                    public void onLabel(String label) {
                        locating = false;
                        prefs.setGpsLabel(label);
                        status.setText(label);
                        afterChange();
                    }
                });
            }

            @Override
            public void onError(String message) {
                locating = false;
                status.setText("مش قادر أحدد موقعك دلوقتي. اتأكد إن الـGPS مفتوح.");
                gpsBtn.setText("إعادة المحاولة");
                gpsBtn.setVisibility(View.VISIBLE);
            }
        });
    }

    private View methodCard() {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.heading(this, "طريقة حساب المواقيت"));

        final PrayerTimes.Method[] all = PrayerTimes.METHODS;
        final String[] labels = new String[all.length];
        for (int i = 0; i < all.length; i++) labels[i] = all[i].name;
        final TextView value = pickerValue(PrayerTimes.method(prefs.getPrayerMethod()).name);
        card.addView(pickerRow("الطريقة", value, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int sel = 0;
                for (int i = 0; i < all.length; i++) {
                    if (all[i].id.equals(prefs.getPrayerMethod())) sel = i;
                }
                choose("طريقة الحساب", labels, sel, new Pick() {
                    @Override
                    public void onPick(int index) {
                        prefs.setPrayerMethod(all[index].id);
                        value.setText(all[index].name);
                        afterChange();
                    }
                });
            }
        }));

        return card;
    }

    private View hijriCard() {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.heading(this, "التقويم الهجري"));

        final String iso = prefs.getGeoIso();
        String country = iso;
        for (GeoData.Country co : GeoData.countries(this)) {
            if (co.iso.equals(iso)) {
                country = co.display();
                break;
            }
        }
        final int auto = HijriOffsets.auto(this, iso);

        

        final int AUTO = 0;
        final int[] shifts = {0, 1, 2, -1, -2};
        final String[] labels = {"الحساب الفلكي", "+ يوم", "+ يومين", "- يوم", "- يومين"};

        int currentIndex = prefs.hasManualHijriOffset() ? indexOf(shifts, prefs.getHijriOffset()) : 0;
        if (currentIndex < 0) currentIndex = 0;
        hijriValue = pickerValue(labels[currentIndex]);
        card.addView(pickerRow("طريقة الحساب", hijriValue, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int idx = prefs.hasManualHijriOffset() ? indexOf(shifts, prefs.getHijriOffset()) : 0;
                if (idx < 0) idx = 0;
                choose("طريقة الحساب", labels, idx, new Pick() {
                    @Override
                    public void onPick(int index) {
                        if (shifts[index] == AUTO) {
                            prefs.clearManualHijriOffset();
                        } else {
                            prefs.setHijriOffset(shifts[index]);
                        }
                        HijriDate.applyOffset(prefs);
                        hijriValue.setText(labels[index]);
                        if (hijriPreview != null) {
                            hijriPreview.setText("النهاردة: " + HijriDate.format(System.currentTimeMillis()));
                        }
                        if (hijriSource != null) hijriSource.setText(HijriSync.sourceLabel(SettingsActivity.this));
                    }
                });
            }
        }));



        if (HijriOffsets.isStale(this)) {
            String when = HijriOffsets.updated(this);
            long ms = 0;
            try {
                int y = Integer.parseInt(when.substring(0, 4));
                int m = Integer.parseInt(when.substring(5, 7));
                int d = Integer.parseInt(when.substring(8, 10));
                java.util.Calendar cal = java.util.Calendar.getInstance();
                cal.clear();
                cal.set(y, m - 1, d, 0, 0, 0);
                ms = cal.getTimeInMillis();
            } catch (Throwable ignored) {
            }
            String shown = ms > 0 ? HijriDate.gregorianShort(ms) : when;
            card.addView(Ui.note(this, "الجدول ده آخر تحديث له في " + shown + ". لو التاريخ مش مطابق "
                    + "لإعلان دار الإفتاء، عدّله من هنا (± يومين)."));
        }

        

        CheckBox online = check("طابق الرؤية الشرعية", prefs.isHijriOnline());
        online.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                prefs.setHijriOnline(checked);
                if (!checked) prefs.clearHijriSync();
                HijriDate.applyOffset(prefs);
                if (hijriSource != null) hijriSource.setText(HijriSync.sourceLabel(SettingsActivity.this));
                if (hijriPreview != null) {
                    hijriPreview.setText("النهاردة: " + HijriDate.format(System.currentTimeMillis()));
                }
            }
        });
        card.addView(online);

        
        return card;
    }

    private View generalCard() {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.heading(this, "عام"));

        notifBox = check("الإشعارات", notificationsReallyOn());
        notifBox.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                if (!checked) {
                    prefs.setNotificationsOn(false);
                    AlarmLog.note(SettingsActivity.this, "الإشعارات: المستخدم قفلها من الإعدادات");
                    return;
                }
                prefs.setNotificationsOn(true);
                // مفتوح في التطبيق بس النظام مانع (إذن أو قناة): نوديه يصلّحها بنفسه.
                if (!Notifications.systemAllows(SettingsActivity.this)) {
                    openNotificationSettings();
                }
            }
        });
        card.addView(notifBox);

        // حراسة الأذان: خدمة صامتة بتمنع النظام يقفل التطبيق في الخلفية.
        guardBox = check("حراسة الأذان (منع إغلاق التطبيق)", prefs.isGuardEnabled());
        guardBox.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                prefs.setGuardEnabled(checked);
                if (checked) AlarmGuardService.startIfEnabled(SettingsActivity.this);
                else AlarmGuardService.stop(SettingsActivity.this);
                AlarmLog.note(SettingsActivity.this, "حراسة الأذان: " + (checked ? "مفتوحة" : "مقفولة"));
            }
        });
        card.addView(guardBox);


        android.widget.Button about = Ui.button(this, "عن التطبيق");
        about.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new android.content.Intent(SettingsActivity.this, AboutActivity.class));
            }
        });
        card.addView(about);

        android.widget.Button alarmLog = Ui.button(this, "سجل المنبهات");
        alarmLog.setOnClickListener(new android.view.View.OnClickListener() {
            @Override
            public void onClick(android.view.View v) {
                startActivity(new android.content.Intent(SettingsActivity.this, AlarmLogActivity.class));
            }
        });
        card.addView(alarmLog);

        return card;
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code == LocationHelper.REQ_LOCATION) askGps();
    }

    private TextView pickerValue(String value) {
        return Ui.text(this, value, 16f, Ui.TEXT, true);
    }

    /** صف اختيار: العنوان صغير فوق، والقيمة وجنبها السهم على اليمين. */
    private View pickerRow(String label, TextView value, View.OnClickListener click) {
        LinearLayout row = Ui.column(this);
        row.setBackground(Ui.bgStroke(Ui.CARD, Ui.DIVIDER, 10f, this));
        row.setPadding(dp(12), dp(9), dp(12), dp(9));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        row.setLayoutParams(lp);

        row.addView(Ui.text(this, label, 12.5f, Ui.MUTED, false));

        LinearLayout line = Ui.row(this);
        TextView arrow = Ui.text(this, "▾", 16f, Ui.PRIMARY, false);
        arrow.setPadding(dp(6), 0, dp(6), 0);
        line.addView(value);
        line.addView(arrow);
        row.addView(line);

        row.setOnClickListener(click);
        return row;
    }

    private void choose(String title, String[] items, int selected, final Pick callback) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setSingleChoiceItems(items, selected, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dialog.dismiss();
                        callback.onPick(which);
                    }
                })
                .show();
    }

    private String[] toArray(List<?> items) {
        String[] out = new String[items.size()];
        for (int i = 0; i < items.size(); i++) out[i] = String.valueOf(items.get(i));
        return out;
    }

    private int indexOf(int[] values, int value) {
        for (int i = 0; i < values.length; i++) {
            if (values[i] == value) return i;
        }
        return 0;
    }

    private int cityIndexOf(List<EgyptLocations.City> list) {
        String id = prefs.getCityId();
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id().equals(id)) return i;
        }
        return 0;
    }

    private String minutesLabel(int value) {
        return value == 0 ? "بدون تأخير" : "بعد " + Text.num(value) + " دقيقة";
    }

    private String[] minutesLabels(int[] values) {
        String[] out = new String[values.length];
        for (int i = 0; i < values.length; i++) out[i] = minutesLabel(values[i]);
        return out;
    }

    private String suhoorLabel(int value) {
        return "قبل الفجر بـ " + Text.num(value) + " دقيقة";
    }

    private String[] suhoorLabels(int[] values) {
        String[] out = new String[values.length];
        for (int i = 0; i < values.length; i++) out[i] = suhoorLabel(values[i]);
        return out;
    }

    private CheckBox check(String label, boolean value) {
        CheckBox c = new CheckBox(this);
        c.setText(label);
        c.setTextSize(15f);
        c.setTextColor(Ui.TEXT);
        c.setChecked(value);
        // نفس ذهبي شاشتي الصلاة والأذان المعتمدتين — مش ألوان الثيم.
        c.setButtonTintList(android.content.res.ColorStateList.valueOf(0xFFD9BA74));
        c.setPadding(0, dp(4), 0, dp(4));
        c.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return c;
    }

    /** الإشعارات شغالة دلوقتي فعلاً؟ (مفتاح المستخدم + إذن النظام + القنوات) */
    private boolean notificationsReallyOn() {
        try {
            return prefs.notificationsOn() && Notifications.systemAllows(this);
        } catch (Throwable t) {
            return prefs.notificationsOn();
        }
    }

    /** شاشة إشعارات التطبيق في إعدادات النظام. */
    private void openNotificationSettings() {
        try {
            android.content.Intent i = new android.content.Intent(
                    android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            i.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName());
            startActivity(i);
        } catch (Throwable t) {
            try {
                startActivity(new android.content.Intent(
                        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.parse("package:" + getPackageName())));
            } catch (Throwable ignored) {
            }
        }
    }

    private void afterChange() {
        PrayerScheduler.rescheduleAll(this, com.store.iman.sched.AlarmSync.Reason.PERMISSION_CHANGED);
        if (status != null) status.setText(prefs.getLocationLabel());
    }
}
