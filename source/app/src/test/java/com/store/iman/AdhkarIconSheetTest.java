package com.store.iman;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** شيت اقتراحات أيقونات مربعات الأذكار: ٦ أقسام × ٤ أيقونات مرقّمة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w480dp-h1000dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AdhkarIconSheetTest {

    private static final String OUT = "/downloads/adhkar-icons-sheet.png";
    private static final int W = 1440, H = 3000;

    private static final int[][] ICONS = {
            {R.drawable.ic_sec_1_1_sunrise, R.drawable.ic_sec_1_2_sun, R.drawable.ic_sec_1_3_dawn,
                    R.drawable.ic_sec_1_4_clock},
            {R.drawable.ic_sec_2_1_sunset, R.drawable.ic_sec_2_2_crescent, R.drawable.ic_sec_2_3_stars,
                    R.drawable.ic_sec_2_4_night},
            {R.drawable.ic_sec_3_1_mosque, R.drawable.ic_sec_3_2_mosque_outline, R.drawable.ic_sec_3_3_rug,
                    R.drawable.ic_sec_3_4_hands},
            {R.drawable.ic_sec_4_1_bed, R.drawable.ic_sec_4_2_night_cloud, R.drawable.ic_sec_4_3_sleep,
                    R.drawable.ic_sec_4_4_star_crescent},
            {R.drawable.ic_sec_5_1_crown, R.drawable.ic_sec_5_2_book, R.drawable.ic_sec_5_3_book_outline,
                    R.drawable.ic_sec_5_4_bookmark},
            {R.drawable.ic_sec_6_1_seat, R.drawable.ic_sec_6_2_seat_outline, R.drawable.ic_sec_6_3_book_page,
                    R.drawable.ic_sec_6_4_script},
            // القسم السابع «آية الكرسي» اتضاف بعد الشيت الأول: بياخد أيقونات الكتاب الموجودة
            {R.drawable.ic_sec_6_3_book_page, R.drawable.ic_sec_5_2_book, R.drawable.ic_sec_5_3_book_outline,
                    R.drawable.ic_sec_5_4_bookmark},
    };

    @Test
    public void sheet() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Ui.init(false);

        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int pad = Ui.dp(c, 14);
        root.setPadding(pad, pad, pad, pad);

        TextView head = Ui.heading(c, "أيقونات مربعات الأذكار — ٤ اقتراحات لكل قسم");
        head.setTextSize(17f);
        head.setGravity(Gravity.CENTER);
        head.setPadding(0, 0, 0, Ui.dp(c, 10));
        root.addView(head);

        assertEquals("الشيت لازم يغطي كل أقسام التطبيق", AdhkarSections.COUNT, ICONS.length);
        for (int s = 0; s < AdhkarSections.COUNT; s++) {
            TextView name = Ui.text(c, AdhkarSections.LABELS[s], 15f, Ui.TEXT, true);
            name.setGravity(Gravity.START);
            name.setPadding(0, Ui.dp(c, 8), 0, Ui.dp(c, 4));
            root.addView(name);

            LinearLayout row = Ui.row(c);
            for (int i = 0; i < 4; i++) {
                LinearLayout box = new LinearLayout(c);
                box.setOrientation(LinearLayout.VERTICAL);
                box.setGravity(Gravity.CENTER);
                box.setBackground(Ui.bg(Ui.TILE_COLORS[s % Ui.TILE_COLORS.length], 14f, c));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, Ui.dp(c, 96), 1f);
                lp.setMargins(Ui.dp(c, 4), 0, Ui.dp(c, 4), 0);
                box.setLayoutParams(lp);

                ImageView icon = new ImageView(c);
                icon.setImageResource(ICONS[s][i]);
                icon.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(c, 40), Ui.dp(c, 40)));
                box.addView(icon);

                TextView num = Ui.text(c, Text.num(i + 1), 15f, 0xFFFFFFFF, true);
                num.setGravity(Gravity.CENTER);
                num.setPadding(0, Ui.dp(c, 4), 0, 0);
                box.addView(num);

                row.addView(box);
            }
            root.addView(row);
        }

        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.AT_MOST));
        int h = Math.min(H, root.getMeasuredHeight());
        root.layout(0, 0, W, h);
        Bitmap bmp = Bitmap.createBitmap(W, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        FileOutputStream out = new FileOutputStream(new File(OUT));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        System.out.println("SHEET " + W + "x" + h);
    }
}
