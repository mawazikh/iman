package com.store.iman;

import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * شاشة الأذكار الرئيسية: ستة مربعات بس. كل مربع بيفتح صفحة القسم.
 * العدادات بتتصفّر عند الدخول على الشاشة دي.
 */
public class AdhkarActivity extends BaseActivity {

    @Override
    protected String screenTitle() {
        return "الأذكار";
    }

    /** ترويسة الأذكار: عنوان ذهبي بزخرفة على الجانبين، على نفس خلفية الصفحة الغامقة. */
    @Override
    protected View topBar() {
        FrameLayout bar = new FrameLayout(this);
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        bar.setBackgroundColor(0xFF0A2822);
        int v = dp(10);
        bar.setPadding(dp(12), v, dp(12), v);

        TextView title = Ui.text(this, screenTitle(), 22f, 0xFFE6C98C, true);
        title.setGravity(android.view.Gravity.CENTER);
        bar.addView(title, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.CENTER));

        // زخرفة ذهبية على يمين وشمال العنوان: خط رفيع + معيّن
        for (int side = 0; side < 2; side++) {
            LinearLayout orn = new LinearLayout(this);
            orn.setOrientation(LinearLayout.HORIZONTAL);
            orn.setGravity(android.view.Gravity.CENTER_VERTICAL);
            View line = new View(this);
            line.setBackgroundColor(0xFF7A6A3E);
            orn.addView(line, new LinearLayout.LayoutParams(dp(26), Math.max(1, dp(1))));
            View dot = new View(this);
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
            g.setColor(0xFFE6C98C);
            g.setCornerRadius(dp(3));
            dot.setBackground(g);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(5), dp(5));
            dlp.leftMargin = dp(4);
            dlp.rightMargin = dp(4);
            orn.addView(dot, dlp);
            View line2 = new View(this);
            line2.setBackgroundColor(0xFF7A6A3E);
            orn.addView(line2, new LinearLayout.LayoutParams(dp(26), Math.max(1, dp(1))));
            FrameLayout.LayoutParams olp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    android.view.Gravity.CENTER_VERTICAL);
            olp.topMargin = dp(26);
            if (side == 0) olp.leftMargin = dp(14); else olp.rightMargin = dp(14);
            olp.gravity = (side == 0 ? android.view.Gravity.LEFT : android.view.Gravity.RIGHT)
                    | android.view.Gravity.TOP;
            bar.addView(orn, olp);
        }

        TextView back = Ui.text(this, "\u2192", 22f, 0xFFE6C98C, true);
        back.setPadding(dp(6), 0, dp(6), 0);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { goBack(); }
        });
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.RIGHT | android.view.Gravity.CENTER_VERTICAL);
        bar.addView(back, blp);
        return bar;
    }

    /** أيقونات مجسّمة بنفس ستايل الرئيسية (شمس/هلال/مسجد/وسادة/مصحف/ميدالية). */
    /** true = الصفوف تملأ الشاشة (بلاطات طويلة)، false = نِسَب الموكاب (بلاطات مربعة تقريبًا). */
    public static boolean TILES_FILL = true;

    private static final int[] TILE_ICONS = {
            R.drawable.hm_morning, R.drawable.hm_evening, R.drawable.hm_prayer_tile,
            R.drawable.hm_wake, R.drawable.hm_sleep, R.drawable.hm_quran,
            R.drawable.hm_ayah
    };
    /** صفوف الشبكة: الصلاة لوحدها في صف بعرض الشاشة، والباقي اتنين اتنين. */
    private static final int[][] ROWS = {{0, 1}, {2}, {3, 4}, {5, 6}};

    /**
     * ارتفاع البلاطة بالمقاس التصميمي (٧٦ = مقاس الرئيسية بالحرف).
     * كل حاجة تانية بتكبر معاه بنفس النسبة: مربع الأيقونة، حجم الاسم، الهامش.
     */
    public static int TILE_H = 250;

    /** أقل ارتفاع للبلاطة بالمقاس التصميمي — تحت كده الاسم والأيقونة بيتلخبطوا. */
    private static final int TILE_MIN_H = 120;

    /** مسافة الصفوف ببعضها بالمقاس التصميمي. */
    private static final int GAP = 13;

    private int gapPx;
    private int lastTileH = -1;

    @Override
    protected void build(LinearLayout body) {
        Hisn.load(this);
        AdhkarSections.resetAll(prefs);
        body.setBackgroundColor(0xFF0A2822);
        // الشريط السفلي ثابت في كل الصفحات (زي صفحة القسم)
        android.view.ViewParent rp = scroll.getParent();
        if (rp instanceof LinearLayout) ((LinearLayout) rp).addView(bottomBar());

        gapPx = Tiles.dpx(this, GAP);
        int pad = Tiles.dpx(this, 14);
        body.setPadding(pad, gapPx, pad, gapPx);

        // السبعة بلاطات لازم يبانوا كلهم من غير تمرير ومفيش حاجة مستخبية تحت الشريط السفلي:
        // ارتفاع الصف بيتحسب من ارتفاع منطقة التمرير الفعلي (بعد الشريط العلوي والسفلي)،
        // وسقفه TILE_H. أول رسمة بتتحسب بمقاس الشاشة وبعد أول تخطيط بتتصحّح على المقاس الحقيقي.
        final LinearLayout bodyRef = body;
        scroll.getViewTreeObserver().addOnGlobalLayoutListener(
                new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
                    @Override
                    public void onGlobalLayout() {
                        fitRows(bodyRef);
                    }
                });
        fillRows(body, Tiles.dpx(this, TILE_H));
    }

    /** ارتفاع الصف على قد المساحة المتاحة بالظبط، وبسقف TILE_H. */
    private void fitRows(LinearLayout body) {
        int vh = scroll.getHeight();
        if (vh <= 0) return;
        int avail = vh - body.getPaddingTop() - body.getPaddingBottom()
                - (ROWS.length - 1) * gapPx;
        int cap = Tiles.dpx(this, TILE_H);
        int th = Math.min(avail / ROWS.length, cap);
        th = Math.max(th, Math.min(cap, Tiles.dpx(this, TILE_MIN_H)));
        if (th == lastTileH) return;
        lastTileH = th;
        fillRows(body, th);
    }

    /** بيعيد بناء الصفوف بارتفاع صف معيّن بالبكسل. */
    private void fillRows(LinearLayout body, int tileH) {
        body.removeAllViews();

        // البلاطة وحدة واحدة بتكبر مع بعضها: الارتفاع والأيقونة والاسم بنفس نسبة الرئيسية.
        final float k = tileH / Tiles.designScale(this) / 76f;
        // عرض البلاطة ثابت (نص الشاشة) — الطول بس هو اللي بيكبر، فالأيقونة والاسم ليهم سقف
        // عشان الاسم ما يتقصّش ولا الأيقونة تاكل مكانه.
        float designW = getResources().getDisplayMetrics().widthPixels / Tiles.designScale(this);
        final float tileWDesign = (designW - 28f - GAP) / 2f;
        int iconBox = Math.min(Math.round(61 * k), Math.round(tileWDesign * 0.34f));
        float labelPx = Math.min(20f * k, tileWDesign * 0.10f);
        final int gap = gapPx;

        // المجموعة متوسّطة رأسيًا: فراغ واحد فوق وواحد تحت، والصفوف ملزوقة بمسافة الرئيسية.
        View top = new View(this);
        top.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        body.addView(top);

        for (int r = 0; r < ROWS.length; r++) {
            int[] spec = ROWS[r];
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            row.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, tileH);
            if (r > 0) rlp.topMargin = gap;
            row.setLayoutParams(rlp);
            for (int c = 0; c < spec.length; c++) {
                final int index = spec[c];
                View.OnClickListener clk = new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        openSection(index);
                    }
                };
                // الصلاة لوحدها في صف بعرض الشاشة: بلاطة عريضة بعرض الصف كله،
                // والأيقونة والاسم متوسّطين جواها.
                View tile = spec.length == 1
                        ? Tiles.tileWide(this, AdhkarSections.LABELS[index], TILE_ICONS[index],
                            labelPx, ViewGroup.LayoutParams.MATCH_PARENT, iconBox, clk)
                        : Tiles.tile(this, AdhkarSections.LABELS[index], TILE_ICONS[index],
                            labelPx, ViewGroup.LayoutParams.MATCH_PARENT, false, false, iconBox, clk);
                tile.setContentDescription(AdhkarSections.LABELS[index]);
                LinearLayout.LayoutParams tlp = spec.length == 1
                        ? new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                        : new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                if (c > 0) tlp.setMarginStart(gap);
                tile.setLayoutParams(tlp);
                row.addView(tile);
            }
            body.addView(row);
        }
        View bottom = new View(this);
        bottom.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        body.addView(bottom);
    }

    private void openSection(int index) {
        Intent in = new Intent(this, AdhkarSectionActivity.class);
        in.putExtra(AdhkarSectionActivity.EXTRA_SECTION, index);
        startActivity(in);
    }

    /** شريط سفلي ثابت زي صفحة القسم: الرئيسية / الإعدادات. */
    private View bottomBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        bar.setBackgroundColor(0xFF0F3431);
        bar.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(57)));
        bar.addView(navTab("الرئيسية", R.drawable.hm_nav_home, 0xFFE5DFB6, false, MainActivity.class));
        bar.addView(navTab("الإعدادات", R.drawable.hm_nav_settings, 0x99E5DFB6, false, SettingsActivity.class));
        return bar;
    }

    private View navTab(String label, int icon, int color, boolean active, final Class<?> target) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        View ind = new View(this);
        ind.setBackgroundColor(active ? 0xFFD4CC9B : 0x00000000);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(51), dp(2));
        ip.topMargin = dp(1);
        col.addView(ind, ip);

        ImageView iv = new ImageView(this);
        iv.setImageResource(icon);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams ivp = new LinearLayout.LayoutParams(dp(20), dp(21));
        ivp.topMargin = dp(6);
        col.addView(iv, ivp);

        TextView tv = Ui.text(this, label, 10f, color, active);
        tv.setGravity(android.view.Gravity.CENTER);
        tv.setPadding(0, dp(4), 0, 0);
        col.addView(tv);

        if (target != null) {
            col.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new android.content.Intent(AdhkarActivity.this, target));
                }
            });
        }
        return col;
    }
}
