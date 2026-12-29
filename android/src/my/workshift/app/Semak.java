package my.workshift.app;

import android.app.AlarmManager;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.SystemClock;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Menyemak permintaan cover lebih kurang setiap 15 minit, walaupun app tidak dibuka. JobScheduler ditangguh bila
 * telefon tidur, jadi penggera dipasang juga; yang sampai kemudian dilangkau jika baru sahaja disemak.
 */
public class Semak extends JobService {
    private static final int KERJA = 11;
    private static final long SELANG = 900_000L;
    static final String GILIRAN = "my.workshift.app.SEMAK";
    static final String SEGERA = "my.workshift.app.SEGERA";

    /** Halaman yang sedang dibuka, supaya ia dikemas kini serta-merta. */
    static volatile Consumer<String> paparan;

    @Override
    public boolean onStartJob(JobParameters p) {
        new Thread(() -> {
            segarJikaLama(this);
            jobFinished(p, false);
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters p) {
        return true;
    }

    /** Penggera berbunyi: pasang yang seterusnya dahulu, kemudian semak. */
    static void giliran(Context c, BroadcastReceiver.PendingResult p) {
        pasang(c);
        new Thread(() -> {
            segarJikaLama(c);
            p.finish();
        }).start();
    }

    /** Siaga mendapat tahu ada perubahan. */
    static void segera(Context c, BroadcastReceiver.PendingResult p) {
        new Thread(() -> {
            try {
                String s = segar(c);
                Consumer<String> h = paparan;
                if (h != null) h.accept(s);
            } catch (Exception e) {
                // cuba lagi pada giliran seterusnya
            }
            p.finish();
        }).start();
    }

    private static void segarJikaLama(Context c) {
        long lalu = System.currentTimeMillis() - simpan(c).getLong("akhir", 0);
        if (lalu >= 0 && lalu < SELANG / 2) return;
        try {
            segar(c);
        } catch (Exception e) {
            // cuba lagi pada giliran seterusnya
        }
    }

    static SharedPreferences simpan(Context c) {
        return c.getSharedPreferences("awan", Context.MODE_PRIVATE);
    }

    static JSONObject cfg(Context c) throws JSONException {
        return new JSONObject(simpan(c).getString("cfg", "{}"));
    }

    /** cfg: {url, k, u} daripada halaman, atau {} untuk berhenti menyemak. */
    static void tetapkan(Context c, String cfg) throws JSONException {
        JSONObject o = new JSONObject(cfg);
        SharedPreferences s = simpan(c);
        String lama = s.getString("cfg", "{}");
        if (!o.optString("u").equals(new JSONObject(lama).optString("u"))) s.edit().remove("senarai").remove("lihat").apply();
        s.edit().putString("cfg", cfg).apply();
        pasang(c);
    }

    /** Dipanggil juga selepas telefon dihidupkan semula atau app dikemas kini. */
    static void pasang(Context c) {
        Siaga.pasang(c);
        JobScheduler j = c.getSystemService(JobScheduler.class);
        AlarmManager m = c.getSystemService(AlarmManager.class);
        PendingIntent p = PendingIntent.getBroadcast(c, 3, new Intent(c, Peringat.class).setAction(GILIRAN),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (!simpan(c).getString("cfg", "{}").contains("\"u\"")) {
            j.cancel(KERJA);
            m.cancel(p);
            return;
        }
        m.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + SELANG, p);
        if (j.getPendingJob(KERJA) == null || j.getPendingJob(KERJA).getIntervalMillis() != SELANG) {
            j.schedule(new JobInfo.Builder(KERJA, new ComponentName(c, Semak.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(SELANG).setPersisted(true).build());
        }
    }

    static Awan awan(Context c) throws JSONException {
        JSONObject o = new JSONObject(simpan(c).getString("cfg", "{}"));
        return new Awan(o.getString("url"), o.getString("k"));
    }

    /** Memulangkan senarai terkini, memberitahu yang baru, dan memasang peringatannya. */
    static synchronized String segar(Context c) throws IOException, JSONException {
        SharedPreferences s = simpan(c);
        String tag = new JSONObject(s.getString("cfg", "{}")).getString("u");
        String bahasa = new JSONObject(s.getString("cfg", "{}")).optString("bahasa", "en");
        JSONArray a = awan(c).ambil(tag);
        Set<String> ada = new HashSet<>();
        Set<String> lihat = new HashSet<>(s.getStringSet("lihat", new HashSet<>()));
        Set<String> kini = new HashSet<>();
        JSONArray pr = new JSONArray();
        JSONArray resit = new JSONArray();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            JSONObject ayat = o.getJSONObject(bahasa);
            ada.add(o.getString("id"));
            String kunci = o.getString("id") + "/" + o.optString("m");
            kini.add(kunci);
            if (!lihat.contains(kunci) && o.optLong("z") > System.currentTimeMillis()) {
                JSONObject b = ayat.getJSONObject("baru");
                Peringat.tunjuk(c, o.getString("id") + "/baru", b.getString("t"), b.getString("b"));
                if (o.has("resit")) resit.put(o.getJSONObject("resit"));
            }
            JSONArray r = ayat.getJSONArray("r");
            for (int j = 0; j < r.length(); j++) pr.put(r.getJSONObject(j));
        }
        // Yang hilang sebelum harinya: orang itu dah tak perlukan cover
        JSONArray lama = new JSONArray(s.getString("senarai", "[]"));
        for (int i = 0; i < lama.length(); i++) {
            JSONObject o = lama.getJSONObject(i);
            if (ada.contains(o.getString("id")) || o.optLong("z") < System.currentTimeMillis()) continue;
            for (int j = 0; j < 3; j++) c.getSystemService(NotificationManager.class).cancel(o.getString("id") + "/" + j, 1);
            JSONObject b = o.getJSONObject(bahasa).getJSONObject("batal");
            Peringat.tunjuk(c, o.getString("id") + "/baru", b.getString("t"), b.getString("b"));
        }
        Peringat.gantiAwan(c, pr);
        s.edit().putString("senarai", a.toString()).putStringSet("lihat", kini).putLong("akhir", System.currentTimeMillis()).apply();
        // Beritahu penghantar bahawa telefon ini dah terima. Halaman hantar semula bila app dibuka jika gagal di sini
        if (resit.length() > 0 && c.getSystemService(NotificationManager.class).areNotificationsEnabled()) {
            try {
                awan(c).hantar(resit);
            } catch (IOException | JSONException e) {
                // tiada internet
            }
        }
        return a.toString();
    }

    static String senarai(Context c) {
        return simpan(c).getString("senarai", "[]");
    }
}
