package com.store.iman;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.content.res.AssetManager;

import java.io.InputStream;
import java.util.TimeZone;

/**
 * شاشة وقت الأذان: ملء الشاشة، وبتظهر فوق القفل زي شاشة المنبه.
 * الصوت بيكمل لو المستخدم قفل الشاشة أو خرج من غير ما يدوس «إيقاف»،
 * والزرار الوحيد اللي بيوقف الصوت هو زرار «إيقاف» الكبير.
 */
public class AdhanAlertActivity extends Activity {

    public static final String EXTRA_KIND = "alert_kind";
    public static final String EXTRA_PRAYER = "alert_prayer";
    public static final String EXTRA_TIME = "alert_time";

    /** مجلد الخلفيات في assets. أول صورة فيه بتتستخدم، فتبديل الصورة من غير كود. */
    private static final String BACKDROP_DIR = "adhan_bg";

    private String kind = Notifications.KIND_ADHAN;
    private int prayer = PrayerTimes.FAJR;
    private long time;

    private boolean listening;
    private final BroadcastReceiver finishedReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            finish();
        }
    };

    public static Intent intent(Context context, String kind, int prayer, long time) {
        Intent i = new Intent(context, AdhanAlertActivity.class);
        i.putExtra(EXTRA_KIND, kind);
        i.putExtra(EXTRA_PRAYER, prayer);
        i.putExtra(EXTRA_TIME, time);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return i;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        readIntent(getIntent());
        try {
            AlarmLog.event(this, AlarmLog.alertId(kind, prayer, time), "شاشة التنبيه", "خلفية=" + backdropKey());
        } catch (Throwable ignored) {
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                    | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }

        setContentView(buildUi());
    }

    /** قراءة نوع التنبيه وصلاته ووقته من الـintent (بيتنادى من onCreate ومن onNewIntent). */
    private void readIntent(Intent in) {
        if (in != null) {
            kind = in.getStringExtra(EXTRA_KIND);
            if (kind == null) kind = Notifications.KIND_ADHAN;
            prayer = in.getIntExtra(EXTRA_PRAYER, PrayerTimes.FAJR);
            time = in.getLongExtra(EXTRA_TIME, System.currentTimeMillis());
        }
        if (prayer < 0 || prayer >= PrayerTimes.NAMES.length) prayer = PrayerTimes.FAJR;
    }

    /**
     * تنبيه تاني بيوصل والشاشة مفتوحة: الأكتيفيتي singleTop + CLEAR_TOP، فبيتعاد استخدامها
     * بنفس الـinstance — من غير الميثود دي كانت بتفضل على صورة وصلاة التنبيه الأول.
     */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        readIntent(intent);
        setContentView(buildUi());
    }

    /** قفل الشاشة (زرار الباور) وقت الأذان = إيقاف الأذان. */
    private final BroadcastReceiver screenOffReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || !Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) return;
            AlarmLog.note(context, "الأذان اتوقف من زرار الباور (الشاشة اتقفلت)");
            AlertService.stop(context);
            Notifications.cancel(context, kind);
            finish();
        }
    };

    @Override
    protected void onResume() {
        super.onResume();
        try {
            IntentFilter off = new IntentFilter(Intent.ACTION_SCREEN_OFF);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(screenOffReceiver, off, Context.RECEIVER_NOT_EXPORTED);
            } else {
                registerReceiver(screenOffReceiver, off);
            }
        } catch (Throwable ignored) {
        }
        if (!listening) {
            IntentFilter filter = new IntentFilter(AlertService.ACTION_FINISHED);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(finishedReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                registerReceiver(finishedReceiver, filter);
            }
            listening = true;
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        try {
            unregisterReceiver(screenOffReceiver);
        } catch (Throwable ignored) {
        }
        if (listening) {
            try {
                unregisterReceiver(finishedReceiver);
            } catch (Throwable ignored) {
            }
            listening = false;
        }
    }

    /** الرجوع أو الخروج من الشاشة مابيوقفش الصوت، الصوت بيكمل لحد آخره. */
    @Override
    public void onBackPressed() {
        finish();
    }

    /**
     * زراير الصوت وقت الأذان بتسكّته ومابتغيّرش مستوى الصوت.
     * بنستهلك الحدث (return true) فالنظام مابيعدّلش مستوى أي مسار،
     * وبنوقف بنفس مسار زرار «إيقاف» عشان الشاشة تتقفل والإشعار يتمسح.
     */
    @Override
    public boolean dispatchKeyEvent(android.view.KeyEvent event) {
        if (event == null) return super.dispatchKeyEvent(event);
        int code = event.getKeyCode();
        if (code == android.view.KeyEvent.KEYCODE_VOLUME_UP
                || code == android.view.KeyEvent.KEYCODE_VOLUME_DOWN) {
            if (event.getAction() == android.view.KeyEvent.ACTION_DOWN) {
                String which = code == android.view.KeyEvent.KEYCODE_VOLUME_UP ? "أعلى" : "أوطى";
                AlarmLog.note(this, "الأذان اتوقف من زرار الصوت (" + which + ")");
                stopEverything();
            }
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    // ---- مواصفات الموكاب النهائية: 1080x2400، والمقاسات بتتحوّل بنسبة عرض الشاشة ----
    private static final float REF_W = 1080f, REF_H = 2400f;
    private static final float NAME_TOP = 100f, TIME_TOP = 340f;
    private static final float BTN_TOP = 1150f;
    private static final float NAME_PX = 168f, TIME_PX = 104f, IQAMA_PX = 118f;
    /** اسم الصلاة في الإقامة تحت الزرار (مش فوقه) — تحت حد الزرار بمسافة، وبعيد عن الهلال. */
    private static final float IQAMA_NAME_PX = 66f, IQAMA_NAME_TOP = 760f;
    private static final float BTN_W = 420f, BTN_H = 150f, BTN_LABEL_PX = 56f, RING = 4f;

    /**
     * نطاق الهلال في كل خلفية كنسبة من ارتفاع الصورة — مقيس من الملفات نفسها
     * (مكوّن ساطع متصل مساحته ≥ ٦٤٠ بكسل، مش نجوم ولا وهج الأفق).
     * الخلفيات اللي مش مذكورة مفيهاش هلال (سما نهار أو وهج أفق).
     */
    private static final java.util.HashMap<String, float[]> MOON_BAND = new java.util.HashMap<String, float[]>();
    static {
        // القياس على ١/٤ المقاس بمقارنة كل بكسل بمتوسط جيرانه (BoxBlur 6)، فبيطلّع الهلال
        // حتى وهو خافت زي المغرب. اللي مالوش هلال (ظهر/عصر/شروق) مش في الجدول.
        MOON_BAND.put("bg_fajr", new float[]{0.256f, 0.314f});
        MOON_BAND.put("bg_isha", new float[]{0.256f, 0.316f});
        MOON_BAND.put("bg_maghrib", new float[]{0.264f, 0.314f});
        MOON_BAND.put("bg_suhoor", new float[]{0.158f, 0.221f});
        // الظهر والعصر والشروق: مفيش هلال في الصورة، بس بنسجّل نفس نطاق هلال الفجر عشان
        // بلوك الكتابة يقف في نفس المكان بالظبط وميقفزش لما يقلّب بين الشاشات.
        MOON_BAND.put("bg_dhuhr", new float[]{0.256f, 0.314f});
        MOON_BAND.put("bg_asr", new float[]{0.256f, 0.314f});
        MOON_BAND.put("bg_sunrise", new float[]{0.256f, 0.314f});
    }
    private static final int CREAM = 0xFFF5F1E6;
    private static final int GOLD = 0xFFC9A227;
    private static final int DARK_GREEN = 0xFF1F4B3F;

    private FrameLayout stage;
    /** الخلفية المرسومة فعلاً — بنحتاج مقاسها عشان نحسب موضع الهلال على الشاشة. */
    private Bitmap backdropBitmap;

    private static final java.util.HashMap<String, Typeface> FONT_CACHE = new java.util.HashMap<String, Typeface>();

    private Typeface font(String asset, int weight) {
        String key = asset + "#" + weight;
        Typeface hit = FONT_CACHE.get(key);
        if (hit != null) return hit;
        Typeface built = loadFont(asset, weight);
        FONT_CACHE.put(key, built);
        return built;
    }

    private Typeface loadFont(String asset, int weight) {
        // الملفات ستاتيك بالأوزان المطلوبة (Bold 700 / SemiBold 600)، فمفيش variation settings.
        try {
            return Typeface.createFromAsset(getAssets(), asset);
        } catch (Throwable t) {
            return Typeface.DEFAULT;
        }
    }

    /** ألوان الشاشة من صورتِها: الاسم، الوقت/الحلقة، تعبئة الزرار، لون الكلام، لون السكريم. */
    private int[] palette() {
        switch (backdropKey()) {
            case "bg_fajr":    return new int[]{0xFFDBE1F0, 0xFFB38673, 0xFFEEF1F6, 0xFF132753, 0xFF070D15};
            // وقت الشروق: #FFDDBA بنفس درجة لون الصورة (تفتيح مش لون جديد) عشان يوصل 4.5:1 على سماها.
            // الحلقة بتفضل #F8C28C الأصلية عشان تبان على التعبئة الكريمية.
            case "bg_sunrise": return new int[]{0xFFF7F1EB, 0xFFFFDDBA, 0xFFF6F2EE, 0xFF4A321C, 0xFF0A0F12, 0xFFF8C28C};
            // وقت الظهر: #E9AE81 بنفس درجة لون الصورة، والحلقة الأصلية #D7A077.
            case "bg_dhuhr":   return new int[]{0xFFDBE7F0, 0xFFE9AE81, 0xFFEEF3F6, 0xFF133853, 0xFF060F16, 0xFFD7A077};
            case "bg_asr":     return new int[]{0xFFF0EEDB, 0xFFF4AD4D, 0xFFF6F5EE, 0xFF534B13, 0xFF080F14};
            case "bg_maghrib": return new int[]{0xFFF0DBDF, 0xFFF26937, 0xFFF6EEF0, 0xFF4B1B25, 0xFF0B0A12};
            case "bg_isha":    return new int[]{0xFFDBE5F0, 0xFFF19E41, 0xFFEEF2F6, 0xFF133053, 0xFF060C16};
            default:           return new int[]{0xFFDDDBF0, 0xFFC27134, 0xFFEFEEF6, 0xFF1A1353, 0xFF070D15};
        }
    }

    private static int withAlpha(int rgb, int alpha255) {
        return (alpha255 << 24) | (rgb & 0x00FFFFFF);
    }

    private float scale() {
        int w = getResources().getDisplayMetrics().widthPixels;
        return w <= 0 ? 1f : w / REF_W;
    }

    /** يحطّ عنصر على بُعد نسبي من أعلى الشاشة، في النص أفقيًا. */
    private void place(View v, float topPx) {
        if (v == null || stage == null || stage.getHeight() <= 0) return;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) v.getLayoutParams();
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.topMargin = Math.round(topPx / REF_H * stage.getHeight());
        v.setLayoutParams(lp);
    }

    private View buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF070D15);

        Bitmap backdrop = loadBackdrop();
        backdropBitmap = backdrop;
        if (backdrop != null) {
            ImageView image = new ImageView(this);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setImageBitmap(backdrop);
            root.addView(image, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            root.addView(new AdhanBackdrop(this), new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        final float s = scale();
        final int[] pal = palette();
        final int base = pal[4];

        // سكريم الموكاب: تعتيم شعاعي بيضاوي ورا بلوك النص + تدرّج رأسي، الاتنين بكامل الشاشة.
        View radial = new View(this);
        radial.setBackground(new android.graphics.drawable.Drawable() {
            private final android.graphics.Paint paint =
                    new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

            @Override
            public void draw(android.graphics.Canvas canvas) {
                float w = getBounds().width(), h = getBounds().height();
                if (w <= 0 || h <= 0) return;
                float rx = 0.62f * w, ry = 0.27f * h;
                int save = canvas.save();
                canvas.scale(1f, ry / rx, w / 2f, 0.20f * h);
                paint.setShader(new android.graphics.RadialGradient(
                        w / 2f, 0.20f * h, rx,
                        new int[]{withAlpha(base, 0x9E), withAlpha(base, 0x57), withAlpha(base, 0x00)},
                        new float[]{0.0f, 0.58f, 1.0f},
                        android.graphics.Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, w, h * 2f, paint);
                canvas.restoreToCount(save);
            }

            @Override public void setAlpha(int alpha) { }
            @Override public void setColorFilter(android.graphics.ColorFilter cf) { }
            @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
        });
        root.addView(radial, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View vertical = new View(this);
        vertical.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{withAlpha(base, 0x75), withAlpha(base, 0x57), withAlpha(base, 0x1F),
                        withAlpha(base, 0x0F), withAlpha(base, 0x33), withAlpha(base, 0x85),
                        withAlpha(base, 0xA8)}));
        root.addView(vertical, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        stage = new FrameLayout(this);
        root.addView(stage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView name = new TextView(this);
        name.setText(bigTitle());
        name.setGravity(Gravity.CENTER);
        name.setTextColor(pal[0]);
        name.setTypeface(font("fonts/NotoNaskhArabic-Bold.ttf", 700));
        boolean iqama = Notifications.KIND_IQAMA.equals(kind);
        name.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, (iqama ? IQAMA_PX : NAME_PX) * s);
        if (iqama) name.setMaxLines(1);
        name.setIncludeFontPadding(false);
        name.setShadowLayer(18f * s, 0f, 3.3f * s, 0x9E000000);
        stage.addView(name, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView when = new TextView(this);
        when.setText(Text.time(time, TimeZone.getDefault()));
        when.setGravity(Gravity.CENTER);
        when.setTextColor(pal[1]);
        when.setTypeface(font("fonts/NotoSansArabic-SemiBold.ttf", 600));
        when.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, TIME_PX * s);
        when.setIncludeFontPadding(false);
        when.setShadowLayer(10f * s, 0f, 2f * s, 0xEB000000);
        // شاشة الإقامة: «قد قامت الصلاة» فوق، واسم الصلاة بخط صغير تحت الهلال. مفيش وقت.
        if (iqama) {
            when.setText(PrayerTimes.NAMES[prayer]);
            when.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, IQAMA_NAME_PX * s);
            when.setMaxLines(1);
        }
        stage.addView(when, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView stop = new TextView(this);
        stop.setText("إيقاف");
        stop.setGravity(Gravity.CENTER);
        stop.setTextColor(pal[3]);
        stop.setTypeface(font("fonts/NotoSansArabic-Bold.ttf", 700));
        stop.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, BTN_LABEL_PX * s);
        stop.setIncludeFontPadding(false);
        android.graphics.drawable.GradientDrawable pill = new android.graphics.drawable.GradientDrawable();
        pill.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        pill.setColor(pal[2]);
        pill.setCornerRadius((BTN_H / 2f + RING) * s);
        pill.setStroke(Math.max(1, Math.round(RING * s)), pal.length > 5 ? pal[5] : pal[1]);
        stop.setBackground(pill);
        stop.setClickable(true);
        stop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stopEverything();
            }
        });
        stage.addView(stop, new FrameLayout.LayoutParams(
                Math.round((BTN_W + 2 * RING) * s), Math.round((BTN_H + 2 * RING) * s)));

        stage.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int orr, int ob) {
                // الإقامة: الهلال بيقعد بين العنوان واسم الصلاة بالتصميم، فاللي بيتزحّ عن الهلال
                // هو العنوان لوحده — اسم الصلاة والزرار ثابتين، فالترتيب بيفضل واحد في الخمسة.
                float shift = iqama
                        ? moonShiftPx(stage.getChildAt(0), stage.getChildAt(0), NAME_TOP, s)
                        : moonShiftPx(stage.getChildAt(0), stage.getChildAt(1), TIME_TOP, s);
                float backToRef = stage.getHeight() <= 0 ? 0f : REF_H / stage.getHeight();
                place(stage.getChildAt(0), NAME_TOP + shift * backToRef);
                // الأذان: الوقت بيتزح مع العنوان كبلوك واحد. الإقامة: اسم الصلاة ثابت فوق الزرار.
                place(stage.getChildAt(1), iqama ? IQAMA_NAME_TOP : TIME_TOP + shift * backToRef);
                place(stage.getChildAt(2), BTN_TOP);
            }
        });
        return root;
    }

    private String bigTitle() {
        if (Notifications.KIND_IQAMA.equals(kind)) return "قد قامت الصلاة";
        if (Notifications.KIND_SUNRISE.equals(kind)) return "الشروق";
        if (Notifications.KIND_SUHOOR.equals(kind)) return "السحور";
        return PrayerTimes.NAMES[prayer];
    }

    private int accent() {
        if (Notifications.KIND_IQAMA.equals(kind)) return 0xFF1E5AA8;
        if (Notifications.KIND_SUNRISE.equals(kind)) return 0xFFB4691F;
        if (Notifications.KIND_SUHOOR.equals(kind)) return 0xFF6A3FA0;
        return 0xFF0E7C66;
    }

    /** يوقف الصوت ويمسح الإشعار، وبعدها الشاشة تتقفل. */
    private void stopEverything() {
        AlertService.stop(this);
        Notifications.cancel(this, kind);
        finish();
    }

    /**
     * خلفية الحدث نفسه: السحور، الشروق، أو صلاة بعينها.
     * الاختيار بالمعرّف (kind + prayer)، مش بالوقت المعروض ولا بترتيب الملفات.
     */
    /** نفس المفتاح من غير نسخة شاشة — بيستخدمه كمان الإشعار العادي. */
    public static String backdropKeyFor(String kind, int prayer) {
        if (Notifications.KIND_SUHOOR.equals(kind)) return "bg_suhoor";
        if (Notifications.KIND_SUNRISE.equals(kind) || prayer == PrayerTimes.SUNRISE) return "bg_sunrise";
        switch (prayer) {
            case PrayerTimes.DHUHR: return "bg_dhuhr";
            case PrayerTimes.ASR: return "bg_asr";
            case PrayerTimes.MAGHRIB: return "bg_maghrib";
            case PrayerTimes.ISHA: return "bg_isha";
            case PrayerTimes.FAJR:
            default: return "bg_fajr";
        }
    }

    String backdropKey() {
        return backdropKeyFor(kind, prayer);
    }

    /**
     * إزاحة بلوك (الاسم + الوقت) بالبكسل عشان مايقعش على الهلال.
     * بنحوّل نطاق الهلال من إحداثيات الصورة لإحداثيات الشاشة بنفس تحويل CENTER_CROP
     * اللي بيستخدمه الـImageView (الصورة بتتقصّ من فوق وتحت بالتساوي).
     * لو فيه مساحة فوق الهلال بنطلع لفوق، ولو مفيش بننزل تحت الهلال.
     */
    private float moonShiftPx(android.view.View nameV, android.view.View whenV, float whenTopRef, float s) {
        try {
            float[] band = MOON_BAND.get(backdropKey());
            if (band == null || backdropBitmap == null) return 0f;
            float vw = stage.getWidth(), vh = stage.getHeight();
            if (vw <= 0 || vh <= 0) return 0f;
            float k = Math.max(vw / backdropBitmap.getWidth(), vh / backdropBitmap.getHeight());
            float drawnH = backdropBitmap.getHeight() * k;
            float crop = (drawnH - vh) / 2f;
            float moonTop = band[0] * drawnH - crop;
            float moonBottom = band[1] * drawnH - crop;
            float nameTop = NAME_TOP / REF_H * vh;
            float whenTop = whenTopRef / REF_H * vh;
            float blockBottom = whenTop + whenV.getMeasuredHeight();
            float margin = 22f * s;
            if (blockBottom <= moonTop - margin) return 0f;
            float up = blockBottom - (moonTop - margin);
            if (nameTop - up >= 16f * s) return -up;
            return (moonBottom + margin) - nameTop;
        } catch (Throwable t) {
            return 0f;
        }
    }

    /** خلفية الحدث، وبعدها الاحتياطي، وبعدها null (يرسم التدرّج البرمجي). */
    // ٢٤ ميجا سقف: صور الخلفيات كبيرة (١٠٨٠×٢٤٠٠ ≈ ١٠ ميجا للصورة)، والكاش المفتوح
    // كان بيكبّر ذاكرة التطبيق مع كل صلاة تتفتح.
    private static final LruCache<String, Bitmap> BACKDROP_CACHE =
            new LruCache<String, Bitmap>(24 * 1024 * 1024) {
                @Override
                protected int sizeOf(String key, Bitmap value) {
                    return value == null ? 0 : value.getByteCount();
                }
            };

    private Bitmap loadBackdrop() {
        Bitmap hit = BACKDROP_CACHE.get(backdropKey());
        if (hit != null) return hit;
        Bitmap loaded = loadBackdropFromAssets();
        if (loaded != null) BACKDROP_CACHE.put(backdropKey(), loaded);
        return loaded;
    }

    private Bitmap loadBackdropFromAssets() {
        String[] tries = new String[]{backdropKey() + ".webp", "adhan_night.png"};
        int maxSide = Math.max(screenWidthPx(), screenHeightPx());
        for (String name : tries) {
            Bitmap bmp = decodeScaled(getAssets(), name, maxSide);
            if (bmp != null) return bmp;
        }
        return null;
    }

    private int screenWidthPx() {
        try {
            return getResources().getDisplayMetrics().widthPixels;
        } catch (Throwable t) {
            return 1080;
        }
    }

    private int screenHeightPx() {
        try {
            return getResources().getDisplayMetrics().heightPixels;
        } catch (Throwable t) {
            return 2400;
        }
    }

    /** فك الصورة بحجم قريب من الشاشة بدل الحجم الكامل — ذاكرة أقل ٢–٣×. */
    static Bitmap decodeScaled(AssetManager am, String file, int maxSide) {
        BitmapFactory.Options probe = new BitmapFactory.Options();
        probe.inJustDecodeBounds = true;
        try (InputStream in = am.open(BACKDROP_DIR + "/" + file)) {
            BitmapFactory.decodeStream(in, null, probe);
        } catch (Throwable t) {
            return null;
        }
        int sample = 1;
        while (probe.outWidth / (sample * 2) >= maxSide || probe.outHeight / (sample * 2) >= maxSide) {
            sample *= 2;
        }
        BitmapFactory.Options opt = new BitmapFactory.Options();
        opt.inSampleSize = sample;
        try (InputStream in = am.open(BACKDROP_DIR + "/" + file)) {
            return BitmapFactory.decodeStream(in, null, opt);
        } catch (Throwable t) {
            return null;
        }
    }
}
