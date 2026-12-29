package com.store.iman;

import android.app.Activity;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/** أدوات مشتركة لشاشات الزكاة: الحقول، والحول، وعرض النتيجة. كل رقم معروض جاي من Zakat.Result. */
public class ZakatUi {

    private ZakatUi() {
    }

    /** حقل رقمي بعنوان فوقه وسطر خطأ تحته. */
    public static EditText field(LinearLayout parent, String label, String hint) {
        android.content.Context a = parent.getContext();
        parent.addView(Ui.note(a, label));
        EditText e = new EditText(a);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setTextSize(16f);
        e.setHint(hint == null ? "0" : hint);
        e.setContentDescription(label);
        e.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        parent.addView(e);
        return e;
    }

    /** سطر خطأ تحت الحقل، بيرجع الـTextView عشان الحقل يكتب فيه. */
    public static TextView errorLine(LinearLayout parent) {
        TextView t = Ui.note(parent.getContext(), "");
        t.setVisibility(TextView.GONE);
        parent.addView(t);
        return t;
    }

    /** يقرأ حقل ويعلّم الخطأ تحته. بيرجع ٠ لو الخانة فاضية (مش خطأ). */
    public static double read(EditText e, TextView err) {
        Zakat.Parsed p = Zakat.parseAmount(e.getText().toString());
        if (p.error != null) {
            if (err != null) {
                err.setText(p.error);
                err.setVisibility(TextView.VISIBLE);
            }
            return -1;
        }
        if (err != null) err.setVisibility(TextView.GONE);
        return p.value;
    }

    public static String money(double v) {
        return Text.ar(String.format(Locale.US, "%,.0f", v));
    }

    public static String money2(double v) {
        return Text.ar(String.format(Locale.US, "%,.2f", v));
    }

    public static String grams(double g) {
        String s = String.format(Locale.US, "%.2f", g);
        if (s.endsWith("00")) s = String.format(Locale.US, "%.0f", g);
        else if (s.endsWith("0")) s = String.format(Locale.US, "%.1f", g);
        return Text.ar(s);
    }

    /**
     * "٢٠ رجب ١٤٤٨" → {سنة، شهر، يوم} هجري، أو null لو الصيغة غلط.
     * بيتعامل مع أسماء الشهور اللي فيها مسافة (ربيع الأول، جمادى الآخرة، ذو القعدة…).
     */
    public static int[] parseHawl(String raw) {
        if (raw == null) return null;
        String s = raw.trim().replace('\u060C', ' ');
        if (s.isEmpty()) return null;
        int month = 0;
        String found = null;
        for (int i = 0; i < HijriDate.MONTHS.length; i++) {
            String name = HijriDate.MONTHS[i];
            if (name != null && s.contains(name) && (found == null || name.length() > found.length())) {
                found = name;
                month = i + 1;
            }
        }
        if (found == null) return null;
        int idx = s.indexOf(found);
        int day = (int) digits(firstToken(s.substring(0, idx)));
        int year = (int) digits(firstToken(s.substring(idx + found.length())));
        if (day < 1 || day > 30 || month < 1 || year < 1300 || year > 1600) return null;
        return new int[]{year, month, day};
    }

    private static String firstToken(String s) {
        String t = s == null ? "" : s.trim();
        if (t.isEmpty()) return "";
        String[] parts = t.split("\\s+");
        for (String p : parts) {
            if (!p.isEmpty()) return p;
        }
        return "";
    }

    /** تاريخ تمام الحول = نفس اليوم من السنة الهجرية اللي بعدها، ولو التاريخ غير موجود نرجع ٣٥٤ يومًا. */
    public static long hawlDue(int[] hijri) {
        long due = HijriDate.hijriToMillis(hijri[0] + 1, hijri[1], hijri[2]);
        if (due <= 0) {
            long start = HijriDate.hijriToMillis(hijri[0], hijri[1], hijri[2]);
            due = start + 354L * 86400000L;
        }
        return due;
    }

    private static double digits(String t) {
        Zakat.Parsed p = Zakat.parseAmount(t);
        return p.error == null ? p.value : -1;
    }

    public static int daysLeft(long dueMillis) {
        long now = System.currentTimeMillis();
        if (now >= dueMillis) return 0;
        return (int) ((dueMillis - now + 86399999L) / 86400000L);
    }

    /** بيبني كارت النتيجة كله من Zakat.Result — مفيش حساب هنا. */
    public static void render(Activity a, LinearLayout out, Zakat.Result r) {
        render(a, out, r, null);
    }

    /**
     * نفس الكارت، ومعاه اقتباس السعر اللي اتحسب عليه: مصدره (سوق/محفوظ/يدوي)
     * وتاريخ آخر تحديث، عشان النتيجة تبقى قابلة للمراجعة لوحدها (طلب المهندس).
     */
    public static void render(Activity a, LinearLayout out, Zakat.Result r, ZakatPrices.Quote q) {
        out.removeAllViews();
        out.addView(Ui.heading(a, "النتيجة"));

        if (r.problem != null) {
            out.addView(Ui.paragraph(a, r.problem));
            if (r.state == Zakat.State.NO_PRICE || r.state == Zakat.State.INVALID) {
                out.addView(Ui.note(a, "مفيش نتيجة محسوبة، ومفيش رقم تقديري. لازم البيانات تكتمل الأول."));
                return;
            }
        }

        if (r.state == Zakat.State.DUE) {
            out.addView(Ui.text(a, money(r.zakat) + " جنيه", 24f, Ui.PRIMARY, true));
            out.addView(Ui.note(a, "المبلغ الدقيق: " + money2(r.zakatExact) + " جنيه — والتقريب لفوق لأقرب جنيه."));
        } else if (r.state == Zakat.State.BELOW_NISAB) {
            out.addView(Ui.text(a, "لا تجب الزكاة", 22f, Ui.PRIMARY, true));
            out.addView(Ui.note(a, "المال لم يبلغ النصاب."));
        } else if (r.state == Zakat.State.NO_HAWL) {
            // الحول ماكملش: بنعرض المبلغ (الحاسبة لازم تورّي رقم) بس بسطر تحذير واضح إنه
            // لسه مش واجب — قرار ٢٩ ديسمبر. الرقم ده **للعرض بس**: `r.zakat` في المحرك
            // بيفضل ٠ لأنه معناه «الواجب»، ومش بنغيّر معنى الحقل.
            double ifHawlCompleted = r.net * Zakat.RATE;
            out.addView(Ui.text(a, money(Math.ceil(ifHawlCompleted)) + " جنيه", 24f, Ui.PRIMARY, true));
            out.addView(Ui.note(a, "المبلغ الدقيق: " + money2(ifHawlCompleted) + " جنيه — والتقريب لفوق لأقرب جنيه."));
            out.addView(Ui.note(a, "الحول لسه ماكملش — المبلغ ده لو الحول كمل، والزكاة لسه مش واجبة."));
        }

        // مصدر السعر وتاريخه والمنهج الشرعي — جوه بلوك النتيجة مش في الهيدر بس.
        if (q != null) {
            String src = q.manual ? "سعر يدوي" : (q.fromCache ? "آخر سعر محفوظ" : "سعر السوق");
            out.addView(Ui.valueRow(a, "مصدر السعر", src));
            if (q.at > 0) out.addView(Ui.valueRow(a, "آخر تحديث للسعر", Text.clock(q.at)));
            if (q.stale) out.addView(Ui.note(a, "السعر قديم — راجعه قبل ما تعتمد النتيجة."));
        } else {
            out.addView(Ui.valueRow(a, "مصدر السعر", "مش معروف"));
        }
        out.addView(Ui.note(a, "المنهج الشرعي: نصاب ٨٥ جم ذهب عيار ٢١ أو ٥٩٥ جم فضة · ربع العشر (٢٫٥٪) · خصم الديون الحالة — دار الإفتاء المصرية."));

        if (r.inCash > 0) out.addView(Ui.valueRow(a, "نقد وكاش", money(r.inCash) + " ج.م"));
        if (r.inBank > 0) out.addView(Ui.valueRow(a, "أرصدة بنكية", money(r.inBank) + " ج.م"));
        if (r.inWallets > 0) out.addView(Ui.valueRow(a, "محافظ إلكترونية", money(r.inWallets) + " ج.م"));
        if (r.inDeposits > 0) out.addView(Ui.valueRow(a, "ودائع وشهادات", money(r.inDeposits) + " ج.م"));
        if (r.inReceivables > 0) out.addView(Ui.valueRow(a, "فلوس ليك عند الناس", money(r.inReceivables) + " ج.م"));
        if (r.goldValue > 0) {
            out.addView(Ui.valueRow(a, "قيمة الذهب (" + grams(r.inGoldGrams) + " جم عيار " + Text.num(r.inKarat) + ")",
                    money(r.goldValue) + " ج.م"));
        }
        if (r.silverValue > 0) {
            out.addView(Ui.valueRow(a, "قيمة الفضة (" + grams(r.inSilverGrams) + " جم نقاء " + grams(r.inSilverPurity) + "٪)",
                    money(r.silverValue) + " ج.م"));
        }
        if (r.jewelryExcluded > 0) {
            out.addView(Ui.valueRow(a, "مستبعد: حُلي زينة (رأي الجمهور)", "− " + money(r.jewelryExcluded) + " ج.م"));
        }
        out.addView(Ui.valueRow(a, "إجمالي الأموال", money(r.gross) + " ج.م"));
        if (r.inDebts > 0) out.addView(Ui.valueRow(a, "ناقص ديون", "− " + money(r.inDebts) + " ج.م"));
        out.addView(Ui.valueRow(a, "صافي المال الزكوي", money(r.net) + " ج.م"));

        if (r.nisabKnown) {
            String basis = r.basis == Zakat.Basis.GOLD ? "نصاب الذهب (٨٥ جم × سعر عيار ٢١)"
                    : "نصاب الفضة (٥٩٥ جم × سعر الجرام)";
            out.addView(Ui.valueRow(a, basis, money(r.nisab) + " ج.م"));
            out.addView(Ui.valueRow(a, "نصاب الذهب", money(r.nisabGold) + " ج.م"));
            out.addView(Ui.valueRow(a, "نصاب الفضة", money(r.nisabSilver) + " ج.م"));
            out.addView(Ui.valueRow(a, "بلغ النصاب؟", r.reached ? "نعم" : "لا"));
        }
        if (r.reached) {
            String hawl = r.hawlPassed ? "كمل" : "لسه ماكملش";
            out.addView(Ui.valueRow(a, "الحول", hawl));
        }

        if (r.altKnown) {
            out.addView(Ui.divider(a));
            out.addView(Ui.note(a, "حُلي الزينة فيها رأيان — الرأي المختار لدار الإفتاء (الجمهور): لا زكاة في حُلي الاستعمال. والرأي الآخر (الحنفية): تجب."));
            out.addView(Ui.valueRow(a, "على رأي الجمهور", money(r.jewelryView == Zakat.JewelryView.JUMHUR ? r.zakat : r.altZakat) + " ج.م"));
            out.addView(Ui.valueRow(a, "على رأي الحنفية", money(r.jewelryView == Zakat.JewelryView.HANAFI ? r.zakat : r.altZakat) + " ج.م"));
        }

        out.addView(Ui.divider(a));
        out.addView(Ui.note(a, "المصادر: النصاب ٨٥ جم ذهب عيار ٢١ أو ٥٩٥ جم فضة (دار الإفتاء ١٦٨٢٧ و٢٢٤٨٤ · إسلام ويب ٢٠٥٥ · وزارة الأوقاف). النسبة ربع العشر (دار الإفتاء ١٦٨٢٧). خصم الديون: المختار لدار الإفتاء (١٥٩٢٨)."));
        out.addView(Ui.note(a, "الحاسبة أداة مساعدة للتقدير، ولا تُغني عن سؤال أهل العلم في الحالات المعقدة."));
    }

    /** سطر الأسعار تحت الحقل: السعر وتاريخه ومصدره. */
    public static String priceLine(ZakatPrices.Quote q) {
        if (!q.known) return "مفيش سعر متاح. اكتب سعر الجرام بنفسك عشان نحسب النصاب.";
        String src = q.manual ? "سعر يدوي" : (q.fromCache ? "آخر سعر محفوظ" : "سعر السوق");
        String s = "سعر جرام عيار ٢١: " + money(q.gold21) + " ج.م · جرام الفضة: " + money(q.silver)
                + " ج.م — " + src;
        if (q.at > 0) s = s + " بتاريخ " + Text.clock(q.at);
        s = s + ".";
        if (q.stale) s = s + " السعر قديم، راجعه قبل ما تعتمد النتيجة.";
        if (q.note != null && !q.note.isEmpty()) s = s + " " + q.note;
        return s;
    }

    /** اختيار أساس النصاب (فضة افتراضي). بيرجع الكارت، وبيستدعي onChange عند التغيير. */
    public static LinearLayout basisPicker(final Activity a, final Runnable onChange) {
        final Prefs prefs = new Prefs(a);
        LinearLayout card = Ui.card(a);
        card.addView(Ui.heading(a, "أساس النصاب"));
        card.addView(Ui.note(a, "الفضة افتراضيًا لأن نصابها أقل فهو الأحوط. النصابان ظاهران في النتيجة."));
        LinearLayout row = Ui.row(a);
        final TextView silver = Ui.text(a, "نصاب الفضة", 14f, Ui.PRIMARY, true);
        final TextView gold = Ui.text(a, "نصاب الذهب", 14f, Ui.MUTED, false);
        int p = Ui.dp(a, 12);
        silver.setPadding(p, p, p, p);
        gold.setPadding(p, p, p, p);
        row.addView(silver);
        row.addView(gold);
        card.addView(row);
        android.view.View.OnClickListener choose = new android.view.View.OnClickListener() {
            @Override
            public void onClick(android.view.View v) {
                boolean isSilver = v == silver;
                prefs.setZakatBasis(isSilver ? "silver" : "gold");
                paintBasis(prefs, silver, gold);
                if (onChange != null) onChange.run();
            }
        };
        silver.setOnClickListener(choose);
        gold.setOnClickListener(choose);
        paintBasis(prefs, silver, gold);
        return card;
    }

    private static void paintBasis(Prefs prefs, TextView silver, TextView gold) {
        boolean isSilver = !"gold".equals(prefs.getZakatBasis());
        silver.setTextColor(isSilver ? Ui.PRIMARY : Ui.MUTED);
        gold.setTextColor(isSilver ? Ui.MUTED : Ui.PRIMARY);
    }

    public static Zakat.Basis basis(Activity a) {
        return "gold".equals(new Prefs(a).getZakatBasis()) ? Zakat.Basis.GOLD : Zakat.Basis.SILVER;
    }
}
