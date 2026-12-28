package my.workshift.app;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Permintaan cover antara telefon, melalui Firestore REST. Isi dokumen dikunci (AES-256-GCM) oleh halaman
 * dengan kunci team, jadi pelayan hanya nampak tag penerima, tarikh dan teks terkunci.
 *
 * Dokumen: u = tag penerima, d = base64(iv + teks terkunci), x = tarikh.
 */
final class Awan {
    private final String akar;
    private final byte[] kunci;

    /** @param akar .../documents/t/SALURAN */
    Awan(String akar, String kunci) {
        this.akar = akar;
        this.kunci = Base64.getUrlDecoder().decode(kunci);
    }

    /** Semua permintaan untuk satu penerima. Dokumen yang tidak dapat dibuka dilangkau. */
    JSONArray ambil(String tag) throws IOException, JSONException {
        JSONObject q = new JSONObject().put("structuredQuery", new JSONObject()
                .put("from", new JSONArray().put(new JSONObject().put("collectionId", "c")))
                .put("where", new JSONObject().put("fieldFilter", new JSONObject()
                        .put("field", new JSONObject().put("fieldPath", "u"))
                        .put("op", "EQUAL")
                        .put("value", new JSONObject().put("stringValue", tag)))));
        JSONArray a = new JSONArray(minta(akar + ":runQuery", q.toString()));
        JSONArray out = new JSONArray();
        for (int i = 0; i < a.length(); i++) {
            JSONObject d = a.getJSONObject(i).optJSONObject("document");
            if (d == null) continue;
            try {
                out.put(new JSONObject(buka(d.getJSONObject("fields").getJSONObject("d").getString("stringValue"))));
            } catch (GeneralSecurityException | IllegalArgumentException | JSONException e) {
                // bukan daripada team ini
            }
        }
        return out;
    }

    /** ops: [{id, u, d, x}] untuk simpan, [{id}] untuk buang. Semua berjaya atau semua gagal. */
    void hantar(JSONArray ops) throws IOException, JSONException {
        String nama = akar.substring(akar.indexOf("projects/")) + "/c/";
        JSONArray w = new JSONArray();
        for (int i = 0; i < ops.length(); i++) {
            JSONObject o = ops.getJSONObject(i);
            if (!o.has("d")) {
                w.put(new JSONObject().put("delete", nama + o.getString("id")));
                continue;
            }
            JSONObject f = new JSONObject();
            for (String k : new String[] {"u", "d", "x"}) f.put(k, new JSONObject().put("stringValue", o.getString(k)));
            w.put(new JSONObject().put("update", new JSONObject().put("name", nama + o.getString("id")).put("fields", f)));
        }
        minta(akar.substring(0, akar.indexOf("/documents/") + 10) + ":commit", new JSONObject().put("writes", w).toString());
    }

    private String buka(String d) throws GeneralSecurityException {
        byte[] b = Base64.getDecoder().decode(d);
        if (b.length < 29) throw new GeneralSecurityException("pendek");
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(kunci, "AES"), new GCMParameterSpec(128, Arrays.copyOf(b, 12)));
        return new String(c.doFinal(b, 12, b.length - 12), StandardCharsets.UTF_8);
    }

    private static String minta(String url, String isi) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10_000);
        c.setReadTimeout(20_000);
        c.setRequestProperty("User-Agent", "WorkShift");
        c.setRequestProperty("Content-Type", "application/json");
        c.setDoOutput(true);
        try {
            c.getOutputStream().write(isi.getBytes(StandardCharsets.UTF_8));
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            try (InputStream in = c.getInputStream()) {
                return new String(Kemas.baca(in), StandardCharsets.UTF_8);
            }
        } finally {
            c.disconnect();
        }
    }
}
