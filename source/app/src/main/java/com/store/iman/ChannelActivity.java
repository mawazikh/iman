package com.store.iman;

import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/** قناة في «خطب ودروس»: بتعرض قوايم التشغيل بتاعتها، وكل واحدة بتفتح حلقاتها. */
public class ChannelActivity extends BaseActivity {

    static final String EXTRA_NAME = "channel";

    private String name;

    @Override
    protected void onCreate(android.os.Bundle b) {
        Intent i = getIntent();
        name = i == null ? null : i.getStringExtra(EXTRA_NAME);
        super.onCreate(b);
    }

    @Override
    protected String screenTitle() {
        return name == null ? "خطب ودروس" : name;
    }

    @Override
    protected void build(LinearLayout body) {
        JSONArray pls = playlists(this, name);
        if (pls == null || pls.length() == 0) {
            LinearLayout empty = Ui.card(this);
            empty.addView(Ui.note(this, "قوايم التشغيل لسه مش متجمّعة للقناة دي."));
            body.addView(empty);
            return;
        }
        TextView h = Ui.heading(this, "قوايم التشغيل");
        h.setPadding(0, dp(2), 0, dp(6));
        body.addView(h);
        final JSONArray list = pls;
        // قايمة القنوات ممكن توصل ٤٩١ قايمة، فبنسيبها تحمّل على دفعات زي الحلقات.
        new Lazy(scroll, body, list.length(), 40, new Lazy.Row() {
            @Override
            public View make(int i) {
                JSONObject p = list.optJSONObject(i);
                return row(p == null ? "" : p.optString("title"), p == null ? 0 : p.optInt("count"),
                        p == null ? "" : p.optString("id"));
            }
        }).start();
    }

    private View row(final String title, final int count, final String playlistId) {
        LinearLayout card = Ui.card(this);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout r = Ui.row(this);
        r.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout col = Ui.column(this);
        TextView t = Ui.text(this, Text.ar(title), 14.5f, Ui.TEXT, false);
        t.setMaxLines(2);
        col.addView(t);
        TextView c = Ui.text(this, Text.num(count) + " حلقة", 11.5f, Ui.MUTED, false);
        c.setPadding(0, dp(5), 0, 0);
        col.addView(c);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(col);

        TextView go = Ui.text(this, "\u2039", 18f, Ui.PRIMARY, true);
        go.setTextDirection(View.TEXT_DIRECTION_LTR);
        r.addView(go);
        card.addView(r);

        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Intent i = new Intent(ChannelActivity.this, PlaylistEpisodesActivity.class);
                i.putExtra(PlaylistEpisodesActivity.EXTRA_PLAYLIST, playlistId);
                i.putExtra(PlaylistEpisodesActivity.EXTRA_TITLE, title);
                startActivity(i);
            }
        });
        return card;
    }

    /** أسماء القنوات اللي عندها قوايم تشغيل، بترتيب الفيد. */
    static java.util.List<String> channelNames(android.content.Context c) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        try {
            InputStream in = c.getAssets().open("lectures_playlists.json");
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            JSONObject ch = new JSONObject(bo.toString("UTF-8")).optJSONObject("channels");
            if (ch == null) return out;
            // الترتيب المعتمد للقنوات، والمش موجود منها في الفيد بيتخطى
            String[] order = {"قناة الناس", "قناة الرحمة", "دولة التلاوة"};
            for (String name : order) if (ch.optJSONArray(name) != null) out.add(name);
        } catch (Throwable t) {
            return out;
        }
        return out;
    }

    /** قوايم التشغيل من الفيد المجمّع (assets/lectures_playlists.json). */
    static JSONArray playlists(android.content.Context c, String channel) {
        try {
            InputStream in = c.getAssets().open("lectures_playlists.json");
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            JSONObject root = new JSONObject(bo.toString("UTF-8"));
            JSONArray arr = root.optJSONObject("channels") == null ? null
                    : root.optJSONObject("channels").optJSONArray(channel);
            if (arr == null) return null;
            JSONArray out = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject p = arr.getJSONObject(i);
                JSONObject o = new JSONObject();
                o.put("id", p.optString("id"));
                o.put("title", p.optString("title"));
                o.put("count", p.optJSONArray("items") == null ? 0 : p.optJSONArray("items").length());
                o.put("items", p.optJSONArray("items"));
                out.put(o);
            }
            return out;
        } catch (Throwable t) {
            return null;
        }
    }
}
