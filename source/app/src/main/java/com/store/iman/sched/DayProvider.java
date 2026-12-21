package com.store.iman.sched;

import java.util.TimeZone;

/** مصدر مواقيت الأيام: النهاردة، بكرة، بعده. */
public interface DayProvider {

    /** مواقيت اليوم اللي بعد (dayOffset) يوم من النهاردة، في توقيت معين. */
    DayTimes day(int dayOffset, TimeZone tz);
}
