package com.store.iman;

import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/** حلقات بلاي ليست واحدة، والدوسة بتفتح المشغّل. */
public class PlaylistEpisodesActivity extends BaseActivity {

    static final String EXTRA_PLAYLIST = "playlist";
    static final String EXTRA_TITLE = "title";
    static final String EXTRA_CHANNEL = "channel";

    private String playlistId, title, channel;

    @Override
    protected void onCreate(android.os.Bundle b) {
        Intent i = getIntent();
        if (i != null) {
            playlistId = i.getStringExtra(EXTRA_PLAYLIST);
            title = i.getStringExtra(EXTRA_TITLE);
            channel = i.getStringExtra(EXTRA_CHANNEL);
        }
        super.onCreate(b);
    }

    @Override
    protected String screenTitle() {
        return title == null ? "حلقات" : Text.ar(title);
    }

    @Override
    protected void build(LinearLayout body) {
        final JSONArray items = episodes(this, channel, playlistId);
        if (items == null || items.length() == 0) {
            LinearLayout empty = Ui.card(this);
            empty.addView(Ui.note(this, "مفيش حلقات في القايمة دي."));
            body.addView(empty);
            return;
        }
        // قايمة بتحمّل على دفعات: القايمة ممكن تكون ٨٣٥ حلقة، فمش بنرسمها كلها مرة واحدة.
        new Lazy(scroll, body, items.length(), 40, new Lazy.Row() {
            @Override
            public View make(int i) {
                JSONObject it = items.optJSONObject(i);
                return row(it == null ? "" : it.optString("t"), it == null ? "" : it.optString("d"),
                        it == null ? "" : it.optString("dur"), it == null ? "" : it.optString("id"));
            }
        }).start();
    }

    private View row(final String t, final String date, final String dur, final String videoId) {
        LinearLayout card = Ui.card(this);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout r = Ui.row(this);
        r.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout col = Ui.column(this);
        TextView tt = Ui.text(this, Text.ar(t), 14.5f, Ui.TEXT, false);
        tt.setMaxLines(3);
        col.addView(tt);

        // السطر التاني: التاريخ لو موجود، والمدة على طول. لو مفيش تاريخ تفضل المدة لوحدها،
        // ولو مفيش مدة كمان السطر مايتضافش خالص — مفيش سطر فاضي ولا تاريخ مخمّن.
        String when = date == null || date.length() == 0 ? "" : SheikhActivity.arabicDate(date);
        String durAr = Text.ar(dur);
        String meta = when.length() == 0 ? durAr : (durAr.length() == 0 ? when : when + " \u00b7 " + durAr);
        if (meta.length() > 0) {
            TextView d = Ui.text(this, meta, 11.5f, Ui.MUTED, false);
            d.setPadding(0, dp(5), 0, 0);
            col.addView(d);
        }
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(col);

        TextView go = Ui.text(this, "\u2039", 18f, Ui.PRIMARY, true);
        go.setTextDirection(View.TEXT_DIRECTION_LTR);
        r.addView(go);
        card.addView(r);

        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Intent i = new Intent(PlaylistEpisodesActivity.this, LecturePlayerActivity.class);
                i.putExtra(LecturePlayerActivity.EXTRA_ID, videoId);
                i.putExtra(LecturePlayerActivity.EXTRA_TITLE, t);
                i.putExtra(LecturePlayerActivity.EXTRA_SHEIKH, title == null ? "" : title);
                i.putExtra(LecturePlayerActivity.EXTRA_DATE, when);
                startActivity(i);
            }
        });
        return card;
    }

    /** حلقات بلاي ليست من نفس الفيد. */
    static JSONArray episodes(android.content.Context c, String channel, String playlistId) {
        try {
            for (String ch : channelNames(c)) {
                JSONArray pls = ChannelActivity.playlists(c, ch);
                if (pls == null) continue;
                for (int i = 0; i < pls.length(); i++) {
                    JSONObject p = pls.getJSONObject(i);
                    if (playlistId != null && playlistId.equals(p.optString("id"))) {
                        return p.optJSONArray("items");
                    }
                }
            }
            return null;
        } catch (Throwable t) {
            return null;
        }
    }

    static java.util.List<String> channelNames(android.content.Context c) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        try {
            java.io.InputStream in = c.getAssets().open("lectures_playlists.json");
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            JSONObject root = new JSONObject(bo.toString("UTF-8"));
            JSONObject chs = root.optJSONObject("channels");
            if (chs != null) {
                java.util.Iterator<String> it = chs.keys();
                while (it.hasNext()) out.add(it.next());
            }
        } catch (Throwable ignored) {
        }
        return out;
    }
}
