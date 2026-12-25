package com.store.iman;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** أدوات مشتركة لقسم «خطب ودروس»: بناء الكتالوج أول مرة، وصف الفيديو، والمدة والتاريخ. */
public class LecturesUi {

    private LecturesUi() {
    }

    /** بيتأكد إن الكتالوج مبني، ولو مش مبني بيبنيه في الخلفية وبعدها بينادي onReady. */
    public static void ensureReady(final Activity a, final LinearLayout holder, final Runnable onReady) {
        final LecturesDb db = new LecturesDb(a);
        if (db.isReady()) {
            onReady.run();
            return;
        }
        final TextView note = Ui.text(a, "بنجهّز الكتالوج…", 14f, Ui.MUTED, false);
        note.setPadding(0, Ui.dp(a, 10), 0, Ui.dp(a, 10));
        holder.addView(note);
        new Thread(new Runnable() {
            @Override public void run() {
                String err = null;
                try {
                    db.build(null);
                } catch (Throwable t) {
                    err = t.toString();
                }
                final String e = err;
                a.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        holder.removeView(note);
                        if (e == null && db.isReady()) {
                            onReady.run();
                        } else {
                            TextView bad = Ui.text(a, "مش عارفين نجهّز الكتالوج: " + e, 13f, Ui.MUTED, false);
                            holder.addView(bad);
                        }
                    }
                });
            }
        }).start();
    }

    /** المدة بالعربي: ١:١٢:٥٢ أو ٤:٣٠. */
    public static String duration(int seconds) {
        if (seconds <= 0) return "";
        int h = seconds / 3600, m = (seconds % 3600) / 60, s = seconds % 60;
        String t = h > 0 ? (h + ":" + (m < 10 ? "0" : "") + m + ":" + (s < 10 ? "0" : "") + s)
                : (m + ":" + (s < 10 ? "0" : "") + s);
        return Text.ar(t);
    }

    /** التاريخ اللي في المصدر (YYYY-MM-DD) بشكل مقروء، ومن غير اختراع لو مش موجود. */
    public static String date(String iso) {
        if (iso == null) return "";
        if (iso.length() == 4) return Text.ar(iso);
        if (iso.length() < 10) return "";
        try {
            String[] p = iso.substring(0, 10).split("-");
            int y = Integer.parseInt(p[0]), m = Integer.parseInt(p[1]), d = Integer.parseInt(p[2]);
            String[] months = {"يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو",
                    "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"};
            if (m < 1 || m > 12) return "";
            return Text.ar(d + " " + months[m - 1] + " " + y);
        } catch (Throwable t) {
            return "";
        }
    }

    /** صف الفيديو: العنوان، وتحته الشيخ + المدة + التاريخ (اللي موجود بس). */
    public static View videoRow(Context c, final LecturesDb.Video v) {
        LinearLayout card = Ui.card(c);
        card.setPadding(Ui.dp(c, 14), Ui.dp(c, 12), Ui.dp(c, 14), Ui.dp(c, 12));

        TextView title = Ui.text(c, v.title, 15.5f, Ui.TEXT, true);
        title.setMaxLines(3);
        card.addView(title);

        StringBuilder sub = new StringBuilder();
        if (v.sheikh != null && v.sheikh.length() > 0) sub.append(v.sheikh);
        String dur = duration(v.duration);
        if (dur.length() > 0) {
            if (sub.length() > 0) sub.append(" · ");
            sub.append(dur);
        }
        String d = date(v.published);
        if (d.length() > 0) {
            if (sub.length() > 0) sub.append(" · ");
            sub.append(d);
        }
        if (sub.length() > 0) {
            TextView meta = Ui.text(c, sub.toString(), 12.5f, Ui.MUTED, false);
            meta.setPadding(0, Ui.dp(c, 5), 0, 0);
            card.addView(meta);
        }

        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                Intent i = new Intent(view.getContext(), LecturesPlayerActivity.class);
                i.putExtra(LecturesPlayerActivity.EXTRA_ID, v.vid);
                i.putExtra(LecturesPlayerActivity.EXTRA_TITLE, v.title);
                i.putExtra(LecturesPlayerActivity.EXTRA_SHEIKH, v.sheikh);
                i.putExtra(LecturesPlayerActivity.EXTRA_URL, v.url);
                i.putExtra(LecturesPlayerActivity.EXTRA_EMBED, v.embed);
                view.getContext().startActivity(i);
            }
        });
        return card;
    }

    /** صف بسيط بعنوان وعدد — للأقسام والشيوخ. */
    public static View linkRow(Context c, String title, String sub, final Class<?> target,
                               final String extraKey, final String extraValue) {
        LinearLayout card = Ui.card(c);
        card.setPadding(Ui.dp(c, 14), Ui.dp(c, 12), Ui.dp(c, 14), Ui.dp(c, 12));
        LinearLayout row = Ui.row(c);
        row.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout col = Ui.column(c);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(Ui.text(c, title, 16f, Ui.TEXT, true));
        if (sub != null && sub.length() > 0) {
            TextView s = Ui.text(c, sub, 12.5f, Ui.MUTED, false);
            s.setPadding(0, Ui.dp(c, 4), 0, 0);
            col.addView(s);
        }
        row.addView(col);

        TextView go = Ui.text(c, "\u2039", 18f, Ui.PRIMARY, true);
        go.setTextDirection(View.TEXT_DIRECTION_LTR);
        row.addView(go);
        card.addView(row);

        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(v.getContext(), target);
                if (extraKey != null) {
                    // الأرقام بتتبعت أرقام: الشاشات اللي بتقرا getIntExtra بترجع القيمة
                    // الافتراضية لو القيمة اتخزنت String، وده كان بيودّي كل سلسلة على
                    // فيديوهات غلط (series_id=0) بدل حلقاتها هي.
                    try {
                        i.putExtra(extraKey, Integer.parseInt(extraValue.trim()));
                    } catch (Exception e) {
                        i.putExtra(extraKey, extraValue);
                    }
                }
                v.getContext().startActivity(i);
            }
        });
        return card;
    }
}
