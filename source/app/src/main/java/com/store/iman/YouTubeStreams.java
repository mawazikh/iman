package com.store.iman;

import android.content.Context;

import org.schabi.newpipe.extractor.NewPipe;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Request;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.stream.StreamInfo;
import org.schabi.newpipe.extractor.stream.VideoStream;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * استخراج مسار التشغيل من يوتيوب للفيديوهات اللي صاحبها قافل التضمين.
 *
 * التضمين بيقفل الفيديو جوه iframe، لكن رابط البث نفسه موجود في صفحة المشاهدة.
 * NewPipeExtractor بيقرا الصفحة ويطلع المسارات — مكتبة موجودة ومُصانة، مش مستخرج
 * مكتوب من الصفر.
 *
 * قيود مقصودة:
 * - بث فقط، مفيش أي تنزيل للفيديو على الجهاز.
 * - سقف الجودة ٧٢٠p افتراضيًا (توفير داتا)، وبنختار أعلى جودة تحت السقف.
 * - أي فشل بيرجع null، والشاشة بتعرض زرار «افتح في يوتيوب» زي ما هي.
 */
public final class YouTubeStreams {

    /** سقف الجودة الافتراضي. */
    public static final int MAX_HEIGHT = 720;

    private static boolean inited;

    private YouTubeStreams() {
    }

    /** نتيجة الاستخراج: رابط بث + ارتفاعه. */
    public static final class Pick {
        public final String url;
        public final int height;
        public final boolean muxed;   // صوت وصورة في نفس الملف

        Pick(String url, int height, boolean muxed) {
            this.url = url;
            this.height = height;
            this.muxed = muxed;
        }
    }

    /** تنفيذ التحميل اللي المكتبة محتاجاه — HttpURLConnection عادي، مفيش مكتبات زيادة. */
    static final class HttpDownloader extends Downloader {
        @Override
        public Response execute(Request request) throws IOException {
            java.net.HttpURLConnection c =
                    (java.net.HttpURLConnection) new java.net.URL(request.url()).openConnection();
            c.setConnectTimeout(15000);
            c.setReadTimeout(20000);
            c.setRequestMethod(request.httpMethod());
            Map<String, List<String>> headers = request.headers();
            if (headers != null) {
                for (Map.Entry<String, List<String>> e : headers.entrySet()) {
                    for (String v : e.getValue()) c.addRequestProperty(e.getKey(), v);
                }
            }
            if (request.dataToSend() != null) {
                c.setDoOutput(true);
                c.getOutputStream().write(request.dataToSend());
            }
            int code = c.getResponseCode();
            java.io.InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String body = in == null ? "" : readAll(in);
            return new Response(code, c.getResponseMessage(), c.getHeaderFields(), body,
                    c.getURL().toString());
        }

        private static String readAll(java.io.InputStream in) throws IOException {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            try {
                in.close();
            } catch (IOException ignored) {
            }
            return new String(out.toByteArray(), "UTF-8");
        }
    }

    /** مرة واحدة في عمر العملية. */
    public static synchronized void init(Context c) {
        if (inited) return;
        try {
            NewPipe.init(new HttpDownloader());
        } catch (Throwable ignored) {
        }
        inited = true;
    }

    /**
     * أعلى جودة مسموحة تحت السقف. مفصولة عن الشبكة عشان تتست من غير إنترنت.
     * heights[i] ارتفاع المسار i، urls[i] رابطه.
     */
    static Pick best(int[] heights, List<String> urls, int maxHeight) {
        int bestIdx = -1;
        int bestH = -1;
        for (int i = 0; i < heights.length && i < urls.size(); i++) {
            int h = heights[i];
            if (h <= 0 || h > maxHeight) continue;
            if (h > bestH) {
                bestH = h;
                bestIdx = i;
            }
        }
        if (bestIdx < 0) return null;
        return new Pick(urls.get(bestIdx), bestH, true);
    }

    /** الاستخراج الحقيقي: بيقرا صفحة المشاهدة ويرجّع مسار بث، أو null لو فشل. */
    public static Pick pick(Context c, String videoId, int maxHeight) {
        if (videoId == null || videoId.isEmpty()) return null;
        init(c);
        try {
            StreamInfo info = StreamInfo.getInfo(ServiceList.YouTube,
                    "https://www.youtube.com/watch?v=" + videoId);
            List<VideoStream> streams = new ArrayList<VideoStream>();
            try {
                streams.addAll(info.getVideoStreams());
            } catch (Throwable ignored) {
            }
            int[] hs = new int[streams.size()];
            List<String> us = new ArrayList<String>();
            for (int i = 0; i < streams.size(); i++) {
                VideoStream v = streams.get(i);
                hs[i] = v == null ? 0 : v.getHeight();
                us.add(v == null ? "" : v.getContent());
            }
            return best(hs, us, maxHeight);
        } catch (Throwable t) {
            return null;
        }
    }
}
