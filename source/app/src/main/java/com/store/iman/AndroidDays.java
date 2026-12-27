package com.store.iman;

import com.store.iman.sched.DayProvider;
import com.store.iman.sched.DayTimes;

import java.util.Calendar;
import java.util.TimeZone;

/** مواقيت الأيام من حساب التطبيق نفسه (نفس الطريقة والموقع المخزّن). */
public final class AndroidDays implements DayProvider {

    private final Prefs prefs;

    public AndroidDays(Prefs prefs) {
        this.prefs = prefs;
    }

    @Override
    public DayTimes day(int dayOffset, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz == null ? TimeZone.getDefault() : tz);
        c.add(Calendar.DAY_OF_YEAR, dayOffset);
        final PrayerTimes pt = PrayerTimes.compute(c, prefs.getLat(), prefs.getLon(),
                PrayerTimes.method(prefs.getPrayerMethod()), prefs.isHanafiAsr());
        return new DayTimes() {
            @Override
            public boolean valid() {
                return pt != null && pt.hasAnyValid();
            }

            @Override
            public long at(int prayer) {
                if (pt == null || prayer < 0 || prayer >= pt.timeMillis.length) return 0L;
                return pt.timeMillis[prayer];
            }
        };
    }
}
