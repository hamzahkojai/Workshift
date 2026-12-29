package my.workshift.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.os.IBinder;
import android.os.PowerManager;
import java.util.function.Consumer;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Menjaga satu sambungan ke Firestore supaya permintaan cover sampai serta-merta. Android mewajibkan notification
 * tetap untuk perkhidmatan begini; ia diletakkan di saluran senyap. Jika telefon menutupnya, Semak masih menyemak
 * setiap 15 minit dan menghidupkannya semula.
 */
public class Siaga extends Service {
    private static final String SALURAN = "siaga";
    private static final long MAKS = 300_000L;

    /** Halaman yang sedang dibuka, supaya ia dikemas kini serta-merta. */
    static volatile Consumer<String> paparan;

    private Thread benang;
    private volatile Talian talian;
    private volatile boolean tamat;
    private final Object tunggu = new Object();
    private boolean segera;
    private String cfg = "";

    private final ConnectivityManager.NetworkCallback rangkaian = new ConnectivityManager.NetworkCallback() {
        private Network lalu;

        @Override
        public void onAvailable(Network n) {
            // Rangkaian bertukar: sambungan lama mungkin sudah mati tanpa disedari
            if (lalu != null && !n.equals(lalu)) sambungSemula();
            else sedar();
            lalu = n;
        }
    };

    /** Hidupkan atau matikan ikut cfg yang disimpan. Android boleh menolak jika app di belakang; Semak cuba lagi nanti. */
    static void pasang(Context c) {
        Intent i = new Intent(c, Siaga.class);
        try {
            if (Semak.cfg(c).has("u")) c.startForegroundService(i);
            else c.stopService(i);
        } catch (IllegalStateException | SecurityException | JSONException e) {
            // tidak dibenarkan sekarang
        }
    }

    @Override
    public void onCreate() {
        getSystemService(ConnectivityManager.class).registerDefaultNetworkCallback(rangkaian);
    }

    @Override
    public int onStartCommand(Intent i, int f, int id) {
        startForeground(9, notis());
        String baru;
        try {
            JSONObject o = Semak.cfg(this);
            if (!o.has("u")) throw new JSONException("tiada");
            baru = o.toString();
        } catch (JSONException e) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (benang == null || !baru.equals(cfg)) {
            cfg = baru;
            sambungSemula();
        }
        if (benang == null) {
            benang = new Thread(this::jaga, "siaga");
            benang.start();
        }
        return START_STICKY;
    }

    private void sambungSemula() {
        Talian t = talian;
        if (t != null) new Thread(t::henti).start();
        sedar();
    }

    /** Jangan tunggu lagi sebelum cuba sambung. */
    private void sedar() {
        synchronized (tunggu) {
            segera = true;
            tunggu.notifyAll();
        }
    }

    private void jaga() {
        long lengah = 5_000;
        while (!tamat) {
            long mula = System.currentTimeMillis();
            try {
                JSONObject o = Semak.cfg(this);
                if (!o.has("u")) break;
                Talian t = new Talian(o.getString("url"), o.getString("u"), this::berubah);
                talian = t;
                if (tamat) break;
                t.dengar();
            } catch (Exception e) {
                // tiada internet atau pelayan menutup sambungan
            }
            talian = null;
            lengah = System.currentTimeMillis() - mula > 60_000 ? 5_000 : Math.min(lengah * 2, MAKS);
            synchronized (tunggu) {
                try {
                    if (!tamat && !segera) tunggu.wait(lengah);
                    if (segera) lengah = 5_000;
                    segera = false;
                } catch (InterruptedException e) {
                    return;
                }
            }
        }
    }

    private void berubah() {
        PowerManager.WakeLock w = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "workshift:siaga");
        w.acquire(60_000);
        try {
            String s = Semak.segar(this);
            Consumer<String> p = paparan;
            if (p != null) p.accept(s);
        } catch (Exception e) {
            // Semak cuba lagi pada giliran seterusnya
        } finally {
            if (w.isHeld()) w.release();
        }
    }

    private Notification notis() {
        NotificationChannel s = new NotificationChannel(SALURAN, "Ready for cover requests", NotificationManager.IMPORTANCE_MIN);
        s.setShowBadge(false);
        getSystemService(NotificationManager.class).createNotificationChannel(s);
        boolean ms = Semak.simpan(this).getString("cfg", "").contains("\"bahasa\":\"ms\"");
        return new Notification.Builder(this, SALURAN)
                .setSmallIcon(Peringat.ikon(this))
                .setContentTitle(ms ? "Sedia terima permintaan cover" : "Ready for cover requests")
                .setColor(0xFF006836)
                .setContentIntent(PendingIntent.getActivity(this, 4, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .setOngoing(true)
                .build();
    }

    @Override
    public void onDestroy() {
        tamat = true;
        getSystemService(ConnectivityManager.class).unregisterNetworkCallback(rangkaian);
        Talian t = talian;
        if (t != null) new Thread(t::henti).start();
        synchronized (tunggu) {
            tunggu.notifyAll();
        }
    }

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }
}
