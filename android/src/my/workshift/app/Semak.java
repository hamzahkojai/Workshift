package my.workshift.app;

import android.app.NotificationManager;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Menyemak permintaan cover lebih kurang setiap jam, walaupun app tidak dibuka. */
public class Semak extends JobService {
    private static final int KERJA = 11;

    @Override
    public boolean onStartJob(JobParameters p) {
        new Thread(() -> {
            try {
                segar(this);
            } catch (Exception e) {
                // cuba lagi pada giliran seterusnya
            }
            jobFinished(p, false);
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters p) {
        return true;
    }

    private static SharedPreferences simpan(Context c) {
        return c.getSharedPreferences("awan", Context.MODE_PRIVATE);
    }

    /** cfg: {url, k, u} daripada halaman, atau {} untuk berhenti menyemak. */
    static void tetapkan(Context c, String cfg) throws JSONException {
        JSONObject o = new JSONObject(cfg);
        SharedPreferences s = simpan(c);
        String lama = s.getString("cfg", "{}");
        if (!o.optString("u").equals(new JSONObject(lama).optString("u"))) s.edit().remove("senarai").remove("lihat").apply();
        s.edit().putString("cfg", cfg).apply();
        JobScheduler j = c.getSystemService(JobScheduler.class);
        if (!o.has("u")) {
            j.cancel(KERJA);
        } else if (j.getPendingJob(KERJA) == null) {
            j.schedule(new JobInfo.Builder(KERJA, new ComponentName(c, Semak.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(3600_000L).setPersisted(true).build());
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
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            JSONObject ayat = o.getJSONObject(bahasa);
            ada.add(o.getString("id"));
            String kunci = o.getString("id") + "/" + o.optString("m");
            kini.add(kunci);
            if (!lihat.contains(kunci) && o.optLong("z") > System.currentTimeMillis()) {
                JSONObject b = ayat.getJSONObject("baru");
                Peringat.tunjuk(c, o.getString("id") + "/baru", b.getString("t"), b.getString("b"));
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
        s.edit().putString("senarai", a.toString()).putStringSet("lihat", kini).apply();
        return a.toString();
    }

    static String senarai(Context c) {
        return simpan(c).getString("senarai", "[]");
    }
}
