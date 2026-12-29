package com.store.iman;

import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * زكاة المال: النقد والأرصدة والمحافظ والودائع، والفلوس اللي ليك عند الناس، والديون.
 * كل الحساب في ZakatEngine — الشاشة بتقرأ المدخلات وتعرض النتيجة بس.
 */
public class ZakatMoneyActivity extends BaseActivity {

    private EditText cash, bank, wallets, deposits, receivables, debts, hawl, manualGold, manualSilver;
    private TextView cashErr, bankErr, walletsErr, depositsErr, receivablesErr, debtsErr;
    private TextView priceNote, hawlNote, manualErr;
    private LinearLayout resultCard;
    private ZakatPrices.Quote quote;

    @Override
    protected String screenTitle() {
        return "زكاة المال";
    }

    @Override
    protected void build(LinearLayout body) {
        LinearLayout prices = Ui.card(this);
        prices.addView(Ui.heading(this, "أسعار الذهب والفضة"));
        priceNote = Ui.paragraph(this, "");
        prices.addView(priceNote);
        Button refresh = Ui.button(this, "تحديث الأسعار");
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ZakatPrices.clearManual(ZakatMoneyActivity.this);
                manualGold.setText("");
                manualSilver.setText("");
                ZakatPrices.refresh(ZakatMoneyActivity.this, new ZakatPrices.Callback() {
                    @Override
                    public void onQuote(ZakatPrices.Quote q) {
                        quote = q;
                        paintPrices();
                    }
                });
            }
        });
        prices.addView(refresh);
        prices.addView(Ui.note(this, "أو اكتب السعر بنفسك (جنيه للجرام) — لو كتبت الاتنين بنستخدمهم بدل سعر السوق."));
        manualGold = ZakatUi.field(prices, "سعر جرام الذهب عيار ٢١", "اختياري");
        manualSilver = ZakatUi.field(prices, "سعر جرام الفضة", "اختياري");
        manualErr = ZakatUi.errorLine(prices);
        body.addView(prices);

        LinearLayout money = Ui.card(this);
        money.addView(Ui.heading(this, "الأموال"));
        cash = ZakatUi.field(money, "النقد والكاش (جنيه)", "0");
        cashErr = ZakatUi.errorLine(money);
        bank = ZakatUi.field(money, "أرصدة الحسابات البنكية (جنيه)", "0");
        bankErr = ZakatUi.errorLine(money);
        wallets = ZakatUi.field(money, "المحافظ الإلكترونية (جنيه)", "0");
        walletsErr = ZakatUi.errorLine(money);
        deposits = ZakatUi.field(money, "الودائع والشهادات (جنيه)", "0");
        depositsErr = ZakatUi.errorLine(money);
        receivables = ZakatUi.field(money, "فلوس ليك عند الناس (جنيه)", "0");
        receivablesErr = ZakatUi.errorLine(money);
        debts = ZakatUi.field(money, "ديون عليك حالة (جنيه)", "0");
        debtsErr = ZakatUi.errorLine(money);
        body.addView(money);

        body.addView(ZakatUi.basisPicker(this, null));

        LinearLayout hawlCard = Ui.card(this);
        hawlCard.addView(Ui.heading(this, "الحول"));
        hawlCard.addView(Ui.note(this, "اكتب اليوم اللي ملكت فيه النصاب بصيغة: يوم شهر سنة هجرية — مثال: ٢٠ رجب ١٤٤٧."));
        hawl = ZakatUi.field(hawlCard, "بداية الحول (هجري)", "يوم شهر سنة هجرية");
        hawl.setInputType(InputType.TYPE_CLASS_TEXT);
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
                paintHawl();
            }
        });
        hawlNote = Ui.note(this, "");
        hawlCard.addView(hawlNote);
        body.addView(hawlCard);

        Button calc = Ui.button(this, "احسب الزكاة");
        calc.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                calculate();
            }
        });
        body.addView(calc);

        resultCard = Ui.card(this);
        body.addView(resultCard);
        resultCard.addView(Ui.heading(this, "النتيجة"));
        resultCard.addView(Ui.note(this, "اكتب أموالك واضغط «احسب الزكاة»."));

        quote = ZakatPrices.cached(this);
        paintPrices();
        if (!quote.known || quote.stale) {
            ZakatPrices.refreshIfStale(this, new ZakatPrices.Callback() {
                @Override
                public void onQuote(ZakatPrices.Quote q) {
                    quote = q;
                    paintPrices();
                }
            });
        }
        paintHawl();
    }

    private void paintPrices() {
        if (quote == null) quote = ZakatPrices.cached(this);
        priceNote.setText(ZakatUi.priceLine(quote));
    }

    private void paintHawl() {
        int[] h = ZakatUi.parseHawl(hawl.getText().toString());
        if (h == null) {
            hawlNote.setText("لسه ماكتبتش بداية الحول — اكتب تاريخ ملك النصاب عشان نحكم إن الحول كمل.");
            return;
        }
        long due = ZakatUi.hawlDue(h);
        int left = ZakatUi.daysLeft(due);
        if (left <= 0) {
            hawlNote.setText("الحول كمل يوم " + HijriDate.format(due) + ".");
        } else {
            hawlNote.setText("الحول يكمل يوم " + HijriDate.format(due) + " — باقي " + Text.num(left) + " يوم.");
        }
    }

    private void calculate() {
        double c = ZakatUi.read(cash, cashErr);
        double b = ZakatUi.read(bank, bankErr);
        double w = ZakatUi.read(wallets, walletsErr);
        double d = ZakatUi.read(deposits, depositsErr);
        double rec = ZakatUi.read(receivables, receivablesErr);
        double deb = ZakatUi.read(debts, debtsErr);
        if (c < 0 || b < 0 || w < 0 || d < 0 || rec < 0 || deb < 0) return;

        String mgText = manualGold.getText().toString().trim();
        String msText = manualSilver.getText().toString().trim();
        boolean anyManual = !mgText.isEmpty() || !msText.isEmpty();
        double mg = 0, ms = 0;
        if (anyManual) {
            Zakat.Parsed pg = Zakat.parseAmount(mgText);
            Zakat.Parsed ps = Zakat.parseAmount(msText);
            if (pg.error != null || ps.error != null || pg.value <= 0 || ps.value <= 0) {
                manualErr.setText("لو هتكتب السعر بنفسك، اكتب سعر الذهب والفضة الاتنين.");
                manualErr.setVisibility(TextView.VISIBLE);
                return;
            }
            manualErr.setVisibility(TextView.GONE);
            mg = pg.value;
            ms = ps.value;
            ZakatPrices.setManual(this, mg, ms);
            // السطر لازم يعكس السعر اليدوي فورًا — كان بيفضل على سعر السوق/الكاش.
            quote = ZakatPrices.cached(this);
            paintPrices();
        }

        Zakat.Input in = new Zakat.Input();
        in.cash = Math.max(0, c);
        in.bank = Math.max(0, b);
        in.wallets = Math.max(0, w);
        in.deposits = Math.max(0, d);
        in.receivables = Math.max(0, rec);
        in.debts = Math.max(0, deb);
        in.basis = ZakatUi.basis(this);

        if (anyManual) {
            in.goldPrice21 = mg;
            in.silverPrice = ms;
        } else if (quote != null) {
            in.goldPrice21 = quote.gold21;
            in.silverPrice = quote.silver;
        }

        int[] h = ZakatUi.parseHawl(hawl.getText().toString());
        in.hawlKnown = h != null;
        if (h != null) {
            long due = ZakatUi.hawlDue(h);
            in.hawlPassed = System.currentTimeMillis() >= due;
            in.hawlRemainingDays = ZakatUi.daysLeft(due);
        }

        Zakat.Result r = ZakatEngine.compute(in);
        ZakatUi.render(this, resultCard, r, quote);
        scroll.post(new Runnable() {
            @Override
            public void run() {
                scroll.smoothScrollTo(0, resultCard.getTop());
            }
        });
    }
}
