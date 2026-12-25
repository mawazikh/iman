package com.store.iman;

import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** قايمة فيديوهات جاهزة: المفضلة أو سجل المشاهدة. */
public class LecturesListActivity extends BaseActivity {

    public static final String EXTRA_KIND = "kind";
    public static final String KIND_FAVORITES = "favorites";
    public static final String KIND_HISTORY = "history";

    private String kind = KIND_FAVORITES;

    @Override
    protected String screenTitle() {
        kind = getIntent().getStringExtra(EXTRA_KIND);
        if (kind == null) kind = KIND_FAVORITES;
        return KIND_HISTORY.equals(kind) ? "سجل المشاهدة" : "المفضلة";
    }

    @Override
    protected void build(LinearLayout body) {
        final LinearLayout holder = Ui.column(this);
        body.addView(holder);
        LecturesUi.ensureReady(this, holder, new Runnable() {
            @Override public void run() {
                holder.removeAllViews();
                LecturesDb db = new LecturesDb(LecturesListActivity.this);
                List<LecturesDb.Video> list = KIND_HISTORY.equals(kind) ? db.history(300) : db.favorites(300);
                if (list.isEmpty()) {
                    TextView empty = Ui.text(LecturesListActivity.this,
                            KIND_HISTORY.equals(kind) ? "لسه مفتحتش أي درس." : "لسه مفيش دروس في المفضلة.",
                            14f, Ui.MUTED, false);
                    empty.setPadding(0, dp(10), 0, 0);
                    holder.addView(empty);
                    return;
                }
                for (LecturesDb.Video v : list) holder.addView(LecturesUi.videoRow(LecturesListActivity.this, v));
            }
        });
    }
}
