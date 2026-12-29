package com.store.iman;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrix;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.util.Locale;

/** المصحف: ٦٠٤ صفحة جاهزة (مصحف المدينة) جوّه إطار زخرفي، مع وضع نهاري وليلي. */
public class MushafActivity extends Activity {

    public static final String EXTRA_PAGE = "page";
    /** فتح المصحف على الشاشة الكاملة («النص فقط») من أول لحظة — بيستخدمه قسم الأذكار. */
    public static final String EXTRA_FULLSCREEN = "fullscreen";
    /** آية مفتوحة من البحث: تتظلل في صفحتها لحد ما المستخدم يقلّب الصفحة. */
    public static final String EXTRA_AYAH_S = "ayah_s";
    public static final String EXTRA_AYAH_A = "ayah_a";
    /** نص البحث اللي اتفتحت الآية منه: بنظلل الكلمة دي بس. */
    public static final String EXTRA_SEARCH_TERM = "search_term";
    /** وضع المفسر: نفس الشاشة بالحرف، والضغط على آية بيفتح تفسيرها بدل ما يشغّل الصوت. */
    public static final String EXTRA_TAFSIR = "tafsir";
    /** نص الآية نفسه، عشان نعرف مكان الكلمة جوه السطر من غير ما نقرا المصحف كله. */
    public static final String EXTRA_SEARCH_TEXT = "search_text";
    public static final int PAGES = 604;
    /** حدود كتلة النص في طبعة المدينة الممتاز، نسب من ارتفاع الصفحة (مقاسة على الرندر 300dpi). */
    private static final float TOP_FRAC = 0.1642f;
    private static final float BOT_FRAC = 0.8874f;    static float topFrac() {
        return TOP_FRAC;
    }

    static float botFrac() {
        return BOT_FRAC;
    }

    private static final float LEFT_FRAC = 0.145f;
    private static final float RIGHT_FRAC = 0.855f;

    private Prefs prefs;
    private int page = 1;

    private String[] juzName = new String[PAGES + 1];
    private String[] surahName = new String[PAGES + 1];

    private PageView img;
    private TextView pageNo;
    /** اسم السورة والجزء فوق الإطار، ورقم الصفحة تحته — نص من التطبيق بدل بكسلات المطبوع. */
    private TextView hdrSurah, hdrJuz, hdrNum;
    /** شرايط الهامش في وضع «النص فقط»: اسم السورة يسار، الجزء يمين، ورقم الصفحة في النص تحت. */
    /** شرايط الهامش (اسم السورة/الجزء فوق، ورقم الصفحة تحت) — رسم مباشر على الكانفس. */
    private MarginLabelsView marginLabels;
    /** شرايط الهامش المقصوصة من صورة الصفحة (اسم السورة/الجزء/رقم الصفحة). */
    private MarginMarks.Marks marks;
    private int marksPage = -1;
    /** تحويل الصفحة الحالي (بكسل صفحة ← بكسل شاشة) عشان النص يتحط مكان المطبوع بالظبط. */
    private float pageScale = 0f, pageOffX = 0f, pageOffY = 0f;
    /** حالة كل عنصر مطبوع: ٠ = مفيش حبر (مكانه فاضي)، ١ = اتشال، ٢ = فيه حبر تابع للإطار فمش بنلمسه. */
    private final java.util.concurrent.ConcurrentHashMap<Integer, int[]> printedState =
            new java.util.concurrent.ConcurrentHashMap<Integer, int[]>();
    /** مكان كل عنصر مطبوع كنسب من الصفحة (يسار، فوق، يمين، تحت) — بيتقاس عليه النص والمسح. */
    private static final float[] BOX_S = {0.130f, 0.040f, 0.400f, 0.100f};
    private static final float[] BOX_J = {0.700f, 0.040f, 0.950f, 0.100f};
    private static final float[] BOX_N = {0.470f, 0.905f, 0.600f, 0.960f};
    /** لون الكتابة الذهبي. */
    private static final int GOLD_INK = 0xFFD9BA74;
    private View overlay;
    /** مستطيلات الآية من إحداثيات علامات الآيات (نِسَب من الصفحة)، ولو فاضية بنرجع لمستطيلات السطور. */
    private float[][] hlRects = new float[0][];
    /** آخر (صفحة، سورة، آية، صورة صفحة) اتطبّق عليها التظليل — عشان يتعاد لما الصورة توصل. */
    private int hlAppliedPage = -1, hlAppliedS = -1, hlAppliedA = -1;
    private Bitmap hlAppliedBmp;
    private View hlUnder;
    /** لون التظليل: أخضر أغمق من الصفحة. */
    private int hlColor = 0x3364C8AA;
    private int hlStroke = 0;
    /** عرض الحافة الناعمة بالبكسل (٠ = حافة حادة). */
    private int hlFeather = 3;
    private static org.json.JSONObject ayahRects;
    private int[] hlLines = new int[0];
    /** آية البحث اللي اتفتحت الصفحة عليها (٠ = مفيش). */
    private int markS, markA;
    /** كلمة البحث: بنظللها لوحدها بدل الآية كلها. null = مفيش بحث. */
    private String searchTerm;
    /** إحداثيات كلمات كل صفحة (تتحمّل مرة واحدة لكل صفحة). */
    private final java.util.HashMap<Integer, org.json.JSONObject> wordPages =
            new java.util.HashMap<Integer, org.json.JSONObject>();
    private String searchAyahText;
    private float[] searchWordRect;
    /** آخر مرة المستخدم قلّب بنفسه — بعدها ممنوع المشغّل يرجّع الصفحة. */
    private long manualFlipAt;
    private static JSONObject layoutPages;
    private TextView playBtn, playSurah, playReciter;
    private TextView indicator;

    // الصفحة الواحدة عند 1816×2609 بـRGB_565 ≈ 9.5 ميجا، فالكاش 3 صفحات ≈ 28 ميجا — مش 6.
    private boolean tafsirMode;
    private View pageView;
    private LinearLayout tafsirPanel;
    private TextView tafsirRef, tafsirSource;
    private TextView tafsirTitle, tafsirAyah, tafsirBody;
    private int tafsirS, tafsirA;

    private final LruCache<Integer, Bitmap> cache = new LruCache<Integer, Bitmap>(28 * 1024 * 1024) {
        @Override
        protected int sizeOf(Integer key, Bitmap b) {
            return b.getByteCount();
        }
    };
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle b) {
        prefs = new Prefs(this);
        HijriDate.init(this);
        // الشاشة غامقة زي باقي التطبيق، لكن الصفحة المطبوعة نفسها بتفضل فاتحة زي ما هي.
        Ui.init(true);
        setTheme(android.R.style.Theme_Material_NoActionBar);
        super.onCreate(b);
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        tafsirMode = getIntent().getBooleanExtra(EXTRA_TAFSIR, false);
        wantFullscreen = getIntent().getBooleanExtra(EXTRA_FULLSCREEN, false);
        page = getIntent().getIntExtra(EXTRA_PAGE, prefs.getMushafPage());
        if (page < 1) page = 1;
        if (page > PAGES) page = PAGES;
        markS = getIntent().getIntExtra(EXTRA_AYAH_S, 0);
        markA = getIntent().getIntExtra(EXTRA_AYAH_A, 0);
        searchTerm = getIntent().getStringExtra(EXTRA_SEARCH_TERM);
        searchAyahText = getIntent().getStringExtra(EXTRA_SEARCH_TEXT);
        if (searchTerm != null && searchTerm.trim().length() < 2) searchTerm = null;

        loadMeta();

        // الصفحة بتاخد الشاشة كلها، والأشرطة بتطفو فوقها شبه شفافة — عشان الإطار
        // يوصل لحرف الشاشة من فوق وتحت زي صورة المالك، من غير أي قص للصورة.
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xD91A4A40);   // شبه شفاف: الصفحة بتبان من وراه
        pageView = pageArea();
        // أي تغيّر في مقاس حاوية الصفحة (فتح/غلق لوحة التفسير، دوران الشاشة) بيعيد
        // حساب القص والمقياس على المقاس الجديد — من غير أي رقم ارتفاع مكتوب في الكود.
        pageView.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override public void onLayoutChange(View v, int l, int t, int r, int b,
                                                 int ol, int ot, int orr, int ob) {
                if ((r - l) != (orr - ol) || (b - t) != (ob - ot)) {
                    show(false);
                    applyPageCrop();
                    placePageNumber();
                }
            }
        });
        if (tafsirMode) {
            // وضع المفسر: تقسيم تصريحي بـweights — الصفحة فوق (وزن ١) والتفسير تحت
            // (وزن ثابت)، ومفيش أي حساب ارتفاع بالكود. النظام بيوزّع المساحة، فالصفحة
            // بتتوسّط وتظهر كاملة على أي جهاز، والمشغل مش موجود خالص في الوضع ده.
            LinearLayout split = new LinearLayout(this);
            split.setOrientation(LinearLayout.VERTICAL);
            root.addView(split, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            topBarView = topBar();
            split.addView(topBarView, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            split.addView(pageView, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            tafsirPanel = tafsirPanel();
            tafsirPanel.setVisibility(View.GONE);
            // المالك: «صغرت أوي كده ليه، التفسير كبرها شوية» — اللوحة بقت ~٣٨٪ والصفحة بتاخد الباقي
            split.addView(tafsirPanel, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 0.85f));
            // مفيش شريط مشغل خالص في وضع المفسر: مش بننشئه أصلًا، فمش بيتحسب في
            // ارتفاع الأشرطة ومش بيرجع يظهر مع تبديل الشاشة الكاملة.
            playerBarView = null;
            playBtn = playSurah = playReciter = null;
            // الشريط السفلي (تنقّل الصفحات) مش موجود في وضع المفسر: التنقّل بقى
            // «الآية السابقة/التالية» في اللوحة، ورقم الصفحة مطبوع في الصفحة نفسها.
            bottomBarView = bottomBar();
            bottomBarView.setVisibility(View.GONE);
            setContentView(root);
            show(false);
            refreshPlayer();
            // الصفحة بتتحسب تاني بعد ما الـlayout يوزّع المساحة بالـweights — من غير
            // أي رقم ارتفاع مكتوب في الكود.
            if (pageAreaView != null) pageAreaView.post(new Runnable() {
                @Override public void run() {
                    show(false);
                    applyPageCrop();
                    placePageNumber();
                }
            });
            ptick.post(prun);
            return;
        }
        root.addView(pageView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout chrome = new LinearLayout(this);
        chrome.setOrientation(LinearLayout.VERTICAL);
        topBarView = topBar();
        chrome.addView(topBarView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        View spacer = new View(this);
        chrome.addView(spacer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        playerBarView = playerBar();
        chrome.addView(playerBarView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        bottomBarView = bottomBar();
        chrome.addView(bottomBarView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(chrome, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);

        show(false);
        refreshPlayer();
        ptick.post(new Runnable() {
            @Override
            public void run() {
                placePageNumber();
            }
        });
        ptick.post(prun);
        if (wantFullscreen && pageAreaView != null) {
            pageAreaView.post(new Runnable() {
                @Override public void run() {
                    if (!chromeHidden) toggleChrome();
                }
            });
        }
    }

    private View topBar() {
        LinearLayout bar = Ui.row(this);
        bar.setBackgroundColor(0xD91A4A40);   // شبه شفاف: الصفحة بتبان من وراه
        bar.setPadding(dp(16), dp(10), dp(16), dp(10));

        TextView back = Ui.text(this, "‹ رجوع", 15f, Ui.PRIMARY, true);
        back.setSingleLine(true);
        back.setPadding(dp(6), 0, dp(6), 0);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        bar.addView(back);

        TextView title = Ui.text(this, tafsirMode ? "المصحف المفسر" : "المصحف", 16f, Ui.TEXT, true);
        title.setGravity(Gravity.CENTER);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bar.addView(title);

        // زرار الشاشة الكاملة: أيقونة ظاهرة بدل الإيماءة بس.
        android.widget.ImageView full = new android.widget.ImageView(this);
        full.setImageResource(R.drawable.ic_fullscreen);
        full.setColorFilter(Ui.PRIMARY);
        int fp = dp(6);
        full.setPadding(fp, fp, fp, fp);
        full.setContentDescription("شاشة كاملة");
        full.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleChrome();
            }
        });
        bar.addView(full);

        LinearLayout wrap = Ui.column(this);
        wrap.addView(bar);
        wrap.addView(Ui.divider(this));
        return wrap;
    }

    private FrameLayout pageAreaView;
    /** زرار الخروج من الشاشة الكاملة — بيظهر في الوضع الكامل بس. */
    private android.widget.ImageView fsExit;
    /** الأشرطة اللي بتختفي في وضع الشاشة الكاملة. */
    private View topBarView, playerBarView, bottomBarView;
    private boolean chromeHidden;
    /** اتطلب فتح الشاشة الكاملة من الإكسترا (قسم الأذكار بيفتح صفحة الملك كده). */
    private boolean wantFullscreen;

    /** للتستات: الشاشة الكاملة شغالة؟ */
    boolean chromeHiddenForTest() {
        return chromeHidden;
    }

    /** للتستات: وضع القص الحالي (٣ = النص فقط). */
    int fsModeForTest() {
        return fsMode;
    }

    /**
     * زرار الرجوع بتاع النظام: في الشاشة الكاملة بيرجّع الأشرطة الأول، مش بيقفل المصحف.
     * (كان قبل كده بينهي الشاشة كلها، فالمستخدم كان يقفل عليه في الوضع الكامل.)
     */
    @Override
    public void onBackPressed() {
        if (chromeHidden) {
            toggleChrome();
            return;
        }
        super.onBackPressed();
    }

    /**
     * ضغطة على الصفحة = شاشة كاملة (تخفي شريط فوق وشريطين تحت) وضغطة تانية ترجّعهم.
     * مقاس الخط ما بيتغيّرش: تكبير الصفحة معتمد على العرض بس، والعرض ثابت.
     */
    void toggleChrome() {
        chromeHidden = !chromeHidden;
        // الشاشة الكاملة = «النص فقط»: الفريم المطبوع بيتشال والنص بيملا الشاشة.
        // الرجوع من الشاشة الكاملة بيرجّع الصفحة بإطارها. القرار في مكان واحد:
        // نفس الزرار اللي بيدخل ويخرج، مفيش زرار جديد ومفيش إعداد.
        fsMode = chromeHidden ? 3 : 0;
        if (pageAreaView != null) {
            pageAreaView.setBackground(themeBg());
        }
        tintCache.evictAll();
        // القياسات (وقناع اسم السورة/الجزء) بتتعاد في وضع الشاشة الكاملة: الرتوش الدهبي
        // بتتقص في الوضع ده بس، فلو القناع اتخزن قبل التبديل بتفضل ظاهرة.
        prepCache.clear();
        Fullscreen.setChrome(chromeHidden, topBarView, playerBarView, bottomBarView);
        if (fsExit != null) fsExit.setVisibility(chromeHidden ? View.VISIBLE : View.GONE);
        if (pageAreaView != null) pageAreaView.post(new Runnable() {
            @Override
            public void run() {
                show(false);
                applyPageCrop();
                placePageNumber();
            }
        });
    }
    /** الطبقة اللي فيها صورة الصفحة + طبقة التظليل — بنكبّرها مع بعض عشان الإحداثيات تفضل صح. */
    private FrameLayout pageLayer;
    /** حدود القص الموحّدة لكل الصفحات: بيضاء بس، والعلامات برّاها بتفضل ظاهرة. */
    private static final float CROP_L = 0.045f, CROP_R = 0.955f, CROP_T = 0.045f, CROP_B = 0.943f;
    /** أعلى حد للقص: فوق الشريط المطبوع (الجزء/السورة) عشان يبان كامل. */
    private static final float HEADER_TOP = 0.042f;
    /** أول الصفحة من الشمال: بيدخل فيها هامش علامة الجزء/الحزب المطبوعة. */
    private static final float LEFT_MARGIN = 0.0f;
    /** مقاس صورة الصفحة الطبيعي (كل صفحات المصحف بنفس المقاس). */
    private static final float PAGE_W = 1816f, PAGE_H = 2609f;
    /** أقل حد سفلي للقص: آخر ٣٪ من الصفحة تفضل ظاهرة (رقم الصفحة المطبوع). */
    private static final float PAGE_BOTTOM_FLOOR = 0.97f;
    /** أمان سفلي نسبي بعد آخر حبر (٢٪ من الصفحة) — عشان الرقم ما يبقاش ملزوق في الحافة. */
    private static final float BOTTOM_SAFETY = 0.02f;
    /** هامش الشاشة الكاملة فوق وتحت (بالبكسل). */
    private static final int MTB = 20;
    /** هامش جانبي في الشاشة الكاملة (بالبكسل) — الصفحة في النص ومفيش حبر عند الحد. */
    private static final int SIDE = 29;
    /** عرض فن أوسع صفحة (بالبكسل من الصورة) — نسبة التحويل واحدة لكل الصفحات. */
    // أعرض صفحة مقيسة على كل الـ٦٠٤: الإطار ١٤٩٤ بكسل + علامة الهامش ١٤٦ = ١٦٤٠.
    // النسبة الثابتة بتتحدد من ده، فالخط والإطار بنفس المقاس على كل صفحة.
    private static final float REF_INK_W = 1652f;
    /** ارتفاع حبر الصفحة المرجعية — بيه بتتحسب نسبة التمدد العمودي. */
    private static final float REF_INK_H = 2312f;
    /** حدود الإطار المطبوع للصفحة المعروضة (من الصورة نفسها)، أو null = الافتراضي. */
    private float[] inkBox;
    /** نسخة الصفحة بعد تلوين الهامش الأبيض بلون خلفية التطبيق (نسخة لكل صفحة). */
    // صور الصفحات الملوّنة كبيرة (١٩ ميجا للصفحة ARGB_8888)، فالكاش لازم يكون محدود
    // وإلا الذاكرة تكبر مع كل صفحة تتفتح. حد ٤٠ ميجا = صفحتين تقريبًا.
    private final LruCache<Integer, Bitmap> tintCache = new LruCache<Integer, Bitmap>(40 * 1024 * 1024) {
        @Override
        protected int sizeOf(Integer key, Bitmap b) {
            return b == null ? 0 : b.getByteCount();
        }
    };
    /** أعلى صف فيه حبر في الشريط المطبوع (نسبة من ارتفاع الصورة)، مقيس من الصورة نفسها. */
    private float headerTop = 0f;
    /** آخر صف فيه حبر تحت الإطار (رقم الصفحة المطبوع)، مقيس من الصورة. */
    private float footerBottom = 0f;
    /** حدود الحبر الفعلية في الصفحة (يسار/فوق/يمين/تحت) كنسب من الصورة. */
    private float[] inkBounds;
    /** حرفي الإطار المزخرف (يسار/يمين) كنسب من العرض — بيتقاسوا من الصورة نفسها. */
    private float[] frameSides;
    /** حرفا الإطار الذهبي الفعلي (نسب من العرض) — التكبير بيتحسب عليهم. */
    private float[] goldSides;
    /** وضع الشاشة الكاملة: ٠ = نسبة موحّدة لكل الصفحات، ١ = أقصى عرض بهامش جانبي، ٢ = ملء الإطار الداخلي. */
    private int fsMode = 0;
    /** الهامش الجانبي في الوضع ١ (بالبكسل). */
    private int fsMargin = 20;
    /** حدّي الإطار الداخلي (نسب من العرض) — الشريط المزخرف الجانبي كله برّه الاتنين. */
    private float[] innerSides;
    /** منطقة النص المقاسة من الصورة (للنص فقط) — كاش لكل صفحة. */
    private final java.util.HashMap<Integer, float[]> textBoxCache = new java.util.HashMap<>();
    /** لون ورق كل صفحة زي ما بيترسم (بيتحسب مرة واحدة للصفحة). */
    private final java.util.HashMap<Integer, Integer> paperCache = new java.util.HashMap<>();
    private final java.util.HashMap<Integer, float[]> innerSideCache = new java.util.HashMap<>();
    private final java.util.HashMap<Integer, float[]> frameSideCache = new java.util.HashMap<Integer, float[]>();
    /** إزاحة الصورة جوه الحاوية (قبل التكبير) ومقاس الحاوية — لتحويل اللمس. */
    private float cropOffX, cropOffY;
    private int cropW, cropH;
    /** الصفحة اللي اتقاست منها inkBounds — لو اختلفت عن المعروضة بنعيد القياس. */
    private int inkBoundsPage = -1;
    /** مقاس الصندوق المعروض فعلاً (بالبكسل) — بيتقرأ في اختبارات القياس. */
    private int shownBoxW, shownBoxH;
    /** شريط علامة الجزء/الحزب في الهامش. */
    private ImageView marginImg;
    /** صورة العلامة لكل صفحة (قصاصة صغيرة من الصفحة نفسها). */
    private final java.util.HashMap<Integer, Bitmap> marginBits = new java.util.HashMap<Integer, Bitmap>();
    /** كل صفحة قيست مرة واحدة. */
    private final java.util.HashMap<Integer, float[]> inkBoxes = new java.util.HashMap<Integer, float[]>();
    private boolean keepPlayingOnLeave = false;

    /** ثيم المصحف الذهبي: خلفية الصفحة نفس تدرّج بطاقات الأقسام. */
    static final boolean GOLD_THEME = true;
    private android.graphics.drawable.GradientDrawable themeBg() {
        // لون واحد مسطّح #1A4A40 — كان تدرّج من 0xFF1B4B41 لـ0xFF10302A والعميل رفضه
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(0xFF1A4A40);
        return g;
    }

    private View pageArea() {
        FrameLayout outer = new FrameLayout(this);
        pageAreaView = outer;
        outer.setBackground(themeBg());

        // شريط ضيق على الشمال لعلامة الجزء/الحزب: الصفحة نفسها بتتقص على إطار النص
        // (عشان الخط يبقى كبير وموحّد)، والعلامة بتتعرض هنا من نفس الصورة.
        marginImg = new ImageView(this);
        marginImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
        marginImg.setPadding(dp(3), dp(6), dp(3), dp(6));
        marginImg.setVisibility(View.GONE);
        FrameLayout.LayoutParams mlp = new FrameLayout.LayoutParams(
                dp(58), ViewGroup.LayoutParams.MATCH_PARENT);
        mlp.topMargin = dp(26);
        mlp.bottomMargin = dp(26);
        mlp.gravity = Gravity.LEFT | Gravity.CENTER_VERTICAL;
        outer.addView(marginImg, mlp);

        pageLayer = new FrameLayout(this);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        plp.leftMargin = 0;         // علامة الجزء/الحزب بقت جوه الصفحة نفسها
        plp.topMargin = 0;
        plp.bottomMargin = 0;
        outer.addView(pageLayer, plp);

        // زرار خروج من الشاشة الكاملة: الشريط اللي فيه زرار التبديل بيختفي في الوضع الكامل،
        // فمن غير الزرار ده المستخدم يقفل عليه. بيظهر في الوضع الكامل بس.
        fsExit = new android.widget.ImageView(this);
        fsExit.setImageResource(R.drawable.ic_fullscreen);
        fsExit.setColorFilter(0xFFD9BA74);
        int fsp = dp(8);
        fsExit.setPadding(fsp, fsp, fsp, fsp);
        fsExit.setContentDescription("خروج من الشاشة الكاملة");
        // خلفية داكنة مدورة: الأيقونة لوحدها كانت بتدوب في نص الصفحة المطبوع فوق.
        fsExit.setBackground(Ui.bg(0xE60E2A24, 18f, this));
        fsExit.setVisibility(View.GONE);
        fsExit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (chromeHidden) toggleChrome();
            }
        });
        FrameLayout.LayoutParams fsLp = new FrameLayout.LayoutParams(dp(38), dp(38),
                Gravity.BOTTOM | Gravity.LEFT);
        fsLp.leftMargin = dp(10);
        fsLp.bottomMargin = dp(10);
        outer.addView(fsExit, fsLp);
        outer.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                applyPageCrop();
            }
        });

        // التظليل مكوّن واحد مشترك مع شاشة التفسير (AyahHighlight).
        hlUnder = new AyahHighlight(this);
        pageLayer.addView(hlUnder, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        img = new PageView(this);
        pageLayer.addView(img, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        // التظليل لازم يترسم فوق صورة الصفحة، مش تحتها. كان مضاف قبل img، فورقة
        // الصفحة المعتمة كانت بتغطيه ويفضل منه بس اللي بيبان من الفراغات —
        // وده اللي كان بيخلي التظليل «بلوك صغير» على سطر واحد بدل الآية كلها.
        if (hlUnder != null) pageLayer.bringChildToFront(hlUnder);

        overlay = new View(this) {
            private final Paint paint = new Paint();

            @Override
            protected void onDraw(Canvas c) {
                if (hlLines.length == 0 && hlRects.length == 0) return;
                if (hlUnder != null) return;
                // multiply: الورق الأبيض ياخد لون التظليل والحبر الغامق يفضل غامق.
                // alpha عادي كان بيبهت الحروف ويلوّنها مع الورق.
                paint.setStyle(Paint.Style.FILL);
                paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.LIGHTEN));
                paint.setColor(0xFF3A6B5F);
                int w = getWidth(), h = getHeight();
                if (hlRects.length > 0) {
                    for (float[] r : hlRects) {
                        c.drawRect(r[0] * w, r[1] * h, r[2] * w, r[3] * h, paint);
                    }
                    return;
                }
                // احتياطي أخير لو الآية ملهاش مستطيلات: شريط السطر من شبكة الـ15 سطر.
                float top0 = TOP_FRAC * h, span = (BOT_FRAC - TOP_FRAC) * h / 15f;
                for (int ln : hlLines) {
                    float t = top0 + ln * span, b = t + span;
                    c.drawRect(w * LEFT_FRAC, t + span * 0.06f, w * RIGHT_FRAC, b - span * 0.02f, paint);
                }
            }
        };
        overlay.setClickable(false);
        pageLayer.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // الترويسة والرقم: نص حقيقي بالخط العربي بتاع التطبيق، بنفس مكان المطبوع.
        hdrSurah = headerText();
        hdrJuz = headerText();
        hdrNum = headerText();
        pageLayer.addView(hdrSurah, new FrameLayout.LayoutParams(0, 0));
        pageLayer.addView(hdrJuz, new FrameLayout.LayoutParams(0, 0));
        pageLayer.addView(hdrNum, new FrameLayout.LayoutParams(0, 0));

        int pad = dp(18);
        pageNo = Ui.text(this, "", 12f, 0xFF8A7343, true);
        pageNo.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams pn = new FrameLayout.LayoutParams(
                dp(34), dp(34), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        pn.setMargins(0, 0, 0, dp(2));
        outer.addView(pageNo, pn);

        final GestureDetector gd = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }

            @Override
            public boolean onSingleTapUp(MotionEvent e) {
                // دوس على آية = شغّل منها هي بالظبط.
                // الدوس بيحصل على الشاشة المقصوصة، فبنرجّعه لإحداثيات الصفحة الأصلية.
                float lx = (e.getX() - pageLayer.getLeft()) - cropOffX;
                float ly = (e.getY() - pageLayer.getTop()) - cropOffY;
                float x = lx / Math.max(1, cropW);
                float y = ly / Math.max(1, cropH);
                int[] hit = ayahAt(x, y);
                if (hit == null) {
                    // في وضع المفسر والصفحة مصغّرة: دوسة على الجزء العلوي ترجّع الصفحة لحجمها.
                    if (tafsirMode && tafsirPanel != null && tafsirPanel.getVisibility() == View.VISIBLE) {
                        hideTafsir();
                        return true;
                    }
                    // مفيش آية تحت الإصبع: ضغطة = شاشة كاملة / رجوع.
                    toggleChrome();
                    return true;
                }
                if (tafsirMode) {
                    showTafsir(hit[0], hit[1]);
                } else {
                    playFrom(hit[0], hit[1]);
                }
                return true;
            }

            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 == null || e2 == null) return false;
                float dx = e2.getX() - e1.getX();
                float dy = e2.getY() - e1.getY();
                if (Math.abs(dx) < dp(40) || Math.abs(dx) < Math.abs(dy)) return false;
                if (dx > 0) next(); else prev();
                return true;
            }
        });
        outer.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                gd.onTouchEvent(e);
                return true;
            }
        });
        return outer;
    }

    /** لوحة التفسير: بتفتح فوق شريط المشغّل، ونفس الصفحة تفضل زي ما هي تحتها. */
    private LinearLayout tafsirPanel() {
        LinearLayout wrap = Ui.column(this);
        wrap.setBackgroundColor(0xFF104034);
        wrap.setPadding(dp(16), dp(8), dp(16), dp(8));

        // السطر الأول: اسم التفسير على اليمين، ومرجع الآية و× على الشمال (زي المرجع).
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        tafsirTitle = Ui.text(this, "تفسير السعدي", 15f, Ui.PRIMARY, true);
        tafsirTitle.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(tafsirTitle);
        tafsirRef = Ui.text(this, "", 13f, Ui.PRIMARY, false);
        tafsirRef.setTextDirection(View.TEXT_DIRECTION_RTL);
        head.addView(tafsirRef);
        TextView close = Ui.text(this, "  ×", 20f, Ui.PRIMARY, true);
        close.setPadding(dp(10), 0, 0, 0);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { hideTafsir(); }
        });
        head.addView(close);
        // كل محتوى اللوحة (العنوان والآية والنص والمصدر) جوه سكرول واحد،
        // والزرارين بس مثبتين تحت. كده اللوحة بتتسكرول فعلًا مهما كان طول التفسير
        // أو حجم الخط، ومفيش نص بيتراكب مع سطر المصدر لما المساحة تقل.
        LinearLayout inner = Ui.column(this);
        inner.addView(head);

        // نص الآية المختارة، وبعده خط فاصل، وبعده التفسير.
        tafsirAyah = Ui.text(this, "", 16f, Ui.TEXT, true);
        tafsirAyah.setLineSpacing(dp(6), 1.05f);
        tafsirAyah.setPadding(0, dp(8), 0, dp(8));
        inner.addView(tafsirAyah);
        inner.addView(Ui.divider(this));

        tafsirBody = Ui.text(this, "", 17f, Ui.TEXT, false);
        tafsirBody.setLineSpacing(dp(7), 1.05f);
        tafsirBody.setPadding(0, dp(10), 0, dp(6));
        inner.addView(tafsirBody);

        tafsirSource = Ui.text(this, "تفسير السعدي — تيسير الكريم الرحمن في تفسير كلام المنان",
                12f, Ui.MUTED, false);
        tafsirSource.setPadding(0, 0, 0, dp(8));
        inner.addView(tafsirSource);

        android.widget.ScrollView sc = new android.widget.ScrollView(this);
        sc.setVerticalScrollBarEnabled(false);
        sc.setFillViewport(true);
        sc.addView(inner, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sc.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        wrap.addView(sc);

        // زرارين بعرض متساوي: الآية السابقة / الآية التالية.
        LinearLayout btns = Ui.row(this);
        TextView prev = stepButton("الآية السابقة");
        prev.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { goAyah(-1); }
        });
        TextView next = stepButton("الآية التالية");
        next.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { goAyah(1); }
        });
        btns.addView(prev, new LinearLayout.LayoutParams(0, dp(44), 1f));
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, dp(44), 1f);
        lp2.leftMargin = dp(10);
        btns.addView(next, lp2);
        wrap.addView(btns);
        return wrap;
    }

    /** زرار خطوة بعرض متساوي، بإطار دهبي زي باقي أزرار التطبيق. */
    private TextView stepButton(String label) {
        TextView b = Ui.text(this, label, 14f, Ui.PRIMARY, true);
        b.setGravity(Gravity.CENTER);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(10));
        g.setColor(0x00000000);
        g.setStroke(Math.max(1, dp(1)), 0xFFD9BA74);
        b.setBackground(g);
        return b;
    }

    /**
     * التنقل بين الآيات من لوحة التفسير. آخر آية في الصفحة → الصفحة تتقلب
     * وتفتح تفسير أول آية في الصفحة الجديدة. مفيش طريق مسدود في آخر الصفحة.
     */
    private void goAyah(int d) {
        if (tafsirS <= 0) return;
        QuranData qd = QuranData.get();
        int s = tafsirS, a = tafsirA + d;
        int count = 0;
        if (qd != null && qd.isLoaded() && qd.surah(s) != null) count = qd.surah(s).count;
        if (count > 0 && a > count) {
            s++;
            a = 1;
            if (s > 114) return;
        } else if (a < 1) {
            s--;
            if (s < 1) return;
            QuranData.Surah prevS = qd != null && qd.isLoaded() ? qd.surah(s) : null;
            a = prevS != null && prevS.count > 0 ? prevS.count : 1;
        }
        int p = pageForAyah(s, a);
        if (p > 0 && p != page) {
            page = p;
            goTo(p, d > 0);
        }
        showTafsir(s, a);
    }

    /** قفل التفسير: الصفحة ترجع لحجمها الكامل. */
    private void hideTafsir() {
        if (tafsirPanel != null) tafsirPanel.setVisibility(View.GONE);
        markS = 0;
        markA = 0;
        updateHighlight();
        if (pageView != null && pageView.getLayoutParams() instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams vlp = (FrameLayout.LayoutParams) pageView.getLayoutParams();
            vlp.height = ViewGroup.LayoutParams.MATCH_PARENT;
            pageView.setLayoutParams(vlp);
        }
        if (pageAreaView != null) pageAreaView.post(new Runnable() {
            @Override public void run() {
                show(false);
                applyPageCrop();
                placePageNumber();
            }
        });
    }

    /** الضغط على آية في وضع المفسر: نفتح تفسيرها في نفس الشاشة. */
    private void showTafsir(int s, int a) {
        if (tafsirPanel == null) return;
        String name = TafsirData.surahName(this, s);
        tafsirTitle.setText("تفسير السعدي");
        if (tafsirRef != null) tafsirRef.setText(Text.ar(name + " " + a));
        org.json.JSONObject o = TafsirData.of(this, s, a);
        if (o == null) {
            tafsirAyah.setText("");
            tafsirBody.setText("التفسير غير متوفر لهذه الآية في هذه النسخة.");
        } else {
            tafsirAyah.setText(o.optString("text"));
            String t = o.optString("tafsir");
            tafsirBody.setText(t == null || t.trim().isEmpty()
                    ? "التفسير غير متوفر لهذه الآية في هذه النسخة." : t);
        }
        // التقسيم في الـlayout نفسه (weights) — هنا بس بنظهر اللوحة ونعيد القص.
        tafsirPanel.setVisibility(View.VISIBLE);
        if (pageAreaView != null) {
            pageAreaView.requestLayout();
            pageAreaView.postDelayed(new Runnable() {
                @Override public void run() {
                    show(false);
                    applyPageCrop();
                    placePageNumber();
                }
            }, 60);
        }
        tafsirS = s;
        tafsirA = a;
        // التظليل يفضل على الآية المختارة.
        markS = s;
        markA = a;
        updateHighlight();
        if (chromeHidden) toggleChrome();
    }

    private View playerBar() {
        LinearLayout wrap = Ui.column(this);
        wrap.setBackgroundColor(0xD91A4A40);   // شبه شفاف: الصفحة بتبان من وراه
        wrap.addView(Ui.divider(this));

        LinearLayout bar = Ui.row(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(12), dp(8), dp(12), dp(8));

        LinearLayout col = Ui.column(this);
        col.setPadding(dp(10), 0, dp(10), 0);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        playSurah = Ui.text(this, "", 13f, Ui.TEXT, true);
        playReciter = Ui.text(this, "", 12f, Ui.PRIMARY, true);
        col.addView(playSurah);
        col.addView(playReciter);
        // القارئ بيتغيّر من هنا: القائمة مفلترة على اللي عندهم المصحف كامل آية بآية
        col.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                keepPlayingOnLeave = true;
                Intent i = new Intent(MushafActivity.this, RecitersActivity.class);
                i.putExtra(RecitersActivity.EXTRA_ONLY_FULL, true);
                startActivity(i);
            }
        });
        bar.addView(col);

        // زرار التحكم الوحيد في الشريط: «▶» وهو واقف، «❚❚» وهو شغّال.
        // دوسة توقف مؤقت (بيفضل على نفس الآية)، ودوسة تكمّل من نفس الآية.
        // الرمز جوّه الزر بقى أكبر (٢٤ بدل ١٨) والحشو قل عشان الرمز ياخد مساحته،
        // والزر نفسه زي ما هو.
        playBtn = Ui.text(this, "▶", 24f, Ui.PRIMARY, true);
        playBtn.setGravity(Gravity.CENTER);
        playBtn.setPadding(dp(8), dp(4), dp(6), dp(4));
        playBtn.setContentDescription("تشغيل أو إيقاف التلاوة");
        playBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (QuranPlaybackService.active) {
                    QuranPlaybackService.toggle(MushafActivity.this);
                } else {
                    // البداية من الآية اللي واقف عليها في الصفحة (أو أول آية فيها)،
                    // مش من أول السورة وليس من الفاتحة.
                    int[] a = ayahOnPageToStart();
                    playFrom(a[0], a[1]);
                }
                refreshPlayer();
            }
        });
        bar.addView(playBtn);


        wrap.addView(bar);
        return wrap;
    }

    /**
     * صفحة المصحف بترسم بمصفوفة على Canvas: مفيش layout params ولا هوامش سالبة ولا
     * أب بيقصّ عرض الابن. التحويل من بكسلات الصورة لإحداثيات الشاشة بيتم هنا وبس،
     * فحدود الحبر بتوصل لحد الشاشة بالظبط ومفيش أي حبر بيتقص.
     */
    static class PageView extends View {
        private Bitmap page;
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        private final Matrix matrix = new Matrix();
        private float sx = 1f, sy = 1f, tx = 0f, ty = 0f;

        PageView(Context c) { super(c); }

        void setPage(Bitmap b) { page = b; invalidate(); }

        Bitmap getPage() { return page; }

        void setColorFilterOf(ColorFilter cf) { paint.setColorFilter(cf); invalidate(); }

        void setTransform(float sx, float sy, float tx, float ty) {
            this.sx = sx; this.sy = sy; this.tx = tx; this.ty = ty;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            if (page == null) return;
            matrix.setScale(sx, sy);
            matrix.postTranslate(tx, ty);
            c.drawBitmap(page, matrix, paint);
        }
    }

    /**
     * عرض الصفحة كاملة (الهامش وعلامة الجزء/الحزب باينة) بمقاس واحد على كل الصفحات.
     * كل صور المصحف بنفس الأبعاد (1816×2609)، فتكبير واحد للعرض معناه إن حجم الخط واحد
     * على كل صفحة، وإن الصفحات اللي فيها كارتوش بيبان هامشها أوسع شوية — وده مقبول.
     * من غير أي قص على إطار النص، عشان العلامات ما تتقصّش.
     */
    /** حماية من إعادة الدخول: setLayoutParams بيعمل layout جديد بينادي نفس الدالة تاني. */
    private boolean inPageCrop = false;

    private void applyPageCrop() {
        if (pageLayer == null || pageAreaView == null) return;
        if (inPageCrop) return;
        inPageCrop = true;
        try {
            applyPageCropInner();
        } finally {
            inPageCrop = false;
        }
    }

    private void applyPageCropInner() {
        if (pageLayer == null || pageAreaView == null) return;
        int w = pageAreaView.getWidth(), h = pageAreaView.getHeight();
        if (w <= 0 || h <= 0) return;
        // حدود الحبر لازم تكون مقاسة من نفس الصورة اللي بتترسم. لو اتقاست من صفحة
        // تانية (تحميل مسبق/تنقّل) القص بيطلع مزحوزف: حبر بيتقص من ناحية وفاضي من التانية.
        if (inkBoundsPage != page) {
            Bitmap cur = tintCache.get(page);
            if (cur == null) cur = cache.get(page);
            if (cur == null && img != null) cur = img.getPage();   // اللي بيترسم فعلًا
            if (cur != null) {
                inkBounds = measureInkBounds(cur);
                innerSides = measureInnerSides(page, cur);
                goldSides = measureGoldSides(page, cur);
                inkBoundsPage = page;
            }
        }
        // مفيش قص أفقي خالص: عرض الصورة كامل زي ما هو، فمستحيل يتقطع أي حاجة
        // من الشمال أو اليمين (الشريط المطبوع وعلامة الجزء/الحزب بيبانوا كاملين).
        // حدود القص = آخر بكسل حبر في كل اتجاه + هامش ٣ بكسل بس (مفيش هامش زيادة
        // حوالين الشريط المطبوع ولا علامة الجزء/الحزب ولا رقم الصفحة).
        final float padInk = 3f;
        float l = 0f, r = 1f, t = CROP_T, b = Math.min(1f, CROP_B + 0.02f);
        if (inkBounds != null) {
            l = Math.max(0f, inkBounds[0] - padInk / PAGE_W);
            t = Math.max(0f, inkBounds[1] - padInk / PAGE_H);
            r = Math.min(1f, inkBounds[2] + padInk / PAGE_W);
            b = Math.min(1f, inkBounds[3] + padInk / PAGE_H);
        } else if (inkBox != null) {
            // القص على حد الإطار المزخرف الخارجي (يمين وتحت)، والشمال بيدخل فيه
            // هامش علامة الجزء/الحزب، وفوق بيدخل الشريط المطبوع.
            r = Math.min(1f, inkBox[2] + 0.004f);
            t = inkBox[1];
            b = Math.min(1f, inkBox[3] + 0.004f);
            if (inkBounds == null && footerBottom > b) b = Math.min(1f, footerBottom);
        }
        // حد القص الأعلى: بنقيس أعلى صف فيه حبر في الشريط المطبوع كله (شمال ويمين)
        // من الصورة نفسها، ونبدأ قبله بـ١٤ بكسل — مش بنفترض رقم ثابت.
        // أمان بس: لو الشريط المطبوع فوق حدود الحبر (يعني القياس فوّته)، نبدأ من فوقه بـ٣ بكسل.
        if (headerTop > 0f) {
            float headerInkTop = headerTop + 14f / PAGE_H;   // أعلى بكسل حبر في الشريط
            if (headerInkTop < t) t = Math.max(0f, headerInkTop - padInk / PAGE_H);
        }
        if (footerBottom > 0f) {
            float footerInkBottom = footerBottom - 110f / PAGE_H;   // آخر بكسل حبر تحت
            if (footerInkBottom > b) b = Math.min(1f, footerInkBottom + padInk / PAGE_H);
        }
        if (inkBounds == null) t = Math.min(t, HEADER_TOP);
        // الشاشة الكاملة: القص = حدود الحبر بالظبط (من غير أي هامش زيادة)، والصفحة
        // بتتمدد على عرض الشاشة كله، والطول ناقص MTB فوق وتحت. النتيجة: bbox
        // المحتوى x من 0 لـ(w-1) وy من MTB لـ(h-MTB-1) بالظبط، ومن غير أي قص للحبر.
        if (chromeHidden && inkBounds != null) {
            // هامش أمان ٦ بكسل من كل ناحية: أي خط إطار باهت أو رفيع يفضل جوه القص.
            final float SAFE = 6f;
            l = Math.max(0f, inkBounds[0] - SAFE / PAGE_W);
            t = Math.max(0f, inkBounds[1] - SAFE / PAGE_H);
            r = Math.min(1f, inkBounds[2] + SAFE / PAGE_W);
            b = Math.min(1f, inkBounds[3] + SAFE / PAGE_H);
        }
        // رقم الصفحة المطبوع تحت الإطار صغير وباهت (سطر واحد وسط الصفحة)، فعتبة الحبر
        // ممكن توقّف عنده بالظبط أو قبله فيطلع مقطوع. بنضمن إن آخر ٣٪ من الصفحة
        // داخلين في القص دايماً — أمان سفلي ثابت مش معتمد على الحبر بس.
        float inkB = b;
        b = Math.max(b, Math.min(1f, Math.max(inkB + BOTTOM_SAFETY, PAGE_BOTTOM_FLOOR)));
        int pad = chromeHidden ? 0 : dp(8);
        // الوضع العادي: هامش فوق وتحت ١٠dp بس — الصفحة تاخد أكبر حجم ممكن من غير ما
        // تعدّي عرض الشاشة، والفراغ الزيادة يتشال بدل ما يتحط فوق وتحت.
        int padV = chromeHidden ? MTB : dp(4);
        // تحجيم موحّد على العرض (مفيش قص خالص). في الشاشة الكاملة بنمدّد الصورة
        // عموديًا لحد ما يفضل هامش MTB بكسل فوق وتحت — النسبة بتتحسب من مقاس الشاشة.
        float s = Math.min((w - 2 * pad) / Math.max(0.05f, (r - l) * PAGE_W),
                           (h - 2 * pad) / Math.max(0.05f, (b - t) * PAGE_H));
        // الشاشة الكاملة: الصفحة بتتحط في النص بهامش جانبي SIDE بكسل من كل ناحية
        // (مفيش أي حبر عند حد الشاشة).
        // نسبة تحويل واحدة لكل الـ٦٠٤ صفحة، متحددة من أعرض صفحة (REF_INK_W) — حجم الخط
        // ثابت على كل الصفحات. الصفحات الأضيق بتطلع أضيق من الشاشة والفراغ حوالينها كريمي.
        int fullH = h - 2 * padV;
        if (chromeHidden) {
            float[] box = null;
            if (fsMode == 3) {
                // «النص فقط»: القص على منطقة النص المقاسة من الصورة — الإطار المطبوع كله
                // برّه الشاشة، والنص بيملا أكبر مساحة من غير ما يتقص منه حرف.
                // لو القياس مش مضمون (صفحة زخرفتها للحواف) بنكمّل بالوضع القديم زي ما هو.
                Bitmap srcBox = (img != null) ? img.getPage() : null;
                box = srcBox == null ? null : textBox(page, srcBox);
                // القاعدة (قرار المالك): الفريم الخارجي بس هو اللي بيتشال.
                // كل اللي جوه الإطار — شرايط أسماء السور وأرقام الآيات والنص — بيفضل
                // زي ما هو مطبوع، ومفيش استثناء ولا صفحة بتفضل بإطارها.
                if (box != null) {
                    // القص على حدّ الحبر = حدّ خط الفريم المطبوع، فالخطين كانوا بيبانوا
                    // على حرف الشاشة. بنقصّ جوّه الخطين ١٠ بكسل صفحة (٠٫٤٪) — النص بعيد
                    // عن الحد فمفيش حرف بيتقص، والفريم بيختفي خالص.
                    final float INSET = 0.004f;
                    l = Math.min(box[0] + INSET, box[2] - 0.05f);
                    t = Math.min(box[1] + INSET, box[3] - 0.05f);
                    r = Math.max(box[2] - INSET, box[0] + 0.05f);
                    b = Math.max(box[3] - INSET, box[1] + 0.05f);
                    // الورق اللي جوه شريط مطبوع شفافيته منخفضة، وبيبان كظل مستطيل
                    // على لون الورق. بنقصّ أي شفافية أقل من ٠٫٣٥ لصفر (الحبر شفافيته
                    // عالية، فالحروف ما بتتأثرش) — ده بيمسح الظل من غير ما نلمس الحد.
                    if (img != null) {
                        android.graphics.ColorMatrix cm = new android.graphics.ColorMatrix();
                        cm.set(new float[]{
                                1, 0, 0, 0, 0,
                                0, 1, 0, 0, 0,
                                0, 0, 1, 0, 0,
                                0, 0, 0, 1.545f, -139f});
                        img.setColorFilterOf(new ColorMatrixColorFilter(cm));
                    }
                }
            }
            if (box != null) {
                // «النص فقط»: العرض بيعرّض السطر على عرض الشاشة (قرار المالك: السطر
                // يكون بعرض الشاشة)، والفراغ اللي فوق وتحت بيتلوّن بلون الورق.
                // مفيش تمديد ومفيش قص: النسبة محفوظة، والارتفاع بيطلع من العرض.
                int side = dp(3);   // نص مللي تقريبًا من كل ناحية
                s = (w - 2 * side) / Math.max(1f, (r - l) * PAGE_W);
            } else if (fsMode == 1) {
                // أقصى عرض بيخلّي الصفحة كاملة: هامش جانبي fsMargin بكسل بالظبط.
                s = (w - 2 * fsMargin) / Math.max(1f, (r - l) * PAGE_W);
            } else if (fsMode == 2 && innerSides != null) {
                // ملء الشاشة: القص على حدّي الإطار الداخلي — الشريط المزخرف الجانبي بيتقص،
                // والنص والإطار الداخلي بيفضلوا كاملين.
                l = Math.max(0f, innerSides[0]);
                r = Math.min(1f, innerSides[1]);
                s = w / Math.max(1f, (r - l) * PAGE_W);
            } else if (inkBounds != null && inkBounds[0] <= 0.005f && inkBounds[2] >= 0.995f) {
                // صفحة ملوّنة للحواف (الفاتحة): زخرفتها بتوصل لحد الورقة، فبناخد عرض
                // الورقة كلها بنسبتها عشان الزخرفة تبان كاملة.
                s = w / PAGE_W;
            } else {
                s = w / REF_INK_W;
            }
        } else {
            // ملء العرض بحرف الإطار: الصفحة بتاخد عرض الشاشة كامل من حرف الإطار المزخرف
            // لحرفه، والفراغ الأبيض اللي برّه الإطار بيتقص على الشاشة (مش في الصورة).
            // حدود الإطار بتتقاس من الصورة نفسها لكل صفحة (frameSides).
            // نسبة الإطار لعرض الشاشة = نفس نسبة صورة المالك المرجعية بالظبط.
            final float FRAME_RATIO = 1f;   // الإطار بيلمس حرف الشاشة: scale = viewWidth / frameWidth
            Bitmap srcBmp = (img != null) ? img.getPage() : null;
            float[] gs = (srcBmp != null) ? measureGoldSides(page, srcBmp) : null;
            if (gs == null) gs = goldSides;
            if (gs == null) gs = (frameSides != null) ? frameSides : new float[]{l, r};
            float fl = Math.max(0f, gs[0]);
            float fr = Math.min(1f, gs[1]);
            if (fr - fl < 0.3f) { fl = l; fr = r; }
            l = fl;
            r = fr;
            // الإطار يوصل لحرف الشاشة، بس بشرط الصفحة كلها تدخل بين الشريطين
            // (اسم السورة والجزء ورقم الصفحة ميتدفنوش). لو مش بيدخل، التكبير بيتحدد بالارتفاع.
            s = FRAME_RATIO * w / Math.max(1f, (r - l) * PAGE_W);
            int chromeH = 0;
            if (topBarView != null && topBarView.getVisibility() == View.VISIBLE)
                chromeH += topBarView.getHeight();
            if (playerBarView != null && playerBarView.getVisibility() == View.VISIBLE)
                chromeH += playerBarView.getHeight();
            if (bottomBarView != null && bottomBarView.getVisibility() == View.VISIBLE)
                chromeH += bottomBarView.getHeight();
            int availH = h - chromeH;
            if (availH > 0) {
                float sH = availH / Math.max(1f, (b - t) * PAGE_H);
                if (sH < s) s = sH;
            }
        }
        // وضع المفسر: الورقة كلها (بهامشها حوالين الإطار) هي اللي بتتحط في الجزء
        // العلوي زي المرجع — القص على حدود الورقة مش على حدود الحبر، والتحجيم على
        // الارتفاع المتاح فالصفحة تبان كاملة ومتوسّطة.
        if (tafsirMode) {
            l = 0f; r = 1f; t = 0f; b = 1f;
            // الشريط العلوي بيتخصم من المساحة بس لما يكون جوه منطقة الصفحة نفسها.
            // في وضع المفسر الشريط شقيق للصفحة في التقسيم (مش جواها)، فخصمه كان
            // بيضيّع ١٧١ بكسل ارتفاع والصفحة تطلع أصغر من المساحة المتاحة.
            int availT = h;
            if (topBarView != null && topBarView.getVisibility() == View.VISIBLE
                    && topBarView.getParent() == pageAreaView)
                availT -= topBarView.getHeight();
            if (availT > 0) s = Math.min(s, availT / PAGE_H);
            s = availT > 0 ? Math.min(availT / PAGE_H, w / PAGE_W) : s;
        }
        // ارتفاع الصفحة الفعلي: صفحات ١ و٢ ‏٢٦٠٨ بكسل والباقي ٢٦٠٩، والثابت PAGE_H
        // كان بيخلي تحويل التظليل يزيد بكسل على الصفحتين دول.
        Bitmap curBmp = (img != null) ? img.getPage() : null;
        final float PH = (curBmp != null && curBmp.getHeight() > 0) ? curBmp.getHeight() : PAGE_H;
        int boxW = Math.round((r - l) * PAGE_W * s);
        int boxH = Math.round((b - t) * PH * s);
        float stretch = 1f;
        float winL = l * PAGE_W;
        int imgW = Math.round(PAGE_W * s), imgH = Math.round(PH * s * stretch);
        int offX = -Math.round(winL * s), offY = -Math.round(t * PH * s * stretch);
        // الحاوية بتاخد المساحة كلها؛ الصورة بتتحط بمقاسها الكامل وبإزاحة،
        // والمناطق اللي برّه الإطار بتلوّن بلون الخلفية فمفيش مستطيل أبيض.
        // ممكن يبقى الصندوق أعرض من الشاشة ببكسلات (أوسع صفحة): بنوسّطه، فالزيادة
        // بتتقص من الاتنين بالتساوي وهي هامش أمان فاضي مش حبر.
        int mL = Math.round((w - boxW) / 2f);
        // رأسيًا: الصفحة في النص، والزيادة (لو أطول من المساحة) بتتقسم فوق وتحت
        // وتستخبى تحت الأشرطة الشفافة — مفيش قص لأي حبر.
        int mT;
        if (chromeHidden) {
            mT = padV + Math.max(0, (fullH - boxH) / 2);
        } else {
            // نفس القاعدة: بنخصم بس الأشرطة اللي جوه منطقة الصفحة. الأشرطة اللي
            // برّاها (زي شريط المشغل والشريط السفلي) مش بتاكل من مساحتها، وخصمها
            // كان بيزحزح الصفحة لتحت فيتقطع آخرها عند حد اللوحة.
            int topH = (topBarView != null && topBarView.getVisibility() == View.VISIBLE
                    && topBarView.getParent() == pageAreaView) ? topBarView.getHeight() : 0;
            int botH = 0;
            if (playerBarView != null && playerBarView.getVisibility() == View.VISIBLE
                    && playerBarView.getParent() == pageAreaView)
                botH += playerBarView.getHeight();
            if (bottomBarView != null && bottomBarView.getVisibility() == View.VISIBLE
                    && bottomBarView.getParent() == pageAreaView)
                botH += bottomBarView.getHeight();
            int avail = h - topH - botH;
            mT = topH + Math.max(0, Math.round((avail - boxH) / 2f));
        }
        if (chromeHidden && fsMode == 3) {
            // «النص فقط»: الصفحة المقصوصة بتتوسّط رأسيًا بالظبط، والفراغ فوق وتحت
            // بيتلوّن بلون ورق الصفحة نفسه — عشان تبان ورقة متصلة لحرف الشاشة.
            mT = Math.max(0, (h - boxH) / 2);
        } else if (chromeHidden) {
            // الشاشة الكاملة: التوسيط على المحتوى الظاهر (أول حبر فوق لآخر الرقم تحت)
            // مش على الصندوق، لأن الصندوق بيمتد فراغ تحت الرقم فالصفحة تبان مايلة لفوق.
            float cb = Math.min(b, 0.941f);
            float yc = (t + Math.max(t, cb)) / 2f;
            mT = Math.round(h / 2f - (yc - t) * PH * s * stretch);
        }
        // الطبقة بتبقى بمقاس منطقة القص بالظبط، والصورة جواها بإزاحة سالبة — فالصورة
        // بتتقص على حدود الطبقة، ومستحيل يبان أي حبر برّه الصندوق.
        if (img != null) img.setTransform(s, s * stretch, offX, offY);
        applyChildFrame(overlay, imgW, imgH, offX, offY);
        pageScale = s;
        pageOffX = offX;
        pageOffY = offY;
        cropOffX = offX;
        cropOffY = offY;
        cropW = imgW;
        cropH = imgH;
        if (hlUnder instanceof AyahHighlight) {
            // نفس مصفوفة رسم الصفحة بالحرف: مقاسات float مش int مقرّبة
            ((AyahHighlight) hlUnder).setPageBox(offX, offY, PAGE_W * s, PH * s * stretch);
        }
        shownBoxW = boxW;
        shownBoxH = boxH;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) pageLayer.getLayoutParams();
        if (lp.width != boxW || lp.height != boxH || lp.leftMargin != mL || lp.topMargin != mT) {
            lp.width = boxW;
            lp.height = boxH;
            lp.leftMargin = mL;
            lp.topMargin = mT;
            lp.gravity = android.view.Gravity.TOP | android.view.Gravity.LEFT;
            pageLayer.setLayoutParams(lp);
        }
        // شرايط الهامش (اسم السورة/الجزء فوق، ورقم الصفحة تحت) في وضع «النص فقط».
        placeMarginLabels(w, h, boxH, mT);
        // «النص فقط»: الفراغ حوالين الصفحة المقصوصة بلون ورقها مش لون الثيم.
        if (pageAreaView != null) {
            if (chromeHidden && fsMode == 3) {
                Integer pc = paperCache.get(page);
                if (pc == null) {
                    pc = paperOf(curBmp);
                    paperCache.put(page, pc);
                }
                pageAreaView.setBackgroundColor(pc);
            } else {
                pageAreaView.setBackground(themeBg());
            }
        }
        pageLayer.setClipChildren(true);
        pageLayer.setClipToPadding(true);
        pageLayer.setScaleX(1f);
        pageLayer.setScaleY(1f);
        pageLayer.setTranslationX(0f);
        pageLayer.setTranslationY(0f);
        placeHeaderText();
    }



    /**
     * الهامش الأبيض اللي برّه الإطار بيتلوّن بلون خلفية التطبيق، فالصفحة بتبان
     * ملزوقة في الشاشة مش مربع أبيض. اللي جوه الإطار (ورق الصفحة) بيفضل أبيض.
     */
    private Bitmap tintFor(int page, Bitmap src, float[] box) {
        if (src == null) return null;
        Bitmap cached = tintCache.get(page);
        if (cached != null && !cached.isRecycled()) return cached;
        // مفيش بوکس مقاس؟ بنلوّن الصفحة كلها برضه: الحدود بتتحدد من الصورة نفسها
        // في الـloop، والبوکس بيتحدد بعدين من نفس الصورة. قبل كده كان بيرجع الصورة
        // الخام (ورق أبيض) لو البوکس مش جاهز — وده اللي كان بيخلي خلفية الصفحة بيضا.
        final float[] bounds = box == null ? new float[]{0f, 0f, 1f, 1f} : box;
        try {
            Bitmap out = src.copy(Bitmap.Config.ARGB_8888, true);
            int W = out.getWidth(), H = out.getHeight();
            int x0 = Math.max(0, (int) (bounds[0] * W)), x1 = Math.min(W - 1, (int) (bounds[2] * W));
            int y0 = Math.max(0, (int) (bounds[1] * H)), y1 = Math.min(H - 1, (int) (bounds[3] * H));
            int bg = 0xFFF6F4EE;
            int[] px = new int[W * H];
            out.getPixels(px, 0, W, 0, 0, W, H);
            // اسم السورة والجزء ورقم الصفحة المطبوعين بيتشالوا من الصورة، لأنهم بقوا نص
            // من التطبيق. المسح بيحصل قبل تحويل الورق عشان اللون ياخد نفس مسار الورق.
            int[] gone = new int[3];
            // الشريط المطبوع فوق الإطار: بنحدد أول صف فيه زخرفة الإطار من النص اللي في النص
            // (اسم السورة والجزء على الجناب)، فالمسح يوقف قبل الزخرفة بالظبط.
            int ft = frameTopRow(px, W, H);
            int[] rs = {Math.round(0.100f * W), Math.round(0.020f * H), Math.round(0.450f * W), Math.max(0, ft - 1)};
            int[] rj = {Math.round(0.550f * W), Math.round(0.020f * H), Math.round(0.950f * W), Math.max(0, ft - 1)};
            int[] rn = {Math.round(0.470f * W), Math.round(0.920f * H), Math.round(0.580f * W), Math.round(0.941f * H)};
            // اسم السورة والجزء المطبوعين بيفضلوا زي ما هما: مكتوبين بخط المصحف نفسه
            // وبالتشكيل الكامل زي المطبوع، فمش بنمسحهم ومش بنكتب بدالهم نص من التطبيق.
            gone[0] = 0;
            gone[1] = 0;
            // رقم الصفحة كمان من المطبوع نفسه: بنسيبه زي ما هو (بقى دهبي في الثيم)
            // ومش بنكتب رقم من التطبيق بداله.
            gone[2] = 0;
            printedState.put(page, gone);
            // الورق الأبيض بيتحوّل للكريمي (نفس لون خلفية التطبيق) — الحبر والزخرفة
            // مالهمش دعوة، بنغيّر البكسلات الفاتحة جدًا بس.
            for (int y = 0; y < H; y++) {
                for (int x = 0; x < W; x++) {
                    int c = px[y * W + x];
                    int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
                    int lum = (r * 30 + g * 59 + b * 11) / 100;
                    int mx = Math.max(r, Math.max(g, b)), mn = Math.min(r, Math.min(g, b));
                    // ورق أبيض محايد بس هو اللي بيتحوّل لكريمي — الخطوط الزخرفية الباهتة
                    // (ذهبي/أخضر فاتح) بتفضل زي ما هي عشان ما تختفيش.
                    // الورق الأبيض (255) وأرضية لوحة الكارتوش الباهتة (236 بفرق قنوات صغير)
                    // الاتنين بيتحوّلوا كريمي، وأي لون زخرفي (ذهبي/أخضر/أحمر) بيفضل زي ما هو.
                    if (lum >= 230 && mx - mn <= 12) px[y * W + x] = bg;
                }
            }
            out.setPixels(px, 0, W, 0, 0, W, H);
            tintCache.put(page, out);
            return out;
        } catch (Throwable t) {
            // أي استثناء = مفيش صفحة بيضا: بنلوّن الصفحة كلها من غير حدود،
            // ولو ده فشل برضه بنرسم فوق الصفحة لون الخلفية بدل الورق الأبيض.
            try {
                Bitmap out = src.copy(Bitmap.Config.ARGB_8888, true);
                int W = out.getWidth(), H = out.getHeight();
                int bg = 0xFFF6F4EE;
                int[] px = new int[W * H];
                out.getPixels(px, 0, W, 0, 0, W, H);
                for (int i = 0; i < px.length; i++) {
                    int c = px[i];
                    int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
                    int lum = (r * 30 + g * 59 + b * 11) / 100;
                    int mx = Math.max(r, Math.max(g, b)), mn = Math.min(r, Math.min(g, b));
                    if (lum >= 230 && mx - mn <= 12) px[i] = bg;
                }
                out.setPixels(px, 0, W, 0, 0, W, H);
                tintCache.put(page, out);
                return out;
            } catch (Throwable ignored) {
                return src;
            }
        }
    }

    /**
     * حرفي الإطار المزخرف: أول عمود وآخر عمود فيهم حبر على طول الصفحة تقريبًا.
     * بيرجّع {يسار، يمين} كنسب من العرض، أو null لو الشكل مش واضح.
     */
    /**
     * حدّا الإطار الداخلي: بعد ما الشريط المزخرف الجانبي بيخلص والنص بيبدأ.
     * بيرجع {يسار, يمين} كنسب من العرض، أو null لو الصفحة مش متأطّرة.
     */
    /** منطقة النص في الصفحة (الإطار المطبوع برّه) — أو null لو القياس مش مضمون. */
    private float[] textBox(int p, Bitmap b) {
        float[] hit = textBoxCache.get(p);
        if (hit != null) return hit;
        // مستطيل ثابت حسب قالب الصفحة (فردي/زوجي)، وبعدين بنضيّقه على الحبر اللي جواه:
        // الهامش الداخلي بتاع الصفحة (بين الفريم والنص) مش مطلوب — السطر لازم يوصل
        // لعرض الشاشة. اللي جوه الفريم كله بيفضل (شريط اسم السورة وأرقام الآيات).
        float[] frame = PageFrame.frameBox(p);
        if (frame == null) return null;
        float[] tight = inkInside(frame, b);
        float[] box = tight != null ? tight : frame;
        textBoxCache.put(p, box);
        return box;
    }

    /**
     * حدود الحبر جوه مستطيل معيّن (نسب من الصفحة)، مع هامش أمان ٣ بكسل.
     * بيقيس على الصورة الحقيقية اللي بتترسم، مش على قالب مفترض.
     */
    private float[] inkInside(float[] frame, Bitmap b) {
        if (b == null || frame == null) return null;
        try {
            int W = b.getWidth(), H = b.getHeight();
            int x0 = Math.max(0, (int) Math.floor(frame[0] * W));
            int y0 = Math.max(0, (int) Math.floor(frame[1] * H));
            int x1 = Math.min(W, (int) Math.ceil(frame[2] * W));
            int y1 = Math.min(H, (int) Math.ceil(frame[3] * H));
            if (x1 - x0 < 8 || y1 - y0 < 8) return null;
            int cw = x1 - x0, ch = y1 - y0;
            // القياس على صورة مصغّرة (٣٦٠ بكسل عرض بالكتير) مش على الصفحة الكاملة:
            // القراءة الكاملة كانت بتقرا ~٢ مليون بكسل وتخصص ٨ ميجا على خيط الواجهة
            // أول مرة لكل صفحة. التصغير بيدّي نفس الحدود بفارق بكسل واحد في الصفحة
            // (والتصغير نفسه بياخد أجزاء من المللي).
            int tw = Math.min(360, cw);
            int th = Math.max(24, Math.round(tw * ch / (float) cw));
            Bitmap region = Bitmap.createBitmap(b, x0, y0, cw, ch);
            Bitmap small = Bitmap.createScaledBitmap(region, tw, th, true);
            int[] px = new int[tw * th];
            small.getPixels(px, 0, tw, 0, 0, tw, th);
            small.recycle();
            // لون الورق = أكتر لون في المنطقة (عيّنة كل ٣ بكسل).
            java.util.HashMap<Integer, Integer> hist = new java.util.HashMap<Integer, Integer>();
            for (int i = 0; i < px.length; i += 3) {
                int c = px[i] | 0xFF000000;
                Integer n = hist.get(c);
                hist.put(c, n == null ? 1 : n + 1);
            }
            int paper = 0xFFFFFFFF, best = -1;
            for (java.util.Map.Entry<Integer, Integer> e : hist.entrySet()) {
                if (e.getValue() > best) {
                    best = e.getValue();
                    paper = e.getKey();
                }
            }
            int pr = (paper >> 16) & 0xFF, pg = (paper >> 8) & 0xFF, pb = paper & 0xFF;
            int minX = tw, minY = th, maxX = -1, maxY = -1;
            for (int y = 0; y < th; y++) {
                int row = y * tw;
                for (int x = 0; x < tw; x++) {
                    int c = px[row + x];
                    int d = Math.abs(((c >> 16) & 0xFF) - pr)
                            + Math.abs(((c >> 8) & 0xFF) - pg)
                            + Math.abs((c & 0xFF) - pb);
                    if (d > 45) {
                        if (x < minX) minX = x;
                        if (x > maxX) maxX = x;
                        if (y < minY) minY = y;
                        if (y > maxY) maxY = y;
                    }
                }
            }
            if (maxX < 0 || maxY < 0) return null;
            if (maxX - minX < tw * 0.5f || maxY - minY < th * 0.5f) return null;
            final float pad = 3f;
            float l = Math.max(frame[0], (x0 + minX * cw / (float) tw - pad) / W);
            float t = Math.max(frame[1], (y0 + minY * ch / (float) th - pad) / H);
            float r = Math.min(frame[2], (x0 + (maxX + 1) * cw / (float) tw + pad) / W);
            float bb = Math.min(frame[3], (y0 + (maxY + 1) * ch / (float) th + pad) / H);
            if (r - l < 0.2f || bb - t < 0.2f) return null;
            return new float[]{l, t, r, bb};
        } catch (Throwable ignored) {
        }
        return null;
    }

    /**
     * لون ورق الصفحة زي ما هي بتترسم فعلًا: ورق الصفحة في الأصل شفاف، فاللي بيتشاف
     * هو لون الثيم من وراه + طبعته. بنركّب الصفحة على لون الثيم في صورة صغيرة وناخد
     * أكتر لون — ده لون الورق الحقيقي (مش لون الحبر ولا لون الثيم).
     */
    private int paperOf(Bitmap b) {
        final int theme = 0xFF1A4A40;
        if (b == null) return theme;
        try {
            int w = 96, h = Math.max(16, Math.round(96f * b.getHeight() / Math.max(1, b.getWidth())));
            Bitmap comp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(comp);
            c.drawColor(theme);
            c.drawBitmap(b, null, new android.graphics.Rect(0, 0, w, h),
                    new Paint(Paint.FILTER_BITMAP_FLAG));
            java.util.HashMap<Integer, Integer> hist = new java.util.HashMap<Integer, Integer>();
            int[] px = new int[w * h];
            comp.getPixels(px, 0, w, 0, 0, w, h);
            comp.recycle();
            for (int v : px) {
                int q = v | 0xFF000000;
                Integer n = hist.get(q);
                hist.put(q, n == null ? 1 : n + 1);
            }
            int paper = theme, best = -1;
            for (java.util.Map.Entry<Integer, Integer> e : hist.entrySet()) {
                if (e.getValue() > best) {
                    best = e.getValue();
                    paper = e.getKey();
                }
            }
            return paper;
        } catch (Throwable ignored) {
            return theme;
        }
    }

    private float[] measureInnerSides(int p, Bitmap b) {
        float[] hit = innerSideCache.get(p);
        if (hit != null) return hit;
        if (b == null) return null;
        try {
            int W = b.getWidth(), H = b.getHeight();
            int sw = 240;
            int sh = Math.max(24, Math.round(H * (sw / (float) W)));
            Bitmap small = Bitmap.createScaledBitmap(b, sw, sh, false);
            int[] px = new int[sw * sh];
            small.getPixels(px, 0, sw, 0, 0, sw, sh);
            if (small != b) small.recycle();
            int[] colInk = new int[sw];
            for (int x = 0; x < sw; x++) {
                int ink = 0;
                for (int y = 0; y < sh; y++) {
                    int c = px[y * sw + x];
                    int lum = (((c >> 16) & 0xFF) * 30 + ((c >> 8) & 0xFF) * 59 + (c & 0xFF) * 11) / 100;
                    if (lum < 220) ink++;
                }
                colInk[x] = ink;
            }
            int need = Math.max(2, Math.round(sh * 0.35f));
            int left = -1, gap = 0;
            for (int x = 0; x < sw; x++) {
                if (colInk[x] >= need) { left = x; gap = 0; }
                else if (left >= 0) { if (++gap >= 3) { left = left + 1; break; } }
            }
            int right = -1; gap = 0;
            for (int x = sw - 1; x >= 0; x--) {
                if (colInk[x] >= need) { right = x; gap = 0; }
                else if (right >= 0) { if (++gap >= 3) { right = right - 1; break; } }
            }
            if (left <= 0 || right <= left || right >= sw - 1) return null;
            if (left < sw * 0.03f || (sw - 1 - right) < sw * 0.03f) return null;
            float[] res = new float[]{left / (float) sw, (right + 1) / (float) sw};
            innerSideCache.put(p, res);
            return res;
        } catch (Throwable ignored) {
        }
        return null;
    }

    private float[] measureFrameSides(int p, Bitmap b) {
        float[] hit = frameSideCache.get(p);
        if (hit != null) return hit;
        if (b == null) return null;
        try {
            int W = b.getWidth(), H = b.getHeight();
            int sw = 240;
            int sh = Math.max(24, Math.round(H * (sw / (float) W)));
            Bitmap small = Bitmap.createScaledBitmap(b, sw, sh, false);
            int[] px = new int[sw * sh];
            small.getPixels(px, 0, sw, 0, 0, sw, sh);
            if (small != b) small.recycle();
            int[] colInk = new int[sw];
            for (int x = 0; x < sw; x++) {
                int ink = 0;
                for (int y = 0; y < sh; y++) {
                    int c = px[y * sw + x];
                    int lum = (((c >> 16) & 0xFF) * 30 + ((c >> 8) & 0xFF) * 59 + (c & 0xFF) * 11) / 100;
                    if (lum < 220) ink++;
                }
                colInk[x] = ink;
            }
            for (float th : new float[]{0.45f, 0.60f, 0.75f}) {
                int need = Math.max(2, Math.round(sh * th));
                int first = -1, last = -1;
                for (int x = 0; x < sw; x++) {
                    if (colInk[x] >= need) {
                        if (first < 0) first = x;
                        last = x;
                    }
                }
                if (first < 0 || last <= first) continue;
                if ((last - first) < sw * 0.4f) continue;   // مش إطار، جرّب حد أعلى
                float[] res = new float[]{first / (float) sw, (last + 1) / (float) sw};
                frameSideCache.put(p, res);
                return res;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** حرفي الإطار الذهبي الفعلي (أول وآخر عمود فيه ذهب) كنسب من العرض — بيتقاس من الصورة. */
    private final java.util.HashMap<Integer, float[]> goldSideCache = new java.util.HashMap<Integer, float[]>();

    private float[] measureGoldSides(int p, Bitmap b) {
        float[] hit = goldSideCache.get(p);
        if (hit != null) return hit;
        if (b == null) return null;
        try {
            int W = b.getWidth(), H = b.getHeight();
            int sw = 300;
            int sh = Math.max(24, Math.round(H * (sw / (float) W)));
            Bitmap small = Bitmap.createScaledBitmap(b, sw, sh, false);
            int[] px = new int[sw * sh];
            small.getPixels(px, 0, sw, 0, 0, sw, sh);
            if (small != b) small.recycle();
            int[] goldIn = new int[sw];
            for (int x = 0; x < sw; x++) {
                int n = 0;
                for (int y = 0; y < sh; y++) {
                    int c = px[y * sw + x];
                    int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, bb = c & 0xFF;
                    if (r > 140 && g > 120 && bb < 120) n++;   // ذهب الإطار
                }
                goldIn[x] = n;
            }
            int need = Math.max(2, Math.round(sh * 0.015f));
            int first = -1, last = -1;
            for (int x = 0; x < sw; x++) {
                if (goldIn[x] >= need) {
                    if (first < 0) first = x;
                    last = x;
                }
            }
            if (first < 0 || last <= first || (last - first) < sw * 0.5f) return null;
            float[] res = new float[]{first / (float) sw, (last + 1) / (float) sw};
            goldSideCache.put(p, res);
            return res;
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** حدود الحبر في الصفحة — كنسب من العرض والارتفاع. */
    private float[] measureInkBounds(Bitmap b) {
        if (b == null) return null;
        try {
            int W = b.getWidth(), H = b.getHeight();
            if (W < 8 || H < 8) return null;
            // القياس على الدقة الكاملة بخطوة صغيرة، مش على صورة مصغّرة: التصغير
            // كان بيبلع الخطوط الرفيعة، فحدود الحبر كانت تطلع بعيدة عن فن الصفحة
            // بعشرات البكسلات، وده سبب الهامش الفاضي على اليمين.
            int yStep = 1;   // الدقة الكاملة عمود بعمود — أي خط رفيع أو باهت لازم يتحسب
            // العتبة: الحبر الحقيقي (الإطار الملوّن، الشريط، الكارتوش، الحروف) لونه غامق
            // بما يكفي. ٢٤٥ كانت بتعدّي ضوضاء الورق ونقط الماسح الباهتة، فالقياس كان
            // بيرجع حدود الصورة كلها (ورق أبيض) والقص ما كانش بيعمل حاجة — وده كان
            // سبب الهامش الفاضي على الأربع جوانب.
            // خلفية الصفحة بتتقاس من حوافها: الصفحة البيضا خلفيتها ورق كريمي، والصفحة
            // الملوّنة (الثيم) خلفيتها شفافة. القياس القديم كان بيعدّ أي بكسل غامق حبر،
            // فالصفحة الملوّنة كانت كلها بتطلع حبر — والقص في الشاشة الكاملة ما كانش
            // بيعمل حاجة، فالصفحة كانت بتطلع مزحوزفة ومقطوعة من اليمين.
            int[] edgeTop = new int[W], edgeBot = new int[W];
            b.getPixels(edgeTop, 0, W, 0, 0, W, 1);
            b.getPixels(edgeBot, 0, W, 0, H - 1, W, 1);
            long sr = 0, sg = 0, sb = 0, sa = 0;
            for (int i = 0; i < W; i++) {
                for (int c : new int[]{edgeTop[i], edgeBot[i]}) {
                    sr += (c >> 16) & 0xFF;
                    sg += (c >> 8) & 0xFF;
                    sb += c & 0xFF;
                    sa += (c >>> 24) & 0xFF;
                }
            }
            int bgR = (int) (sr / (2L * W)), bgG = (int) (sg / (2L * W));
            int bgB = (int) (sb / (2L * W)), bgA = (int) (sa / (2L * W));
            int needCol = Math.max(4, H / 200);   // عمود بيتحسب حبر لو ≥٢٪ من ارتفاع الصفحة حبر
            int needRow = Math.max(4, W / 200);   // صف بيتحسب حبر لو ≥٢٪ من عرض الصفحة حبر
            int[] colInk = new int[W];
            int[] rowInk = new int[H];
            int[] row = new int[W];
            for (int y = 0; y < H; y += yStep) {
                b.getPixels(row, 0, W, 0, y, W, 1);
                int rc = 0;
                for (int x = 0; x < W; x++) {
                    int c = row[x];
                    int d = Math.abs(((c >> 16) & 0xFF) - bgR)
                            + Math.abs(((c >> 8) & 0xFF) - bgG)
                            + Math.abs((c & 0xFF) - bgB)
                            + Math.abs(((c >>> 24) & 0xFF) - bgA);
                    if (d > 45) { colInk[x]++; rc++; }
                }
                rowInk[y] = rc;
            }
            int x0 = -1, x1 = -1, y0 = -1, y1 = -1;
            for (int x = 0; x < W; x++) {
                if (colInk[x] >= needCol) { if (x0 < 0) x0 = x; x1 = x; }
            }
            for (int y = 0; y < H; y++) {
                if (rowInk[y] >= needRow) { if (y0 < 0) y0 = y; y1 = y; }
            }
            if (x0 < 0 || y0 < 0) {
                // صفحة غريبة (مفيش عمود/صف غامق كفاية): نرجع للعتبة القديمة بدل ما نقصّ غلط.
                for (int x = 0; x < W; x++) {
                    if (colInk[x] >= 2) { if (x0 < 0) x0 = x; x1 = x; }
                }
                for (int y = 0; y < H; y++) {
                    if (rowInk[y] >= 2) { if (y0 < 0) y0 = y; y1 = y; }
                }
            }
            if (x0 < 0 || y0 < 0) return null;
            return new float[]{x0 / (float) W, y0 / (float) H, (x1 + 1) / (float) W, (y1 + 1) / (float) H};
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * أعلى صف فيه حبر في أعلى الصفحة (الشريط المطبوع: الجزء/السورة)، كنسبة من الارتفاع،
     * ناقص هامش ١٤ بكسل. بيقيس الشريط كله مش نص واحد، فلو أي نص طالع لفوق بيتاخد باله.
     */
    private float measureHeaderTop(Bitmap b) {
        if (b == null) return 0f;
        try {
            int W = b.getWidth(), H = b.getHeight();
            int sw = 240;
            int sh = Math.max(24, Math.round(H * (sw / (float) W)));
            Bitmap small = Bitmap.createScaledBitmap(b, sw, sh, false);
            int[] px = new int[sw * sh];
            small.getPixels(px, 0, sw, 0, 0, sw, sh);
            if (small != b) small.recycle();
            int band = Math.max(4, Math.round(sh * 0.16f));
            int start = Math.round(sh * 0.015f);
            int need = Math.max(4, sw / 25);
            for (int y = start; y < band; y++) {
                int ink = 0;
                for (int x = 0; x < sw; x++) {
                    int c = px[y * sw + x];
                    int lum = (((c >> 16) & 0xFF) * 30 + ((c >> 8) & 0xFF) * 59 + (c & 0xFF) * 11) / 100;
                    if (lum < 205) ink++;
                }
                if (ink >= need) {
                    float frac = (y / (float) sh) - (14f / H);
                    return Math.max(0f, frac);
                }
            }
        } catch (Throwable ignored) {
        }
        return 0f;
    }


    /**
     * آخر صف فيه حبر في أسفل الصفحة (رقم الصفحة المطبوع تحت الإطار)، كنسبة من الارتفاع
     * وبنزوّد عليه هامش صغير عشان الرقم يبان كامل.
     */
    private float measureFooterBottom(Bitmap b) {
        if (b == null) return 0f;
        try {
            int W = b.getWidth(), H = b.getHeight();
            int sw = 240;
            int sh = Math.max(24, Math.round(H * (sw / (float) W)));
            Bitmap small = Bitmap.createScaledBitmap(b, sw, sh, false);
            int[] px = new int[sw * sh];
            small.getPixels(px, 0, sw, 0, 0, sw, sh);
            if (small != b) small.recycle();
            int start = Math.round(sh * 0.85f);
            int need = 1;
            for (int y = sh - 1; y >= start; y--) {
                int ink = 0;
                for (int x = 0; x < sw; x++) {
                    int c = px[y * sw + x];
                    int lum = (((c >> 16) & 0xFF) * 30 + ((c >> 8) & 0xFF) * 59 + (c & 0xFF) * 11) / 100;
                    if (lum < 238) ink++;
                }
                if (ink >= need) return Math.min(1f, (y / (float) sh) + (110f / H));
            }
        } catch (Throwable ignored) {
        }
        return 0f;
    }

    private void applyChildFrame(View v, int wpx, int hpx, int offX, int offY) {
        if (v == null) return;
        ViewGroup.LayoutParams p = v.getLayoutParams();
        if (p instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams flp = (FrameLayout.LayoutParams) p;
            // اتجاه الواجهة عربي (RTL): FrameLayout بيحط الطفل اللي أعرض من الأب على
            // الحافة اليمين وبيتجاهل leftMargin، فالطبقة كانت بتزحزح ~66px لليسار
            // والتظليل يقع شمال النص. gravity مطلق (TOP|LEFT) بيخلّي الهامش يتحسب صح.
            int g = android.view.Gravity.TOP | android.view.Gravity.LEFT;
            if (flp.width != wpx || flp.height != hpx || flp.leftMargin != offX
                    || flp.topMargin != offY || flp.gravity != g) {
                flp.width = wpx;
                flp.height = hpx;
                flp.leftMargin = offX;
                flp.topMargin = offY;
                flp.gravity = g;
                v.setLayoutParams(flp);
            }
        }
    }

    /**
     * علامة الجزء/الحزب اللي في هامش الصفحة: بنقصّها من نفس الصورة وبنعرضها في الشريط.
     * الصفحات اللي ملهاش علامة بيختفي عندها الشريط.
     */
    private void updateMarginMark(int p, Bitmap b, float[] frame) {
        // علامة الجزء/الحزب بقت جزء من الصفحة المعروضة نفسها (الهامش الشمال داخل القص)،
        // فمفيش شريط منفصل خالص.
        if (marginImg != null) {
            marginImg.setImageDrawable(null);
            marginImg.setVisibility(View.GONE);
        }
    }

    /**
     * يقصّ علامة الجزء/الحزب من هامش الصفحة الشمال، أو null لو مفيش علامة.
     * الهامش فيه كمان زخرفة الإطار الطويلة، فبنقسّم الهامش لأعمدة متصلة ونختار
     * الكتلة اللي شكلها علامة: عرضها بين ٣٪ و١٢٪ من الصفحة وارتفاعها أقل من ٤٠٪ منها.
     */
    private static Bitmap cropMarginMark(Bitmap b, float[] frame) {
        try {
            int W = b.getWidth(), H = b.getHeight();
            int xEnd = (int) (frame[0] * W);
            if (xEnd < W / 40) return null;
            int step = 8;                       // نشتغل على أعمدة/سطور مخفّضة
            int sw = Math.max(8, W / step), sh = Math.max(8, H / step);
            Bitmap small = Bitmap.createScaledBitmap(b, sw, sh, false);
            int[] px = new int[sw * sh];
            small.getPixels(px, 0, sw, 0, 0, sw, sh);
            if (small != b) small.recycle();
            int limX = Math.max(1, xEnd / step);
            int[] col = new int[sw];
            for (int x = 0; x < Math.min(limX, sw); x++) {
                int c = 0;
                for (int y = 0; y < sh; y++) {
                    int pxl = px[y * sw + x];
                    int luma = (((pxl >> 16) & 0xff) * 299 + ((pxl >> 8) & 0xff) * 587 + (pxl & 0xff) * 114) / 1000;
                    if (luma < 236) c++;
                }
                col[x] = c;
            }
            int bestL = -1, bestR = -1, bestT = -1, bestB = -1, bestArea = 0;
            int x = 0;
            while (x < Math.min(limX, sw)) {
                while (x < Math.min(limX, sw) && col[x] == 0) x++;
                if (x >= Math.min(limX, sw)) break;
                int runL = x, runR = x;
                while (x < Math.min(limX, sw) && col[x] > 0) { runR = x; x++; }
                int t = sh, bt = -1;
                for (int xx = runL; xx <= runR; xx++) {
                    for (int y = 0; y < sh; y++) {
                        int pxl = px[y * sw + xx];
                        int luma = (((pxl >> 16) & 0xff) * 299 + ((pxl >> 8) & 0xff) * 587 + (pxl & 0xff) * 114) / 1000;
                        if (luma < 236) { if (y < t) t = y; if (y > bt) bt = y; }
                    }
                }
                if (bt < 0) continue;
                int wRun = runR - runL + 1, hRun = bt - t + 1;
                float wFrac = wRun / (float) sw, hFrac = hRun / (float) sh;
                if (wFrac >= 0.03f && wFrac <= 0.12f && hFrac >= 0.03f && hFrac <= 0.40f) {
                    int area = wRun * hRun;
                    if (area > bestArea) { bestArea = area; bestL = runL; bestR = runR; bestT = t; bestB = bt; }
                }
            }
            if (bestL < 0) return null;
            int pad = 2;
            int x0 = Math.max(0, bestL * step - pad);
            int y0 = Math.max(0, bestT * step - pad);
            int w = Math.min(W - x0, (bestR - bestL + 1) * step + pad * 2);
            int h = Math.min(H - y0, (bestB - bestT + 1) * step + pad * 2);
            if (w < 8 || h < 8) return null;
            return Bitmap.createBitmap(b, x0, y0, w, h);
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * نتيجة تجهيز صفحة: كل اللي بيتقاس من الصورة (تلوين + إطار + حبر + شريط علوي وسفلي).
     * مفيش فيها أي View، فبتتحسب برّه الـmain thread وبتتطبّق بعدين على الـmain thread.
     */
    private static final class PagePrep {
        final int page;
        final float[] box;
        final float headerTop;
        final float footerBottom;
        final float[] inkBounds;
        final float[] frameSides;
        /** شرايط الهامش المقصوصة من الصفحة نفسها. */
        final MarginMarks.Marks marks;

        PagePrep(int page, float[] box, float headerTop, float footerBottom,
                 float[] inkBounds, float[] frameSides, MarginMarks.Marks marks) {
            this.page = page;
            this.box = box;
            this.headerTop = headerTop;
            this.footerBottom = footerBottom;
            this.inkBounds = inkBounds;
            this.frameSides = frameSides;
            this.marks = marks;
        }
    }

    /** تجهيز كل صفحة بيتحسب مرة واحدة (أرقام صغيرة، مش صور) — الصور في tintCache المحدود. */
    private final java.util.Map<Integer, PagePrep> prepCache =
            java.util.Collections.synchronizedMap(new java.util.HashMap<Integer, PagePrep>());
    /** صفحة بيتجهّز حسابها دلوقتي — عشان مايتحسبش مرتين لو اتطلبت مرتين ورا بعض. */
    private final java.util.Set<Integer> prepBusy =
            java.util.Collections.synchronizedSet(new java.util.HashSet<Integer>());
    /** ثريد واحد للتجهيز: مش عايزين ٣ صفحات بيتقاسوا في نفس الوقت على نفس الجهاز. */
    private final java.util.concurrent.ExecutorService prepExec =
            java.util.concurrent.Executors.newSingleThreadExecutor();

    /**
     * كل الحسابات الثقيلة لصفحة: التلوين (نسخة كاملة من ٤٫٧ مليون بكسل) وقياس الإطار
     * والحبر والشريط العلوي والسفلي. بتتنادى من ثريد الخلفية بس.
     */
    private PagePrep computePrep(int p, Bitmap b) {
        float[] box = inkBoxes.get(p);
        if (box == null && b != null) {
            box = MushafPages.frameBox(b);   // إطار النص، مش كل الحبر (الهامش بيتغيّر من صفحة لصفحة)
            if (box != null) inkBoxes.put(p, box);
        }
        Bitmap tinted = tintFor(p, b, box);
        MarginMarks.Marks mk = null;
        try {
            mk = MarginMarks.extract(b, chromeHidden);
        } catch (Throwable ignored) {
        }
        PagePrep prep = new PagePrep(p, box, measureHeaderTop(b), measureFooterBottom(b),
                measureInkBounds(tinted != null ? tinted : b), measureFrameSides(p, b), mk);
        if (System.getProperty("mushaf.debug") != null) {
            System.out.println("PREP p=" + p + " bmp=" + (b == null ? "null" : b.getWidth() + "x" + b.getHeight())
                    + "@" + (b == null ? 0 : System.identityHashCode(b))
                    + " box=" + java.util.Arrays.toString(box)
                    + " bounds=" + java.util.Arrays.toString(prep.inkBounds)
                    + " tinted=" + (tinted == null ? "null" : tinted.getWidth() + "x" + tinted.getHeight()));
        }
        return prep;
    }

    /** تطبيق نتيجة التجهيز على الصفحة المعروضة. الـmain thread بس (فيه Views). */
    private void applyPrep(PagePrep prep) {
        if (prep == null || prep.page != page) return;
        inkBox = prep.box;
        headerTop = prep.headerTop;
        footerBottom = prep.footerBottom;
        inkBounds = prep.inkBounds;
        inkBoundsPage = prep.page;
        frameSides = prep.frameSides;
        marks = prep.marks;
        marksPage = prep.page;
        updateMarginMark(prep.page, cache.get(prep.page), prep.box);
        applyPageCrop();
        updateHighlight();   // لو فيه كلمة بحث، مستطيلها محتاج الصورة تكون جاهزة
    }

    /** بيجهّز الصفحة في الخلفية (تحميل + تلوين + قياسات) وبعدها بيطبقها على الـmain thread. */
    private void prepAsync(final int p) {
        if (p < 1 || p > PAGES) return;
        // الصفحة بتتجهّز لو التجهيز ناقص أو التلوين اتشال من الكاش.
        if (prepCache.get(p) != null && tintCache.get(p) != null) return;
        if (!prepBusy.add(p)) return;
        final Handler h = ui;
        prepExec.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    Bitmap b = load(p);
                    if (b == null) return;
                    final PagePrep prep = computePrep(p, b);
                    prepCache.put(p, prep);
                    // بنمسك الصورة الملوّنة هنا بالذات: الكاش المحدود ممكن يشيلها
                    // قبل ما الـpost يوصل، وساعتها الصفحة كانت هتترسم بيضا.
                    final Bitmap ready = tintCache.get(p);
                    h.post(new Runnable() {
                        @Override
                        public void run() {
                            if (page != p) return;
                            img.setPage(ready != null ? ready : b);
                            applyPrep(prep);
                        }
                    });
                } catch (Throwable t) {
                    AlarmLog.note(MushafActivity.this, "تجهيز الصفحة " + p + " فشل: "
                            + t.getClass().getSimpleName());
                } finally {
                    prepBusy.remove(p);
                }
            }
        });
    }

    /** اسم السورة (أو السور) والجزء فوق الإطار، ورقم الصفحة تحت. */
    private void updateHeaders(int p) {
        if (hdrSurah != null) hdrSurah.setText(surahName[p] == null ? "" : surahName[p]);
        if (hdrJuz != null) hdrJuz.setText(juzName[p] == null ? "" : juzName[p]);
        if (hdrNum != null) hdrNum.setText(Text.num(p));
        placeHeaderText();
        try {
            QuranData data = QuranData.get();
            if (data == null || !data.isLoaded()) return;
            loadLayout();
            JSONArray lines = layoutPages.optJSONArray(String.valueOf(p));
            if (lines == null || lines.length() == 0) return;
            java.util.LinkedHashSet<Integer> surahs = new java.util.LinkedHashSet<Integer>();
            int firstS = 0, firstA = 1;
            for (int i = 0; i < lines.length(); i++) {
                JSONArray l = lines.getJSONArray(i);
                int s0 = l.getInt(0), a0 = l.getInt(1), s1 = l.getInt(2);
                if (i == 0) {
                    firstS = s0;
                    firstA = a0;
                }
                surahs.add(s0);
                surahs.add(s1);
            }
            StringBuilder names = new StringBuilder();
            for (int s : surahs) {
                QuranData.Surah su = data.surah(s);
                if (su == null) continue;
                if (names.length() > 0) names.append(" · ");
                names.append("سورة ").append(su.name);
            }
            pageNo.setText("");   // الرقم المطبوع في الصورة تحت الإطار كفاية
        } catch (Throwable ignored) {
        }
    }

    private void placePageNumber() {
        applyPageCrop();
        if (pageAreaView == null || pageNo == null) return;
        int w = pageAreaView.getWidth(), h = pageAreaView.getHeight();
        if (w <= 0 || h <= 0) return;
        float pageAspect = 1200f / 769f;      // نسبة صورة الصفحة (عرض/طول)
        int imgH = Math.round(Math.min(h, w * pageAspect));
        int band = Math.max(0, (h - imgH) / 2);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) pageNo.getLayoutParams();
        lp.bottomMargin = band + dp(6);
        pageNo.setLayoutParams(lp);
    }

    private void syncResumePrefs(int p) {
        try {
            int[] first = firstAyahOnPage(p);
            if (first != null && first[0] > 0 && first[1] > 0) {
                prefs.setQuranSurah(first[0]);
                prefs.setQuranAyah(first[1]);
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (!keepPlayingOnLeave) {
            QuranPlaybackService.stop(this);
        }
        keepPlayingOnLeave = false;
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshPlayer();
    }

    private void refreshPlayer() {
        if (playBtn == null) return;
        playBtn.setText(QuranPlaybackService.active && QuranPlaybackService.playing ? "❚❚" : "▶");
        String rn = QuranPlaybackService.reciterName;
        if (rn == null || rn.length() == 0) {
            QuranData.Reciter r = QuranData.get().reciter(prefs.getQuranReadReciter());
            rn = r != null ? r.name : "القارئ";
        }
        playReciter.setText(rn);
        if (QuranPlaybackService.active && QuranPlaybackService.surahName != null
                && QuranPlaybackService.surahName.length() > 0) {
            playSurah.setText(QuranPlaybackService.surahName);
        } else {
            playSurah.setText(surahName[page] == null ? "" : surahName[page]);
        }
    }

    private final android.os.Handler ptick = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable prun = new Runnable() {
        @Override
        public void run() {
            // لو أي حاجة رمت استثناء، التحديث لازم يفضل شغال — من غير كده التظليل بيموت والتشغيل بيكمل.
            try {
                refreshPlayer();
                updateHighlight();
                forceAyahMode();
            } catch (Throwable ignored) {
            } finally {
                ptick.postDelayed(this, 400L);
            }
        }
    };

    private void loadLayout() {
        loadLayout(this);
    }

    private static void loadLayout(android.content.Context c) {
        if (layoutPages != null) return;
        try {
            InputStream in = c.getAssets().open("mushaf_layout_pages.json");
            byte[] buf = new byte[in.available()];
            int n = in.read(buf);
            in.close();
            layoutPages = new JSONObject(new String(buf, 0, n, "UTF-8"));
        } catch (Exception e) {
            layoutPages = new JSONObject();
        }
    }

    private static int[] pgS, pgA, pgE, pgF;

    /** فهرس أول وآخر آية في كل صفحة، عشان نعرف الآية اللي بتتلا في أي صفحة. */
    private static void buildIndex(android.content.Context c) {
        if (pgS != null) return;
        loadLayout(c);
        pgS = new int[PAGES + 1];
        pgA = new int[PAGES + 1];
        pgE = new int[PAGES + 1];
        pgF = new int[PAGES + 1];
        for (int p = 1; p <= PAGES; p++) {
            JSONArray lines = layoutPages.optJSONArray(String.valueOf(p));
            if (lines == null || lines.length() == 0) continue;
            try {
                JSONArray f = lines.getJSONArray(0);
                JSONArray l = lines.getJSONArray(lines.length() - 1);
                pgS[p] = f.getInt(0);
                pgA[p] = f.getInt(1);
                pgE[p] = l.getInt(2);
                pgF[p] = l.getInt(3);
            } catch (Exception ignored) {
            }
        }
    }

    /** رقم الصفحة اللي فيها الآية دي، أو 0 لو مش معروف. */
    private int pageForAyah(int s, int a) {
        return pageForAyah(this, s, a);
    }

    public static int pageForAyah(android.content.Context c, int s, int a) {
        buildIndex(c);
        for (int p = 1; p <= PAGES; p++) {
            if (pgS[p] == 0) continue;
            boolean after = s > pgS[p] || (s == pgS[p] && a >= pgA[p]);
            boolean before = s < pgE[p] || (s == pgE[p] && a <= pgF[p]);
            if (after && before) return p;
        }
        return 0;
    }

    /** السطور اللي فيها الآية اللي بتتلا دلوقتي على الصفحة دي. */
    private void updateHighlight() {
        if (overlay == null) return;
        int[] next = new int[0];
        boolean playing = QuranPlaybackService.active && QuranPlaybackService.playing;
        int surah = 0, ayah = 0;
        if (playing) {
            surah = QuranPlaybackService.surahNo; ayah = QuranPlaybackService.ayahNo;
        } else if (markS > 0) {
            surah = markS; ayah = markA;
        }
        if (surah > 0) {
            loadLayout();
            try {
                JSONArray lines = layoutPages.optJSONArray(String.valueOf(page));
                if (lines != null) {
                    int count = 0;
                    int[] tmp = new int[lines.length()];
                    for (int i = 0; i < lines.length(); i++) {
                        JSONArray l = lines.getJSONArray(i);
                        int s0 = l.getInt(0), a0 = l.getInt(1), s1 = l.getInt(2), a1 = l.getInt(3);
                        boolean afterStart = surah > s0 || (surah == s0 && ayah >= a0);
                        boolean beforeEnd = surah < s1 || (surah == s1 && ayah <= a1);
                        if (afterStart && beforeEnd) tmp[count++] = i;
                    }
                    next = new int[count];
                    System.arraycopy(tmp, 0, next, 0, count);
                }
            } catch (Exception ignored) {
            }
        }
        if (next.length == 0 && playing
                && System.currentTimeMillis() - manualFlipAt > 1500) {
            // الآية اللي بتتلا مش على الصفحة اللي قدامه: نقلّب لوحدنا.
            int target = pageForAyah(QuranPlaybackService.surahNo, QuranPlaybackService.ayahNo);
            if (target > 0 && target != page) {
                goFollow(target, target > page);
                return;
            }
        }
        float[][] nextRects = new float[0][];
        if (surah > 0) {
            // من نتيجة بحث: التظليل على الكلمة اللي اتبحث عنها بس (قرار ١٥ ديسمبر).
            // وقت التلاوة بس هو اللي بلوك آية كامل (mergeLines تحت).
            if (!playing && searchTerm != null && surah == markS && ayah == markA) {
                float[] wordBox = wordBoxFor(surah, ayah);
                if (wordBox != null) nextRects = new float[][]{wordBox};
                else nextRects = rectsFor(page, surah, ayah);
            } else {
                nextRects = mergeLines(rectsFor(page, surah, ayah));
            }
        }
        // مستطيلات الآية من ملف مربعات الكلمات (مدمجة سطر بسطر).
        boolean changedRects = nextRects.length != hlRects.length;
        if (!changedRects) {
            for (int i = 0; i < nextRects.length; i++) {
                for (int k = 0; k < 4; k++) {
                    if (Math.abs(nextRects[i][k] - hlRects[i][k]) > 0.0001f) { changedRects = true; break; }
                }
                if (changedRects) break;
            }
        }
        if (changedRects) {
            hlRects = nextRects;
            StringBuilder sb = new StringBuilder();
            for (float[] r : nextRects) sb.append("[").append(r[0]).append(",").append(r[1])
                    .append(",").append(r[2]).append(",").append(r[3]).append("]");
        }
        boolean changed = next.length != hlLines.length;
        if (!changed) {
            for (int i = 0; i < next.length; i++) if (next[i] != hlLines[i]) { changed = true; break; }
        }
        // إعادة التطبيق كمان لما الصفحة تتحمّل أو الآية المعلَّمة تتغيّر: أول نداء بيسبق
        // تحميل صورة الصفحة، وكان التظليل يفضل فاضي لحد ما حد يشغّل تلاوة أو يبحث.
        Bitmap hlBmp = cache.get(page);
        if (hlBmp == null && img != null) hlBmp = img.getPage();   // الصورة المعروضة نفسها
        boolean reapply = changed || changedRects
                || hlAppliedPage != page || hlAppliedS != surah || hlAppliedA != ayah
                || hlAppliedBmp != hlBmp;
        if (reapply) {
            hlLines = next;
            if (hlUnder instanceof AyahHighlight) {
                AyahHighlight h = (AyahHighlight) hlUnder;
                h.setPage(hlBmp, page);
                if (nextRects.length == 1 && !playing && searchTerm != null && surah == markS && ayah == markA) {
                    h.setRects(nextRects);          // نتيجة بحث: كلمة واحدة
                } else if (surah > 0) {
                    h.setAyah(surah, ayah);
                } else {
                    h.setLines(next);
                }
            }
            hlAppliedPage = page;
            hlAppliedS = surah;
            hlAppliedA = ayah;
            hlAppliedBmp = hlBmp;
            overlay.invalidate();
            if (hlUnder != null) hlUnder.invalidate();
        }
    }

    /**
     * مكان الكلمة اللي اتبحث عنها، من صورة الصفحة نفسها.
     * بناخد مستطيل سطر الآية، ونعمل إسقاط عمودي للحبر: كل مجموعة أعمدة فيها حبر
     * بينها فراغ = كلمة. بعدها بنختار الكلمة برقمها في نص الآية ونرجّع مستطيلها.
     * مفيش أي تقدير بعرض الحروف ومفيش بيانات إضافية على الصفحات.
     */
    /** إحداثيات كلمات صفحة من الملف المولّد (assets/mushaf_words/pNNN.json)، أو null. */
    private org.json.JSONObject wordsForPage(int pg) {
        org.json.JSONObject cached = wordPages.get(pg);
        if (cached != null) return cached;
        try {
            java.io.InputStream in = getAssets().open(String.format(java.util.Locale.US,
                    "mushaf_words/p%03d.json", pg));
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            org.json.JSONObject obj = new org.json.JSONObject(bo.toString("UTF-8"));
            wordPages.put(pg, obj);
            return obj;
        } catch (Throwable t) {
            return null;
        }
    }

    /** مكان الكلمة من بيانات الإحداثيات الجاهزة: دقيق، ومفيش أي تقدير. */
    private float[] wordBoxFromData(int surah, int ayah, int wordIndex) {
        try {
            org.json.JSONObject pageObj = wordsForPage(page);
            if (pageObj == null) return null;
            org.json.JSONArray arr = pageObj.optJSONArray(surah + ":" + ayah);
            if (arr == null || wordIndex < 0 || wordIndex >= arr.length()) return null;
            org.json.JSONArray r = arr.getJSONArray(wordIndex);
            return new float[]{(float) r.getDouble(0), (float) r.getDouble(1),
                    (float) r.getDouble(2), (float) r.getDouble(3)};
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * الآية اللي على أكتر من سطر تبقى بلوك واحد متصل: بنمد كل مستطيل سطر لحد
     * منتصف الفراغ مع السطر اللي بعده، من غير ما نغيّر عرض أي سطر.
     */
    private float[][] mergeLines(float[][] in) {
        // المستطيلات بقت متصلة من الملف نفسه (أجزاء الآية المتعددة المقاطع موصولة
        // عند حدود الأسطر الأصلية)، فمفيش أي تمديد وقت الرسم: التمديد كان بيخلي
        // مستطيل آية يدخل في مساحة الآية اللي جنبها.
        return in;
    }

    /**
     * رقم الكلمة اللي المفروض تتظلل في نص الآية.
     * ١) أول كلمة **تساوي** البحث بعد التطبيع. ٢) لو مفيش، أول كلمة **تحتوي** البحث.
     */
    static int wordIndexFor(String text, String term) {
        if (text == null || text.trim().isEmpty()) return -1;
        String[] words = text.trim().split("\\s+");
        String[] terms = ArabicNormalize.terms(term);
        if (terms.length == 0) return -1;
        String t0 = terms[0];
        for (int i = 0; i < words.length; i++) {
            if (ArabicNormalize.normalize(words[i]).equals(t0)) return i;
        }
        // مفيش مطابقة كاملة: نقبل الكلمة اللي قبلها حرف بادئة واحد (و/ب/ل/ك) بس.
        // كان هنا `w.contains(t)` — احتواء نصي — وده اللي كان بيظلل كلمة غلط:
        // «من» كانت بتلاقي «مِن» جوّه «يَجْعَلُونَ» و«مُؤْمِنُون» وأي كلمة فيها الحروف دي،
        // والبلوك بيترسم على كلمة مالهاش علاقة بالبحث.
        for (int i = 0; i < words.length; i++) {
            String w = ArabicNormalize.normalize(words[i]);
            for (String t : terms) {
                if (t.length() < 2) continue;
                if (w.length() == t.length() + 1 && w.endsWith(t)
                        && "و ب ل ك".indexOf(w.charAt(0)) >= 0) return i;
            }
        }
        return -1;
    }

    private float[] wordBoxFor(int surah, int ayah) {
        try {
            String text = searchAyahText;
            if (text == null || text.trim().isEmpty()) return null;
            int target = wordIndexFor(text, searchTerm);
            if (target < 0) return null;
            String[] words = text.trim().split("\\s+");

            // الإحداثيات الجاهزة الأول: دقيقة لكل كلمة على الصفحة
            float[] fromData = wordBoxFromData(surah, ayah, target);
            if (fromData != null) return fromData;
            Bitmap b = cache.get(page);
            if (b == null) b = load(page);      // الصفحة لسه بتتحمّل: التظليل هيتحسب بعد ما تجهز
            float[][] rects = rectsFor(page, surah, ayah);
            if (rects.length == 0) return null;
            // نجمع كلمات الآية كلها من السطور، ونتحقق إن العدد مطابق لعدد كلمات النص.
            // لو مش مطابق (كلمة ملتصقة أو علامة وقف اتعدّت كلمة) منرجّعش تقدير:
            // بنرجع null فيترسم تظليل الآية العادي بدل ما نظلل الكلمة الغلط.
            java.util.List<float[]> all = new java.util.ArrayList<float[]>();
            java.util.List<Float> tops = new java.util.ArrayList<Float>();
            java.util.List<Float> bots = new java.util.ArrayList<Float>();
            for (float[] r : rects) {
                java.util.List<float[]> segs = wordSegments(b, r);
                for (float[] sg : segs) {
                    all.add(sg);
                    tops.add(r[1]);
                    bots.add(r[3]);
                }
            }
            if (all.size() != words.length) return null;
            float[] seg = all.get(target);
            float top = tops.get(target), bot = bots.get(target);
            float padY = (bot - top) * 0.10f;
            // seg = [بداية، ٠، نهاية، ٠] — النهاية في الخانة التالتة
            float left = Math.min(seg[0], seg[2]);
            float right = Math.max(seg[0], seg[2]);
            return new float[]{left, top + padY, right, bot - padY};
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * تقسيم سطر من صورة الصفحة عند الأعمدة البيضاء.
     * الإحداثيات اللي بترجع نسبية لعرض الصورة (0..1) عشان ترسم فوق الطبقة المكبّرة.
     */
    private static java.util.List<float[]> wordSegments(Bitmap b, float[] r) {
        java.util.List<float[]> out = new java.util.ArrayList<float[]>();
        if (b == null) return out;
        int W = b.getWidth(), H = b.getHeight();
        int x0 = Math.max(0, (int) (r[0] * W));
        int x1 = Math.min(W, (int) Math.ceil(r[2] * W));
        int y0 = Math.max(0, (int) (r[1] * H));
        int y1 = Math.min(H, (int) Math.ceil(r[3] * H));
        int w = x1 - x0, h = y1 - y0;
        if (w < 8 || h < 4) return out;
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, x0, y0, w, h);
        int[] col = new int[w];
        for (int y = 0; y < h; y++) {
            int base = y * w;
            for (int x = 0; x < w; x++) {
                int c = px[base + x];
                int luma = (((c >> 16) & 0xff) * 299 + ((c >> 8) & 0xff) * 587 + (c & 0xff) * 114) / 1000;
                if (luma < 150) col[x]++;      // حبر غامق: الحروف مش الزخرفة
            }
        }
        int need = Math.max(1, h / 60);                        // عمود فيه حبر فعلي
        int gapNeed = Math.max(2, Math.round(w * 0.005f));     // فراغ يفصل بين كلمتين
        int i = 0;
        while (i < w) {
            while (i < w && col[i] < need) i++;
            if (i >= w) break;
            int start = i;
            int lastInk = i;
            while (i < w) {
                if (col[i] >= need) {
                    lastInk = i;
                    i++;
                    continue;
                }
                int j = i;
                while (j < w && col[j] < need) j++;
                if (j - i >= gapNeed || j >= w) break;
                i = j;
            }
            float segW = (lastInk + 1 - start) / (float) W;
            // ارتفاع الحبر في المقطع: الكلمة بتملا السطر تقريبًا، وعلامة رقم الآية رقم صغير
            // جوه ميدالية، فبنستبعد أي مقطع ارتفاعه أقل من نص ارتفاع السطر.
            int top = h, bot = -1;
            for (int xx = start; xx <= lastInk; xx++) {
                for (int yy = 0; yy < h; yy++) {
                    if (px[yy * w + xx] < 150) {
                        if (yy < top) top = yy;
                        if (yy > bot) bot = yy;
                    }
                }
            }
            boolean tallEnough = bot >= top && (bot - top + 1) >= h * 0.45f;
            if (segW >= 0.006f && tallEnough) {
                out.add(new float[]{(x0 + start) / (float) W, 0f, (x0 + lastInk + 1) / (float) W, 0f});
            }
            i = lastInk + 1;
        }
        // النص عربي: أول كلمة في السطر على اليمين، فبنعكس الترتيب.
        java.util.Collections.reverse(out);
        return out;
    }

    /** مستطيلات الآية على الصفحة من ملف إحداثيات علامات الآيات، أو فاضي لو الصفحة مش متغطية. */
    private float[][] rectsFor(int pg, int surah, int ayah) {
        try {
            if (ayahRects == null) {
                java.io.InputStream in = getAssets().open("mushaf_ayah_rects.json");
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                in.close();
                ayahRects = new org.json.JSONObject(bo.toString("UTF-8"));
            }
            org.json.JSONObject pgObj = ayahRects.optJSONObject(String.valueOf(pg));
            if (pgObj == null) return new float[0][];
            org.json.JSONArray arr = pgObj.optJSONArray(surah + ":" + ayah);
            if (arr == null) return new float[0][];
            float[][] out = new float[arr.length()][];
            for (int i = 0; i < arr.length(); i++) {
                org.json.JSONArray r = arr.getJSONArray(i);
                out[i] = new float[]{(float) r.getDouble(0), (float) r.getDouble(1),
                        (float) r.getDouble(2), (float) r.getDouble(3)};
            }
            return out;
        } catch (Exception e) {
            return new float[0][];
        }
    }

    private View bottomBar() {
        LinearLayout wrap = Ui.column(this);
        wrap.setBackgroundColor(0xD91A4A40);   // شبه شفاف: الصفحة بتبان من وراه
        wrap.addView(Ui.divider(this));

        LinearLayout bar = Ui.row(this);
        bar.setPadding(dp(16), dp(8), dp(16), dp(8));

        TextView prevBtn = Ui.text(this, "› السابقة", 14f, Ui.PRIMARY, true);
        prevBtn.setSingleLine(true);
        prevBtn.setPadding(dp(8), 0, dp(8), 0);
        prevBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prev();
            }
        });
        bar.addView(prevBtn);

        // الرقم و«من ٦٠٤» في عنصرين منفصلين عشان الترتيب مايتعكسش بسبب اتجاه النص
        LinearLayout mid = Ui.row(this);
        mid.setGravity(Gravity.CENTER);
        mid.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        indicator = Ui.text(this, "", 13.5f, Ui.TEXT, true);
        TextView of = Ui.text(this, "من " + Text.num(PAGES), 12f, Ui.MUTED, false);
        of.setPadding(dp(8), 0, dp(8), 0);
        mid.addView(indicator);
        mid.addView(of);
        bar.addView(mid);

        TextView nextBtn = Ui.text(this, "التالية ‹", 14f, Ui.PRIMARY, true);
        nextBtn.setSingleLine(true);
        nextBtn.setPadding(dp(8), 0, dp(8), 0);
        nextBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                next();
            }
        });
        bar.addView(nextBtn);

        wrap.addView(bar);
        return wrap;
    }

    private void next() {
        if (page >= PAGES) return;
        go(page + 1, true);
    }

    private void prev() {
        if (page <= 1) return;
        go(page - 1, false);
    }

    /** تقليب بإيد المستخدم: بيوقف التلاوة فورًا (التشغيل مربوط بالصفحة). */
    private void go(int target, boolean forward) {
        manualFlipAt = System.currentTimeMillis();
        QuranPlaybackService.stop(this);
        goTo(target, forward);
    }

    /** تقليب تلقائي (المشغّل عدّى لآية في صفحة تانية): مايوقفش التلاوة ولا بيرجّع الصفحة. */
    private void goFollow(int target, boolean forward) {
        goTo(target, forward);
    }

    private void goTo(int target, boolean forward) {
        page = target;
        markS = 0; markA = 0;
        // في المصحف العربي: الصفحة التالية تجي من الشمال، والحالية تخرج لليمين.
        float from = forward ? -img.getWidth() : img.getWidth();
        img.animate().cancel();
        img.setTranslationX(from);
        show(true);
        img.animate().translationX(0f).setDuration(220)
                .setInterpolator(new DecelerateInterpolator()).start();
        // بعد التنقل لازم شريط القارئ يعرض سورة الصفحة الجديدة.
        refreshPlayer();
    }

    /** للاختبارات: الصفحة المعروضة دلوقتي. */
    int currentPageForTest() {
        return page;
    }

    /** للاختبارات: حدود الحبر المقاسة للصفحة المعروضة. */
    float[] inkBoundsForTest() {
        return inkBounds;
    }

    private void show(boolean animated) {
        final int p = page;
        img.setColorFilterOf(null);   // مفيش فلتر ليلي على الصفحة المطبوعة
        // الصفحة المعروضة بتتجهّز مرة واحدة: التلوين والقياسات في الخلفية، والـmain thread
        // بيعمل حاجة واحدة بس — يحط الصورة ويطبّق القص. قبل كده كان بياخد ~١٠٠ مللي
        // و٤٫٧ مليون بكسل على الـmain thread مع كل تقليبة، ومرتين في مسار التحميل.
        PagePrep ready = prepCache.get(p);
        Bitmap tinted = tintCache.get(p);
        // القص بيتطبق من تجهيز الصفحة نفسها مهما كان التلوين موجود أو لأ: التلوين
        // ممكن يتشال من الكاش (حد ٤٠ ميجا = صفحتين)، ولو استنينا الاتنين مع بعض
        // الصفحة بتترسم بقص الصفحة اللي قبلها — وده اللي كان بيطلع إطار مقطوع.
        img.setPage(tinted != null ? tinted : cache.get(p));
        if (ready != null) {
            applyPrep(ready);
            final FrameLayout area0 = pageAreaView;
            if (area0 != null) area0.post(new Runnable() {
                @Override
                public void run() {
                    applyPageCrop();
                }
            });
        }
        // التلوين الناقص (أو الصفحة الجديدة) بيتجهّز في الخلفية وبيتطبق لما يوصل.
        prepAsync(p);
        // الصفحة بتتقص على إطار النص، فاللي كان مطبوع فوق وتحت الإطار بنكتبه إحنا:
        // أسماء السور فوق يمين وشمال، والجزء فوق، ورقم الصفحة تحت.
        updateHeaders(p);
        // اتجاه LTR عشان الرقمين مايتعكسوش في الواجهة العربي: يظهر «٥٩٨ / ٦٠٤» مش «٦٠٤ / ٥٩٨»
        indicator.setText(Text.num(p));
        prefs.setMushafPage(p);
        syncResumePrefs(p);
        prefetch(p + 1);
        prefetch(p - 1);
    }

    private void prefetch(final int p) {
        if (p < 1 || p > PAGES || prepCache.get(p) != null) return;
        // تحميل + تلوين + قياس مقدمًا، فالتقليبة اللي بعدها بتلاقي الصفحة جاهزة.
        prepAsync(p);
    }

    private Bitmap load(int p) {
        Bitmap b = cache.get(p);
        if (b != null) return b;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inPreferredConfig = Bitmap.Config.RGB_565;
        // الصور المضمّنة بس. مفيش أي مصدر تاني للصفحات، عشان التظليل
        // محسوب على الحزمة دي بالظبط ومينفعش صورة تانية تاخد مكانها بصمت.
        try (InputStream in = getAssets().open(MushafPages.assetPath(p))) {
            b = BitmapFactory.decodeStream(in, null, o);
        } catch (Exception e) {
            b = null;
        }
        if (b == null) {
            // بديل الاختبارات: Robolectric مش بيفك WebP. على الجهاز الـWebP بيتفك
            // عادي فالفرع ده مش بيشتغل أبدًا في التطبيق الحقيقي.
            try (InputStream in = getAssets().open(MushafPages.testPngPath(p))) {
                b = BitmapFactory.decodeStream(in, null, o);
            } catch (Exception ignored) {
            }
        }
        if (b != null) cache.put(p, b);
        return b;
    }

    /** وضع ليلي: قلب الإضاءة مع الحفاظ على درجة اللون (نص أبيض، خلفية غامقة، الزخارف بألوانها). */
    private ColorMatrixColorFilter nightFilter() {
        ColorMatrix m = new ColorMatrix(new float[]{
                0.574f, -1.430f, -0.144f, 0, 255,
                -0.426f, -0.430f, -0.144f, 0, 255,
                -0.426f, -1.430f, 0.856f, 0, 255,
                0, 0, 0, 1, 0});
        return new ColorMatrixColorFilter(m);
    }

    private int surahOfPage(int p) {
        String s = surahName[p];
        QuranData d = QuranData.get();
        if (s != null) {
            for (QuranData.Surah x : d.surahs()) {
                if (x.name.equals(s)) return x.n;
            }
        }
        // مفيش اسم سورة للصفحة: ناخد أول آية فيها من ملف المستطيلات (الحقيقة الأرضية).
        // ممنوع نرجّع ١ — ده كان بيخلي أي صفحة مش معروفة تشغّل الفاتحة.
        int[] first = firstAyahOnPage(p);
        return first == null ? 0 : first[0];
    }

    /** أول آية على الصفحة من ملف المستطيلات: {سورة، آية} أو null. */
    private int[] firstAyahOnPage(int p) {
        float[][] unused = null;
        try {
            if (ayahRects == null) {
                java.io.InputStream in = getAssets().open("mushaf_ayah_rects.json");
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                in.close();
                ayahRects = new org.json.JSONObject(bo.toString("UTF-8"));
            }
            org.json.JSONObject pgObj = ayahRects.optJSONObject(String.valueOf(p));
            if (pgObj == null) return null;
            java.util.Iterator<String> it = pgObj.keys();
            int bestS = 0, bestA = 0;
            while (it.hasNext()) {
                String k = it.next();
                String[] parts = k.split(":");
                int s = Integer.parseInt(parts[0]), a = Integer.parseInt(parts[1]);
                if (bestS == 0 || s < bestS || (s == bestS && a < bestA)) {
                    bestS = s;
                    bestA = a;
                }
            }
            return bestS == 0 ? null : new int[]{bestS, bestA};
        } catch (Throwable t) {
            return null;
        }
    }

    /** الآية اللي المستخدم داس عليها في الصفحة دي (إحداثيات نسبية)، أو null. */
    private int[] ayahAt(float x, float y) {
        try {
            if (ayahRects == null) firstAyahOnPage(page);   // بيحمّل الملف
            return AyahRects.at(ayahRects, page, x, y);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * آية البداية للزرار: لو التلاوة شغالة على آية في الصفحة اللي قدامه نكمّل منها،
     * وإلا نبدأ من أول آية في الصفحة. المقارنة بالصفحة مش بالسورة، عشان صفحة تانية
     * من نفس السورة تبدأ من أولها هي كمان.
     */
    private int[] ayahOnPageToStart() {
        if (QuranPlaybackService.active && QuranPlaybackService.playing
                && pageForAyah(QuranPlaybackService.surahNo, QuranPlaybackService.ayahNo) == page) {
            return new int[]{QuranPlaybackService.surahNo, QuranPlaybackService.ayahNo};
        }
        int[] first = firstAyahOnPage(page);
        if (first != null) return first;
        return new int[]{surahOfPage(page), 1};
    }

    /** آخر آية في الصفحة المعروضة من التخطيط (السورة والآية). */
    private int[] lastAyahOnPage(int pg) {
        try {
            loadLayout();
            JSONArray lines = layoutPages.optJSONArray(String.valueOf(pg));
            if (lines == null || lines.length() == 0) return null;
            JSONArray l = lines.getJSONArray(lines.length() - 1);
            return new int[]{l.getInt(2), l.getInt(3)};
        } catch (Throwable t) {
            return null;
        }
    }

    private long lastAyahModeAt;

    /**
     * شاشة المصحف بتقرا آية بآية دايمًا: لو التشغيل جاي من شاشة الاستماع بوضع «سورة كاملة»،
     * بنحوّله آية بآية من نفس الآية وبنفس القارئ — عشان التظليل يمشي مع الصوت.
     */
    private void forceAyahMode() {
        if (!QuranPlaybackService.active || !QuranPlaybackService.playing) return;
        if (!QuranPlaybackService.singleFile) return;
        long now = System.currentTimeMillis();
        if (now - lastAyahModeAt < 8000) return;
        lastAyahModeAt = now;
        QuranData d = QuranData.get();
        if (d != null && QuranPlaybackService.reciterName != null) {
            for (QuranData.Reciter r : d.reciters()) {
                if (r.name != null && r.name.equals(QuranPlaybackService.reciterName)) {
                    prefs.setQuranReadReciter(r.id);
                    break;
                }
            }
        }
        playFrom(QuranPlaybackService.surahNo, QuranPlaybackService.ayahNo);
    }

    /** يشغّل من آية معيّنة: يسجّل السورة/الآية، ويتأكد إن القارئ آية بآية. */
    private void playFrom(int surah, int ayah) {
        if (surah <= 0 || ayah <= 0) {
            android.widget.Toast.makeText(this, "مش عارف آية الصفحة دي",
                    android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        QuranData d = QuranData.get();
        // المصحف بيقرا بقارئ القراءة، مش بقارئ الاستماع.
        QuranData.Reciter rec = d.reciter(prefs.getQuranReadReciter());
        if (rec == null || !rec.isAyahMode()) {
            // القرّاء «سورة كاملة» ملهمش تزامن آية بآية — منشغّلهمش من المصحف.
            QuranData.Reciter pick = null;
            for (QuranData.Reciter r : d.reciters()) {
                if (r.isAyahMode()) { pick = r; break; }
            }
            if (pick == null) {
                android.widget.Toast.makeText(this, "مفيش قارئ آية بآية متاح",
                        android.widget.Toast.LENGTH_SHORT).show();
                return;
            }
            prefs.setQuranReadReciter(pick.id);
            android.widget.Toast.makeText(this, "بنقرا مع " + pick.name + " (آية بآية)",
                    android.widget.Toast.LENGTH_SHORT).show();
        }
        prefs.setQuranSurah(surah);
        prefs.setQuranAyah(ayah);
        int[] last = lastAyahOnPage(page);
        QuranPlaybackService.play(this, surah, ayah,
                last == null ? 0 : last[0], last == null ? 0 : last[1],
                prefs.getQuranReadReciter());
        refreshPlayer();
    }


    /** أول صفحة في المصحف تبدأ فيها السورة. */
    public static int pageOfSurah(android.content.Context c, int surah) {
        try (InputStream in = c.getAssets().open("mushaf/pages.json")) {
            byte[] buf = new byte[in.available()];
            int r = in.read(buf);
            JSONObject o = new JSONObject(new String(buf, 0, r, "UTF-8"));
            return o.getJSONObject("surahPage").optInt(String.valueOf(surah), 1);
        } catch (Exception e) {
            return 1;
        }
    }

    /** أول صفحة في المصحف تبدأ فيها الجزء. */
    public static int pageOfJuz(android.content.Context c, int juz) {
        try (InputStream in = c.getAssets().open("mushaf/pages.json")) {
            byte[] buf = new byte[in.available()];
            int r = in.read(buf);
            JSONObject o = new JSONObject(new String(buf, 0, r, "UTF-8"));
            JSONArray arr = o.getJSONArray("pages");
            int best = 1;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject e = arr.getJSONObject(i);
                if (e.getInt("j") == juz) {
                    best = e.getInt("p");
                    break;
                }
            }
            return best;
        } catch (Exception e) {
            return 1;
        }
    }

    private void loadMeta() {
        try (InputStream in = getAssets().open("mushaf/pages.json")) {
            byte[] buf = new byte[in.available()];
            int r = in.read(buf);
            JSONObject o = new JSONObject(new String(buf, 0, r, "UTF-8"));
            JSONArray arr = o.getJSONArray("pages");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject e = arr.getJSONObject(i);
                int p = e.getInt("p");
                if (p < 1 || p > PAGES) continue;
                juzName[p] = "الجزء " + juzArabic(e.getInt("j"));
                surahName[p] = "سورة " + e.getString("sn");
            }
        } catch (Exception ignored) {
        }
    }

    private static String juzArabic(int j) {
        String[] names = {"", "الأول", "الثاني", "الثالث", "الرابع", "الخامس", "السادس", "السابع",
                "الثامن", "التاسع", "العاشر", "الحادي عشر", "الثاني عشر", "الثالث عشر",
                "الرابع عشر", "الخامس عشر", "السادس عشر", "السابع عشر", "الثامن عشر",
                "التاسع عشر", "العشرون", "الحادي والعشرون", "الثاني والعشرون",
                "الثالث والعشرون", "الرابع والعشرون", "الخامس والعشرون", "السادس والعشرون",
                "السابع والعشرون", "الثامن والعشرون", "التاسع والعشرون", "الثلاثون"};
        if (j < 1 || j >= names.length) return Text.num(j);
        return names[j];
    }

    /** نص الترويسة: خط النسخ العادي اللي التطبيق بيستخدمه، من غير أي تسمين. */
    private TextView headerText() {
        TextView t = new TextView(this);
        t.setTextColor(GOLD_INK);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setIncludeFontPadding(false);
        t.setClickable(false);
        t.setFocusable(false);
        try {
            t.setTypeface(getResources().getFont(R.font.naskh_regular));
        } catch (Throwable ignored) {
        }
        return t;
    }

    /**
     * شرايط الهامش في وضع «النص فقط»: الفراغ اللي فوق الصفحة بياخد اسم السورة (يسار)
     * والجزء (يمين)، والفراغ اللي تحت بياخد رقم الصفحة في النص — زي طبعة المصحف.
     * بتتحط في منطقة الصفحة مش جوه الطبقة المقصوصة، فمستحيل تيجي فوق الصفحة.
     */
    private void placeMarginLabels(int w, int h, int boxH, int mT) {
        if (pageAreaView == null) return;
        boolean on = chromeHidden && fsMode == 3;
        if (marginLabels == null) {
            marginLabels = new MarginLabelsView(this);
            pageAreaView.addView(marginLabels, new FrameLayout.LayoutParams(0, 0));
        }
        marginLabels.setVisibility(on ? View.VISIBLE : View.GONE);
        if (!on) return;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) marginLabels.getLayoutParams();
        if (lp.width != w || lp.height != h || lp.leftMargin != 0 || lp.topMargin != 0) {
            lp.width = w;
            lp.height = h;
            lp.leftMargin = 0;
            lp.topMargin = 0;
            lp.gravity = Gravity.TOP | Gravity.LEFT;
            marginLabels.setLayoutParams(lp);
        }
        // الشرايط من الصفحة المطبوعة نفسها — مفيش أي كتابة من التطبيق.
        if (marks != null && marksPage == page) {
            marginLabels.setMarks(marks.surah, marks.juz, marks.number);
        } else {
            marginLabels.setMarks(null, null, null);
        }
        marginLabels.setBands(Math.max(0, mT), mT, mT + boxH, dp(22), pageScale);
    }



    /** بيحط اسم السورة والجزء ورقم الصفحة في مكانهم المطبوع بالظبط، بمقاس متساوي مع الصفحة. */
    private void placeHeaderText() {
        if (hdrSurah == null || pageScale <= 0f) return;
        float pageW = PAGE_W * pageScale, pageH = PAGE_H * pageScale;
        int[] st = printedState.get(page);
        // اسم السورة والجزء بيتكتبوا بس لو بكسل المطبوع بتاعهم اتشال، عشان ميبقوش مكررين.
        boolean sOk = st != null && st[0] == 1;
        boolean jOk = st != null && st[1] == 1;
        // الرقم بيتكتب دايماً إلا لو فيه حبر تابع للإطار في مكانه.
        // الرقم بقى من المطبوع نفسه — مفيش رقم من التطبيق خالص.
        boolean nOk = false;
        hdrSurah.setVisibility(sOk ? View.VISIBLE : View.INVISIBLE);
        hdrJuz.setVisibility(jOk ? View.VISIBLE : View.INVISIBLE);
        hdrNum.setVisibility(nOk ? View.VISIBLE : View.INVISIBLE);
        placeBox(hdrSurah, BOX_S, pageW, pageH, 0.0330f);
        placeBox(hdrJuz, BOX_J, pageW, pageH, 0.0330f);
        placeBox(hdrNum, BOX_N, pageW, pageH, 0.0510f);
    }

    private void placeBox(TextView t, float[] b, float pageW, float pageH, float sizeFrac) {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) t.getLayoutParams();
        int w = Math.round((b[2] - b[0]) * pageW);
        int h = Math.round((b[3] - b[1]) * pageH);
        int left = Math.round(pageOffX + b[0] * pageW);
        int top = Math.round(pageOffY + b[1] * pageH);
        float size = Math.max(10f, pageW * sizeFrac);
        // القياسات زي ما هي؟ مفيش أي نداء. كل setLayoutParams بيطلب إعادة تخطيط،
        // والقص بيتنادى مع كل تخطيط — فالحراسة دي بتقطع أي احتمال لدورة
        // تخطيط ↔ قص ↔ تخطيط (وهي اللي كانت بتخلّي بعض الصفحات تتعلّق في بيئة الاختبار).
        if (lp.width == w && lp.height == h && lp.leftMargin == left && lp.topMargin == top
                && Math.abs(t.getTextSize() - size) < 0.01f) {
            return;
        }
        lp.width = w;
        lp.height = h;
        lp.leftMargin = left;
        lp.topMargin = top;
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        t.setLayoutParams(lp);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size);
    }

    /**
     * بيمسح العنصر المطبوع من بكسل الصفحة. بيرجع ١ لو اتمسح، ٠ لو المكان فاضي،
     * ٢ لو فيه حبر واصل لحد المستطيل (يعني جزء من الإطار) — ساعتها منلمسوش خالص.
     */
    /** أول صف فيه حبر في نص الصفحة (زخرفة الإطار) — الشريط المطبوع كله فوقه. */
    private static int frameTopRow(int[] px, int W, int H) {
        int x0 = Math.round(0.45f * W), x1 = Math.round(0.55f * W);
        int stop = Math.round(0.25f * H);
        for (int y = Math.round(0.01f * H); y < stop; y++) {
            int row = y * W;
            for (int x = x0; x < x1; x++) if (isInkPixel(px[row + x])) return y;
        }
        return Math.round(0.085f * H);
    }

    private static int blankPrinted(int[] px, int W, int H, int[] r) {
        int x0 = Math.max(1, r[0]), x1 = Math.min(W - 2, r[2]);
        int y0 = Math.max(1, r[1]), y1 = Math.min(H - 2, r[3]);
        if (x1 - x0 < 8 || y1 - y0 < 8) return 0;
        int ink = 0, bx0 = x1, bx1 = x0, by0 = y1, by1 = y0;
        for (int y = y0; y <= y1; y++) {
            int row = y * W;
            for (int x = x0; x <= x1; x++) {
                if (!isInkPixel(px[row + x])) continue;
                ink++;
                if (x < bx0) bx0 = x;
                if (x > bx1) bx1 = x;
                if (y < by0) by0 = y;
                if (y > by1) by1 = y;
            }
        }
        if (ink < 60) return 0;
        // الحبر لازم يكون جوه المستطيل مش واصل لحدوده — لو واصل يبقى ده جزء من الإطار.
        if (bx0 - x0 < 2 || x1 - bx1 < 2 || by0 - y0 < 2 || ink > 15000) return 2;
        int fill = px[0];
        for (int y = y0; y <= y1; y++) {
            int row = y * W;
            for (int x = x0; x <= x1; x++) px[row + x] = fill;
        }
        return 1;
    }

    private static boolean isInkPixel(int c) {
        if ((c >>> 24) < 60) return false;
        int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
        return (r * 30 + g * 59 + b * 11) / 100 < 205;
    }

    private int dp(float v) {
        return Ui.dp(this, v);
    }

    /** إطار الصفحة بنسبة أبعاد الصورة الأصلية. */
    private static class MushafFrame extends FrameLayout {
        private static final float RATIO = 1824f / 1185f;

        MushafFrame(android.content.Context c) {
            super(c);
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int w = MeasureSpec.getSize(widthSpec);
            int h = MeasureSpec.getSize(heightSpec);
            int tw = (int) Math.min(w, h / RATIO);
            int th = (int) (tw * RATIO);
            super.onMeasure(MeasureSpec.makeMeasureSpec(tw, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(th, MeasureSpec.EXACTLY));
        }
    }

    @Override
    protected void onDestroy() {
        ptick.removeCallbacks(prun);
        super.onDestroy();
    }
}
