package my.workshift.app;

import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.os.IBinder;
import android.os.PowerManager;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Menjaga satu sambungan ke Firestore supaya permintaan cover sampai serta-merta. Berjalan di belakang tanpa
 * notification tetap: Android membenarkannya untuk app yang dikecualikan daripada penjimatan bateri. Tanpa
 * kebenaran itu Android menutupnya selepas app ditinggalkan. Semak menyemak setiap 15 minit dan memanggil
 * startService semula, yang juga mengekalkan keutamaan proses ini (Android menurunkannya selepas 30 minit senyap).
 * Mesti dalam proses sendiri: proses yang pernah menunjukkan skrin dibekukan bila app ditinggalkan.
 */
public class Siaga extends Service {
    private static final long MAKS = 300_000L;

    private Thread benang;
    private volatile Talian talian;
    private volatile boolean tamat;
    private final Object tunggu = new Object();
    private boolean segera;
    private volatile String url = "";
    private volatile String tag = "";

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
            JSONObject o = Semak.cfg(c);
            if (o.has("u")) c.startService(i.putExtra("url", o.getString("url")).putExtra("u", o.getString("u")));
            else c.stopService(i);
        } catch (IllegalStateException | SecurityException | JSONException e) {
            // tidak dibenarkan sekarang
        }
    }

    @Override
    public void onCreate() {
        // Saluran notification tetap daripada versi 3.0
        getSystemService(NotificationManager.class).deleteNotificationChannel("siaga");
        getSystemService(ConnectivityManager.class).registerDefaultNetworkCallback(rangkaian);
    }

    @Override
    public int onStartCommand(Intent i, int f, int id) {
        String u = i == null ? null : i.getStringExtra("u");
        if (u == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (benang == null || !u.equals(tag) || !i.getStringExtra("url").equals(url)) {
            url = i.getStringExtra("url");
            tag = u;
            sambungSemula();
        }
        if (benang == null) {
            benang = new Thread(this::jaga, "siaga");
            benang.start();
        }
        return START_REDELIVER_INTENT;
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
                Talian t = new Talian(url, tag, this::berubah);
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

    /** Proses utama yang membaca isi dan memberitahu, supaya hanya satu proses menulis simpanan. */
    private void berubah() {
        getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "workshift:siaga").acquire(10_000);
        sendBroadcast(new Intent(this, Peringat.class).setAction(Semak.SEGERA).addFlags(Intent.FLAG_RECEIVER_FOREGROUND));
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
