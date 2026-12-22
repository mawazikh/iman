package com.store.iman;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;

/**
 * قسم الصلاة: كارت الصلاة القادمة، والمواقيت الستة على نفس الشاشة، ومربع الأذان تحت.
 * الشاشة دي هي المواقيت — مفيش مربع «المواقيت» ولا صفحة تانية.
 */
public class SalahActivity extends BaseActivity {

    private static final int GOLD = 0xFFD9BA74;
    private static final int SOFT = 0xFFE5DFB6;
    private static final int MUTED = 0x99E5DFB6;
    private static final int BORDER = 0x40D9BA74;

    private static final int[] ORDER = {PrayerTimes.FAJR, PrayerTimes.SUNRISE, PrayerTimes.DHUHR,
            PrayerTimes.ASR, PrayerTimes.MAGHRIB, PrayerTimes.ISHA};

    private final Handler tick = new Handler(Looper.getMainLooper());
    private final Runnable onTick = new Runnable() {
        @Override
        public void run() {
            refresh();
            tick.postDelayed(this, 1000L);
        }
    };

    private TextView cardLabel, cardName, cardPill;
    private LinearLayout timesBox;

    /** مواقيت اليوم محفوظة: العدّاد بيتحدّث كل ثانية، فالحساب مرة في اليوم أو لما الإعدادات تتغير. */
    private String ptKey;
    private PrayerTimes pt;
    private String ptNextKey;
    private PrayerTimes ptNext;

    @Override
    protected String screenTitle() {
        return "الصلاة";
    }

    @Override
    protected void build(LinearLayout body) {
        // الشاشة دي غامقة بقيم الرندر المعتمد نفسه، مهما كان ثيم التطبيق فاتح.
        View content = findViewById(android.R.id.content);
        if (content instanceof ViewGroup && ((ViewGroup) content).getChildCount() > 0) {
            View rootView = ((ViewGroup) content).getChildAt(0);
            rootView.setBackgroundColor(0xFF0E2B26);
            if (rootView instanceof LinearLayout && ((LinearLayout) rootView).getChildCount() > 0) {
                LinearLayout rootBox = (LinearLayout) rootView;
                // شريط الأدوات بيتشال: العنوان بيقعد في وسط الشاشة على الخلفية الغامقة زي الرندر المعتمد
                View bar = rootBox.getChildAt(0);
                bar.setVisibility(View.GONE);
                bar.setLayoutParams(new LinearLayout.LayoutParams(0, 0));
            }
        }
        if (scroll != null) scroll.setBackgroundColor(0xFF0E2B26);
        body.setBackgroundColor(0xFF0E2B26);
        int p20 = dp(20);
        body.setPadding(p20, dp(24), p20, dp(22));
        TextView title = Ui.text(this, "الصلاة", 27f, 0xFFD9BA74, true);
        title.setGravity(Gravity.CENTER);
        body.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // نفس فراغ الرندر المعتمد بين العنوان وكارت الصلاة
        View gap = new View(this);
        body.addView(gap, new LinearLayout.LayoutParams(1, dp(14)));

        body.addView(nextCard());
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        tlp.topMargin = dp(14);
        body.addView(timesCard(), tlp);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(84));
        alp.topMargin = dp(14);
        body.addView(adhanEntry(), alp);
    }

    @Override
    protected void onStart() {
        super.onStart();
        tick.post(onTick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        tick.removeCallbacks(onTick);
    }

    private GradientDrawable box(int color, int stroke, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(radiusDp));
        g.setColor(color);
        if (stroke != 0) g.setStroke(Math.max(1, dp(1.5f)), stroke);
        return g;
    }

    private static String sig(Calendar day, Prefs p) {
        return day.get(Calendar.YEAR) + "-" + day.get(Calendar.DAY_OF_YEAR) + "|"
                + p.getLat() + "|" + p.getLon() + "|" + p.getPrayerMethod() + "|" + p.isHanafiAsr();
    }

    /** مواقيت اليوم (محفوظة). */
    private PrayerTimes today() {
        Calendar now = Calendar.getInstance();
        if (testNow != null) now.setTimeInMillis(testNow);
        String k = sig(now, prefs);
        if (pt == null || !k.equals(ptKey)) {
            pt = PrayerTimes.compute(now, prefs.getLat(), prefs.getLon(),
                    PrayerTimes.method(prefs.getPrayerMethod()), prefs.isHanafiAsr());
            ptKey = k;
        }
        return pt;
    }

    /** مواقيت بكرة (محفوظة) — بعد العشاء الكارت بيشاور على فجر بكرة. */
    private PrayerTimes tomorrow() {
        Calendar d = Calendar.getInstance();
        d.add(Calendar.DAY_OF_MONTH, 1);
        String k = sig(d, prefs);
        if (ptNext == null || !k.equals(ptNextKey)) {
            ptNext = PrayerTimes.compute(d, prefs.getLat(), prefs.getLon(),
                    PrayerTimes.method(prefs.getPrayerMethod()), prefs.isHanafiAsr());
            ptNextKey = k;
        }
        return ptNext;
    }

    // ---------- كارت الصلاة القادمة ----------

    private View nextCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setBackground(box(0xFF12352E, BORDER, 18f));
        card.setPadding(dp(18), dp(15), dp(18), dp(15));

        cardLabel = Ui.text(this, "", 13f, MUTED, false);
        cardLabel.setGravity(Gravity.CENTER);
        card.addView(cardLabel);

        cardName = Ui.text(this, "", 25f, GOLD, true);
        cardName.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = dp(6);
        card.addView(cardName, nlp);

        cardPill = Ui.text(this, "", 14f, 0xFF0E2B26, true);
        cardPill.setGravity(Gravity.CENTER);
        cardPill.setBackground(box(GOLD, 0, 20f));
        cardPill.setPadding(dp(16), dp(6), dp(16), dp(6));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = dp(9);
        card.addView(cardPill, plp);

        return card;
    }

    // ---------- المواقيت الستة ----------

    private View timesCard() {
        timesBox = new LinearLayout(this);
        timesBox.setOrientation(LinearLayout.VERTICAL);
        timesBox.setBackground(box(0xFF12352E, BORDER, 18f));
        timesBox.setPadding(dp(16), dp(10), dp(16), dp(10));

        TextView dl = Ui.text(this, prefs.getLocationLabel() + " · " + HijriDate.format(System.currentTimeMillis()),
                12f, MUTED, false);
        dl.setGravity(Gravity.CENTER);
        timesBox.addView(dl, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        for (int i = 0; i < ORDER.length; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(4), 0, dp(4), 0);
            row.setTag(ORDER[i]);

            TextView nm = Ui.text(this, PrayerTimes.NAMES[ORDER[i]], 19f, SOFT, false);
            nm.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
            nm.setTag("name");
            row.addView(nm, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            TextView badge = Ui.text(this, "", 11f, 0xFF0E2B26, true);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(box(GOLD, 0, 12f));
            badge.setPadding(dp(9), dp(3), dp(9), dp(3));
            badge.setTag("badge");
            badge.setVisibility(View.GONE);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.rightMargin = dp(8);
            row.addView(badge, blp);

            row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

            TextView tm = Ui.text(this, "", 21f, SOFT, false);
            tm.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
            tm.setTag("time");
            row.addView(tm, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            timesBox.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            if (i < ORDER.length - 1) {
                View div = new View(this);
                div.setBackgroundColor(0x1FD9BA74);
                timesBox.addView(div, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(0.6f))));
            }
        }
        return timesBox;
    }

    // ---------- الأذان ----------

    private View adhanEntry() {
        LinearLayout entry = new LinearLayout(this);
        entry.setOrientation(LinearLayout.HORIZONTAL);
        entry.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        entry.setGravity(Gravity.CENTER_VERTICAL);
        entry.setBackground(box(0xFF12352E, BORDER, 18f));
        entry.setPadding(dp(18), dp(12), dp(18), dp(12));

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_mosque);
        icon.setColorFilter(GOLD);
        entry.addView(icon, new LinearLayout.LayoutParams(dp(40), dp(40)));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        col.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        colLp.rightMargin = dp(14);

        TextView title = Ui.text(this, "الأذان", 20f, 0xFFE5DFB6, true);
        title.setGravity(Gravity.RIGHT);
        TextView sub = Ui.text(this, "صوت الأذان واختيار المؤذن", 12.5f, MUTED, false);
        sub.setGravity(Gravity.RIGHT);
        col.addView(title);
        col.addView(sub);
        entry.addView(col, colLp);

        TextView arrow = Ui.text(this, "\u2190", 20f, GOLD, true);
        entry.addView(arrow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        entry.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(SalahActivity.this, AdhanActivity.class));
            }
        });
        return entry;
    }

    // ---------- الحالة الحية ----------

    /** الصلاة اللي أذانها جه وإقامتها لسه جاية — بترجع -1 لو مفيش. */
    private int inIqamaWindow(PrayerTimes t, long now) {
        for (int p : ORDER) {
            if (p == PrayerTimes.SUNRISE) continue;
            if (!prefs.isIqamaEnabled(p)) continue;
            long adhan = t.timeMillis[p];
            long iqama = adhan + prefs.getIqamaMinutes(p) * 60000L;
            if (now >= adhan && now < iqama) return p;
        }
        return -1;
    }

    /** ساعة ثابتة للاختبارات بس — بتفضل null في التطبيق. */
    static Long testNow;

    private void refresh() {
        if (timesBox == null || cardName == null) return;
        try {
            long now = testNow != null ? testNow : System.currentTimeMillis();
            PrayerTimes t = today();
            int nowIqama = inIqamaWindow(t, now);

            // «القادمة» أو «الآن» في القائمة
            int nextIdx = -1;
            for (int p : ORDER) {
                if (p == PrayerTimes.SUNRISE) continue;
                if (t.timeMillis[p] > now) { nextIdx = p; break; }
            }
            int markNow = nowIqama;
            int markNext = nowIqama < 0 ? nextIdx : -1;

            for (int i = 0; i < timesBox.getChildCount(); i++) {
                View child = timesBox.getChildAt(i);
                if (!(child instanceof LinearLayout) || !(child.getTag() instanceof Integer)) continue;
                int p = (Integer) child.getTag();
                LinearLayout row = (LinearLayout) child;
                TextView nm = (TextView) row.findViewWithTag("name");
                TextView tm = (TextView) row.findViewWithTag("time");
                TextView badge = (TextView) row.findViewWithTag("badge");
                boolean isNow = p == markNow;
                boolean isNext = p == markNext;
                nm.setTextColor(isNow || isNext ? GOLD : SOFT);
                nm.setTypeface(nm.getTypeface(), (isNow || isNext)
                        ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
                tm.setTextColor(isNow || isNext ? GOLD : SOFT);
                tm.setTypeface(tm.getTypeface(), (isNow || isNext)
                        ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
                tm.setText(Text.clock(t.timeMillis[p]));
                if (isNow) {
                    badge.setText("الآن");
                    badge.setVisibility(View.VISIBLE);
                } else if (isNext) {
                    badge.setText("القادمة");
                    badge.setVisibility(View.VISIBLE);
                } else {
                    badge.setVisibility(View.GONE);
                }
            }

            // الكارت
            if (nowIqama >= 0) {
                long iqama = t.timeMillis[nowIqama] + prefs.getIqamaMinutes(nowIqama) * 60000L;
                cardLabel.setText("أذان " + PrayerTimes.NAMES[nowIqama] + " "
                        + Text.clock(t.timeMillis[nowIqama]));
                cardName.setText("الإقامة " + Text.clock(iqama));
                cardPill.setText("باقي " + MainActivity.countdownText(Math.max(0, iqama - now)));
            } else {
                int p = nextIdx;
                long at;
                if (p < 0) {
                    at = tomorrow().timeMillis[PrayerTimes.FAJR];
                    p = PrayerTimes.FAJR;
                } else {
                    at = t.timeMillis[p];
                }
                cardLabel.setText("الصلاة القادمة");
                cardName.setText(PrayerTimes.NAMES[p] + " " + Text.clock(at));
                cardPill.setText("باقي " + MainActivity.countdownText(Math.max(0, at - now)));
            }
        } catch (Throwable ignored) {
        }
    }
}
