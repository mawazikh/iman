package com.store.iman;

import android.app.Application;

/** نقطة بداية التطبيق: بنشغّل مراقب الخيط الرئيسي من هنا قبل أي شاشة. */
public class ImanApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        Strict.install(this);
        // حراسة الأذان: خدمة أمامية صامتة بتمنع النظام يقفل التطبيق وهو نايم.
        AlarmGuardService.startIfEnabled(this);
    }
}
