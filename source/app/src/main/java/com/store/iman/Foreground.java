package com.store.iman;

/** بيتتبّع إذا كان فيه شاشة من التطبيق ظاهرة دلوقتي — عشان نعرف نفتح شاشة التثبيت ولا لأ. */
public class Foreground {

    private static int started;

    public static void activityStarted() {
        started++;
    }

    public static void activityStopped() {
        started = Math.max(0, started - 1);
    }

    public static boolean isVisible() {
        return started > 0;
    }

    /** للتستات بس. */
    static void reset() {
        started = 0;
    }
}
