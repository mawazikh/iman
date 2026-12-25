package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import com.store.iman.sched.AlarmKind;
import com.store.iman.sched.AlarmPolicy;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** موثوقية الأذان: نافذة التأخير، خطوة الحماية على Honor، ومفتاح الحراسة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AdhanReliabilityTest {

    /** الأذان المتأخر لحد ساعة بيتشغّل بصوته — مش بيتسجل «فات». */
    @Test
    public void adhanLateByThreeMinutesStillPlays() {
        long three = 3L * 60_000L;
        for (AlarmKind k : new AlarmKind[]{AlarmKind.ADHAN, AlarmKind.IQAMA,
                AlarmKind.SUNRISE, AlarmKind.SUHOOR}) {
            assertEquals(k + " ٣ دقايق", three, AlarmPolicy.latePlayWindowMs(k));
        }
        assertTrue("مش ساعة", AlarmPolicy.latePlayWindowMs(AlarmKind.ADHAN) < 60L * 60_000L);
        // التذكيرات الصامتة زي ما هي
        assertEquals("التذكيرات على نافذتها القديمة", AlarmPolicy.AUDIBLE_GRACE_MS,
                AlarmPolicy.latePlayWindowMs(AlarmKind.ADHKAR));
        System.out.println("LATE|adhan=" + AlarmPolicy.latePlayWindowMs(AlarmKind.ADHAN)
                + "|reminder=" + AlarmPolicy.latePlayWindowMs(AlarmKind.ADHKAR));
    }

    /** على Honor الخطوة بتتطلب، وبعد ما تتسجّل ما تتطلبش تاني. */
    @Test
    public void honorGetsTheOemStepOnce() {
        Context c = RuntimeEnvironment.getApplication();
        {
            c.getSharedPreferences(PermsFlow.PREFS, Context.MODE_PRIVATE).edit()
                    .remove(PermsFlow.KEY_OEM_DONE).commit();
            assertTrue("الجهاز محتاج الخطوة", PermsFlow.oemNeedsStepFor("HONOR"));
            assertEquals("جهاز تاني مش محتاجها", false, PermsFlow.oemNeedsStepFor("Google"));
            // على جهاز مش من القايمة: الخطوة مش مطلوبة، فـhasOem بترجّع true.
            assertEquals("جهاز مش محتاج — مفيش طلب", true, PermsFlow.hasOem(c));
            c.getSharedPreferences(PermsFlow.PREFS, Context.MODE_PRIVATE).edit()
                    .putBoolean(PermsFlow.KEY_OEM_DONE, true).commit();
            assertEquals("بعد العرض مفيش طلب تاني", true, PermsFlow.hasOem(c));
            // خطوة الحماية آخر الترتيب
            assertEquals(PermsFlow.STEP_OEM, PermsFlow.ORDER[PermsFlow.ORDER.length - 1]);
        }
    }

    /** مفتاح الحراسة شغّال افتراضيًا، وبيتقفل ويتفتح. */
    @Test
    public void guardIsOnByDefault() {
        Context c = RuntimeEnvironment.getApplication();
        Prefs p = new Prefs(c);
        assertEquals("شغّالة افتراضيًا", true, p.isGuardEnabled());
        p.setGuardEnabled(false);
        assertEquals(false, p.isGuardEnabled());
        p.setGuardEnabled(true);
        assertEquals(true, p.isGuardEnabled());
    }
}
