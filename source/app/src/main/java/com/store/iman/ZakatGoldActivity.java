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
 * زكاة الذهب والفضة: الوزن والعيار والغرض والنقاء.
 * العيار بيتحوّل لمكافئ عيار ٢١ قبل المقارنة بالنصاب (نص ٢٢٤٨٤: «أو ما يساويه من العيارات الأخرى»).
 * حُلي الزينة بيظهر لها الرأيان، مفيش حكم قاطع. الحساب كله في ZakatEngine.
 */
public class ZakatGoldActivity extends BaseActivity {

    private EditText goldGrams, silverGrams, silverPurity, hawl, manualGold, manualSilver;
    private TextView goldErr, silverErr, purityErr, priceNote, hawlNote, manualErr, karatNote;
    private LinearLayout resultCard;
    private ZakatPrices.Quote quote;
    private int karat = Zakat.DEFAULT_KARAT;
    private Zakat.Purpose purpose = Zakat.Purpose.SAVINGS;

    /** اختيار المستخدم في حُلي الزينة: رأي الجمهور (لا زكاة) أو رأي الحنفية (تجب). */
    private Zakat.JewelryView jewelryView = Zakat.JewelryView.JUMHUR;
    private LinearLayout jewelryRow;
    private TextView[] jewelryViews;
    private static final String[] JEWELRY_LABELS = {
            "رأي الجمهور: لا زكاة في حُلي الزينة",
            "رأي الحنفية: تجب"};
    private static final Zakat.JewelryView[] JEWELRY_VIEWS = {
            Zakat.JewelryView.JUMHUR, Zakat.JewelryView.HANAFI};
    private TextView[] karatViews;
    private TextView[] purposeViews;

    private static final String[] PURPOSE_LABELS = {"ادخار", "زينة", "تجارة"};
    private static final Zakat.Purpose[] PURPOSES = {
            Zakat.Purpose.SAVINGS, Zakat.Purpose.ADORNMENT, Zakat.Purpose.TRADE};

    @Override
    protected String screenTitle() {
        return "الذهب والفضة";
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
                ZakatPrices.clearManual(ZakatGoldActivity.this);
                manualGold.setText("");
                manualSilver.setText("");
                ZakatPrices.refresh(ZakatGoldActivity.this, new ZakatPrices.Callback() {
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

        LinearLayout gold = Ui.card(this);
        gold.addView(Ui.heading(this, "الذهب"));
        goldGrams = ZakatUi.field(gold, "الوزن (جرام)", "0");
        goldErr = ZakatUi.errorLine(gold);
        gold.addView(Ui.note(this, "العيار"));
        LinearLayout karatRow = Ui.row(this);
        karatViews = new TextView[Zakat.KARATS.length];
        for (int i = 0; i < Zakat.KARATS.length; i++) {
            final int index = i;
            TextView t = Ui.text(this, Text.num(Zakat.KARATS[i]), 15f, Ui.MUTED, true);
            int p = dp(10);
            t.setPadding(p, p, p, p);
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    karat = Zakat.KARATS[index];
                    paintKarat();
                }
            });
            karatViews[i] = t;
            karatRow.addView(t);
        }
        gold.addView(karatRow);
        gold.addView(Ui.note(this, "الغرض من الذهب — الحُلي المستعملة للزينة ليها رأيان."));
        LinearLayout purposeRow = Ui.row(this);
        purposeViews = new TextView[PURPOSE_LABELS.length];
        for (int i = 0; i < PURPOSE_LABELS.length; i++) {
            final int index = i;
            TextView t = Ui.text(this, PURPOSE_LABELS[i], 14f, Ui.MUTED, true);
            int p = dp(10);
            t.setPadding(p, p, p, p);
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    purpose = PURPOSES[index];
                    paintPurpose();
                }
            });
            purposeViews[i] = t;
            purposeRow.addView(t);
        }
        gold.addView(purposeRow);

        // اختيار «زينة» بيعرض الرأيين ويخلي المستخدم يختار — والنتيجة بتتغيّر مع اختياره.
        jewelryRow = Ui.row(this);
        jewelryViews = new TextView[JEWELRY_LABELS.length];
        for (int i = 0; i < JEWELRY_LABELS.length; i++) {
            final int index = i;
            TextView t = Ui.text(this, JEWELRY_LABELS[i], 13f, Ui.MUTED, true);
            int p = dp(8);
            t.setPadding(p, p, p, p);
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    jewelryView = JEWELRY_VIEWS[index];
                    paintJewelry();
                    if (resultCard != null && resultCard.getChildCount() > 0) calculate();
                }
            });
            jewelryViews[i] = t;
            jewelryRow.addView(t);
        }
        gold.addView(jewelryRow);
        karatNote = Ui.note(this, "");
        gold.addView(karatNote);
        body.addView(gold);

        LinearLayout silver = Ui.card(this);
        silver.addView(Ui.heading(this, "الفضة"));
        silverGrams = ZakatUi.field(silver, "الوزن (جرام)", "0");
        silverErr = ZakatUi.errorLine(silver);
        silverPurity = ZakatUi.field(silver, "نسبة النقاء ٪", "١٠٠");
        silverPurity.setText("١٠٠");
        purityErr = ZakatUi.errorLine(silver);
        body.addView(silver);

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
        resultCard.addView(Ui.note(this, "اكتب الوزن واضغط «احسب الزكاة»."));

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
        paintKarat();
        paintPurpose();
        paintHawl();
    }

    private void paintKarat() {
        for (int i = 0; i < Zakat.KARATS.length; i++) {
            boolean on = Zakat.KARATS[i] == karat;
            karatViews[i].setTextColor(on ? Ui.PRIMARY : Ui.MUTED);
        }
        karatNote.setText("العيار المختار " + Text.num(karat)
                + ". الوزن بيتحوّل لمكافئ عيار ٢١ قبل المقارنة بنصاب ٨٥ جرامًا.");
    }

    private void paintPurpose() {
        for (int i = 0; i < PURPOSES.length; i++) {
            boolean on = PURPOSES[i] == purpose;
            purposeViews[i].setTextColor(on ? Ui.PRIMARY : Ui.MUTED);
        }
        paintJewelry();
    }

    /** صف الرأيين بيظهر في «زينة» بس، والاختيار الحالي بلون بارز. */
    private void paintJewelry() {
        if (jewelryRow == null) return;
        jewelryRow.setVisibility(purpose == Zakat.Purpose.ADORNMENT
                ? android.view.View.VISIBLE : android.view.View.GONE);
        for (int i = 0; i < JEWELRY_VIEWS.length; i++) {
            jewelryViews[i].setTextColor(JEWELRY_VIEWS[i] == jewelryView ? Ui.PRIMARY : Ui.MUTED);
        }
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
        double g = ZakatUi.read(goldGrams, goldErr);
        double s = ZakatUi.read(silverGrams, silverErr);
        double pur = ZakatUi.read(silverPurity, purityErr);
        if (silverPurity.getText().toString().trim().isEmpty()) pur = 100.0;
        if (g < 0 || s < 0 || pur < 0) return;
        if (pur > 100) {
            purityErr.setText("نسبة النقاء بين ٠ و١٠٠.");
            purityErr.setVisibility(TextView.VISIBLE);
            return;
        }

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
        in.goldGrams = Math.max(0, g);
        in.karat = karat;
        in.purpose = purpose;
        in.jewelryView = jewelryView;
        in.silverGrams = Math.max(0, s);
        in.silverPurity = pur;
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
