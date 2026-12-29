package com.store.iman;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.Button;
import android.widget.TextView;

/** الشاشة الرئيسية: شبكة مربعات ملوّنة، كل مربع يفتح شاشته. */
public class MainActivity extends Activity {


    private Prefs prefs;
    private TextView tvNext;
    private TextView tvLeft;
    /** سطر الآية في كارت «آية وحديث اليوم» — بيتحدّث لما بيانات المصحف تتحمّل. */
    private TextView ayahLine;
    /** سطر المصدر تحت الآية: «سورة البقرة — آية ٦٨». */
    private TextView ayahSource;
    private LinearLayout contentBox;
    /** شريط إذاعة القرآن — بيتعاد بناؤه مع كل تغيّر حالة. */
    private LinearLayout radioBarBox;
    private View locationCardView;
    private double farKm;
    private boolean updatingLocation;

    private boolean builtDark;
    /** طلبنا إذن المنبهات الدقيقة وبنستنى الرجوع عشان نطلب استثناء البطارية. */
    private boolean pendingBatteryAsk;
    /** حصل pause مرة على الأقل (يعني المستخدم راح لشاشة إعدادات ورجع). */
    private boolean pausedOnce;

    /** بتات الصلاحيات الناقصة اللي بيكشفها كارت التشخيص. */
    private static final int MISS_NOTIF = 1;
    private static final int MISS_EXACT = 2;
    private static final int MISS_BATTERY = 4;
    private static final int MISS_FULLSCREEN = 8;

    private final Handler clockHandler = new Handler(Looper.getMainLooper());
    private final Runnable clockTick = new Runnable() {
        @Override
        public void run() {
            refreshNext();
            clockHandler.postDelayed(this, 1000L);
        }
    };

    static class Section {
        final String title;
        final int icon;
        final Class<?> target;
        final String extraTitle;
        final String extraNote;

        Section(String title, int icon, Class<?> target) {
            this(title, icon, target, null, null);
        }

        Section(String title, int icon, Class<?> target, String extraTitle, String extraNote) {
            this.title = title;
            this.icon = icon;
            this.target = target;
            this.extraTitle = extraTitle;
            this.extraNote = extraNote;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        prefs = new Prefs(this);
        HijriDate.init(this);
        Ui.init(true);
        setTheme(android.R.style.Theme_Material_NoActionBar);
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0x00000000);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(false);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 14);
        // من غير أي padding علوي: الترويسة المنقوشة تبدأ من أول المحتوى وتوصل لحد شريط الحالة
        content.setPadding(0, 0, 0, 0);
        scroll.addView(content);

        contentBox = content;
        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        // الترويسة جوه صورة الخلفية نفسها: مفيش قوس ولا لوجو بيرسمهم التطبيق.
        FrameLayout head = new FrameLayout(this);
        head.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.leftMargin = dpx(34);
        clp.rightMargin = dpx(34);
        clp.topMargin = dpx(200);
        head.addView(headerCard(), clp);
        content.addView(head, heroLp);
        content.addView(radioBar());
        content.addView(grid());

        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        View footerLine = new View(this);
        footerLine.setBackgroundColor(0xFF28554A);
        root.addView(footerLine, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dpx(2))));
        root.addView(footer());
        FrameLayout wrap = new FrameLayout(this);
        ImageView bgImg = new ImageView(this);
        // مثبتة من فوق: تملأ العرض بنسبة الصورة وتبدأ من y=0، والزيادة تتقص من تحت
        bgImg.setScaleType(ImageView.ScaleType.FIT_XY);
        bgImg.setImageResource(R.drawable.bg_home);
        int scrW = getResources().getDisplayMetrics().widthPixels;
        int imgW = 672, imgH = 1493;
        try {
            android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeResource(getResources(), R.drawable.bg_home);
            if (bm != null) { imgW = bm.getWidth(); imgH = bm.getHeight(); }
        } catch (Throwable ignored) { }
        int bgH = Math.round(scrW * (imgH / (float) imgW));
        FrameLayout.LayoutParams bgLp = new FrameLayout.LayoutParams(scrW, bgH);
        bgLp.gravity = android.view.Gravity.TOP;
        wrap.addView(bgImg, bgLp);
        wrap.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(wrap);

        HijriAlert.check(this);
        // بيانات المصحف بتتحمّل في الخلفية، وكارت «آية وحديث اليوم» بيتحدّث أول ما تجهز
        QuranData.preload(this, new QuranData.Ready() {
            @Override
            public void onReady(boolean ok) {
                if (ok) refreshAyah();
            }
        });
        Updater.checkOnOpenWithDialog(this);
        AdhanPrefetch.ensure(this);
        // شاشة الإعداد تظهر مرة واحدة لكل نسخة، ومش حاجز: التطبيق شغال بالمواقيت الافتراضية لوحدها.
        boolean needSetup = !prefs.isSetupDone() && prefs.getSetupShownVersion() != versionCode();
        if (needSetup) {
            prefs.setSetupShownVersion(versionCode());
            startActivity(new Intent(this, SetupActivity.class));
        } else {
            // الصلاحيات (إشعارات ← منبهات دقيقة ← بطارية) بتتطلب لوحدها أول فتح بعد
            // التسطيب أو التحديث، بشاشة توضيحية قصيرة قبل كل واحدة.
            PermsFlow.start(this);
        }
        if (!LocationHelper.hasPermission(this)) LocationHelper.askPermission(this);
        // منبّهات الصلاة لازم تتظبط من أول تشغيل، حتى لو المستخدم رفض إذن الموقع
        // (وقتها بنحسب بآخر موقع متسجل أو الجيزة)، وإلا مفيش أذان خالص غير بعد ما يلمس أي إعداد.
        AlarmLog.note(this, "فتح التطبيق: " + android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL
                + " — أندرويد " + android.os.Build.VERSION.RELEASE + " (API " + android.os.Build.VERSION.SDK_INT + ")"
                + " — canExact=" + ((alertsMissing() & MISS_EXACT) == 0)
                + " — بطارية_مستثنى=" + ((alertsMissing() & MISS_BATTERY) == 0)
                + " — شاشة_كاملة=" + fullScreenAllowed(this));
        SuhoorCatalog.syncSeason(prefs);
        // أول فتح بعد تحديث: إعادة تسليح بسبب UPDATE (مش START) + فحص ذاتي + بطاقة مرة واحدة.
        // السبب لازم يبان في السجل على إنه «تحديث» عشان يتفرّق عن فتح عادي.
        final int vcNow = versionCode();
        final int lastCardVersion = prefs.getUpdateCardVersion();
        final boolean afterUpdate = vcNow > 0 && lastCardVersion > 0 && lastCardVersion != vcNow;
        com.store.iman.sched.AlarmSync.Report startReport;
        if (afterUpdate) {
            AlarmLog.note(this, "أول فتح بعد تحديث: " + lastCardVersion + " → " + vcNow
                    + " — إعادة تسليح بسبب UPDATE + فحص ذاتي");
            startReport = Alarms.rebuild(this, com.store.iman.sched.AlarmSync.Reason.UPDATE);
            selfCheckAfterUpdate(startReport);
            prefs.setUpdateCardVersion(vcNow);
            showUpdateCard(startReport, vcNow);
        } else {
            startReport = Alarms.rebuild(this, com.store.iman.sched.AlarmSync.Reason.START);
        }
        AlarmKeeperService.ensure(this);
        checkDistance();
        clockHandler.post(clockTick);
    }

    /**
     * صلاحية المنبهات الدقيقة (أندرويد ١٢+): لو مسحوبة، setAlarmClock وsetExact بيرموا
     * SecurityException فمفيش أذان خالص. بنطلبها مرة واحدة عند أول فتح بدل ما نفضل ساكتين،
     * وبنسجّل النتيجة في سجل المنبهات عشان تبقى ظاهرة.
     */
    private void requestExactAlarmsIfNeeded() {
        try {
            if (android.os.Build.VERSION.SDK_INT < 31) return;
            android.app.AlarmManager am =
                    (android.app.AlarmManager) getSystemService(android.content.Context.ALARM_SERVICE);
            if (am == null) return;
            if (am.canScheduleExactAlarms()) {
                // الصلاحية مفتوحة → أي إشعار «الأذان مش هيشتغل» قديم بيتشال فورًا.
                Notifications.clearAlarmBlocked(this);
                // ولو كانت ناقصة قبل كده: المنبهات اللي اتسجلت SCHEDULE_FAILED وقتها
                // ما كانتش هتتعوّض لوحدها — بنعيد الجدولة فورًا أول ما الصلاحية تتفتح.
                android.content.SharedPreferences spx =
                        getSharedPreferences("islami_prefs", android.content.Context.MODE_PRIVATE);
                if (spx.getBoolean("exact_was_missing", false)) {
                    spx.edit().putBoolean("exact_was_missing", false).apply();
                    AlarmLog.note(this, "صلاحية المنبهات الدقيقة اتفتحت — إعادة جدولة فورية");
                    PrayerScheduler.rescheduleAll(this,
                            com.store.iman.sched.AlarmSync.Reason.PERMISSION_CHANGED);
                }
                return;
            }
            // مقفولة: بنسجّل إنها كانت ناقصة عشان نعرف نعيد الجدولة لحظة ما تتفتح.
            getSharedPreferences("islami_prefs", android.content.Context.MODE_PRIVATE)
                    .edit().putBoolean("exact_was_missing", true).apply();
            android.content.SharedPreferences sp =
                    getSharedPreferences("islami_prefs", android.content.Context.MODE_PRIVATE);
            boolean asked = sp.getBoolean("asked_exact_alarms", false);
            if (asked) {
                AlarmLog.note(this, "صلاحية المنبهات الدقيقة لسه مرفوضة — مفيش أذان دقيق لحد ما تتفعّل");
                return;
            }
            sp.edit().putBoolean("asked_exact_alarms", true).apply();
            AlarmLog.note(this, "طلب صلاحية المنبهات الدقيقة (Alarms & reminders)");
            startActivity(new android.content.Intent(
                    android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    android.net.Uri.parse("package:" + getPackageName())));
        } catch (Throwable t) {
            AlarmLog.note(this, "طلب صلاحية المنبهات الدقيقة فشل: " + t.getClass().getSimpleName());
        }
    }

    /** كارت الموقع: المدينة اللي المواقيت محسوبة عليها + زرار تحديث + تحذير لو بعيد. */
    private View locationCard() {
        LinearLayout card = Ui.card(this);
        LinearLayout row = Ui.row(this);
        TextView name = Ui.text(this, "المواقيت حسب: " + prefs.getLocationLabel(), 15f, Ui.TEXT, true);
        name.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(name);
        card.addView(row);

        if (updatingLocation) {
            card.addView(Ui.note(this, "بيحدد موقعك…"));
        } else if (farKm > 50) {
            card.addView(Ui.text(this, String.format(java.util.Locale.US,
                    "أنت بعيد عن آخر موقع محفوظ بحوالي %d كم — المواقيت المعروضة ممكن تكون غلط.", (int) farKm),
                    14f, 0xFFB3261E, true));
        }

        android.widget.Button b = Ui.button(this, updatingLocation ? "بيحدد…" : "تحديث الموقع");
        b.setEnabled(!updatingLocation);
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                updateLocation();
            }
        });
        card.addView(b);
        locationCardView = card;
        return card;
    }

    private void rebuildLocationCard() {
        if (contentBox == null || locationCardView == null) return;
        int index = contentBox.indexOfChild(locationCardView);
        if (index < 0) return;
        contentBox.removeViewAt(index);
        contentBox.addView(locationCard(), index);
    }

    private void updateLocation() {
        if (updatingLocation) return;
        if (!LocationHelper.hasPermission(this)) {
            LocationHelper.askPermission(this);
            return;
        }
        updatingLocation = true;
        rebuildLocationCard();
        LocationUpdater.update(this, prefs, new LocationUpdater.Done() {
            @Override
            public void onSaved(String label) {
                updatingLocation = false;
                farKm = 0;
                rebuildLocationCard();
                refreshNext();
            }

            @Override
            public void onError(String code, String message) {
                updatingLocation = false;
                rebuildLocationCard();
                if (LocationHelper.ERR_SERVICES_OFF.equals(code)) LocationHelper.showGpsSettingsDialog(MainActivity.this);
            }
        });
    }

    /** بيقيس المسافة بين آخر موقع محفوظ ومكانه الحالي، عشان ينبّه لو بعيد. */
    private void checkDistance() {
        if (!LocationHelper.hasPermission(this)) return;
        LocationHelper.requestFresh(this, new LocationHelper.FreshCallback() {
            @Override
            public void onLocation(double lat, double lon) {
                farKm = LocationHelper.distanceKm(prefs.getLat(), prefs.getLon(), lat, lon);
                rebuildLocationCard();
            }

            @Override
            public void onError(String code, String message) {
                // صامت: الفحص ده تحسين مش شرط
            }
        });
    }

    /** هل النظام بيسمح بشاشة الأذان الكاملة؟ (أندرويد ١٤+ ممكن يرفضها) */
    static boolean fullScreenAllowed(android.content.Context c) {
        try {
            if (android.os.Build.VERSION.SDK_INT < 34) return true;
            android.app.NotificationManager nm = (android.app.NotificationManager)
                    c.getSystemService(NOTIFICATION_SERVICE);
            return nm == null || nm.canUseFullScreenIntent();
        } catch (Throwable t) {
            return true;
        }
    }

    /** أي صلاحية ناقصة دلوقتي (داخلي بس — مفيش كارت للمستخدم). صفر = كله تمام. */
    private int alertsMissing() {
        int miss = 0;
        try {
            android.app.NotificationManager nm =
                    (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null && !nm.areNotificationsEnabled()) miss |= MISS_NOTIF;
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                android.app.AlarmManager am =
                        (android.app.AlarmManager) getSystemService(ALARM_SERVICE);
                if (am != null && !am.canScheduleExactAlarms()) miss |= MISS_EXACT;
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                android.os.PowerManager pm =
                        (android.os.PowerManager) getSystemService(POWER_SERVICE);
                if (pm != null && !pm.isIgnoringBatteryOptimizations(getPackageName())) miss |= MISS_BATTERY;
            }
        } catch (Throwable ignored) {
        }
        return miss;
    }

    /** versionCode الحالي، عشان نعرف إن ده أول تشغيل بعد تسطيب نسخة جديدة. */
    private int versionCode() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionCode;
        } catch (Throwable t) {
            return 0;
        }
    }

    /** عدد المنبهات المسلّحة في السجل دلوقتي. */
    private int armedCount() {
        int n = 0;
        try {
            for (com.store.iman.sched.AlarmEntry e : Alarms.sync(this).ledger().entries()) {
                if (e.state() == com.store.iman.sched.AlarmState.SCHEDULED) n++;
            }
        } catch (Throwable ignored) {
        }
        return n;
    }

    /** فحص ذاتي بعد التحديث: الجدولة والصلاحيات والحارس — سطر واحد في السجل. */
    private void selfCheckAfterUpdate(com.store.iman.sched.AlarmSync.Report rep) {
        try {
            int armed = armedCount();
            java.util.List<String> missing = PrayerScheduler.audit(this);
            int miss = alertsMissing();
            AlarmLog.note(this, "فحص ذاتي بعد التحديث: مسلّح=" + armed
                    + " · ناقص عند النظام=" + missing.size()
                    + " · الجدولة=" + (rep == null ? "فشلت" : rep.summary())
                    + " · canExact=" + ((miss & MISS_EXACT) == 0)
                    + " · إشعارات=" + ((miss & MISS_NOTIF) == 0)
                    + " · بطارية_مستثنى=" + ((miss & MISS_BATTERY) == 0));
        } catch (Throwable t) {
            AlarmLog.note(this, "الفحص الذاتي بعد التحديث فشل: " + t.getClass().getSimpleName());
        }
    }

    /**
     * بطاقة تظهر مرة واحدة بعد التحديث: عدد المنبهات المسلّحة، وتذكير بفحص البطارية
     * والتشغيل التلقائي/التطبيقات المحمية. بتختفي بزرار «تمام» — مش بطاقة دايمة.
     */
    private void showUpdateCard(com.store.iman.sched.AlarmSync.Report rep, int vc) {
        try {
            final LinearLayout card = Ui.card(this);
            card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            card.addView(Ui.heading(this, "تم التحديث لنسخة " + vc));
            card.addView(Ui.text(this, "المنبهات المسلّحة دلوقتي: " + armedCount() + " منبه",
                    sp(15), 0xFFE5DFB6, true));
            card.addView(Ui.note(this, "اتأكد من حاجتين على جهازك: إيمان مستثنى من تحسين البطارية، و«التشغيل التلقائي» و«التطبيقات المحمية» مفعّلين له — من غيرهم النظام ممكن يقتل المنبهات."));
            Button ok = Ui.button(this, "تمام");
            ok.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    try {
                        contentBox.removeView(card);
                    } catch (Throwable ignored) {
                    }
                }
            });
            card.addView(ok);
            contentBox.addView(card, Math.min(1, contentBox.getChildCount()));
        } catch (Throwable t) {
            AlarmLog.note(this, "بطاقة ما بعد التحديث فشلت: " + t.getClass().getSimpleName());
        }
    }

    /**
     * أول ما التطبيق يتفتح بعد تسطيب نسخة جديدة: لو إذن «المنبهات والتذكيرات» مش ممنوح بنفتح شاشته
     * فورًا، وبعد الرجوع منها بنفتح شاشة استثناء البطارية. مرة واحدة لكل نسخة، ولو المستخدم رفض
     * مش بنسأله تاني — الجدولة بتكمل بالمنبه غير الدقيق.
     */
    private void askAlertPermissionsIfNewVersion() {
        int vc = versionCode();
        if (vc == 0) return;
        if (prefs.getPermsAskedVersion() == vc) return;
        if (!askExactAlarm()) {
            askBattery();
            askFullScreen();
            // ما نسجّلش إننا سألنا لو الطلب اتخطى لأن إذن الإشعارات لسه ناقص: قبل كده
            // كنا بنسجّل، فالنسخة تخلص وإحنا عمرنا ما طلبنا «المنبهات والتذكيرات» — والمنبهات
            // تفضل غير دقيقة والجدولة تضيع. دلوقتي بنسأل تاني أول فتحة بعد ما الإشعارات تتظبط.
            if ((alertsMissing() & MISS_NOTIF) == 0) prefs.setPermsAskedVersion(vc);
            return;
        }
        pendingBatteryAsk = true;
    }

    /** بيفتح شاشة إذن المنبهات الدقيقة لو ناقص. بيرجع true لو فتحها. */
    private boolean askExactAlarm() {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S) return false;
        try {
            android.app.AlarmManager am =
                    (android.app.AlarmManager) getSystemService(ALARM_SERVICE);
            if (am == null || am.canScheduleExactAlarms()) return false;
            if ((alertsMissing() & MISS_NOTIF) != 0) return false;   // إذن الإشعارات يخلص الأول
            startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                    .setData(android.net.Uri.parse("package:" + getPackageName())));
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** بيفتح شاشة استثناء تحسين البطارية لو ناقص. بيرجع true لو فتحها. */
    private boolean askBattery() {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M) return false;
        try {
            android.os.PowerManager pm =
                    (android.os.PowerManager) getSystemService(POWER_SERVICE);
            if (pm == null || pm.isIgnoringBatteryOptimizations(getPackageName())) return false;
            startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(android.net.Uri.parse("package:" + getPackageName())));
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * أندرويد ١٤+: شاشة الأذان ملغ الشاشة محتاجة إذن منفصل (USE_FULL_SCREEN_INTENT).
     * لو مرفوض بنفتح شاشته، والتنبيه بيفضل شغال بالإشعار العادي وزرار «إيقاف».
     */
    private boolean askFullScreen() {
        if (android.os.Build.VERSION.SDK_INT < 34) return false;
        try {
            if (fullScreenAllowed(this)) return false;
            startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                    .setData(android.net.Uri.parse("package:" + getPackageName())));
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** إذن الإشعارات مطلوب من أندرويد ١٣ عشان الأذان والتنبيهات تظهر. */
    private void askNotifications() {
        if (android.os.Build.VERSION.SDK_INT < 33) return;
        if (checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 7);
        }
    }

    @Override
    protected void onDestroy() {
        clockHandler.removeCallbacks(clockTick);
        super.onDestroy();
    }

    @Override
    protected void onPause() {
        super.onPause();
        pausedOnce = true;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (pausedOnce) {
            // رجوع من شاشة صلاحيات أو من الخلفية: الإذن أو الوقت ممكن يكونوا اتغيروا.
            PrayerScheduler.rescheduleAll(this, com.store.iman.sched.AlarmSync.Reason.PERMISSION_CHANGED);
        }
        // شاشة الصلاحيات بتحافظ على حالتها بنفسها؛ مفيش تتابع من هنا.

        autoLocate();
    }

    /** أول ما يفتح: لو الإذن اتاخد للتو نحدّد الموقع فورًا. */
    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code == LocationHelper.REQ_LOCATION || code == 7) {
            if (LocationHelper.hasPermission(this)) autoLocate();
        }

    }

    /** تحديث الموقع تلقائيًا لو الإذن متاح، من غير ما المستخدم يعمل حاجة. */
    private void autoLocate() {
        if (!LocationHelper.hasPermission(this)) return;
        LocationHelper.requestOnce(this, new LocationHelper.Callback() {
            @Override
            public void onLocation(final double lat, final double lon) {
                double oldLat = prefs.getLat(), oldLon = prefs.getLon();
                double d = Math.abs(lat - oldLat) + Math.abs(lon - oldLon);
                // لو عمرنا ما سجلنا موقع، أو مش مفعّل: نحدّث مهما كان الفرق
                boolean first = !prefs.isUseGps() || "موقعي الحالي".equals(prefs.getLocationLabel());
                if (d < 0.02 && !first) return;   // نفس المكان تقريبًا
                prefs.setUseGps(true);
                prefs.setGpsCoords(lat, lon);
                LocationHelper.reverseGeocode(MainActivity.this, lat, lon, new LocationHelper.LabelCallback() {
                    @Override
                    public void onLabel(String label) {
                        prefs.setGpsLabel(label);
                        PrayerScheduler.rescheduleAll(MainActivity.this,
                                com.store.iman.sched.AlarmSync.Reason.LOCATION_CHANGED);
                        recreate();
                    }
                });
            }

            @Override
            public void onError(String message) {
                // مفيش موقع: نسكت ونكمل باللي متسجل
            }
        });
    }

    /** مقياس التصميم المعتمد: عرض الصورة 672 بكسل = عرض الشاشة. */
    private float designScale() {
        return getResources().getDisplayMetrics().widthPixels / 672f;
    }

    private int dpx(float designPx) {
        return Math.round(designPx * designScale());
    }

    /** مقاس خط بالتصميم (بكسل على أساس 672) محوّل لـ sp على الجهاز. */
    private float sp(float designPx) {
        return designPx * designScale() / getResources().getDisplayMetrics().density;
    }

    /** خط التصميم: IBM Plex Sans Arabic 400 / 500 / 600. */
    private void naskh(TextView t) {
        if (t == null) return;
        try {
            t.setTypeface(getResources().getFont(R.font.naskh_regular));
        } catch (Throwable ignored) {
        }
    }

    /** أركان مقصوصة من التصميم نفسه (v10) فوق إطار الكارت. */
    private void addCorners(FrameLayout card, int[] res, int w, int h) {
        int[] g = {android.view.Gravity.TOP | android.view.Gravity.LEFT,
                android.view.Gravity.TOP | android.view.Gravity.RIGHT,
                android.view.Gravity.BOTTOM | android.view.Gravity.LEFT,
                android.view.Gravity.BOTTOM | android.view.Gravity.RIGHT};
        for (int i = 0; i < 4; i++) {
            ImageView iv = new ImageView(this);
            iv.setImageResource(res[i]);
            iv.setScaleType(ImageView.ScaleType.FIT_XY);
            card.addView(iv, new FrameLayout.LayoutParams(dpx(w), dpx(h), g[i]));
        }
    }

    /** يقلّل الفراغ اللي فوق السطر وتحته، عشان المسافة بين السطور تبقى زي التصميم. */
    private void tight(TextView t) {
        if (t == null) return;
        t.setIncludeFontPadding(false);
        t.setLineSpacing(0f, 0.85f);
    }

    private void plex(TextView t, int weight) {
        if (t == null) return;
        try {
            t.setTypeface(getResources().getFont(weight == 600 ? R.font.noto_cond_semibold
                    : (weight == 500 ? R.font.noto_cond_medium : R.font.noto_cond_regular)));
        } catch (Throwable ignored) {
        }
    }

    /**
     * ترويسة الرئيسية: قوس المحراب والباترن واللوجو مقصوصة من التصميم المعتمد نفسه
     * (header_arch من y=64 لـ y=374)، وكارت الصلاة فوقها في مكانه بالظبط.
     */
    private View header() {
        FrameLayout hero = new FrameLayout(this);
        hero.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        hero.setBackgroundColor(0xFF0A2822);
        ImageView art = new ImageView(this);
        art.setImageResource(R.drawable.header_arch);
        art.setScaleType(ImageView.ScaleType.FIT_XY);
        hero.addView(art, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpx(366)));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.leftMargin = dpx(34);
        clp.rightMargin = dpx(34);
        clp.topMargin = dpx(146);
        hero.addView(headerCard(), clp);
        return hero;
    }

    /** خلفية كارت الصلاة: تدرّج أخضر غامق + حد ذهبي رفيع، مقاسها من التصميم. */
    private android.graphics.drawable.GradientDrawable cardBg() {
        android.graphics.drawable.GradientDrawable g =
                new android.graphics.drawable.GradientDrawable(
                        android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{0xFF164138, 0xFF164138});
        g.setCornerRadius(Ui.dp(this, 13));
        g.setStroke(0, 0x00000000);
        return g;
    }

    /** كارت الصلاة: إطار مزخرف بأركان مقصوصة من التصميم + الصلاة القادمة + شريط المواقيت. */
    /** دائرة ذهبية بأيقونة — الأيقونة ٤٦٪ من القطر، والمثلث بيتزحزح ناحية اتجاهه عشان يبان متوسّط بصريًا. */
    private View playCircle(int sizeDpx, int iconRes) {
        FrameLayout f = new FrameLayout(this);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        g.setColor(0xFFD9BA74);
        f.setBackground(g);
        ImageView iv = new ImageView(this);
        iv.setImageResource(iconRes);
        iv.setColorFilter(0xFF0E2B26);
        int in = Math.round(sizeDpx * 0.46f);
        // رمز التشغيل/الإيقاف بياخد المقاس المشترك بتاع الرمز (٢٦dp) جوّه الدايرة،
        // بدل ٤٦٪ من القطر اللي كان بيخليه صغير أوي
        if (iconRes == R.drawable.ic_player_play || iconRes == R.drawable.ic_player_pause) {
            in = Math.min(sizeDpx, Ui.dp(this, Ui.RADIO_GLYPH_DP));
        }
        // أيقونة إعادة المحاولة رفيعة، فبتاخد نسبة أكبر عشان وزنها البصري يساوي التشغيل والوقف
        if (iconRes == R.drawable.ic_radio_retry) in = Math.round(sizeDpx * 0.58f);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(in, in, android.view.Gravity.CENTER);
        // المثلث الجديد متوسّط في مربعه، فمفيش إزاحة افتراضية
        f.addView(iv, lp);
        return f;
    }

    /** شريط إذاعة القرآن تحت كارت الصلاة: واقف / شغال / تعذّر التشغيل — نفس الشريط. */
    private View radioBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        bar.setGravity(android.view.Gravity.CENTER_VERTICAL);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setCornerRadius(dpx(18));
        bg.setColor(0xFF12352E);
        bg.setStroke(Math.max(1, dpx(2)), 0x59E6C98C);
        bar.setBackground(bg);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpx(66));
        blp.leftMargin = dpx(36);
        blp.rightMargin = dpx(36);
        // متسنتر بالظبط بين كارت الصلاة وكارت القرآن: الفراغ فوقه = الفراغ تحته.
        // فراغ الشبكة تحت الشريط = dpx(4) + dpx(8) (padding الشبكة العلوي) = dpx(12)
        blp.topMargin = dpx(12);
        blp.bottomMargin = dpx(4);
        bar.setLayoutParams(blp);
        bar.setPadding(dpx(12), 0, dpx(12), 0);
        radioBarBox = bar;
        fillRadioBar(bar);
        // تجهيز مسبق: بنفتح الاتصال ونحضّر المشغّل بدل ما نستنى الضغطة.
        Radio.prewarm(this);
        Radio.setListener(new Runnable() {
            @Override public void run() {
                if (radioBarBox != null) fillRadioBar(radioBarBox);
            }
        });
        return bar;
    }

    private void fillRadioBar(LinearLayout bar) {
        bar.removeAllViews();
        final int st = Radio.state();
        ImageView ic = new ImageView(this);
        ic.setImageResource(R.drawable.ic_listen_waves);
        // السماعة بلون العنوان الكريمي نفسه (الرمز في الـdrawable أبيض، والتلوين بيحصل هنا)
        ic.setColorFilter(0xFFE5DFB6);
        ic.setScaleType(ImageView.ScaleType.FIT_CENTER);
        bar.addView(ic, new LinearLayout.LayoutParams(dpx(28), dpx(28)));
        View gap = new View(this);
        bar.addView(gap, new LinearLayout.LayoutParams(dpx(10), 1));

        // «بيوصل…» أثناء إعادة الاتصال بدل ما الشريط يبان كأنه وقف: المستخدم مش
        // المفروض يشوف «حاول تاني» والصوت لسه بيتظبط. التبديل للاحتياطي ساكت.
        if (st == Radio.PLAYING || st == Radio.LOADING) {
            LinearLayout live = new LinearLayout(this);
            live.setOrientation(LinearLayout.HORIZONTAL);
            live.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            live.setGravity(android.view.Gravity.CENTER_VERTICAL);
            live.setBackground(Ui.bg(0x33E6C98C, 12f, this));
            live.setPadding(dpx(8), dpx(2), dpx(8), dpx(2));
            View dot = new View(this);
            android.graphics.drawable.GradientDrawable dg = new android.graphics.drawable.GradientDrawable();
            dg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            dg.setColor(0xFFE6C98C);
            dot.setBackground(dg);
            live.addView(dot, new LinearLayout.LayoutParams(dpx(8), dpx(8)));
            TextView lv = Ui.text(this, st == Radio.PLAYING ? "مباشر" : "بيوصل…",
                    sp(13), 0xFFE6C98C, true);
            plex(lv, 600);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            llp.rightMargin = dpx(6);
            live.addView(lv, llp);
            LinearLayout.LayoutParams liveLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            liveLp.leftMargin = dpx(10);
            bar.addView(live, liveLp);
        }

        // نفس كريمي العناوين بالظبط (Ui.TEXT) — كان 0xFFF1E9D6 فكان لونه مختلف عن باقي عناوين الرئيسية
        TextView name = Ui.text(this, st == Radio.ERROR ? "تعذّر التشغيل" : "إذاعة القرآن الكريم",
                sp(19), Ui.TEXT, true);
        plex(name, 600);
        bar.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        int icon = (st == Radio.PLAYING || st == Radio.LOADING) ? R.drawable.ic_player_pause
                : (st == Radio.ERROR ? R.drawable.ic_radio_retry : R.drawable.ic_player_play);
        View btn = playCircle(36, icon);
        btn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Radio.toggle(MainActivity.this); }
        });
        bar.addView(btn, new LinearLayout.LayoutParams(dpx(36), dpx(36)));
    }

    private View headerCard() {
        final int GOLD = 0xFFE6C98C;
        FrameLayout box = new FrameLayout(this);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        android.graphics.Bitmap fr = android.graphics.BitmapFactory.decodeResource(
                getResources(), R.drawable.prayer_card_frame);
        box.setBackground(new FrameLayer(
                new android.graphics.drawable.Drawable[]{
                        cardBg(), new android.graphics.drawable.BitmapDrawable(getResources(), fr)}));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        // ١١ فوق و٩ تحت زي التصميم: النص جوه الإطار مش على حرفه.
        card.setPadding(dp(13), dpx(11), dp(13), dpx(9));

        long now = System.currentTimeMillis();

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        right.setGravity(android.view.Gravity.RIGHT);
        TextView city = Ui.text(this, prefs.getLocationLabel(), sp(24), 0xFFE5DFB6, true);
        plex(city, 600);
        city.setGravity(android.view.Gravity.RIGHT);
        String hijriTxt = HijriDate.format(now);
        if (hijriTxt == null || hijriTxt.trim().isEmpty()) hijriTxt = "التاريخ الهجري";
        TextView hijri = Ui.text(this, hijriTxt, sp(19), 0xFFE5DFB6, false);
        hijri.setGravity(android.view.Gravity.RIGHT);
        hijri.setPadding(0, dp(4), 0, 0);
        LinearLayout cityRow = new LinearLayout(this);
        cityRow.setOrientation(LinearLayout.HORIZONTAL);
        cityRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        cityRow.setGravity(android.view.Gravity.RIGHT | android.view.Gravity.CENTER_VERTICAL);
        // الدبوس أول عنصر من اليمين في RTL، والاسم بعده على الشمال بمسافة صغيرة ثابتة
        ImageView pin = new ImageView(this);
        pin.setImageResource(R.drawable.pin_location);
        pin.setScaleType(ImageView.ScaleType.FIT_XY);
        cityRow.addView(pin, new LinearLayout.LayoutParams(dpx(16), dpx(21)));
        View pinGap = new View(this);
        cityRow.addView(pinGap, new LinearLayout.LayoutParams(dpx(6), 1));
        cityRow.addView(city, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        right.addView(cityRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        plex(hijri, 500);
        right.addView(hijri);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        left.setGravity(android.view.Gravity.LEFT);
        left.setPadding(0, dpx(7), 0, 0);
        TextView label = Ui.text(this, "الصلاة القادمة", sp(16), 0xFFE5DFB6, false);
        plex(label, 500);
        label.setGravity(android.view.Gravity.LEFT);
        tight(label);
        tvNext = Ui.text(this, "", sp(26), 0xFFE5DFB6, true);
        plex(tvNext, 600);
        tvNext.setGravity(android.view.Gravity.LEFT);
        tight(tvNext);
        tvNext.setPadding(0, 0, 0, dp(2));
        tvLeft = Ui.text(this, "", sp(13), 0xFFE5DFB6, false);
        plex(tvLeft, 500);
        tvLeft.setGravity(android.view.Gravity.CENTER);
        tvLeft.setBackground(Ui.bg(0x59E6C98C, 20f, this));
        tvLeft.setPadding(dp(10), dp(0), dp(10), dp(0));
        left.addView(label);
        LinearLayout.LayoutParams nextLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        // في التصميم السطرين لازقين في بعض — السطر اللي فوق بياخد فراغ أقل من اللي بيبان
        nextLp.topMargin = -dpx(10);
        left.addView(tvNext, nextLp);
        left.addView(tvLeft, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        top.addView(right, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        leftLp.leftMargin = dpx(17);
        top.addView(left, leftLp);
        card.addView(top);

        LinearLayout.LayoutParams stripLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stripLp.topMargin = dpx(8);
        card.addView(timesStrip(now, GOLD), stripLp);

        box.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.setMinimumHeight(dpx(206));

        refreshNext();
        return box;
    }

    /** ركن مزخرف من التصميم نفسه فوق حرف الكارت. */
    private void addCorner(FrameLayout box, int res, int gravity) {
        ImageView v = new ImageView(this);
        v.setImageResource(res);
        v.setScaleType(ImageView.ScaleType.FIT_XY);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dpx(66), dpx(66), gravity);
        box.addView(v, lp);
    }

    /** شريط المواقيت الخمسة بالنقط (الصلاة القادمة نقطتها أبرز). */
    private View timesStrip(long now, int gold) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setPadding(0, dp(0), 0, 0);
        try {
            PrayerTimes pt = PrayerTimes.compute(java.util.Calendar.getInstance(),
                    prefs.getLat(), prefs.getLon(),
                    PrayerTimes.method(prefs.getPrayerMethod()), prefs.isHanafiAsr());
            int[] order = {PrayerTimes.FAJR, PrayerTimes.DHUHR, PrayerTimes.ASR,
                    PrayerTimes.MAGHRIB, PrayerTimes.ISHA};
            long next = 0L;
            for (int i = 0; i < 6; i++) {
                if (i == PrayerTimes.SUNRISE) continue;
                if (pt.timeMillis[i] > now) { next = pt.timeMillis[i]; break; }
            }
            for (int p : order) {
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
                View dot = new View(this);
                boolean isNext = pt.timeMillis[p] == next;
                dot.setBackground(Ui.bg(isNext ? 0xFFF3D88F : 0xC8D9B45B, 8f, this));
                col.addView(dot, new LinearLayout.LayoutParams(dp(isNext ? 10 : 8), dp(isNext ? 10 : 8)));
                TextView nm = Ui.text(this, PrayerTimes.NAMES[p], sp(13), 0xFFE5DFB6, false);
                plex(nm, 500);
                nm.setGravity(android.view.Gravity.CENTER);
                nm.setSingleLine(true);
                nm.setMaxLines(1);
                nm.setPadding(0, dp(0), 0, 0);
                TextView tm = Ui.text(this, Text.clock(pt.timeMillis[p]), sp(14), 0xFFE5DFB6, false);
                plex(tm, 400);
                tm.setGravity(android.view.Gravity.CENTER);
                tm.setSingleLine(true);
                tm.setMaxLines(1);
                col.addView(nm);
                col.addView(tm);
                row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
        } catch (Throwable ignored) {
        }
        FrameLayout strip = new FrameLayout(this);
        View line = new View(this);
        line.setBackgroundColor(0xFF577564);
        FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dpx(1.6f)));
        llp.leftMargin = dpx(57);
        llp.rightMargin = dpx(57);
        llp.topMargin = dpx(9);
        strip.addView(line, llp);
        strip.addView(row, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return strip;
    }

    /** نص في سطر لوحده على اليمين. */
    private TextView rightText(String s, float size, int color, boolean bold) {
        TextView t = Ui.text(this, s, size, color, bold);
        t.setGravity(android.view.Gravity.RIGHT);
        t.setTextDirection(View.TEXT_DIRECTION_RTL);
        t.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return t;
    }

    /** يحسب الصلاة الجاية من مواقيت النهارده (وبكرة لو خلص اليوم) ويكتب الوقت الباقي. */
    /** مواقيت اليوم محفوظة: العدّاد بيتحدّث كل ثانية، فالحساب بيتعمل مرة في اليوم أو لما الإعدادات تتغير. */
    private String ptTodayKey;
    private PrayerTimes ptToday;
    private String ptNextKey;
    private PrayerTimes ptNext;

    private static String dayKey(java.util.Calendar day) {
        return day.get(java.util.Calendar.YEAR) + "-" + day.get(java.util.Calendar.DAY_OF_YEAR);
    }

    private String timesSig(java.util.Calendar day) {
        return dayKey(day) + "|" + prefs.getLat() + "|" + prefs.getLon() + "|"
                + prefs.getPrayerMethod() + "|" + prefs.isHanafiAsr();
    }

    /** مواقيت اليوم (محفوظة). */
    private PrayerTimes dayTimes(java.util.Calendar day) {
        String sig = timesSig(day);
        if (ptToday == null || !sig.equals(ptTodayKey)) {
            ptToday = PrayerTimes.compute(day, prefs.getLat(), prefs.getLon(),
                    PrayerTimes.method(prefs.getPrayerMethod()), prefs.isHanafiAsr());
            ptTodayKey = sig;
        }
        return ptToday;
    }

    /** مواقيت بكرة (محفوظة كمان، عشان بعد العشاء الكارت بيشاور على فجر بكرة). */
    private PrayerTimes nextDayTimes(java.util.Calendar day) {
        String sig = timesSig(day);
        if (ptNext == null || !sig.equals(ptNextKey)) {
            ptNext = PrayerTimes.compute(day, prefs.getLat(), prefs.getLon(),
                    PrayerTimes.method(prefs.getPrayerMethod()), prefs.isHanafiAsr());
            ptNextKey = sig;
        }
        return ptNext;
    }

    /** نص «باقي …»: الساعة لوحدها لو مفيش دقايق، والدقيقة الأخيرة بالثواني. */
    static String countdownText(long left) {
        if (left < 60000L) {
            return Text.num((int) Math.max(1, left / 1000L)) + " ثانية";
        }
        long hh = left / 3600000L;
        long mm = (left / 60000L) % 60L;
        if (hh > 0 && mm > 0) return Text.num((int) hh) + " ساعة و" + Text.num((int) mm) + " دقيقة";
        if (hh > 0) return Text.num((int) hh) + " ساعة";
        return Text.num((int) mm) + " دقيقة";
    }

    private void refreshNext() {
        if (tvNext == null) return;
        try {
            java.util.Calendar now = java.util.Calendar.getInstance();
            PrayerTimes today = dayTimes(now);
            long t = System.currentTimeMillis();
            long best = 0;
            int idx = -1;
            for (int i = 0; i < 6; i++) {
                if (i == PrayerTimes.SUNRISE) continue;
                if (today.timeMillis[i] > t) {
                    best = today.timeMillis[i];
                    idx = i;
                    break;
                }
            }
            if (idx < 0) {
                java.util.Calendar nd = (java.util.Calendar) now.clone();
                nd.add(java.util.Calendar.DAY_OF_MONTH, 1);
                PrayerTimes tm = nextDayTimes(nd);
                best = tm.timeMillis[PrayerTimes.FAJR];
                idx = PrayerTimes.FAJR;
            }
            tvNext.setText(PrayerTimes.NAMES[idx] + " " + Text.clock(best));
            tvLeft.setText("باقي " + countdownText(Math.max(0, best - t)));
        } catch (Throwable ignored) {
        }
    }

    /**
     * إطار بخلفية صورة: الطبقة دي مش بتعلن مقاس أصلي، فالكارت بياخد ارتفاع محتواه
     * مش ارتفاع صورة الإطار (اللي كان بيقص النص أو بيسيب فراغ تحته).
     */
    private static class FrameLayer extends android.graphics.drawable.LayerDrawable {
        FrameLayer(android.graphics.drawable.Drawable[] layers) {
            super(layers);
        }

        @Override
        public int getIntrinsicWidth() {
            return -1;
        }

        @Override
        public int getIntrinsicHeight() {
            return -1;
        }

        @Override
        public int getMinimumWidth() {
            return 0;
        }

        @Override
        public int getMinimumHeight() {
            return 0;
        }
    }

    /** خلفية كارت بإطار من أصول التصميم فوق تعبئة لونية. */
    private FrameLayer framedBg(int frameRes, int bgRes) {
        android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeResource(getResources(), bgRes);
        android.graphics.Bitmap f = android.graphics.BitmapFactory.decodeResource(getResources(), frameRes);
        return new FrameLayer(new android.graphics.drawable.Drawable[]{
                new android.graphics.drawable.BitmapDrawable(getResources(), b),
                new android.graphics.drawable.BitmapDrawable(getResources(), f)});
    }

    private FrameLayer framed(int frameRes, int fill) {
        android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeResource(
                getResources(), frameRes);
        return new FrameLayer(new android.graphics.drawable.Drawable[]{
                Ui.bg(fill, dpx(11) / getResources().getDisplayMetrics().density, this),
                new android.graphics.drawable.BitmapDrawable(getResources(), bm)});
    }

    private android.graphics.drawable.GradientDrawable tileBg() {
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(0xFF123C35);
        g.setCornerRadius(dpx(11));
        g.setStroke(Math.max(1, dpx(1)), 0xFF325F56);
        return g;
    }

    /** بلاطة قسم: أيقونة من التصميم على اليمين والنص على شمالها (RTL). */
    /** شريط صغير جوه البلاطة زي التصميم. */
    private TextView chip(String text, View.OnClickListener click) {
        TextView c = Ui.text(this, text, sp(11), 0xFFEDE6C4, false);
        plex(c, 500);
        c.setGravity(android.view.Gravity.CENTER);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(0xFF2C5549);
        bg.setCornerRadius(dpx(11));
        c.setBackground(bg);
        c.setPadding(dpx(9), dpx(3), dpx(9), dpx(3));
        c.setSingleLine(true);
        c.setIncludeFontPadding(false);
        if (click != null) c.setOnClickListener(click);
        return c;
    }

    /** بلاطة بعنوان + شرائط تحته (زي «الأذكار» و«السبحة» في التصميم). */
    private View tileWithChips(String label, int icon, View[] chips, int iconW, int iconH,
                               float labelPx, int height) {
        FrameLayout t = new FrameLayout(this);
        t.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        t.setBackground(tileBg());
        final int iconEdge = 18, textGap = 4, textEdge = 10;

        ImageView iv = new ImageView(this);
        iv.setImageResource(icon);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(dpx(iconW), dpx(iconH),
                android.view.Gravity.RIGHT | android.view.Gravity.CENTER_VERTICAL);
        ip.rightMargin = dpx(iconEdge);
        t.addView(iv, ip);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(android.view.Gravity.RIGHT | android.view.Gravity.CENTER_VERTICAL);
        TextView tv = Ui.text(this, label, sp(labelPx), 0xFFE5DFB6, true);
        plex(tv, 600);
        tv.setSingleLine(true);
        tv.setGravity(android.view.Gravity.RIGHT);
        autoFit(tv, labelPx, 1);
        box.addView(tv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setGravity(android.view.Gravity.RIGHT);
        for (int i = 0; i < chips.length; i++) {
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) clp.rightMargin = dpx(6);
            strip.addView(chips[i], clp);
        }
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dpx(5);
        box.addView(strip, slp);

        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        bp.rightMargin = dpx(iconEdge + iconW + textGap);
        bp.leftMargin = dpx(textEdge);
        t.addView(box, bp);

        t.setLayoutParams(new LinearLayout.LayoutParams(0, height, 1f));
        return t;
    }

    /** أكبر مقاس يدخل في المساحة المحجوزة للنص — يصغر درجة درجة بدل ما يدخل على الأيقونة. */
    private void autoFit(TextView tv, float labelPx, int maxLines) {
        tv.setMaxLines(maxLines);
        float maxSp = sp(labelPx);
        int hi = Math.max(6, Math.round(maxSp));
        int lo = Math.max(5, Math.round(maxSp * 0.72f));
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            tv.setAutoSizeTextTypeUniformWithConfiguration(
                    lo, hi, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        }
    }

    /** محاذاة بصرية لكل أيقونة (مولّدة آليًا بـ /downloads/gen-icon-align.py):
     *  أول حبر على نفس العمود + مركز الحبر على مركز سطر النص، في كل البلاطات. */
    private static final java.util.HashMap<Integer, Integer> ICON_RIGHT = new java.util.HashMap<>();
    private static final java.util.HashMap<Integer, Integer> ICON_TOP = new java.util.HashMap<>();
    static {
        ICON_RIGHT.put(R.drawable.hm_adhkar, 17);
        ICON_RIGHT.put(R.drawable.hm_calendar, 16);
        ICON_RIGHT.put(R.drawable.hm_duas, 15);
        ICON_RIGHT.put(R.drawable.hm_fasting, 17);
        ICON_RIGHT.put(R.drawable.hm_fiqh, 21);
        ICON_RIGHT.put(R.drawable.hm_hadith, 19);
        ICON_RIGHT.put(R.drawable.hm_hajj, 16);
        ICON_RIGHT.put(R.drawable.hm_khutbas, 16);
        ICON_RIGHT.put(R.drawable.hm_mosques, 19);
        ICON_RIGHT.put(R.drawable.hm_names, 21);
        ICON_RIGHT.put(R.drawable.hm_occasions, 22);
        ICON_RIGHT.put(R.drawable.hm_prayer, 20);
        ICON_RIGHT.put(R.drawable.hm_prophets, 19);
        ICON_RIGHT.put(R.drawable.hm_qibla, 16);
        ICON_RIGHT.put(R.drawable.hm_ramadan, 15);
        ICON_RIGHT.put(R.drawable.hm_ruqyah, 19);
        ICON_RIGHT.put(R.drawable.hm_tasbih, 23);
        ICON_RIGHT.put(R.drawable.hm_zakat, 16);
        ICON_TOP.put(R.drawable.hm_adhkar, -2);
        ICON_TOP.put(R.drawable.hm_calendar, -3);
        ICON_TOP.put(R.drawable.hm_duas, -3);
        ICON_TOP.put(R.drawable.hm_fasting, -2);
        ICON_TOP.put(R.drawable.hm_fiqh, -6);
        ICON_TOP.put(R.drawable.hm_hadith, 1);
        ICON_TOP.put(R.drawable.hm_hajj, 4);
        ICON_TOP.put(R.drawable.hm_khutbas, -6);
        ICON_TOP.put(R.drawable.hm_mosques, -6);
        ICON_TOP.put(R.drawable.hm_names, 1);
        ICON_TOP.put(R.drawable.hm_occasions, -6);
        ICON_TOP.put(R.drawable.hm_prayer, -3);
        ICON_TOP.put(R.drawable.hm_prophets, -3);
        ICON_TOP.put(R.drawable.hm_qibla, 5);
        ICON_TOP.put(R.drawable.hm_ramadan, -3);
        ICON_TOP.put(R.drawable.hm_ruqyah, 3);
        ICON_TOP.put(R.drawable.hm_tasbih, 6);
        ICON_TOP.put(R.drawable.hm_zakat, -6);
    }

    /** تصحيح بصري لكل أيقونة بالبكسل */
    private static final java.util.HashMap<Integer, Integer> ICON_SHIFT = new java.util.HashMap<>();
    static {
        ICON_SHIFT.put(R.drawable.hm_adhkar, 3);
        ICON_SHIFT.put(R.drawable.hm_calendar, 5);
        ICON_SHIFT.put(R.drawable.hm_duas, 6);
        ICON_SHIFT.put(R.drawable.hm_fasting, 4);
        ICON_SHIFT.put(R.drawable.hm_fiqh, 0);
        ICON_SHIFT.put(R.drawable.hm_hadith, 0);
        ICON_SHIFT.put(R.drawable.hm_hajj, 5);
        ICON_SHIFT.put(R.drawable.hm_khutbas, 0);
        ICON_SHIFT.put(R.drawable.hm_mosques, 12);
        ICON_SHIFT.put(R.drawable.hm_names, 0);
        ICON_SHIFT.put(R.drawable.hm_occasions, 3);
        ICON_SHIFT.put(R.drawable.hm_prayer, 12);
        ICON_SHIFT.put(R.drawable.hm_prophets, 0);
        ICON_SHIFT.put(R.drawable.hm_qibla, 5);
        ICON_SHIFT.put(R.drawable.hm_ramadan, 5);
        ICON_SHIFT.put(R.drawable.hm_ruqyah, 13);
        ICON_SHIFT.put(R.drawable.hm_tasbih, 7);
        ICON_SHIFT.put(R.drawable.hm_zakat, 4);
    }

    /** تصحيح رأسي بالبكسل */
    private static final java.util.HashMap<Integer, Integer> ICON_VSHIFT = new java.util.HashMap<>();
    static {
        ICON_VSHIFT.put(R.drawable.hm_adhkar, 1);
        ICON_VSHIFT.put(R.drawable.hm_duas, -2);
        ICON_VSHIFT.put(R.drawable.hm_fasting, 7);
        ICON_VSHIFT.put(R.drawable.hm_hajj, -2);
        ICON_VSHIFT.put(R.drawable.hm_mosques, 4);
        ICON_VSHIFT.put(R.drawable.hm_prayer, -1);
        ICON_VSHIFT.put(R.drawable.hm_ramadan, 4);
        ICON_VSHIFT.put(R.drawable.hm_tasbih, -2);
        ICON_VSHIFT.put(R.drawable.hm_zakat, -1);
    }

    /** ضلع مربع الأيقونة الموحّد بوحدات التصميم (= ٩٨px على شاشة ١٠٨٠). */
    private static final int ICON_BOX = 61;

    private View tile(String label, int icon, Class<?> target, String extraTitle, String extraNote,
                      int iconW, int iconH, float labelPx, int height, boolean vertical) {
        return tile(label, icon, target, extraTitle, extraNote, iconW, iconH, labelPx, height, vertical, false);
    }

    private View tile(String label, int icon, Class<?> target, String extraTitle, String extraNote,
                      int iconW, int iconH, float labelPx, int height, boolean vertical, boolean pinOnIcon) {
        // مربع أيقونة موحّد لكل البلاطات: الحبر بيتوسّط جواه (FIT_CENTER) فالمسافة بين النص
        // وأول حبر في الأيقونة واحدة، وحرف النص على عمود واحد، والمركز الرأسي واحد.
        iconW = ICON_BOX;
        iconH = ICON_BOX;
        FrameLayout t = new FrameLayout(this);
        t.setClipChildren(false);
        t.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        t.setBackground(tileBg());

        // عمود الأيقونة محجوز بمقاسها + مسافة، والنص محصور في الباقي — ممنوع أي تقاطع.
        final int iconEdge = 18;   // هامش الأيقونة من حرف البلاطة
        final int textGap = 10;    // ١٦px بين آخر حبر في النص وأول حبر في الأيقونة
        final int textEdge = 10;   // هامش النص من الحرف التاني

        // مقاس الأيقونة الفعلي بعد التصغير جوه المربع الموحّد — من غير أي هامش داخلي،
        // فأول حبر في الأيقونة بيقع بالظبط على حرفها الشمال، والمسافة ١٦px في كل البلاطات.
        android.graphics.drawable.Drawable dr = getResources().getDrawable(icon);
        int srcW = Math.max(1, dr.getIntrinsicWidth());
        int srcH = Math.max(1, dr.getIntrinsicHeight());
        float fit = Math.min(dpx(ICON_BOX) / (float) srcW, dpx(ICON_BOX) / (float) srcH);
        final int drawW = Math.round(srcW * fit);
        final int drawH = Math.round(srcH * fit);

        ImageView iv = new ImageView(this);
        iv.setImageResource(icon);
        iv.setScaleType(ImageView.ScaleType.FIT_XY);
        FrameLayout.LayoutParams ip;
        if (vertical) {
            ip = new FrameLayout.LayoutParams(drawW, drawH,
                    android.view.Gravity.CENTER_HORIZONTAL | android.view.Gravity.TOP);
            ip.topMargin = dpx(16);
        } else {
            ip = new FrameLayout.LayoutParams(drawW, drawH,
                    android.view.Gravity.RIGHT | android.view.Gravity.CENTER_VERTICAL);
            Integer sh = ICON_SHIFT.get(icon);
            ip.rightMargin = dpx(iconEdge) + (sh != null ? sh : 0);
            Integer vs = ICON_VSHIFT.get(icon);
            ip.topMargin = (vs != null ? vs : 0);
        }
        if (pinOnIcon) {
            // زي التصميم: دبوس صغير على ركن الأيقونة العلوي، جوّه البلاطة
            FrameLayout iconBox = new FrameLayout(this);
            iconBox.setClipChildren(false);
            iconBox.addView(iv, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            ImageView pin2 = new ImageView(this);
            pin2.setImageResource(R.drawable.pin_location);
            pin2.setScaleType(ImageView.ScaleType.FIT_XY);
            FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(dpx(15), dpx(19),
                    android.view.Gravity.TOP | android.view.Gravity.RIGHT);
            plp.topMargin = -dpx(6);
            iconBox.addView(pin2, plp);
            t.addView(iconBox, ip);
        } else {
            t.addView(iv, ip);
        }

        TextView tv = Ui.text(this, label, sp(labelPx), 0xFFE5DFB6, true);
        plex(tv, 600);
        FrameLayout.LayoutParams tp;
        if (vertical) {
            // النص تحت الأيقونة بالظبط: ١٦ فوقها + ارتفاعها + ٤ مسافة
            tv.setSingleLine(true);
            tv.setGravity(android.view.Gravity.CENTER_HORIZONTAL | android.view.Gravity.TOP);
            tp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tp.topMargin = dpx(16) + drawH + dpx(4);
            tp.leftMargin = dpx(6);
            tp.rightMargin = dpx(6);
            autoFit(tv, labelPx, 1);
        } else {
            // النص محصور في المساحة اللي قبل عمود الأيقونة: يلتف سطرين أو يصغر درجة
            tv.setSingleLine(false);
            tv.setMaxLines(2);
            tv.setGravity(android.view.Gravity.RIGHT | android.view.Gravity.CENTER_VERTICAL);
            tp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            tp.rightMargin = dpx(iconEdge) + drawW + dpx(textGap);
            tp.leftMargin = dpx(textEdge);
            autoFit(tv, labelPx, 2);
        }
        t.addView(tv, tp);

        final Class<?> tgt = target;
        final String et = extraTitle, en = extraNote;
        final String title = label;
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                open(new Section(title, 0, tgt, et, en));
            }
        });
        t.setLayoutParams(new LinearLayout.LayoutParams(0, height, 1f));
        return t;
    }

    /** «الأذكار» — نص + أيقونة بس، بنفس هندسة «القبلة» في نفس الصف. */
    private View adhkarTile() {
        return tile("الأذكار", R.drawable.hm_adhkar, AdhkarActivity.class, null, null, 49, 52, 20, dpx(76), false);
    }

    /** «السبحة» — نص + أيقونة بس، بنفس هندسة «القبلة» في نفس الصف. */
    private View tasbihTile() {
        return tile("السبحة", R.drawable.hm_tasbih, TasbihActivity.class, null, null, 60, 57, 20, dpx(76), false);
    }

    /** كارت «دولة التلاوة» تحت كارت القرآن: شعار القناة وحده، بنفس عرض الكارت وفريمه. */
    private View talawatCard() {
        FrameLayout card = new FrameLayout(this);
        card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        card.setBackground(framed(R.drawable.hm_quran_card_frame, 0xFF123931));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpx(112));
        clp.topMargin = dpx(12);
        card.setLayoutParams(clp);
        card.setClickable(true);
        card.setContentDescription("دولة التلاوة");

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.dawla_logo);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.Gravity.CENTER);
        llp.leftMargin = dpx(28);
        llp.rightMargin = dpx(28);
        llp.topMargin = dpx(14);
        llp.bottomMargin = dpx(14);
        card.addView(logo, llp);

        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                // كارت «دولة التلاوة» بيفتح صفحة القناة مباشرة (البلاي ليستات)، مش شاشة الأقسام.
                android.content.Intent ci = new android.content.Intent(MainActivity.this, LecturesSheikhActivity.class);
                ci.putExtra(LecturesSheikhActivity.EXTRA_SLUG, "ch-dawleteltlawa");
                ci.putExtra(LecturesSheikhActivity.EXTRA_NAME, "دولة التلاوة");
                startActivity(ci);
            }
        });
        return card;
    }

    /** كارت القرآن: إطار التصميم زي ما هو، والمصحف في النص وتحته كلمة «القرآن الكريم» من ملف المالك. */
    private View quranCard() {
        FrameLayout card = new FrameLayout(this);
        card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        card.setBackground(framed(R.drawable.hm_quran_card_frame, 0xFF123931));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpx(154));
        card.setLayoutParams(clp);

        // المصحف فوق والكلمة تحته، الاتنين في نص الكارت بالظبط.
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(android.view.Gravity.CENTER_HORIZONTAL | android.view.Gravity.CENTER_VERTICAL);
        FrameLayout.LayoutParams colp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.Gravity.CENTER);
        colp.topMargin = dpx(10);
        colp.bottomMargin = dpx(10);
        card.addView(col, colp);

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.hm_quran);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        col.addView(icon, new LinearLayout.LayoutParams(dpx(75), dpx(64)));

        // الكلمة نفسها من ملف المالك: الشكل والحروف زي ما هي، والحبر بقى الكريمي بتاع عناوين الكروت.
        ImageView word = new ImageView(this);
        word.setImageResource(R.drawable.quran_wordmark);
        word.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(dpx(170), dpx(56));
        wlp.topMargin = -dpx(2);
        col.addView(word, wlp);

        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new android.content.Intent(MainActivity.this, QuranHomeActivity.class));
            }
        });
        return card;
    }

    /** صف بلاطات أفقي بالمسافة بين التصميم — كل بلاطة بتاخد عرض متساوي. */
    private LinearLayout row(int height, int gap, View... views) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        r.setGravity(android.view.Gravity.RIGHT);
        r.setGravity(android.view.Gravity.RIGHT | android.view.Gravity.CENTER_VERTICAL);
        r.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, height + gap));
        for (int i = 0; i < views.length; i++) {
            if (i > 0) {
                View sp = new View(this);
                r.addView(sp, new LinearLayout.LayoutParams(gap, 1));
            }
            r.addView(views[i]);
        }
        return r;
    }

    /** الرئيسية بترتيب التصميم المعتمد: كارت القرآن ثم ٦ صفوف ثم المناسبات. */
    private View grid() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        col.setPadding(dpx(36), dpx(8), dpx(36), 0);

        col.addView(quranCard());
        col.addView(talawatCard());

        col.addView(row(dpx(76), dpx(13),
                tile("الصلاة", R.drawable.hm_prayer, SalahActivity.class, null, null, 60, 57, 20, dpx(76), false),
                tile("الأدعية", R.drawable.hm_duas, DuasActivity.class, null, null, 68, 70, 20, dpx(76), false)));
        col.addView(row(dpx(76), dpx(13),
                adhkarTile(),
                tile("القبلة", R.drawable.hm_qibla, QiblaActivity.class, null, null, 60, 57, 20, dpx(76), false)));
        col.addView(row(dpx(76), dpx(12),
                tasbihTile(),
                tile("الرقية الشرعية", R.drawable.hm_ruqyah, RuqyaActivity.class, null, null, 60, 57, 20, dpx(76), false)));
        col.addView(row(dpx(110), dpx(13),
                tile("خطب و دروس", R.drawable.hm_khutbas, LecturesActivity.class, null, null, 70, 62, 13, dpx(110), true),
                tile("قصص الأنبياء", R.drawable.hm_prophets, QasasActivity.class, null, null, 70, 62, 13, dpx(110), true),
                tile("أسماء الله الحسنى", R.drawable.hm_names, AsmaActivity.class, null, null, 70, 62, 13, dpx(110), true),
                tile("الفقه و الأحكام", R.drawable.hm_fiqh, FiqhActivity.class, null, null, 70, 62, 13, dpx(110), true),
                tile("الحديث النبوي", R.drawable.hm_hadith, HadithActivity.class, null, null, 70, 62, 13, dpx(110), true)));
        col.addView(row(dpx(69), dpx(12),
                tile("حاسبة الزكاة", R.drawable.hm_zakat, ZakatActivity.class, null, null, 54, 52, 20, dpx(69), false),
                tile("المساجد القريبة", R.drawable.hm_mosques, NearbyMosquesActivity.class, null, null, 54, 52, 20, dpx(69), false, false)));
        col.addView(row(dpx(69), dpx(12),
                tile("التقويم الهجري", R.drawable.hm_calendar, HijriCalendarActivity.class, null, null, 54, 52, 20, dpx(69), false),
                tile("صفة الحج و العمرة", R.drawable.hm_hajj, HajjActivity.class, "صفة الحج و العمرة", "hajj", 54, 52, 20, dpx(69), false)));
        col.addView(row(dpx(69), dpx(12),
                tile("إمساكية رمضان", R.drawable.hm_ramadan, RamadanActivity.class, null, null, 54, 52, 20, dpx(69), false),
                tile("إشعارات الصيام", R.drawable.hm_fasting, FastingActivity.class, null, null, 54, 52, 20, dpx(69), false)));
        col.addView(row(dpx(68), dpx(12),
                tile("المناسبات الإسلامية", R.drawable.hm_occasions, IslamicEventsActivity.class, null, null, 61, 56, 20, dpx(68), false)));
        col.addView(ayahCard(dpx(13)));
        return col;
    }

    /** نص الآية في كارت «آية وحديث اليوم» — بيتحدّث لما بيانات المصحف تتحمّل. */
    private void refreshAyah() {
        try {
            // آية قصيرة تدخل في سطر واحد بمقاس التصميم — الخط ما يصغرش عشان المحتوى
            int[] ref = DailyVerse.today();
            String body = DailyVerse.text(ref[0], ref[1]);
            String label = DailyVerse.label(ref[0], ref[1]);
            if (ayahLine != null) {
                ayahLine.setText((body == null || body.trim().isEmpty())
                        ? "" : "﴿" + body + "﴾");
            }
            if (ayahSource != null) ayahSource.setText(label);
        } catch (Throwable ignored) {
        }
    }

    /** كارت «آية وحديث اليوم» بنفس إطار التصميم ونص اليوم الحقيقي. */
    private View ayahCard(int topGap) {
        FrameLayout card = new FrameLayout(this);
        card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        card.setBackground(framed(R.drawable.hm_ayah_card_frame, 0xFF1A342B));
        // الارتفاع يتمدّد مع طول الحديث: النص عمره ما يتقص.
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = topGap;
        card.setMinimumHeight(dpx(156));
        card.setPadding(0, dpx(5), 0, dpx(5));
        card.setLayoutParams(clp);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setGravity(android.view.Gravity.CENTER_HORIZONTAL);

        TextView title = Ui.text(this, "آية و حديث اليوم", sp(23), 0xFFE8E3BB, true);
        plex(title, 600);
        title.setGravity(android.view.Gravity.CENTER);
        tight(title);
        texts.addView(title);

        String ayah = "", source = "", hadith = "";
        try {
            // آية قصيرة تدخل في سطر واحد بمقاس التصميم — الخط ما يصغرش عشان المحتوى
            int[] ref = DailyVerse.today();
            String body = DailyVerse.text(ref[0], ref[1]);
            source = DailyVerse.label(ref[0], ref[1]);
            ayah = (body == null || body.trim().isEmpty()) ? "" : "﴿" + body + "﴾";
        } catch (Throwable ignored) {
        }
        try {
            DailyHadith.load(this);
            // حديث قصير يدخل في سطرين بمقاس التصميم — الخط ما يصغرش عشان المحتوى
            DailyHadith.Item it = DailyHadith.today();
            if (it != null) hadith = it.cardText();
        } catch (Throwable ignored) {
        }

        TextView a = Ui.text(this, ayah, sp(23), 0xFFE6E3C0, true);
        naskh(a);
        a.setGravity(android.view.Gravity.CENTER);
        a.setMaxLines(2);
        tight(a);
        ayahLine = a;
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.topMargin = -dpx(6);
        texts.addView(a, alp);

        // المصدر تحت الآية في سطر لوحده
        TextView src = Ui.text(this, source, sp(16), 0xFFC9CFA8, false);
        naskh(src);
        src.setGravity(android.view.Gravity.CENTER);
        src.setMaxLines(1);
        tight(src);
        ayahSource = src;
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = -dpx(7);
        texts.addView(src, slp);

        TextView h = Ui.text(this, hadith, sp(19), 0xFFD8DCC1, false);
        naskh(h);
        h.setGravity(android.view.Gravity.CENTER);
        h.setMaxLines(2);
        tight(h);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = -dpx(8);
        texts.addView(h, hlp);

        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.CENTER);
        tlp.leftMargin = dpx(20);
        tlp.rightMargin = dpx(20);
        card.addView(texts, tlp);

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new android.content.Intent(MainActivity.this, DailyReminderActivity.class));
            }
        });
        return card;
    }

    /** الشريط السفلي: الرئيسية + الإعدادات. */
    private View footer() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        bar.setBackgroundColor(0xFF0F3431);
        bar.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpx(92)));
        bar.addView(navTab("الرئيسية", R.drawable.hm_nav_home, 0xFFE5DFB6, true, null));
        bar.addView(navTab("الإعدادات", R.drawable.hm_nav_settings, 0x99E5DFB6, false, SettingsActivity.class));
        return bar;
    }

    private View navTab(String label, int icon, int color, boolean active, final Class<?> target) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        View ind = new View(this);
        ind.setBackgroundColor(active ? 0xFFD4CC9B : 0x00000000);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dpx(82), dpx(4));
        ip.topMargin = dpx(2);
        col.addView(ind, ip);

        ImageView iv = new ImageView(this);
        iv.setImageResource(icon);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams ivp = new LinearLayout.LayoutParams(dpx(32), dpx(34));
        ivp.topMargin = dpx(10);
        col.addView(iv, ivp);

        TextView tv = Ui.text(this, label, sp(16), color, active);
        plex(tv, active ? 600 : 500);
        tv.setGravity(android.view.Gravity.CENTER);
        tv.setPadding(0, dpx(6), 0, 0);
        col.addView(tv);

        if (target != null) {
            col.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new android.content.Intent(MainActivity.this, target));
                }
            });
        }
        return col;
    }

    /** فتح قسم. */
    private void open(Section section) {
        android.content.Intent intent = new android.content.Intent(this, section.target);
        if (section.extraTitle != null) {
            intent.putExtra(PlaceholderActivity.EXTRA_TITLE, section.extraTitle);
            intent.putExtra(PlaceholderActivity.EXTRA_NOTE, section.extraNote);
        }
        startActivity(intent);
    }

    Section[] sections() {
        return new Section[]{
                new Section("الصلاة", R.drawable.ic_clock, SalahActivity.class),
                new Section("التقويم الهجري", R.drawable.ic_calendar, HijriCalendarActivity.class),
                new Section("القرآن", R.drawable.ic_book, QuranHomeActivity.class),
                new Section("الأذكار", R.drawable.ic_beads, AdhkarActivity.class),
                new Section("الفقه", R.drawable.ic_pen, FiqhActivity.class),
                new Section("الأدعية", R.drawable.ic_hands, DuasActivity.class),
                new Section("الأحاديث", R.drawable.ic_scroll, HadithActivity.class),
                new Section("القبلة", R.drawable.ic_compass, QiblaActivity.class),
                new Section("أسماء الله الحسنى", R.drawable.ic_star, AsmaActivity.class),
                new Section("السبحة", R.drawable.ic_tasbih, TasbihActivity.class),
                new Section("قصص الأنبياء", R.drawable.ic_pen, QasasActivity.class),
                new Section("حاسبة الزكاة", R.drawable.ic_calculator, ZakatActivity.class),
                new Section("المناسبات الإسلامية", R.drawable.ic_calendar_star, IslamicEventsActivity.class),
                new Section("الرقية الشرعية", R.drawable.ic_shield, RuqyaActivity.class),
                new Section("صفة الحج و العمرة", R.drawable.ic_kaaba, HajjActivity.class, "صفة الحج و العمرة", "hajj"),
                new Section("آية و حديث اليوم", R.drawable.ic_quote, DailyReminderActivity.class),
                new Section("إشعارات الصيام", R.drawable.ic_moon, FastingActivity.class),
                new Section("إمساكية رمضان", R.drawable.ic_lantern, RamadanActivity.class),
        };
    }

    private int dp(float v) {
        return Ui.dp(this, v);
    }
}
