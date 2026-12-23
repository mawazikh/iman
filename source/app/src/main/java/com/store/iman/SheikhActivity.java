package com.store.iman;

import android.content.Intent;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * صفحة الشيخ: أحدث دروسه من قناته الرسمية على يوتيوب.
 * مفيش أي محتوى مكتوب من عندنا — العناوين والتواريخ مأخوذة من فيد القناة نفسه
 * (assets/lectures_feed.json)، والضغط بيفتح الفيديو في يوتيوب.
 */
public class SheikhActivity extends BaseActivity {

    static final String EXTRA_NAME = "name";
    /** الملف اللي بيتحدّث كل يوم من القنوات (GitHub Actions). */
    static final String FEED_URL =
            "https://raw.githubusercontent.com/mawazikh/iman/main/feeds/lectures.json";

    private String name = "";
    private boolean refreshed;
    private JSONObject channel;

    @Override
    protected String screenTitle() {
        // العنوان بيتبني قبل المحتوى، فالاسم بيتقرأ هنا مرة واحدة.
        String n = getIntent().getStringExtra(EXTRA_NAME);
        if (n != null && !n.isEmpty()) name = n;
        return name.isEmpty() ? "الشيخ" : name;
    }

    @Override
    protected void build(LinearLayout body) {
        if (name == null) name = "";
        channel = load(this, name);

        if (channel == null) {
            LinearLayout empty = Ui.card(this);
            empty.addView(Ui.note(this, "قايمة الدروس لسه مش مربوطة بالقناة."));
            body.addView(empty);
            return;
        }

        LinearLayout head = Ui.card(this);
        TextView t = Ui.text(this, channel.optString("channelTitle"), 15f, Ui.TEXT, true);
        head.addView(t);
        TextView sub = Ui.text(this, "القناة الرسمية على يوتيوب", 12f, Ui.MUTED, false);
        sub.setPadding(0, dp(4), 0, 0);
        head.addView(sub);
        body.addView(head);

        TextView h = Ui.heading(this, "أحدث الدروس");
        h.setPadding(0, dp(10), 0, dp(6));
        body.addView(h);

        org.json.JSONArray items = channel.optJSONArray("items");
        for (int i = 0; items != null && i < items.length(); i++) {
            JSONObject it = items.optJSONObject(i);
            if (it == null) continue;
            body.addView(row(it.optString("t"), it.optString("d"), it.optString("id")));
        }

        TextView foot = Ui.note(this, "الدروس من قناة الشيخ نفسها، وبتشتغل جوه التطبيق بمشغل يوتيوب.");
        foot.setPadding(0, dp(10), 0, dp(4));
        body.addView(foot);
        if (!refreshed) {
            refreshed = true;
            refreshFromNet();
        }
    }

    /**
     * تحديث القايمة من النت: ملف واحد على GitHub بيتحدّث كل يوم من القنوات نفسها.
     * لو النت قطع أو الملف مش موجود، الشاشة بتفضل على اللي جوه التطبيق — مفيش شاشة فاضية.
     */
    private void refreshFromNet() {
        final String want = name;
        new Thread(new Runnable() {
            public void run() {
                try {
                    java.net.HttpURLConnection c = (java.net.HttpURLConnection)
                            new java.net.URL(FEED_URL).openConnection();
                    c.setConnectTimeout(8000);
                    c.setReadTimeout(8000);
                    c.setRequestProperty("User-Agent", "iman-app");
                    if (c.getResponseCode() != 200) return;
                    JSONObject all;
                    try (InputStream in = c.getInputStream()) {
                        all = read(in);
                    }
                    JSONObject ch = channel(all, want);
                    if (ch == null) return;
                    File f = cacheFile(SheikhActivity.this);
                    File tmp = new File(f.getPath() + ".tmp");
                    try (FileOutputStream o = new FileOutputStream(tmp)) {
                        o.write(all.toString().getBytes("UTF-8"));
                    }
                    if (tmp.renameTo(f)) {
                        runOnUiThread(new Runnable() {
                            public void run() {
                                if (!want.equals(name) || body == null) return;
                                channel = load(SheikhActivity.this, name);
                                body.removeAllViews();
                                build(body);
                            }
                        });
                    }
                } catch (Throwable ignored) {
                }
            }
        }).start();
    }

    private View row(final String title, final String date, final String videoId) {
        LinearLayout card = Ui.card(this);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));

        LinearLayout r = Ui.row(this);
        r.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout col = Ui.column(this);
        TextView t = Ui.text(this, title, 14.5f, Ui.TEXT, false);
        t.setMaxLines(3);
        t.setLineSpacing(dp(3), 1f);
        col.addView(t);
        TextView d = Ui.text(this, arabicDate(date), 11.5f, Ui.MUTED, false);
        d.setPadding(0, dp(5), 0, 0);
        col.addView(d);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(col);

        TextView go = Ui.text(this, "\u2039", 18f, Ui.PRIMARY, true);
        go.setTextDirection(View.TEXT_DIRECTION_LTR);
        r.addView(go);
        card.addView(r);

        final String cardTitle = title, cardDate = date;
        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                open(videoId, cardTitle, cardDate);
            }
        });
        return card;
    }

    /** «2026-11-26» → «٢٦ نوفمبر ٢٠٢٦». */
    static String arabicDate(String iso) {
        String[] m = {"يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
                "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"};
        try {
            String[] p = iso.split("-");
            int d = Integer.parseInt(p[2]), mo = Integer.parseInt(p[1]), y = Integer.parseInt(p[0]);
            return Text.num(d) + " " + m[mo - 1] + " " + Text.num(y);
        } catch (Exception e) {
            return iso;
        }
    }

    /** الدوس على درس بيفتح المشغل جوه التطبيق (مش يوتيوب برّه). */
    private void open(String videoId, String title, String date) {
        if (videoId == null || videoId.isEmpty()) return;
        Intent i = new Intent(this, LecturePlayerActivity.class);
        i.putExtra(LecturePlayerActivity.EXTRA_ID, videoId);
        i.putExtra(LecturePlayerActivity.EXTRA_TITLE, title == null ? "" : title);
        i.putExtra(LecturePlayerActivity.EXTRA_SHEIKH, name == null ? "" : name);
        i.putExtra(LecturePlayerActivity.EXTRA_DATE, arabicDate(date == null ? "" : date));
        startActivity(i);
    }

    /** ملف الكاش اللي بينزل من النت (أحدث من اللي جوه التطبيق). */
    static File cacheFile(android.content.Context c) {
        return new File(c.getFilesDir(), "lectures_feed.json");
    }

    static JSONObject read(InputStream in) throws Exception {
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        return new JSONObject(new String(bo.toByteArray(), "UTF-8"));
    }

    /** بيقرا الكاش اللي نزل من النت الأول، ولو مفيش بيرجع للي جوه التطبيق. */
    /** بياخد القناة بالاسم، ومتسامح في الفروق الشكلية بين الحروف. */
    static JSONObject channel(JSONObject all, String name) {
        JSONObject chs = all == null ? null : all.optJSONObject("channels");
        if (chs == null || name == null) return null;
        JSONObject exact = chs.optJSONObject(name);
        if (exact != null) return exact;
        String want = ArabicNormalize.normalize(name).trim();
        java.util.Iterator<String> it = chs.keys();
        while (it.hasNext()) {
            String k = it.next();
            if (ArabicNormalize.normalize(k).trim().equals(want)) return chs.optJSONObject(k);
        }
        return null;
    }

    static JSONObject load(android.content.Context c, String name) {
        File f = cacheFile(c);
        if (f.exists()) {
            try (InputStream in = new java.io.FileInputStream(f)) {
                JSONObject all = read(in);
                JSONObject ch = channel(all, name);
                if (ch != null) return ch;
            } catch (Exception ignored) {
            }
        }
        try (InputStream in = c.getAssets().open("lectures_feed.json")) {
            byte[] buf = new byte[in.available()];
            int n = in.read(buf);
            JSONObject all = new JSONObject(new String(buf, 0, n, "UTF-8"));
            return channel(all, name);
        } catch (Exception e) {
            return null;
        }
    }
}
