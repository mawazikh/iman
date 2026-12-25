package com.store.iman;

import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** البحث في عناوين الدروس — عربي مطبّع (ة/ه، التشكيل، الهمزات) وبدون إنترنت. */
public class LecturesSearchActivity extends BaseActivity {

    @Override
    protected String screenTitle() {
        return "بحث في الدروس";
    }

    @Override
    protected void build(LinearLayout body) {
        final LinearLayout holder = Ui.column(this);
        body.addView(holder);

        final EditText input = new EditText(this);
        input.setHint("اكتب كلمة من عنوان الدرس");
        input.setTextColor(Ui.TEXT);
        input.setHintTextColor(Ui.MUTED);
        input.setTextSize(15f);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setBackground(Ui.bgStroke(Ui.CARD, Ui.DIVIDER, 11, this));
        input.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        body.addView(input, ilp);

        TextView go = Ui.button(this, "ابحث");
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        glp.topMargin = dp(8);
        body.addView(go, glp);

        LecturesUi.ensureReady(this, holder, new Runnable() {
            @Override public void run() {
                final LecturesDb db = new LecturesDb(LecturesSearchActivity.this);
                go.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        runSearch(db, input.getText().toString(), holder);
                    }
                });
                input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
                    @Override public boolean onEditorAction(TextView tv, int actionId, android.view.KeyEvent e) {
                        runSearch(db, input.getText().toString(), holder);
                        return true;
                    }
                });
            }
        });
    }

    private void runSearch(LecturesDb db, String q, LinearLayout holder) {
        holder.removeAllViews();
        if (q.trim().isEmpty()) return;
        List<LecturesDb.Video> res = db.search(q, 200);
        TextView count = Ui.text(this, res.isEmpty() ? "مفيش نتايج" :
                Text.ar(String.valueOf(res.size())) + " نتيجة", 13f, Ui.MUTED, false);
        count.setPadding(0, dp(6), 0, dp(6));
        count.setGravity(Gravity.START);
        holder.addView(count);
        for (LecturesDb.Video v : res) holder.addView(LecturesUi.videoRow(this, v));
    }
}
