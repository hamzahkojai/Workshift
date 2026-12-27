package my.workshift.app;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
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
        SharedPreferences p = getPreferences(MODE_PRIVATE);
        pakaiWarna(p.getInt("bg", 0xFFECECEA), p.getBoolean("cerah", true));
        web.addJavascriptInterface(new Telefon(), "Telefon");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                String url = r.getUrl().toString();
                String name = url.equals(ORIGIN) ? "index.html" : null;
                for (String f : new String[] {"outfit.woff2", "pasukan.js"}) {
                    if (url.equals(ORIGIN + f)) name = f;
                }
                try {
                    if (name != null) {
                        return new WebResourceResponse(name.endsWith("html") ? "text/html" : name.endsWith("js") ? "text/javascript" : "font/woff2",
                                name.endsWith("woff2") ? null : "utf-8", getAssets().open(name));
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

    /** Bar atas dan bawah telefon ikut warna latar tema. */
    private void pakaiWarna(int bg, boolean cerah) {
        web.setBackgroundColor(bg);
        getWindow().getDecorView().setBackgroundColor(bg);
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(cerah
                ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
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
        public void warna(String hex, boolean cerah) {
            if (!hex.matches("#[0-9a-f]{6}")) return;
            int bg = Color.parseColor(hex);
            getPreferences(MODE_PRIVATE).edit().putInt("bg", bg).putBoolean("cerah", cerah).apply();
            runOnUiThread(() -> pakaiWarna(bg, cerah));
        }

        @JavascriptInterface
        public void salin(String text) {
            runOnUiThread(() -> ((ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE))
                    .setPrimaryClip(ClipData.newPlainText("Jadual Shift", text)));
        }
    }
}
