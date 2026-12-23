package dev.g4ytt.maxyou.preview;

import android.content.Context;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;

/** The origin is a build setting in the signed APK, never supplied by an intent or a profile. */
final class BadgeApi {
    private static volatile String hostname = "";
    private static volatile boolean maxBot;
    private static final int LIMIT = 32768;
    private BadgeApi() {}

    static final class Failure extends IOException {
        public final int status;
        final int retryAfter;
        Failure(int status) { this(status,0); }
        Failure(int status,int retryAfter) { this.status=status;this.retryAfter=retryAfter; }
        static int retrySeconds(String raw){
            if(raw==null||!raw.matches("[0-9]{1,9}"))return 60;
            try{return Math.min(3600,Math.max(1,Integer.parseInt(raw)));}catch(NumberFormatException e){return 60;}
        }
    }

    static void configure(Context c) {
        try (InputStream stream = c.getAssets().open("maxyou-badge-bot.txt")) {
            maxBot = "max".equals(read(stream, 3));
        } catch (IOException ignored) { maxBot = false; }
        try (InputStream stream = c.getAssets().open("maxyou-badge-host.txt")) {
            String value = read(stream,253);
            if (value.matches("(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,63}"))
                hostname = value;
        } catch (IOException ignored) { /* Offline build. */ }
    }

    static String host() { return hostname; }
    static boolean usesMaxBot() { return maxBot; }

    private static String read(InputStream stream, int limit) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] chunk = new byte[2048];
        int n;
        while ((n = stream.read(chunk)) != -1) {
            if (bytes.size() + n > limit) throw new IOException("Oversized response");
            bytes.write(chunk,0,n);
        }
        return new String(bytes.toByteArray(),StandardCharsets.UTF_8);
    }

    static JSONObject request(String method, String path, String token, JSONObject body)
            throws IOException, JSONException {
        String domain = host();
        if (domain.isEmpty()) throw new Failure(0);
        boolean post = "POST".equals(method);
        boolean open = post && ("/v1/session".equals(path) || "/v1/lookup".equals(path));
        boolean admin = (post && ("/v1/badges".equals(path) || "/v1/badge-confirmations".equals(path)
                || "/v1/badge-confirmations/confirm".equals(path))) || ("DELETE".equals(method) && "/v1/badge-confirmations".equals(path))
                || ("GET".equals(method) && path.matches("/v1/badges\\?offset=(?:0|[1-9][0-9]{0,9})"))
                || ("DELETE".equals(method) && "/v1/session".equals(path));
        if ((!open && !admin) || post != (body != null) || (open && token != null)
                || (admin && (token == null || !token.matches("[a-zA-Z0-9_-]{43}"))))
            throw new Failure(400);

        HttpsURLConnection conn = (HttpsURLConnection) new URL("https://" + domain + path).openConnection();
        try {
            conn.setInstanceFollowRedirects(false);
            conn.setUseCaches(false);
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(7000);
            conn.setRequestMethod(method);
            conn.setRequestProperty("Accept","application/json");
            conn.setRequestProperty("Cache-Control","no-store");
            if (admin) conn.setRequestProperty("Authorization","Bearer " + token);
            if (post) {
                byte[] data = body.toString().getBytes(StandardCharsets.UTF_8);
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type","application/json");
                conn.setFixedLengthStreamingMode(data.length);
                try (OutputStream out = conn.getOutputStream()) { out.write(data); }
            }
            int status = conn.getResponseCode();
            if (status != 200) throw new Failure(status,status==429?Failure.retrySeconds(conn.getHeaderField("Retry-After")):0);
            String type = conn.getContentType();
            if (type == null || !"application/json".equalsIgnoreCase(type.split(";",2)[0].trim())
                    || conn.getContentLengthLong() > LIMIT) throw new Failure(-1);
            try (InputStream in = conn.getInputStream()) { return new JSONObject(read(in,LIMIT)); }
        } finally {
            conn.disconnect();
        }
    }
}
