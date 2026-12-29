package com.store.iman;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** آخر المنبهات اللي اشتغلت فعلاً: بيتكتب من الـreceivers نفسهم، آخر ٥. */
public class AlarmLog {

    private static final String STORE = "islami_alarm_log";
    private static final String KEY = "entries";
    private static final int MAX = 30;

    public static void record(Context context, String kind, int prayer, long at) {
        record(context, kind, prayer, at, notificationsAllowed(context), VIA_PLAYER);
    }

    /** المنبه اشتغل من المشغل نفسه (الخدمة). */
    public static final String VIA_PLAYER = "player";
    /** المنبه اشتغل من صوت قناة الإشعار (الاحتياطي) لأن المشغل فشل. */
    public static final String VIA_FALLBACK = "fallback";

    /**
     * السطر بيتكتب لحظة ما التنبيه اشتغل فعلًا — من المشغل أو من الاحتياطي المسموع.
     * قبل كده ممنوع: السجل كان بيكتب «اتعمل» قبل التشغيل، فالإقامة اللي فشلت
     * كانت بتتسجل وهي ماشتغلتش. ولما التنبيه يشتغل من مسار تاني (الاحتياطي)
     * لازم يتكتب برضه، وإلا يبقى فيه صوت من غير سطر في السجل.
     */
    public static void recordPlayed(Context context, String kind, int prayer, long at, String via) {
        try {
            // الصوت بدأ فعلًا → دلوقتي بس السجل يقدر يعلّم الحدث FIRED.
            Alarms.confirmPlayed(context, kind, prayer, at);
            if (alreadyLogged(context, kind, prayer, at)) return;
            record(context, kind, prayer, at, notificationsAllowed(context),
                    via == null ? VIA_PLAYER : via);
        } catch (Throwable ignored) {
        }
    }

    /** نفس التنبيه اتكتب قبل كده؟ (الخدمة والاحتياطي ميتكرروش) */
    private static boolean alreadyLogged(Context context, String kind, int prayer, long at) {
        for (Entry e : entries(context)) {
            if (e.at == at && e.prayer == prayer && kind != null && kind.equals(e.kind)) return true;
        }
        return false;
    }

    /** هل الإشعارات مسموحة للتطبيق دلوقتي؟ (قبل أندرويد ١٣ دايمًا مسموحة). */
    public static boolean notificationsAllowed(Context context) {
        try {
            android.app.NotificationManager nm = (android.app.NotificationManager)
                    context.getSystemService(Context.NOTIFICATION_SERVICE);
            return nm == null || nm.areNotificationsEnabled();
        } catch (Throwable t) {
            return true;
        }
    }

    /** تنبيه واحد في السجل: وقته ونوعه وصلاته، وهل الإشعارات كانت مسموحة ساعتها. */
    public static final class Entry {
        public final long at;
        public final String kind;
        public final int prayer;
        /** 1 = الإشعارات مسموحة، 0 = مقفولة، -1 = مش معروف (سطر قديم). */
        public final int notif;
        /** player = من المشغل، fallback = من صوت قناة الإشعار. */
        public final String via;

        Entry(long at, String kind, int prayer, int notif, String via) {
            this.at = at;
            this.kind = kind;
            this.prayer = prayer;
            this.notif = notif;
            this.via = via == null ? VIA_PLAYER : via;
        }
    }

    /** التنبيهات المسجلة، الأحدث الأول. */
    public static List<Entry> entries(Context context) {
        List<Entry> out = new ArrayList<Entry>();
        try {
            SharedPreferences sp = context.getSharedPreferences(STORE, Context.MODE_PRIVATE);
            for (String s : sp.getString(KEY, "").split("\n")) {
                if (s == null || s.trim().isEmpty()) continue;
                String[] p = s.split("\\|");
                if (p.length < 3) continue;
                try {
                    long at = Long.parseLong(p[0]);
                    int notif = p.length > 3 ? ("1".equals(p[3]) ? 1 : 0) : -1;
                    String via = p.length > 4 && p[4].trim().length() > 0 ? p[4].trim() : VIA_PLAYER;
                    out.add(new Entry(at, p[1], Integer.parseInt(p[2]), notif, via));
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
        // الأحدث الأول دايمًا، مهما كان ترتيب التسجيل.
        java.util.Collections.sort(out, new java.util.Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) {
                return a.at == b.at ? 0 : (a.at > b.at ? -1 : 1);
            }
        });
        return out;
    }

    /**
     * حالة التنبيه من سلسلة أحداثه: 2 = الصوت اشتغل، 1 = المنبه وصل بس الصوت ماشتغلش،
     * 0 = اتظبط ومجاش.
     */
    public static int delivery(Context context, String kind, int prayer, long at) {
        int best = 0;
        boolean missedLine = false;
        try {
            String id = alertId(kind, prayer, at);
            SharedPreferences sp = context.getSharedPreferences(STORE, Context.MODE_PRIVATE);
            for (String s : sp.getString(KEY_EVENTS, "").split("\n")) {
                if (s == null || s.trim().isEmpty()) continue;
                String[] p = s.split("\\|");
                if (p.length < 3 || !id.equals(p[1])) continue;
                String stage = p[2];
                if (ST_PLAYING.equals(stage) || ST_PLAYER_PREPARED.equals(stage)
                        || ST_SERVICE_STARTED.equals(stage) || ST_SERVICE_CREATED.equals(stage)) {
                    best = Math.max(best, 2);
                } else if (ST_RECEIVED.equals(stage) || ST_REQUEST_SERVICE.equals(stage)
                        || ST_FIRED_ON_TIME.equals(stage) || ST_FIRED_LATE.equals(stage)) {
                    best = Math.max(best, 1);
                } else if (ST_MISSED.equals(stage)) {
                    missedLine = true;
                }
            }
        } catch (Throwable ignored) {
        }
        // سطر «فات» مالوش تشغيل، فبيتعرض «فات» مش «اتظبط ومجاش» — بس لو مفيش
        // أي أثر لتشغيل فعلًا (لو فيه، التشغيل هو الحقيقة).
        return best > 0 ? best : (missedLine ? 3 : 0);
    }

    public static void record(Context context, String kind, int prayer, long at, boolean notifAllowed) {
        record(context, kind, prayer, at, notifAllowed, VIA_PLAYER);
    }

    public static void record(Context context, String kind, int prayer, long at, boolean notifAllowed,
                              String via) {
        try {
            SharedPreferences sp = context.getSharedPreferences(STORE, Context.MODE_PRIVATE);
            String line = at + "|" + kind + "|" + prayer + "|" + (notifAllowed ? "1" : "0")
                    + "|" + (via == null ? VIA_PLAYER : via);
            String[] old = sp.getString(KEY, "").split("\n");
            StringBuilder sb = new StringBuilder(line);
            int added = 1;
            for (String s : old) {
                if (s == null || s.trim().isEmpty() || added >= MAX) continue;
                sb.append('\n').append(s);
                added++;
            }
            sp.edit().putString(KEY, sb.toString()).apply();
        } catch (Throwable ignored) {
        }
    }

    /** كل سطر: وقت — نوع. الأحدث الأول. */
    public static List<String> recent(Context context) {
        List<String> out = new ArrayList<String>();
        try {
            SharedPreferences sp = context.getSharedPreferences(STORE, Context.MODE_PRIVATE);
            SimpleDateFormat f = new SimpleDateFormat("dd/MM  HH:mm", Locale.US);
            for (String s : sp.getString(KEY, "").split("\n")) {
                if (s == null || s.trim().isEmpty()) continue;
                String[] parts = s.split("\\|");
                if (parts.length < 3) continue;
                long at = Long.parseLong(parts[0]);
                String kind = parts[1];
                int prayer = Integer.parseInt(parts[2]);
                String name;
                if (Notifications.KIND_PRAYER_ADHKAR.equals(kind)) {
                    name = "أذكار بعد " + prayerName(prayer);
                } else if (Notifications.KIND_ADHKAR.equals(kind)) {
                    name = prayer == PrayerTimes.ASR ? "أذكار المساء" : "أذكار الصباح";
                } else if (Notifications.KIND_IQAMA.equals(kind)) name = "إقامة " + prayerName(prayer);
                else if (Notifications.KIND_SUNRISE.equals(kind)) name = "الشروق";
                else if ("suhoor".equals(kind)) name = "السحور";
                else if ("fasting".equals(kind)) name = "تذكير الصيام";
                else name = "أذان " + prayerName(prayer);
                String via = parts.length > 4 && VIA_FALLBACK.equals(parts[4].trim())
                        ? "  (صوت الإشعار)" : "";
                out.add(f.format(new Date(at)) + "  —  " + name + via);
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    private static String prayerName(int i) {
        if (i < 0 || i >= PrayerTimes.NAMES.length) return "";
        return PrayerTimes.NAMES[i];
    }

    // ---------------- سجل الأحداث المرقّم (سلسلة التنبيه كاملة) ----------------

    /** مراحل السلسلة، بأسماء ثابتة عشان العرض والتحليل يبقوا واحد. */
    public static final String ST_SCHEDULED = "اتجدول";
    public static final String ST_CANCELED = "اتلغى";
    public static final String ST_RECEIVED = "التطبيق استقبل المنبه";
    /** التنبيه وصل واتقرر يضرب، بس الصوت لسه ماابدأش (الحالة STARTED في السجل). */
    public static final String ST_STARTED = "وصل وبدأ";
    /** التنبيه ضرب في وقته (تأخير ٥ ثواني أو أقل). */
    public static final String ST_FIRED_ON_TIME = "ضرب في وقته";
    /** التنبيه ضرب بس متأخر — التأخير مكتوب في التفصيل. */
    public static final String ST_FIRED_LATE = "ضرب متأخر";
    public static final String ST_REQUEST_SERVICE = "طلب تشغيل الخدمة";
    public static final String ST_SERVICE_CREATED = "الخدمة اتعملت";
    public static final String ST_SERVICE_STARTED = "الخدمة بدأت";
    public static final String ST_PLAYER_CREATED = "المشغل اتعمل";
    public static final String ST_PLAYER_PREPARED = "المشغل استعد";
    public static final String ST_PLAY_REQUESTED = "طلب تشغيل الصوت";
    public static final String ST_PLAYING = "الصوت بدأ";
    public static final String ST_ERROR = "خطأ";
    public static final String ST_DONE = "خلص";
    public static final String ST_STOPPED = "اتوقف";
    /** أحداث النظام اللي بتسكّت كل حاجة. */
    public static final String ST_SYSTEM = "حدث نظام";
    /** الحدث فات ومضربش (تأخير أكتر من السماحية). */
    public static final String ST_MISSED = "فات";

    private static final String KEY_EVENTS = "events";
    /**
     * الاحتفاظ مش بعدد أسطر: اليوم الحالي كامل (٢٤ ساعة متحركة). السقف الرقمي
     * احتياطي بس عشان الذاكرة. السقف القديم (٤٠٠ سطر) كان بيقصّ أحداث الصبح
     * قبل الضهر، فالشاشة كانت تقول «اتظبط ومجاش» على منبه ضرب فعلًا.
     */
    private static final long KEEP_MS = 24L * 60L * 60L * 1000L;
    private static final int MAX_EVENTS_HARD = 5000;

    /**
     * معرّف واحد لكل تنبيه: النوع + الصلاة + وقت التنبيه.
     * مش عشوائي بالقصد — كل مرحلة (الجدولة، الاستقبال، الخدمة) تقدر تحسبه من غير ما نمرّره.
     */
    public static String alertId(String kind, int prayer, long at) {
        char k = 'A';
        if (Notifications.KIND_IQAMA.equals(kind)) k = 'I';
        else if (Notifications.KIND_SUNRISE.equals(kind)) k = 'S';
        else if (Notifications.KIND_SUHOOR.equals(kind)) k = 'H';
        else if ("fasting".equals(kind)) k = 'F';
        String when = new SimpleDateFormat("MMdd-HHmm", Locale.US).format(new Date(at));
        return k + String.valueOf(Math.max(0, prayer)) + "-" + when;
    }

    /** حالة الشاشة ومستوى صوت المنبه في اللحظة دي. */
    private static String stateOf(Context c) {
        String screen = "?";
        String vol = "?";
        String tz = TimeZone.getDefault().getID();
        try {
            android.os.PowerManager pm = (android.os.PowerManager) c.getSystemService(Context.POWER_SERVICE);
            if (pm != null) screen = pm.isInteractive() ? "مفتوحة" : "مقفولة";
        } catch (Throwable ignored) {
        }
        try {
            android.media.AudioManager am = (android.media.AudioManager)
                    c.getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                vol = am.getStreamVolume(android.media.AudioManager.STREAM_ALARM) + "/"
                        + am.getStreamMaxVolume(android.media.AudioManager.STREAM_ALARM);
            }
        } catch (Throwable ignored) {
        }
        return "شاشة " + screen + " · صوت المنبه " + vol + " · " + tz;
    }

    /** وقت أول خانة في سطر (مللي) — للاحتفاظ بالوقت مش بالعدد. */
    private static long lineAt(String s) {
        try {
            int bar = s.indexOf('|');
            return Long.parseLong(bar > 0 ? s.substring(0, bar) : s);
        } catch (Throwable t) {
            return 0L;
        }
    }

    /** سطر حدث: الوقت | المعرّف | المرحلة | التفصيل | السياق. */
    public static void event(Context context, String alertId, String stage, String detail) {
        try {
            SharedPreferences sp = context.getSharedPreferences(STORE, Context.MODE_PRIVATE);
            String id = alertId == null ? "-" : alertId;
            String line = System.currentTimeMillis() + "|" + id + "|" + stage + "|"
                    + (detail == null ? "" : detail.replace('|', '/').replace('\n', ' ')) + "|"
                    + stateOf(context);
            StringBuilder sb = new StringBuilder(line);
            int added = 1;
            long cutoff = System.currentTimeMillis() - KEEP_MS;
            for (String s : sp.getString(KEY_EVENTS, "").split("\n")) {
                if (s == null || s.trim().isEmpty() || added >= MAX_EVENTS_HARD) continue;
                if (lineAt(s) < cutoff) continue;   // أقدم من ٢٤ ساعة
                sb.append('\n').append(s);
                added++;
            }
            sp.edit().putString(KEY_EVENTS, sb.toString()).apply();
            appendToFile(context, "[" + id + "] " + stage + (detail == null || detail.isEmpty() ? "" : " — " + detail));
        } catch (Throwable ignored) {
        }
    }

    /** سطر واحد مقروء من حدث. */
    private static String eventLine(String raw) {
        String[] p = raw.split("\\|");
        if (p.length < 4) return null;
        long at;
        try {
            at = Long.parseLong(p[0]);
        } catch (Throwable t) {
            return null;
        }
        SimpleDateFormat f = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US);
        StringBuilder sb = new StringBuilder();
        sb.append(f.format(new Date(at))).append("  ").append(p[2]);
        if (p.length > 3 && !p[3].trim().isEmpty()) sb.append(" — ").append(p[3]);
        if (p.length > 4 && !p[4].trim().isEmpty()) sb.append("   (").append(p[4]).append(")");
        return sb.toString();
    }

    /** آخر سطر إعادة بناء (من أحداث النظام) — عشان الشاشة تقول آخر مرة اتسلّحت امتى وبكام. */
    public static String lastRebuild(Context context) {
        try {
            SharedPreferences sp = context.getSharedPreferences(STORE, Context.MODE_PRIVATE);
            SimpleDateFormat f = new SimpleDateFormat("dd/MM HH:mm", Locale.US);
            for (String s : sp.getString(KEY_EVENTS, "").split("\n")) {
                if (s == null || s.trim().isEmpty()) continue;
                String[] p = s.split("\\|");
                if (p.length < 4 || !ST_SYSTEM.equals(p[2])) continue;
                if (p[3] == null || p[3].indexOf("اتجدول") < 0) continue;
                long at;
                try {
                    at = Long.parseLong(p[0]);
                } catch (Throwable t) {
                    continue;
                }
                return "آخر إعادة بناء " + f.format(new Date(at)) + " — " + p[3];
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /**
     * الخطة المسلّحة فعلًا دلوقتي: كل منبه لسه جاي وحالته «اتجدول»، بوقته بالظبط،
     * مجمّع باليوم. دي الحاجة اللي كانت ناقصة على الشاشة: السجل كان بيعرض اللي ضرب بس،
     * فسقوط منبه كان بيدوب من غير أثر.
     * كل صف: [0] = "day" لعنوان اليوم أو "row" لسطر منبه، [1] = النص.
     */
    public static List<String[]> planRows(Context context) {
        List<String[]> out = new ArrayList<String[]>();
        try {
            long now = System.currentTimeMillis();
            java.util.TreeMap<Integer, List<com.store.iman.sched.AlarmEntry>> byDay =
                    new java.util.TreeMap<Integer, List<com.store.iman.sched.AlarmEntry>>();
            for (com.store.iman.sched.AlarmEntry e : new com.store.iman.PrefsAlarmLedger(context).entries()) {
                if (e.state() != com.store.iman.sched.AlarmState.SCHEDULED
                        && e.state() != com.store.iman.sched.AlarmState.SCHEDULE_FAILED
                        && e.state() != com.store.iman.sched.AlarmState.STARTED) continue;
                if (e.scheduledAt() < now) continue;
                List<com.store.iman.sched.AlarmEntry> list = byDay.get(e.key().day());
                if (list == null) {
                    list = new ArrayList<com.store.iman.sched.AlarmEntry>();
                    byDay.put(e.key().day(), list);
                }
                list.add(e);
            }
            SimpleDateFormat hm = new SimpleDateFormat("h:mm a", new Locale("ar", "EG"));
            SimpleDateFormat dayF = new SimpleDateFormat("EEEE d MMM", new Locale("ar", "EG"));
            for (Integer day : byDay.keySet()) {
                List<com.store.iman.sched.AlarmEntry> list = byDay.get(day);
                java.util.Collections.sort(list, new java.util.Comparator<com.store.iman.sched.AlarmEntry>() {
                    @Override
                    public int compare(com.store.iman.sched.AlarmEntry a, com.store.iman.sched.AlarmEntry b) {
                        return a.scheduledAt() == b.scheduledAt() ? 0
                                : (a.scheduledAt() < b.scheduledAt() ? -1 : 1);
                    }
                });
                String head = dayF.format(new Date(list.get(0).scheduledAt()))
                        + " — " + list.size() + " منبه";
                out.add(new String[]{"day", head});
                for (com.store.iman.sched.AlarmEntry e : list) {
                    out.add(new String[]{"row", hm.format(new Date(e.scheduledAt())) + "  —  "
                            + com.store.iman.AndroidAlarmGateway.label(e.key(), e.scheduledAt())
                            + (e.state() == com.store.iman.sched.AlarmState.SCHEDULE_FAILED
                            ? "   (النظام رفض تسجيله)"
                            : (e.state() == com.store.iman.sched.AlarmState.STARTED
                            ? "   (وصل وبدأ — مفيش تأكيد إن الصوت اشتغل)" : ""))});
                }
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    /** الأحداث مجمّعة بالمعرّف، الأحدث الأول، وكل تنبيه بخطواته بالترتيب الزمني. */
    public static String eventsDump(Context context) {
        StringBuilder sb = new StringBuilder();
        try {
            SharedPreferences sp = context.getSharedPreferences(STORE, Context.MODE_PRIVATE);
            List<String> raw = new ArrayList<String>();
            for (String s : sp.getString(KEY_EVENTS, "").split("\n")) {
                if (s != null && !s.trim().isEmpty()) raw.add(s);
            }
            if (raw.isEmpty()) return "(مفيش أحداث مسجلة)\n";
            List<String> order = new ArrayList<String>();
            java.util.Map<String, List<String>> byId = new java.util.LinkedHashMap<String, List<String>>();
            for (String s : raw) {
                String[] p = s.split("\\|");
                if (p.length < 3) continue;
                String id = p[1];
                if (!byId.containsKey(id)) {
                    byId.put(id, new ArrayList<String>());
                    order.add(id);
                }
                byId.get(id).add(s);
            }
            SimpleDateFormat day = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US);
            for (String id : order) {
                List<String> rows = byId.get(id);
                long first = 0;
                try {
                    first = Long.parseLong(rows.get(0).split("\\|")[0]);
                } catch (Throwable ignored) {
                }
                sb.append("== ").append(id).append("  ").append(day.format(new Date(first))).append(" ==\n");
                // الأقدم الأول جوه كل تنبيه، عشان الترتيب يبان
                for (int i = rows.size() - 1; i >= 0; i--) {
                    String line = eventLine(rows.get(i));
                    if (line != null) sb.append("  ").append(line).append('\n');
                }
                sb.append('\n');
            }
        } catch (Throwable t) {
            sb.append("(خطأ في تجميع الأحداث: ").append(t.getClass().getSimpleName()).append(")\n");
        }
        return sb.toString();
    }

    /** عدد الأحداث المسجلة. */
    public static int eventCount(Context context) {
        try {
            SharedPreferences sp = context.getSharedPreferences(STORE, Context.MODE_PRIVATE);
            int n = 0;
            for (String s : sp.getString(KEY_EVENTS, "").split("\n")) {
                if (s != null && !s.trim().isEmpty()) n++;
            }
            return n;
        } catch (Throwable t) {
            return 0;
        }
    }

    /** يمسح كل الأحداث (للتستات وللمستخدم). */
    public static void clearEvents(Context context) {
        try {
            context.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit()
                    .remove(KEY_EVENTS).commit();
        } catch (Throwable ignored) {
        }
    }

    private static final String KEY_NOTES = "notes";
    private static final int MAX_NOTES_HARD = 2000;
    private static final String FILE_NAME = "alarm_log.txt";

    /**
     * ملاحظة تشخيصية (مش إشعار): فشل جدولة، سقوط على منبه غير دقيق، إعادة جدولة دورية.
     * آخر ٥، ومن غير تكرار لنفس النص ورا بعضه. مش معروضة للمستخدم.
     */
    public static void note(Context context, String text) {
        try {
            if (text == null || text.trim().isEmpty()) return;
            SharedPreferences sp = context.getSharedPreferences(STORE, Context.MODE_PRIVATE);
            String line = System.currentTimeMillis() + "|" + text;
            StringBuilder sb = new StringBuilder(line);
            int added = 1;
            long cutoff = System.currentTimeMillis() - KEEP_MS;
            for (String s : sp.getString(KEY_NOTES, "").split("\n")) {
                if (s == null || s.trim().isEmpty() || added >= MAX_NOTES_HARD) continue;
                if (lineAt(s) < cutoff) continue;
                sb.append('\n').append(s);
                added++;
            }
            sp.edit().putString(KEY_NOTES, sb.toString()).apply();
            appendToFile(context, text);
        } catch (Throwable ignored) {
        }
    }

    /** الملاحظات التشخيصية (آخر ٣٠) بالوقت — للعرض في شاشة السجل. */
    public static java.util.List<String[]> notesWithTime(Context context) {
        java.util.ArrayList<String[]> out = new java.util.ArrayList<String[]>();
        try {
            SharedPreferences sp = context.getSharedPreferences(STORE, Context.MODE_PRIVATE);
            SimpleDateFormat f = new SimpleDateFormat("dd/MM HH:mm", Locale.US);
            for (String line : sp.getString(KEY_NOTES, "").split("\n")) {
                if (line == null || line.trim().isEmpty()) continue;
                int bar = line.indexOf('|');
                String when = "";
                String text = line;
                if (bar > 0) {
                    try {
                        when = f.format(new Date(Long.parseLong(line.substring(0, bar))));
                    } catch (Throwable ignored) {
                    }
                    text = line.substring(bar + 1);
                }
                out.add(new String[]{when, text});
                if (out.size() >= 30) break;
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    /** نسخة على الملف كمان، عشان لو المشاركة فشلت يبقى فيه ملف يتسحب. */
    private static void appendToFile(Context context, String text) {
        java.io.FileOutputStream out = null;
        try {
            java.io.File dir = context.getExternalFilesDir(null);
            if (dir == null) return;
            if (!dir.exists()) dir.mkdirs();
            java.io.File f = new java.io.File(dir, FILE_NAME);
            SimpleDateFormat f2 = new SimpleDateFormat("dd/MM HH:mm:ss", Locale.US);
            out = new java.io.FileOutputStream(f, true);
            out.write((f2.format(new Date()) + "  " + text + "\n").getBytes("UTF-8"));
        } catch (Throwable ignored) {
        } finally {
            try {
                if (out != null) out.close();
            } catch (Throwable ignored) {
            }
        }
    }

    /** مسار ملف السجل، أو null. */
    public static String filePath(Context context) {
        try {
            java.io.File dir = context.getExternalFilesDir(null);
            return dir == null ? null : new java.io.File(dir, FILE_NAME).getAbsolutePath();
        } catch (Throwable t) {
            return null;
        }
    }

    /** كل السجل كنص واحد: معلومات الجهاز + الملاحظات (الأحدث فوق) + آخر المنبهات اللي اتنادت. */
    public static String dump(Context context) {
        StringBuilder sb = new StringBuilder();
        try {
            sb.append("سجل المنبه — إيمان\n");
            sb.append("الجهاز: ").append(android.os.Build.MANUFACTURER).append(' ')
                    .append(android.os.Build.MODEL).append(" — أندرويد ")
                    .append(android.os.Build.VERSION.RELEASE).append(" (API ")
                    .append(android.os.Build.VERSION.SDK_INT).append(")\n");
            try {
                android.app.AlarmManager am = (android.app.AlarmManager)
                        context.getSystemService(Context.ALARM_SERVICE);
                boolean exact = android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S
                        || (am != null && am.canScheduleExactAlarms());
                sb.append("canScheduleExactAlarms: ").append(exact).append('\n');
            } catch (Throwable ignored) {
            }
            try {
                android.os.PowerManager pm = (android.os.PowerManager)
                        context.getSystemService(Context.POWER_SERVICE);
                sb.append("مستثنى من البطارية: ")
                        .append(pm != null && pm.isIgnoringBatteryOptimizations(context.getPackageName()))
                        .append('\n');
            } catch (Throwable ignored) {
            }
            sb.append("الملف: ").append(String.valueOf(filePath(context))).append("\n\n");

            sb.append("== ملاحظات (الأحدث فوق) ==\n");
            List<String> ns = notes(context);
            if (ns.isEmpty()) sb.append("(فاضي)\n");
            for (String n : ns) sb.append(n).append('\n');

            sb.append("\n== سلسلة كل تنبيه (بالترتيب) ==\n");
            sb.append(eventsDump(context));

            sb.append("\n== آخر منبهات اتنادت ==\n");
            List<String> rec = recent(context);
            if (rec.isEmpty()) sb.append("(مفيش ولا منبه اتنادى)\n");
            for (String r : rec) sb.append(r).append('\n');
        } catch (Throwable t) {
            sb.append("\n(خطأ في تجميع السجل: ").append(t.getClass().getSimpleName()).append(")\n");
        }
        return sb.toString();
    }

    /** ملاحظات التشخيص، الأحدث الأول، بنفس صيغة العرض بتاعة السجل. */
    public static List<String> notes(Context context) {
        List<String> out = new ArrayList<String>();
        try {
            SharedPreferences sp = context.getSharedPreferences(STORE, Context.MODE_PRIVATE);
            SimpleDateFormat f = new SimpleDateFormat("dd/MM HH:mm", Locale.US);
            for (String s : sp.getString(KEY_NOTES, "").split("\n")) {
                if (s == null || s.trim().isEmpty()) continue;
                int bar = s.indexOf('|');
                if (bar <= 0) continue;
                long at = Long.parseLong(s.substring(0, bar));
                out.add(f.format(new Date(at)) + "  —  " + s.substring(bar + 1));
            }
        } catch (Throwable ignored) {
        }
        return out;
    }
}
