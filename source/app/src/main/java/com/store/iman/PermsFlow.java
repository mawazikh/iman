package com.store.iman;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

/**
 * طلب الصلاحيات أول ما التطبيق يتفتح (وبعد أي تحديث لو واحدة ناقصة) — بالترتيب:
 * الإشعارات، ثم المنبهات الدقيقة، ثم استثناء البطارية.
 * كل واحدة بتتنادى بس لو ناقصة فعلًا، وشاشة توضيحية قصيرة قبلها، ومفيش تكرار
 * لو المستخدم رفضها في نفس الجلسة.
 */
public class PermsFlow {

    public static final String STEP_NOTIF = "notif";
    /** صلاحية الموقع: أساس مواقيت الصلاة والقبلة. */
    public static final String STEP_LOCATION = "location";
    public static final String STEP_EXACT = "exact";
    public static final String STEP_BATTERY = "battery";
    /** خطوة حماية التطبيق من القتل على هواتف Honor/Huawei وغيرها. */
    public static final String STEP_OEM = "oem";

    /** الترتيب المعتمد. */
    public static final String[] ORDER = {STEP_NOTIF, STEP_LOCATION, STEP_EXACT, STEP_BATTERY, STEP_OEM};

    /** مفتاح «عرضنا الخطوة دي خلاص» — عشان ما تتسألش مرتين. */
    static final String KEY_OEM_DONE = "oem_done";

    static final String PREFS = "islami_perms_flow";
    private static final String KEY_ASKED_VC = "asked_vc_";

    /** الخطوة اللي شغالة دلوقتي (بين الشاشة التوضيحية والرجوع من شاشة النظام). */
    static String current;

    /** اترفضت في الجلسة دي؟ مش بنسأل تاني فيها. */
    private static final java.util.Set<String> refused = new java.util.HashSet<String>();
    /** سألناها في الجلسة دي؟ (منع التكرار لو الشاشة اتنادت أكتر من مرة). */
    private static final java.util.Set<String> askedNow = new java.util.HashSet<String>();

    // ===== حالة كل صلاحية =====

    /** الموقع مسموح (دقيق أو تقريبي — أي واحد بيكفي لمواقيت الصلاة). */
    static boolean hasLocation(Context c) {
        try {
            return c.checkSelfPermission("android.permission.ACCESS_FINE_LOCATION")
                    == android.content.pm.PackageManager.PERMISSION_GRANTED
                    || c.checkSelfPermission("android.permission.ACCESS_COARSE_LOCATION")
                    == android.content.pm.PackageManager.PERMISSION_GRANTED;
        } catch (RuntimeException e) {
            return false;
        }
    }

    static boolean hasNotif(Context c) {
        try {
            if (Build.VERSION.SDK_INT < 33) return true;
            return c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                    == android.content.pm.PackageManager.PERMISSION_GRANTED;
        } catch (RuntimeException t) {
            return true;
        }
    }

    static boolean hasExact(Context c) {
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true;
            android.app.AlarmManager am =
                    (android.app.AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            return am == null || am.canScheduleExactAlarms();
        } catch (RuntimeException t) {
            return true;
        }
    }

    static boolean hasBattery(Context c) {
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true;
            android.os.PowerManager pm =
                    (android.os.PowerManager) c.getSystemService(Context.POWER_SERVICE);
            return pm == null || pm.isIgnoringBatteryOptimizations(c.getPackageName());
        } catch (RuntimeException t) {
            return true;
        }
    }

    /** الهواتف اللي فيها مدير بدء تشغيل بيقتل التطبيقات في الخلفية. */
    static boolean oemNeedsStep(Context c) {
        return oemNeedsStepFor(Build.MANUFACTURER);
    }

    /** نفس الحكم بس على اسم مُصنّع جاي من برّه (للتست). */
    static boolean oemNeedsStepFor(String manufacturer) {
        try {
            String m = manufacturer == null ? "" : manufacturer.toLowerCase(java.util.Locale.ROOT);
            return m.contains("honor") || m.contains("huawei") || m.contains("xiaomi")
                    || m.contains("redmi") || m.contains("poco") || m.contains("oppo")
                    || m.contains("vivo") || m.contains("realme") || m.contains("oneplus")
                    || m.contains("samsung") || m.contains("meizu") || m.contains("asus")
                    || m.contains("letv") || m.contains("nokia");
        } catch (RuntimeException t) {
            return false;
        }
    }

    /** الخطوة اتعرضت قبل كده؟ أو الجهاز مش محتاجها؟ */
    static boolean hasOem(Context c) {
        try {
            if (!oemNeedsStep(c)) return true;
            return prefs(c).getBoolean(KEY_OEM_DONE, false);
        } catch (RuntimeException t) {
            return true;
        }
    }

    static boolean has(Context c, String step) {
        if (STEP_NOTIF.equals(step)) return hasNotif(c);
        if (STEP_LOCATION.equals(step)) return hasLocation(c);
        if (STEP_EXACT.equals(step)) return hasExact(c);
        if (STEP_BATTERY.equals(step)) return hasBattery(c);
        // حماية الإغلاق: «تم» بمعنى إن المستخدم ضغط الزرار مرة واحدة — مش استنتاج.
        if (STEP_OEM.equals(step)) return prefs(c).getBoolean(KEY_OEM_DONE, false);
        return true;
    }

    /**
     * شاشات «التطبيقات المحمية» المعروفة، بالترتيب. بنجرّب كل واحدة:
     * مكوّن صريح، أو أكشن على باكدج معيّن. اللي بيرمي SecurityException بيتخطى.
     */
    private static final String[][] OEM_COMPONENTS = {
            {"com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmanager.StartupNormalAppListActivity"},
            {"com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"},
            {"com.hihonor.systemmanager", "com.hihonor.systemmanager.appcontrol.activity.StartupAppControlActivity"},
            {"com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"},
            {"com.huawei.systemmanager", "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity"},
            {"com.huawei.systemmanager", "com.huawei.systemmanager.optimize.bootstart.BootStartActivity"},
            {"com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"},
            {"com.hihonor.devicemanager", "com.hihonor.devicemanager.ui.MainScreenActivity"},
    };

    /** أكشنات معروفة كمان (بعض الإصدارات بتفتح بالقصد مش بالمكوّن). */
    private static final String[][] OEM_ACTIONS = {
            {"com.huawei.systemmanager", "huawei.intent.action.APP_STARTUP_SETTINGS"},
    };

    /** أول مكوّن موجود لشاشة «التطبيقات المحمية» — أو null لو مفيش. */
    static android.content.ComponentName oemComponent(Context c) {
        for (String[] t : OEM_COMPONENTS) {
            try {
                android.content.ComponentName cn = new android.content.ComponentName(t[0], t[1]);
                if (c.getPackageManager().resolveActivity(new Intent().setComponent(cn), 0) != null) {
                    return cn;
                }
            } catch (RuntimeException ignored) {
            }
        }
        return null;
    }

    /** أول Intent يقدر يفتح شاشة الحماية (مكوّن أو أكشن)، أو null. */
    static Intent oemIntent(Context c) {
        android.content.ComponentName cn = oemComponent(c);
        if (cn != null) return new Intent().setComponent(cn);
        for (String[] t : OEM_ACTIONS) {
            try {
                Intent i = new Intent(t[1]).setPackage(t[0]);
                if (c.getPackageManager().resolveActivity(i, 0) != null) return i;
            } catch (RuntimeException ignored) {
            }
        }
        return null;
    }

    // ===== الشاشة التوضيحية =====

    /** عنوان الشاشة التوضيحية. */
    static String title(String step) {
        if (STEP_NOTIF.equals(step)) return "الإشعارات";
        if (STEP_LOCATION.equals(step)) return "الموقع";
        if (STEP_EXACT.equals(step)) return "المنبهات الدقيقة";
        if (STEP_BATTERY.equals(step)) return "البطارية";
        if (STEP_OEM.equals(step)) return "حماية من الإغلاق";
        return "";
    }

    /** سطرين بالكتير: ليه محتاجين الصلاحية. */
    static String reason(String step) {
        if (STEP_NOTIF.equals(step)) {
            return "الأذان وأذكار الصباح والمساء وآية اليوم تصلك كإشعار. بدون هذا الإذن لن تصلك.";
        }
        if (STEP_LOCATION.equals(step)) {
            return "محتاجين موقعك عشان نحسب مواقيت الصلاة واتجاه القبلة بدقة. من غير الإذن ده بنستخدم مدينة افتراضية.";
        }
        if (STEP_EXACT.equals(step)) {
            return "الأذان يجب أن يضرب في وقته بالثانية. بدون هذا الإذن قد يؤجله النظام.";
        }
        if (STEP_BATTERY.equals(step)) {
            return "لكي يبقى الأذان يعمل والتطبيق مغلق في الخلفية.";
        }
        if (STEP_OEM.equals(step)) {
            return "هاتفك بيقفل التطبيقات اللي في الخلفية، فالأذان ما بيضربش. فعّل «إيمان» في قايمة التطبيقات المحمية.";
        }
        return "";
    }

    /** الثلاثة مفعّلة كلها؟ */
    static boolean allGranted(Context c) {
        return hasNotif(c) && hasExact(c) && hasBattery(c);
    }

    static String confirmLabel(String step) {
        if (STEP_NOTIF.equals(step)) return "السماح بالإشعارات";
        if (STEP_LOCATION.equals(step)) return "السماح بالموقع";
        if (STEP_EXACT.equals(step)) return "فتح الإعدادات";
        if (STEP_BATTERY.equals(step)) return "فتح الإعدادات";
        if (STEP_OEM.equals(step)) return "فتح القائمة";
        return "متابعة";
    }

    // ===== التتابع =====

    /** أول خطوة ناقصة ولسه ما اتسألتش، أو null لو خلصنا. */
    static String nextStep(Context c) {
        for (String step : ORDER) {
            if (has(c, step)) continue;
            if (refused.contains(step)) continue;
            if (askedNow.contains(step)) continue;
            if (askedForVersion(c, step)) continue;
            return step;
        }
        return null;
    }

    /**
     * يبدأ/يكمّل الطلب: بيفتح الشاشة التوضيحية لأول خطوة ناقصة.
     * بيرجع true لو فتح شاشة، false لو مفيش حاجة ناقصة (وساعتها بيسجّل النتيجة).
     */
    public static boolean start(Activity a) {
        if (a == null) return false;
        String step = nextStep(a);
        if (step == null) {
            finished(a);
            return false;
        }
        current = step;
        for (String s : ORDER) {
            askedNow.add(s);
            if (!has(a, s)) markAsked(a, s);
        }
        try {
            a.startActivity(new Intent(a, PermsIntroActivity.class)
                    .putExtra(PermsIntroActivity.EXTRA_STEP, step));
            return true;
        } catch (RuntimeException t) {
            current = null;
            return false;
        }
    }

    /**
     * رجوع المستخدم من شاشة النظام (أو من الشاشة التوضيحية): لو الصلاحية اتفعّلت نكمّل
     * للي بعدها، ولو اترفضت بنسجّلها ونكمّل برضه — التطبيق بيفضل شغال.
     */
    public static void afterReturn(Activity a) {
        if (a == null) return;
        String step = current;
        current = null;
        if (step != null && !has(a, step)) {
            refused.add(step);
            AlarmLog.note(a, "الصلاحيات: " + title(step) + " اتأجلت — التطبيق شغال من غيرها");
        } else if (step != null) {
            AlarmLog.note(a, "الصلاحيات: " + title(step) + " اتفعّلت");
        }
        if (nextStep(a) != null) {
            start(a);
        } else {
            finished(a);
        }
    }

    /** المستخدم قال «مش دلوقتي» في الشاشة التوضيحية. */
    public static void skip(Activity a, String step) {
        current = null;
        refused.add(step);
        AlarmLog.note(a, "الصلاحيات: " + title(step) + " اتأجلت — التطبيق شغال من غيرها");
        if (nextStep(a) != null) {
            start(a);
        } else {
            finished(a);
        }
    }

    /** خلصنا: نعيد الجدولة ونسجّل النتيجة. */
    static void finished(Activity a) {
        if (a == null) return;
        boolean notif = hasNotif(a), exact = hasExact(a), battery = hasBattery(a);
        StringBuilder miss = new StringBuilder();
        if (!notif) miss.append("الإشعارات ");
        if (!exact) miss.append("المنبهات الدقيقة ");
        if (!battery) miss.append("استثناء البطارية ");
        boolean oem = hasOem(a);
        if (!oem) miss.append("حماية من الإغلاق ");
        if (miss.length() == 0) {
            AlarmLog.note(a, "الصلاحيات: كلها اتفعّلت (إشعارات + منبهات دقيقة + بطارية + حماية)");
        } else {
            AlarmLog.note(a, "الصلاحيات: ناقص — " + miss.toString().trim()
                    + " — التطبيق شغال والجدولة مكمّلة");
        }
        try {
            PrayerScheduler.rescheduleAll(a, com.store.iman.sched.AlarmSync.Reason.PERMISSION_CHANGED);
        } catch (RuntimeException ignored) {
        }
    }

    // ===== اللي فتحنا شاشته =====

    /** بيفتح شاشة النظام/الحوار الرسمي للصلاحية. */
    static void request(Activity a, String step) {
        try {
            if (STEP_NOTIF.equals(step)) {
                if (Build.VERSION.SDK_INT >= 33) {
                    a.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 8);
                }
                return;
            }
            if (STEP_LOCATION.equals(step)) {
                a.requestPermissions(new String[]{
                        "android.permission.ACCESS_FINE_LOCATION",
                        "android.permission.ACCESS_COARSE_LOCATION"}, 9);
                return;
            }
            if (STEP_EXACT.equals(step)) {
                a.startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                        .setData(Uri.parse("package:" + a.getPackageName())));
                return;
            }
            if (STEP_BATTERY.equals(step)) {
                a.startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                        .setData(Uri.parse("package:" + a.getPackageName())));
                return;
            }
            if (STEP_OEM.equals(step)) {
                // بنسجّل إننا عرضناها قبل ما نفتح: الشاشة دي مش بترجّع نتيجة،
                // فلو ما سجّلناش كانت هتتطلب كل مرة.
                prefs(a).edit().putBoolean(KEY_OEM_DONE, true).apply();
                Intent oem = oemIntent(a);
                boolean opened = false;
                if (oem != null) {
                    try {
                        a.startActivity(oem.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                        opened = true;
                        AlarmLog.note(a, "الصلاحيات: فتحنا قايمة التطبيقات المحمية");
                    } catch (android.content.ActivityNotFoundException | SecurityException
                            | IllegalArgumentException t2) {
                        // شاشات الشركات دي كتير بترفض الفتح بحماية: بنكمّل للي بعدها.
                        AlarmLog.note(a, "الصلاحيات: شاشة الحماية رفضت الفتح ("
                                + t2.getClass().getSimpleName() + ")");
                    }
                }
                if (!opened) {
                    try {
                        a.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + a.getPackageName())));
                        AlarmLog.note(a, "الصلاحيات: مفيش شاشة حماية — فتحنا إعدادات التطبيق");
                    } catch (android.content.ActivityNotFoundException | SecurityException
                            | IllegalArgumentException ignored) {
                    }
                }
            }
        } catch (android.content.ActivityNotFoundException | SecurityException
                | IllegalArgumentException t) {
            AlarmLog.note(a, "الصلاحيات: فتح شاشة " + title(step) + " فشل ("
                    + t.getClass().getSimpleName() + ")");
        }
    }

    // ===== منع التكرار =====

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static int versionCode(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode;
        } catch (android.content.pm.PackageManager.NameNotFoundException | RuntimeException t) {
            return 0;
        }
    }

    /** سألنا الخطوة دي في النسخة الحالية؟ (مرة واحدة لكل نسخة). */
    static boolean askedForVersion(Context c, String step) {
        try {
            int vc = versionCode(c);
            return vc != 0 && prefs(c).getInt(KEY_ASKED_VC + step, 0) == vc;
        } catch (RuntimeException t) {
            return false;
        }
    }

    static void markAsked(Context c, String step) {
        try {
            int vc = versionCode(c);
            if (vc != 0) prefs(c).edit().putInt(KEY_ASKED_VC + step, vc).apply();
        } catch (RuntimeException ignored) {
        }
    }

    /** للتستات: تصفير الحالة في الذاكرة. */
    static void resetForTest() {
        refused.clear();
        askedNow.clear();
        current = null;
    }
}
