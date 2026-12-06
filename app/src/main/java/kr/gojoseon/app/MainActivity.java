package kr.gojoseon.app;

import android.app.Activity;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private WebView web;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setAllowFileAccess(true);
        s.setDomStorageEnabled(true);
        s.setAllowUniversalAccessFromFileURLs(true);
        web.addJavascriptInterface(new Bridge(), "Native");
        web.loadUrl("file:///android_asset/index.html");
        setContentView(web);
    }

    @Override public void onBackPressed() { if (web != null && web.canGoBack()) web.goBack(); else super.onBackPressed(); }

    /** Lets the page fetch quote pages without browser CORS limits. Result goes back to window.__nativeCb(id, ok, text). */
    private class Bridge {
        @JavascriptInterface
        public void get(final String url, final String id) {
            if (url == null || !url.startsWith("https://")) { deliver(id, false, "bad url"); return; }
            new Thread(() -> {
                HttpURLConnection c = null;
                try {
                    c = (HttpURLConnection) new URL(url).openConnection();
                    c.setConnectTimeout(8000);
                    c.setReadTimeout(8000);
                    c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36");
                    c.setRequestProperty("Accept", "application/json,text/plain,*/*");
                    int code = c.getResponseCode();
                    InputStream in = code < 400 ? c.getInputStream() : c.getErrorStream();
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] buf = new byte[8192]; int n;
                    if (in != null) while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    deliver(id, code < 400, out.toString(StandardCharsets.UTF_8.name()));
                } catch (Exception e) {
                    deliver(id, false, String.valueOf(e));
                } finally {
                    if (c != null) c.disconnect();
                }
            }).start();
        }
    }

    private void deliver(String id, boolean ok, String text) {
        final String js = "window.__nativeCb && window.__nativeCb(" + JSONObject.quote(id) + "," + ok + "," + JSONObject.quote(text) + ")";
        web.post(() -> web.evaluateJavascript(js, null));
    }
}
