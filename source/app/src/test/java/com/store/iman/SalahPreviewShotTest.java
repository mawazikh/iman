package com.store.iman;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Calendar;

/**
 * معاينة شاشة قسم الصلاة — تلات تصميمات للاختيار بينهم. عرض بس، مش الشاشة الحقيقية.
 * A: قائمة صفوف. B: خط زمني بنقط. C: مربعات صغيرة.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SalahPreviewShotTest {

    private static final String DIR = "/downloads/prayer-preview/";
    private static final int W = 1080, H = 1920;

    private static final int BG = 0xFF0E2B26;
    private static final int CARD = 0xFF12352E;
    private static final int GOLD = 0xFFD9BA74;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0x99E5DFB6;
    private static final int SOFT = 0xFFE5DFB6;
    private static final int BORDER = 0x40D9BA74;

    private static final int[] ORDER = {PrayerTimes.FAJR, PrayerTimes.SUNRISE, PrayerTimes.DHUHR,
            PrayerTimes.ASR, PrayerTimes.MAGHRIB, PrayerTimes.ISHA};

    private static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    private static GradientDrawable box(int color, int stroke, float radius, Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(c, radius));
        g.setColor(color);
        if (stroke != 0) g.setStroke(Math.max(1, dp(c, 1.5f)), stroke);
        return g;
    }

    private static TextView txt(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        return t;
    }

    private static PrayerTimes times() {
        Calendar day = Calendar.getInstance();
        day.set(2026, Calendar.DECEMBER, 21, 12, 0, 0);
        return PrayerTimes.compute(day, 30.0131, 31.2089, PrayerTimes.method("egypt"), false);
    }

    /** حالة العرض: الوقت الحالي، الصلاة الجاية، وكارت الصلاة القادمة. */
    private static final class State {
        final boolean iqama;
        final int nextPrayer;
        final String top, nameTime, countdown, note;

        State(boolean iqama, PrayerTimes pt) {
            this.iqama = iqama;
            if (iqama) {
                nextPrayer = PrayerTimes.FAJR;
                top = "أذان الفجر " + Text.clock(pt.timeMillis[PrayerTimes.FAJR]);
                nameTime = "الإقامة " + Text.clock(pt.timeMillis[PrayerTimes.FAJR] + 8 * 60000L);
                countdown = "باقي " + MainActivity.countdownText(5 * 60000L);
                note = "الشروق " + Text.clock(pt.timeMillis[PrayerTimes.SUNRISE]);
            } else {
                nextPrayer = PrayerTimes.MAGHRIB;
                top = "الصلاة القادمة";
                nameTime = PrayerTimes.NAMES[PrayerTimes.MAGHRIB] + " "
                        + Text.clock(pt.timeMillis[PrayerTimes.MAGHRIB]);
                countdown = "باقي " + MainActivity.countdownText(3600000L + 19 * 60000L);
                note = "العصر " + Text.clock(pt.timeMillis[PrayerTimes.ASR])
                        + " · العشاء " + Text.clock(pt.timeMillis[PrayerTimes.ISHA]);
            }
        }
    }

    private static LinearLayout root(Context c) {
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(BG);
        int pad = dp(c, 20);
        root.setPadding(pad, dp(c, 24), pad, dp(c, 22));
        return root;
    }

    private static void header(Context c, LinearLayout root) {
        TextView head = txt(c, "الصلاة", 27f, GOLD, true);
        root.addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private static void nextCard(Context c, LinearLayout root, State st) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(box(CARD, BORDER, 18f, c));
        card.setPadding(dp(c, 18), dp(c, 15), dp(c, 18), dp(c, 15));
        card.setGravity(Gravity.CENTER);

        card.addView(txt(c, st.top, 13f, MUTED, false));
        TextView nt = txt(c, st.nameTime, 25f, GOLD, true);
        LinearLayout.LayoutParams ntlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ntlp.topMargin = dp(c, 6);
        card.addView(nt, ntlp);

        TextView pill = txt(c, st.countdown, 14f, BG, true);
        pill.setBackground(box(GOLD, 0, 20f, c));
        pill.setPadding(dp(c, 16), dp(c, 6), dp(c, 16), dp(c, 6));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = dp(c, 9);
        card.addView(pill, plp);

        TextView n = txt(c, st.note, 12f, MUTED, false);
        LinearLayout.LayoutParams nlp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp2.topMargin = dp(c, 7);
        card.addView(n, nlp2);

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(c, 14);
        root.addView(card, clp);
    }

    private static void adhanEntry(Context c, LinearLayout root) {
        LinearLayout adhan = new LinearLayout(c);
        adhan.setOrientation(LinearLayout.HORIZONTAL);
        adhan.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        adhan.setGravity(Gravity.CENTER_VERTICAL);
        adhan.setBackground(box(CARD, BORDER, 18f, c));
        adhan.setPadding(dp(c, 18), dp(c, 12), dp(c, 18), dp(c, 12));

        ImageView icon = new ImageView(c);
        icon.setImageResource(R.drawable.ic_mosque);
        icon.setColorFilter(GOLD);
        adhan.addView(icon, new LinearLayout.LayoutParams(dp(c, 40), dp(c, 40)));

        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        col.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        colLp.rightMargin = dp(c, 14);
        TextView at = txt(c, "الأذان", 20f, WHITE, true);
        at.setGravity(Gravity.RIGHT);
        TextView as = txt(c, "صوت الأذان واختيار المؤذن", 12.5f, MUTED, false);
        as.setGravity(Gravity.RIGHT);
        col.addView(at);
        col.addView(as);
        adhan.addView(col, colLp);

        TextView arrow = txt(c, "\u2190", 20f, GOLD, true);
        adhan.addView(arrow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 84));
        alp.topMargin = dp(c, 14);
        root.addView(adhan, alp);
    }

    private static View divider(Context c) {
        View div = new View(c);
        div.setBackgroundColor(0x1FD9BA74);
        return div;
    }

    // ---------- A: قائمة صفوف ----------
    private static View variantA(Context c, State st, PrayerTimes pt) {
        LinearLayout root = root(c);
        header(c, root);
        nextCard(c, root, st);

        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(box(CARD, BORDER, 18f, c));
        card.setPadding(dp(c, 16), dp(c, 10), dp(c, 16), dp(c, 10));

        TextView dl = txt(c, "الجيزة · " + HijriDate.format(System.currentTimeMillis()), 12f, MUTED, false);
        card.addView(dl, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        for (int i = 0; i < ORDER.length; i++) {
            int p = ORDER[i];
            boolean isNext = p == st.nextPrayer;
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(c, 4), 0, dp(c, 4), 0);

            TextView nm = txt(c, PrayerTimes.NAMES[p], 19f, isNext ? GOLD : SOFT, isNext);
            nm.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
            row.addView(nm, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            if (isNext) {
                TextView b = txt(c, st.iqama ? "الآن" : "القادمة", 11f, BG, true);
                b.setBackground(box(GOLD, 0, 12f, c));
                b.setPadding(dp(c, 9), dp(c, 3), dp(c, 9), dp(c, 3));
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                blp.rightMargin = dp(c, 8);
                row.addView(b, blp);
            }

            row.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1f));

            TextView tm = txt(c, Text.clock(pt.timeMillis[p]), 21f, isNext ? GOLD : SOFT, isNext);
            tm.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
            row.addView(tm, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            card.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            if (i < ORDER.length - 1) {
                card.addView(divider(c), new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 0.6f))));
            }
        }

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        clp.topMargin = dp(c, 14);
        root.addView(card, clp);
        adhanEntry(c, root);
        return root;
    }

    // ---------- B: خط زمني ----------
    private static View variantB(Context c, State st, PrayerTimes pt) {
        LinearLayout root = root(c);
        header(c, root);
        nextCard(c, root, st);

        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(box(CARD, BORDER, 18f, c));
        card.setPadding(dp(c, 16), dp(c, 10), dp(c, 16), dp(c, 10));

        TextView dl = txt(c, "الجيزة · " + HijriDate.format(System.currentTimeMillis()), 12f, MUTED, false);
        card.addView(dl, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        for (int i = 0; i < ORDER.length; i++) {
            int p = ORDER[i];
            boolean isNext = p == st.nextPrayer;

            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            row.setGravity(Gravity.CENTER_VERTICAL);

            // عمود الخط الزمني: خط رأسي + نقطة
            FrameLayout lineCol = new FrameLayout(c);
            View line = new View(c);
            line.setBackgroundColor(isNext ? 0x80D9BA74 : 0x33D9BA74);
            FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(
                    Math.max(1, dp(c, 2)), ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER_HORIZONTAL);
            lineCol.addView(line, llp);
            View dot = new View(c);
            int d = isNext ? dp(c, 16) : dp(c, 10);
            dot.setBackground(box(isNext ? GOLD : 0x66D9BA74, 0, 20f, c));
            FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(d, d, Gravity.CENTER);
            lineCol.addView(dot, dlp);
            LinearLayout.LayoutParams lclp = new LinearLayout.LayoutParams(dp(c, 26),
                    ViewGroup.LayoutParams.MATCH_PARENT);
            row.addView(lineCol, lclp);

            LinearLayout col = new LinearLayout(c);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            col.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            colLp.rightMargin = dp(c, 6);

            LinearLayout line2 = new LinearLayout(c);
            line2.setOrientation(LinearLayout.HORIZONTAL);
            line2.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            line2.setGravity(Gravity.CENTER_VERTICAL);

            TextView nm = txt(c, PrayerTimes.NAMES[p], isNext ? 21f : 17f, isNext ? GOLD : SOFT, isNext);
            nm.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
            line2.addView(nm, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            if (isNext) {
                TextView b = txt(c, st.iqama ? "الآن" : "القادمة", 11f, BG, true);
                b.setBackground(box(GOLD, 0, 12f, c));
                b.setPadding(dp(c, 9), dp(c, 3), dp(c, 9), dp(c, 3));
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                blp.rightMargin = dp(c, 8);
                line2.addView(b, blp);
            }

            line2.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1f));
            TextView tm = txt(c, Text.clock(pt.timeMillis[p]), isNext ? 22f : 18f, isNext ? GOLD : SOFT, isNext);
            tm.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
            line2.addView(tm, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            col.addView(line2);
            row.addView(col, colLp);

            card.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        }

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        clp.topMargin = dp(c, 14);
        root.addView(card, clp);
        adhanEntry(c, root);
        return root;
    }

    // ---------- C: مربعات صغيرة ----------
    private static int iconFor(int prayer) {
        switch (prayer) {
            case PrayerTimes.FAJR: return R.drawable.ic_sec_1_3_dawn;
            case PrayerTimes.SUNRISE: return R.drawable.ic_sec_1_1_sunrise;
            case PrayerTimes.DHUHR: return R.drawable.ic_sec_1_2_sun;
            case PrayerTimes.ASR: return R.drawable.ic_sec_1_4_clock;
            case PrayerTimes.MAGHRIB: return R.drawable.ic_sec_2_1_sunset;
            default: return R.drawable.ic_sec_2_2_crescent;
        }
    }

    private static View variantC(Context c, State st, PrayerTimes pt) {
        LinearLayout root = root(c);
        header(c, root);
        nextCard(c, root, st);

        TextView dl = txt(c, "الجيزة · " + HijriDate.format(System.currentTimeMillis()), 12f, MUTED, false);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = dp(c, 12);
        root.addView(dl, dlp);

        LinearLayout grid = new LinearLayout(c);
        grid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        glp.topMargin = dp(c, 6);
        root.addView(grid, glp);

        for (int r = 0; r < 3; r++) {
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
            for (int col = 0; col < 2; col++) {
                int p = ORDER[r * 2 + col];
                boolean isNext = p == st.nextPrayer;

                LinearLayout cell = new LinearLayout(c);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER);
                cell.setBackground(box(isNext ? 0xFF1B4B41 : CARD, isNext ? GOLD : BORDER, 16f, c));
                cell.setPadding(dp(c, 6), dp(c, 6), dp(c, 6), dp(c, 6));

                ImageView icon = new ImageView(c);
                icon.setImageResource(iconFor(p));
                icon.setColorFilter(isNext ? GOLD : 0xB3D9BA74);
                cell.addView(icon, new LinearLayout.LayoutParams(dp(c, 26), dp(c, 26)));

                TextView nm = txt(c, PrayerTimes.NAMES[p], 13f, isNext ? GOLD : SOFT, isNext);
                LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                nlp.topMargin = dp(c, 4);
                cell.addView(nm, nlp);

                TextView tm = txt(c, Text.clock(pt.timeMillis[p]), 15f, isNext ? GOLD : WHITE, true);
                cell.addView(tm);

                if (isNext) {
                    TextView b = txt(c, st.iqama ? "الآن" : "القادمة", 9f, BG, true);
                    b.setBackground(box(GOLD, 0, 10f, c));
                    b.setPadding(dp(c, 7), dp(c, 2), dp(c, 7), dp(c, 2));
                    LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    blp.topMargin = dp(c, 4);
                    cell.addView(b, blp);
                }

                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                clp.setMargins(dp(c, 5), dp(c, 5), dp(c, 5), dp(c, 5));
                row.addView(cell, clp);
            }
            grid.addView(row, rlp);
        }

        adhanEntry(c, root);
        return root;
    }

    private static void shot(View root, String name) throws Exception {
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        System.out.println("PREVIEW " + name);
    }

    @Test
    public void threeVariants() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        PrayerTimes pt = times();
        shot(variantA(c, new State(false, pt), pt), "A-list.png");
        shot(variantB(c, new State(false, pt), pt), "B-timeline.png");
        shot(variantC(c, new State(false, pt), pt), "C-cards.png");
        shot(variantA(c, new State(true, pt), pt), "A-list-iqama.png");
    }
}
