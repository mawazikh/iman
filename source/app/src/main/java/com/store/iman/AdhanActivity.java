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

    @Override
    protected void build(LinearLayout body) {
        body.addView(prayersCard());
        body.addView(sunriseCard());
        body.addView(suhoorCard());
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

    private android.media.MediaPlayer.OnPreparedListener startWhenReady() {
        return new android.media.MediaPlayer.OnPreparedListener() {
            @Override
            public void onPrepared(android.media.MediaPlayer p) {
                p.start();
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

    /** صف لكل صلاة: مربع أذان ومربع إقامة، وتحتهما المؤذن ووقت الإقامة وصوتها. */
    private View prayersCard() {
        ensureAdhanDefaults();
        LinearLayout card = Ui.card(this);
        for (int k = 0; k < PRAYERS.length; k++) {
            card.addView(prayerBlock(PRAYERS[k]));
            if (k < PRAYERS.length - 1) card.addView(Ui.divider(this));
        }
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
        for (int k = 0; k < PRAYERS.length; k++) {
            if (!prefs.hasAdhanId(PRAYERS[k]) || AdhanCatalog.DEFAULT_ID.equals(prefs.getAdhanId(PRAYERS[k]))) {
                prefs.setAdhanId(PRAYERS[k], def);
            }
        }
    }

    private View prayerBlock(final int prayer) {
        LinearLayout col = Ui.column(this);
        col.setPadding(0, dp(10), 0, dp(10));

        LinearLayout top = Ui.row(this);
        TextView name = Ui.text(this, PrayerTimes.NAMES[prayer], 16f, Ui.TEXT, true);
        name.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(name);

        final CheckBox adhanOn = new CheckBox(this);
        adhanOn.setText("أذان");
        adhanOn.setTextSize(14f);
        adhanOn.setTextColor(Ui.TEXT);
        adhanOn.setPadding(0, 0, dp(6), 0);
        adhanOn.setChecked(prefs.isAdhanEnabled(prayer));
        adhanOn.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                prefs.setAdhanEnabled(prayer, checked);
                PrayerScheduler.rescheduleAll(AdhanActivity.this);
            }
        });
        top.addView(adhanOn);

        final CheckBox iqamaOn = new CheckBox(this);
        iqamaOn.setText("إقامة");
        iqamaOn.setTextSize(14f);
        iqamaOn.setTextColor(Ui.TEXT);
        iqamaOn.setPadding(0, 0, 0, 0);
        iqamaOn.setChecked(prefs.isIqamaEnabled(prayer));
        iqamaOn.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                prefs.setIqamaEnabled(prayer, checked);
                PrayerScheduler.rescheduleAll(AdhanActivity.this);
            }
        });
        top.addView(iqamaOn);
        col.addView(top);

        final TextView muezzinValue = Ui.text(this, muezzinLabel(prefs.getAdhanId(prayer)),
                13.5f, Ui.PRIMARY, true);

        // ▶ صغير جنب المؤذن المختار: يسمّعه من غير ما يفتح الليستة.
        final TextView previewBtn = Ui.text(this, "▶", 15f, Ui.PRIMARY, true);
        previewBtn.setGravity(android.view.Gravity.CENTER);
        previewBtn.setPadding(dp(8), dp(2), dp(8), dp(2));
        previewBtn.setTag(Integer.valueOf(prayer));
        previewButtons.add(previewBtn);
        previewBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AdhanCatalog.Adhan cur = AdhanCatalog.find(AdhanActivity.this, prefs.getAdhanId(prayer));
                if (cur == null) {
                    android.widget.Toast.makeText(AdhanActivity.this, "اختار مؤذن الأول",
                            android.widget.Toast.LENGTH_SHORT).show();
                    return;
                }
                togglePreview(cur);
                refreshPreviewButtons();
            }
        });

        col.addView(pickerRow("المؤذن", muezzinValue, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickMuezzin(prayer, muezzinValue);
            }
        }, previewBtn));

        final TextView durValue = Ui.text(this, durationLabel(prefs.getIqamaMinutes(prayer)),
                13.5f, Ui.PRIMARY, true);
        col.addView(pickerRow("الإقامة", durValue, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickIqamaMinutes(prayer, durValue);
            }
        }));

        final TextView soundValue = Ui.text(this, IqamaCatalog.label(this, prefs.getIqamaSoundId()),
                13.5f, Ui.PRIMARY, true);
        col.addView(pickerRow("صوت الإقامة", soundValue, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickIqamaSound(soundValue);
            }
        }));
        return col;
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

    private String muezzinLabel(String id) {
        for (AdhanCatalog.Adhan a : AdhanCatalog.all(this)) {
            if (a.id.equals(id)) return a.label;
        }
        return "الافتراضي";
    }

    /** قائمة المؤذنين: اختيار + تشغيل ▶ + مسح/تنزيل لكل واحد. */
    private void pickMuezzin(final int prayer, final TextView value) {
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
                    boolean selected = a.id.equals(prefs.getAdhanId(prayer));

                    LinearLayout row = Ui.row(AdhanActivity.this);
                    row.setPadding(0, dp(9), 0, dp(9));

                    TextView name = Ui.text(AdhanActivity.this, a.label, 14f,
                            selected ? Ui.PRIMARY : Ui.TEXT, selected);
                    name.setLayoutParams(new LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    row.addView(name);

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
                            prefs.setAdhanId(prayer, a.id);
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
        sv.addView(box);
        holder[0] = new AlertDialog.Builder(this)
                .setTitle("مؤذن " + PrayerTimes.NAMES[prayer])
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

    private void pickIqamaMinutes(final int prayer, final TextView value) {
        final int[] options = new int[12];
        String[] labels = new String[12];
        for (int i = 0; i < 12; i++) {
            options[i] = 5 * (i + 1);
            labels[i] = Text.num(options[i]) + " دقيقة";
        }
        int selected = Math.max(0, Math.min(11, prefs.getIqamaMinutes(prayer) / 5 - 1));
        new AlertDialog.Builder(this)
                .setTitle("الإقامة بعد أذان " + PrayerTimes.NAMES[prayer])
                .setSingleChoiceItems(labels, selected, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dialog.dismiss();
                        prefs.setIqamaMinutes(prayer, options[which]);
                        value.setText(durationLabel(options[which]));
                        PrayerScheduler.rescheduleAll(AdhanActivity.this);
                    }
                })
                .show();
    }

    private View sunriseCard() {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.heading(this, "تنبيه الشروق"));
        CheckBox sunrise = new CheckBox(this);
        sunrise.setText("تنبيه عند شروق الشمس");
        sunrise.setTextSize(15f);
        sunrise.setTextColor(Ui.TEXT);
        sunrise.setChecked(prefs.isSunriseAlertEnabled());
        sunrise.setPadding(0, dp(4), 0, dp(4));
        sunrise.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sunrise.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                prefs.setSunriseAlertEnabled(checked);
                PrayerScheduler.rescheduleAll(AdhanActivity.this);
            }
        });
        card.addView(sunrise);

        final TextView soundValue = Ui.text(this,
                prefs.isSunriseTone() ? "نغمة افتراضية" : "تلاوة مشاري: أشرقت الأرض بنور ربها",
                13.5f, Ui.PRIMARY, true);
        card.addView(pickerRow("صوت التنبيه", soundValue, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickSunriseSound(soundValue);
            }
        }));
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
        LinearLayout card = Ui.card(this);
        card.addView(Ui.heading(this, "السحور"));

        CheckBox on = new CheckBox(this);
        on.setText("تنبيه السحور قبل الفجر");
        on.setTextSize(15f);
        on.setTextColor(Ui.TEXT);
        on.setChecked(prefs.isSuhoorEnabled());
        on.setPadding(0, dp(4), 0, dp(4));
        on.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        on.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                prefs.setSuhoorEnabled(checked);
                PrayerScheduler.rescheduleAll(AdhanActivity.this);
            }
        });
        card.addView(on);

        final int[] mins = {15, 30, 45, 60};
        final TextView value = Ui.text(this, suhoorLabel(prefs.getSuhoorMinutes()), 13.5f, Ui.PRIMARY, true);
        card.addView(pickerRow("وقت التنبيه قبل الفجر", value, new View.OnClickListener() {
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
        }));

        if (SuhoorCatalog.hasSounds(this)) {
        final TextView sound = Ui.text(this, SuhoorCatalog.label(this, prefs.getSuhoorSound()), 13.5f, Ui.PRIMARY, true);
        card.addView(pickerRow("صوت المسحراتي", sound, new View.OnClickListener() {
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
        }));
        }
        return card;
    }

    private String suhoorLabel(int minutes) {
        return "قبل الفجر بـ " + minutes + " دقيقة";
    }


    private View iqamaCard() {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.heading(this, "إشعار الإقامة"));
        final int[] prayers = {PrayerTimes.FAJR, PrayerTimes.DHUHR, PrayerTimes.ASR,
                PrayerTimes.MAGHRIB, PrayerTimes.ISHA};
        for (int k = 0; k < prayers.length; k++) {
            card.addView(prayerRow(prayers[k]));
            if (k < prayers.length - 1) card.addView(Ui.divider(this));
        }
        return card;
    }

    private View prayerRow(final int prayer) {
        LinearLayout col = Ui.column(this);
        col.setPadding(0, dp(8), 0, dp(8));

        LinearLayout top = Ui.row(this);
        TextView name = Ui.text(this, PrayerTimes.NAMES[prayer], 16f, Ui.TEXT, true);
        name.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final CheckBox on = new CheckBox(this);
        on.setChecked(prefs.isIqamaEnabled(prayer));
        on.setPadding(0, 0, 0, 0);
        on.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                prefs.setIqamaEnabled(prayer, checked);
                PrayerScheduler.rescheduleAll(AdhanActivity.this);
            }
        });
        top.addView(name);
        top.addView(on);
        col.addView(top);

        final TextView value = Ui.text(this, durationLabel(prefs.getIqamaMinutes(prayer)), 13.5f, Ui.PRIMARY, true);
        LinearLayout durRow = Ui.row(this);
        durRow.setPadding(0, dp(2), 0, 0);
        TextView arrow = Ui.text(this, "▾", 14f, Ui.PRIMARY, false);
        arrow.setPadding(dp(5), 0, dp(5), 0);
        durRow.addView(value);
        durRow.addView(arrow);
        durRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final int[] options = new int[12];
                String[] labels = new String[12];
                for (int i = 0; i < 12; i++) {
                    options[i] = 5 * (i + 1);
                    labels[i] = Text.num(options[i]) + " دقيقة";
                }
                int selected = Math.max(0, Math.min(11, prefs.getIqamaMinutes(prayer) / 5 - 1));
                new AlertDialog.Builder(AdhanActivity.this)
                        .setTitle("الإقامة بعد أذان " + PrayerTimes.NAMES[prayer])
                        .setSingleChoiceItems(labels, selected, new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                dialog.dismiss();
                                prefs.setIqamaMinutes(prayer, options[which]);
                                value.setText(durationLabel(options[which]));
                                PrayerScheduler.rescheduleAll(AdhanActivity.this);
                            }
                        })
                        .show();
            }
        });
        col.addView(durRow);
        return col;
    }

    private String durationLabel(int minutes) {
        return "بعد الأذان بـ " + Text.num(minutes) + " دقيقة";
    }

    @Override
    protected void onDestroy() {
        stopPreview();
        super.onDestroy();
    }
}
