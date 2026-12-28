package com.store.iman;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** أساس كل الشاشات: شريط علوي بزر رجوع + محتوى داخل تمرير. */
public abstract class BaseActivity extends Activity {

    protected Prefs prefs;
    protected LinearLayout body;
    private boolean builtDark;

    protected abstract String screenTitle();

    protected abstract void build(LinearLayout body);

    /** منطقة التمرير بتاعة الشاشة، عشان الشاشات اللي ليها أكتر من خطوة ترجّع مكانها. */
    protected ScrollView scroll;

    /** رجوع خطوة واحدة. الشاشات اللي ليها خطوات بتعمل override. */
    protected void goBack() {
        finish();
    }

    @Override
    public void onBackPressed() {
        goBack();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        prefs = new Prefs(this);
        HijriDate.init(this);
        HijriRemote.refreshIfDue(this);
        RemoteCatalog.refreshIfDue(this);   // كتالوج الدروس/التلاوة/القراء (مرة كل ١٢ ساعة)
        if (prefs.isHijriOnline() && !HijriDate.todayKey().equals(prefs.getHijriSyncDate())) {
            HijriSync.refresh(this, null);
        }
        // التطبيق غامق على طول — مفيش مفتاح وضع ليلي خلاص.
        Ui.init(true);
        setTheme(android.R.style.Theme_Material_NoActionBar);
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        root.addView(topBar());

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        // مفيش شريط تمرير مرسوم: التصميم المعتمد مفيهوش، وكان بيبان كخط رمادي على الحرف.
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setHorizontalScrollBarEnabled(false);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 14);
        body.setPadding(p, Ui.dp(this, 14), p, Ui.dp(this, 28));
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        scroll.setFocusable(false);
        setContentView(root);
        build(body);
        scroll.scrollTo(0, 0);
    }

    @Override
    protected void onStart() {
        super.onStart();
        Foreground.activityStarted();
    }

    @Override
    protected void onStop() {
        Foreground.activityStopped();
        super.onStop();
    }

    protected void onResume() {
        super.onResume();
    }

    /** الشريط العلوي — الشاشات الجديدة بتعمل override لترويسة بزخرفة ذهبية. */
    protected View topBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        // شريط الأدوات بخلفية الكارت الغامقة والعنوان ذهبي — مفيش خلفية ذهبية كبيرة.
        bar.setBackgroundColor(Ui.CARD);
        int p = Ui.dp(this, 12);
        bar.setPadding(p, p, p, p);

        TextView back = Ui.text(this, "\u2192", 22f, Ui.PRIMARY, true);
        back.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 16), 0);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                goBack();
            }
        });

        TextView title = Ui.text(this, screenTitle(), 18f, Ui.PRIMARY, true);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        bar.addView(back);
        bar.addView(title);
        return bar;
    }

    protected int dp(float v) {
        return Ui.dp(this, v);
    }
}
