package com.store.iman;

import android.content.Intent;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * مشغل الدرس: يوتيوب مدمج جوه التطبيق.
 * لو الفيديو صاحبه قافل التضمين، زرار «افتح في يوتيوب» بيفتحه في تطبيق يوتيوب.
 * مفيش أي إعادة رفع ولا نسخ: العرض من مصدره.
 */
public class LecturesPlayerActivity extends BaseActivity {

    public static final String EXTRA_ID = "vid";
    public static final String EXTRA_TITLE = "title";
    public static final String EXTRA_SHEIKH = "sheikh";
    public static final String EXTRA_URL = "url";
    public static final String EXTRA_EMBED = "embed";

    private String videoId = "";
    private String watchUrl = "";
    private WebView web;

    @Override
    protected String screenTitle() {
        String t = getIntent().getStringExtra(EXTRA_TITLE);
        return t == null || t.isEmpty() ? "الدرس" : t;
    }

    @Override
    protected void build(LinearLayout body) {
        videoId = getIntent().getStringExtra(EXTRA_ID);
        if (videoId == null) videoId = "";
        watchUrl = getIntent().getStringExtra(EXTRA_URL);
        if (watchUrl == null || watchUrl.isEmpty()) {
            watchUrl = "https://www.youtube.com/watch?v=" + videoId;
        }

        String sheikh = getIntent().getStringExtra(EXTRA_SHEIKH);
        if (sheikh != null && !sheikh.isEmpty()) {
            TextView s = Ui.text(this, sheikh, 13f, Ui.MUTED, false);
            s.setPadding(0, 0, 0, dp(8));
            body.addView(s);
        }

        FrameLayout frame = new FrameLayout(this);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.round(getResources().getDisplayMetrics().widthPixels * 9f / 16f));
        frame.setLayoutParams(flp);
        frame.setBackgroundColor(0xFF000000);

        web = new WebView(this);
        web.setBackgroundColor(0xFF000000);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setMediaPlaybackRequiresUserGesture(false);
        web.getSettings().setDomStorageEnabled(true);
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient());
        frame.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        body.addView(frame);

        String html = "<!doctype html><html><head><meta name=viewport content='width=device-width,initial-scale=1'>"
                + "<style>html,body{margin:0;padding:0;background:#000;height:100%}"
                + "iframe{position:absolute;top:0;left:0;width:100%;height:100%;border:0}</style></head><body>"
                + "<iframe src='https://www.youtube.com/embed/" + videoId
                + "?autoplay=1&rel=0&playsinline=1' allow='autoplay; encrypted-media; picture-in-picture'"
                + " allowfullscreen></iframe></body></html>";
        web.loadDataWithBaseURL("https://www.youtube.com", html, "text/html", "utf-8", null);

        final LecturesDb db = new LecturesDb(this);
        // سجل المشاهدة: بيتسجل أول ما الدرس يتفتح.
        LecturesDb.Video me = db.byVid(videoId);
        final long id = me == null ? 0 : me.id;
        if (id > 0) {
            try { db.savePosition(id, 0); } catch (Throwable ignored) { }
        }

        final TextView fav = Ui.button(this, "");
        if (id > 0) {
            fav.setText(db.isFavorite(id) ? "شيل من المفضلة" : "أضف للمفضلة");
            fav.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    boolean on = !db.isFavorite(id);
                    db.addFavorite(id, on);
                    fav.setText(on ? "شيل من المفضلة" : "أضف للمفضلة");
                }
            });
            LinearLayout.LayoutParams flp2 = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            flp2.topMargin = dp(10);
            body.addView(fav, flp2);
        }

        TextView open = Ui.button(this, "افتح في يوتيوب");
        open.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(watchUrl)));
                } catch (Throwable ignored) { }
            }
        });
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        olp.topMargin = dp(12);
        body.addView(open, olp);

        TextView hint = Ui.text(this, "لو الفيديو مش بيشتغل هنا، صاحبه قافل التضمين — دوس الزرار فوق.",
                12f, Ui.MUTED, false);
        hint.setPadding(0, dp(8), 0, 0);
        body.addView(hint);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (web != null) {
            try { web.onPause(); } catch (Throwable ignored) { }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) {
            try { web.onResume(); } catch (Throwable ignored) { }
        }
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            try {
                web.loadUrl("about:blank");
                web.destroy();
            } catch (Throwable ignored) { }
            web = null;
        }
        super.onDestroy();
    }
}
