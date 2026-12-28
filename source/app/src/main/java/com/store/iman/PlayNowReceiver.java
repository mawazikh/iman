package com.store.iman;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * زرار «تشغيل الآن» اللي في إشعار الفوات.
 *
 * الحدث اللي فات متسجل MISSED في السجل، وده قرار نهائي للجدولة — لكن ده قرار المستخدم
 * إنه يسمع الصوت الكامل دلوقتي. عشان كده المسار ده مش بيسأل الليدجر: بيفكّ أي حجز قديم
 * وبيشغّل نفس مسار التنبيه العادي (AlertService → MediaPlayer على STREAM_ALARM).
 */
public class PlayNowReceiver extends BroadcastReceiver {

    public static final String ACTION_PLAY_NOW = "com.store.iman.PLAY_NOW";
    public static final String EXTRA_KIND = "kind";
    public static final String EXTRA_PRAYER = "prayer";
    public static final String EXTRA_TIME = "time";
    public static final String EXTRA_ADHAN = "adhan_id";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        final Context app = context.getApplicationContext();
        try {
            String kind = intent.getStringExtra(EXTRA_KIND);
            int prayer = intent.getIntExtra(EXTRA_PRAYER, PrayerTimes.FAJR);
            long at = intent.getLongExtra(EXTRA_TIME, 0L);
            String adhanId = intent.getStringExtra(EXTRA_ADHAN);
            if (kind == null) kind = Notifications.KIND_ADHAN;
            if (prayer < 0 || prayer >= PrayerTimes.NAMES.length) prayer = PrayerTimes.FAJR;
            if (at <= 0L) at = System.currentTimeMillis();
            AlarmLog.note(app, "تشغيل الآن (من إشعار الفوات): " + kind + " — "
                    + PrayerTimes.NAMES[prayer]);
            AlarmLog.event(app, AlarmLog.alertId(kind, prayer, at), AlarmLog.ST_RECEIVED,
                    "تشغيل يدوي من إشعار الفوات");
            // حجز المحاولة القديمة (٥ دقايق) بيتفكّ: ده تشغيل يدوي مقصود، مش تكرار.
            String claim = Alerts.claimKey(kind, prayer);
            if (claim != null) Alerts.unclaimAlert(app, claim);
            Alerts.deliverAlert(app, kind, prayer, at, adhanId);
        } catch (Throwable t) {
            AlarmLog.note(app, "تشغيل الآن فشل: " + t.getClass().getSimpleName());
        }
    }
}
