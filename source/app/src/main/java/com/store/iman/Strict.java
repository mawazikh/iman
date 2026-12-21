package com.store.iman;

import android.content.Context;
import android.os.StrictMode;

/**
 * مراقب الخيط الرئيسي: بيرصد أي قراءة أو كتابة على القرص أو أي اتصال شبكة
 * بيحصل وإحنا على الخيط الرئيسي — ده اللي بيخلي الدوسة تتأخر والواجهة تعلّق.
 * مفيش قتل ولا عقوبة: تسجيل في لوج النظام بس (StrictMode policy violation).
 */
public class Strict {

    private static boolean installed;

    private Strict() {
    }

    public static void install(Context context) {
        if (installed) return;
        installed = true;
        try {
            StrictMode.setThreadPolicy(new StrictMode.ThreadPolicy.Builder()
                    .detectDiskReads()
                    .detectDiskWrites()
                    .detectNetwork()
                    .detectCustomSlowCalls()
                    .penaltyLog()
                    .build());
        } catch (Throwable ignored) {
        }
    }

    /** هل المراقب متسطّب؟ (بيتسأل في الاختبارات وفي شاشة السجل) */
    public static boolean installed() {
        return installed;
    }
}
