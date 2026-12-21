package com.store.iman;

import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * قائمة التشغيل: فاضية في الأول، وزرار واحد «أضف سورة» فوق، وتحته السور اللي اتضافت
 * بترتيبها ومعاها «×» بيشيلها على طول. القائمة محفوظة، فبتفضل زي ما هي بعد قفل التطبيق.
 */
public class PlaylistActivity extends BaseActivity {

    private LinearLayout list;
    private TextView empty;

    @Override
    protected String screenTitle() {
        return "قائمة التشغيل";
    }

    @Override
    protected void build(LinearLayout body) {
        android.widget.Button add = Ui.button(this, "\uFF0B  \u0623\u0636\u0641 \u0633\u0648\u0631\u0629");
        add.setContentDescription("\u0623\u0636\u0641 \u0633\u0648\u0631\u0629");
        add.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(PlaylistActivity.this, SurahPickerActivity.class));
            }
        });
        body.addView(add);

        empty = Ui.note(this, "\u0642\u0627\u0626\u0645\u0629 \u0627\u0644\u062a\u0634\u063a\u064a\u0644 \u0641\u0627\u0636\u064a\u0629. "
                + "\u0627\u0636\u063a\u0637 \u00AB\u0623\u0636\u0641 \u0633\u0648\u0631\u0629\u00BB \u0648\u0627\u062e\u062a\u0627\u0631 "
                + "\u0627\u0644\u0633\u0648\u0631 \u0627\u0644\u0644\u064a \u0639\u0627\u064a\u0632 \u062a\u0633\u0645\u0639\u0647\u0627.");
        empty.setPadding(Ui.dp(this, 14), Ui.dp(this, 18), Ui.dp(this, 14), Ui.dp(this, 14));
        body.addView(empty);

        list = Ui.column(this);
        body.addView(list);
    }

    @Override
    protected void onResume() {
        super.onResume();
        fill();
    }

    private void fill() {
        if (list == null) return;
        list.removeAllViews();
        final int[] q = Playlist.list(this);
        empty.setVisibility(q.length == 0 ? View.VISIBLE : View.GONE);
        QuranData data = QuranData.get();
        if (data == null || !data.isLoaded()) return;

        // لو المشغّل شغّال، الطابور بيتزامن مع المحفوظ من غير ما يقطع اللي بيتلا.
        if (QuranPlaybackService.active && q.length > 0) {
            QuranPlaybackService.setQueue(this, q);
        }
        final int cur = QuranPlaybackService.active ? QuranPlaybackService.playlistPos : -1;
        for (int i = 0; i < q.length; i++) {
            QuranData.Surah s = data.surah(q[i]);
            String name = s != null ? s.name : ("\u0633\u0648\u0631\u0629 " + q[i]);
            final int pos = i;
            final int surah = q[i];
            final boolean on = i == cur;

            TextView row = Ui.text(this, ArabicNum.of(i + 1) + ". " + name, 15f,
                    on ? Ui.PRIMARY : Ui.TEXT, on);
            int p = Ui.dp(this, 12);
            row.setPadding(p, p, p, p);
            row.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.setContentDescription((on ? "\u0628\u062a\u062a\u0644\u0627 \u062f\u0644\u0648\u0642\u062a\u064a: " : "")
                    + name);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    PlayTiming.tap();
                    QuranPlaybackService.playPlaylist(PlaylistActivity.this, q, pos,
                            prefs.getQuranReciter(), 1, true);
                    fill();
                }
            });

            TextView del = Ui.text(this, "\u2715", 15f, Ui.MUTED, false);
            int dp = Ui.dp(this, 12);
            del.setPadding(dp, dp, dp, dp);
            del.setContentDescription("\u0627\u062d\u0630\u0641 " + name);
            del.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Playlist.remove(PlaylistActivity.this, surah);
                    if (QuranPlaybackService.active) {
                        int[] left = Playlist.list(PlaylistActivity.this);
                        if (left.length > 0) QuranPlaybackService.setQueue(PlaylistActivity.this, left);
                    }
                    fill();
                }
            });

            LinearLayout line = Ui.row(this);
            line.addView(row);
            line.addView(del);
            list.addView(line);
            list.addView(Ui.divider(this));
        }
    }
}
