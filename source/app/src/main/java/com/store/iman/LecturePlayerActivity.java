package com.store.iman;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * مشغّل الدرس جوه التطبيق: مشغل يوتيوب الرسمي (iframe) في WebView.
 * لو صاحب الفيديو قافل التضمين، بنرجّع المستخدم ليوتيوب برّه بدل ما الشاشة تفضل سوداء.
 */
public class LecturePlayerActivity extends BaseActivity {

    static final String EXTRA_ID = "id";
    static final String EXTRA_TITLE = "title";
    static final String EXTRA_SHEIKH = "sheikh";
    static final String EXTRA_DATE = "date";

    private String videoId = "";
    private String title = "";
    private String sheikh = "";
    private String date = "";

    private WebView web;
    private TextView notice;
    private boolean fellBack;

    @Override
    protected String screenTitle() {
        return "الدرس";
    }

    @Override
    protected void build(LinearLayout body) {
        Intent in = getIntent();
        if (in != null) {
            videoId = nz(in.getStringExtra(EXTRA_ID));
            title = nz(in.getStringExtra(EXTRA_TITLE));
            sheikh = nz(in.getStringExtra(EXTRA_SHEIKH));
            date = nz(in.getStringExtra(EXTRA_DATE));
        }
        body.setBackgroundColor(0xFF0A2822);
        int pad = dp(14);
        body.setPadding(pad, dp(10), pad, dp(10));

        // عنوان الدرس والشيخ من الفيد نفسه
        LinearLayout head = Ui.card(this);
        TextView t = Ui.text(this, title.isEmpty() ? "درس" : title, 15f, 0xFFE5DFB6, true);
        head.addView(t);
        if (!sheikh.isEmpty()) {
            TextView s = Ui.text(this, sheikh, 12.5f, 0xFFE6C98C, true);
            s.setPadding(0, dp(5), 0, 0);
            head.addView(s);
        }
        if (!date.isEmpty()) {
            TextView d = Ui.text(this, date, 11.5f, Ui.MUTED, false);
            d.setPadding(0, dp(3), 0, 0);
            head.addView(d);
        }
        body.addView(head);

        // المشغل: مربع ١٦:٩ أسود زي أي مشغل فيديو
        FrameLayout box = new FrameLayout(this);
        box.setBackgroundColor(0xFF000000);
        int w = getResources().getDisplayMetrics().widthPixels - pad * 2;
        int h = Math.round(w * 9f / 16f);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, h);
        blp.topMargin = dp(12);
        box.setLayoutParams(blp);

        notice = Ui.text(this, "", 12f, 0xFF9FBDB4, false);
        notice.setGravity(Gravity.CENTER);
        box.addView(notice, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        web = new WebView(this);
        web.setBackgroundColor(0xFF000000);
        box.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        body.addView(box);

        setupWeb();

        TextView open = Ui.text(this, "فتح في يوتيوب", 13f, 0xFFE6C98C, true);
        open.setGravity(Gravity.CENTER);
        open.setBackground(Ui.bgStroke(Ui.CARD, 0x40D9BA74, 10f, this));
        open.setPadding(0, dp(11), 0, dp(11));
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        olp.topMargin = dp(12);
        open.setLayoutParams(olp);
        open.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                openOnYouTube();
            }
        });
        body.addView(open);

        load();
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    private void setupWeb() {
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        // يوتيوب بيرفض يشغّل التضمين لو الـreferer/الـorigin مش صح أو لو الـUA مش معروف
        s.setUserAgentString("Mozilla/5.0 (Linux; Android 13; Pixel 6) AppleWebKit/537.36 "
                + "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36");
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient());
        web.addJavascriptInterface(new Bridge(), "AndroidPlayer");
    }

    private final class Bridge {
        @JavascriptInterface
        public void onError(final int code) {
            runOnUiThread(new Runnable() {
                public void run() {
                    // ١٠٠/١٠١/١٥٠ = الفيديو مش موجود أو التضمين مقفول
                    if (code == 100 || code == 101 || code == 150) {
                        fallback();
                    }
                }
            });
        }

        @JavascriptInterface
        public void onReady() {
            runOnUiThread(new Runnable() {
                public void run() {
                    if (notice != null) notice.setVisibility(View.GONE);
                }
            });
        }
    }

    private void load() {
        if (videoId.isEmpty()) {
            if (notice != null) notice.setText("مفيش فيديو للدرس ده.");
            return;
        }
        String html = "<!doctype html><html><head><meta name=\"viewport\" "
                + "content=\"width=device-width,initial-scale=1\">"
                + "<style>html,body{margin:0;height:100%;background:#000;overflow:hidden}"
                + "#p{width:100%;height:100%}</style></head><body><div id=\"p\"></div>"
                + "<script src=\"https://www.youtube.com/iframe_api\"></script>"
                + "<script>var pl;function onYouTubeIframeAPIReady(){pl=new YT.Player('p',{"
                + "videoId:'" + videoId + "',playerVars:{autoplay:1,playsinline:1,rel:0,"
                + "modestbranding:1,origin:'https://www.youtube.com',enablejsapi:1},events:{onReady:function(){try{AndroidPlayer.onReady();}catch(e){}},"
                + "onError:function(e){try{AndroidPlayer.onError(e.data);}catch(x){}}}}});}</script>"
                + "</body></html>";
        java.util.HashMap<String, String> headers = new java.util.HashMap<String, String>();
        headers.put("Referer", "https://www.youtube.com/");
        web.loadDataWithBaseURL("https://www.youtube.com", html, "text/html", "UTF-8", null);
    }

    /** التضمين مقفول أو الفيديو مش متاح: بنفتحه في يوتيوب برّه، من غير ما الشاشة تتكسر. */
    private void fallback() {
        if (fellBack) return;
        fellBack = true;
        if (notice != null) {
            notice.setText("الفيديو ده مش بيسمح بالتشغيل جوه التطبيق — بنفتحه في يوتيوب.");
            notice.setVisibility(View.VISIBLE);
        }
        openOnYouTube();
    }

    private void openOnYouTube() {
        if (videoId.isEmpty()) return;
        try {
            Intent i = new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://www.youtube.com/watch?v=" + videoId));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (web != null) web.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.loadUrl("about:blank");
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }
}
