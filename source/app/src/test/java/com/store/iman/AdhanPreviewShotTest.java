package com.store.iman;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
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

/**
 * معاينة شاشة الأذان — تلات تصميمات للاختيار. عرض بس، مش الشاشة الحقيقية.
 * كلهم فيهم نفس عناصر التحكم الموجودة اليوم.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AdhanPreviewShotTest {

    private static final String DIR = "/downloads/adhan-preview/";
    private static final int W = 1080, H = 2400;

    private static final int BG = 0xFF0E2B26;
    private static final int CARD = 0xFF12352E;
    private static final int GOLD = 0xFFD9BA74;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0x99E5DFB6;
    private static final int SOFT = 0xFFE5DFB6;
    private static final int BORDER = 0x40D9BA74;

    private static final String[] PRAYERS = {"الفجر", "الظهر", "العصر", "المغرب", "العشاء"};
    private static final String MUEZZIN = "ماجد حكيم · المسجد النبوي · المدينة المنورة";
    private static final String IQAMA = "بعد الأذان بـ ٢٠ دقيقة";
    private static final String IQAMA_SOUND = "مشاري العفاسي";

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
        t.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        return t;
    }

    private static CheckBox check(Context c, String label, boolean on) {
        CheckBox b = new CheckBox(c);
        b.setText(label);
        b.setTextSize(13f);
        b.setTextColor(SOFT);
        b.setChecked(on);
        b.setButtonTintList(ColorStateList.valueOf(GOLD));
        b.setPadding(0, 0, dp(c, 4), 0);
        return b;
    }

    /** سطر قيمة: تسمية صغيرة + القيمة + سهم. */
    private static LinearLayout valueRow(Context c, String label, String value, boolean play, boolean line) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(c, 12), dp(c, 9), dp(c, 12), dp(c, 9));
        if (line) row.setBackground(box(0x14D9BA74, BORDER, 12f, c));

        TextView l = txt(c, label, 12f, MUTED, false);
        row.addView(l, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView v = txt(c, value, 14f, WHITE, true);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        vlp.rightMargin = dp(c, 10);
        row.addView(v, vlp);

        if (play) {
            ImageView p = new ImageView(c);
            p.setImageResource(R.drawable.ic_media_play);
            p.setColorFilter(GOLD);
            row.addView(p, new LinearLayout.LayoutParams(dp(c, 20), dp(c, 20)));
        } else {
            TextView arrow = txt(c, "\u25BE", 12f, GOLD, true);
            row.addView(arrow, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        return row;
    }

    private static LinearLayout prayerHeader(Context c, String name, boolean adhan, boolean iqama) {
        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        TextView t = txt(c, name, 18f, GOLD, true);
        head.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(check(c, "أذان", adhan), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        head.addView(check(c, "إقامة", iqama), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return head;
    }

    private static void rows(Context c, LinearLayout into) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, 4);
        into.addView(valueRow(c, "المؤذن", MUEZZIN, true, true), lp);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp2.topMargin = dp(c, 4);
        into.addView(valueRow(c, "الإقامة", IQAMA, false, true), lp2);
        LinearLayout.LayoutParams lp3 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp3.topMargin = dp(c, 4);
        into.addView(valueRow(c, "صوت الإقامة", IQAMA_SOUND, false, true), lp3);
    }

    /** نسخة مضغوطة من السطور — عشان خمس كروت يبانوا على شاشة واحدة. */
    private static void rowsCompact(Context c, LinearLayout into) {
        String[][] data = {
                {"المؤذن", MUEZZIN, "1"},
                {"الإقامة", IQAMA, "0"},
                {"صوت الإقامة", IQAMA_SOUND, "0"},
        };
        for (String[] d : data) {
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(c, 10), dp(c, 4), dp(c, 10), dp(c, 4));
            row.setBackground(box(0x14D9BA74, BORDER, 10f, c));

            TextView l = txt(c, d[0], 11f, MUTED, false);
            row.addView(l, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            TextView v = txt(c, d[1], 12f, WHITE, true);
            LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            vlp.rightMargin = dp(c, 8);
            row.addView(v, vlp);
            if ("1".equals(d[2])) {
                ImageView p = new ImageView(c);
                p.setImageResource(R.drawable.ic_media_play);
                p.setColorFilter(GOLD);
                row.addView(p, new LinearLayout.LayoutParams(dp(c, 16), dp(c, 16)));
            } else {
                TextView arrow = txt(c, "\u25BE", 11f, GOLD, true);
                row.addView(arrow, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(c, 3);
            into.addView(row, lp);
        }
    }

    /** سطر واحد فيه التلات قيم كشرائح — عشان كل صلاة تبقى كارت قصير يبان كامل. */
    private static void rowsChips(Context c, LinearLayout into) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, 4);

        row.addView(chip(c, MUEZZIN, true), new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1.6f));
        LinearLayout.LayoutParams c2 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        c2.rightMargin = dp(c, 4);
        row.addView(chip(c, IQAMA, false), c2);
        LinearLayout.LayoutParams c3 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        c3.rightMargin = dp(c, 4);
        row.addView(chip(c, IQAMA_SOUND, false), c3);
        into.addView(row, lp);
    }

    private static LinearLayout chip(Context c, String value, boolean play) {
        LinearLayout chip = new LinearLayout(c);
        chip.setOrientation(LinearLayout.HORIZONTAL);
        chip.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        chip.setGravity(Gravity.CENTER_VERTICAL);
        chip.setBackground(box(0x14D9BA74, BORDER, 10f, c));
        chip.setPadding(dp(c, 8), dp(c, 5), dp(c, 8), dp(c, 5));
        TextView v = txt(c, value, 11f, WHITE, true);
        chip.addView(v, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (play) {
            ImageView p = new ImageView(c);
            p.setImageResource(R.drawable.ic_media_play);
            p.setColorFilter(GOLD);
            chip.addView(p, new LinearLayout.LayoutParams(dp(c, 14), dp(c, 14)));
        }
        return chip;
    }

    private static View shuruqCard(Context c) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(box(CARD, BORDER, 18f, c));
        card.setPadding(dp(c, 16), dp(c, 12), dp(c, 16), dp(c, 12));

        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = txt(c, "تنبيه الشروق", 18f, GOLD, true);
        head.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(check(c, "تنبيه عند شروق الشمس", true),
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(head);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, 6);
        card.addView(valueRow(c, "صوت التنبيه", "تلاوة مشاري: أشرقت الأرض بنور ربها", false, true), lp);
        return card;
    }


    /** كارت تنبيه السحور — نفس معاملة كارت الشروق، وبنفس عناصر الشاشة الحقيقية. */
    private static View suhoorCard(Context c) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(box(CARD, BORDER, 18f, c));
        card.setPadding(dp(c, 16), dp(c, 12), dp(c, 16), dp(c, 12));

        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = txt(c, "السحور", 18f, GOLD, true);
        head.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(check(c, "تنبيه السحور قبل الفجر", false),
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(head);

        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp1.topMargin = dp(c, 6);
        card.addView(valueRow(c, "وقت التنبيه قبل الفجر", "قبل الفجر بـ ٣٠ دقيقة", false, true), lp1);

        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp2.topMargin = dp(c, 4);
        card.addView(valueRow(c, "صوت المسحراتي", "صوت المسحراتي", true, true), lp2);
        return card;
    }

    private static LinearLayout root(Context c) {
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(BG);
        int pad = dp(c, 18);
        root.setPadding(pad, dp(c, 22), pad, dp(c, 22));
        TextView head = txt(c, "الأذان", 27f, GOLD, true);
        head.setGravity(Gravity.CENTER);
        root.addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return root;
    }

    // A: نفس التركيب الحالي بسكن جديد
    private static View variantA(Context c) {
        LinearLayout root = root(c);
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(box(CARD, BORDER, 18f, c));
        card.setPadding(dp(c, 14), dp(c, 10), dp(c, 14), dp(c, 10));

        for (int i = 0; i < PRAYERS.length; i++) {
            card.addView(prayerHeader(c, PRAYERS[i], true, true));
            rows(c, card);
            if (i < PRAYERS.length - 1) {
                View div = new View(c);
                div.setBackgroundColor(0x1FD9BA74);
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 0.6f)));
                dlp.topMargin = dp(c, 8);
                dlp.bottomMargin = dp(c, 4);
                card.addView(div, dlp);
            }
        }
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        root.addView(card, clp);

        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(c, 12);
        root.addView(shuruqCard(c), slp);
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ulp.topMargin = dp(c, 12);
        root.addView(suhoorCard(c), ulp);
        return root;
    }

    // B: كارت لكل صلاة
    private static View variantB(Context c) {
        LinearLayout root = root(c);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(col, colLp);

        for (int i = 0; i < PRAYERS.length; i++) {
            LinearLayout card = new LinearLayout(c);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(box(CARD, BORDER, 16f, c));
            card.setPadding(dp(c, 12), dp(c, 6), dp(c, 12), dp(c, 6));
            card.addView(prayerHeader(c, PRAYERS[i], true, true));
            rowsChips(c, card);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(c, 8);
            col.addView(card, lp);
        }

        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(c, 10);
        root.addView(shuruqCard(c), slp);
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ulp.topMargin = dp(c, 8);
        root.addView(suhoorCard(c), ulp);
        return root;
    }

    // C: إعدادات مشتركة مرة واحدة + قائمة الصلوات
    private static View variantC(Context c) {
        LinearLayout root = root(c);

        LinearLayout shared = new LinearLayout(c);
        shared.setOrientation(LinearLayout.VERTICAL);
        shared.setBackground(box(CARD, BORDER, 18f, c));
        shared.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
        rows(c, shared);
        LinearLayout.LayoutParams shlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        root.addView(shared, shlp);

        LinearLayout list = new LinearLayout(c);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setBackground(box(CARD, BORDER, 18f, c));
        list.setPadding(dp(c, 14), dp(c, 10), dp(c, 14), dp(c, 10));
        for (int i = 0; i < PRAYERS.length; i++) {
            LinearLayout row = prayerHeader(c, PRAYERS[i], true, true);
            row.setPadding(dp(c, 4), dp(c, 6), dp(c, 4), dp(c, 6));
            list.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            if (i < PRAYERS.length - 1) {
                View div = new View(c);
                div.setBackgroundColor(0x1FD9BA74);
                list.addView(div, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 0.6f))));
            }
        }
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        llp.topMargin = dp(c, 12);
        root.addView(list, llp);

        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(c, 12);
        root.addView(shuruqCard(c), slp);
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ulp.topMargin = dp(c, 12);
        root.addView(suhoorCard(c), ulp);
        return root;
    }

    private static void shot(View root, String name) throws Exception {
        shot(root, name, H);
    }

    private static void shot(View root, String name, int h) throws Exception {
        if (h <= 0) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(8000, View.MeasureSpec.AT_MOST));
            h = root.getMeasuredHeight();
        } else {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        }
        root.layout(0, 0, W, h);
        Bitmap bmp = Bitmap.createBitmap(W, h, Bitmap.Config.ARGB_8888);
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
        shot(variantA(c), "adhan-A.png", 0);
        shot(variantB(c), "adhan-B.png", 2520);
        shot(variantC(c), "adhan-C.png", 2520);
    }
}
