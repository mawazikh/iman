package com.store.iman;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.hardware.GeomagneticField;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.util.AttributeSet;
import android.view.View;

/** بوصلة القبلة: قرص يدور مع اتجاه الجهاز، وسهم ثابت نحو الكعبة. */
public class QiblaCompassView extends View implements SensorEventListener {

    private static final int COLOR_PRIMARY = Ui.TEXT;
    private static final int COLOR_ACCENT = Ui.PRIMARY;
    private static final int COLOR_MUTED = Ui.MUTED;
    private static final int COLOR_DIAL = Ui.TEXT;

    private final Paint dialPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint needlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path needlePath = new Path();

    private SensorManager sensorManager;
    private Sensor rotationSensor;
    private Sensor accelSensor;
    private Sensor magSensor;

    private final float[] rotationMatrix = new float[9];
    private final float[] orientation = new float[3];
    private final float[] gravity = new float[3];
    private final float[] geomagnetic = new float[3];
    private boolean haveGravity = false;
    private boolean haveGeomagnetic = false;

    private float azimuth = 0f;      // الشمال الحقيقي بالدرجات
    private float qiblaBearing = 136f;
    private float declination = 0f;
    private double latitude = 30.0444;
    private double longitude = 31.2357;
    private boolean hasSensor = false;
    /** لما الاتجاه يبقى مضبوط على القبلة (فرق أقل من ٦ درجات) البوصلة بتنوّر. */
    private static final float ALIGN_TOLERANCE = 3f;
    private boolean aligned = false;
    private Runnable onAlignedChange;

    /** للاختبارات واللقطات: تثبيت زاوية الجهاز من غير حساس. */
    public void setAzimuth(float degrees) {
        azimuth = normalize(degrees);
        updateAligned();
        invalidate();
    }

    public boolean isAligned() {
        return aligned;
    }

    public void setOnAlignedChange(Runnable r) {
        onAlignedChange = r;
    }

    private void updateAligned() {
        boolean now = Math.abs(signedDelta(qiblaBearing - azimuth)) <= ALIGN_TOLERANCE;
        if (now != aligned) {
            aligned = now;
            if (onAlignedChange != null) onAlignedChange.run();
        }
    }

    /** أقصر فرق بين زاويتين (من -١٨٠ لـ١٨٠). */
    private static float signedDelta(float deg) {
        float d = (deg + 540f) % 360f - 180f;
        return d;
    }

    public QiblaCompassView(Context context) {
        super(context);
        init();
    }

    public QiblaCompassView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public QiblaCompassView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        dialPaint.setStyle(Paint.Style.STROKE);
        dialPaint.setStrokeWidth(dp(2f));
        dialPaint.setColor(COLOR_DIAL);

        tickPaint.setStyle(Paint.Style.STROKE);
        tickPaint.setStrokeWidth(dp(1.5f));
        tickPaint.setColor(COLOR_DIAL);

        needlePaint.setStyle(Paint.Style.FILL);
        needlePaint.setColor(COLOR_PRIMARY);

        textPaint.setColor(COLOR_MUTED);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(sp(13f));
    }

    /** يضبط الموقع الحالي ويحسب زاوية القبلة والانحراف المغناطيسي. */
    public void setLocation(double lat, double lon) {
        this.latitude = lat;
        this.longitude = lon;
        this.qiblaBearing = (float) Qibla.bearing(lat, lon);
        GeomagneticField field = new GeomagneticField((float) lat, (float) lon, 0f, System.currentTimeMillis());
        this.declination = field.getDeclination();
        updateAligned();
        invalidate();
    }

    public float getQiblaBearing() {
        return qiblaBearing;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        sensorManager = (SensorManager) getContext().getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager == null) return;
        rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        if (rotationSensor != null) {
            sensorManager.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_UI);
            hasSensor = true;
        } else {
            accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            magSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
            if (accelSensor != null && magSensor != null) {
                sensorManager.registerListener(this, accelSensor, SensorManager.SENSOR_DELAY_UI);
                sensorManager.registerListener(this, magSensor, SensorManager.SENSOR_DELAY_UI);
                hasSensor = true;
            }
        }
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
        hasSensor = false;
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_ROTATION_VECTOR) {
            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values);
            SensorManager.getOrientation(rotationMatrix, orientation);
            float az = (float) Math.toDegrees(orientation[0]);
            azimuth = normalize(az + declination);
            updateAligned();
            invalidate();
            return;
        }
        if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
            lowPass(event.values, gravity);
            haveGravity = true;
        } else if (event.sensor.getType() == Sensor.TYPE_MAGNETIC_FIELD) {
            lowPass(event.values, geomagnetic);
            haveGeomagnetic = true;
        }
        if (haveGravity && haveGeomagnetic) {
            float[] r = new float[9];
            float[] i = new float[9];
            if (SensorManager.getRotationMatrix(r, i, gravity, geomagnetic)) {
                SensorManager.getOrientation(r, orientation);
                float az = (float) Math.toDegrees(orientation[0]);
                azimuth = normalize(az + declination);
                updateAligned();
                invalidate();
            }
        }
    }

    private void lowPass(float[] input, float[] output) {
        final float alpha = 0.85f;
        for (int i = 0; i < 3 && i < input.length; i++) {
            output[i] = output[i] * alpha + input[i] * (1 - alpha);
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        // لا شيء
    }

    private static float normalize(float deg) {
        float d = deg % 360f;
        return d < 0 ? d + 360f : d;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        float w = getWidth();
        float h = getHeight();
        float cx = w / 2f;
        float cy = h / 2f;
        float radius = Math.min(w, h) / 2f - dp(26f);

        canvas.drawCircle(cx, cy, radius, dialPaint);

        // علامات القرص كل ١٥ درجة، مع أرقام كل ٩٠ درجة
        for (int deg = 0; deg < 360; deg += 15) {
            float screenAngle = deg - azimuth;
            float outer = radius;
            float inner = radius - (deg % 90 == 0 ? dp(12f) : dp(6f));
            float[] p1 = point(cx, cy, screenAngle, outer);
            float[] p2 = point(cx, cy, screenAngle, inner);
            tickPaint.setStrokeWidth(deg % 90 == 0 ? dp(2f) : dp(1f));
            canvas.drawLine(p1[0], p1[1], p2[0], p2[1], tickPaint);
        }

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(sp(11f));
        textPaint.setColor(COLOR_PRIMARY);
        drawLabel(canvas, cx, cy, radius - dp(22f), -azimuth, "شمال");
        textPaint.setColor(COLOR_MUTED);
        drawLabel(canvas, cx, cy, radius - dp(22f), 90 - azimuth, "شرق");
        drawLabel(canvas, cx, cy, radius - dp(22f), 180 - azimuth, "جنوب");
        drawLabel(canvas, cx, cy, radius - dp(22f), 270 - azimuth, "غرب");

        // سهم القبلة: بيضيء لما الاتجاه يبقى مضبوط
        float qa = qiblaBearing - azimuth;
        float[] tip = point(cx, cy, qa, radius - dp(14f));
        float[] left = point(cx, cy, qa - 90f, dp(9f));
        float[] right = point(cx, cy, qa + 90f, dp(9f));
        float[] tail = point(cx, cy, qa + 180f, dp(26f));

        needlePath.reset();
        needlePath.moveTo(tip[0], tip[1]);
        needlePath.lineTo(left[0], left[1]);
        needlePath.lineTo(tail[0], tail[1]);
        needlePath.lineTo(right[0], right[1]);
        needlePath.close();
        needlePaint.setColor(aligned ? COLOR_ACCENT : COLOR_PRIMARY);
        canvas.drawPath(needlePath, needlePaint);

        // الكعبة على القرص عند اتجاه القبلة: بتنوّر لما الاتجاه يبقى مضبوط.
        float[] kaaba = point(cx, cy, qa, radius - dp(30f));
        if (aligned) {
            RadialGradient glow = new RadialGradient(kaaba[0], kaaba[1], dp(40f),
                    new int[]{0x88FFD976, 0x33FFD976, 0x00FFD976},
                    new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
            needlePaint.setShader(glow);
            canvas.drawCircle(kaaba[0], kaaba[1], dp(40f), needlePaint);
            needlePaint.setShader(null);
        }
        drawKaabaAt(canvas, kaaba[0], kaaba[1], dp(26f));

        if (aligned) {
            // هالة حول الكعبة
            RadialGradient halo = new RadialGradient(cx, cy, dp(78f),
                    new int[]{0x66C9A227, 0x22C9A227, 0x00C9A227},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
            needlePaint.setShader(halo);
            canvas.drawCircle(cx, cy, dp(78f), needlePaint);
            needlePaint.setShader(null);

            // أشعة
            needlePaint.setStyle(Paint.Style.STROKE);
            needlePaint.setStrokeWidth(dp(2f));
            needlePaint.setColor(COLOR_ACCENT);
            for (int i = 0; i < 12; i++) {
                float a = i * 30f;
                float[] r1 = point(cx, cy, a, dp(40f));
                float[] r2 = point(cx, cy, a, dp(52f));
                canvas.drawLine(r1[0], r1[1], r2[0], r2[1], needlePaint);
            }
            needlePaint.setStyle(Paint.Style.FILL);
        }

        // نقطة نص البوصلة — الكعبة نفسها بقت على القرص عند اتجاه القبلة
        needlePaint.setColor(COLOR_MUTED);
        needlePaint.setAlpha(aligned ? 140 : 90);
        canvas.drawCircle(cx, cy, dp(3f), needlePaint);
        needlePaint.setAlpha(255);
    }

    /**
     * الكعبة: مجسّمة شوية — وجه أمامي، وش سقف مايل، كسوة سودا، حزام ذهبي بحلية،
     * وباب ذهبي. لما الاتجاه يبقى مضبوط الحزام والباب بيلمعوا أكتر.
     */
    private void drawKaaba(Canvas canvas, float cx, float cy) {
        drawKaabaAt(canvas, cx, cy, dp(46f));
    }

    /** نفس رسم الكعبة بأي مقاس — بيتستخدم في نص البوصلة وعلى القرص. */
    private void drawKaabaAt(Canvas canvas, float cx, float cy, float side) {
        float half = side / 2f;
        float left = cx - half;
        float top = cy - half * 0.86f;
        float right = left + side;
        float bottom = top + side * 0.92f;

        // وش السقف (مايل شوية) — بيدي إحساس إنها مجسّمة
        Path roof = new Path();
        roof.moveTo(left, top);
        roof.lineTo(left + side * 0.10f, top - side * 0.12f);
        roof.lineTo(right + side * 0.02f, top - side * 0.10f);
        roof.lineTo(right, top);
        roof.close();
        needlePaint.setColor(aligned ? 0xFF3A3A3A : 0xFF444444);
        canvas.drawPath(roof, needlePaint);

        // الوجه الأمامي (الكسوة)
        needlePaint.setColor(aligned ? 0xFF0B0B0B : 0xFF232323);
        canvas.drawRoundRect(left, top, right, bottom, dp(3f), dp(3f), needlePaint);

        // لمعة خفيفة على الحد الشمال للكسوة
        needlePaint.setColor(0x22FFFFFF);
        canvas.drawRect(left + side * 0.06f, top + dp(2f),
                left + side * 0.16f, bottom - dp(2f), needlePaint);

        // الحزام الذهبي (حلية الكسوة) + خط رفيع أفتح
        float bandTop = top + side * 0.26f;
        float bandBottom = bandTop + side * 0.11f;
        needlePaint.setColor(COLOR_ACCENT);
        needlePaint.setAlpha(aligned ? 255 : 170);
        canvas.drawRect(left, bandTop, right, bandBottom, needlePaint);
        needlePaint.setColor(0xFFFFE9A8);
        needlePaint.setAlpha(aligned ? 220 : 120);
        canvas.drawRect(left, bandTop + (bandBottom - bandTop) * 0.45f,
                right, bandTop + (bandBottom - bandTop) * 0.55f, needlePaint);
        needlePaint.setAlpha(255);

        // الباب الذهبي (على يمين الكعبة في الصورة) بإطار ولمعة
        float doorW = side * 0.20f;
        float doorH = side * 0.34f;
        float doorLeft = left + side * 0.60f;
        float doorTop = bandBottom + side * 0.10f;
        needlePaint.setColor(0xFFB08A2E);
        canvas.drawRect(doorLeft, doorTop, doorLeft + doorW, doorTop + doorH, needlePaint);
        needlePaint.setColor(0xFFFFD976);
        canvas.drawRect(doorLeft + doorW * 0.15f, doorTop + doorH * 0.10f,
                doorLeft + doorW * 0.85f, doorTop + doorH * 0.90f, needlePaint);
        needlePaint.setColor(0xFF8A6A1E);
        canvas.drawRect(doorLeft + doorW * 0.15f, doorTop + doorH * 0.46f,
                doorLeft + doorW * 0.85f, doorTop + doorH * 0.54f, needlePaint);

        // قاعدة رفيعة تحت الكعبة
        needlePaint.setColor(0xFF6B6B6B);
        canvas.drawRect(left - dp(2f), bottom, right + dp(2f), bottom + dp(2f), needlePaint);
    }

    private void drawLabel(Canvas canvas, float cx, float cy, float r, float angle, String text) {
        float[] p = point(cx, cy, angle, r);
        canvas.drawText(text, p[0], p[1] + sp(5f), textPaint);
    }

    private static float[] point(float cx, float cy, float angleDeg, float r) {
        double rad = Math.toRadians(angleDeg);
        return new float[]{(float) (cx + r * Math.sin(rad)), (float) (cy - r * Math.cos(rad))};
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    private float sp(float v) {
        return v * getResources().getDisplayMetrics().scaledDensity;
    }
}
