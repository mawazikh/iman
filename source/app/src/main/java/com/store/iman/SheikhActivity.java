package com.store.iman;

import android.content.Intent;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.InputStream;

/**
 * صفحة الشيخ: أحدث دروسه من قناته الرسمية على يوتيوب.
 * مفيش أي محتوى مكتوب من عندنا — العناوين والتواريخ مأخوذة من فيد القناة نفسه
 * (assets/lectures_feed.json)، والضغط بيفتح الفيديو في يوتيوب.
 */
public class SheikhActivity extends BaseActivity {

    static final String EXTRA_NAME = "name";

    private String name = "";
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

        TextView foot = Ui.note(this, "الدروس من قناة الشيخ نفسها، وبتفتح في يوتيوب.");
        foot.setPadding(0, dp(10), 0, dp(4));
        body.addView(foot);
    }

    private View row(String title, String date, final String videoId) {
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

        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                open(videoId);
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

    private void open(String videoId) {
        if (videoId == null || videoId.isEmpty()) return;
        try {
            Intent i = new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://www.youtube.com/watch?v=" + videoId));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception ignored) {
        }
    }

    static JSONObject load(android.content.Context c, String name) {
        try (InputStream in = c.getAssets().open("lectures_feed.json")) {
            byte[] buf = new byte[in.available()];
            int n = in.read(buf);
            JSONObject all = new JSONObject(new String(buf, 0, n, "UTF-8"));
            return all.optJSONObject("channels") == null ? null
                    : all.getJSONObject("channels").optJSONObject(name);
        } catch (Exception e) {
            return null;
        }
    }
}
