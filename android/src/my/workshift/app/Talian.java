package my.workshift.app;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Sambungan terbuka ke Firestore (saluran Listen yang digunakan oleh SDK web Firebase). Pelayan menghantar perubahan
 * sebaik ia berlaku. Kelas ini hanya memberitahu "ada perubahan"; isi dibaca dan dibuka oleh Semak.
 */
final class Talian {
    /** Pelayan menghantar denyut setiap 30 saat, jadi senyap selama ini bermakna sambungan sudah mati. */
    private static final int SENYAP = 75_000;

    private final String saluran;
    private final String projek;
    private final String tag;
    private final Runnable berubah;
    private volatile HttpURLConnection kini;
    private volatile boolean tamat;

    /** @param akar .../projects/P/databases/(default)/documents/t/SALURAN */
    Talian(String akar, String tag, Runnable berubah) {
        this.saluran = akar.substring(0, akar.indexOf("/v1/"));
        this.projek = akar.substring(akar.indexOf("projects/"));
        this.tag = tag;
        this.berubah = berubah;
    }

    /** Menunggu sehingga sambungan terputus. Pemanggil yang memutuskan bila untuk sambung semula. */
    void dengar() throws IOException, JSONException {
        String db = projek.substring(0, projek.indexOf("/documents/"));
        JSONObject q = new JSONObject()
                .put("from", new JSONArray().put(new JSONObject().put("collectionId", "c")))
                .put("where", new JSONObject().put("fieldFilter", new JSONObject()
                        .put("field", new JSONObject().put("fieldPath", "u"))
                        .put("op", "EQUAL")
                        .put("value", new JSONObject().put("stringValue", tag))));
        String minta = new JSONObject().put("database", db).put("addTarget", new JSONObject().put("targetId", 2)
                .put("query", new JSONObject().put("parent", projek).put("structuredQuery", q))).toString();
        String url = saluran + "/google.firestore.v1.Firestore/Listen/channel?VER=8&t=1&database=" + kod(db);

        HttpURLConnection c = buka(url + "&RID=1&CVER=22&X-HTTP-Session-Id=gsessionid");
        String gs;
        String sid;
        try {
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            c.getOutputStream().write(("count=1&ofs=0&req0___data__=" + kod(minta)).getBytes(StandardCharsets.UTF_8));
            semak(c);
            gs = c.getHeaderField("X-HTTP-Session-Id");
            try (InputStream in = c.getInputStream()) {
                sid = ketul(pembaca(in)).getJSONArray(0).getJSONArray(1).getString(1);
            }
        } finally {
            c.disconnect();
        }
        long id = 0;
        while (!tamat) {
            c = buka(url + "&gsessionid=" + kod(gs == null ? "" : gs) + "&SID=" + kod(sid) + "&RID=rpc&CI=0&TYPE=xmlhttp&AID=" + id);
            try {
                semak(c);
                try (Reader r = pembaca(c.getInputStream())) {
                    for (JSONArray a; !tamat && (a = ketul(r)) != null; ) {
                        boolean baru = false;
                        for (int i = 0; i < a.length(); i++) {
                            id = Math.max(id, a.getJSONArray(i).getLong(0));
                            String s = a.getJSONArray(i).get(1).toString();
                            if (s.contains("\"stop\"") || s.contains("\"REMOVE\"")) return;
                            baru |= s.contains("\"documentChange\"") || s.contains("\"documentDelete\"") || s.contains("\"documentRemove\"");
                        }
                        if (baru) berubah.run();
                    }
                }
            } finally {
                c.disconnect();
            }
        }
    }

    void henti() {
        tamat = true;
        HttpURLConnection c = kini;
        if (c != null) c.disconnect();
    }

    private HttpURLConnection buka(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        kini = c;
        c.setConnectTimeout(15_000);
        c.setReadTimeout(SENYAP);
        c.setRequestProperty("User-Agent", "WorkShift");
        c.setRequestProperty("Accept-Encoding", "identity");
        return c;
    }

    private static void semak(HttpURLConnection c) throws IOException {
        if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
    }

    private static Reader pembaca(InputStream in) {
        return new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
    }

    /** Satu ketul: bilangan huruf, baris baru, kemudian JSON. null bila strim tamat. */
    private static JSONArray ketul(Reader r) throws IOException, JSONException {
        int n = 0;
        int h;
        while ((h = r.read()) != '\n') {
            if (h < 0) return null;
            if (h < '0' || h > '9' || n > 10_000_000) throw new IOException("bukan ketul");
            n = n * 10 + h - '0';
        }
        char[] b = new char[n];
        for (int i = 0; i < n; ) {
            int k = r.read(b, i, n - i);
            if (k < 0) return null;
            i += k;
        }
        return new JSONArray(new String(b));
    }

    private static String kod(String s) throws IOException {
        return URLEncoder.encode(s, "UTF-8");
    }
}
