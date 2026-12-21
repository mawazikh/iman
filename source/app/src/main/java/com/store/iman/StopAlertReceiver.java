package com.store.iman;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** زرار «إيقاف» في الإشعار: بيوقف الصوت ويمسح الإشعار من غير ما يفتح التطبيق. */
public class StopAlertReceiver extends BroadcastReceiver {

    public static final String ACTION_STOP_ALERT = "com.store.iman.STOP_ALERT";
    public static final String EXTRA_KIND = "stop_kind";

    @Override
    public void onReceive(Context context, Intent intent) {
        String kind = intent == null ? null : intent.getStringExtra(EXTRA_KIND);
        AlertService.stop(context);
        Notifications.cancel(context, kind);
    }
}
