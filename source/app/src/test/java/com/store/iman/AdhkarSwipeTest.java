package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/** سحب بالإصبع في الأذكار: يمين = اللي بعده (RTL)، شمال = اللي قبله، والرأسي ما يغيّرش. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class AdhkarSwipeTest {

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void collect(View v, List<View> out) {
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        } else if (v != null) {
            out.add(v);
        }
    }

    /** نص «١ من ٢٥» من الشاشة. */
    private static String label(Activity a) {
        List<View> vs = new ArrayList<View>();
        collect(a.getWindow().getDecorView(), vs);
        for (View v : vs) {
            if (v instanceof TextView) {
                String t = ((TextView) v).getText().toString();
                if (t.contains(" من ")) return t;
            }
        }
        return "";
    }

    /** سحب أفقي أو رأسي على الكارت نفسه. */
    private static void drag(View target, float fromX, float fromY, float toX, float toY) {
        long t = SystemClock.uptimeMillis();
        target.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, fromX, fromY, 0));
        target.dispatchTouchEvent(MotionEvent.obtain(t, t + 10, MotionEvent.ACTION_MOVE,
                (fromX + toX) / 2, (fromY + toY) / 2, 0));
        target.dispatchTouchEvent(MotionEvent.obtain(t, t + 20, MotionEvent.ACTION_MOVE, toX, toY, 0));
        target.dispatchTouchEvent(MotionEvent.obtain(t, t + 30, MotionEvent.ACTION_UP, toX, toY, 0));
        idle();
    }

    @Test
    public void swipeMovesBothWaysAndVerticalDoesNot() throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), AdhkarSectionActivity.class);
        i.putExtra(AdhkarSectionActivity.EXTRA_SECTION, AdhkarSections.TAB_MORNING);
        Activity a = Robolectric.buildActivity(AdhkarSectionActivity.class, i).setup().get();
        idle();
        Thread.sleep(300);
        idle();

        AdhkarSectionActivity act = (AdhkarSectionActivity) a;
        View card = act.cardForTest;
        assertTrue("كارت الذكر موجود", card != null);

        String first = label(a);
        System.out.println("START|" + first);
        assertTrue("العدّاد ظاهر", first.contains(" من "));

        drag(a.getWindow().getDecorView(), 200f, 600f, 800f, 600f);       // سحب لليمين = اللي بعده
        String afterRight = label(a);
        System.out.println("FLINGS|" + AdhkarSectionActivity.flingsForTest + "|TOUCHES|" + AdhkarSectionActivity.touchesForTest);
        System.out.println("AFTER_RIGHT|" + afterRight);
        assertTrue("السحب لليمين نقل للعنصر اللي بعده: " + first + " -> " + afterRight,
                !afterRight.equals(first));

        card = act.cardForTest;
        drag(a.getWindow().getDecorView(), 800f, 600f, 200f, 600f);       // سحب لشمال = اللي قبله
        String afterLeft = label(a);
        System.out.println("AFTER_LEFT|" + afterLeft);
        assertEquals("السحب لشمال رجّع لنفس العنصر", first, afterLeft);

        card = act.cardForTest;
        drag(a.getWindow().getDecorView(), 500f, 300f, 500f, 900f);       // سحب رأسي = ما يغيّرش
        String afterDown = label(a);
        System.out.println("AFTER_VERTICAL|" + afterDown);
        assertEquals("السحب الرأسي ما نقلش", afterLeft, afterDown);
    }
}
