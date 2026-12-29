package my.workshift.app;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.util.Arrays;
import java.util.Base64;

/**
 * Update app: memuat turun index.html yang baru. Data pengguna dan nama pasukan tidak disentuh.
 *
 * Fail versi.txt: baris 1 tandatangan (base64), baris 2 "nombor sha256-halaman sha256-apk", selebihnya JSON untuk halaman.
 * Tandatangan meliputi semuanya selepas baris 1 dan dibuat dengan kunci yang sama seperti APK,
 * jadi orang lain yang dapat mengubah fail di internet pun tidak dapat menghantar update.
 */
final class Kemas {
    static final class TidakSah extends IOException {
        TidakSah(String m) {
            super(m);
        }
    }

    private static final int HAD = 5_000_000;
    private final File dir;
    private final String alamat;
    private final PublicKey kunci;
    private final int apk;
    private int baru;
    private String sha;
    private String shaApk;

    /** @param apk versi halaman yang dibawa dalam APK (versionCode) */
    Kemas(File dir, String alamat, PublicKey kunci, int apk) {
        this.dir = dir;
        this.alamat = alamat;
        this.kunci = kunci;
        this.apk = apk;
    }

    /** Menyemak versi terkini. Memulangkan JSON untuk halaman. */
    synchronized String semak() throws IOException {
        byte[] b = ambil(alamat + "versi.txt");
        int i = baris(b, 0);
        int j = baris(b, i + 1);
        byte[] isi = Arrays.copyOfRange(b, i + 1, b.length);
        try {
            Signature s = Signature.getInstance("SHA256withRSA");
            s.initVerify(kunci);
            s.update(isi);
            if (!s.verify(Base64.getDecoder().decode(teks(b, 0, i).trim()))) throw new TidakSah("tandatangan");
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new TidakSah("tandatangan");
        }
        String[] h = teks(b, i + 1, j).trim().split(" ");
        baru = Integer.parseInt(h[0]);
        sha = h[1];
        shaApk = h.length > 2 ? h[2] : null;
        return teks(b, j + 1, b.length);
    }

    /** Memuat turun halaman versi yang baru disemak. Versi lama kekal jika gagal. */
    synchronized void pasang() throws IOException {
        if (sha == null) semak();
        String h = sha;
        sha = null; // jika gagal, semak semula sebelum cuba lagi
        byte[] b = ambil(alamat + "app-" + baru + ".html");
        if (!h.equals(sha256(b))) throw new TidakSah("isi");
        File t = new File(dir, "halaman.tmp");
        Files.write(t.toPath(), b);
        Files.move(t.toPath(), halaman(baru).toPath(), StandardCopyOption.REPLACE_EXISTING);
        int lama = nombor("versi");
        tulis("cuba", 0);
        tulis("versi", baru);
        if (lama != baru) halaman(lama).delete();
    }

    /** Memuat turun APK versi yang baru disemak, untuk dipasang oleh Pasang. */
    synchronized byte[] apk() throws IOException {
        if (shaApk == null) semak();
        String h = shaApk;
        shaApk = null;
        byte[] b = ambil(alamat + "app-" + baru + ".apk");
        if (h == null || !h.equals(sha256(b))) throw new TidakSah("apk");
        return b;
    }

    /** Halaman yang dimuat turun, atau null untuk guna halaman dalam APK. */
    synchronized File halaman() {
        int n = nombor("versi");
        if (n == 0) return null;
        int c = nombor("cuba");
        File f = halaman(n);
        // APK lebih baru, atau halaman itu dua kali gagal dibuka
        if (n <= apk || c >= 2 || !f.exists()) {
            f.delete();
            tulis("versi", 0);
            return null;
        }
        tulis("cuba", c + 1);
        return f;
    }

    /** Halaman berjaya dibuka. */
    synchronized void siap() {
        if (nombor("cuba") != 0) tulis("cuba", 0);
    }

    private File halaman(int n) {
        return new File(dir, "halaman-" + n + ".html");
    }

    private int nombor(String nama) {
        try {
            return Integer.parseInt(new String(Files.readAllBytes(new File(dir, nama).toPath()), StandardCharsets.US_ASCII));
        } catch (IOException | NumberFormatException e) {
            return 0;
        }
    }

    private void tulis(String nama, int n) {
        try {
            Files.write(new File(dir, nama).toPath(), Integer.toString(n).getBytes(StandardCharsets.US_ASCII));
        } catch (IOException e) {
            // storan penuh: halaman dalam APK masih boleh dibuka
        }
    }

    private static int baris(byte[] b, int dari) throws IOException {
        for (int i = dari; i < b.length; i++) if (b[i] == '\n') return i;
        throw new TidakSah("format");
    }

    private static String teks(byte[] b, int dari, int hingga) {
        return new String(b, dari, hingga - dari, StandardCharsets.UTF_8);
    }

    static String sha256(byte[] b) throws IOException {
        try {
            return String.format("%064x", new BigInteger(1, MessageDigest.getInstance("SHA-256").digest(b)));
        } catch (GeneralSecurityException e) {
            throw new IOException(e);
        }
    }

    private static byte[] ambil(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10_000);
        c.setReadTimeout(20_000);
        c.setUseCaches(false);
        c.setRequestProperty("User-Agent", "WorkShift");
        try {
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            try (InputStream in = c.getInputStream()) {
                return baca(in);
            }
        } finally {
            c.disconnect();
        }
    }

    static byte[] baca(InputStream in) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[16_384];
        for (int n; (n = in.read(b)) > 0; ) {
            o.write(b, 0, n);
            if (o.size() > HAD) throw new IOException("terlalu besar");
        }
        return o.toByteArray();
    }

    /** Menyimpan salinan nama pasukan, supaya APK tanpa nama kemudian hari masih ada nama. */
    InputStream pasukan(InputStream asset) throws IOException {
        File f = new File(dir, "pasukan.js");
        if (asset == null) return Files.newInputStream(f.toPath());
        byte[] b = baca(asset);
        try {
            Files.write(f.toPath(), b);
        } catch (IOException e) {
            // storan penuh: nama dalam APK masih dipakai
        }
        return new ByteArrayInputStream(b);
    }
}
