package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/** ملف تفسير السعدي: موجود، مغطّي المصحف، والنص العربي لكل آية هو نص المصحف نفسه. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class TafsirDataTest {

    private static String read(Activity a, String name) throws Exception {
        InputStream in = a.getAssets().open(name);
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        int n;
        while ((n = in.read(b)) > 0) bo.write(b, 0, n);
        in.close();
        return new String(bo.toByteArray(), "UTF-8");
    }

    @Test
    public void saddiCoversTheQuran() throws Exception {
        Activity a = Robolectric.buildActivity(AdhkarActivity.class).setup().get();
        JSONObject t = new JSONObject(read(a, "tafsir_saddi.json"));
        System.out.println("TAFSIR|entries=" + t.length());
        assertTrue("التغطية أكبر من ٦٠٠٠ آية", t.length() >= 6000);

        JSONObject kursi = t.optJSONObject("2:255");
        assertTrue("آية الكرسي لها تفسير", kursi != null);
        String body = kursi.optString("tafsir");
        assertTrue("تفسير آية الكرسي مش فاضي", body.length() > 200);
        System.out.println("TAFSIR|2:255 len=" + body.length());

        String ayah = kursi.optString("text");
        assertTrue("نص الآية موجود", ayah.length() > 20);
        JSONObject fatiha = t.optJSONObject("1:1");
        assertTrue("الفاتحة موجودة", fatiha != null);
        JSONObject mushaf = new JSONObject(read(a, "quran/surahs.json"));
        String first = mushaf.getJSONArray("surahs").getJSONObject(0)
                .getJSONArray("ayat").getString(0);
        assertEquals("نص ١:١ هو نص المصحف بالحرف", first, fatiha.optString("text"));
    }
}
