package com.store.iman;

import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * خطب ودروس — الأقسام الموضوعية الخمسة عشر.
 * كل حاجة من الكتالوج اللي جوه التطبيق؛ الفيديو نفسه بس بيتشغّل من النت.
 */
public class LecturesActivity extends BaseActivity {

    @Override
    protected String screenTitle() {
        return "خطب ودروس";
    }

    @Override
    protected void build(LinearLayout body) {
        LinearLayout search = Ui.card(this);
        search.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout row = Ui.row(this);
        TextView label = Ui.text(this, "ابحث في عنوان درس", 15f, Ui.MUTED, false);
        label.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(label);
        TextView go = Ui.text(this, "\u2039", 18f, Ui.PRIMARY, true);
        go.setTextDirection(View.TEXT_DIRECTION_LTR);
        row.addView(go);
        search.addView(row);
        search.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(LecturesActivity.this, LecturesSearchActivity.class));
            }
        });
        body.addView(search);

        final LinearLayout holder = Ui.column(this);
        body.addView(holder);

        LecturesUi.ensureReady(this, holder, new Runnable() {
            @Override public void run() {
                holder.removeAllViews();
                LecturesDb db = new LecturesDb(LecturesActivity.this);

                holder.addView(LecturesUi.linkRow(LecturesActivity.this, "الشيوخ", "دروس وخطب كل شيخ",
                        LecturesSheikhsActivity.class, null, null));
                holder.addView(LecturesUi.linkRow(LecturesActivity.this, "المفضلة", "الدروس اللي حفظتها",
                        LecturesListActivity.class, LecturesListActivity.EXTRA_KIND,
                        LecturesListActivity.KIND_FAVORITES));
                holder.addView(LecturesUi.linkRow(LecturesActivity.this, "سجل المشاهدة", "آخر الدروس اللي فتحتها",
                        LecturesListActivity.class, LecturesListActivity.EXTRA_KIND,
                        LecturesListActivity.KIND_HISTORY));

                TextView head = Ui.heading(LecturesActivity.this, "الأقسام الموضوعية");
                head.setPadding(0, dp(10), 0, dp(4));
                holder.addView(head);

                List<LecturesDb.Section> secs = db.sections();
                for (LecturesDb.Section s : secs) {
                    String sub = s.count > 0 ? Text.ar(String.valueOf(s.count)) + " فيديو" : "لسه فاضي";
                    holder.addView(LecturesUi.linkRow(LecturesActivity.this, s.name, sub,
                            LecturesSectionActivity.class, LecturesSectionActivity.EXTRA_SECTION,
                            String.valueOf(s.id)));
                }
            }
        });
    }
}
