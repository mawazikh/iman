package com.store.iman;

import android.app.DownloadManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * تحديث التطبيق من إندبوينت version.json (لما التطبيق بيتوزّع كـ APK بره جوجل بلاي).
 * التحميل تلقائي في الخلفية، لكن التنصيب لازم المستخدم يأكّده في شاشة أندرويد — مفيش تنصيب صامت.
 */
public class Updater {

    public static final String CHANNEL_UPDATES = "updates";
    public static final int ID_UPDATE = 2001;

    private static final String SP = "iman_update";
    private static final String K_URL = "url";
    private static final String K_LAST = "last_check";
    /** تأجيل عرض ديالوج التحديث (زرار «لاحقًا»). */
    private static final String K_SNOOZE = "update_snooze_until";
    /** آخر بيانات تحديث، عشان السيرفس يكمّل لو الـprocess اتقتل. */
    private static final String K_INFO = "update_info_json";
    private static final long SNOOZE_MS = 6L * 3600L * 1000L;
    private static final String K_NOTIFIED = "notified_code";
    /** النسخة اللي اتطلقت لها نية تنصيب ووقتها، عشان نعرف لو التنصيب ماوصلش. */
    private static final String K_ATTEMPT_CODE = "attempt_code";
    private static final String K_ATTEMPT_AT = "attempt_at";
    /** نسخة اتثبت إن الباتش بتاعها مش نافع على الجهاز ده. */
    private static final String K_PATCH_BAD = "patch_bad_code";
    /** لو التنصيب ماخلّصش خلال المهلة دي، الباتش بيتحسب مش نافع والرجوع للكاملة. */
    private static final long INSTALL_TIMEOUT_MS = 10L * 60L * 1000L;

    /** رابط version.json. فاضي = مفيش تحديث متظبط، والفحص بيتخطّى بهدوء. */
    public static String url(Context c) {
        String u = sp(c).getString(K_URL, "");
        return u == null || u.isEmpty() ? BuildConfig.UPDATES_URL : u;
    }

    /** العناوين اللي بنجرّبها بالترتيب: المظبوط، وبعده القديم (المستودع هيتغيّر اسمه). */
    private static String[] urls(Context c) {
        String primary = url(c);
        String old = BuildConfig.UPDATES_URL_OLD;
        if (old == null || old.isEmpty() || old.equals(primary)) return new String[]{primary};
        return new String[]{primary, old};
    }

    public static void setUrl(Context c, String u) {
        sp(c).edit().putString(K_URL, u == null ? "" : u.trim()).apply();
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(SP, Context.MODE_PRIVATE);
    }

    public static int versionCode(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode;
        } catch (Exception e) {
            return 0;
        }
    }

    public static String versionName(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "";
        }
    }

    /** بيانات نسخة جديدة جاهزة. */
    public static class Info {
        public org.json.JSONArray parts;
        public int versionCode;
        public String versionName = "";
        public String url = "";
        public String changelog = "";
        public String sha256 = "";
        /** بيانات الباتش الفرقي (اختياري): from_versionCode, url, sha256, size. */
        public org.json.JSONObject patch;
        /**
         * باتشات متعددة: واحد لكل نسخة مثبتة محتملة. كل عنصر from_versionCode + url + sha256 + size.
         * لو موجودة، هي اللي بتتقرا؛ patch المفرد باقي للتوافق مع version.json القديم.
         */
        public org.json.JSONArray patches;

        /** الباتش اللي ينفع للنسخة المثبتة دلوقتي، أو null. */
        public org.json.JSONObject patchFor(Context c) {
            int cur = versionCode(c);
            if (patches != null) {
                for (int i = 0; i < patches.length(); i++) {
                    org.json.JSONObject p = patches.optJSONObject(i);
                    if (p == null) continue;
                    if (p.optInt("from_versionCode", -1) != cur) continue;
                    String u = p.optString("url", "");
                    if (u != null && !u.isEmpty()) return p;
                }
                return null;
            }
            if (patch == null) return null;
            if (patch.optInt("from_versionCode", -1) != cur) return null;
            String u = patch.optString("url", "");
            return (u != null && !u.isEmpty()) ? patch : null;
        }

        /** هل فيه باتش ينفع للنسخة المثبتة دلوقتي؟ */
        public boolean hasPatch(Context c) {
            return patchFor(c) != null;
        }
    }

    public interface Callback {
        /** info == null معناه مفيش تحديث؛ error != null معناه الفحص فشل. */
        void done(Info info, String error);
    }

    /** فحص في الخلفية، والنتيجة على الـ thread اللي اتنادى منه عبر runOnUiThread لو متاح. */
    public static void check(final Context ctx, final boolean manual, final Callback cb) {
        final String u = url(ctx);
        if (u.isEmpty()) {
            if (cb != null) cb.done(null, "مفيش رابط تحديث متظبط");
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                Info info = null;
                String err = null;
                String body = null;
                for (String candidate : urls(ctx)) {
                    try {
                        body = get(candidate);
                        break;
                    } catch (Throwable t) {
                        body = null;
                    }
                }
                try {
                    if (body == null) throw new java.io.IOException("no endpoint");
                    
                    JSONObject o = new JSONObject(body);
                    Info i = new Info();
                    i.versionCode = o.optInt("versionCode", 0);
                    i.versionName = o.optString("versionName", "");
                    i.url = o.optString("url", "");
                    i.changelog = o.optString("changelog", "");
                    i.sha256 = o.optString("sha256", "");
                    i.parts = o.optJSONArray("parts");
                    i.patch = o.optJSONObject("patch");
                    i.patches = o.optJSONArray("patches");
                    Radio.absorb(o, ctx);
                    boolean hasParts = i.parts != null && i.parts.length() > 0;
                    if (i.versionCode > versionCode(ctx) && (hasParts || !i.url.isEmpty())) info = i;
                } catch (Throwable t) {
                    err = "تعذّر الوصول لملف التحديث";
                }
                sp(ctx).edit().putLong(K_LAST, System.currentTimeMillis()).apply();
                if (info != null) notifyUpdate(ctx, info);
                if (cb != null) cb.done(info, err);
            }
        }, "update-check").start();
    }

    /**
     * رسالة تحديث جوه التطبيق: العنوان + شريط التقدّم + زرارين بس.
     *
     * الشريط بيقرا من {@link UpdateState} — يعني لو التنزيل شغال في السيرفس من قبل،
     * الديالوج بيفتح على نفس النسبة ويكمّل حي، مش بيبدأ من الصفر.
     * «تحديث الآن» بيقفل الديالوج فورًا ويسلّم الشغل للسيرفس، فالقفل أو الخروج
     * من التطبيق مش بيوقف التنزيل.
     */
    public static void showUpdateDialog(final android.app.Activity a, final Info info) {
        String title = "فيه نسخة جديدة " + (info.versionName.isEmpty() ? "" : info.versionName);

        final float dp = a.getResources().getDisplayMetrics().density;
        final android.widget.LinearLayout box = new android.widget.LinearLayout(a);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setPadding((int) (20 * dp), (int) (12 * dp), (int) (20 * dp), 0);
        final android.widget.ProgressBar bar = new android.widget.ProgressBar(a, null,
                android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(0);
        android.widget.LinearLayout.LayoutParams blp = new android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, (int) (6 * dp));
        box.addView(bar, blp);

        final android.app.AlertDialog dlg = new android.app.AlertDialog.Builder(a)
                .setTitle(title)
                .setView(box)
                .setPositiveButton("تحديث الآن", null)
                .setNegativeButton("لاحقًا", null)
                .create();

        final UpdateState.Listener listener = new UpdateState.Listener() {
            @Override
            public void onUpdate(final int stage, final int percent, String message) {
                a.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        bar.setProgress(percent);
                        boolean busy = stage == UpdateState.DOWNLOADING
                                || stage == UpdateState.APPLYING;
                        android.widget.Button ok =
                                dlg.getButton(android.app.AlertDialog.BUTTON_POSITIVE);
                        if (ok != null) ok.setEnabled(!busy);
                    }
                });
            }
        };

        dlg.setOnShowListener(new android.content.DialogInterface.OnShowListener() {
            @Override
            public void onShow(android.content.DialogInterface d) {
                UpdateState.addListener(listener);
                // تنزيل شغال من قبل: نعرض نفس النسبة بدل ما نبدأ من الصفر.
                if (UpdateState.running()) {
                    bar.setProgress(UpdateState.percent());
                    dlg.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                }
                dlg.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(
                        new android.view.View.OnClickListener() {
                            @Override
                            public void onClick(android.view.View v) {
                                dlg.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                                UpdateService.start(a, infoToJson(info));
                                dlg.dismiss();
                            }
                        });
                dlg.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).setOnClickListener(
                        new android.view.View.OnClickListener() {
                            @Override
                            public void onClick(android.view.View v) {
                                // «لاحقًا» = تأجيل ٦ ساعات: الديالوج ميتعرضش تاني قبل الميعاد.
                                sp(a).edit().putLong(K_SNOOZE,
                                        System.currentTimeMillis() + SNOOZE_MS).apply();
                                dlg.dismiss();
                            }
                        });
            }
        });
        dlg.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(android.content.DialogInterface d) {
                UpdateState.removeListener(listener);
            }
        });
        dlg.show();
    }

    /** بيانات النسخة كنص JSON — السيرفس بيستقبلها ويحفظها عشان يكمّل بعد موت الـprocess. */
    public static String infoToJson(Info info) {
        if (info == null) return "";
        org.json.JSONObject o = new org.json.JSONObject();
        try {
            o.put("versionCode", info.versionCode);
            o.put("versionName", info.versionName == null ? "" : info.versionName);
            o.put("url", info.url == null ? "" : info.url);
            o.put("changelog", info.changelog == null ? "" : info.changelog);
            o.put("sha256", info.sha256 == null ? "" : info.sha256);
            if (info.parts != null) o.put("parts", info.parts);
            if (info.patch != null) o.put("patch", info.patch);
            if (info.patches != null) o.put("patches", info.patches);
        } catch (Throwable ignored) {
        }
        return o.toString();
    }

    public static Info infoFromJson(String json) {
        if (json == null || json.isEmpty()) return null;
        try {
            org.json.JSONObject o = new org.json.JSONObject(json);
            Info info = new Info();
            info.versionCode = o.optInt("versionCode", 0);
            info.versionName = o.optString("versionName", "");
            info.url = o.optString("url", "");
            info.changelog = o.optString("changelog", "");
            info.sha256 = o.optString("sha256", "");
            info.parts = o.optJSONArray("parts");
            info.patch = o.optJSONObject("patch");
            info.patches = o.optJSONArray("patches");
            return info.versionCode > 0 ? info : null;
        } catch (Throwable t) {
            return null;
        }
    }

    static void saveInfoJson(Context c, String json) {
        sp(c).edit().putString(K_INFO, json == null ? "" : json).apply();
    }

    static String savedInfoJson(Context c) {
        return sp(c).getString(K_INFO, "");
    }

    /** فحص عند فتح التطبيق مع رسالة، مرة كل ٦ ساعات بالكتير. */
    public static void checkOnOpenWithDialog(final android.app.Activity a) {
        if (url(a).isEmpty()) return;
        // المستخدم داس «لاحقًا»: مفيش ديالوج قبل ما الـ٦ ساعات تخلص.
        if (System.currentTimeMillis() < sp(a).getLong(K_SNOOZE, 0L)) return;
        // من غير أي مؤقت: كل فتحة للتطبيق بتفحص من جديد
        check(a, false, new Callback() {
            @Override
            public void done(final Info info, String error) {
                if (info == null) return;   // مفيش نت أو مفيش تحديث: نسكت
                a.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!a.isFinishing()) showUpdateDialog(a, info);
                    }
                });
            }
        });
    }

    /** فحص عند فتح التطبيق، مرة كل ٦ ساعات بالكتير. */
    public static void maybeCheckOnOpen(Context ctx) {
        if (url(ctx).isEmpty()) return;
        long last = sp(ctx).getLong(K_LAST, 0L);
        if (System.currentTimeMillis() - last < 6L * 3600L * 1000L) return;
        check(ctx, false, null);
    }

    /** رسالة قصيرة للمستخدم بعد ما شيلنا سطر النص من الديالوج. */
    static void toast(final android.app.Activity a, final String msg) {
        a.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                android.widget.Toast.makeText(a, msg, android.widget.Toast.LENGTH_LONG).show();
            }
        });
    }

    private static String get(String u) throws Exception {
        // كسر الكاش: GitHub بيخزّن version.json خمس دقايق، وبدون كده التطبيق ممكن يقرأ نسخة قديمة.
        String bust = u + (u.indexOf('?') >= 0 ? "&" : "?") + "t=" + System.currentTimeMillis();
        HttpURLConnection c = (HttpURLConnection) new URL(bust).openConnection();
        c.setUseCaches(false);
        c.setConnectTimeout(10000);
        c.setReadTimeout(10000);
        c.setRequestProperty("Accept", "application/json");
        c.setRequestProperty("Cache-Control", "no-cache");
        InputStream in = c.getInputStream();
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        c.disconnect();
        return bo.toString("UTF-8");
    }

    /** إشعار محلي إن فيه نسخة جديدة. الضغط عليه بيفتح شاشة التحديث. */
    public static void notifyUpdate(Context ctx, Info info) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL_UPDATES) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_UPDATES, "تحديثات التطبيق", NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription("إشعار لما تبقى فيه نسخة جديدة من التطبيق");
            nm.createNotificationChannel(ch);
        }
        int code = sp(ctx).getInt(K_NOTIFIED, 0);
        if (code == info.versionCode) return; // مابلّغناش مرتين عن نفس النسخة
        sp(ctx).edit().putInt(K_NOTIFIED, info.versionCode).apply();

        Intent i = new Intent(ctx, MainActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(ctx, 2001, i,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));

        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(ctx, CHANNEL_UPDATES)
                : new Notification.Builder(ctx);
        Intent dl = new Intent(ctx, UpdateActionReceiver.class);
        dl.setAction(UpdateActionReceiver.ACTION);
        dl.putExtra("code", info.versionCode);
        dl.putExtra("name", info.versionName);
        dl.putExtra("url", info.url);
        PendingIntent dlPi = PendingIntent.getBroadcast(ctx, 2002, dl,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));

        b.setContentTitle("فيه نسخة جديدة من التطبيق")
                .setContentText(info.versionName.isEmpty() ? "اضغط لفتح التطبيق والتحديث" : "النسخة " + info.versionName + " جاهزة للتنزيل")
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .addAction(android.R.drawable.stat_sys_download, "تحديث", dlPi);
        nm.notify(ID_UPDATE, b.build());
    }

    /** ينزّل ملف الـ APK في الخلفية عن طريق DownloadManager ويرجّع الـ id. */
    public static long download(Context ctx, Info info) {
        File dir = ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        if (dir != null && !dir.exists()) dir.mkdirs();
        String name = "iman-" + info.versionCode + ".apk";
        DownloadManager dm = (DownloadManager) ctx.getSystemService(Context.DOWNLOAD_SERVICE);
        if (dm == null) return -1;
        DownloadManager.Request r = new DownloadManager.Request(Uri.parse(info.url));
        r.setTitle("تنزيل تحديث إيمان")
                .setDescription(info.versionName.isEmpty() ? name : "النسخة " + info.versionName)
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalFilesDir(ctx, Environment.DIRECTORY_DOWNLOADS, name);
        return dm.enqueue(r);
    }

    /** ينزّل الأجزاء كلها ويرجّع عددها. */
    public static int downloadParts(Context ctx, Info info) {
        DownloadManager dm = (DownloadManager) ctx.getSystemService(Context.DOWNLOAD_SERVICE);
        if (dm == null || info.parts == null) return 0;
        File dir = ApkProvider.downloadDir(ctx);
        if (dir != null && !dir.exists()) dir.mkdirs();
        StringBuilder ids = new StringBuilder();
        int n = 0;
        for (int i = 0; i < info.parts.length(); i++) {
            org.json.JSONObject p = info.parts.optJSONObject(i);
            if (p == null) continue;
            String name = "iman-" + info.versionCode + "-part" + (i + 1) + ".bin";
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(p.optString("url")));
            r.setTitle("تنزيل تحديث إيمان")
                    .setDescription("جزء " + (i + 1) + " من " + info.parts.length())
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalFilesDir(ctx, Environment.DIRECTORY_DOWNLOADS, name);
            long id = dm.enqueue(r);
            if (ids.length() > 0) ids.append(',');
            ids.append(id);
            n++;
        }
        sp(ctx).edit().putString("part_ids", ids.toString()).apply();
        return n;
    }

    /** حالة الأجزاء: 0 مش موجودة، 1 شغالة، 2 خلصت، 3 فشلت. */
    public static int partsState(Context ctx) {
        String csv = sp(ctx).getString("part_ids", "");
        if (csv.isEmpty()) return 0;
        DownloadManager dm = (DownloadManager) ctx.getSystemService(Context.DOWNLOAD_SERVICE);
        if (dm == null) return 0;
        int running = 0, done = 0, total = 0;
        for (String s : csv.split(",")) {
            long id;
            try { id = Long.parseLong(s.trim()); } catch (Exception e) { continue; }
            total++;
            int st = downloadState(ctx, id);
            if (st == 3) return 3;
            if (st == 2) done++;
            else running++;
        }
        if (total == 0) return 0;
        if (done == total) return 2;
        return running > 0 ? 1 : 0;
    }

    /** نسبة تقدم تنزيل الأجزاء من ٠ لـ١٠٠. */
    public static int partsProgress(Context ctx) {
        String csv = sp(ctx).getString("part_ids", "");
        if (csv.isEmpty()) return 0;
        DownloadManager dm = (DownloadManager) ctx.getSystemService(Context.DOWNLOAD_SERVICE);
        if (dm == null) return 0;
        long got = 0, all = 0;
        for (String s : csv.split(",")) {
            long id;
            try { id = Long.parseLong(s.trim()); } catch (Exception e) { continue; }
            android.database.Cursor c = dm.query(new DownloadManager.Query().setFilterById(id));
            if (c == null) continue;
            try {
                if (c.moveToFirst()) {
                    long d = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                    long t = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                    got += Math.max(0, d);
                    all += Math.max(0, t);
                }
            } catch (Throwable ignored) {
            } finally {
                c.close();
            }
        }
        if (all <= 0) return 0;
        return (int) Math.min(100, got * 100 / all);
    }

    /** يجمّع الأجزاء في ملف APK واحد ويتحقق من بصمة الملف النهائي. */
    public static File joinParts(Context ctx, Info info, String[] err) {
        String csv = sp(ctx).getString("part_ids", "");
        int count = csv.isEmpty() ? 0 : csv.split(",").length;
        return joinPartsByCount(ctx, info, count, err);
    }

    /**
     * نفس التجميع بعدد أجزاء معروف — السيرفس بيستخدمه لأنه هو اللي بينزّل الأجزاء،
     * مش DownloadManager، فمفيش "part_ids" محفوظة.
     * التحقق النهائي من بصمة الـAPK المجمّع زي ما هو — مش بيتنازل عنه.
     */
    public static File joinPartsByCount(Context ctx, Info info, int count, String[] err) {
        File dir = ApkProvider.downloadDir(ctx);
        File out = new File(dir, "iman-" + info.versionCode + ".apk");
        if (count <= 0) {
            err[0] = "مفيش أجزاء";
            return null;
        }
        try {
            java.io.FileOutputStream fo = new java.io.FileOutputStream(out);
            for (int i = 0; i < count; i++) {
                File part = new File(dir, "iman-" + info.versionCode + "-part" + (i + 1) + ".bin");
                if (!part.exists()) {
                    err[0] = "جزء ناقص";
                    fo.close();
                    return null;
                }
                java.io.FileInputStream fi = new java.io.FileInputStream(part);
                byte[] buf = new byte[1 << 16];
                int n;
                while ((n = fi.read(buf)) > 0) fo.write(buf, 0, n);
                fi.close();
            }
            fo.close();
            if (!info.sha256.isEmpty()) {
                String got = sha256(out);
                if (!got.equalsIgnoreCase(info.sha256)) {
                    out.delete();
                    err[0] = "بصمة الملف النهائي غلط";
                    return null;
                }
            }
            for (int i = 0; i < count; i++) {
                new File(dir, "iman-" + info.versionCode + "-part" + (i + 1) + ".bin").delete();
            }
            sp(ctx).edit().remove("part_ids").apply();
            return out;
        } catch (Exception e) {
            err[0] = "التجميع فشل";
            return null;
        }
    }

    public static String sha256(File f) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            java.io.FileInputStream in = new java.io.FileInputStream(f);
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            in.close();
            StringBuilder sb = new StringBuilder();
            for (byte b : md.digest()) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * نية تنصيب جاهزة لملف مجمّع عندنا، أو null لو الملف مش مقروء.
     * نفس الفحص القديم: الـURI اللي هيتسلّم للتنصيب لازم يتفتح وحجمه مطابق.
     */
    public static Intent installIntent(Context ctx, File apk) {
        if (ctx == null || apk == null || !apk.isFile() || apk.length() == 0) return null;
        Uri u;
        try {
            u = ApkProvider.uriFor(ctx, apk);
        } catch (Throwable t) {
            return null;
        }
        if (!ApkProvider.readable(ctx, u, apk.length())) return null;
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(u, "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        return i;
    }

    /** يفتح شاشة تنصيب أندرويد لملف مجمّع عندنا. بيرجّع false لو الملف مش مقروء أو التنصيب مافتحش. */
    public static boolean installFile(Context ctx, File apk) {
        Intent i = installIntent(ctx, apk);
        if (i == null) return false;
        try {
            ctx.startActivity(i);
        } catch (Throwable t) {
            return false;
        }
        return true;
    }

    /** سجّل إننا طلقنا نية تنصيب للنسخة دي، عشان نعرف لو ماوصلتش. */
    static void markInstallAttempt(Context c, int code) {
        sp(c).edit().putInt(K_ATTEMPT_CODE, code)
                .putLong(K_ATTEMPT_AT, System.currentTimeMillis()).apply();
    }

    /**
     * الباتش بتاع النسخة دي مش نافع على الجهاز ده؟ (اتطلقت نية تنصيب وماوصلش تحديث في المهلة،
     * أو اتسجل قبل كده.) النتيجة بتتخزّن عشان المرة الجاية تروح على النسخة الكاملة على طول.
     */
    static boolean patchKnownBad(Context c, int code) {
        return patchKnownBad(c, code, System.currentTimeMillis());
    }

    /** نفس الفحص بس بوقت محدّد (عشان الاختبار م يستناش ١٠ دقايق). */
    static boolean patchKnownBad(Context c, int code, long now) {
        if (c == null || code <= 0) return false;
        if (sp(c).getInt(K_PATCH_BAD, 0) == code) return true;
        int attempt = sp(c).getInt(K_ATTEMPT_CODE, 0);
        long at = sp(c).getLong(K_ATTEMPT_AT, 0L);
        if (attempt != code || at <= 0) return false;
        if (versionCode(c) >= code) return false;
        if (now - at <= INSTALL_TIMEOUT_MS) return false;
        sp(c).edit().putInt(K_PATCH_BAD, code).apply();
        return true;
    }

    public static File apkFile(Context ctx, int versionCode) {
        File dir = ApkProvider.downloadDir(ctx);
        return dir == null ? null : new File(dir, "iman-" + versionCode + ".apk");
    }

    /** حالة التنزيل: 0 مش موجود، 1 شغال، 2 خلص، 3 فشل. */
    public static int downloadState(Context ctx, long id) {
        DownloadManager dm = (DownloadManager) ctx.getSystemService(Context.DOWNLOAD_SERVICE);
        if (dm == null || id < 0) return 0;
        DownloadManager.Query q = new DownloadManager.Query().setFilterById(id);
        android.database.Cursor c = dm.query(q);
        if (c == null) return 0;
        try {
            if (!c.moveToFirst()) return 0;
            int st = c.getInt(c.getColumnIndex(DownloadManager.COLUMN_STATUS));
            if (st == DownloadManager.STATUS_SUCCESSFUL) return 2;
            if (st == DownloadManager.STATUS_FAILED) return 3;
            return 1;
        } finally {
            c.close();
        }
    }

    /** يفتح شاشة تنصيب أندرويد للملف اللي اتنزّل (المستخدم هو اللي بيأكّد التنصيب). */
    public static void install(Context ctx, long downloadId) {
        DownloadManager dm = (DownloadManager) ctx.getSystemService(Context.DOWNLOAD_SERVICE);
        if (dm == null) return;
        Uri u = dm.getUriForDownloadedFile(downloadId);
        if (u == null) return;
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(u, "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        ctx.startActivity(i);
    }


    /**
     * بعد ما التنزيل يخلص: لو فيه شاشة من التطبيق ظاهرة، نفتح شاشة التثبيت على طول.
     * لو التطبيق في الخلفية منحاولش (أندرويد هيرفض) — الإشعار هو اللي بيفتحها.
     * بيرجّع true لو الشاشة اتفتحت فعلًا.
     */
    public static boolean installIfVisible(Context ctx, File apk) {
        if (ctx == null || apk == null) return false;
        if (!Foreground.isVisible()) return false;
        if (!canInstall(ctx)) {
            // لسه مأخدناش إذن «تنصيب تطبيقات من مصادر غير معروفة»: نفتح شاشة السماح مرة واحدة.
            try {
                askInstallPermission(ctx);
            } catch (Throwable ignored) {
            }
            return false;
        }
        return installFile(ctx, apk);
    }

    /** لو أندرويد مانع التنصيب من مصادر غير معروفة، بيفتح شاشة السماح. */
    public static boolean canInstall(Context ctx) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true;
        return ctx.getPackageManager().canRequestPackageInstalls();
    }

    public static void askInstallPermission(Context ctx) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        Intent i = new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:" + ctx.getPackageName()));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        ctx.startActivity(i);
    }
}
