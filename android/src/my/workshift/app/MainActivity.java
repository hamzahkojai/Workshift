package my.workshift.app;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.ByteArrayInputStream;
import java.io.IOException;

/** Memaparkan index.html dari dalam app. Tiada kebenaran internet. */
public class MainActivity extends Activity {
    // Jangan tukar alamat ini: data pengguna disimpan di bawahnya.
    private static final String ORIGIN = "https://appassets.androidplatform.net/";
    private WebView web;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        web.setBackgroundColor(0xFF4D8CA6);
        web.addJavascriptInterface(new Telefon(), "Telefon");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                String url = r.getUrl().toString();
                String name = url.equals(ORIGIN) ? "index.html" : null;
                for (String f : new String[] {"figtree.woff2", "playfair.woff2"}) {
                    if (url.equals(ORIGIN + f)) name = f;
                }
                try {
                    if (name != null) {
                        return new WebResourceResponse(name.endsWith("html") ? "text/html" : "font/woff2",
                                name.endsWith("html") ? "utf-8" : null, getAssets().open(name));
                    }
                } catch (IOException e) {
                    // jawapan kosong di bawah
                }
                return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", null, new ByteArrayInputStream(new byte[0]));
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return true;
            }
        });
        setContentView(web);
        web.loadUrl(ORIGIN);
    }

    /** Back menutup borang yang terbuka dahulu, kemudian baru keluar. */
    @Override
    public void onBackPressed() {
        web.evaluateJavascript("window.tutup?tutup():false", r -> {
            if (!"true".equals(r)) moveTaskToBack(true);
        });
    }

    private class Telefon {
        @JavascriptInterface
        public void salin(String text) {
            runOnUiThread(() -> ((ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE))
                    .setPrimaryClip(ClipData.newPlainText("Jadual Shift", text)));
        }
    }
}
