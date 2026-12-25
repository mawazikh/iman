package com.store.iman;

import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** صفحة الشيخ: كل دروسه، والسلاسل بعنوانها. */
public class LecturesSheikhActivity extends BaseActivity {

    public static final String EXTRA_SHEIKH = "sheikh";
    public static final String EXTRA_SLUG = "slug";
    public static final String EXTRA_SECTION = "section";
    public static final String EXTRA_NAME = "name";

    private String name = "الشيخ";

    @Override
    protected String screenTitle() {
        String n = getIntent().getStringExtra(EXTRA_NAME);
        if (n != null && !n.isEmpty()) name = n;
        return name;
    }

    @Override
    protected void build(LinearLayout body) {
        final String slug = getIntent().getStringExtra(EXTRA_SLUG);
        final int id = slug == null ? getIntent().getIntExtra(EXTRA_SHEIKH, 1) : 0;
        final LinearLayout holder = Ui.column(this);
        body.addView(holder);
        LecturesUi.ensureReady(this, holder, new Runnable() {
            @Override public void run() {
                holder.removeAllViews();
                LecturesDb db = new LecturesDb(LecturesSheikhActivity.this);
                int who = id;
                if (slug != null) {
                    LecturesDb.Sheikh sh = db.sheikhBySlug(slug);
                    who = sh == null ? 0 : sh.id;
                }
                if (who <= 0) {
                    holder.addView(Ui.text(LecturesSheikhActivity.this, "مفيش حاجة هنا.", 14f, Ui.MUTED, false));
                    return;
                }
                final int id = who;
                final int sectionId = getIntent().getIntExtra(EXTRA_SECTION, 0);
                List<LecturesDb.Video> list = sectionId > 0
                        ? db.videosBySheikhInSection(id, sectionId, 2000)
                        : db.videosBySheikh(id, 2000);
                if (list.isEmpty()) {
                    holder.addView(Ui.text(LecturesSheikhActivity.this, "لسه مفيش دروس.", 14f, Ui.MUTED, false));
                    return;
                }
                TextView count = Ui.text(LecturesSheikhActivity.this,
                        Text.ar(String.valueOf(list.size())) + " فيديو", 13f, Ui.MUTED, false);
                count.setPadding(0, 0, 0, dp(8));
                holder.addView(count);

                // السلاسل الأول بعنوانها، وبعدها الدروس المتفرقة.
                // (في عرض قسم واحد بنعرض الفيديوهات على طول بترتيبها.)
                List<LecturesDb.SeriesRow> series = sectionId > 0
                        ? new java.util.ArrayList<LecturesDb.SeriesRow>() : db.seriesBySheikh(id);
                if (!series.isEmpty()) {
                    TextView sh = Ui.heading(LecturesSheikhActivity.this, "السلاسل");
                    sh.setPadding(0, dp(6), 0, dp(4));
                    holder.addView(sh);
                    for (LecturesDb.SeriesRow r : series) {
                        holder.addView(LecturesUi.linkRow(LecturesSheikhActivity.this, r.name,
                                Text.ar(String.valueOf(r.count)) + " حلقة", LecturesSeriesActivity.class,
                                LecturesSeriesActivity.EXTRA_SERIES, String.valueOf(r.id)));
                    }
                }
                List<LecturesDb.Video> loose = sectionId > 0 ? list : db.videosWithoutSeries(id, 2000);
                if (!loose.isEmpty()) {
                    TextView lh = Ui.heading(LecturesSheikhActivity.this, "دروس متفرقة");
                    lh.setPadding(0, dp(10), 0, dp(4));
                    holder.addView(lh);
                    for (LecturesDb.Video v : loose) holder.addView(LecturesUi.videoRow(LecturesSheikhActivity.this, v));
                }
            }
        });
    }
}
