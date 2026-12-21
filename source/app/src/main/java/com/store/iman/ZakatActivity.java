package com.store.iman;

import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/**
 * حاسبة الزكاة: النصاب بيتحسب تلقائي من سعر جرام الذهب أو الفضة اللي المستخدم بيدخله،
 * والنتيجة بتتعرض مفصّلة (إجمالي → ديون → صافي → نصاب → مستحق). الأرقام كلها في ZakatCalc.
 */
public class ZakatActivity extends BaseActivity {

    private EditText cash, receivables, debts, goldGrams, goldPrice, silverGrams, silverPrice, hawl;
    private TextView basisGold, basisSilver, result, detail;

    @Override
    protected String screenTitle() {
        return "حاسبة الزكاة";
    }

    @Override
    protected void build(LinearLayout body) {
        LinearLayout money = Ui.card(this);
        money.addView(Ui.heading(this, "الأموال"));
        cash = field(money, "النقد والحسابات البنكية (جنيه)");
        receivables = field(money, "فلوس ليك عند الناس (جنيه)");
        debts = field(money, "ديون عليك حلّ أجلها (جنيه)");
        body.addView(money);

        LinearLayout gold = Ui.card(this);
        gold.addView(Ui.heading(this, "الذهب"));
        goldGrams = field(gold, "الوزن (جرام)");
        goldPrice = field(gold, "سعر جرام الذهب (جنيه)");
        body.addView(gold);

        LinearLayout silver = Ui.card(this);
        silver.addView(Ui.heading(this, "الفضة"));
        silverGrams = field(silver, "الوزن (جرام)");
        silverPrice = field(silver, "سعر جرام الفضة (جنيه)");
        body.addView(silver);

        LinearLayout basis = Ui.card(this);
        basis.addView(Ui.heading(this, "نصاب الزكاة"));
        basis.addView(Ui.note(this, "النصاب ٨٥ جرام ذهب أو ٥٩٥ جرام فضة. نصاب الفضة أقل، فهو الأحوط والأرحم للفقراء."));
        LinearLayout pick = Ui.row(this);
        basisSilver = Ui.text(this, "نصاب الفضة", 14f, Ui.PRIMARY, true);
        basisGold = Ui.text(this, "نصاب الذهب", 14f, Ui.MUTED, false);
        int p = dp(12);
        basisSilver.setPadding(p, p, p, p);
        basisGold.setPadding(p, p, p, p);
        pick.addView(basisSilver);
        pick.addView(basisGold);
        basis.addView(pick);
        View.OnClickListener choose = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean silver = v == basisSilver;
                prefs.setZakatBasis(silver ? "silver" : "gold");
                paintBasis();
            }
        };
        basisSilver.setOnClickListener(choose);
        basisGold.setOnClickListener(choose);
        hawl = field(basis, "تاريخ بداية الحول (يوم/شهر/سنة)");
        hawl.setInputType(InputType.TYPE_CLASS_TEXT);
        hawl.setHint("مثال: ٢٠ رجب ١٤٤٨");
        hawl.setText(prefs.getZakatHawl());
        hawl.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                prefs.setZakatHawl(s == null ? "" : s.toString());
            }
        });
        body.addView(basis);

        Button calc = Ui.button(this, "احسب الزكاة");
        calc.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                calculate();
            }
        });
        body.addView(calc);

        LinearLayout out = Ui.card(this);
        out.addView(Ui.heading(this, "النتيجة"));
        result = Ui.text(this, "—", 24f, Ui.PRIMARY, true);
        detail = Ui.paragraph(this, "");
        out.addView(result);
        out.addView(detail);
        body.addView(out);

        paintBasis();
    }

    private void paintBasis() {
        boolean silver = "silver".equals(prefs.getZakatBasis());
        basisSilver.setTextColor(silver ? Ui.PRIMARY : Ui.MUTED);
        basisSilver.setContentDescription(silver ? "نصاب الفضة مختار" : "اختر نصاب الفضة");
        basisGold.setTextColor(silver ? Ui.MUTED : Ui.PRIMARY);
        basisGold.setContentDescription(silver ? "اختر نصاب الذهب" : "نصاب الذهب مختار");
    }

    private EditText field(LinearLayout parent, String label) {
        parent.addView(Ui.note(this, label));
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setTextSize(16f);
        e.setHint("0");
        e.setContentDescription(label);
        e.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        parent.addView(e);
        return e;
    }

    private double value(EditText e) {
        try {
            String s = e.getText().toString().trim();
            if (s.isEmpty()) return 0;
            return Double.parseDouble(Text.plain(s));
        } catch (Exception ex) {
            return 0;
        }
    }

    private void calculate() {
        ZakatCalc.Basis basis = "gold".equals(prefs.getZakatBasis())
                ? ZakatCalc.Basis.GOLD : ZakatCalc.Basis.SILVER;
        ZakatCalc.Result r = ZakatCalc.compute(value(cash), value(receivables),
                value(goldGrams), value(goldPrice),
                value(silverGrams), value(silverPrice),
                value(debts), basis);

        if (r.problem != null) {
            result.setText("—");
            detail.setText(r.problem);
            return;
        }

        StringBuilder sb = new StringBuilder();
        sb.append(line("النقد والحسابات", r.cash));
        if (r.receivables > 0) sb.append(line("فلوس ليك عند الناس", r.receivables));
        if (r.goldValue > 0) sb.append(line("قيمة الذهب (" + grams(r.goldGrams) + " جم)", r.goldValue));
        if (r.silverValue > 0) sb.append(line("قيمة الفضة (" + grams(r.silverGrams) + " جم)", r.silverValue));
        if (r.debtsDue > 0) sb.append(line("ناقص ديون حلّ أجلها", -r.debtsDue));
        sb.append(line("صافي المال", r.total));
        sb.append(line(r.basis == ZakatCalc.Basis.GOLD
                ? "النصاب (٨٥ جم ذهب)" : "النصاب (٥٩٥ جم فضة)", r.nisab));

        detail.setText(sb.toString().trim());
        if (r.due) {
            result.setText(money(r.zakat) + " جنيه");
        } else {
            result.setText("لا تجب الزكاة");
        }
    }

    private String line(String label, double amount) {
        String sign = amount < 0 ? "− " : "";
        return label + ": " + sign + money(Math.abs(amount)) + " جنيه\n";
    }

    private String grams(double g) {
        return Text.ar(String.format(Locale.US, "%,.0f", g));
    }

    private String money(double v) {
        return Text.ar(String.format(Locale.US, "%,.0f", v));
    }
}
