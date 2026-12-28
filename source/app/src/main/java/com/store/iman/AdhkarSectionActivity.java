package com.store.iman;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * صفحة قسم واحد من الأذكار: عنوان القسم في الشريط العلوي، وقايمة أذكاره بعدّاد لكل ذكر.
 * الرجوع بيرجّع لشاشة المربعات.
 */
public class AdhkarSectionActivity extends BaseActivity {

    public static final String EXTRA_SECTION = "section";

    private int tab = AdhkarSections.TAB_MORNING;

    private LinearLayout listBox;
    private java.util.List<Hisn.Chapter> shown = new java.util.ArrayList<Hisn.Chapter>();
    private String shownToken = "";

    /** نفس ترويسة شاشة الأقسام: عنوان ذهبي بزخرفة على الجانبين. */
    @Override
    protected View topBar() {
        FrameLayout bar = new FrameLayout(this);
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        bar.setBackgroundColor(0xFF0A2822);
        int v = dp(10);
        bar.setPadding(dp(12), v, dp(12), v);

        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER);
        TextView title = Ui.text(this, screenTitle(), 22f, 0xFFD9BA74, true);
        title.setGravity(Gravity.CENTER);
        center.addView(title);
        pageLabel = Ui.text(this, "", 12.5f, 0xFFF1E9D6, false);
        pageLabel.setGravity(Gravity.CENTER);
        center.addView(pageLabel);
        bar.addView(center, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));

        // مربع أيقونة صغير على الشمال
        FrameLayout left = new FrameLayout(this);
        android.graphics.drawable.GradientDrawable lg = new android.graphics.drawable.GradientDrawable();
        lg.setCornerRadius(dp(10));
        lg.setColor(0x1AF1E9D6);
        lg.setStroke(Math.max(1, dp(1)), 0x59D9BA74);
        left.setBackground(lg);
        TextView star = Ui.text(this, "\u2726", 15f, 0xFFD9BA74, true);
        star.setGravity(Gravity.CENTER);
        left.addView(star, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(dp(34), dp(34),
                Gravity.LEFT | Gravity.TOP);
        llp.leftMargin = dp(14);
        llp.topMargin = dp(2);
        bar.addView(left, llp);

        FrameLayout right = new FrameLayout(this);
        android.graphics.drawable.GradientDrawable rg = new android.graphics.drawable.GradientDrawable();
        rg.setCornerRadius(dp(10));
        rg.setColor(0x1AF1E9D6);
        rg.setStroke(Math.max(1, dp(1)), 0x59D9BA74);
        right.setBackground(rg);
        TextView back = Ui.text(this, "\u203A", 20f, 0xFFD9BA74, true);
        back.setGravity(Gravity.CENTER);
        right.addView(back, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        right.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { goBack(); }
        });
        FrameLayout.LayoutParams rlp = new FrameLayout.LayoutParams(dp(34), dp(34),
                Gravity.RIGHT | Gravity.TOP);
        rlp.rightMargin = dp(14);
        rlp.topMargin = dp(2);
        bar.addView(right, rlp);
        return bar;
    }

    @Override
    protected String screenTitle() {
        int t = tab;
        if (t < 0 || t >= AdhkarSections.COUNT) t = AdhkarSections.TAB_MORNING;
        return AdhkarSections.TITLES[t];
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Intent in = getIntent();
        if (in != null) {
            tab = in.getIntExtra(EXTRA_SECTION, AdhkarSections.TAB_MORNING);
        }
        if (tab < 0 || tab >= AdhkarSections.COUNT) tab = AdhkarSections.TAB_MORNING;
        super.onCreate(savedInstanceState);
    }

    @Override
    protected void build(LinearLayout body) {
        Hisn.load(this);

        body.setBackgroundColor(0xFF0E2B26);
        // مساحة تحت عشان الشريط السفلي الثابت ما يغطّيش آخر كارت
        body.setPadding(dp(14), dp(14), dp(14), 0);
        bodyBox = body;
        listBox = Ui.column(this);
        addButtonHolder = Ui.column(this);
        body.addView(listBox);

        // الشريط السفلي زي باقي الشاشات (ثابت تحت) + زر «عدّ» مثبّت فوقه دايماً
        android.view.ViewParent rp = scroll.getParent();
        if (rp instanceof LinearLayout) {
            LinearLayout root = (LinearLayout) rp;
            // أشرطة الشاشة: بتختفي كلها في وضع الشاشة الكاملة لصفحة الملك وآية الكرسي
            // الجذر عند BaseActivity: [الشريط العلوي، منطقة التمرير] — مفيش فاصل.
            // اللي بيتخفي هو الشريط العلوي بس، ومنطقة التمرير عمرها ما تتخفي.
            fsTop = root.getChildAt(0);
            View bb = bottomBar();
            fsBottom = bb;
            root.addView(bb);
            LinearLayout dock = new LinearLayout(this);
            dock.setOrientation(LinearLayout.VERTICAL);
            dock.setBackgroundColor(0xFF0E2B26);
            dock.setPadding(dp(14), 0, dp(14), dp(6));
            dock.addView(addButtonHolder);
            fsDock = dock;
            root.addView(dock, root.getChildCount() - 1);
        }

        show(tab);
    }

    private void show(int tab) {
        this.tab = tab;
        listBox.removeAllViews();
        // الملك وآية الكرسي بياخدوا الشاشة زي المصحف بالظبط: مفيش هامش ١٤dp على
        // الجناب ولا فرق في لون الخلفية. باقي الأقسام زي ما هي.
        boolean quran = AdhkarSections.isQuran(tab);
        bodyBox.setPadding(quran ? 0 : dp(14), quran ? 0 : dp(14), quran ? 0 : dp(14), 0);
        bodyBox.setBackgroundColor(quran ? 0xFF1A4A40 : 0xFF0E2B26);

        if (!Hisn.isLoaded()) {
            LinearLayout err = Ui.card(this);
            err.addView(Ui.note(this, "ملف الأذكار مش مقروء من التطبيق."));
            listBox.addView(err);
            return;
        }
        if (AdhkarSections.isQuran(tab)) {
            showQuran(tab);
        } else {
            showSection(tab);
        }
    }

    // ---------------- أذكار: ذكر واحد في الشاشة ----------------

    /** ذكر واحد في القائمة المسطّحة (بعد فكّ التسبيح المقسّم). */
    private static class Item {
        final String text;
        final String reference;
        final int repeat;
        final String key;
        /** مفتاح المحتوى «باب:ذكر#جزء» في assets/adhkar/dhikr_extra.json. */
        final String contentKey;

        Item(String text, String reference, int repeat, String key, String contentKey) {
            this.text = text;
            this.reference = reference;
            this.repeat = repeat;
            this.key = key;
            this.contentKey = contentKey;
        }
    }

    private static final int BG_DARK = 0xFF0E2B26;
    private static final int CARD_BG = 0xFF10302A;
    private static final int SOFT_BG = 0xFF14332C;
    private static final int GOLD = 0xFFD9BA74;
    private static final int CREAM = 0xFFF1E9D6;
    private static final int GOLD_LINE = 0x59D9BA74;

    private final java.util.List<Item> items = new java.util.ArrayList<Item>();
    private int pos = 0;
    /** كارت الذكر الحالي — للتست بس. */
    View cardForTest;

    /** سحب بالإصبع: نفس قاعدة المصحف (٤٠dp أفقي وأكتر من الرأسي)، وRTL: يمين = اللي بعده. */
    private android.view.GestureDetector swipeGd;

    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent ev) {
        if (swipeGd == null) {
            swipeGd = new android.view.GestureDetector(this, new android.view.GestureDetector.SimpleOnGestureListener() {
                @Override public boolean onDown(android.view.MotionEvent e) { return true; }

                @Override public boolean onFling(android.view.MotionEvent e1, android.view.MotionEvent e2, float vx, float vy) {
                    flingsForTest++;
                    if (e1 == null || e2 == null) return false;
                    float dx = e2.getX() - e1.getX();
                    float dy = e2.getY() - e1.getY();
                    if (Math.abs(dx) < dp(40) || Math.abs(dx) < Math.abs(dy)) return false;
                    if (tab == AdhkarSections.TAB_MULK) {
                        // صفحات الملك ٣: يمين = اللي بعدها (RTL)، وشمال = اللي قبلها
                        int want = mulkIndex + (dx > 0 ? 1 : -1);
                        if (want >= 0 && want < PAGES_MULK.length) showMulkPage(want);
                        return true;
                    }
                    step(dx > 0);
                    return true;
                }
            });
        }
        touchesForTest++;
        swipeGd.onTouchEvent(ev);
        return super.dispatchTouchEvent(ev);
    }

    /** اتحرّك بالإصبع؟ موجب = لليمين (اللي بعده في RTL)، سالب = للشمال. */
    void step(boolean forward) {
        flingHandled = true;
        if (forward) {
            if (pos < items.size() - 1) { pos++; renderOne(); scrollToTop(); }
        } else {
            if (pos > 0) { pos--; renderOne(); scrollToTop(); }
        }
    }

    /** الـfling عالج اللمسة دي — ما نعدّهاش مرتين. */
    private boolean flingHandled;
    /** عدد الـfling اللي وصلت للـdetector — للتست بس. */
    static int flingsForTest;
    /** عدد اللمسات اللي وصلت للـlistener — للتست بس. */
    static int touchesForTest;
    /** صفحة الذكر الواحد لما يكون طويل (٠ = أول صفحة). */
    private int subPage = 0;
    /** عدد صفحات الذكر الحالي (١ لو قصير). */
    private int partCount = 1;
    private String token = "";
    private TextView pageLabel;
    /** جسم الصفحة (اللي جوه السكرول) — بنقيس عليه المساحة المتاحة. */
    private LinearLayout bodyBox;
    /** مستمع واحد لملء الكارت للمساحة المتاحة (بنشيله قبل ما نضيف واحد جديد). */
    private View.OnLayoutChangeListener fillListener;
    /** حاوية زر «عدّ» بعرض الشاشة تحت صف العداد. */
    private LinearLayout addButtonHolder;
    private org.json.JSONObject extra;

    /** فضل/وقت القول لكل ذكر: assets/adhkar/dhikr_extra.json بمفاتيح «باب:ذكر». */
    private org.json.JSONObject extraOf(String key) {
        org.json.JSONObject o = extraOfExact(key);
        // الكروت المتقسّمة (٣٣/٣٣/٣٣/١) مفتاحها «25:4#2» — الفضل والمصدر بتاع الباب نفسه
        if (o == null && key != null) {
            int i = key.indexOf('#');
            if (i > 0) o = extraOfExact(key.substring(0, i));
        }
        return o;
    }

    private org.json.JSONObject extraOfExact(String key) {
        if (extra == null) {
            try {
                java.io.InputStream in = getAssets().open("adhkar/dhikr_extra.json");
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                in.close();
                org.json.JSONObject root = new org.json.JSONObject(bo.toString("UTF-8"));
                extra = root.has("items") ? root.getJSONObject("items") : root;
            } catch (Throwable t) {
                extra = new org.json.JSONObject();
            }
        }
        return extra.optJSONObject(key);
    }

    private void showSection(int tab) {
        token = AdhkarSections.token(prefs, tab);
        shownToken = token;
        shown = new java.util.ArrayList<Hisn.Chapter>();
        items.clear();

        for (int n : AdhkarSections.CHAPTERS[tab]) {
            Hisn.Chapter chapter = Hisn.chapter(n);
            if (chapter == null) continue;
            shown.add(chapter);
            for (int i = 0; i < chapter.adhkar.size(); i++) {
                Hisn.Dhikr d = chapter.adhkar.get(i);
                if (AdhkarSections.skip(tab, d)) continue;
                String key = AdhkarSections.key(chapter.number, i, token);
                if (chapter.number == 25 && i == 3) {
                    String[] texts = {"سُبْحَانَ اللَّهِ", "الحَمْدُ لِلَّهِ", "اللَّهُ أَكْبَرُ",
                            "لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ المُلْكُ وَلَهُ الحَمْدُ "
                                    + "وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ"};
                    int[] repeats = {33, 33, 33, 1};
                    for (int j = 0; j < texts.length; j++) {
                        String ck = d.fadlKey == null ? null
                                : (j == 0 ? d.fadlKey : d.fadlKey + "#" + (j + 1));
                        items.add(new Item(texts[j], d.reference, repeats[j], key + "|s" + j, ck));
                    }
                    continue;
                }
                items.add(new Item(d.text, d.reference, d.repeat, key, d.fadlKey));
            }
        }
        pos = 0;
        renderOne();
    }

    /** «تُقَالُ مِائَةَ مَرَّةٍ» — صيغة العدد بالعربي. */
    private String repeatLine(int n) {
        String w;
        switch (n) {
            case 1: w = "مَرَّةً وَاحِدَةً"; break;
            case 2: w = "مَرَّتَيْنِ"; break;
            case 3: w = "ثَلَاثَ مَرَّاتٍ"; break;
            case 4: w = "أَرْبَعَ مَرَّاتٍ"; break;
            case 5: w = "خَمْسَ مَرَّاتٍ"; break;
            case 6: w = "سِتَّ مَرَّاتٍ"; break;
            case 7: w = "سَبْعَ مَرَّاتٍ"; break;
            case 8: w = "ثَمَانِيَ مَرَّاتٍ"; break;
            case 9: w = "تِسْعَ مَرَّاتٍ"; break;
            case 10: w = "عَشْرَ مَرَّاتٍ"; break;
            case 33: w = "ثَلَاثًا وَثَلَاثِينَ مَرَّةً"; break;
            case 34: w = "أَرْبَعًا وَثَلَاثِينَ مَرَّةً"; break;
            case 35: w = "خَمْسًا وَثَلَاثِينَ مَرَّةً"; break;
            case 100: w = "مِائَةَ مَرَّةٍ"; break;
            case 1000: w = "أَلْفَ مَرَّةٍ"; break;
            default: w = Text.num(n) + " مَرَّةً"; break;
        }
        return "تُقَالُ " + w;
    }

    /** سطر تحت الكارت: الفاصل الدهبي زي الأصل بالظبط. */
    private View navRule() {
        FrameLayout box = new FrameLayout(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(13));
        box.setLayoutParams(lp);
        box.setContentDescription("الفاصل");
        box.addView(midRule(), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(10), Gravity.CENTER_VERTICAL));
        return box;
    }

    /** خط الفاصل الدهبي بالنقطة في نصه. */
    private View midRule() {
        FrameLayout box = new FrameLayout(this);
        View line = new View(this);
        line.setBackgroundColor(0x55D9BA74);
        FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)), Gravity.CENTER_VERTICAL);
        llp.leftMargin = dp(8);
        llp.rightMargin = dp(8);
        box.addView(line, llp);
        View dot = new View(this);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        g.setColor(GOLD);
        dot.setBackground(g);
        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(dp(7), dp(7), Gravity.CENTER);
        box.addView(dot, dlp);
        return box;
    }

    private void renderOne() {
        if (listBox == null) return;
        listBox.removeAllViews();
        if (items.isEmpty()) {
            LinearLayout err = Ui.card(this);
            err.addView(Ui.note(this, "مفيش أذكار في القسم ده."));
            listBox.addView(err);
            return;
        }
        if (pos < 0) pos = 0;
        if (pos >= items.size()) pos = items.size() - 1;
        Item it = items.get(pos);
        if (pageLabel != null) {
            pageLabel.setText(Text.num(pos + 1) + " من " + Text.num(items.size()));
        }

        // العدّاد وزر «عدّ» ثابتين تحت في كل الأحوال
        String[] ex = extraText(it);
        View rule = navRule();
        View row = bottomRow(it, ex[0], ex[1], ex[2]);
        // نقيس الصف والخط قبل الرسم عشان الكارت ياخد الباقي بالظبط
        int wpx = getResources().getDisplayMetrics().widthPixels - dp(28);
        int uh = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        rule.measure(View.MeasureSpec.makeMeasureSpec(wpx, View.MeasureSpec.EXACTLY), uh);
        row.measure(View.MeasureSpec.makeMeasureSpec(wpx, View.MeasureSpec.EXACTLY), uh);
        int fixed = rule.getMeasuredHeight() + row.getMeasuredHeight() + dp(10);

        View cardView = bigCard(it, fixed);
        cardForTest = cardView;
        // سحب بالإصبع زي صفحات المصحف بالحرف: نفس الشرط (٤٠dp أفقي وأكتر من الرأسي)،
        // وفي RTL السحب لليمين = العنصر اللي بعده. الـlistener بترجع false عشان السكرول
        // الرأسي والعدّاد يفضلوا شغالين زي ما هما.
        final android.view.GestureDetector gd = new android.view.GestureDetector(this,
                new android.view.GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(android.view.MotionEvent e) { return true; }
            @Override public boolean onFling(android.view.MotionEvent e1, android.view.MotionEvent e2, float vx, float vy) {
                flingsForTest++;
                if (e1 == null || e2 == null) return false;
                float dx = e2.getX() - e1.getX();
                float dy = e2.getY() - e1.getY();
                if (Math.abs(dx) < dp(40) || Math.abs(dx) < Math.abs(dy)) return false;
                step(dx > 0);
                return true;
            }
        });
        // اللمس بيتقرا على مستوى الشاشة كلها (dispatchTouchEvent تحت): الـlistener على
        // الكارت ماكانش بيوصل، والطريقة دي ما بتاكلش اللمسة من السكرول ولا من العدّاد.
        if (listBox != null) {
            listBox.setClipChildren(false);
            listBox.setClipToPadding(false);
        }
        listBox.addView(cardView);
        if (PREVIEW_REF_LINE && PREVIEW_KEY != null && PREVIEW_KEY.equals(it.contentKey)
                && PREVIEW_SRC != null && PREVIEW_SRC.length() > 0) {
            TextView rl = Ui.text(this, Text.ar(PREVIEW_SRC), 10f, GOLD, false);
            rl.setGravity(Gravity.CENTER);
            rl.setPadding(dp(20), dp(3), dp(20), dp(3));
            listBox.addView(rl);
        }
        listBox.addView(rule);
        listBox.addView(row);
        View gap = new View(this);
        gap.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(10)));
        listBox.addView(gap);

        // الكارت ياخد المساحة الرأسية المتاحة كلها — بارتفاعات حقيقية بعد الرسم
        final View cardRef = cardView, ruleRef = rule, rowRef = row;
        if (fillListener != null) scroll.removeOnLayoutChangeListener(fillListener);
        fillListener = new View.OnLayoutChangeListener() {
            @Override public void onLayoutChange(View v, int l, int t, int r, int b,
                                                 int ol, int ot, int or, int ob) {
                if (bodyBox == null || ruleRef.getHeight() <= 0 || rowRef.getHeight() <= 0) return;
                int vp = scroll.getHeight() - bodyBox.getPaddingTop() - bodyBox.getPaddingBottom();
                if (vp <= 0) return;
                // بنطرح ارتفاع كل حاجة تانية في الصفحة (الخط + الصف + سطر المرجع لو موجود)
                int others = 0;
                for (int i = 0; i < listBox.getChildCount(); i++) {
                    View c = listBox.getChildAt(i);
                    if (c != cardRef) others += c.getHeight();
                }
                int target = vp - others - dp(2);
                ViewGroup.LayoutParams lp = cardRef.getLayoutParams();
                if (target < dp(120) || Math.abs(target - lp.height) < dp(2)) return;
                lp.height = target;
                cardRef.setLayoutParams(lp);
            }
        };
        scroll.addOnLayoutChangeListener(fillListener);
    }

    /** {نص البوكس، عنوانه، سطر المصدر} — فاضي لو مفيش حاجة تُعرض. */
    /** معاينة (اختبارات بس): بوكس مؤقت لمفتاح معيّن — مش جزء من محتوى التطبيق. */
    static String PREVIEW_KEY = null, PREVIEW_BODY = null, PREVIEW_SRC = null;
    /** معاينة: سطر مرجع صغير تحت الكارت بدل البوكس. */
    static boolean PREVIEW_REF_LINE = false;

    private String[] extraText(Item it) {
        if (PREVIEW_KEY != null && (PREVIEW_KEY.equals("*") || PREVIEW_KEY.equals(it.contentKey))) {
            return new String[]{PREVIEW_BODY == null ? "" : PREVIEW_BODY, "",
                    PREVIEW_SRC == null ? "" : PREVIEW_SRC};
        }
        org.json.JSONObject o = it.contentKey == null ? null : extraOf(it.contentKey);
        // البوكس في كل كارت: العنوان موجود حتى لو مفيش نص فضل ولا مصدر
        if (o == null) return new String[]{"", "",
                it.reference == null ? "" : it.reference};
        String fadl = clean(o.isNull("fadl") ? "" : o.optString("fadl", ""));
        String src = clean(o.isNull("fadl_source") ? "" : o.optString("fadl_source", ""));
        String time = clean(o.isNull("time") ? "" : o.optString("time", ""));
        String timeRef = clean(o.isNull("time_ref") ? "" : o.optString("time_ref", ""));
        // في أبواب الفضل نص الفضل هو نفسه نص الذكر: نعتبره مفيش فضل ونستخدم وقت القول
        if (fadl.length() > 0 && sameText(fadl, it.text)) fadl = "";
        if (fadl.length() > 0) return new String[]{fadl, "", src};
        // مفيش عنوان في الكارت: المالك طلب شيل سطر «فضل الذكر» من كل الكروت في كل الأقسام
        // مفيش فضل → وقت القول الحقيقي من الحديث، وتحته المرجع زي سطر المصدر
        if (time.length() > 0) return new String[]{time, "", timeRef};
        // لحد ما ملف المحتوى الجديد يوصل: عنوان الباب القديم زي ما هو
        String ctx = clean(o.isNull("context") ? "" : o.optString("context", ""));
        if (ctx.length() > 0) return new String[]{ctx, "", ""};
        // مفيش فضل ولا وقت: لو المرجع نفسه فيه نص حديث بين علامتي تنصيص وبعده الإسناد،
        // بنفصلهم: نص الفضل أبيض والإسناد دهبي — من غير ما نتغيّر كلمة.
        String ref = it.reference == null ? "" : it.reference;
        int q = ref.lastIndexOf('"');
        if (q > 0 && q < ref.length() - 1) {
            String hadith = ref.substring(0, q + 1).trim();
            String cite = ref.substring(q + 1).trim();
            if (hadith.length() > 20 && cite.length() > 0 && cite.length() < 40) {
                return new String[]{hadith, "", cite};
            }
        }
        return new String[]{"", "", ref};
    }

    /** قيم JSON الفاضية بترجع "null" كنص — بنشيلها. */
    private static String clean(String v) {
        if (v == null) return "";
        String t = v.trim();
        if (t.equalsIgnoreCase("null")) return "";
        return t;
    }

    /** مقارنة بعد شيل التشكيل والمسافات — النصين متطابقين أو واحد جوه التاني. */
    private static boolean sameText(String a, String b) {
        String x = bare(a), y = bare(b);
        if (x.length() == 0 || y.length() == 0) return false;
        return x.equals(y) || x.contains(y) || y.contains(x);
    }

    private static String bare(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0x064B && c <= 0x0652) continue;
            if (c == 0x0640) continue;
            if (Character.isWhitespace(c)) continue;
            b.append(c);
        }
        return b.toString();
    }

    private static String firstNonEmpty(String a, String b) {
        if (a != null && a.trim().length() > 0) return a;
        return b == null ? "" : b;
    }

    private View circleButton(boolean shareIcon, View.OnClickListener click) {
        FrameLayout box = new FrameLayout(this);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        g.setColor(SOFT_BG);
        box.setBackground(g);
        box.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        if (shareIcon) {
            android.widget.ImageView iv = new android.widget.ImageView(this);
            iv.setImageResource(R.drawable.ic_share);
            iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            iv.setColorFilter(new android.graphics.PorterDuffColorFilter(
                    GOLD, android.graphics.PorterDuff.Mode.SRC_IN));
            box.addView(iv, new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER));
        } else {
            TextView t = Ui.text(this, "\u2715", 17f, 0xFFE5DFB6, true);
            t.setGravity(Gravity.CENTER);
            box.addView(t, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        box.setOnClickListener(click);
        return box;
    }

    /** تلاشي رأسي فوق أي منطقة بتسكرول، بيختفي لما توصل لآخرها. */
    private android.widget.ImageView fadeOverlay(android.view.ViewGroup host, int color, int h) {
        android.widget.ImageView iv = new android.widget.ImageView(this);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{color & 0x00FFFFFF, color});
        iv.setImageDrawable(g);
        iv.setVisibility(View.GONE);
        android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(h), Gravity.BOTTOM);
        host.addView(iv, lp);
        return iv;
    }

    private void wireFade(final android.widget.ScrollView sv, final View fade) {
        wireFade(sv, fade, null);
    }

    /** تلاشي + سهم صغير لتحت: الاتنين بيظهروا بس لما يكون في محتوى تحت. */
    private void wireFade(final android.widget.ScrollView sv, final View fade, final View hint) {
        final Runnable upd = new Runnable() {
            @Override public void run() { updateFade(sv, fade, hint); }
        };
        sv.setOnScrollChangeListener(new View.OnScrollChangeListener() {
            @Override public void onScrollChange(View v, int x, int y, int ox, int oy) { upd.run(); }
        });
        if (sv.getChildCount() > 0) {
            sv.getChildAt(0).addOnLayoutChangeListener(
                    new View.OnLayoutChangeListener() {
                        @Override public void onLayoutChange(View v, int l, int t, int r, int b,
                                                             int ol, int ot, int or, int ob) { upd.run(); }
                    });
        }
        sv.post(upd);
    }

    private void updateFade(android.widget.ScrollView sv, View fade, View hint) {
        if (sv.getChildCount() == 0) {
            fade.setVisibility(View.GONE);
            if (hint != null) hint.setVisibility(View.GONE);
            return;
        }
        int content = sv.getChildAt(0).getHeight();
        int view = sv.getHeight();
        if (content <= 0 || view <= 0) return;
        boolean more = sv.getScrollY() + view < content - dp(2);
        fade.setVisibility(more ? View.VISIBLE : View.GONE);
        if (hint != null) hint.setVisibility(more ? View.VISIBLE : View.GONE);
    }

    private View pill(String s) {
        TextView t = Ui.text(this, s, 11.5f, CREAM, false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(10), dp(5), dp(10), dp(5));
        t.setBackground(Ui.bgStroke(0x331E4A40, GOLD_LINE, 20f, this));
        return t;
    }

    /**
     * الذكر الطويل بيتقسم لصفحات بتدخل كلها في المربع من غير سكرول ومفيش سطر بيتقطع.
     * التقسيم على حدود الكلمات وبمقاسات الرسم الحقيقية.
     */
    private java.util.List<String> splitText(String text, int archDp) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        if (text == null || text.trim().isEmpty()) { out.add(""); return out; }
        // عرض المربع الحقيقي على الجهاز ده (مش مقاس ثابت)
        int wPx = getResources().getDisplayMetrics().widthPixels - dp(24 + 52 + 28);
        int hPx = (int) (dp(archDp - 18 - 10) * 0.92f);
        android.text.TextPaint tp = new android.text.TextPaint();
        tp.setAntiAlias(true);
        tp.setTextSize(android.util.TypedValue.applyDimension(
                android.util.TypedValue.COMPLEX_UNIT_SP, 16f, getResources().getDisplayMetrics()));
        String rest = text.trim();
        int guard = 0;
        while (rest.length() > 0 && guard++ < 60) {
            android.text.StaticLayout full = new android.text.StaticLayout(rest, tp, wPx,
                    android.text.Layout.Alignment.ALIGN_CENTER, 1.22f, dp(5), false);
            if (full.getHeight() <= hPx) { out.add(rest); break; }
            int lo = 1, hi = rest.length(), best = 1;
            while (lo <= hi) {
                int mid = (lo + hi) / 2;
                int cut = cutAtWord(rest, mid);
                android.text.StaticLayout sl = new android.text.StaticLayout(
                        rest.substring(0, cut), tp, wPx,
                        android.text.Layout.Alignment.ALIGN_CENTER, 1.22f, dp(5), false);
                if (sl.getHeight() <= hPx) { best = cut; lo = mid + 1; }
                else hi = mid - 1;
            }
            if (best <= 1) best = Math.min(rest.length(), Math.max(1, rest.length() / 2));
            String page = rest.substring(0, best).trim();
            if (page.isEmpty()) page = rest.substring(0, Math.min(1, rest.length()));
            out.add(page);
            rest = rest.substring(Math.min(best, rest.length())).trim();
        }
        if (out.isEmpty()) out.add("");
        return out;
    }

    /** أقرب مسافة قبل الموضع ده عشان مفيش كلمة تتقطع. */
    private static int cutAtWord(String s, int at) {
        if (at >= s.length()) return s.length();
        int i = at;
        while (i > 1 && !Character.isWhitespace(s.charAt(i - 1))) i--;
        return i > 1 ? i : at;
    }

    private View bigCard(final Item it, final int fixedPx) {
        String[] exEarly = extraText(it);
        boolean hasExtra = exEarly[0].length() > 0;
        FrameLayout card = new FrameLayout(this);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF12352E, 0xFF0E2A24});
        bg.setCornerRadius(dp(22));
        bg.setStroke(Math.max(1, dp(1)), GOLD_LINE);
        card.setBackground(bg);
        final LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(archHeightDp(hasExtra)) + dp(150));
        card.setLayoutParams(cardLp);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), dp(10), dp(12), dp(10));
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout pills = new LinearLayout(this);
        pills.setOrientation(LinearLayout.HORIZONTAL);
        pills.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        pills.setGravity(Gravity.CENTER_VERTICAL);
        pills.addView(pill("الذكر " + Text.num(pos + 1) + " من " + Text.num(items.size())));
        pills.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        pills.addView(pill(Text.num(items.size()) + " ذكرًا في القسم"));
        col.addView(pills);

        // منطقة النص: الكارت بياخد المساحة الرأسية المتاحة، والنص الطويل بيسكرول عادي جواه
        FrameLayout archBox = new FrameLayout(this);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        alp.topMargin = dp(4);
        alp.leftMargin = dp(8);
        alp.rightMargin = dp(8);
        archBox.setLayoutParams(alp);
        ArchFrame arch = new ArchFrame(this);
        archBox.addView(arch, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // منطقة النص أقصر بشريط صغير تحت مخصص للسهم — النص عمره ما يدخل تحته
        FrameLayout svBox = new ArchClip(this);
        FrameLayout.LayoutParams boxLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        boxLp.bottomMargin = dp(20);
        archBox.addView(svBox, boxLp);

        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setFillViewport(true);
        sv.setClipToPadding(false);
        sv.setPadding(dp(4), dp(2), dp(4), dp(2));
        final TextView text = Ui.text(this, Text.ar(it.text), 16f, 0xFFE5DFB6, false);
        text.setLineSpacing(dp(5), 1.22f);
        text.setGravity(Gravity.CENTER);
        text.setPadding(dp(30), dp(14), dp(30), dp(20));
        sv.addView(text, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));


        // تصغير تلقائي بعد الرسم: بنستخدم الأطوال المحسوبة فعلًا (getHeight) —
        // مش بنستدعي measure على view متصل، لأن ده كان بيفضّي الكارت.
        // ٨٢ من ٨٤ ذكر بيدخلوا عند ١٦sp؛ التصغير للاستثناءات بس، وأرضيته ١٢sp.
        final int[] tries = {0};
        final boolean[] tight = {false};
        sv.post(new Runnable() {
            @Override
            public void run() {
                if (tries[0] >= 4) return;
                tries[0]++;
                int boxH = sv.getHeight() - sv.getPaddingTop() - sv.getPaddingBottom();
                int tvH = text.getHeight();
                if (boxH <= 0 || tvH <= boxH) return;
                float cur = text.getTextSize();
                float minPx = android.util.TypedValue.applyDimension(
                        android.util.TypedValue.COMPLEX_UNIT_SP, 12f,
                        getResources().getDisplayMetrics());
                if (cur > minPx + 1f) {
                    float target = Math.max(minPx, cur * boxH / (float) tvH);
                    if (target < cur - 1f) {
                        text.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, target);
                        text.requestLayout();
                        sv.post(this);
                        return;
                    }
                }
                // عند أرضية ١٢sp وبعد كده: نضيّق الهوامش وتباعد السطور قبل أي سكرول.
                if (!tight[0]) {
                    tight[0] = true;
                    text.setPadding(dp(12), dp(8), dp(12), dp(12));
                    text.setLineSpacing(dp(2), 1.14f);
                    text.requestLayout();
                    sv.post(this);
                }
            }
        });
        svBox.addView(sv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        View fade = fadeOverlay(svBox, 0xFF0F2C26, 34);
        TextView chev = Ui.text(this, "\u2304", 12f, 0xB3D9BA74, true);
        chev.setGravity(Gravity.CENTER);
        chev.setContentDescription("في المزيد تحت");
        chev.setVisibility(View.GONE);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                dp(26), dp(18), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        archBox.addView(chev, clp);
        wireFade(sv, fade, chev);

        col.addView(archBox);

        // شريط «تُقَالُ …» جوه الكارت: النص في النص، والدايرتين على طرفيه على نفس السطر
        FrameLayout strip = new FrameLayout(this);
        strip.setClipChildren(false);
        TextView rep = Ui.text(this, repeatLine(it.repeat), 12.5f, GOLD, false);
        rep.setGravity(Gravity.CENTER);
        rep.setPadding(dp(34), dp(6), dp(34), dp(2));
        strip.addView(rep, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        View prevC = pageArrow(false, pos > 0, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (pos > 0) { pos--; renderOne(); scrollToTop(); }
            }
        });
        prevC.setContentDescription("السابق");
        View nextC = pageArrow(true, pos < items.size() - 1, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (pos < items.size() - 1) { pos++; renderOne(); scrollToTop(); }
            }
        });
        nextC.setContentDescription("التالي");
        FrameLayout.LayoutParams plp2 = new FrameLayout.LayoutParams(
                dp(24), dp(24), Gravity.LEFT | Gravity.CENTER_VERTICAL);
        plp2.leftMargin = dp(3);
        FrameLayout.LayoutParams nlp2 = new FrameLayout.LayoutParams(
                dp(24), dp(24), Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        nlp2.rightMargin = dp(3);
        strip.addView(prevC, plp2);
        strip.addView(nextC, nlp2);
        col.addView(strip);

        return card;
    }

    private TextView arrowButton(String glyph, boolean enabled) {
        TextView t = Ui.text(this, glyph, 20f, enabled ? GOLD : 0x55D9BA74, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.bgStroke(0x3312332C, GOLD_LINE, 20f, this));
        return t;
    }

    private View diamondRule() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(30), dp(3), dp(30), dp(3));
        View l = new View(this);
        l.setBackgroundColor(0x33D9BA74);
        row.addView(l, new LinearLayout.LayoutParams(0, Math.max(1, dp(1)), 1f));
        View d = new View(this);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        g.setColor(GOLD);
        d.setBackground(g);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(7), dp(7));
        dlp.leftMargin = dp(10);
        dlp.rightMargin = dp(10);
        row.addView(d, dlp);
        View r = new View(this);
        r.setBackgroundColor(0x33D9BA74);
        row.addView(r, new LinearLayout.LayoutParams(0, Math.max(1, dp(1)), 1f));
        return row;
    }

    private View bottomRow(final Item it, String body, String title, String source) {
        boolean hasExtra = body.length() > 0;

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setGravity(Gravity.BOTTOM);

        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setGravity(Gravity.CENTER_HORIZONTAL);
        // العدّاد في نفس المكان دايمًا — نص الصف من اليمين، سواء فيه بوكس على الشمال أو لأ
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        slp.leftMargin = dp(12);
        row.addView(side, slp);

        FrameLayout ringBox = new FrameLayout(this);
        side.addView(ringBox, new LinearLayout.LayoutParams(dp(96), dp(96)));
        final CounterView ring = new CounterView(this);
        ringBox.addView(ring, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        final TextView num = Ui.text(this, "", 37f, GOLD, true);
        num.setGravity(Gravity.CENTER);
        num.setTextDirection(View.TEXT_DIRECTION_LTR);
        ringBox.addView(num, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(62), Gravity.CENTER));
        final TextView of = Ui.text(this, "من " + Text.num(it.repeat), 12f, CREAM, false);
        of.setGravity(Gravity.CENTER);
        of.setTextDirection(View.TEXT_DIRECTION_LTR);
        FrameLayout.LayoutParams olp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        olp.topMargin = dp(64);
        ringBox.addView(of, olp);

        final TextView add = Ui.text(this, "عدّ", 18f, 0xFF10251F, true);
        add.setGravity(Gravity.CENTER);
        android.graphics.drawable.GradientDrawable gb = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFFE9D08A, 0xFFC9A45C});
        gb.setCornerRadius(dp(12));
        add.setBackground(gb);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(50));
        alp.topMargin = dp(9);
        addButtonHolder.removeAllViews();
        addButtonHolder.addView(add, alp);

        // البوكس في كل الكروت (٨٦ من ٨٦) — نفس الستايل ونفس العرض ونفس المكان.
        // الطول بيطول مع النص بدل ما يقصّه، والخط مالوش تصغير تحت حجم سطر المرجع.
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        android.graphics.drawable.GradientDrawable cbg = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF12352E, 0xFF0E2A24});
        cbg.setCornerRadius(dp(14));
        cbg.setStroke(Math.max(1, dp(1)), GOLD_LINE);
        card.setBackground(cbg);
        // البوكس على قد اللي جواه بالظبط: نفس الهوامش الداخلية في كل الكروت،
        // ومن غير حد أدنى للارتفاع يخلّي فراغ جوه البوكس.
        card.setPadding(dp(12), dp(8), dp(12), dp(8));
        row.addView(card, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // مفيش عنوان خالص دلوقتي: النص والمصدر بس جوه المربع
        if (title.length() > 0) {
            TextView h = Ui.text(this, "\u2726 " + title, 12.5f, GOLD, true);
            h.setGravity(Gravity.CENTER);
            card.addView(h);
        }

        if (body.length() > 0) {
            TextView txt = Ui.text(this, Text.ar(body), 11f, 0xFFE5DFB6, false);   // نص الفضل أبيض زي نص الذكر
            txt.setLineSpacing(dp(2), 1.12f);
            txt.setGravity(Gravity.CENTER);
            txt.setPadding(0, dp(4), 0, dp(2));
            card.addView(txt, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        if (source.length() > 0) {
            TextView src = Ui.text(this, Text.ar(source), 11f, GOLD, false);
            src.setGravity(Gravity.CENTER);
            src.setLineSpacing(dp(2), 1.05f);
            if (body.length() == 0) src.setPadding(0, dp(2), 0, dp(2));
            card.addView(src, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        final Runnable draw = new Runnable() {
            @Override
            public void run() {
                int c = prefs.getAdhkarCount(it.key);
                if (c > it.repeat) c = it.repeat;
                ring.count = c;
                ring.total = it.repeat;
                ring.invalidate();
                num.setText(Text.num(c));
                num.setTextColor(c >= it.repeat ? CREAM : GOLD);
            }
        };
        draw.run();

        View.OnClickListener bump = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int c = prefs.getAdhkarCount(it.key);
                if (c >= it.repeat) return;
                prefs.setAdhkarCount(it.key, c + 1);
                draw.run();
            }
        };
        add.setOnClickListener(bump);
        ringBox.setOnClickListener(bump);
        ringBox.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                prefs.resetAdhkar(it.key);
                draw.run();
                return true;
            }
        });
        return row;
    }

    private void scrollToTop() {
        if (scroll != null) scroll.scrollTo(0, 0);
    }

    private void share() {
        if (items.isEmpty()) return;
        Item it = items.get(pos);
        android.content.Intent send = new android.content.Intent(android.content.Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(android.content.Intent.EXTRA_TEXT, it.text);
        startActivity(android.content.Intent.createChooser(send, "مشاركة الذكر"));
    }

    /** قوس التقدّم حوالين العداد. */
    private class CounterView extends View {
        int count;
        int total = 1;

        CounterView(android.content.Context c) {
            super(c);
        }

        @Override
        protected void onDraw(android.graphics.Canvas cv) {
            float w = getWidth(), h = getHeight();
            float stroke = dp(7);
            float r = Math.min(w, h) / 2f - stroke;
            android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setStrokeWidth(stroke);
            p.setColor(0xFF1E4A41);
            cv.drawCircle(w / 2f, h / 2f, r, p);
            float frac = total <= 0 ? 0f : Math.min(1f, count / (float) total);
            if (frac > 0f) {
                p.setColor(GOLD);
                p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                cv.drawArc(new android.graphics.RectF(w / 2f - r, h / 2f - r, w / 2f + r, h / 2f + r),
                        -90f, 360f * frac, false, p);
            }
        }
    }

    /** قوس المحراب: خط كريمي رفيع حوالين نص الذكر. */
    private class ArchFrame extends View {
        ArchFrame(android.content.Context c) {
            super(c);
        }

        @Override
        protected void onDraw(android.graphics.Canvas cv) {
            float w = getWidth(), h = getHeight();
            float inset = dp(2);
            float spring = dp(38);
            float apex = inset;
            float half = w / 2f - inset;
            android.graphics.Path p = new android.graphics.Path();
            float rise = spring - apex;
            p.moveTo(inset, h - inset);
            p.lineTo(inset, spring);
            p.cubicTo(inset, spring - rise * 0.72f,
                    w / 2f - half * 0.24f, apex + rise * 0.20f,
                    w / 2f, apex);
            p.cubicTo(w / 2f + half * 0.24f, apex + rise * 0.20f,
                    w - inset, spring - rise * 0.72f,
                    w - inset, spring);
            p.lineTo(w - inset, h - inset);
            p.close();
            android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            paint.setStyle(android.graphics.Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1, dp(1)));
            paint.setColor(0x66F1E9D6);
            cv.drawPath(p, paint);
        }
    }

    /** صندوق النص: بيقصّ نفسه على شكل المحراب عشان السكرول ما يطلعش فوق الإطار. */
    private class ArchClip extends android.widget.FrameLayout {
        ArchClip(android.content.Context c) {
            super(c);
            setClipChildren(true);
        }

        @Override
        protected void dispatchDraw(android.graphics.Canvas cv) {
            float w = getWidth(), h = getHeight();
            float inset = dp(2);
            float spring = dp(38);
            float apex = inset;
            float half = w / 2f - inset;
            float rise = spring - apex;
            android.graphics.Path p = new android.graphics.Path();
            p.moveTo(inset, h - inset);
            p.lineTo(inset, spring);
            p.cubicTo(inset, spring - rise * 0.72f,
                    w / 2f - half * 0.24f, apex + rise * 0.20f,
                    w / 2f, apex);
            p.cubicTo(w / 2f + half * 0.24f, apex + rise * 0.20f,
                    w - inset, spring - rise * 0.72f,
                    w - inset, spring);
            p.lineTo(w - inset, h - inset);
            p.close();
            int save = cv.save();
            cv.clipPath(p);
            super.dispatchDraw(cv);
            cv.restoreToCount(save);
        }
    }

    // ---------------- سورة الملك وآية الكرسي ----------------

    /** صفحات سورة الملك في مصحف المدينة. */
    private static final int[] PAGES_MULK = {562, 563, 564};
    /** صفحة آية الكرسي في المصحف (البقرة ٢٥٥). */
    private static final int PAGE_KURSI = 42;
    /** صفحات الملك الجاهزة: إطار الطبعة كامل + هامش ورق حواليه، بنفس مقاس صفحة الكرسي. */
    private static final String[] MULK_PAGES = {
            "mushaf_mumtaz/mulk_1.webp", "mushaf_mumtaz/mulk_2.webp", "mushaf_mumtaz/mulk_3.webp"
    };

    /** صورة صفحة كاملة جوه ارتفاع محدد — الصفحة كلها تبان من غير قص. */
    private View pageImageFit(android.graphics.Bitmap b, int hDp) {
        android.widget.ImageView iv = new android.widget.ImageView(this);
        iv.setImageBitmap(b);
        iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        iv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(hDp)));
        return iv;
    }

    /** ارتفاع مربع الذكر: ياخد المساحة المتاحة على الشاشة دي (مش رقم ثابت). */
    private int archHeightDp(boolean hasExtra) {
        android.util.DisplayMetrics m = getResources().getDisplayMetrics();
        int screenDp = Math.round(m.heightPixels / m.density);
        int rest = 92 + 62 + 85 + 14 + 40 + 28 + 20 + (hasExtra ? 128 : 104);
        int h = screenDp - rest;
        return Math.max(176, h);
    }

    /** أقصى ارتفاع متاح لصفحة المصحف: الشاشة ناقص الهيدر والشريط السفلي. */
    private int pageHeightPx() {
        android.util.DisplayMetrics m = getResources().getDisplayMetrics();
        int dpH = Math.round(m.heightPixels / m.density);
        int avail = Math.max(280, dpH - 178);
        return dp(avail);
    }

    /** للتست بس: يقفل تحويل لون أرقام الآيات مع نفس مسار النسخ عشان فرق البكسلات يبقى نظيف. */
    static boolean DEBUG_NO_BADGE = false;

    /**
     * الرقم المطبوع الأحمر جوه الوردة يتحول دهبي — تحويل لون على البكسلات نفسها،
     * من غير أي رسم أو تكبير. التحويل جوّه الدايرة الكريمية بس، والنقط الحمرا
     * اللي على الوردة برّاها تفضل زي ما هي.
     */
    private android.graphics.Bitmap drawBadgesOn(android.graphics.Bitmap img, int pageNo) {
        if (img == null) return img;
        if (DEBUG_NO_BADGE) return img;
        android.graphics.Bitmap out;
        try {
            out = img.copy(android.graphics.Bitmap.Config.ARGB_8888, true);
        } catch (Throwable t) {
            return img;
        }
        if (out == null) return img;
        try {
            int W = out.getWidth(), H = out.getHeight();
            if (W < 100 || H < 100) return out;
            int[] px = new int[W * H];
            out.getPixels(px, 0, W, 0, 0, W, H);

            int cell = Math.max(3, W / 240);
            int gw = W / cell + 2, gh = H / cell + 2;
            int[] hits = new int[gw * gh];
            for (int y = 0; y < H; y += 2) {
                int row = y * W;
                int gRow = (y / cell) * gw;
                for (int x = 0; x < W; x += 2) {
                    int c = px[row + x];
                    int r = (c >> 16) & 0xff, g = (c >> 8) & 0xff, b = c & 0xff;
                    if (r > 150 && g < 95 && b < 95) hits[gRow + x / cell]++;
                }
            }

            java.util.ArrayList<int[]> blobs = new java.util.ArrayList<int[]>();
            boolean[] seen = new boolean[gw * gh];
            int[] stack = new int[Math.max(16, gw * gh)];
            for (int cy = 0; cy < gh; cy++) {
                for (int cx = 0; cx < gw; cx++) {
                    int i = cy * gw + cx;
                    if (seen[i] || hits[i] < 2) continue;
                    int sp = 0;
                    stack[sp++] = i;
                    seen[i] = true;
                    int x0 = cx, x1 = cx, y0 = cy, y1 = cy, cnt = 0;
                    while (sp > 0) {
                        int cur = stack[--sp];
                        int ux = cur % gw, uy = cur / gw;
                        cnt += hits[cur];
                        if (ux < x0) x0 = ux;
                        if (ux > x1) x1 = ux;
                        if (uy < y0) y0 = uy;
                        if (uy > y1) y1 = uy;
                        for (int dy = -1; dy <= 1; dy++) {
                            for (int dx = -1; dx <= 1; dx++) {
                                int nx = ux + dx, ny = uy + dy;
                                if (nx < 0 || ny < 0 || nx >= gw || ny >= gh) continue;
                                int ni = ny * gw + nx;
                                if (seen[ni] || hits[ni] < 2) continue;
                                seen[ni] = true;
                                if (sp < stack.length) stack[sp++] = ni;
                            }
                        }
                    }
                    blobs.add(new int[]{x0 * cell, y0 * cell, (x1 + 1) * cell, (y1 + 1) * cell, cnt});
                }
            }

            for (int[] b : blobs) {
                int bx0 = b[0], by0 = b[1], bx1 = b[2], by1 = b[3], bn = b[4];
                int bh = by1 - by0, bw0 = bx1 - bx0;
                if (bn < 8) continue;
                if (bh < H * 0.005f || bh > H * 0.035f) continue;
                if (bw0 > bh * 4.2f) continue;
                if (bx0 < W * 0.05f || bx1 > W * 0.95f) continue;
                if (by0 < H * 0.06f || by1 > H * 0.94f) continue;

                int rcx = (bx0 + bx1) / 2, rcy = (by0 + by1) / 2;
                int win = Math.max(24, Math.max(bh, bw0) * 4);
                int xa = Math.max(0, rcx - win), xb = Math.min(W, rcx + win);
                int ya = Math.max(0, rcy - win), yb = Math.min(H, rcy + win);
                float[] disc = creamDisc(px, W, H, xa, ya, xb, yb, rcx, rcy, bh);
                if (disc == null) continue;
                float ccx = disc[0], ccy = disc[1];
                float rad = 1.00f * Math.min(disc[2], disc[3]) / 2f;
                if (rad < 4f) continue;

                int pr = 242, pg = 241, pb = 234, pn = 0, sr = 0, sg = 0, sb = 0;
                int radI = Math.round(rad);
                int y1b = Math.min(H - 1, Math.round(ccy) + radI), y0b = Math.max(0, Math.round(ccy) - radI);
                int x1b = Math.min(W - 1, Math.round(ccx) + radI), x0b = Math.max(0, Math.round(ccx) - radI);
                for (int y = y0b; y <= y1b; y++) {
                    for (int x = x0b; x <= x1b; x++) {
                        int c = px[y * W + x];
                        if (!isPaper(c)) continue;
                        sr += (c >> 16) & 0xff;
                        sg += (c >> 8) & 0xff;
                        sb += c & 0xff;
                        pn++;
                    }
                }
                if (pn > 20) { pr = sr / pn; pg = sg / pn; pb = sb / pn; }

                float r2 = rad * rad;
                for (int y = y0b; y <= y1b; y++) {
                    float dy = y - ccy;
                    int row = y * W;
                    for (int x = x0b; x <= x1b; x++) {
                        float dx = x - ccx;
                        if (dx * dx + dy * dy > r2) continue;
                        int c = px[row + x];
                        int r = (c >> 16) & 0xff, g = (c >> 8) & 0xff, bb2 = c & 0xff;
                        if (!(r - g > 40 && r - bb2 > 40 && r > 120)) continue;
                        float al = (pg - g) / (float) Math.max(1, pg - 48);
                        if (al < 0) al = 0;
                        if (al > 1) al = 1;
                        int nr = Math.round(pr + (0xCA - pr) * al);
                        int ng = Math.round(pg + (0x3F - pg) * al);
                        int nb = Math.round(pb + (0x1C - pb) * al);
                        px[row + x] = 0xff000000 | (nr << 16) | (ng << 8) | nb;
                    }
                }

                // الرقم يبقى أوضح: تكبير سماكة الدهبي بكسلة واحدة حوالين الحدود (مش تكبير للمقاس)
                java.util.ArrayList<int[]> edge = new java.util.ArrayList<int[]>();
                for (int y = y0b; y <= y1b; y++) {
                    float dy2 = y - ccy;
                    for (int x = x0b; x <= x1b; x++) {
                        float dx2 = x - ccx;
                        if (dx2 * dx2 + dy2 * dy2 > r2) continue;
                        int c = px[y * W + x];
                        int r = (c >> 16) & 0xff, g = (c >> 8) & 0xff, bb3 = c & 0xff;
                        if (Math.abs(r - 0xCA) < 26 && Math.abs(g - 0x3F) < 26 && Math.abs(bb3 - 0x1C) < 30) {
                            edge.add(new int[]{x, y});
                        }
                    }
                }
                for (int[] e : edge) {
                    for (int dy2 = -1; dy2 <= 1; dy2++) {
                        for (int dx2 = -1; dx2 <= 1; dx2++) {
                            int nx = e[0] + dx2, ny = e[1] + dy2;
                            if (nx < x0b || nx > x1b || ny < y0b || ny > y1b) continue;
                            float ddx = nx - ccx, ddy = ny - ccy;
                            if (ddx * ddx + ddy * ddy > r2) continue;
                            int c = px[ny * W + nx];
                            if (!isPaper(c)) continue;
                            int pr2 = (c >> 16) & 0xff, pg2 = (c >> 8) & 0xff, pb2 = c & 0xff;
                            px[ny * W + nx] = 0xff000000
                                    | (Math.round(pr2 + (0xCA - pr2) * 0.55f) << 16)
                                    | (Math.round(pg2 + (0x3F - pg2) * 0.55f) << 8)
                                    | Math.round(pb2 + (0x1C - pb2) * 0.55f);
                        }
                    }
                }
            }
            out.setPixels(px, 0, W, 0, 0, W, H);
        } catch (Throwable ignored) {
        }
        return out;
    }

    /**
     * الدايرة الكريمية حوالين الرقم: تعبئة من بكسلة ورق فاتحة، بتقف عند زخرفة الوردة.
     * بترجع {مركز س، مركز ص، عرض، ارتفاع} أو null لو مفيش دايرة سليمة.
     */
    private float[] creamDisc(int[] px, int W, int H, int xa, int ya, int xb, int yb, int rcx, int rcy, int numH) {
        int ww = xb - xa, hh = yb - ya;
        if (ww < 8 || hh < 8) return null;
        boolean[] vis = new boolean[ww * hh];
        int[] q = new int[ww * hh];
        int seedStep = Math.max(1, numH / 2);
        for (int k = 0; k < 5; k++) {
            int sy = rcy + (k == 0 ? -seedStep : k == 1 ? -2 * seedStep : k == 2 ? seedStep : k == 3 ? 2 * seedStep : 0);
            if (sy < ya || sy >= yb) continue;
            int sx = -1;
            int relY = rcx - xa;
            for (int d = 0; d < ww; d++) {
                int xx = relY - d;
                if (xx >= 0 && xx < ww && isPaper(px[sy * W + (xa + xx)])) { sx = xx; break; }
                xx = relY + d;
                if (xx >= 0 && xx < ww && isPaper(px[sy * W + (xa + xx)])) { sx = xx; break; }
            }
            if (sx < 0) continue;
            int head = 0, tail = 0;
            int si = (sy - ya) * ww + sx;
            q[tail++] = si;
            vis[si] = true;
            int cnt = 0, mnx = ww, mxx = -1, mny = hh, mxy = -1;
            while (head < tail) {
                int cur = q[head++];
                int uy = cur / ww, ux = cur % ww;
                cnt++;
                if (ux < mnx) mnx = ux;
                if (ux > mxx) mxx = ux;
                if (uy < mny) mny = uy;
                if (uy > mxy) mxy = uy;
                if (ux > 0) {
                    int ni = cur - 1;
                    if (!vis[ni] && isPaper(px[(ya + uy) * W + (xa + ux - 1)])) { vis[ni] = true; q[tail++] = ni; }
                }
                if (ux < ww - 1) {
                    int ni = cur + 1;
                    if (!vis[ni] && isPaper(px[(ya + uy) * W + (xa + ux + 1)])) { vis[ni] = true; q[tail++] = ni; }
                }
                if (uy > 0) {
                    int ni = cur - ww;
                    if (!vis[ni] && isPaper(px[(ya + uy - 1) * W + (xa + ux)])) { vis[ni] = true; q[tail++] = ni; }
                }
                if (uy < hh - 1) {
                    int ni = cur + ww;
                    if (!vis[ni] && isPaper(px[(ya + uy + 1) * W + (xa + ux)])) { vis[ni] = true; q[tail++] = ni; }
                }
            }
            if (mxx < 0) continue;
            int bw = mxx - mnx + 1, bh2 = mxy - mny + 1;
            if (cnt < 0.35f * bw * bh2) continue;
            // الحدود نسبة لارتفاع الرقم نفسه مش لعرض الصورة: شريحة الكرسي أضيق من
            // الصفحة الكاملة، فالوردة فيها بتبان أكبر نسبةً لعرض الشريحة.
            if (bw < numH * 1.5f || bw > numH * 5.0f) continue;
            if (bh2 < numH * 1.2f || bh2 > numH * 4.5f) continue;
            if (bw < bh2 * 0.70f || bh2 < bw * 0.70f) continue;
            return new float[]{xa + (mnx + mxx) / 2f, ya + (mny + mxy) / 2f, bw, bh2};
        }
        return null;
    }

    private boolean isPaper(int c) {
        int r = (c >> 16) & 0xff, g = (c >> 8) & 0xff, b = c & 0xff;
        int mx = Math.max(r, Math.max(g, b)), mn = Math.min(r, Math.min(g, b));
        int lu = (r * 299 + g * 587 + b * 114) / 1000;
        return lu > 195 && mx - mn < 45;
    }

    /** أرقام الآيات على الصفحة بترتيبها (من مفاتيح كلمات الصفحة: 2:255 ← ٢٥٥). */
    private int[] ayahNumbersOnPage(int pageNo) {
        try {
            String txt = readAsset("mushaf_words/p"
                    + String.format(java.util.Locale.US, "%03d", pageNo) + ".json");
            org.json.JSONObject o = new org.json.JSONObject(txt);
            java.util.ArrayList<Integer> out = new java.util.ArrayList<Integer>();
            java.util.Iterator<String> it = o.keys();
            while (it.hasNext()) {
                String k = it.next();
                int i = k.lastIndexOf(':');
                try {
                    out.add(Integer.parseInt(i >= 0 ? k.substring(i + 1) : k));
                } catch (Throwable ignored) {
                }
            }
            int[] arr = new int[out.size()];
            for (int i = 0; i < arr.length; i++) arr[i] = out.get(i);
            return arr;
        } catch (Throwable t) {
            return null;
        }
    }

    private String readAsset(String path) throws Exception {
        java.io.InputStream in = getAssets().open(path);
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        return bo.toString("UTF-8");
    }

    /** يرسم حلقة + رقم على وردة معروفة المركز ونصف القطر. */
    private void drawBadgeCircle(android.graphics.Bitmap bmp, float ccx, float ccy, float rad, int number) {
        if (rad < 5f) return;
        float cap = bmp.getWidth() * 0.05f;
        if (rad > cap) rad = cap;
        int paper = 0xFFFDF9EE;
        try {
            int c = bmp.getPixel((int) Math.max(0, Math.min(bmp.getWidth() - 1, ccx)),
                    (int) Math.max(0, Math.min(bmp.getHeight() - 1, ccy - rad * 1.4f)));
            int rr = (c >> 16) & 0xff, gg = (c >> 8) & 0xff, bb = c & 0xff;
            int sat = Math.max(rr, Math.max(gg, bb)) - Math.min(rr, Math.min(gg, bb));
            int luma = (rr * 299 + gg * 587 + bb * 114) / 1000;
            if (luma > 225 && sat < 30) paper = c;
        } catch (Throwable ignored) {
        }
        android.graphics.Canvas cv = new android.graphics.Canvas(bmp);
        android.graphics.Paint fill = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        fill.setStyle(android.graphics.Paint.Style.FILL);
        fill.setColor(paper);
        cv.drawCircle(ccx, ccy, rad * 1.02f, fill);
        android.graphics.Paint ring = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        ring.setStyle(android.graphics.Paint.Style.STROKE);
        ring.setStrokeWidth(Math.max(1.2f, rad * 0.11f));
        ring.setColor(0xFF17544D);
        cv.drawCircle(ccx, ccy, rad * 0.86f, ring);
        android.graphics.Paint txt = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        // أحمر المطبوعة نفسه (متقاس من أرقام الآيات في صفحات المصحف: 202,63,28)
        txt.setColor(0xFFCA3F1C);
        txt.setTextAlign(android.graphics.Paint.Align.CENTER);
        txt.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        String s = Text.num(number);
        txt.setTextSize(rad * 1.45f);
        float wdt = txt.measureText(s);
        if (wdt > rad * 1.60f) txt.setTextSize(txt.getTextSize() * (rad * 1.60f) / wdt);
        android.graphics.Paint.FontMetrics fm = txt.getFontMetrics();
        cv.drawText(s, ccx, ccy - (fm.ascent + fm.descent) / 2f, txt);
    }

    private org.json.JSONObject marksPages;

    /** في حبر في العمود ده جوه النطاق؟ */
    private boolean inkInColumn(android.graphics.Bitmap bm, int x, int y1, int y2) {
        for (int y = y1; y < y2; y += 2) {
            int p = bm.getPixel(x, y);
            int luma = (((p >> 16) & 0xff) * 299 + ((p >> 8) & 0xff) * 587 + (p & 0xff) * 114) / 1000;
            if (luma < 150) return true;
        }
        return false;
    }

    /** أهدأ سطر (أقل حبر) في نطاق — بنمسح عنده بدل ما نقطع الحروف. */
    private int blankRow(android.graphics.Bitmap bm, int from, int to, boolean topDown) {
        int lo = Math.min(from, to), hi = Math.max(from, to);
        int best = topDown ? lo : hi, bestInk = Integer.MAX_VALUE;
        for (int y = lo; y <= hi; y++) {
            int c = inkCount(bm, y);
            if (topDown ? (c <= bestInk) : (c < bestInk)) { bestInk = c; best = y; }
        }
        return best;
    }

    private int inkCount(android.graphics.Bitmap bm, int y) {
        int c = 0, w = bm.getWidth();
        for (int x = 0; x < w; x += 3) {
            int p = bm.getPixel(x, y);
            int luma = (((p >> 16) & 0xff) * 299 + ((p >> 8) & 0xff) * 587 + (p & 0xff) * 114) / 1000;
            if (luma < 150) c++;
        }
        return c;
    }


    /** نص بيتصغّر لحد ما يدخل كله في الارتفاع المتاح — من غير سكرول ومفيش سطر بيتقطع. */
    static class AutoFitText extends android.widget.TextView {
        private final float startSp, minSp;

        AutoFitText(android.content.Context c, float startSp, float minSp) {
            super(c);
            this.startSp = startSp;
            this.minSp = minSp;
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, startSp);
        }

        @Override
        protected void onMeasure(int wSpec, int hSpec) {
            int h = MeasureSpec.getSize(hSpec);
            if (MeasureSpec.getMode(hSpec) != MeasureSpec.EXACTLY || h <= 0) {
                super.onMeasure(wSpec, hSpec);
                return;
            }
            // الارتفاع الطبيعي بنقيسه بلا حد (UNSPECIFIED) — بـEXACTLY/AT_MOST الطول بيتقصّ
            // على ارتفاع البوكس فالمقارنة تطلع دايمًا ناجحة والنص يتقطع.
            int free = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
            float sp = startSp;
            while (sp > minSp) {
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, sp);
                super.onMeasure(wSpec, free);
                if (getMeasuredHeight() <= h) break;
                sp -= 0.5f;
            }
            if (sp < minSp) sp = minSp;
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, sp);
            super.onMeasure(wSpec, hSpec);
        }
    }

    private View quranTopRow() {
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.bottomMargin = dp(6);
        top.setLayoutParams(tlp);
        top.addView(circleButton(true, new View.OnClickListener() {
            @Override
            public void onClick(View v) { share(); }
        }));
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        top.addView(circleButton(false, new View.OnClickListener() {
            @Override
            public void onClick(View v) { goBack(); }
        }));
        return top;
    }

    /** سهم تنقّل بين صفحات السورة. */
    private View pageArrow(boolean next, boolean enabled, View.OnClickListener click) {
        TextView t = Ui.text(this, next ? "\u203A" : "\u2039", 13f, enabled ? GOLD : 0x55D9BA74, true);
        t.setGravity(Gravity.CENTER);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        g.setColor(SOFT_BG);
        // مقفولة وواضحة: الحلقة دهبي أقوى لما تكون شغالة، وباهتة لما تكون مقفولة
        g.setStroke(Math.max(1, dp(1)), enabled ? 0xCCD9BA74 : 0x4DD9BA74);
        t.setBackground(g);
        t.setLayoutParams(new LinearLayout.LayoutParams(dp(24), dp(24)));
        if (enabled) t.setOnClickListener(click);
        return t;
    }

    private int mulkIndex = 0;

    // الشاشة الكاملة لصفحة الملك وآية الكرسي — نفس آلية المصحف (Fullscreen).
    private boolean quranFs;
    private View fsTop, fsDivider, fsBottom, fsDock;

    private void showQuran(int tab) {
        if (tab == AdhkarSections.TAB_MULK) {
            showMulkPage(0);
        } else {
            showKursi();
        }
    }

    /** مسح اسم السورة المطبوع في كارتوش أعلى الصفحة (بس النص الأحمر، الإطار بيفضل). */
    private android.graphics.Bitmap eraseTopSurahName(android.graphics.Bitmap b) {
        if (b == null) return b;
        android.graphics.Bitmap out;
        try {
            out = b.copy(android.graphics.Bitmap.Config.ARGB_8888, true);
        } catch (Throwable t) {
            return b;
        }
        if (out == null) return b;
        int W = out.getWidth(), H = out.getHeight();
        if (W < 50 || H < 50) return out;
        int[] px = new int[W * H];
        out.getPixels(px, 0, W, 0, 0, W, H);
        int yMax = Math.round(H * 0.17f);
        for (int y = 0; y < yMax; y++) {
            int row = y * W;
            for (int x = 0; x < W; x++) {
                int c = px[row + x];
                int r = (c >> 16) & 0xff, g = (c >> 8) & 0xff, bl = c & 0xff;
                boolean strongRed = r > 140 && g < 110 && bl < 110;
                boolean paleRed = r > 170 && g > 115 && bl > 115 && (r - g) > 22 && (r - bl) > 22;
                if (!strongRed && !paleRed) continue;
                int repl = -1;
                for (int k = x - 1; k >= Math.max(0, x - 40); k--) {
                    int c2 = px[row + k];
                    int r2 = (c2 >> 16) & 0xff, g2 = (c2 >> 8) & 0xff, b2 = c2 & 0xff;
                    boolean ok2 = !((r2 > 140 && g2 < 110 && b2 < 110)
                            || (r2 > 170 && g2 > 115 && b2 > 115 && (r2 - g2) > 22 && (r2 - b2) > 22));
                    if (ok2) { repl = c2; break; }
                }
                if (repl == -1) {
                    for (int k = x + 1; k < Math.min(W, x + 40); k++) {
                        int c2 = px[row + k];
                        int r2 = (c2 >> 16) & 0xff, g2 = (c2 >> 8) & 0xff, b2 = c2 & 0xff;
                        boolean ok2 = !((r2 > 140 && g2 < 110 && b2 < 110)
                            || (r2 > 170 && g2 > 115 && b2 > 115 && (r2 - g2) > 22 && (r2 - b2) > 22));
                    if (ok2) { repl = c2; break; }
                    }
                }
                if (repl != -1) px[row + x] = repl;
            }
        }
        // تمريرة تانية: الوردي الباهت من حواف الحروف، مقصورة على سطور الكارتوش الفاتحة
        int bandY0 = -1, bandY1 = -1;
        for (int y = 0; y < yMax; y++) {
            int row = y * W, light = 0;
            for (int x = 0; x < W; x++) {
                int c = px[row + x];
                if (((c >> 16) & 0xff) > 205 && ((c >> 8) & 0xff) > 205 && (c & 0xff) > 205) light++;
            }
            boolean isCart = light > W * 0.30f;
            if (isCart) { if (bandY0 < 0) bandY0 = y; bandY1 = y; }
        }
        if (bandY0 >= 0 && bandY1 > bandY0) {
            for (int y = bandY0; y <= bandY1; y++) {
                int row = y * W;
                for (int x = 0; x < W; x++) {
                    int c = px[row + x];
                    int r = (c >> 16) & 0xff, g = (c >> 8) & 0xff, bl = c & 0xff;
                    if (!(r > 185 && g > 135 && bl > 135 && (r - g) > 9 && (r - bl) > 9)) continue;
                    int repl = -1;
                    for (int k = x - 1; k >= Math.max(0, x - 30); k--) {
                        int c2 = px[row + k];
                        int r2 = (c2 >> 16) & 0xff, g2 = (c2 >> 8) & 0xff, b2 = c2 & 0xff;
                        if (!(r2 > 185 && g2 > 135 && b2 > 135 && (r2 - g2) > 9 && (r2 - b2) > 9)) { repl = c2; break; }
                    }
                    if (repl == -1) {
                        for (int k = x + 1; k < Math.min(W, x + 30); k++) {
                            int c2 = px[row + k];
                            int r2 = (c2 >> 16) & 0xff, g2 = (c2 >> 8) & 0xff, b2 = c2 & 0xff;
                            if (!(r2 > 185 && g2 > 135 && b2 > 135 && (r2 - g2) > 9 && (r2 - b2) > 9)) { repl = c2; break; }
                        }
                    }
                    if (repl != -1) px[row + x] = repl;
                }
            }
        }
        out.setPixels(px, 0, W, 0, 0, W, H);
        return out;
    }

    /** شيل شريط اسم السورة بالكامل من أعلى الصفحة (زي الصفحات اللي مالهاش اسم سورة). */
    /**
     * آخر صفحة الملك: بتقف عند آخر آية (٣٠) — بنمسح شريط «سورة القلم» والنص اللي بعده
     * بلون الورق نفسه، والصفحة بتفضل بنفس مقاس الصفحتين التانيين والإطار السفلي في مكانه.
     */
    /** شيل شريط اسم السورة بالكامل من أعلى الصفحة (زي الصفحات اللي مالهاش اسم سورة). */
    /** شيل شريط اسم السورة بالكامل من أعلى الصفحة (زي الصفحات اللي مالهاش اسم سورة). */
    private static boolean isInkPx(int c) {
        return ((c >> 16) & 0xff) + ((c >> 8) & 0xff) + (c & 0xff) < 600;
    }

    private static boolean isPaperPx(int c) {
        return ((c >> 16) & 0xff) > 215 && ((c >> 8) & 0xff) > 215 && (c & 0xff) > 215;
    }

    private android.graphics.Bitmap removeSurahBanner(android.graphics.Bitmap b) {
        if (b == null) return b;
        int W = b.getWidth(), H = b.getHeight();
        if (W < 50 || H < 50) return b;
        int[] px = new int[W * H];
        b.getPixels(px, 0, W, 0, 0, W, H);
        int x0 = Math.round(W * 0.30f), x1 = Math.round(W * 0.70f);
        int span = Math.max(1, x1 - x0);
        int yLimit = Math.round(H * 0.30f);
        int top = -1, bot = -1;
        for (int y = 0; y < yLimit; y++) {
            int row = y * W, hits = 0;
            for (int x = x0; x < x1; x++) {
                int c = px[row + x];
                int r = (c >> 16) & 0xff, g = (c >> 8) & 0xff, bl = c & 0xff;
                if (r >= 218 && r <= 250 && g >= 230 && g <= 252 && bl >= 222 && bl <= 250) hits++;
            }
            if (hits > span * 0.50f) { if (top < 0) top = y; bot = y; }
        }
        if (top < 0 || bot - top < H * 0.02f) return b;
        int cut0 = Math.max(0, top - Math.round(H * 0.008f));
        int cut1 = Math.min(H, bot + Math.round(H * 0.008f));
        int newH = H - (cut1 - cut0);
        if (newH < H * 0.5f) return b;
        android.graphics.Bitmap out = android.graphics.Bitmap.createBitmap(W, newH,
                android.graphics.Bitmap.Config.ARGB_8888);
        int[] dst = new int[W * newH];
        System.arraycopy(px, 0, dst, 0, cut0 * W);
        System.arraycopy(px, cut1 * W, dst, cut0 * W, (H - cut1) * W);
        out.setPixels(dst, 0, W, 0, 0, W, newH);
        return out;
    }

    private void showMulkPage(int idx) {
        if (idx < 0) idx = 0;
        if (idx >= PAGES_MULK.length) idx = PAGES_MULK.length - 1;
        mulkIndex = idx;
        listBox.removeAllViews();
        shown = new java.util.ArrayList<Hisn.Chapter>();
        shownToken = AdhkarSections.dateKey(System.currentTimeMillis());
        if (pageLabel != null) {
            pageLabel.setText(Text.num(idx + 1) + " من " + Text.num(PAGES_MULK.length));
        }
        final int pageNo = PAGES_MULK[idx];
        android.graphics.Bitmap b = loadAsset(MULK_PAGES[idx]);
        if (b == null) {
            LinearLayout err = Ui.card(this);
            err.addView(Ui.note(this, "صورة صفحة المصحف مش موجودة في التطبيق."));
            listBox.addView(err);
            return;
        }
        // أرقام الآيات الحمرا بتتحول لأحمر التطبيق على البكسلات نفسها (زي ما هي)
        android.graphics.Bitmap page = drawBadgesOn(b, pageNo);
        // نفس مقاس صفحة المصحف بالحرف (MushafActivity): الإطار الدهبي بيلمس حرف الشاشة،
        // والفراغ اللي برّه الإطار بيتقص على الشاشة مش في الصورة. القياس من
        // MushafPages.measureGoldSides — نفس اللي المصحف بيقيس بيه، فمايبقوش مختلفين.
        listBox.setBackgroundColor(0xFF1A4A40);      // نفس لون خلفية صفحة المصحف
        // عرض الشاشة كامل: الإطار بيلمس الحرفين زي المصحف بالظبط (quranAvailW بتسيب ٣٠dp)
        // الشاشة الكاملة أعرض من العادي: كان العكس (الكامل بيخصم 6dp) فالصفحة كانت تضيق.
        int availW = Fullscreen.screenWidthPx(this) - (quranFs ? 0 : dp(6));
        int availH = quranAvailH();
        float[] gs = MushafPages.measureGoldSides(page);
        float fl = gs == null ? 0f : gs[0];
        float fr = gs == null ? 1f : gs[1];
        if (fr - fl < 0.3f) { fl = 0f; fr = 1f; }
        // الشاشة الكاملة بنفس معالجة المصحف: قص على إطار النص (مش الإطار المطبوع
        // المزخرف) — الأرابيسك والخطوط الدهبية بره الشاشة، والنص بياخد العرض كله.
        float ft = 0f, fb = 1f;
        if (quranFs) {
            // الشاشة الكاملة = نفس معالجة المصحف، لكن بحدود **مقاسة** من الصورة نفسها
            // (مش نِسَب مخمّنة): نقيس صندوق الإطار الدهبي في الاتجاهين ونقص عليه.
            float[] box = measuredFrame(MULK_PAGES[Math.max(0,
                    Math.min(MULK_PAGES.length - 1, mulkIndex))].substring("mushaf_mumtaz/".length()));
            if (box != null && (box[1] - box[0]) > 0.3f && (box[3] - box[2]) > 0.3f) {
                fl = box[0]; fr = box[1]; ft = box[2]; fb = box[3];
            }
        }
        float bmpW = page.getWidth(), bmpH = page.getHeight();
        float s = availW / Math.max(1f, (fr - fl) * bmpW);
        float sH = availH / Math.max(1f, (fb - ft) * bmpH);   // النص بس يدخل بين الشريطين
        if (sH < s) s = sH;
        int wPx = Math.round(bmpW * s);
        int hPx = Math.round((fb - ft) * bmpH * s);
        android.widget.ImageView iv = new android.widget.ImageView(this);
        iv.setImageBitmap(page);
        iv.setScaleType(android.widget.ImageView.ScaleType.MATRIX);
        android.graphics.Matrix mtx = new android.graphics.Matrix();
        mtx.setScale(s, s);
        mtx.postTranslate((availW - (fr - fl) * bmpW * s) / 2f - fl * bmpW * s, -ft * bmpH * s);
        iv.setImageMatrix(mtx);
        FrameLayout holder = new FrameLayout(this);
        holder.addView(iv, new FrameLayout.LayoutParams(availW, hPx, Gravity.CENTER));
        // الشاشة الكاملة للملك = صفحة المصحف نفسها بنفس كود ملء الشاشة (قرار المالك):
        // بنفتح MushafActivity على نفس رقم الصفحة في وضع «النص فقط»، فالشكل واحد حرف بحرف.
        // (الكرسي بيفضل على صورته المعتمدة من المالك — attachFullscreen المحلي.)
        holder.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                android.content.Intent fs = new android.content.Intent(
                        AdhkarSectionActivity.this, MushafActivity.class);
                fs.putExtra(MushafActivity.EXTRA_PAGE, pageNo);
                fs.putExtra(MushafActivity.EXTRA_FULLSCREEN, true);
                startActivity(fs);
            }
        });
        // توسيط رأسي: الصفحة في نص المساحة المتاحة (قبل كده كانت بتلزق فوق
        // والفراغ كله تحت). في الشاشة الكاملة بنسيب مساحة الأسهم برضه.
        int spare = quranAvailH() - hPx - (quranFs ? 0 : dp(56));
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hl.topMargin = Math.max(0, spare / 2);
        holder.setLayoutParams(hl);
        listBox.addView(holder);

        // أسهم التنقّل تحت الورقة خالص — مش على وش الصفحة
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        nav.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = dp(8);
        nav.setLayoutParams(nlp);
        nav.setVisibility(quranFs ? View.GONE : View.VISIBLE);
        View prev = edgeArrow(false, idx > 0, new View.OnClickListener() {
            @Override public void onClick(View v) { showMulkPage(mulkIndex - 1); }
        });
        View next = edgeArrow(true, idx < PAGES_MULK.length - 1, new View.OnClickListener() {
            @Override public void onClick(View v) { showMulkPage(mulkIndex + 1); }
        });
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(dp(24), dp(24));
        alp.setMarginStart(dp(10));
        alp.setMarginEnd(dp(10));
        nav.addView(next, alp);
        nav.addView(prev, alp);
        listBox.addView(nav);
    }

    /** سهم تنقّل صغير على حرف الورقة. */
    private View edgeArrow(boolean next, boolean enabled, View.OnClickListener click) {
        // السهم في نص الدايرة بالظبط: نص بحجمه الطبيعي جوه حاوية بتوسّطه أفقي ورأسي
        FrameLayout box = new FrameLayout(this);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        g.setColor(0xE60F3431);
        g.setStroke(Math.max(1, dp(1)), GOLD_LINE);
        box.setBackground(g);
        box.setLayoutParams(new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView t = Ui.text(this, next ? "\u203A" : "\u2039", 19f, enabled ? GOLD : 0x55D9BA74, true);
        t.setGravity(Gravity.CENTER);
        t.setIncludeFontPadding(false);
        box.addView(t, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));
        if (enabled) { box.setOnClickListener(click); t.setOnClickListener(click); }
        box.setContentDescription(next ? "التالي" : "السابق");
        return box;
    }

    /**
     * حدود المحتوى في صورة صفحة: أول وآخر صف فيه بكسلات مختلفة عن لون الخلفية
     * (لون الركن). بنستخدمها عشان نوسّط الإطار نفسه لما الصورة هامشها مش متماثل.
     */
    private static int[] contentRows(android.graphics.Bitmap b) {
        if (b == null) return new int[]{0, 0};
        try {
            int W = b.getWidth(), H = b.getHeight();
            // صورة الكرسي قناع: RGB ثابت والحبر في قناة الشفافية. القياس بالـalpha
            // هو الصح؛ ولو الصورة معتمة (alpha=255 في كل مكان) بيرجع حدود الصورة كلها.
            int top = -1, bot = -1;
            for (int y = 0; y < H; y++) {
                boolean hit = false;
                for (int x = 0; x < W; x += 2) {
                    if ((b.getPixel(x, y) >>> 24) > 40) { hit = true; break; }
                }
                if (hit) { if (top < 0) top = y; bot = y; }
            }
            if (top < 0) return new int[]{0, H - 1};
            return new int[]{top, bot};
        } catch (Throwable t) {
            return new int[]{0, b.getHeight() - 1};
        }
    }

    /** صفحة آية الكرسي المعتمدة: إطار الطبعة المطبوع جوه الصورة نفسها، وخط دهبي ٣ بكسل برّه. */
    private void showKursi() {
        listBox.removeAllViews();
        shown = new java.util.ArrayList<Hisn.Chapter>();
        shownToken = AdhkarSections.dateKey(System.currentTimeMillis());
        if (pageLabel != null) pageLabel.setText("");

        android.graphics.Bitmap page = loadKursiRef();
        if (page == null) {
            LinearLayout err = Ui.card(this);
            err.addView(Ui.note(this, "صورة صفحة المصحف مش موجودة في التطبيق."));
            listBox.addView(err);
            return;
        }
        // زي ما اعتمدها المالك: الإطار جزء من الصورة نفسها — مفيش كابشن ومفيش إطار زيادة
        android.widget.ImageView iv = new android.widget.ImageView(this);
        iv.setImageBitmap(page);
        int fsVisH = 0;   // ارتفاع الصفحة المرئي بعد شيل الإطار في وضع الشاشة الكاملة
        if (quranFs) {
            // الشاشة الكاملة: نقص إطار الصورة المقاس ونكبّر على **الارتفاع** —
            // الصورة عرضية، فالعرض بيمتد بره الشاشة ويتقص، والطول ياخد الشاشة كلها.
            float[] kf = measuredFrame("kursi_ref.png");
            float kfl = kf == null ? 0.058f : kf[0];
            float kfr = kf == null ? 0.942f : kf[1];
            float kft = kf == null ? 0.030f : kf[2];
            float kfb = kf == null ? 0.968f : kf[3];
            // الصورة عرضية: التكبير على العرض (الارتفاع كان بيطلّع قص مكسور)،
            // وبعد شيل الإطار النص بيكبر فعلًا، وبنوسّطها رأسيًا.
            // العرض المتاح فعلًا (الشاشة − الهامش الجانبي) — التكبير على عرض الشاشة
            // الكامل كان بيسيب ١٨px من يمين الإطار بره الصورة (قص).
            int sw2 = Math.max(1, quranAvailW());
            float ks = sw2 / Math.max(1f, (kfr - kfl) * page.getWidth());
            int visH = Math.round((kfb - kft) * page.getHeight() * ks);
            android.graphics.Matrix km = new android.graphics.Matrix();
            km.setScale(ks, ks);
            km.postTranslate(-kfl * page.getWidth() * ks, -kft * page.getHeight() * ks);
            iv.setScaleType(android.widget.ImageView.ScaleType.MATRIX);
            iv.setImageMatrix(km);
            iv.setLayoutParams(new FrameLayout.LayoutParams(sw2, Math.max(1, visH)));
            iv.setAdjustViewBounds(false);
            fsVisH = Math.max(1, visH);
        } else {
            iv.setAdjustViewBounds(true);
            iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            iv.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        // مفيش مستطيل دهبي مرسوم حواليها: إطار الطبعة اللي جوّه الصورة هو الإطار الوحيد
        // توسيط رأسي: الصورة عريضة (796×627) فالمقاس محكوم بالعرض؛ بنحطها في نص
        // المساحة بدل ما تلزق فوق، والفراغ يتوزّع فوق وتحت. مفيش قص ولا تكبير فوق العرض.
        // المساحة الحقيقية للصفحة = طول الشاشة − الشريط العلوي − الدوك السفلي.
        // quranAvailH() بتخصم ١٧٨dp احتياطي، فكانت بتسيب ~٢٧٠px فراغ زيادة تحت.
        // في الوضع العادي بنسيب هامش زي باقي الشاشة، وفي الكامل بناخد العرض كله —
        // غير كده الصورة العريضة كانت بنفس المقاس في الوضعين فالشاشة الكاملة مالهاش معنى.
        int kursiAvailW = quranAvailW();
        int kursiImgH = fsVisH > 0 ? fsVisH
                : Math.round(kursiAvailW * page.getHeight() / (float) page.getWidth());
        // المساحة الحقيقية = ارتفاع السكرول الفعلي (بعد الشريط العلوي وقبل الدوك).
        // ثابت dp(92) كان بيغلط على كثافات مختلفة، فالصورة كانت بتندفع لتحت.
        int kursiAreaH = Math.max(kursiImgH, scroll != null && scroll.getHeight() > 0
                ? scroll.getHeight() : Fullscreen.screenHeightPx(this) - dp(92));
        // الصورة نفسها هامشها مش متماثل (فوق أكتر من تحت)، فالتوسيط على الصورة
        // بيسيب الإطار مايل لفوق. بنقيس حدود المحتوى جوه الصورة ونوسّط عليه هو.
        int[] cb = contentRows(page);
        float ks = kursiImgH / (float) page.getHeight();
        // في الشاشة الكاملة الإطار متشال بالماتريكس، فالمحتوى بيبدأ من أول الصورة (٠).
        int contentTop = fsVisH > 0 ? 0 : Math.round(cb[0] * ks);
        int contentBot = fsVisH > 0 ? kursiImgH : Math.round(cb[1] * ks);
        int contentH = Math.max(1, contentBot - contentTop);
        int kursiSpare = Math.max(0, kursiAreaH - contentH);
        int kursiTop = kursiSpare / 2 - contentTop;
        FrameLayout fill = new FrameLayout(this);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, kursiImgH);
        flp.topMargin = Math.max(0, kursiTop);
        fill.setLayoutParams(flp);
        final int kImgH = kursiImgH, kCTop = contentTop, kCBot = contentBot;
        fill.post(new Runnable() {
            @Override public void run() {
                if (scroll == null || scroll.getHeight() <= 0) return;
                int areaH = Math.max(kImgH, scroll.getHeight());
                int spare2 = Math.max(0, areaH - Math.max(1, kCBot - kCTop));
                LinearLayout.LayoutParams p2 = (LinearLayout.LayoutParams) fill.getLayoutParams();
                p2.topMargin = Math.max(0, spare2 / 2 - kCTop);
                fill.setLayoutParams(p2);
            }
        });
        // في الشاشة الكاملة الصورة بتاخد المساحة كلها (تكبير بحدود النسبة)، وفي العادي بتحافظ على حجمها
        // (ب) أكبر مساحة ممكنة مع الحفاظ على النسبة (FIT_CENTER) والتوسيط — في العادي
        // والكامل. مفيش قص ولا إعادة رسم: نفس الصورة المعتمدة، بتتحجّم بس.
        iv.setAdjustViewBounds(false);
        fill.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        // الكرسي في الشاشة الكاملة = صفحة المصحف ٤٢ بنفس كود المصحف (قرار المالك).
        fill.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                android.content.Intent fs = new android.content.Intent(
                        AdhkarSectionActivity.this, MushafActivity.class);
                fs.putExtra(MushafActivity.EXTRA_PAGE, PAGE_KURSI);
                fs.putExtra(MushafActivity.EXTRA_FULLSCREEN, true);
                startActivity(fs);
            }
        });
        listBox.addView(fill);
    }

    /** مقاس الصفحة المتاح: الشاشة كلها في الوضع الكامل، وبين الأشرطة في الوضع العادي. */
    private int quranAvailH() {
        return quranFs ? Fullscreen.screenHeightPx(this) - dp(16) : pageHeightPx() - dp(46);
    }

    private int quranAvailW() {
        return Fullscreen.screenWidthPx(this) - (quranFs ? dp(6) : dp(30));
    }

    /** زرار الشاشة الكاملة فوق الصفحة، وضغطة على الصورة نفسها بتعمل نفس الحاجة. */
    private void attachFullscreen(View page) {
        page.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleQuranFullscreen(); }
        });
        if (!(page instanceof FrameLayout)) return;
        android.widget.ImageView btn = new android.widget.ImageView(this);
        btn.setImageResource(R.drawable.ic_fullscreen);
        btn.setColorFilter(0xFFD9BA74);
        int p = dp(8);
        btn.setPadding(p, p, p, p);
        btn.setContentDescription(quranFs ? "خروج من الشاشة الكاملة" : "شاشة كاملة");
        btn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleQuranFullscreen(); }
        });
        ((FrameLayout) page).addView(btn, new FrameLayout.LayoutParams(dp(34), dp(34),
                Gravity.TOP | Gravity.LEFT));
    }

    /** تبديل الشاشة الكاملة: نفس آلية المصحف — الأشرطة تختفي والصفحة تكبر. */
    void toggleQuranFullscreen() {
        // الملك: الشاشة الكاملة = صفحة المصحف نفسها بنفس كوده (قرار المالك)،
        // فبنفتح المصحف على نفس الصفحة في وضع «النص فقط» بدل ما نكبّر صورة الأذكار.
        // الملك = صفحة ٥٦٢، والكرسي = صفحة ٤٢ (آية الكرسي) — نفس كود المصحف.
        int pageNo = tab == AdhkarSections.TAB_MULK
                ? PAGES_MULK[Math.max(0, Math.min(PAGES_MULK.length - 1, mulkIndex))]
                : PAGE_KURSI;
        if (tab == AdhkarSections.TAB_MULK || tab == AdhkarSections.TAB_KURSI) {
            android.content.Intent fs = new android.content.Intent(this, MushafActivity.class);
            fs.putExtra(MushafActivity.EXTRA_PAGE, pageNo);
            fs.putExtra(MushafActivity.EXTRA_FULLSCREEN, true);
            startActivity(fs);
            return;
        }
        quranFs = !quranFs;
        Fullscreen.setChrome(quranFs, fsTop, fsDivider, fsBottom, fsDock);
        if (bodyBox != null) {
            int side = quranFs ? 0 : dp(14);
            bodyBox.setPadding(side, quranFs ? 0 : dp(14), side, 0);
        }
        if (tab == AdhkarSections.TAB_MULK) showMulkPage(mulkIndex);
        else showKursi();
        if (scroll != null) scroll.scrollTo(0, 0);
    }

    /** في الشاشة الكاملة الرجوع بيرجّع الأشرطة الأول، مش بيقفل الشاشة. */
    @Override
    protected void goBack() {
        if (quranFs) {
            toggleQuranFullscreen();
            return;
        }
        super.goBack();
    }

    /** صورة صفحة الكرسي المعتمدة من الأصول — نفس اللي بتعرضها شاشة المعاينة. */
    /** حدود الإطار المقاسة لكل صورة — من assets/quran/page_frames.json (مرة واحدة). */
    private float[] measuredFrame(String assetName) {
        try {
            org.json.JSONObject root = new org.json.JSONObject(
                    new String(readAssetBytes("quran/page_frames.json"), "UTF-8"));
            org.json.JSONObject frames = root.optJSONObject("frames");
            org.json.JSONArray a = frames == null ? null : frames.optJSONArray(assetName);
            if (a == null || a.length() < 4) return null;
            return new float[]{(float) a.getDouble(0), (float) a.getDouble(1),
                    (float) a.getDouble(2), (float) a.getDouble(3)};
        } catch (Throwable t) {
            return null;
        }
    }

    private byte[] readAssetBytes(String path) throws Exception {
        java.io.InputStream in = getAssets().open(path);
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        return bo.toByteArray();
    }

    private android.graphics.Bitmap loadKursiRef() {
        return loadAsset("mushaf_mumtaz/kursi_ref.png");
    }

    private android.graphics.Bitmap loadAsset(String path) {
        try {
            java.io.InputStream in = getAssets().open(path);
            android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeStream(in);
            in.close();
            return b;
        } catch (Throwable t) {
            return null;
        }
    }

    /** صفحة المصحف زي ما هي: الإطار والزخرفة ورقم الصفحة المطبوع، بعرض الشاشة. */
    private org.json.JSONObject cropRects;

    /** [x0,y0,x1,y1] لصفحة المصحف من غير بيانات الصفحة (الحزب/الجزء/اسم السورة/رقم الصفحة). */
    private int[] cropOf(int p) {
        try {
            if (cropRects == null) {
                java.io.InputStream in = getAssets().open("adhkar/mushaf_crops.json");
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                in.close();
                cropRects = new org.json.JSONObject(bo.toString("UTF-8")).getJSONObject("crops");
            }
            org.json.JSONArray a = cropRects.optJSONArray(String.valueOf(p));
            if (a == null) return null;
            int[] out = new int[a.length()];
            for (int i = 0; i < out.length; i++) out[i] = a.getInt(i);
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    /** حدود شريط اسم السورة في الصفحة المقصوصة [آخر صف قبله، أول صف بعده]. */
    private View mushafPage(android.graphics.Bitmap b, int pageNo) {
        int[] r = cropOf(pageNo);
        if (r != null && r.length >= 6) {
            // صفحة بتقف عند آخر آية في السورة: المحتوى لحد آخر آية، وبعده شريط
            // الزخرفة السفلي بتاع الصفحة نفسه عشان الإطار يقفل نضيف من غير قصّ
            // في نص الزخرفة. باقي الصفحة (بداية السورة اللي بعدها) مش بيتعرض هنا،
            // ونصّه محفوظ كامل في المصحف.
            b = stitchStop(b, r);
        } else if (r != null && r[2] > r[0] && r[3] > r[1]
                && r[2] <= b.getWidth() && r[3] <= b.getHeight()) {
            b = android.graphics.Bitmap.createBitmap(b, r[0], r[1], r[2] - r[0], r[3] - r[1]);
        }
        android.widget.ImageView page = new android.widget.ImageView(this);
        page.setImageBitmap(b);
        page.setAdjustViewBounds(true);
        page.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        page.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        // صفحة المصحف المطبوعة بتفضل زي ما هي — مفيش فلتر ليلي عليها.

        // إطار ذهبي حوالين الصفحة المقصوصة (القصّ بيشيل حد الإطار اللي فوق)
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setBackground(Ui.bgStroke(0xFFFFFFFF, Ui.ACCENT, 10f, this));
        int m = dp(4);
        wrap.setPadding(m, m, m, m);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.bottomMargin = dp(8);
        wrap.setLayoutParams(wlp);
        wrap.addView(page);
        return wrap;
    }

    /**
     * قصّ الصفحة عند آخر آية سورة مع إقفال الإطار: المحتوى من r[1] لحد r[3]،
     * وبعده صفوف شريط الزخرفة السفلي من r[4] لـ r[5] زي ما هي في الصفحة.
     */
    private android.graphics.Bitmap stitchStop(android.graphics.Bitmap src, int[] r) {
        int x0 = Math.max(0, r[0]), x1 = Math.min(src.getWidth(), r[2]);
        int stop = Math.max(0, Math.min(src.getHeight(), r[3]));
        int b0 = Math.max(0, Math.min(src.getHeight(), r[4]));
        int b1 = Math.max(0, Math.min(src.getHeight(), r[5]));
        if (x1 <= x0 || stop <= r[1] || b1 <= b0) return src;
        int w = x1 - x0;
        int contentH = stop - Math.max(0, r[1]);
        int bandH = b1 - b0;
        android.graphics.Bitmap out = android.graphics.Bitmap.createBitmap(w, contentH + bandH,
                android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas cv = new android.graphics.Canvas(out);
        cv.drawBitmap(src, new android.graphics.Rect(x0, Math.max(0, r[1]), x1, stop),
                new android.graphics.Rect(0, 0, w, contentH), null);
        cv.drawBitmap(src, new android.graphics.Rect(x0, b0, x1, b1),
                new android.graphics.Rect(0, contentH, w, contentH + bandH), null);
        return out;
    }

    /** وضع ليلي: قلب الإضاءة زي قارئ المصحف. */
    private android.graphics.ColorFilter nightFilter() {
        android.graphics.ColorMatrix m = new android.graphics.ColorMatrix(new float[]{
                0.574f, -1.430f, -0.144f, 0, 255,
                -0.426f, -0.430f, -0.144f, 0, 255,
                -0.426f, -1.430f, 0.856f, 0, 255,
                0, 0, 0, 1, 0});
        return new android.graphics.ColorMatrixColorFilter(m);
    }


    /** شريط سفلي ثابت زي الرئيسية: الرئيسية / الإعدادات. */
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
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        View ind = new View(this);
        ind.setBackgroundColor(active ? 0xFFD4CC9B : 0x00000000);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(51), dp(2));
        ip.topMargin = dp(1);
        col.addView(ind, ip);

        android.widget.ImageView iv = new android.widget.ImageView(this);
        iv.setImageResource(icon);
        iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams ivp = new LinearLayout.LayoutParams(dp(20), dp(21));
        ivp.topMargin = dp(6);
        col.addView(iv, ivp);

        TextView tv = Ui.text(this, label, 10f, color, active);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(0, dp(4), 0, 0);
        col.addView(tv);

        if (target != null) {
            col.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new android.content.Intent(AdhkarSectionActivity.this, target));
                }
            });
        }
        return col;
    }
}
