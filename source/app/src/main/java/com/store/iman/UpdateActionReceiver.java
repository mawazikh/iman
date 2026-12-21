package com.store.iman;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** زرار «تحديث» في الإشعار: بيبدأ تنزيل الـ APK في الخلفية بـ DownloadManager. */
public class UpdateActionReceiver extends BroadcastReceiver {

    public static final String ACTION = "com.store.iman.UPDATE_DOWNLOAD";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !ACTION.equals(intent.getAction())) return;
        Updater.Info info = new Updater.Info();
        info.versionCode = intent.getIntExtra("code", 0);
        info.versionName = intent.getStringExtra("name") == null ? "" : intent.getStringExtra("name");
        info.url = intent.getStringExtra("url") == null ? "" : intent.getStringExtra("url");
        if (info.url.isEmpty()) return;
        Updater.download(context, info);
    }
}
