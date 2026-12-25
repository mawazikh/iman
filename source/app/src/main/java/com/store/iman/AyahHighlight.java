package com.store.iman;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * تظليل الآية — مكوّن واحد للشاشتين: شاشة القراءة وشاشة التفسير.
 *
 * القواعد (متّفق عليها مع المالك):
 * - تعبئة بس، من غير أي إطار ومن غير توسيع للمستطيل.
 * - بيتـرسم تحت صورة الصفحة، فالحبر بيفضل غامق ومايبهتش.
 * - المستطيلات من ملف مربعات الآيات، ومقصوصة على حدود الحبر الفعلي (مايطلعش على الزخرفة).
 * - دايرة رقم الآية جزء من التظليل، وآية على أكتر من سطر = مسار واحد متصل (بلوك واحد).
 */
public class AyahHighlight extends View {

    /** نفس لون شاشة القراءة. */
    public static final int FILL = 0x3364C8AA;
    private static final float FEATHER_DP = 3f;

    private static JSONObject sRects, sMarks;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix map = new Matrix();
    private final Path path = new Path();      // بنسب الصفحة (0..1)
    private final Path drawn = new Path();

    private Bitmap pageBmp;
    private int pageNo;
    private float ox, oy, iw, ih;              // مكان الصفحة داخل الـView
    private int[] lines;                       // احتياطي: أرقام السطور من شبكة الـ15
    private boolean hasPath;

    public AyahHighlight(Context c) {
        super(c);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(FILL);
        halo.setStyle(Paint.Style.STROKE);
        halo.setStrokeJoin(Paint.Join.ROUND);
        halo.setStrokeWidth(2f * FEATHER_DP * c.getResources().getDisplayMetrics().density);
        halo.setColor(((FILL >>> 24) * 35 / 100) << 24 | (FILL & 0x00FFFFFF));
        setClickable(false);
    }

    /** مكان الصفحة المرسومة داخل الـView (للشاشة اللي بتقص الصفحة). */
    public void setPageBox(float ox, float oy, float iw, float ih) {
        this.ox = ox; this.oy = oy; this.iw = iw; this.ih = ih;
        invalidate();
    }

    /** صورة الصفحة: منها بيتحسب حدود الحبر ومكان دايرة رقم الآية. */
    public void setPage(Bitmap bmp, int pageNo) {
        this.pageBmp = bmp;
        this.pageNo = pageNo;
    }

    /** الآية المختارة: المستطيلات بتيجي من الملفات زي شاشة القراءة. */
    public void setAyah(int surah, int ayah) {
        lines = null;
        buildFromData(surah, ayah);
        invalidate();
    }

    /** مستطيلات جاهزة (نتيجة بحث عن كلمة مثلاً). */
    public void setRects(float[][] rects) {
        lines = null;
        path.reset();
        hasPath = false;
        for (float[] r : rects) {
            Path one = new Path();
            one.addRect(r[0], r[1], r[2], r[3], Path.Direction.CW);
            if (path.isEmpty()) path.set(one); else path.op(one, Path.Op.UNION);
        }
        hasPath = !path.isEmpty();
        invalidate();
    }

    /** احتياطي أخير: أرقام السطور من شبكة الـ15 سطر. */
    public void setLines(int[] ls) {
        lines = ls;
        path.reset();
        hasPath = false;
        invalidate();
    }

    public void clear() {
        lines = null;
        path.reset();
        hasPath = false;
        invalidate();
    }

    // ===== الحساب =====

    private void buildFromData(int surah, int ayah) {
        path.reset();
        hasPath = false;
        if (pageBmp == null || pageNo <= 0) return;
        JSONObject rects = rectsJson();
        JSONObject pg = rects == null ? null : rects.optJSONObject(String.valueOf(pageNo));
        JSONArray arr = pg == null ? null : pg.optJSONArray(surah + ":" + ayah);
        if (arr == null) return;
        float[][] tmp = new float[arr.length()][];
        int n = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONArray r = arr.optJSONArray(i);
            if (r == null || r.length() < 4) continue;
            tmp[n++] = new float[]{(float) r.optDouble(0), (float) r.optDouble(1),
                    (float) r.optDouble(2), (float) r.optDouble(3)};
        }
        float[][] rs = new float[n][];
        for (int i = 0; i < n; i++) rs[i] = clipToInk(tmp[i]);
        // الآية اللي على أكتر من سطر تبقى بلوك واحد متصل: جسر في الفراغ بين السطرين،
        // بعرض تقاطع الشرطين بس — فالفراغ بين السطور هو اللي بيتلوّن، ومستحيل
        // الجسر يوصل لكلمة في آية تانية ولا يخرج عن الإطار.
        rs = withBridges(rs, pageBmp);
        // كل مستطيلات الآية بتتظلل: الآية اللي على أكتر من سطر ليها مستطيل لكل سطر،
        // وكانت mainGroup بتحتفظ بالمجموعة المتصلة اللي فيها أوسع مستطيل بس،
        // فسطور الآية التانية كانت بتضيع من التظليل.
        rs = withMedallion(rs);
        for (float[] r : rs) {
            Path one = new Path();
            one.addRect(r[0], r[1], r[2], r[3], Path.Direction.CW);
            if (path.isEmpty()) path.set(one); else path.op(one, Path.Op.UNION);
        }
        hasPath = !path.isEmpty();
    }

    /**
     * جسور بين شرايط نفس الآية — بشرط إن الجسر يبقى في فراغ نضيف فعلاً:
     * بنقيس الشريط الأفقي اللي الجسر هيمشي فيه (من أول الشريطين لآخرهما) ونتأكد
     * إن مفيش ولا بكسل حبر في أي صف من صفوفه، ونبعد عن أي حبر بصفين على الأقل.
     * لو مفيش فراغ نضيف، مفيش جسر — الكلمات أهم من الشكل.
     */
    static float[][] withBridges(float[][] rs, android.graphics.Bitmap page) {
        if (rs == null || rs.length < 2 || page == null) return rs;
        int W = page.getWidth(), H = page.getHeight();
        java.util.List<float[]> out = new java.util.ArrayList<float[]>();
        for (float[] r : rs) out.add(r);
        float[][] sorted = rs.clone();
        java.util.Arrays.sort(sorted, new java.util.Comparator<float[]>() {
            public int compare(float[] a, float[] b) {
                return Float.compare(a[1], b[1]);
            }
        });
        for (int i = 0; i + 1 < sorted.length; i++) {
            float[] a = sorted[i], b = sorted[i + 1];
            int rowTop = (int) Math.ceil(a[3] * H);
            int rowBot = (int) Math.floor(b[1] * H);
            if (rowBot - rowTop < 3) continue;                  // مفيش فراغ أصلًا
            if (rowBot - rowTop > (int) (0.030f * H)) continue;  // مش سطرين متتاليين
            int x0 = Math.round(Math.min(a[0], b[0]) * W);
            int x1 = Math.round(Math.max(a[2], b[2]) * W);
            if (x1 - x0 < 8) continue;
            int w = x1 - x0 + 1;
            int h = rowBot - rowTop;
            int[] px = new int[w * h];
            try {
                page.getPixels(px, 0, w, x0, rowTop, w, h);
            } catch (Throwable t) {
                continue;
            }
            int paper = px[0];
            int bestS = -1, bestE = -1, s0 = -1;
            for (int y = 0; y < h; y++) {
                boolean clean = true;
                for (int x = 0; x < w; x++) {
                    if (ink(px[y * w + x], paper)) { clean = false; break; }
                }
                if (clean) {
                    if (s0 < 0) s0 = y;
                    if (bestS < 0 || (y - s0) > (bestE - bestS)) { bestS = s0; bestE = y; }
                } else {
                    s0 = -1;
                }
            }
            if (bestS < 0) continue;
            int yA = rowTop + bestS + 2;          // صفين بعيد عن أي حبر
            int yB = rowTop + bestE - 1;
            if (yB - yA < 1) continue;
            out.add(new float[]{x0 / (float) W, yA / (float) H, (x1 + 1) / (float) W, yB / (float) H});
        }
        return out.toArray(new float[0][]);
    }

    private JSONObject rectsJson() {
        if (sRects == null) sRects = asset("mushaf_ayah_rects.json");
        return sRects;
    }

    private JSONObject marksJson() {
        if (sMarks == null) sMarks = asset("mushaf_marks_pages.json");
        return sMarks;
    }

    private JSONObject asset(String name) {
        try {
            InputStream in = getContext().getAssets().open(name);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int k;
            while ((k = in.read(b)) > 0) bo.write(b, 0, k);
            in.close();
            return new JSONObject(bo.toString("UTF-8"));
        } catch (Exception e) {
            return null;
        }
    }

    /** المستطيل في الملف بعرض عمود النص: بنقصه على أول وآخر حبر في سطره. */
    private float[] clipToInk(float[] r) {
        if (pageBmp == null || r[2] <= r[0] || r[3] <= r[1]) return r;
        int W = pageBmp.getWidth(), H = pageBmp.getHeight();
        int y0 = Math.max(0, (int) ((r[1] + (r[3] - r[1]) * 0.18f) * H));
        int y1 = Math.min(H - 1, (int) ((r[3] - (r[3] - r[1]) * 0.18f) * H));
        int x0 = Math.max(0, (int) (r[0] * W));
        int x1 = Math.min(W - 1, (int) (r[2] * W));
        int w = x1 - x0 + 1, h = y1 - y0 + 1;
        if (w <= 0 || h <= 0) return r;
        int[] px = new int[w * h];
        try {
            pageBmp.getPixels(px, 0, w, x0, y0, w, h);
        } catch (Throwable t) {
            return r;
        }
        int first = -1, last = -1;
        for (int cx = 0; cx < w; cx++) {
            int cnt = 0;
            for (int cy = 0; cy < h; cy += 2) {
                if (((px[cy * w + cx] >>> 24) > 60) && (++cnt) >= 2) break;
            }
            if (cnt >= 2) {
                if (first < 0) first = cx;
                last = cx;
            }
        }
        if (first < 0 || last <= first) return r;
        float pad = 3f;
        float nl = Math.max(r[0], (x0 + first - pad) / (float) W);
        float nr = Math.min(r[2], (x0 + last + 1 + pad) / (float) W);
        if (nr <= nl) return r;
        return new float[]{nl, r[1], nr, r[3]};
    }

    /** بناخد المجموعة المتصلة اللي فيها أوسع مستطيل، والباقي بقايا سطر تاني. */
    private float[][] mainGroup(float[][] rs) {
        if (rs.length < 2) return rs;
        int H = pageBmp == null ? 2609 : pageBmp.getHeight();
        float tol = 6f / H;
        int widest = 0;
        for (int i = 1; i < rs.length; i++) {
            if (rs[i][2] - rs[i][0] > rs[widest][2] - rs[widest][0]) widest = i;
        }
        boolean[] keep = new boolean[rs.length];
        keep[widest] = true;
        float top = rs[widest][1], bot = rs[widest][3];
        boolean grew = true;
        while (grew) {
            grew = false;
            for (int i = 0; i < rs.length; i++) {
                if (keep[i]) continue;
                if (rs[i][1] <= bot + tol && rs[i][3] >= top - tol) {
                    keep[i] = true;
                    top = Math.min(top, rs[i][1]);
                    bot = Math.max(bot, rs[i][3]);
                    grew = true;
                }
            }
        }
        int n = 0;
        for (boolean k : keep) if (k) n++;
        float[][] out = new float[n][];
        for (int i = 0, j = 0; i < rs.length; i++) if (keep[i]) out[j++] = rs[i];
        return out;
    }

    /** دايرة رقم الآية جزء من التظليل: «من أول الكلام لآخر الدايرة». */
    private float[][] withMedallion(float[][] rs) {
        // مفيش أي تمديد للمستطيل عشان دايرة رقم الآية: الدايرة في الصفحة دي
        // (٧٧، ٤:١) بتبدأ عند ٨٠٩ والآية نفسها بتبدأ من ٨٠٢، يعني هي جوّه المستطيل
        // أصلًا. التمديد اللي كان بيحصل (لحد ٧٥٦) كان بيدخل على آخر حبر في «وَآتُوا»
        // اللي في الآية اللي بعدها. المستطيل بقى حدوده من الملف زي ما هي بالحرف.
        return rs;
    }

    /** البكسلة حبر لو لونها بعيد عن لون الورق. */
    private static boolean ink(int p, int paper) {
        int dr = Math.abs(((p >> 16) & 0xff) - ((paper >> 16) & 0xff));
        int dg = Math.abs(((p >> 8) & 0xff) - ((paper >> 8) & 0xff));
        int db = Math.abs((p & 0xff) - (paper & 0xff));
        return Math.max(dr, Math.max(dg, db)) > 60;
    }

    /** حدود الدايرة حوالين نقطة العلامة، ولو المنطقة زخرفة (حبر كتير) مفيش دايرة. */
    private float[] medalBox(float fx, float fy) {
        int W = pageBmp.getWidth(), H = pageBmp.getHeight();
        int cx = Math.round(fx * W), cy = Math.round(fy * H);
        int px0 = Math.max(0, cx - 46), py0 = Math.max(0, cy + 1);
        int px1 = Math.min(W - 1, cx + 66), py1 = Math.min(H - 1, cy + 80);
        int w = px1 - px0 + 1, h = py1 - py0 + 1;
        if (w <= 8 || h <= 8) return null;
        int[] px = new int[w * h];
        try {
            pageBmp.getPixels(px, 0, w, px0, py0, w, h);
        } catch (Throwable t) {
            return null;
        }
        // الحبر بيتقاس بفرقه عن لون الورق، مش بقناة الشفافية: صفحة المصحف
        // لون واحد، والـalpha مش موجود أصلًا في الصورة اللي بتترسم (RGB_565).
        int paper = px[0];
        int[] hist = new int[4096];
        for (int i = 0; i < px.length; i += 3) {
            int q = px[i];
            hist[(((q >> 20) & 0xF) << 8) | (((q >> 12) & 0xF) << 4) | ((q >> 4) & 0xF)]++;
        }
        int best = 0, bi = 0;
        for (int i = 0; i < hist.length; i++) if (hist[i] > best) { best = hist[i]; bi = i; }
        paper = 0xFF000000 | ((((bi >> 8) & 0xF) * 17) << 16)
                | ((((bi >> 4) & 0xF) * 17) << 8) | ((bi & 0xF) * 17);
        int inked = 0, ix0 = w, iy0 = h, ix1 = -1, iy1 = -1;
        for (int yy = 0; yy < h; yy++) {
            for (int xx = 0; xx < w; xx++) {
                if (ink(px[yy * w + xx], paper)) {
                    inked++;
                    if (xx < ix0) ix0 = xx;
                    if (xx > ix1) ix1 = xx;
                    if (yy < iy0) iy0 = yy;
                    if (yy > iy1) iy1 = yy;
                }
            }
        }
        if (inked == 0 || ix1 < ix0 || iy1 < iy0) return null;
        if (inked > px.length * 65 / 100) return null;
        // حدود الدايرة الحقيقية بس (الحبر اللي جوه المنطقة)، مش المستطيل الكبير
        // حوالين نقطة العلامة — التمديد للمستطيل الكبير كان بيخش على الآية اللي بعدها.
        return new float[]{(px0 + ix0) / (float) W, (py0 + iy0) / (float) H,
                (px0 + ix1 + 1) / (float) W, (py0 + iy1 + 1) / (float) H};
    }

    /** الدايرة لازم تلمس البلوك عشان يفضلوا شكل واحد متصل. */
    private float[] connect(float[][] rs, float[] box) {
        for (float[] r : rs) {
            boolean ox2 = box[0] < r[2] && box[2] > r[0];
            boolean oy2 = box[1] < r[3] && box[3] > r[1];
            if (ox2 && oy2) return box;
        }
        float[] near = rs[0];
        float best = 9f;
        for (float[] r : rs) {
            float d = Math.max(Math.max(r[0] - box[2], box[0] - r[2]),
                    Math.max(r[1] - box[3], box[1] - r[3]));
            if (d < best) { best = d; near = r; }
        }
        float top = Math.min(box[1], near[1] + (near[3] - near[1]) * 0.5f);
        float bot = Math.max(box[3], near[1] + (near[3] - near[1]) * 0.5f);
        return new float[]{box[0], top, box[2], bot};
    }

    // ===== الرسم =====

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (hasPath) {
            float bx = iw > 0 ? ox : 0f, by = ih > 0 ? oy : 0f;
            float bw = iw > 0 ? iw : w, bh = ih > 0 ? ih : h;
            map.setScale(bw, bh);
            map.postTranslate(bx, by);
            drawn.set(path);
            drawn.transform(map);
            // مفيش هالة حوالين التظليل: الفرشاة كانت بتطلع برّه المستطيل بنص عرضها
            // (٩ بكسل) فالتظليل كان بيلمس آخر حبر في الكلمة اللي في الآية اللي بعدها.
            c.drawPath(drawn, fill);
            return;
        }
        if (lines == null || lines.length == 0) return;
        // احتياطي: شريط السطر من شبكة الـ15 سطر.
        float mh = ih > 0 ? ih : h;
        float my0 = ih > 0 ? oy : 0f;
        float top0 = MushafActivity.topFrac() * mh + my0;
        float span = (MushafActivity.botFrac() - MushafActivity.topFrac()) * mh / 15f;
        for (int line : lines) {
            float t = top0 + span * (line - 1);
            c.drawRect(0, t, w, t + span, fill);
        }
    }
}
