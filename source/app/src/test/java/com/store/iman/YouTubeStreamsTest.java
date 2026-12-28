package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

/**
 * اختيار الجودة في مشغل يوتيوب بتاعنا: أعلى جودة تحت السقف، ومفيش كسر لو
 * القايمة فاضية أو كل المسارات فوق السقف.
 */
public class YouTubeStreamsTest {

    @Test
    public void picksHighestUnderCap() {
        int[] hs = {360, 720, 1080, 240};
        YouTubeStreams.Pick p = YouTubeStreams.best(hs, Arrays.asList("a", "b", "c", "d"),
                YouTubeStreams.MAX_HEIGHT);
        assertEquals("أعلى جودة تحت ٧٢٠", 720, p.height);
        assertEquals("b", p.url);
    }

    @Test
    public void neverGoesAboveTheCap() {
        int[] hs = {1080, 1440};
        YouTubeStreams.Pick p = YouTubeStreams.best(hs, Arrays.asList("a", "b"), 720);
        assertNull("مفيش مسار تحت السقف = مفيش اختيار", p);
    }

    @Test
    public void emptyListIsNull() {
        assertNull(YouTubeStreams.best(new int[0], Arrays.<String>asList(), 720));
    }

    @Test
    public void skipsBrokenHeights() {
        int[] hs = {0, -1, 480};
        YouTubeStreams.Pick p = YouTubeStreams.best(hs, Arrays.asList("a", "b", "c"), 720);
        assertEquals(480, p.height);
        assertTrue(p.muxed);
    }
}
