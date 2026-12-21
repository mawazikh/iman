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
        if (prefs.isHijriOnline() && !HijriDate.todayKey().equals(prefs.getHijriSyncDate())) {
            HijriSync.refresh(this, null);
        }
        Ui.init(prefs.isDarkMode());
        builtDark = prefs.isDarkMode();
        setTheme(prefs.isDarkMode()
                ? android.R.style.Theme_Material_NoActionBar
                : android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        root.addView(topBar());

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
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
        // لو المستخدم غيّر الوضع الليلي من شاشة تانية، الشاشة دي تتبني تاني بالوضع الجديد
        if (prefs != null && prefs.isDarkMode() != builtDark) recreate();
    }

    /** الشريط العلوي — الشاشات الجديدة بتعمل override لترويسة بزخرفة ذهبية. */
    protected View topBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Ui.PRIMARY);
        int p = Ui.dp(this, 12);
        bar.setPadding(p, p, p, p);

        TextView back = Ui.text(this, "\u2192", 22f, 0xFFFFFFFF, true);
        back.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 16), 0);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                goBack();
            }
        });

        TextView title = Ui.text(this, screenTitle(), 18f, 0xFFFFFFFF, true);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        bar.addView(back);
        bar.addView(title);
        return bar;
    }

    protected int dp(float v) {
        return Ui.dp(this, v);
    }
}
