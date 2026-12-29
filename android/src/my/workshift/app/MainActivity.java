package my.workshift.app;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.PublicKey;
import java.security.cert.CertificateFactory;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONObject;

/** Memaparkan index.html dari dalam app. Internet hanya untuk update (Kemas); halaman sendiri tidak dapat mengaksesnya. */
public class MainActivity extends Activity {
    // Jangan tukar alamat ini: data pengguna disimpan di bawahnya.
    private static final String ORIGIN = "https://appassets.androidplatform.net/";
    private static final String UPDATE = "https://raw.githubusercontent.com/hamzahkojai/Workshift/update/";
    private volatile String bukaBaru = "";
    private final ExecutorService barisAwan = Executors.newSingleThreadExecutor();
    private WebView web;
    private Kemas kemas;
    private volatile String pasukanBaru = "";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        kemas = bukaKemas();
        if (state == null) terima(getIntent());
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
                    if ("index.html".equals(name) && kemas != null) {
                        File f = kemas.halaman();
                        if (f != null) return new WebResourceResponse("text/html", "utf-8", new FileInputStream(f));
                    }
                    if ("pasukan.js".equals(name)) return new WebResourceResponse("text/javascript", "utf-8", pasukan());
                    if (name != null) {
                        return new WebResourceResponse(name.endsWith("html") ? "text/html" : "font/woff2",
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

    @Override
    protected void onResume() {
        super.onResume();
        Semak.paparan = s -> panggil("hasilAwan", s);
        Pasang.hasil = s -> panggil("hasilPasang", s);
        getSystemService(NotificationManager.class).cancel(Pasang.TANDA, 1);
        Siaga.pasang(this);
    }

    @Override
    protected void onPause() {
        Semak.paparan = null;
        super.onPause();
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        terima(i);
        web.evaluateJavascript("window.terimaPasukan&&terimaPasukan()", null);
        web.evaluateJavascript("window.bukaCover&&bukaCover()", null);
    }

    private void panggil(String f, String s) {
        runOnUiThread(() -> web.evaluateJavascript("window." + f + "&&" + f + "(" + JSONObject.quote(s) + ")", null));
    }

    /** Pautan workshift://team/KOD dari halaman muat turun. Halaman akan tanya pengguna dahulu sebelum guna. */
    private void terima(Intent i) {
        String b = i == null ? null : i.getStringExtra("buka");
        if (b != null && b.matches("[A-Za-z0-9/-]{1,80}")) bukaBaru = b;
        Uri u = i == null ? null : i.getData();
        String k = u == null ? null : u.getLastPathSegment();
        if (k != null && k.matches("[A-Za-z0-9_-]{1,20000}")) pasukanBaru = k;
    }

    @Override
    public void onRequestPermissionsResult(int kod, String[] p, int[] h) {
        web.evaluateJavascript("window.izinSiap&&izinSiap()", null);
    }

    private InputStream pasukan() throws IOException {
        InputStream a = null;
        try {
            a = getAssets().open("pasukan.js");
        } catch (IOException e) {
            // APK tanpa nama: guna salinan yang disimpan
        }
        if (kemas != null) return kemas.pasukan(a);
        if (a == null) throw new IOException("tiada nama");
        return a;
    }

    /** Kunci update diambil daripada tandatangan app ini sendiri. */
    @SuppressWarnings("deprecation")
    private Kemas bukaKemas() {
        try {
            PackageInfo i = getPackageManager().getPackageInfo(getPackageName(), PackageManager.GET_SIGNATURES);
            PublicKey k = CertificateFactory.getInstance("X.509")
                    .generateCertificate(new ByteArrayInputStream(i.signatures[0].toByteArray())).getPublicKey();
            return new Kemas(getFilesDir(), UPDATE, k, i.versionCode);
        } catch (Exception e) {
            return null; // app masih jalan, cuma tanpa update
        }
    }

    private void hasil(String s) {
        runOnUiThread(() -> web.evaluateJavascript("window.hasilKemas&&hasilKemas(" + JSONObject.quote(s) + ")", null));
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

    private interface Kerja {
        void buat() throws Exception;
    }

    private class Telefon {
        /** Versi APK. Halaman baharu yang perlukan APK lebih baru akan minta pengguna muat turun APK. */
        @JavascriptInterface
        public int apk() {
            try {
                return getPackageManager().getPackageInfo(getPackageName(), 0).versionCode;
            } catch (PackageManager.NameNotFoundException e) {
                return 0;
            }
        }

        @JavascriptInterface
        public void semak() {
            kerja(() -> hasil(kemas.semak()));
        }

        @JavascriptInterface
        public void kemas() {
            kerja(() -> {
                kemas.pasang();
                runOnUiThread(() -> web.loadUrl(ORIGIN));
            });
        }

        @JavascriptInterface
        public void siap() {
            if (kemas != null) kemas.siap();
        }

        /** Kod nama pasukan yang baru dibuka dari pautan, sekali sahaja. */
        @JavascriptInterface
        public String pautan() {
            String k = pasukanBaru;
            pasukanBaru = "";
            return k;
        }

        @JavascriptInterface
        public String tampal() {
            ClipData c = ((ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE)).getPrimaryClip();
            CharSequence t = c == null || c.getItemCount() == 0 ? null : c.getItemAt(0).getText();
            return t == null ? "" : t.toString();
        }

        @JavascriptInterface
        public void kongsi(String text) {
            runOnUiThread(() -> startActivity(Intent.createChooser(
                    new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null)));
        }

        /** Menggantikan semua peringatan cover: [{id, at (ms), t, b}]. */
        @JavascriptInterface
        public void peringat(String json) {
            try {
                Peringat.tetapkan(MainActivity.this, json);
            } catch (Exception e) {
                // senarai lama kekal
            }
        }

        /** Alamat, kunci dan tag penerima untuk permintaan cover. {} untuk berhenti. */
        @JavascriptInterface
        public void awan(String cfg) {
            kerjaAwan(() -> Semak.tetapkan(MainActivity.this, cfg));
        }

        @JavascriptInterface
        public String diterima() {
            return Semak.senarai(MainActivity.this);
        }

        @JavascriptInterface
        public void segar() {
            kerjaAwan(() -> panggil("hasilAwan", Semak.segar(MainActivity.this)));
        }

        /** Menghantar atau membuang permintaan cover. ref dipulangkan jika berjaya. */
        @JavascriptInterface
        public void hantarAwan(String ops, String ref) {
            kerjaAwan(() -> {
                Semak.awan(MainActivity.this).hantar(new JSONArray(ops));
                panggil("sampaiAwan", ref);
            });
        }

        private void kerjaAwan(Kerja k) {
            barisAwan.execute(() -> {
                try {
                    k.buat();
                } catch (Exception e) {
                    panggil("ralatAwan", "");
                }
            });
        }

        /** Id notification yang ditekan, sekali sahaja. Kosong jika app dibuka biasa. */
        @JavascriptInterface
        public String buka() {
            String b = bukaBaru;
            bukaBaru = "";
            return b;
        }

        /** 1 dibenarkan, 0 belum. Minta kebenaran jika boleh. */
        @JavascriptInterface
        public int izin(boolean minta) {
            boolean ok = getSystemService(NotificationManager.class).areNotificationsEnabled();
            if (!ok && minta) runOnUiThread(() -> {
                if (Build.VERSION.SDK_INT >= 33 && (!getPreferences(MODE_PRIVATE).getBoolean("ditanya", false)
                        || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))) {
                    getPreferences(MODE_PRIVATE).edit().putBoolean("ditanya", true).apply();
                    requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 7);
                } else {
                    startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
                }
            });
            return ok ? 1 : 0;
        }

        /** 1 jika telefon benarkan app jalan di belakang tanpa had bateri, 0 belum. Minta kebenaran jika boleh. */
        @JavascriptInterface
        public int bateri(boolean minta) {
            boolean ok = getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
            if (!ok && minta) runOnUiThread(() -> {
                try {
                    startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
                } catch (ActivityNotFoundException e) {
                    startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
                }
            });
            return ok ? 1 : 0;
        }

        /** Memuat turun dan memasang APK baru dari dalam app. tajuk dan isi untuk notification selepas siap. */
        @JavascriptInterface
        public void pasangApk(String tajuk, String isi) {
            new Thread(() -> {
                try {
                    Pasang.mula(MainActivity.this, kemas.apk(), tajuk, isi);
                } catch (Exception e) {
                    panggil("hasilPasang", "ralat");
                }
            }).start();
        }

        @JavascriptInterface
        public void muatApk() {
            runOnUiThread(() -> {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(UPDATE + "WorkShift.apk")));
                } catch (ActivityNotFoundException e) {
                    hasil("ralat");
                }
            });
        }

        private void kerja(Kerja k) {
            new Thread(() -> {
                try {
                    k.buat();
                } catch (Exception e) {
                    hasil("ralat");
                }
            }).start();
        }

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
