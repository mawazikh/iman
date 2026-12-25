package com.store.iman;

import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * شاشة الاستماع: سورة كاملة أو جزء كامل بصوت متصل (مش آية آية).
 * الطابور بيكمّل لآخر سورة فيه وبعدها يقف، والتحكّم (تشغيل/إيقاف، اللي بعده، اللي قبله)
 * بيتبعت للمشغّل اللي شغّال في الخلفية.
 */
public class QuranPlayerActivity extends BaseActivity {

    public static final String EXTRA_SURAH = "listen_surah";
    public static final String EXTRA_JUZ = "listen_juz";

    private TextView nowPlaying, reciterText, elapsedText, remainText;
    private android.widget.SeekBar bar;
    private boolean dragging;
    private LinearLayout nowBox;
    private ImageView playBtn;
    private TextView emptyText;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private int[] playlist = new int[0];
    /** نقطة البداية جوه الطابور الكامل (١١٤ سورة). */
    private int startAt;
    /** أول آية تتشغّل في نقطة البداية (الجزء ممكن يبدأ في نص سورة). */
    private int startAyah = 1;
    /** منع تشغيل تلقائي مكرر لو الشاشة اتبنت تاني. */
    private boolean autoStarted;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            refresh();
            ui.postDelayed(this, 500);
        }
    };

    /** الاستماع لسورة = ملف سورة كاملة. الجزء = آيات (بيبدأ وينتهي في نص سورة). */
    private boolean fullFiles() {
        return getIntent().getIntExtra(EXTRA_JUZ, 0) <= 0;
    }

    @Override
    protected String screenTitle() {
        return "الاستماع";
    }

    @Override
    protected void build(LinearLayout body) {
        final QuranData data = QuranData.get();
        if (data == null || !data.isLoaded()) {
            // مش بنسيب الشاشة واقفة على «بيتحمّل» للأبد: بنستنى التحميل ونعيد البناء.
            body.addView(Ui.note(this, "بيانات القرآن لسه بتتحمّل…"));
            QuranData.preload(this, new QuranData.Ready() {
                @Override
                public void onReady(boolean ok) {
                    if (ok && !isFinishing()) recreate();
                }
            });
            return;
        }
        // الطابور الافتراضي هو المصحف كله ١..١١٤؛ اختيار سورة أو جزء بيبقى نقطة بداية جواه.
        playlist = fullMushaf();
        startAt = startPos(data,
                getIntent().getIntExtra(EXTRA_SURAH, 0),
                getIntent().getIntExtra(EXTRA_JUZ, 0));
        startAyah = startAyah(data, getIntent().getIntExtra(EXTRA_SURAH, 0),
                getIntent().getIntExtra(EXTRA_JUZ, 0), ayahModeReciter());

        // اسم السورة والقارئ وشريط التقدم: بيظهروا بس لما يكون فيه حاجة شغالة.
        nowBox = Ui.column(this);
        nowBox.setGravity(android.view.Gravity.CENTER);
        nowPlaying = Ui.text(this, "", 24f, Ui.TEXT, true);
        nowPlaying.setGravity(android.view.Gravity.CENTER);
        reciterText = Ui.text(this, "", 14f, Ui.MUTED, false);
        reciterText.setGravity(android.view.Gravity.CENTER);
        // اسم القارئ نفسه بيفتح اختيار القارئ: تغيير القارئ بيحصل في نفس الشاشة
        // (الشاشة بتفضل هي، والتلاوة بتكمل بالقارئ الجديد من نفس المكان).
        reciterText.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        reciterText.setContentDescription("تغيير القارئ");
        reciterText.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(QuranPlayerActivity.this, RecitersActivity.class));
            }
        });
        nowBox.addView(nowPlaying);
        nowBox.addView(reciterText);

        LinearLayout times = Ui.row(this);
        elapsedText = Ui.text(this, "00:00", 12f, Ui.MUTED, false);
        remainText = Ui.text(this, "00:00", 12f, Ui.MUTED, false);
        bar = new android.widget.SeekBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);
        bar.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(android.widget.SeekBar sb, int progress, boolean fromUser) {
                if (!fromUser) return;
                int dur = Math.max(0, QuranPlaybackService.durationMs);
                int pos = (int) (dur * (progress / 1000f));
                elapsedText.setText(clock(pos));
                remainText.setText("\u200E-" + clock(Math.max(0, dur - pos)));
            }

            @Override
            public void onStartTrackingTouch(android.widget.SeekBar sb) { dragging = true; }

            @Override
            public void onStopTrackingTouch(android.widget.SeekBar sb) {
                dragging = false;
                int dur = Math.max(0, QuranPlaybackService.durationMs);
                QuranPlaybackService.seekTo(QuranPlayerActivity.this, (int) (dur * (sb.getProgress() / 1000f)));
            }
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        blp.leftMargin = Ui.dp(this, 8);
        blp.rightMargin = Ui.dp(this, 8);
        times.addView(elapsedText);
        times.addView(bar, blp);
        times.addView(remainText);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = Ui.dp(this, 10);
        nowBox.addView(times, tlp);

        nowBox.setVisibility(View.GONE);
        // زي مشغل الموسيقى: المعلومات في النص، والأزرار في صف واحد تحت.
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        nlp.gravity = android.view.Gravity.CENTER_VERTICAL;
        body.addView(nowBox, nlp);

        emptyText = Ui.text(this, "\u0627\u062e\u062a\u0627\u0631 \u0633\u0648\u0631\u0629 \u0645\u0646 \u0627\u0644\u0642\u0627\u0626\u0645\u0629 \u0648\u0627\u0628\u062f\u0623 \u0627\u0644\u062a\u0634\u063a\u064a\u0644",
                15f, Ui.MUTED, false);
        emptyText.setGravity(android.view.Gravity.CENTER);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        body.addView(emptyText, elp);

        body.addView(controls());
        // مفتاح «تشغيل متواصل» اتشال من الشاشة بطلب المالك. السلوك نفسه (prefs.isQuranContinuous
        // والاستمرار في الخدمة) زي ما هو، بس مفيش عنصر على الشاشة ولا فراغ مكانه.

        refresh();
        autoStartIfNeeded();
    }

    /**
     * الدوس على سورة في الاستماع = تشغيل على طول، زي أي مشغل موسيقى.
     * بنشغّل بس لو الدخول كان بسورة/جزء محددين، والسورة المطلوبة مش هي الشغالة أصلاً.
     */
    private void autoStartIfNeeded() {
        if (autoStarted) return;
        int reqSurah = getIntent().getIntExtra(EXTRA_SURAH, 0);
        boolean explicit = reqSurah > 0 || getIntent().getIntExtra(EXTRA_JUZ, 0) > 0;
        if (!explicit) return;
        boolean same = QuranPlaybackService.active && reqSurah > 0
                && QuranPlaybackService.surahNo == reqSurah;
        if (same) return;
        autoStarted = true;
        PlayTiming.tap();
        QuranPlaybackService.playPlaylist(this, playlist, startAt, prefs.getQuranReciter(),
                startAyah, fullFiles());
        refresh();
    }

    /** مفتاح «تشغيل متواصل»: لما يخلص السورة يكمّل اللي بعدها من غير بلاي ليست. */
    private View continuousRow() {
        LinearLayout row = Ui.row(this);
        int p = Ui.dp(this, 10);
        row.setPadding(p, p, p, p);

        final TextView label = Ui.text(this, "", 13.5f, Ui.MUTED, false);
        label.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        label.setContentDescription("\u062a\u0634\u063a\u064a\u0644 \u0645\u062a\u0648\u0627\u0635\u0644");
        row.addView(label);

        final TextView sw = Ui.text(this, "", 13.5f, Ui.PRIMARY, true);
        sw.setPadding(p, p, p, p);
        row.addView(sw);

        final Runnable paint = new Runnable() {
            @Override
            public void run() {
                boolean on = prefs.isQuranContinuous();
                label.setText("\u062a\u0634\u063a\u064a\u0644 \u0645\u062a\u0648\u0627\u0635\u0644 "
                        + (on ? "\u2014 \u0645\u0641\u062a\u0648\u062d" : "\u2014 \u0645\u0642\u0641\u0648\u0644"));
                sw.setText(on ? "\u2713" : "\u25cb");
                sw.setContentDescription(on ? "\u0627\u0642\u0641\u0644 \u0627\u0644\u062a\u0634\u063a\u064a\u0644 \u0627\u0644\u0645\u062a\u0648\u0627\u0635\u0644"
                        : "\u0627\u0641\u062a\u062d \u0627\u0644\u062a\u0634\u063a\u064a\u0644 \u0627\u0644\u0645\u062a\u0648\u0627\u0635\u0644");
            }
        };
        paint.run();
        View.OnClickListener toggle = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.setQuranContinuous(!prefs.isQuranContinuous());
                paint.run();
            }
        };
        label.setOnClickListener(toggle);
        sw.setOnClickListener(toggle);
        return row;
    }

    /**
     * دوسة مطوّلة على زرار التقديم/التأخير = تنقّل مستمر: كل ٢٥٠ مللي ١٠ ثواني،
     * وبيقف أول ما الإصبع يتشال. الدوسة العادية لسه ١٠ ثواني مرة واحدة.
     */
    private void holdToSeek(View v, final int deltaMs) {
        final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        final Runnable[] tick = new Runnable[1];
        tick[0] = new Runnable() {
            @Override
            public void run() {
                QuranPlaybackService.seekBy(QuranPlayerActivity.this, deltaMs);
                refresh();
                h.postDelayed(tick[0], 250);
            }
        };
        v.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View x) {
                h.post(tick[0]);
                return true;
            }
        });
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View x, android.view.MotionEvent e) {
                int a = e.getAction();
                if (a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL) {
                    h.removeCallbacks(tick[0]);
                }
                return false;
            }
        });
    }

    private View controls() {
        LinearLayout row = Ui.row(this);
        // في RTL أول عنصر بيتحط على اليمين: السابق يمين، التالي شمال.
        row.addView(iconButton(R.drawable.ic_media_prev, "\u0627\u0644\u0633\u0627\u0628\u0642",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        QuranPlaybackService.previous(QuranPlayerActivity.this);
                        refresh();
                    }
                }));
        View back10 = iconButton(R.drawable.ic_back10, "\u062a\u0623\u062e\u064a\u0631 \u0661\u0660 \u062b\u0648\u0627\u0646\u064a",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        QuranPlaybackService.seekBy(QuranPlayerActivity.this, -10000);
                        refresh();
                    }
                });
        holdToSeek(back10, -10000);
        row.addView(back10);
        playBtn = iconButton(R.drawable.ic_player_play, "\u062a\u0634\u063a\u064a\u0644",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        // الحالة الحقيقية بتتغيّر جوه الخدمة بعد ما الطلب يوصلها، فلو
                        // استنينا refresh() بس الأيقونة تفضل على حالها القديم لحد التكة
                        // الجاية — وده اللي كان بيخلي «تشغيل» يوقف و«إيقاف» يشغّل.
                        PlayTiming.tap();
                        boolean willPlay;
                        if (QuranPlaybackService.active) {
                            willPlay = !QuranPlaybackService.playing;
                            QuranPlaybackService.toggle(QuranPlayerActivity.this);
                        } else {
                            willPlay = true;
                            QuranPlaybackService.playPlaylist(QuranPlayerActivity.this, playlist,
                                    startAt, prefs.getQuranReciter(), startAyah, fullFiles());
                        }
                        refresh();
                        showPlayState(willPlay);
                    }
                });
        row.addView(playBtn);
        View fwd10 = iconButton(R.drawable.ic_fwd10, "\u062a\u0642\u062f\u064a\u0645 \u0661\u0660 \u062b\u0648\u0627\u0646\u064a",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        QuranPlaybackService.seekBy(QuranPlayerActivity.this, 10000);
                        refresh();
                    }
                });
        holdToSeek(fwd10, 10000);
        row.addView(fwd10);
        row.addView(iconButton(R.drawable.ic_media_next, "\u0627\u0644\u062a\u0627\u0644\u064a",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        QuranPlaybackService.next(QuranPlayerActivity.this);
                        refresh();
                    }
                }));
        row.addView(iconButton(R.drawable.ic_playlist, "\u0642\u0627\u0626\u0645\u0629 \u0627\u0644\u062a\u0634\u063a\u064a\u0644",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startActivity(new Intent(QuranPlayerActivity.this, PlaylistActivity.class));
                    }
                }));
        return row;
    }

    @Override
    protected void onResume() {
        super.onResume();
        // التحديث الدوري (اسم السورة، شريط التقدم، حالة التشغيل) لازم يشتغل وإحنا ظاهرين.
        // قبل كده الـtick كان معرّف بس مش متجدول، فالشاشة كانت بتفضل على آخر حالة
        // لحد ما تدوس زر — وده اللي كان بيخلي اسم السورة يفضل على اللي قبلها.
        ui.removeCallbacks(tick);
        ui.post(tick);
        // رجع من اختيار القارئ؟ التلاوة الشغالة تتغير للقارئ الجديد في نفس الشاشة
        // (كان قبل كده لازم يخرج ويفتح شاشة الاستماع تاني عشان يسمع بالقارئ الجديد).
        syncReciter();
    }

    /** القارئ اللي الشاشة شافته آخر مرة — التغيير بيقارن بيه، مش بالقارئ الشغال. */
    private String reciterSeen = "";

    /** يطبّق القارئ المختار على التشغيل الشغال، من غير شاشة تانية. */
    private void syncReciter() {
        String want = prefs.getQuranReciter();
        if (want == null) want = "";
        if (reciterSeen.length() == 0) {
            reciterSeen = want;
            return;
        }
        if (want.equals(reciterSeen)) return;
        reciterSeen = want;
        if (!QuranPlaybackService.active || want.length() == 0) return;
        if (want.equals(QuranPlaybackService.reciterId)) return;
        QuranPlaybackService.setReciter(this, want);
    }

    @Override
    protected void onPause() {
        super.onPause();
        ui.removeCallbacks(tick);
    }

    /** زر أيقونة: مساحة لمس ٤٨dp، الأيقونة ~٣٠dp، ولون التطبيق، ووصف عربي للـaccessibility. */
    private ImageView iconButton(int icon, String desc, View.OnClickListener click) {
        ImageView iv = new ImageView(this);
        iv.setImageResource(icon);
        iv.setColorFilter(Ui.PRIMARY);
        iv.setContentDescription(desc);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int touch = Ui.dp(this, 48);
        iv.setLayoutParams(new LinearLayout.LayoutParams(0, touch, 1f));
        int pad = Ui.dp(this, 9);
        iv.setPadding(pad, pad, pad, pad);
        iv.setBackground(Ui.bgStroke(Ui.CARD, Ui.PRIMARY, 14f, this));
        iv.setOnClickListener(click);
        return iv;
    }

    /** زر نصي بنفس شكل أزرار الأيقونات (تقديم/تأخير ١٠ ثواني). */
    private TextView controlText(String label, View.OnClickListener click) {
        TextView t = Ui.text(this, label, 11.5f, Ui.PRIMARY, true);
        t.setGravity(android.view.Gravity.CENTER);
        int pad = Ui.dp(this, 10);
        t.setPadding(pad, pad + Ui.dp(this, 4), pad, pad + Ui.dp(this, 4));
        t.setBackground(Ui.bgStroke(Ui.CARD, Ui.PRIMARY, 14f, this));
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        t.setOnClickListener(click);
        return t;
    }

    /** زر أيقونة: نفس الشكل والحجم للأزرار التلاتة. */
    private ImageView control(int icon, View.OnClickListener click) {
        ImageView iv = new ImageView(this);
        iv.setImageResource(icon);
        iv.setColorFilter(Ui.PRIMARY);
        int pad = Ui.dp(this, 14);
        iv.setPadding(pad, pad, pad, pad);
        iv.setBackground(Ui.bgStroke(Ui.CARD, Ui.PRIMARY, 14f, this));
        iv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        iv.setOnClickListener(click);
        return iv;
    }

    /**
     * أول آية في نقطة البداية:
     * - جزء + قارئ آية-بآية = أول آية في الجزء بالظبط (جزء ٢ = ٢:١٤٢).
     * - جزء + قارئ ملف سورة = ١، لأن الملف بيبدأ من أول السورة.
     * - سورة أو من غير اختيار = ١.
     */
    static int startAyah(QuranData data, int surah, int juz, boolean ayahMode) {
        if (surah >= 1 && surah <= 114) return 1;
        if (juz >= 1 && juz <= 30 && ayahMode) {
            QuranData.Juz[] all = data == null ? null : data.juzs();
            if (all != null && all.length >= 30) return Math.max(1, all[juz - 1].ayah);
        }
        return 1;
    }

    /** القارئ المختار للاستماع بملف آية-بآية؟ */
    private boolean ayahModeReciter() {
        QuranData data = QuranData.get();
        QuranData.Reciter r = data == null ? null : data.reciter(prefs.getQuranReciter());
        return r == null || r.isAyahMode();
    }

    /** المصحف كله بترتيب المصحف: ١..١١٤. */
    static int[] fullMushaf() {
        int[] out = new int[114];
        for (int i = 0; i < 114; i++) out[i] = i + 1;
        return out;
    }

    /**
     * نقطة البداية جوه الطابور الكامل: رقم السورة - ١، أو أول سورة في الجزء.
     * من غير اختيار = الفاتحة (٠).
     */
    static int startPos(QuranData data, int surah, int juz) {
        if (surah >= 1 && surah <= 114) return surah - 1;
        if (juz >= 1 && juz <= 30) {
            QuranData.Juz[] all = data == null ? null : data.juzs();
            if (all != null && all.length >= 30) {
                int first = all[juz - 1].surah;
                if (first >= 1 && first <= 114) return first - 1;
            }
        }
        return 0;
    }

    /** الوقت بصيغة د:ث. */
    static String clock(int ms) {
        int total = Math.max(0, ms) / 1000;
        return String.format(java.util.Locale.US, "%d:%02d", total / 60, total % 60);
    }

    /** يظبّط أيقونة التشغيل/الإيقاف على الحالة اللي المستخدم طلبها فورًا. */
    void showPlayState(boolean playing) {
        if (playBtn == null) return;
        playBtn.setImageResource(playing ? R.drawable.ic_player_pause : R.drawable.ic_player_play);
        playBtn.setContentDescription(playing ? "\u0625\u064a\u0642\u0627\u0641 \u0645\u0624\u0642\u062a"
                : "\u062a\u0634\u063a\u064a\u0644");
    }

    void refresh() {
        if (nowPlaying == null) return;
        if (!QuranPlaybackService.active) {
            if (nowBox != null) nowBox.setVisibility(View.GONE);
            if (emptyText != null) emptyText.setVisibility(View.VISIBLE);
            if (playBtn != null) {
                playBtn.setImageResource(R.drawable.ic_player_play);
                playBtn.setContentDescription("\u062a\u0634\u063a\u064a\u0644");
            }
            return;
        }
        if (emptyText != null) emptyText.setVisibility(View.GONE);
        nowPlaying.setText(QuranPlaybackService.surahName);
        reciterText.setText(QuranPlaybackService.reciterName);
        nowBox.setVisibility(View.VISIBLE);
        int dur = Math.max(0, QuranPlaybackService.durationMs);
        int pos = Math.max(0, Math.min(QuranPlaybackService.positionMs, dur));
        elapsedText.setText(clock(pos));
        remainText.setText("\u200E-" + clock(Math.max(0, dur - pos)));
        if (!dragging) bar.setProgress(dur > 0 ? (int) (1000L * pos / dur) : 0);
        showPlayState(QuranPlaybackService.playing);
    }
}
