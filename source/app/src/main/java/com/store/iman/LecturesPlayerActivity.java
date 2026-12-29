package com.store.iman;

import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.ValueCallback;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * مشغل الدرس: يوتيوب مدمج جوه التطبيق.
 *
 * المشغل بيفتح صفحة التضمين نفسها مباشرة (مش iframe جوه صفحة محلية)، وبيقدّم
 * User-Agent بتاع كروم عادي — الويب فيو الافتراضي بيبعت «; wv» في الـUA ويوتيوب
 * بيرد عليه بصفحة «الفيديو مش متاح» في فيديوهات كتير سليمة.
 * والشاشة الكاملة بتاعة يوتيوب متوصّلة بـonShowCustomView، فزرار التكبير بيشتغل
 * جوه التطبيق بدل ما يبقى ميت.
 */
public class LecturesPlayerActivity extends BaseActivity {

    public static final String EXTRA_ID = "vid";
    public static final String EXTRA_TITLE = "title";
    public static final String EXTRA_SHEIKH = "sheikh";
    public static final String EXTRA_URL = "url";

    /** UA كروم أندرويد عادي: من غير «; wv» اللي بيخلي يوتيوب يرفض التشغيل. */
    private static final String UA = "Mozilla/5.0 (Linux; Android 13; SM-G991B) AppleWebKit/537.36"
            + " (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36";

    private String videoId = "";
    private String watchUrl = "";
    private WebView web;
    private View topBarView;

    private LinearLayout bodyBox;
    private FrameLayout playerFrame;
    private String titleText = "";
    private FrameLayout fullHolder;
    /** وضع الشاشة الكاملة بتاعنا (مش بتاع يوتيوب): بالعرض + الفيديو على الشاشة كلها. */
    private boolean ourFullscreen;
    private ViewGroup frameParent;
    private ViewGroup.LayoutParams frameParams;
    private int frameIndex = -1;
    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;

    @Override
    protected String screenTitle() {
        String t = getIntent().getStringExtra(EXTRA_TITLE);
        return t == null || t.isEmpty() ? "الدرس" : t;
    }

    @Override
    protected void build(LinearLayout body) {
        bodyBox = body;
        videoId = getIntent().getStringExtra(EXTRA_ID);
        if (videoId == null) videoId = "";
        watchUrl = getIntent().getStringExtra(EXTRA_URL);
        if (watchUrl == null || watchUrl.isEmpty()) {
            watchUrl = "https://www.youtube.com/watch?v=" + videoId;
        }
        topBarView = topBarOf();

        String t = getIntent().getStringExtra(EXTRA_TITLE);
        titleText = t == null ? "" : t;
        String sheikh = getIntent().getStringExtra(EXTRA_SHEIKH);
        if (sheikh != null && !sheikh.isEmpty()) {
            TextView s = Ui.text(this, sheikh, 13f, Ui.MUTED, false);
            s.setPadding(0, 0, 0, dp(8));
            body.addView(s);
        }

        final FrameLayout frame = new FrameLayout(this);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                Math.round(getResources().getDisplayMetrics().widthPixels * 9f / 16f));
        frame.setLayoutParams(flp);
        playerFrame = frame;
        frame.setBackgroundColor(0xFF000000);

        web = new WebView(this);
        web.setBackgroundColor(0xFF000000);
        WebSettings st = web.getSettings();
        st.setJavaScriptEnabled(true);
        st.setDomStorageEnabled(true);
        st.setMediaPlaybackRequiresUserGesture(false);
        st.setUserAgentString(UA);
        st.setLoadWithOverviewMode(true);
        st.setUseWideViewPort(true);
        st.setSupportZoom(false);
        st.setBuiltInZoomControls(false);
        st.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        web.setFocusable(true);
        web.setFocusableInTouchMode(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView v, String url) {
                // يوتيوب بيسيب مستطيل أبيض «دوس للتشغيل» فوق المشغل لما مفيش لمسة
                // من المستخدم. بنضغطه برمجيًا بعد التحميل، فالمشغل بيشتغل لوحده.
                v.postDelayed(new Runnable() {
                    @Override public void run() {
                        if (web == null) return;
                        try {
                            web.requestFocusFromTouch();
                            web.evaluateJavascript(
                                    "(function(){var b=document.querySelector("
                                            + "'.ytp-large-play-button,.ytp-play-button');"
                                            + "if(b){b.click();return 'ok';}return 'no';})()", null);
                        } catch (Throwable ignored) { }
                    }
                }, 900);
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                enterFullscreen(view, callback);
            }

            @Override
            public void onHideCustomView() {
                exitFullscreen();
            }
        });
        frame.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        body.addView(frame);

        // صفحة التضمين نفسها محمّلة من youtube.com مباشرة (مفيش iframe ولا صفحة محلية).
        // سبب Error 153 المعروف: باراميتر origin مش مطابق لأصل الصفحة، أو غياب Referer.
        // إحنا مش بنستخدم JS API أصلاً، فشيلنا enablejsapi و origin، وبنبعت Referer
        // حقيقي على https — ده اللي بيخلي يوتيوب يقبل إعداد المشغل.
        String url = "https://www.youtube.com/embed/" + videoId
                + "?autoplay=1&playsinline=1&rel=0&modestbranding=1";
        java.util.Map<String, String> hdrs = new java.util.HashMap<String, String>();
        hdrs.put("Referer", "https://www.youtube.com/");
        web.loadUrl(url, hdrs);
        watchForEmbedError();

        final LecturesDb db = new LecturesDb(this);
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

        final TextView full = Ui.button(this, "شاشة كاملة");
        full.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                // مش بنضغط زرار يوتيوب: الوضع بتاعنا (عرض + الشاشة كلها) بيشتغل
                // على أي فيديو، حتى لو مشغل يوتيوب نفسه واقع.
                if (ourFullscreen) {
                    exitOurFullscreen();
                    full.setText("شاشة كاملة");
                } else {
                    enterOurFullscreen();
                    full.setText("إنهاء الشاشة الكاملة");
                }
            }
        });
        LinearLayout.LayoutParams fulp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fulp.topMargin = dp(12);
        body.addView(full, fulp);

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

        // السطر الرمادي تحت الأزرار اتشال بطلب المالك (4.22).
    }

    /**
     * صاحب الفيديو لو قافل التضمين، يوتيوب بيعرض مستطيل خطأ جوه المشغل.
     * بنبص عليه بعد التحميل: لو ظهر، المشغل بيتشال وبيظهر كارت فيه السبب وطريق يوتيوب.
     */
    /** اتجرّبت صفحة المشاهدة جوه التطبيق مرة واحدة ولا لأ (منع اللفّ في حلقة). */
    private boolean triedWatchPage;
    /** اتجرّب استخراج مسار البث مرة واحدة ولا لأ. */
    private boolean triedExtract;

    private void watchForEmbedError() {
        if (web == null) return;
        web.postDelayed(new Runnable() {
            @Override public void run() {
                if (web == null) return;
                try {
                    web.evaluateJavascript(
                            "(function(){var e=document.querySelector('.ytp-error');"
                                    + "var t=(document.body&&document.body.innerText)||'';"
                                    + "return (e||t.indexOf('Error 153')>=0)?'err':'';})()",
                            new ValueCallback<String>() {
                                @Override public void onReceiveValue(String v) {
                                    if (v != null && v.contains("err")) showEmbedCard();
                                }
                            });
                } catch (Throwable ignored) {
                }
            }
        }, 6000);
    }

    /**
     * مشغلنا: استخراج مسار البث من صفحة المشاهدة (NewPipeExtractor) وتشغيله
     * جوه التطبيق. الاستخراج على خيط لوحده لأنه بيقرا صفحة كاملة.
     * لو رجع null، بنكمّل لصفحة المشاهدة وبعدها الكارت.
     */
    private void extractAndPlay() {
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                final YouTubeStreams.Pick p = YouTubeStreams.pick(
                        LecturesPlayerActivity.this, videoId, YouTubeStreams.MAX_HEIGHT);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (p == null) {
                            showEmbedCard();
                            return;
                        }
                        playExtracted(p);
                    }
                });
            }
        }, "yt-extract");
        t.setDaemon(true);
        t.start();
    }

    /** التشغيل بمسار مستخرج: VideoView مكان المشغل، وبأي فشل بنرجع للكارت. */
    private void playExtracted(YouTubeStreams.Pick p) {
        try {
            if (web != null) {
                try { web.stopLoading(); } catch (Throwable ignored) { }
                web.setVisibility(View.GONE);
            }
            if (playerFrame == null || bodyBox == null) {
                showEmbedCard();
                return;
            }
            playerFrame.removeAllViews();
            playerFrame.setVisibility(View.VISIBLE);
            final android.widget.VideoView vv = new android.widget.VideoView(this);
            android.widget.MediaController mc = new android.widget.MediaController(this);
            mc.setAnchorView(vv);
            vv.setMediaController(mc);
            vv.setOnPreparedListener(new android.media.MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(android.media.MediaPlayer mp) {
                    try {
                        mp.setLooping(false);
                        vv.start();
                    } catch (Throwable ignored) { }
                }
            });
            vv.setOnErrorListener(new android.media.MediaPlayer.OnErrorListener() {
                @Override public boolean onError(android.media.MediaPlayer mp, int what, int extra) {
                    showEmbedCard();
                    return true;
                }
            });
            vv.setVideoURI(android.net.Uri.parse(p.url));
            playerFrame.addView(vv, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            vv.requestFocus();
        } catch (Throwable t) {
            showEmbedCard();
        }
    }

    /** رابط صفحة المشاهدة على يوتيوب للموبايل — بتشتغل جوه التطبيق حتى لو التضمين مقفول. */
    static String watchFallbackUrl(String videoId) {
        return "https://m.youtube.com/watch?v=" + videoId;
    }

    /**
     * الفيديو مش بيقبل التضمين: بدل ما نطلّعه برّه التطبيق على طول، بنجرّب الأول
     * صفحة المشاهدة على يوتيوب للموبايل جوه نفس المشغل — دي بتشتغل في الغالب حتى
     * مع الفيديوهات اللي قافلة التضمين. لو دي كمان فشلت، بيظهر الكارت.
     */
    void showEmbedCard() {
        if (bodyBox == null) return;
        // ١) مشغلنا الأول: نستخرج مسار البث من صفحة المشاهدة ونشغّله جوه التطبيق.
        if (!triedExtract && videoId != null && videoId.length() > 0) {
            triedExtract = true;
            extractAndPlay();
            return;
        }
        // ٢) بعد كده صفحة المشاهدة جوه نفس الـWebView، ٣) وآخر حل الكارت.
        if (!triedWatchPage && web != null && videoId != null && videoId.length() > 0) {
            triedWatchPage = true;
            try {
                web.setVisibility(View.VISIBLE);
                if (playerFrame != null) playerFrame.setVisibility(View.VISIBLE);
                web.loadUrl(watchFallbackUrl(videoId));
                watchForEmbedError();
                return;
            } catch (Throwable ignored) {
                // لو حتى إعادة التحميل فشلت، بنكمّل للكارت تحت.
            }
        }
        if (web != null) {
            try { web.stopLoading(); } catch (Throwable ignored) { }
            web.setVisibility(View.GONE);
        }
        if (playerFrame != null) playerFrame.setVisibility(View.GONE);
        LinearLayout card = Ui.card(this);
        card.addView(Ui.heading(this, "الفيديو مش بيقبل التشغيل جوه تطبيق تاني"));
        card.addView(Ui.note(this, titleText.isEmpty() ? "الدرس ده" : ("«" + titleText + "»")
                + " صاحبه قافل التضمين على يوتيوب، فمينفعش يتشغّل جوه التطبيق."));
        card.addView(Ui.note(this, "جرّبنا كمان نشغّله جوه التطبيق بصفحة المشاهدة، والفيديو رافض. "
                + "دوس «افتح في يوتيوب» تحت — هيفتح على مصدره بالظبط."));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        bodyBox.addView(card, Math.min(bodyBox.getChildCount(), 2), lp);
    }

    /** الشريط العلوي بتاع الشاشة (أول ابن في جذر BaseActivity) — بيتخفي في الشاشة الكاملة. */
    private View topBarOf() {
        ViewGroup content = (ViewGroup) findViewById(android.R.id.content);
        if (content == null || content.getChildCount() == 0) return null;
        View root = content.getChildAt(0);
        if (root instanceof ViewGroup && ((ViewGroup) root).getChildCount() > 0) {
            return ((ViewGroup) root).getChildAt(0);
        }
        return null;
    }

    /** الشاشة الكاملة: صفحة الفيديو بتتحط فوق كل حاجة، وأشرطة التطبيق والنظام بتختفي. */
    private void enterFullscreen(View view, WebChromeClient.CustomViewCallback callback) {
        if (fullHolder != null) {
            if (callback != null) callback.onCustomViewHidden();
            return;
        }
        customView = view;
        customCallback = callback;
        ViewGroup decor = (ViewGroup) getWindow().getDecorView();
        fullHolder = new FrameLayout(this);
        fullHolder.setBackgroundColor(Color.BLACK);
        fullHolder.addView(view, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        decor.addView(fullHolder, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (web != null) web.setVisibility(View.INVISIBLE);
        try {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        } catch (Throwable ignored) {
        }
        Fullscreen.setChrome(true, topBarView);
        setSystemBarsHidden(true);
    }

    /** الخروج من الشاشة الكاملة: كل حاجة بترجع زي ما كانت. */
    private void exitFullscreen() {
        if (fullHolder != null) {
            ViewGroup decor = (ViewGroup) getWindow().getDecorView();
            decor.removeView(fullHolder);
            fullHolder = null;
        }
        if (customView != null && customView.getParent() instanceof ViewGroup) {
            ((ViewGroup) customView.getParent()).removeView(customView);
        }
        customView = null;
        if (web != null) web.setVisibility(View.VISIBLE);
        Fullscreen.setChrome(false, topBarView);
        setSystemBarsHidden(false);
        if (customCallback != null) {
            customCallback.onCustomViewHidden();
            customCallback = null;
        }
        try {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        } catch (Throwable ignored) {
        }
    }

    /**
     * وضع الشاشة الكاملة بتاعنا: الشاشة تتقلب عرض تلقائيًا (مش المستخدم يقلب الجهاز)،
     * والفيديو ياخد الشاشة كلها (شريط الحالة والنافي جيشن مخفيين)، والخروج بيرجّع
     * portrait زي ما كان. الشغل هنا مش معتمد على مشغل يوتيوب — أي حاجة جوه الـframe
     * بتكبر، فبيشتغل حتى لو المشغل بتاع يوتيوب نفسه مش شغال.
     */
    private void enterOurFullscreen() {
        if (ourFullscreen || playerFrame == null) return;
        ourFullscreen = true;
        try {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        } catch (Throwable ignored) {
        }
        frameParent = (ViewGroup) playerFrame.getParent();
        frameParams = playerFrame.getLayoutParams();
        frameIndex = frameParent == null ? -1 : frameParent.indexOfChild(playerFrame);
        if (frameParent != null) frameParent.removeView(playerFrame);
        fullHolder = new FrameLayout(this);
        fullHolder.setBackgroundColor(Color.BLACK);
        fullHolder.addView(playerFrame, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        ((ViewGroup) getWindow().getDecorView()).addView(fullHolder, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        Fullscreen.setChrome(true, topBarView);
        setSystemBarsHidden(true);
    }

    private void exitOurFullscreen() {
        if (!ourFullscreen) return;
        ourFullscreen = false;
        if (fullHolder != null) {
            ((ViewGroup) getWindow().getDecorView()).removeView(fullHolder);
            fullHolder = null;
        }
        if (playerFrame != null && frameParent != null) {
            if (playerFrame.getParent() instanceof ViewGroup) {
                ((ViewGroup) playerFrame.getParent()).removeView(playerFrame);
            }
            if (frameIndex >= 0) frameParent.addView(playerFrame, frameIndex, frameParams);
            else frameParent.addView(playerFrame, frameParams);
        }
        Fullscreen.setChrome(false, topBarView);
        setSystemBarsHidden(false);
        try {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        } catch (Throwable ignored) {
        }
    }

    /** الرجوع: يخرج من الشاشة الكاملة الأول بدل ما يقفل الشاشة. */
    @Override
    public void onBackPressed() {
        if (ourFullscreen) {
            exitOurFullscreen();
            return;
        }
        if (fullHolder != null) {
            exitFullscreen();
            return;
        }
        super.onBackPressed();
    }

    private void setSystemBarsHidden(boolean hidden) {
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                WindowInsetsController c = getWindow().getInsetsController();
                if (c == null) return;
                if (hidden) {
                    c.hide(WindowInsets.Type.systemBars());
                    c.setSystemBarsBehavior(
                            WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                } else {
                    c.show(WindowInsets.Type.systemBars());
                }
            } else {
                View decor = getWindow().getDecorView();
                if (hidden) {
                    decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
                } else {
                    decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /** رجوع: لو إحنا في الشاشة الكاملة، الخروج منها الأول مش قفل الشاشة. */
    @Override
    protected void goBack() {
        if (customView != null || fullHolder != null) {
            exitFullscreen();
            return;
        }
        super.goBack();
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
        if (fullHolder != null) {
            try { exitFullscreen(); } catch (Throwable ignored) { }
        }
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
