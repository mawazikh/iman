package com.store.iman;

import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/** شاشة القبلة: بوصلة بالحساسات + الزاوية + المسافة للكعبة. */
public class QiblaActivity extends BaseActivity {

    /** للاختبارات واللقطات: البوصلة نفسها. */
    QiblaCompassView compassForTest() {
        return compass;
    }

    private QiblaCompassView compass;

    @Override
    protected String screenTitle() {
        return "اتجاه القبلة";
    }

    @Override
    protected void build(LinearLayout body) {
        double lat = prefs.getLat();
        double lon = prefs.getLon();
        double bearing = Qibla.bearing(lat, lon);
        double km = Qibla.distanceKm(lat, lon);

        LinearLayout card = Ui.card(this);
        compass = new QiblaCompassView(this);
        compass.setLocation(lat, lon);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(260));
        compass.setLayoutParams(cp);
        card.addView(compass);
        body.addView(card);

        // سطر الحالة: بيقول للمستخدم لفّة فين، وبيبقى أخضر لما يبقى مضبوط.
        final TextView status = Ui.text(this, "", 14.5f, Ui.MUTED, true);
        status.setGravity(android.view.Gravity.CENTER);
        status.setPadding(0, dp(8), 0, dp(8));
        final Runnable paintStatus = new Runnable() {
            @Override
            public void run() {
                boolean on = compass.isAligned();
                status.setText(on ? "\u0623\u0646\u062a \u0641\u064a \u0627\u062a\u062c\u0627\u0647 \u0627\u0644\u0642\u0628\u0644\u0629"
                        : "\u0644\u0641\u0651 \u0627\u0644\u062c\u0647\u0627\u0632 \u0644\u062d\u062f \u0645\u0627 \u0627\u0644\u0628\u0648\u0635\u0644\u0629 \u062a\u0646\u0648\u0651\u0631");
                status.setTextColor(on ? Ui.PRIMARY : Ui.MUTED);
            }
        };
        compass.setOnAlignedChange(paintStatus);
        paintStatus.run();
        body.addView(status);

        LinearLayout info = Ui.card(this);
        info.addView(Ui.valueRow(this, "اتجاه القبلة", Text.num((int) Math.round(bearing)) + " درجة من الشمال"));
        info.addView(Ui.divider(this));
        info.addView(Ui.valueRow(this, "المسافة إلى الكعبة", Text.ar(String.format(Locale.US, "%.0f", km)) + " كم"));
        info.addView(Ui.divider(this));
        info.addView(Ui.valueRow(this, "الموقع", prefs.getLocationLabel()));
        body.addView(info);

        LinearLayout note = Ui.card(this);
        note.addView(Ui.paragraph(this,
                "وجّه أعلى الجهاز ناحية الشمال، والسهم بيشاور على الكعبة. "
                + "لو الجهاز مفيهوش حساس بوصلة، الرقم فوق هو الزاوية من الشمال الحقيقي."));
        body.addView(note);
    }
}
