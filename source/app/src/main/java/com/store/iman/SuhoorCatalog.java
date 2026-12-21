package com.store.iman;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.view.View;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * أصوات المسحراتي لتنبيه السحور، تُقرأ من assets/adhan/suhoor.json.
 * كل مدخل فيه: المعرّف، الاسم اللي يظهر للمستخدم، واسم الملف في res/raw.
 * لو الملف مش موجود أو فاضي، الاختيار الوحيد هو نغمة التنبيه الافتراضية.
 */
public class SuhoorCatalog {

    public static final String DEFAULT_ID = "default";
    private static final String ASSET = "adhan/suhoor.json";

    public static class Sound {
        public final String id;
        public final String label;
        /** اسم الملف في res/raw، أو null للنغمة الافتراضية. */
        public final String raw;

        Sound(String id, String label, String raw) {
            this.id = id;
            this.label = label;
            this.raw = raw;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static List<Sound> cached;

    public static synchronized List<Sound> all(Context context) {
        if (cached != null) return cached;
        List<Sound> out = new ArrayList<Sound>();
        out.add(new Sound(DEFAULT_ID, "نغمة التنبيه الافتراضية", null));
        try {
            String json = read(context);
            if (json != null) {
                JSONArray arr = new JSONObject(json).optJSONArray("sounds");
                for (int i = 0; arr != null && i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    String id = o.optString("id", "");
                    String raw = o.optString("raw", "");
                    if (id.isEmpty() || raw.isEmpty()) continue;
                    if (context.getResources().getIdentifier(raw, "raw", context.getPackageName()) == 0) continue;
                    out.add(new Sound(id, o.optString("label", id), raw));
                }
            }
        } catch (Throwable ignored) {
        }
        cached = out;
        return out;
    }

    /** هل فيه أصوات مسحراتي مضمّنة غير النغمة الافتراضية؟ */
    public static boolean hasSounds(Context context) {
        return all(context).size() > 1;
    }

    public static Sound find(Context context, String id) {
        for (Sound s : all(context)) {
            if (s.id.equals(id)) return s;
        }
        return all(context).get(0);
    }

    public static String label(String id) {
        if (DEFAULT_ID.equals(id)) return "نغمة التنبيه الافتراضية";
        return id;
    }

    public static String label(Context context, String id) {
        return find(context, id).label;
    }

    /** معرّف المورد في res/raw لصوت السحور، أو ٠ للنغمة الافتراضية. */
    public static int rawId(Context context, String id) {
        Sound s = find(context, id);
        if (s.raw == null) return 0;
        return context.getResources().getIdentifier(s.raw, "raw", context.getPackageName());
    }

    /**
     * يفعّل تنبيه السحور تلقائياً أول ما يبدأ رمضان ويقفله بعد ما يخلص،
     * مرة واحدة عند تغيّر الشهر الهجري، عشان ما يلغيش اختيار المستخدم داخل رمضان.
     */
    public static void syncSeason(Prefs prefs) {
        int[] p = HijriDate.parts(System.currentTimeMillis());
        String key = p[0] + "-" + p[1];
        if (key.equals(prefs.getSuhoorMonth())) return;
        prefs.setSuhoorMonth(key);
        // مفيش أي قيد موسمي: السحور شغال طول السنة لما المستخدم يفعّله من الإعدادات.
        // (كان هنا setSuhoorEnabled(p[1] == 9) اللي كان بيقفله بره رمضان.)
    }

    private static android.media.MediaPlayer preview;
    /** الصوت الشغّال دلوقتي في ليستة السحور، أو null. صف واحد بس في المرة. */
    private static String previewId;

    /** نص زرار السماع: «استمع» وقت السكات، «إيقاف» وقت التشغيل. */
    public static String previewLabel(String playingId, String rowId) {
        boolean playing = playingId != null && rowId != null && playingId.equals(rowId);
        return playing ? "إيقاف" : "استمع";
    }

    static String playingId() {
        return previewId;
    }

    static android.media.MediaPlayer currentPreview() {
        return preview;
    }

    private static void stopPreview() {
        if (preview != null) {
            try {
                preview.stop();
            } catch (Throwable ignored) {
            }
            try {
                preview.release();
            } catch (Throwable ignored) {
            }
            preview = null;
        }
    }

    /** يشغّل/يوقف معاينة صوت سحور من الملف المدمج في res/raw (أوفلاين، مفيش نت). */
    static void toggle(final Context context, final Sound s, final Runnable onState) {
        if (previewId != null && previewId.equals(s.id)) {
            stopPreview();
            previewId = null;
            if (onState != null) onState.run();
            return;
        }
        stopPreview();
        previewId = null;
        int raw = rawId(context, s.id);
        if (raw == 0) {
            if (onState != null) onState.run();
            return;
        }
        try {
            preview = android.media.MediaPlayer.create(context, raw);
            if (preview != null) {
                previewId = s.id;
                preview.setOnCompletionListener(new android.media.MediaPlayer.OnCompletionListener() {
                    @Override
                    public void onCompletion(android.media.MediaPlayer p) {
                        stopPreview();
                        previewId = null;
                        if (onState != null) onState.run();
                    }
                });
                preview.setOnErrorListener(new android.media.MediaPlayer.OnErrorListener() {
                    @Override
                    public boolean onError(android.media.MediaPlayer p, int what, int extra) {
                        stopPreview();
                        previewId = null;
                        if (onState != null) onState.run();
                        return true;
                    }
                });
                preview.start();
            }
        } catch (Throwable ignored) {
            stopPreview();
            previewId = null;
        }
        if (onState != null) onState.run();
    }

    /** قائمة اختيار: كل صوت وجنبه ▶ للتجربة، والدوس على الاسم بيحفظ ويحدّث القناة. */
    /** أزرار المعاينة في الليستة المفتوحة، عشان نصّها يتحدّث مع الحالة. */
    private static final List<TextView> playButtons = new ArrayList<TextView>();

    private static void refreshPlayLabels() {
        for (TextView b : playButtons) {
            Object tag = b.getTag();
            b.setText(previewLabel(previewId, tag instanceof String ? (String) tag : null));
        }
    }

    public static void pick(final Activity activity, final TextView value, final Runnable onChanged) {
        playButtons.clear();
        final List<Sound> list = all(activity);
        final String saved = new Prefs(activity).getSuhoorSound();

        final android.widget.LinearLayout box = new android.widget.LinearLayout(activity);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        final android.app.AlertDialog dlg = new android.app.AlertDialog.Builder(activity)
                .setTitle("صوت المسحراتي")
                .setView(box)
                .setNegativeButton("إلغاء", null)
                .create();
        dlg.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                stopPreview();
                previewId = null;
                playButtons.clear();
            }
        });

        for (final Sound s : list) {
            android.widget.LinearLayout row = new android.widget.LinearLayout(activity);
            row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            int pad = (int) (12 * activity.getResources().getDisplayMetrics().density);
            row.setPadding(pad, pad / 2, pad, pad / 2);

            android.widget.TextView name = new android.widget.TextView(activity);
            name.setText(s.label + (s.id.equals(saved) ? "  ✓" : ""));
            name.setTextSize(16f);
            name.setTextColor(Ui.TEXT);
            name.setLayoutParams(new android.widget.LinearLayout.LayoutParams(
                    0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            name.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    new Prefs(activity).setSuhoorSound(s.id);
                    value.setText(s.label);
                    dlg.dismiss();
                    if (onChanged != null) onChanged.run();
                }
            });

            final android.widget.TextView play = new android.widget.TextView(activity);
            play.setText(previewLabel(previewId, s.id));
            play.setTextSize(13.5f);
            play.setTextColor(Ui.PRIMARY);
            play.setTypeface(play.getTypeface(), android.graphics.Typeface.BOLD);
            play.setPadding(pad, pad / 2, pad, pad / 2);
            playButtons.add(play);
            play.setTag(s.id);
            play.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    toggle(activity, s, new Runnable() {
                        @Override
                        public void run() {
                            refreshPlayLabels();
                        }
                    });
                }
            });

            row.addView(name);
            row.addView(play);
            box.addView(row);
        }
        dlg.show();
    }

    private static String read(Context context) {
        InputStream in = null;
        try {
            in = context.getAssets().open(ASSET);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            return bo.toString("UTF-8");
        } catch (Throwable e) {
            return null;
        } finally {
            if (in != null) try {
                in.close();
            } catch (Throwable ignored) {
            }
        }
    }
}
