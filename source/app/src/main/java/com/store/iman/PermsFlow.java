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
    public static final String STEP_EXACT = "exact";
    public static final String STEP_BATTERY = "battery";

    /** الترتيب المعتمد. */
    public static final String[] ORDER = {STEP_NOTIF, STEP_EXACT, STEP_BATTERY};

    static final String PREFS = "islami_perms_flow";
    private static final String KEY_ASKED_VC = "asked_vc_";

    /** الخطوة اللي شغالة دلوقتي (بين الشاشة التوضيحية والرجوع من شاشة النظام). */
    static String current;

    /** اترفضت في الجلسة دي؟ مش بنسأل تاني فيها. */
    private static final java.util.Set<String> refused = new java.util.HashSet<String>();
    /** سألناها في الجلسة دي؟ (منع التكرار لو الشاشة اتنادت أكتر من مرة). */
    private static final java.util.Set<String> askedNow = new java.util.HashSet<String>();

    // ===== حالة كل صلاحية =====

    static boolean hasNotif(Context c) {
        try {
            if (Build.VERSION.SDK_INT < 33) return true;
            return c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                    == android.content.pm.PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return true;
        }
    }

    static boolean hasExact(Context c) {
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true;
            android.app.AlarmManager am =
                    (android.app.AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            return am == null || am.canScheduleExactAlarms();
        } catch (Throwable t) {
            return true;
        }
    }

    static boolean hasBattery(Context c) {
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true;
            android.os.PowerManager pm =
                    (android.os.PowerManager) c.getSystemService(Context.POWER_SERVICE);
            return pm == null || pm.isIgnoringBatteryOptimizations(c.getPackageName());
        } catch (Throwable t) {
            return true;
        }
    }

    static boolean has(Context c, String step) {
        if (STEP_NOTIF.equals(step)) return hasNotif(c);
        if (STEP_EXACT.equals(step)) return hasExact(c);
        if (STEP_BATTERY.equals(step)) return hasBattery(c);
        return true;
    }

    // ===== الشاشة التوضيحية =====

    /** عنوان الشاشة التوضيحية. */
    static String title(String step) {
        if (STEP_NOTIF.equals(step)) return "الإشعارات";
        if (STEP_EXACT.equals(step)) return "المنبهات الدقيقة";
        if (STEP_BATTERY.equals(step)) return "البطارية";
        return "";
    }

    /** سطرين بالكتير: ليه محتاجين الصلاحية. */
    static String reason(String step) {
        if (STEP_NOTIF.equals(step)) {
            return "الأذان وأذكار الصباح والمساء وآية اليوم تصلك كإشعار. بدون هذا الإذن لن تصلك.";
        }
        if (STEP_EXACT.equals(step)) {
            return "الأذان يجب أن يضرب في وقته بالثانية. بدون هذا الإذن قد يؤجله النظام.";
        }
        if (STEP_BATTERY.equals(step)) {
            return "لكي يبقى الأذان يعمل والتطبيق مغلق في الخلفية.";
        }
        return "";
    }

    /** الثلاثة مفعّلة كلها؟ */
    static boolean allGranted(Context c) {
        return hasNotif(c) && hasExact(c) && hasBattery(c);
    }

    static String confirmLabel(String step) {
        if (STEP_NOTIF.equals(step)) return "السماح بالإشعارات";
        if (STEP_EXACT.equals(step)) return "فتح الإعدادات";
        if (STEP_BATTERY.equals(step)) return "فتح الإعدادات";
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
        } catch (Throwable t) {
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
        if (miss.length() == 0) {
            AlarmLog.note(a, "الصلاحيات: التلاتة اتفعّلوا (إشعارات + منبهات دقيقة + بطارية)");
        } else {
            AlarmLog.note(a, "الصلاحيات: ناقص — " + miss.toString().trim()
                    + " — التطبيق شغال والجدولة مكمّلة");
        }
        try {
            PrayerScheduler.rescheduleAll(a, com.store.iman.sched.AlarmSync.Reason.PERMISSION_CHANGED);
        } catch (Throwable ignored) {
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
            if (STEP_EXACT.equals(step)) {
                a.startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                        .setData(Uri.parse("package:" + a.getPackageName())));
                return;
            }
            if (STEP_BATTERY.equals(step)) {
                a.startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                        .setData(Uri.parse("package:" + a.getPackageName())));
            }
        } catch (Throwable t) {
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
        } catch (Throwable t) {
            return 0;
        }
    }

    /** سألنا الخطوة دي في النسخة الحالية؟ (مرة واحدة لكل نسخة). */
    static boolean askedForVersion(Context c, String step) {
        try {
            int vc = versionCode(c);
            return vc != 0 && prefs(c).getInt(KEY_ASKED_VC + step, 0) == vc;
        } catch (Throwable t) {
            return false;
        }
    }

    static void markAsked(Context c, String step) {
        try {
            int vc = versionCode(c);
            if (vc != 0) prefs(c).edit().putInt(KEY_ASKED_VC + step, vc).apply();
        } catch (Throwable ignored) {
        }
    }

    /** للتستات: تصفير الحالة في الذاكرة. */
    static void resetForTest() {
        refused.clear();
        askedNow.clear();
        current = null;
    }
}
