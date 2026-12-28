package com.store.iman;

import android.app.AlertDialog;
import java.util.ArrayList;
import java.util.List;
import android.content.DialogInterface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** الأذان: الصوت، تنبيه الشروق، وإشعار الإقامة لكل صلاة. */
public class AdhanActivity extends BaseActivity {

    android.media.MediaPlayer preview;
    private android.media.Ringtone previewRingtone;
    String previewId;
    private final List<TextView> previewButtons = new ArrayList<TextView>();
    /** ليستة المؤذنين لما تبقى مفتوحة: بنناديها عشان تعيد رسم صفوفها. */
    Runnable previewRefresh;

    @Override
    protected String screenTitle() {
        return "الأذان";
    }

    private static final int GOLD = 0xFFD9BA74;
    private static final int SOFT = 0xFFE5DFB6;
    private static final int MUTED_TXT = 0x99E5DFB6;
    private static final int BORDER = 0x40D9BA74;
    private static final int CARD_BG = 0xFF12352E;

    @Override
    protected void build(LinearLayout body) {
        // نفس هوية شاشة الصلاة المعتمدة: خلفية غامقة بالقيم المعتمدة، والعنوان في الوسط
        // من غير شريط أدوات ولا سهم رجوع.
        View content = findViewById(android.R.id.content);
        if (content instanceof ViewGroup && ((ViewGroup) content).getChildCount() > 0) {
            View rootView = ((ViewGroup) content).getChildAt(0);
            rootView.setBackgroundColor(0xFF0E2B26);
            if (rootView instanceof LinearLayout && ((LinearLayout) rootView).getChildCount() > 0) {
                LinearLayout rootBox = (LinearLayout) rootView;
                View bar = rootBox.getChildAt(0);
                bar.setVisibility(View.GONE);
                bar.setLayoutParams(new LinearLayout.LayoutParams(0, 0));
            }
        }
        if (scroll != null) scroll.setBackgroundColor(0xFF0E2B26);
        body.setBackgroundColor(0xFF0E2B26);
        body.setPadding(dp(18), dp(22), dp(18), dp(22));

        TextView title = Ui.text(this, "الأذان", 27f, GOLD, true);
        title.setGravity(android.view.Gravity.CENTER);
        body.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // نفس مسافات التصميم المعتمد: أول كارت ملزوق في العنوان، والباقي ١٢dp بينهم.
        body.addView(sharedCard());
        body.addView(prayersCard(), spaced(12));
        body.addView(sunriseCard(), spaced(12));
        body.addView(suhoorCard(), spaced(12));
    }

    /** هامش علوي ثابت لكارت في الشاشة. */
    private LinearLayout.LayoutParams spaced(int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(topDp);
        return lp;
    }

    /** كارت بالقيم المعتمدة (مش ألوان الثيم). */
    private LinearLayout darkCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        card.setBackground(Ui.bgStroke(CARD_BG, BORDER, 18f, this));
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        return card;
    }

    private TextView darkHeading(String text) {
        TextView t = Ui.text(this, text, 18f, GOLD, true);
        t.setGravity(android.view.Gravity.CENTER_VERTICAL | android.view.Gravity.RIGHT);
        return t;
    }

    private CheckBox darkCheck(String label, boolean on) {
        CheckBox c = new CheckBox(this);
        c.setText(label);
        c.setTextSize(13f);
        c.setTextColor(SOFT);
        c.setChecked(on);
        c.setButtonTintList(android.content.res.ColorStateList.valueOf(GOLD));
        c.setPadding(0, 0, dp(4), 0);
        return c;
    }

    /** صف قيمة: تسمية صغيرة + القيمة + سهم (أو ▶). */
    private LinearLayout darkValueRow(String label, TextView value, boolean preview) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(9), dp(12), dp(9));
        row.setBackground(Ui.bgStroke(0x14D9BA74, BORDER, 12f, this));

        TextView l = Ui.text(this, label, 12f, MUTED_TXT, false);
        row.addView(l, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        value.setTextSize(14f);
        value.setTextColor(0xFFE5DFB6);
        value.setTypeface(value.getTypeface(), android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        vlp.rightMargin = dp(10);
        row.addView(value, vlp);
        return row;
    }

    /** نص زرار السماع في ليستة المؤذنين حسب اللي شغّال دلوقتي. */
    static String previewLabel(String playingId, String rowId) {
        return playingId != null && playingId.equals(rowId) ? "■ إيقاف" : "اسمع";
    }

    /** علامة ▶/■ جنب المؤذن المختار. */
    static String markLabel(String playingId, String rowId) {
        boolean playing = playingId != null && rowId != null && playingId.equals(rowId);
        return playing ? "إيقاف" : "استمع";
    }

    /** المعاينة خلصت أو حصل فيها خطأ: نرجّع الحالة ونعيد رسم الليستة المفتوحة. */
    void onPreviewFinished() {
        previewId = null;
        stopPreview();
        refreshPreviewButtons();
        notifyPreviewRefresh();
    }

    /** بيخلّي الليستة المفتوحة (لو فيه) تعيد رسم صفوفها بالحالة الجديدة. */
    private void notifyPreviewRefresh() {
        Runnable r = previewRefresh;
        if (r != null) r.run();
    }

    /** بيحدّث علامة ▶/■ جنب المؤذن المختار في كل صلاة. */
    private void refreshPreviewButtons() {
        for (int i = 0; i < previewButtons.size(); i++) {
            TextView b = previewButtons.get(i);
            Object tag = b.getTag();
            int prayer = tag instanceof Integer ? ((Integer) tag).intValue() : -1;
            String id = prayer >= 0 ? prefs.getAdhanId(prayer) : null;
            b.setText(markLabel(previewId, id));
        }
    }

    /** يسمّع الأذان قبل الاختيار: من الملف على الجهاز لو موجود، وإلا من النت مباشرة. */
    void togglePreview(AdhanCatalog.Adhan a) {
        if (a == null) return;
        if (previewId != null && previewId.equals(a.id)) {
            onPreviewFinished();
            return;
        }
        stopPreview();
        previewId = a.id;
        previewT0 = android.os.SystemClock.elapsedRealtime();
        try {
            // نفس ترتيب التشغيل الحقيقي: مضمّن ← منزّل على الجهاز ← بث.
            AdhanCatalog.Source src = AdhanCatalog.sourceFor(this, a.id, PrayerTimes.DHUHR);
            final android.media.MediaPlayer mp;
            if (src.isBundled()) {
                mp = android.media.MediaPlayer.create(this, src.rawId);
                if (mp == null) throw new IllegalStateException("no raw");
            } else if (src.isLocal()) {
                mp = new android.media.MediaPlayer();
                mp.setAudioAttributes(mediaAttributes());
                mp.setDataSource(src.path);
            } else if (src.isStream()) {
                mp = new android.media.MediaPlayer();
                mp.setAudioAttributes(mediaAttributes());
                mp.setDataSource(src.url);
            } else {
                throw new IllegalStateException("no source");
            }
            preview = mp;

            // المستمعين قبل التحضير، عشان أي فشل في التحضير يترد عليه وما يعدّيش.
            preview.setOnCompletionListener(new android.media.MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(android.media.MediaPlayer p) {
                    onPreviewFinished();
                }
            });
            preview.setOnErrorListener(new android.media.MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(android.media.MediaPlayer p, int what, int extra) {
                    onPreviewFinished();
                    android.widget.Toast.makeText(AdhanActivity.this, "الصوت ده مش بيتشغّل",
                            android.widget.Toast.LENGTH_SHORT).show();
                    return true;
                }
            });

            if (src.isBundled()) {
                // MediaPlayer.create بيجهّز بس مبيبدأش، ومن غير start() الصوت مابيتسمعش والزرار يفضل معلّق.
                preview.start();
                markPreviewSound("مضمّن");
            } else {
                preview.setOnPreparedListener(startWhenReady());
                if (src.isStream()) {
                    android.widget.Toast.makeText(this, "بجهّز الصوت…", android.widget.Toast.LENGTH_SHORT).show();
                }
                preview.prepareAsync();
            }
        } catch (Throwable t) {
            previewId = null;
            stopPreview();
            android.widget.Toast.makeText(this, "مش قادر أشغّل الصوت ده", android.widget.Toast.LENGTH_SHORT).show();
        }
        refreshPreviewButtons();
        notifyPreviewRefresh();
    }

    /** خصائص الصوت للمعاينة: صوت الوسائط العادي، مش صوت المنبه. */
    private android.media.AudioAttributes mediaAttributes() {
        return new android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                .build();
    }

    /** طابع الوقت لمعاينة «اسمع»: من الدوسة لحد أول صوت. قياس بس. */
    private long previewT0 = 0;

    private void markPreviewSound(String how) {
        if (previewT0 == 0) return;
        AlarmLog.note(this, "المعاينة (" + how + "): أول صوت بعد "
                + (android.os.SystemClock.elapsedRealtime() - previewT0) + "ms");
        previewT0 = 0;
    }

    private android.media.MediaPlayer.OnPreparedListener startWhenReady() {
        return new android.media.MediaPlayer.OnPreparedListener() {
            @Override
            public void onPrepared(android.media.MediaPlayer p) {
                p.start();
                markPreviewSound("من الشبكة أو الملف");
            }
        };
    }

    private void stopPreview() {
        if (previewRingtone != null) {
            try { previewRingtone.stop(); } catch (Throwable ignored) { }
            previewRingtone = null;
        }
        if (preview != null) {
            try { preview.stop(); } catch (Throwable ignored) { }
            try { preview.release(); } catch (Throwable ignored) { }
            preview = null;
        }
    }

    private static final int[] PRAYERS = {PrayerTimes.FAJR, PrayerTimes.DHUHR, PrayerTimes.ASR,
            PrayerTimes.MAGHRIB, PrayerTimes.ISHA};

    /** كارت الصلوات: صف لكل صلاة، اسم + مربع أذان + مربع إقامة، وبس. */
    private View prayersCard() {
        ensureAdhanDefaults();
        LinearLayout card = darkCard();
        card.setPadding(dp(14), dp(10), dp(14), dp(10));
        for (int k = 0; k < PRAYERS.length; k++) {
            // ارتفاع ثابت ١٧٤px للصف = نفس صف التصميم المعتمد (٥ صفوف + الفواصل = ٩٤٠px)
            card.addView(prayerToggleRow(PRAYERS[k]), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(58)));
            if (k < PRAYERS.length - 1) card.addView(darkDivider());
        }
        return card;
    }

    private View darkDivider() {
        View div = new View(this);
        div.setBackgroundColor(0x1FD9BA74);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(0.6f)));
        div.setLayoutParams(lp);
        return div;
    }

    private View prayerToggleRow(final int prayer) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(dp(4), dp(4), dp(4), dp(4));   // ارتفاع الصف = ١٨٨px زي التصميم المعتمد

        TextView name = Ui.text(this, PrayerTimes.NAMES[prayer], 18f, GOLD, true);
        row.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final CheckBox adhanOn = darkCheck("أذان", prefs.isAdhanEnabled(prayer));
        adhanOn.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                prefs.setAdhanEnabled(prayer, checked);
                PrayerScheduler.rescheduleAll(AdhanActivity.this);
            }
        });
        row.addView(adhanOn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final CheckBox iqamaOn = darkCheck("إقامة", prefs.isIqamaEnabled(prayer));
        iqamaOn.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                prefs.setIqamaEnabled(prayer, checked);
                PrayerScheduler.rescheduleAll(AdhanActivity.this);
            }
        });
        row.addView(iqamaOn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    /** الكارت العلوي: إعدادات مشتركة لكل الصلوات — المؤذن، دقايق الإقامة، صوت الإقامة. */
    private View sharedCard() {
        ensureAdhanDefaults();
        LinearLayout card = darkCard();

        final TextView muezzinValue = Ui.text(this, muezzinLabel(prefs.getAdhanIdShared()), 14f, 0xFFE5DFB6, true);
        LinearLayout muezzinRow = darkValueRow("المؤذن", muezzinValue, true);

        // ▶ معاينة سريعة للمؤذن المختار من غير فتح الليستة.
        final TextView previewBtn = Ui.text(this, "▶", 14f, GOLD, true);
        previewBtn.setGravity(android.view.Gravity.CENTER);
        previewBtn.setPadding(dp(8), dp(2), dp(8), dp(2));
        previewButtons.add(previewBtn);
        previewBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AdhanCatalog.Adhan cur = AdhanCatalog.find(AdhanActivity.this, prefs.getAdhanIdShared());
                if (cur == null) {
                    android.widget.Toast.makeText(AdhanActivity.this, "اختار مؤذن الأول",
                            android.widget.Toast.LENGTH_SHORT).show();
                    return;
                }
                togglePreview(cur);
                refreshPreviewButtons();
            }
        });
        muezzinRow.addView(previewBtn);
        muezzinRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickMuezzin(muezzinValue);
            }
        });
        card.addView(muezzinRow, spaced(4));

        final TextView minutesValue = Ui.text(this,
                "بعد الأذان بـ " + durationLabel(prefs.getIqamaMinutesShared()), 14f, 0xFFE5DFB6, true);
        LinearLayout minutesRow = darkValueRow("الإقامة", minutesValue, false);
        TextView arrow2 = Ui.text(this, "▾", 13f, GOLD, false);
        arrow2.setPadding(dp(6), 0, dp(6), 0);
        minutesRow.addView(arrow2);
        minutesRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickIqamaMinutes(minutesValue);
            }
        });
        card.addView(minutesRow, spaced(4));

        final TextView soundValue = Ui.text(this, IqamaCatalog.label(this, prefs.getIqamaSoundId()), 14f, 0xFFE5DFB6, true);
        LinearLayout soundRow = darkValueRow("صوت الإقامة", soundValue, false);
        TextView arrow3 = Ui.text(this, "▾", 13f, GOLD, false);
        arrow3.setPadding(dp(6), 0, dp(6), 0);
        soundRow.addView(arrow3);
        soundRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickIqamaSound(soundValue);
            }
        });
        card.addView(soundRow, spaced(4));
        return card;
    }

    /** كل صلاة بتبدأ بمؤذن محدد من الأصوات المدمجة، مش فاضية. */
    private void ensureAdhanDefaults() {
        List<AdhanCatalog.Adhan> all = AdhanCatalog.all(this);
        List<AdhanCatalog.Adhan> bundled = new ArrayList<AdhanCatalog.Adhan>();
        for (AdhanCatalog.Adhan a : all) {
            if (!AdhanCatalog.DEFAULT_ID.equals(a.id) && AdhanCatalog.stateOf(this, a) == 0) bundled.add(a);
        }
        if (bundled.isEmpty()) return;
        String def = bundled.get(0).id;
        String cur = prefs.getAdhanIdShared();
        // الافتراضي بقى أذان مكي مضمّن، فمفيش سبب نغيّر اختيار المالك لو هو عليه.
        if (cur == null || cur.isEmpty()) {
            prefs.setAdhanIdShared(def);
        }
    }

    /** ليستة أصوات الإقامة: اختيار + ▶ معاينة لكل واحد. */
    private void pickIqamaSound(final TextView value) {
        final List<IqamaCatalog.Sound> list = IqamaCatalog.all(this);
        final LinearLayout box = Ui.column(this);
        box.setPadding(dp(6), dp(6), dp(6), dp(6));
        final AlertDialog[] holder = new AlertDialog[1];

        final Runnable[] fill = new Runnable[1];
        fill[0] = new Runnable() {
            @Override
            public void run() {
                box.removeAllViews();
                for (final IqamaCatalog.Sound snd : list) {
                    String key = iqamaKey(snd.id);
                    boolean selected = snd.id.equals(prefs.getIqamaSoundId());

                    LinearLayout row = Ui.row(AdhanActivity.this);
                    row.setPadding(0, dp(9), 0, dp(9));

                    TextView name = Ui.text(AdhanActivity.this, snd.label, 14f,
                            selected ? Ui.PRIMARY : Ui.TEXT, selected);
                    name.setLayoutParams(new LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    row.addView(name);

                    TextView play = Ui.text(AdhanActivity.this, previewLabel(previewId, key),
                            12.5f, Ui.PRIMARY, true);
                    play.setPadding(dp(8), dp(4), dp(8), dp(4));
                    play.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            toggleIqamaPreview(snd);
                        }
                    });
                    row.addView(play);

                    row.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            prefs.setIqamaSoundId(snd.id);
                            value.setText(snd.label);
                            Notifications.ensureChannels(AdhanActivity.this, AdhanCatalog.DEFAULT_ID);
                            PrayerScheduler.rescheduleAll(AdhanActivity.this);
                            refreshPreviewButtons();
                            if (holder[0] != null) holder[0].dismiss();
                        }
                    });
                    box.addView(row);
                    box.addView(Ui.divider(AdhanActivity.this));
                }
                if (list.isEmpty()) {
                    box.addView(Ui.note(AdhanActivity.this, "مفيش أصوات إقامة محمّلة."));
                }
            }
        };
        fill[0].run();
        previewRefresh = fill[0];

        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(box);
        holder[0] = new AlertDialog.Builder(this)
                .setTitle("صوت الإقامة")
                .setView(sv)
                .setNegativeButton("إغلاق", null)
                .create();
        holder[0].setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                stopPreview();
                previewId = null;
                previewRefresh = null;
                refreshPreviewButtons();
            }
        });
        holder[0].show();
    }

    /** مفتاح المعاينة لصوت إقامة، مفصول عن مفاتيح المؤذنين. */
    static String iqamaKey(String id) {
        return "iqama:" + id;
    }

    /** يسمّع صوت الإقامة قبل الاختيار. */
    void toggleIqamaPreview(IqamaCatalog.Sound snd) {
        String key = iqamaKey(snd.id);
        if (previewId != null && previewId.equals(key)) {
            onPreviewFinished();
            return;
        }
        stopPreview();
        previewId = key;
        try {
            int raw = IqamaCatalog.rawId(this, snd.id);
            if (raw == 0) throw new IllegalStateException("no raw");
            android.media.MediaPlayer mp = android.media.MediaPlayer.create(this, raw);
            if (mp == null) throw new IllegalStateException("no raw");
            preview = mp;
            preview.setOnCompletionListener(new android.media.MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(android.media.MediaPlayer p) {
                    onPreviewFinished();
                }
            });
            preview.setOnErrorListener(new android.media.MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(android.media.MediaPlayer p, int what, int extra) {
                    onPreviewFinished();
                    android.widget.Toast.makeText(AdhanActivity.this, "الصوت ده مش بيتشغّل",
                            android.widget.Toast.LENGTH_SHORT).show();
                    return true;
                }
            });
            // MediaPlayer.create بيجهّز بس ومبيبدأش: من غير start() الزرار بيتغير ومفيش صوت.
            preview.start();
        } catch (Throwable t) {
            previewId = null;
            stopPreview();
            android.widget.Toast.makeText(this, "مش قادر أشغّل الصوت ده", android.widget.Toast.LENGTH_SHORT).show();
        }
        refreshPreviewButtons();
        notifyPreviewRefresh();
    }

    /** صف قيمة قابل للضغط: عنوان صغير على اليمين والقيمة وجنبها سهم. */
    private View pickerRow(String label, TextView value, View.OnClickListener click) {
        return pickerRow(label, value, click, null);
    }

    /** نفس الصف مع زرار زايد جنب القيمة (مثل ▶ المعاينة). */
    private View pickerRow(String label, TextView value, View.OnClickListener click, View extra) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, dp(7), 0, dp(7));
        row.setBackground(Ui.bgStroke(Ui.CARD, Ui.DIVIDER, 10f, this));
        TextView l = Ui.text(this, label, 12f, Ui.MUTED, false);
        l.setPadding(dp(10), 0, 0, 0);
        value.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        value.setGravity(android.view.Gravity.RIGHT);
        TextView arrow = Ui.text(this, "▾", 13f, Ui.PRIMARY, false);
        arrow.setPadding(dp(8), 0, dp(10), 0);
        row.addView(l);
        row.addView(value);
        if (extra != null) row.addView(extra);
        row.addView(arrow);
        row.setOnClickListener(click);
        return row;
    }

    /** دقايق الإقامة بالأرقام العربية زي باقي الشاشة. */
    private String durationLabel(int minutes) {
        return Text.num(minutes) + " دقيقة";
    }

    private String muezzinLabel(String id) {
        for (AdhanCatalog.Adhan a : AdhanCatalog.all(this)) {
            if (a.id.equals(id)) return a.label;
        }
        return "الافتراضي";
    }

    /** قائمة المؤذنين: اختيار + تشغيل ▶ + مسح/تنزيل لكل واحد. */
    private void pickMuezzin(final TextView value) {
        final List<AdhanCatalog.Adhan> list = AdhanCatalog.all(this);
        final LinearLayout box = Ui.column(this);
        box.setPadding(dp(6), dp(6), dp(6), dp(6));
        final AlertDialog[] holder = new AlertDialog[1];

        // بنعيد بناء الصفوف في نفس الـdialog بدل ما نقفله ونعمل recreate،
        // عشان القايمة تفضل مفتوحة والصف يتحدّث في مكانه بعد المسح أو التنزيل.
        final Runnable[] fill = new Runnable[1];
        fill[0] = new Runnable() {
            @Override
            public void run() {
                box.removeAllViews();
                for (final AdhanCatalog.Adhan a : list) {
                    if (AdhanCatalog.DEFAULT_ID.equals(a.id)) continue;
                    final int state = AdhanCatalog.stateOf(AdhanActivity.this, a);
                    boolean selected = a.id.equals(prefs.getAdhanIdShared());

                    LinearLayout row = Ui.row(AdhanActivity.this);
                    row.setPadding(0, dp(9), 0, dp(9));

                    TextView name = Ui.text(AdhanActivity.this, a.label, 14f,
                            selected ? Ui.PRIMARY : Ui.TEXT, selected);
                    // فشل التنزيل لازم يبان جنب اسم المؤذن، مش يعدّي في صمت.
                    String err = AdhanDownloads.errors.get(a.id);
                    if (err != null && state != 0 && state != 1) {
                        LinearLayout col = Ui.column(AdhanActivity.this);
                        col.setLayoutParams(new LinearLayout.LayoutParams(
                                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                        col.addView(name);
                        TextView msg = Ui.text(AdhanActivity.this, err, 11.5f, 0xFFB00020, false);
                        msg.setPadding(0, dp(2), 0, 0);
                        col.addView(msg);
                        row.addView(col);
                    } else {
                        name.setLayoutParams(new LinearLayout.LayoutParams(
                                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                        row.addView(name);
                    }

                    // «اسمع» = بث مؤقت من غير تحميل.
                    TextView play = Ui.text(AdhanActivity.this, previewLabel(previewId, a.id),
                            12.5f, Ui.PRIMARY, true);
                    play.setPadding(dp(8), dp(4), dp(8), dp(4));
                    play.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            togglePreview(a);
                        }
                    });
                    row.addView(play);

                    // «نزّل» أو «مسح» فعل منفصل عن السماع.
                    if (state == 2 || state == 1) {
                        final boolean downloaded = state == 1;
                        TextView act = Ui.text(AdhanActivity.this, downloaded ? "مسح" : "نزّل",
                                12.5f, downloaded ? 0xFFB00020 : Ui.ACCENT, true);
                        act.setPadding(dp(8), dp(4), dp(8), dp(4));
                        act.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                if (downloaded) {
                                    if (previewId != null && previewId.equals(a.id)) {
                                        stopPreview();
                                        previewId = null;
                                    }
                                    deleteLocal(a);
                                    fill[0].run();
                                } else {
                                    AdhanDownloads.start(AdhanActivity.this, a.id);
                                    android.widget.Toast.makeText(AdhanActivity.this, "بدأ التنزيل",
                                            android.widget.Toast.LENGTH_SHORT).show();
                                }
                            }
                        });
                        row.addView(act);
                    }

                    row.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            prefs.setAdhanIdShared(a.id);
                            value.setText(muezzinLabel(a.id));
                            PrayerScheduler.rescheduleAll(AdhanActivity.this);
                            // التنزيل يبدأ فورًا بعد الاختيار، مش لما يفتح الرئيسية تاني.
                            AdhanPrefetch.ensure(AdhanActivity.this);
                            refreshPreviewButtons();
                            if (holder[0] != null) holder[0].dismiss();
                        }
                    });
                    box.addView(row);
                    box.addView(Ui.divider(AdhanActivity.this));
                }
            }
        };
        fill[0].run();
        previewRefresh = fill[0];

        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(box);
        holder[0] = new AlertDialog.Builder(this)
                .setTitle("المؤذن")
                .setView(sv)
                .setNegativeButton("إغلاق", null)
                .create();
        holder[0].setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                stopPreview();
                previewId = null;
                previewRefresh = null;
                refreshPreviewButtons();
            }
        });
        holder[0].show();
    }

    /** يمسح ملفات المؤذن المحلية بس (المضمّن في التطبيق مش بيتلمس). */
    private void deleteLocal(AdhanCatalog.Adhan a) {
        java.io.File f = a.adhanFile == null ? null : AdhanCatalog.localFile(this, a.adhanFile);
        if (f != null) f.delete();
    }

    private void pickIqamaMinutes(final TextView value) {
        final int[] options = new int[12];
        String[] labels = new String[12];
        for (int i = 0; i < 12; i++) {
            options[i] = 5 * (i + 1);
            labels[i] = Text.num(options[i]) + " دقيقة";
        }
        int selected = Math.max(0, Math.min(11, prefs.getIqamaMinutesShared() / 5 - 1));
        new AlertDialog.Builder(this)
                .setTitle("الإقامة بعد الأذان")
                .setSingleChoiceItems(labels, selected, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dialog.dismiss();
                        prefs.setIqamaMinutesShared(options[which]);
                        value.setText("بعد الأذان بـ " + durationLabel(options[which]));
                        PrayerScheduler.rescheduleAll(AdhanActivity.this);
                    }
                })
                .show();
    }

    private View sunriseCard() {
        LinearLayout card = darkCard();
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        head.setGravity(android.view.Gravity.CENTER_VERTICAL);
        head.addView(darkHeading("تنبيه الشروق"),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        CheckBox sunrise = darkCheck("تنبيه عند شروق الشمس", prefs.isSunriseAlertEnabled());
        sunrise.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                prefs.setSunriseAlertEnabled(checked);
                PrayerScheduler.rescheduleAll(AdhanActivity.this);
            }
        });
        head.addView(sunrise, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(head);

        final TextView soundValue = Ui.text(this,
                prefs.isSunriseTone() ? "نغمة افتراضية" : "تلاوة مشاري: أشرقت الأرض بنور ربها",
                14f, 0xFFE5DFB6, true);
        LinearLayout soundRow = darkValueRow("صوت التنبيه", soundValue, false);
        TextView arrow = Ui.text(this, "▾", 13f, GOLD, false);
        arrow.setPadding(dp(6), 0, dp(6), 0);
        soundRow.addView(arrow);
        soundRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickSunriseSound(soundValue);
            }
        });
        card.addView(soundRow, spaced(6));
        return card;
    }

    /** اختيار صوت تنبيه الشروق مع استماع لكل خيار قبل ما يختاره. */
    private void pickSunriseSound(final TextView soundValue) {
        final String[] items = {"تلاوة مشاري: أشرقت الأرض بنور ربها", "نغمة افتراضية"};
        final boolean[] isTone = {false, true};
        final LinearLayout box = Ui.column(this);
        box.setPadding(dp(6), dp(6), dp(6), dp(6));
        final AlertDialog[] holder = new AlertDialog[1];

        for (int i = 0; i < items.length; i++) {
            final int which = i;
            final boolean selected = prefs.isSunriseTone() == isTone[i];
            LinearLayout row = Ui.row(this);
            row.setPadding(0, dp(9), 0, dp(9));

            TextView name = Ui.text(this, items[i], 14f, selected ? Ui.PRIMARY : Ui.TEXT, selected);
            name.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(name);

            final TextView play = Ui.text(this, "اسمع", 12.5f, Ui.PRIMARY, true);
            play.setPadding(dp(8), dp(4), dp(8), dp(4));
            play.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    boolean playing = previewSunrise(isTone[which]);
                    play.setText(playing ? "■ إيقاف" : "اسمع");
                }
            });
            row.addView(play);

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    prefs.setSunriseTone(isTone[which]);
                    soundValue.setText(items[which]);
                    Notifications.ensureChannels(AdhanActivity.this, AdhanCatalog.DEFAULT_ID);
                    PrayerScheduler.rescheduleAll(AdhanActivity.this);
                    if (holder[0] != null) holder[0].dismiss();
                }
            });
            box.addView(row);
            box.addView(Ui.divider(this));
        }

        holder[0] = new AlertDialog.Builder(this)
                .setTitle("صوت تنبيه الشروق")
                .setView(box)
                .setNegativeButton("إغلاق", null)
                .create();
        holder[0].setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                stopPreview();
            }
        });
        holder[0].show();
    }

    /**
     * يستمع لصوت الشروق قبل الاختيار. بيرجّع true لو بقى شغّال،
     * وfalse لو كان شغّال فوقفناه.
     */
    private boolean previewSunrise(boolean tone) {
        boolean wasPlaying = preview != null || previewRingtone != null;
        stopPreview();
        if (wasPlaying) return false;
        try {
            if (tone) {
                android.net.Uri uri = android.media.RingtoneManager.getDefaultUri(
                        android.media.RingtoneManager.TYPE_NOTIFICATION);
                previewRingtone = android.media.RingtoneManager.getRingtone(this, uri);
                if (previewRingtone != null) previewRingtone.play();
            } else {
                int raw = getResources().getIdentifier("sunrise_039069", "raw", getPackageName());
                if (raw == 0) return false;
                preview = android.media.MediaPlayer.create(this, raw);
                if (preview != null) preview.start();
            }
            return true;
        } catch (Throwable t) {
            stopPreview();
            return false;
        }
    }

    /** تنبيه السحور: التفعيل، الوقت قبل الفجر، وصوت المسحراتي. */
    private View suhoorCard() {
        LinearLayout card = darkCard();
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        head.setGravity(android.view.Gravity.CENTER_VERTICAL);
        head.addView(darkHeading("السحور"),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        // الحالة الفعلية مش المفتاح المخزّن: في رمضان التنبيه شغّال تلقائيًا فلازم المربع يبان متعلّم.
        CheckBox on = darkCheck("تنبيه السحور قبل الفجر", prefs.suhoorEffective());
        on.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                prefs.setSuhoorEffective(checked);
                PrayerScheduler.rescheduleAll(AdhanActivity.this);
            }
        });
        head.addView(on, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(head);

        final int[] mins = {15, 30, 45, 60};
        final TextView value = Ui.text(this, suhoorLabel(prefs.getSuhoorMinutes()), 14f, 0xFFE5DFB6, true);
        LinearLayout minutesRow = darkValueRow("وقت التنبيه قبل الفجر", value, false);
        TextView minutesArrow = Ui.text(this, "▾", 13f, GOLD, false);
        minutesArrow.setPadding(dp(6), 0, dp(6), 0);
        minutesRow.addView(minutesArrow);
        minutesRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String[] labels = new String[mins.length];
                int idx = 0;
                for (int i = 0; i < mins.length; i++) {
                    labels[i] = suhoorLabel(mins[i]);
                    if (mins[i] == prefs.getSuhoorMinutes()) idx = i;
                }
                new AlertDialog.Builder(AdhanActivity.this)
                        .setTitle("وقت تنبيه السحور")
                        .setSingleChoiceItems(labels, idx, new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int which) {
                                prefs.setSuhoorMinutes(mins[which]);
                                value.setText(suhoorLabel(mins[which]));
                                PrayerScheduler.rescheduleAll(AdhanActivity.this);
                                d.dismiss();
                            }
                        })
                        .show();
            }
        });
        card.addView(minutesRow, spaced(6));

        if (SuhoorCatalog.hasSounds(this)) {
        final TextView sound = Ui.text(this, SuhoorCatalog.label(this, prefs.getSuhoorSound()), 14f, 0xFFE5DFB6, true);
        LinearLayout soundRow = darkValueRow("صوت المسحراتي", sound, false);
        TextView soundArrow = Ui.text(this, "▾", 13f, GOLD, false);
        soundArrow.setPadding(dp(6), 0, dp(6), 0);
        soundRow.addView(soundArrow);
        soundRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                SuhoorCatalog.pick(AdhanActivity.this, sound, new Runnable() {
                    @Override
                    public void run() {
                        Notifications.ensureChannels(AdhanActivity.this, AdhanCatalog.DEFAULT_ID);
                        PrayerScheduler.rescheduleAll(AdhanActivity.this);
                    }
                });
            }
        });
        card.addView(soundRow, spaced(4));
        }
        return card;
    }

    private String suhoorLabel(int minutes) {
        return "قبل الفجر بـ " + Text.num(minutes) + " دقيقة";
    }


}
