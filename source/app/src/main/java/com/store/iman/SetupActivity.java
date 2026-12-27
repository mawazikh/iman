package com.store.iman;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * شاشة أول تشغيل: بتاخد المستخدم على الصلاحيات اللي من غيرها مفيش منبهات،
 * والموقع إجباري فيها (المواقيت مش هتتحسب على مدينة مخزّنة).
 */
public class SetupActivity extends Activity {

    private static final int OK = 0xFF1B7F3B;
    private static final int BAD = 0xFFB3261E;
    private static final int REQ_NOTIFICATIONS = 91;

    private Prefs prefs;
    private LinearLayout body;

    private boolean locating;
    private String locationError;
    private String savedLabel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        prefs = new Prefs(this);
        Ui.init(true);
        setTheme(android.R.style.Theme_Material_NoActionBar);
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Ui.BG);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 16);
        body.setPadding(p, Ui.dp(this, 24), p, Ui.dp(this, 24));
        scroll.addView(body);
        setContentView(scroll);
        render();
        // أول تشغيل: إذن الإشعارات بيتطلب لوحده — مش مستني إن المستخدم يلاقي الزرار ويضغطه.
        askNotificationsOnOpen();
    }

    /** طلب إذن الإشعارات مرة واحدة أول ما شاشة الإعداد تفتح (أندرويد ١٣+). */
    private void askNotificationsOnOpen() {
        try {
            if (Build.VERSION.SDK_INT < 33) return;
            if (prefs.notificationsAsked()) return;
            if (checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                    == android.content.pm.PackageManager.PERMISSION_GRANTED) return;
            prefs.setNotificationsAsked(true);
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, REQ_NOTIFICATIONS);
        } catch (Throwable t) {
            AlarmLog.note(this, "طلب إذن الإشعارات فشل: " + t.getClass().getSimpleName());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
        // المستخدم بيرجع من شاشة الصلاحيات: الجدولة بتتعاد من السجل على الوضع الجديد.
        PrayerScheduler.rescheduleAll(this, com.store.iman.sched.AlarmSync.Reason.PERMISSION_CHANGED);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LocationHelper.REQ_LOCATION) {
            render();
            if (LocationHelper.hasPermission(this)) locateNow();
        }
    }

    private void render() {
        body.removeAllViews();

        // مفيش طريق تخطي: الشاشة متتقفلش غير لما يبقى فيه موقع حقيقي محفوظ،
        // وأول ما يتحدد بتقفل لوحدها وتدخل التطبيق من غير أي دوسة.
        if (locationOk()) {
            finishSetup();
            return;
        }

        body.addView(step("الإشعارات", notificationsOk(), "اسمح بالإشعارات", 1));
        body.addView(step("المنبهات الدقيقة", exactOk(), "اسمح بالمنبهات الدقيقة", 2));
        body.addView(step("البطارية بلا قيود", batteryOk(),
                "استثني التطبيق من توفير البطارية — وعلى هونر فعّل كمان «التطبيقات المحمية» و«التشغيل التلقائي»", 3));
        body.addView(step("شاشة الأذان الكاملة", fullScreenOk(), "اسمح بالشاشة الكاملة", 4));
        if (!fullScreenOk()) {
            body.addView(Ui.note(this, "التطبيق بيطلبها لوحده. لو النظام لسه رافض، الزرار اللي فوق بيفتح الإعداد مباشرة."));
        }
        body.addView(locationStep());
    }

    private View step(String label, boolean ok, String action, final int which) {
        LinearLayout card = Ui.card(this);
        LinearLayout head = Ui.row(this);
        TextView name = Ui.text(this, label, 16f, Ui.TEXT, true);
        name.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(name);
        head.addView(Ui.badge(this, ok ? "شغال" : "محتاج تفعيل", ok ? OK : BAD));
        card.addView(head);

        if (!ok) {
            android.widget.Button b = Ui.button(this, action);
            b.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    ask(which);
                }
            });
            card.addView(b);
        }
        return card;
    }

    private View locationStep() {
        LinearLayout card = Ui.card(this);
        LinearLayout head = Ui.row(this);
        TextView name = Ui.text(this, "الموقع", 16f, Ui.TEXT, true);
        name.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(name);
        head.addView(Ui.badge(this, locationOk() ? "تم" : "محتاج تحديد", locationOk() ? OK : BAD));
        card.addView(head);

        if (savedLabel != null && !savedLabel.trim().isEmpty()) {
            card.addView(Ui.note(this, "المواقيت حسب: " + savedLabel));
        } else if (locationOk()) {
            card.addView(Ui.note(this, "المواقيت حسب: " + prefs.getLocationLabel()));
        }

        if (locating) {
            card.addView(Ui.note(this, "بيحدد موقعك… استنى لحد ٢٠ ثانية."));
            return card;
        }

        if (locationError != null) {
            card.addView(Ui.note(this, locationError));
        }

        if (!LocationHelper.hasPermission(this)) {
            card.addView(Ui.note(this, "إذن الموقع مش ممنوح — تقدر تختار مدينتك يدويًا من الزرار تحت."));
        }

        if (locationOk()) {
            android.widget.Button change = Ui.button(this, "تغيير المدينة أو تحديث الموقع");
            change.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(SetupActivity.this, LocationActivity.class));
                }
            });
            card.addView(change);
            return card;
        }

        String action;
        if (!LocationHelper.hasPermission(this)) action = "اسمح بالوصول للموقع";
        else if (!locationServicesOn()) action = "افتح إعدادات الموقع";
        else action = "حدّد موقعي دلوقتي";

        android.widget.Button b = Ui.button(this, action);
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!LocationHelper.hasPermission(SetupActivity.this)) {
                    LocationHelper.askPermission(SetupActivity.this);
                } else if (!locationServicesOn()) {
                    LocationHelper.openGpsSettings(SetupActivity.this);
                } else {
                    locateNow();
                }
            }
        });
        card.addView(b);

        android.widget.Button manual = Ui.button(this, "اختَر مدينتك يدويًا");
        manual.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(SetupActivity.this, LocationActivity.class));
            }
        });
        card.addView(manual);
        return card;
    }

    private boolean locationServicesOn() {
        try {
            android.location.LocationManager lm =
                    (android.location.LocationManager) getSystemService(Context.LOCATION_SERVICE);
            if (lm == null) return false;
            return lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER)
                    || lm.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER);
        } catch (Throwable t) {
            return false;
        }
    }

    private void locateNow() {
        if (locating) return;
        locating = true;
        locationError = null;
        render();
        LocationUpdater.update(this, prefs, new LocationUpdater.Done() {
            @Override
            public void onSaved(String label) {
                locating = false;
                savedLabel = label;
                render();
            }

            @Override
            public void onError(String code, String message) {
                locating = false;
                locationError = LocationHelper.ERR_SERVICES_OFF.equals(code)
                        ? "خدمات الموقع مقفولة. افتح الإعدادات وشغّلها، وبعدها ارجع هنا."
                        : message;
                render();
            }
        });
    }

    private void ask(int which) {
        if (which == 1) {
            if (Build.VERSION.SDK_INT >= 33) {
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, REQ_NOTIFICATIONS);
            } else {
                start(notificationIntent());
            }
            return;
        }
        if (which == 4) {
            if (Build.VERSION.SDK_INT >= 34) {
                start(fullScreenIntent());
            } else {
                start(appDetails());
            }
            return;
        }
        if (which == 2) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                start(exactIntent());
            } else {
                start(appDetails());
            }
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            start(batteryIntent());
        } else {
            start(appDetails());
        }
    }

    private void start(Intent intent) {
        try {
            startActivity(intent);
        } catch (Throwable t) {
            try {
                startActivity(appDetails());
            } catch (Throwable ignored) {
            }
        }
    }

    /**
     * من أندرويد ١٤ إذن الشاشة الكاملة مش ممنوح تلقائيًا. من غيره الإشعار بيظهر
     * بس شاشة الأذان مش هتاخد الشاشة، حتى والتليفون مقفول.
     */
    private boolean fullScreenOk() {
        try {
            if (Build.VERSION.SDK_INT < 34) return true;
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            return nm == null || nm.canUseFullScreenIntent();
        } catch (Throwable t) {
            return true;
        }
    }

    private void finishSetup() {
        prefs.setSetupDone(true);
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    /** أي مصدر موقع حفظه المستخدم فعلاً (GPS أو مدينة مختارة). الافتراضي مش «محدد». */
    private boolean locationOk() {
        return prefs.hasRealLocation();
    }

    private boolean notificationsOk() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            return nm != null && nm.areNotificationsEnabled();
        } catch (Throwable t) {
            return true;
        }
    }

    private boolean exactOk() {
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true;
            AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
            return am != null && am.canScheduleExactAlarms();
        } catch (Throwable t) {
            return true;
        }
    }

    private boolean batteryOk() {
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true;
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        } catch (Throwable t) {
            return true;
        }
    }

    private Intent notificationIntent() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            i.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            return i;
        }
        return appDetails();
    }

    private Intent fullScreenIntent() {
        return new Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                .setData(Uri.parse("package:" + getPackageName()));
    }

    private Intent exactIntent() {
        Intent i = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
        i.setData(Uri.parse("package:" + getPackageName()));
        return i;
    }

    private Intent batteryIntent() {
        Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
        i.setData(Uri.parse("package:" + getPackageName()));
        return i;
    }

    private Intent appDetails() {
        Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        i.setData(Uri.parse("package:" + getPackageName()));
        return i;
    }
}
