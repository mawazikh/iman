package com.store.iman;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class TapCheckTest {
    @Test
    public void tapMapsToSameAyah() throws Exception {
        InputStream in = RuntimeEnvironment.getApplication().getAssets().open("mushaf_ayah_rects.json");
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] b = new byte[8192]; int n;
        while ((n = in.read(b)) > 0) bo.write(b, 0, n);
        in.close();
        JSONObject pages = new JSONObject(bo.toString("UTF-8"));
        int ok = 0, bad = 0;
        java.util.Iterator<String> pit = pages.keys();
        while (pit.hasNext()) {
            String pk = pit.next();
            JSONObject pg = pages.getJSONObject(pk);
            java.util.Iterator<String> kit = pg.keys();
            while (kit.hasNext()) {
                String key = kit.next();
                org.json.JSONArray arr = pg.getJSONArray(key);
                for (int i = 0; i < arr.length(); i++) {
                    org.json.JSONArray r = arr.getJSONArray(i);
                    float x = (float) ((r.getDouble(0) + r.getDouble(2)) / 2);
                    float y = (float) ((r.getDouble(1) + r.getDouble(3)) / 2);
                    int[] got = AyahRects.at(pages, Integer.parseInt(pk), x, y);
                    String want = key;
                    String have = got == null ? "null" : got[0] + ":" + got[1];
                    if (want.equals(have)) ok++; else bad++;
                }
            }
        }
        System.out.println("TAPCHECK|ok=" + ok + "|bad=" + bad);
    }
}
