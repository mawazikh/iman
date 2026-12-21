package com.store.iman;

import static org.junit.Assert.assertTrue;

import android.os.StrictMode;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** مراقب الخيط الرئيسي لازم يتسطّب في بداية التطبيق وبيرصد القرص والشبكة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class StrictTest {

    @Test
    public void installsPolicyThatWatchesDiskAndNetwork() {
        Strict.install(RuntimeEnvironment.getApplication());
        assertTrue("اتسطّب", Strict.installed());
        // الروبوت بيرجّع الأعلام كرقم في نص السياسة؛ الأربع بت الأولى = قراءة قرص،
        // كتابة قرص، شبكة، نداء بطيء.
        String policy = StrictMode.getThreadPolicy().toString();
        java.util.regex.Matcher m =
                java.util.regex.Pattern.compile("mask=(\\d+)").matcher(policy);
        assertTrue("السياسة فيها أعلام: " + policy, m.find());
        int mask = Integer.parseInt(m.group(1));
        assertTrue("بيرصد قراءة القرص وكتابته والشبكة والنداء البطيء: " + mask,
                (mask & 0xF) == 0xF);
    }
}
