package com.store.iman;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

import java.util.Calendar;

/**
 * ودجت المواقيت: آخر صلاة قادمة + مواقيت اليوم.
 * التحديث بيتم كل ٣٠ دقيقة كحد أدنى من النظام، ووقت تغيير الوقت/المنطقة.
 * العدّاد التنازلي بالدقيقة مش مضمون في الودجت، وده مكتوب للمستخدم.
 */
public class TimesWidgetProvider extends AppWidgetProvider {

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) {
            manager.updateAppWidget(id, build(context));
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        if (Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || Intent.ACTION_DATE_CHANGED.equals(action)
                || Intent.ACTION_BOOT_COMPLETED.equals(action)) {
            refresh(context);
        }
    }

    public static void refresh(Context context) {
        try {
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            ComponentName name = new ComponentName(context, TimesWidgetProvider.class);
            int[] ids = manager.getAppWidgetIds(name);
            if (ids == null || ids.length == 0) return;
            for (int id : ids) {
                manager.updateAppWidget(id, build(context));
            }
        } catch (Throwable ignored) {
            // الودجت مش موجود على الشاشة
        }
    }

    static RemoteViews build(Context context) {
        Prefs prefs = new Prefs(context);
        HijriDate.init(context);
        Calendar day = Calendar.getInstance();
        PrayerTimes today = PrayerTimes.compute(day, prefs.getLat(), prefs.getLon(), PrayerTimes.method(prefs.getPrayerMethod()), prefs.isHanafiAsr());

        Calendar next = (Calendar) day.clone();
        next.add(Calendar.DAY_OF_YEAR, 1);
        PrayerTimes tomorrow = PrayerTimes.compute(next, prefs.getLat(), prefs.getLon(), PrayerTimes.method(prefs.getPrayerMethod()), prefs.isHanafiAsr());

        long now = System.currentTimeMillis();
        int index = -1;
        PrayerTimes source = today;
        for (int i = 0; i < 6; i++) {
            if (i == PrayerTimes.SUNRISE) continue;
            if (today.timeMillis[i] > now) {
                index = i;
                source = today;
                break;
            }
        }
        if (index < 0) {
            index = PrayerTimes.FAJR;
            source = tomorrow;
        }

        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_times);
        views.setTextViewText(R.id.widget_next,
                "الصلاة القادمة: " + PrayerTimes.NAMES[index] + " " + source.formatted(index));
        views.setTextViewText(R.id.widget_date,
                HijriDate.format(now) + " — " + prefs.getLocationLabel());

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 6; i++) {
            if (i > 0) sb.append(" ، ");
            sb.append(PrayerTimes.NAMES[i]).append(" ").append(today.formatted(i));
        }
        views.setTextViewText(R.id.widget_times, sb.toString());

        Intent open = new Intent(context, MainActivity.class);
        PendingIntent pending = PendingIntent.getActivity(context, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_root, pending);
        return views;
    }
}
