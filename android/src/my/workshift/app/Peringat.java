package my.workshift.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Peringatan cover. Halaman menghantar senarai penuh [{id, at, t, b}]; satu penggera dipasang untuk yang paling awal.
 * Selepas telefon dihidupkan semula atau app dikemas kini, penggera dipasang semula daripada senarai yang disimpan.
 */
public class Peringat extends BroadcastReceiver {
    private static final String SALURAN = "cover";
    private static final long LEWAT = 12 * 3600_000L;

    @Override
    public void onReceive(Context c, Intent i) {
        if (Semak.SEGERA.equals(i.getAction())) {
            Semak.segera(c, goAsync());
            return;
        }
        if (Semak.GILIRAN.equals(i.getAction())) {
            Semak.giliran(c, goAsync());
            return;
        }
        jalan(c);
        if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) Pasang.selesai(c);
        if (i.getAction() != null) Semak.pasang(c);
    }

    private static SharedPreferences simpan(Context c) {
        return c.getSharedPreferences("peringat", Context.MODE_PRIVATE);
    }

    static synchronized void tetapkan(Context c, String json) throws JSONException {
        new JSONArray(json);
        simpan(c).edit().putString("senarai", json).apply();
        jalan(c);
    }

    /** Peringatan daripada permintaan yang diterima. Yang sudah lepas tidak ditunjuk semula. */
    static synchronized void gantiAwan(Context c, JSONArray semua) throws JSONException {
        jalan(c);
        JSONArray baki = new JSONArray();
        for (int i = 0; i < semua.length(); i++) {
            if (semua.getJSONObject(i).getLong("at") > System.currentTimeMillis()) baki.put(semua.getJSONObject(i));
        }
        simpan(c).edit().putString("awan", baki.toString()).apply();
        jalan(c);
    }

    /** Menunjukkan yang sudah sampai masa, kemudian memasang penggera seterusnya. */
    static synchronized void jalan(Context c) {
        long kini = System.currentTimeMillis();
        long depan = Math.min(tapis(c, "senarai", kini), tapis(c, "awan", kini));
        AlarmManager m = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent p = PendingIntent.getBroadcast(c, 1, new Intent(c, Peringat.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (depan == Long.MAX_VALUE) m.cancel(p);
        else m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, depan, p);
    }

    /** Menunjukkan yang sudah sampai masa dan menyimpan bakinya. Memulangkan masa seterusnya. */
    private static long tapis(Context c, String nama, long kini) {
        long depan = Long.MAX_VALUE;
        JSONArray baki = new JSONArray();
        try {
            JSONArray a = new JSONArray(simpan(c).getString(nama, "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                long at = o.getLong("at");
                if (at > kini) {
                    depan = Math.min(depan, at);
                    baki.put(o);
                } else if (kini - at < LEWAT) {
                    tunjuk(c, o.getString("id"), o.getString("t"), o.getString("b"));
                }
            }
        } catch (JSONException e) {
            return depan;
        }
        simpan(c).edit().putString(nama, baki.toString()).apply();
        return depan;
    }

    static void tunjuk(Context c, String id, String tajuk, String isi) {
        NotificationManager m = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        m.createNotificationChannel(new NotificationChannel(SALURAN, "Cover", NotificationManager.IMPORTANCE_HIGH));
        // id dibawa supaya setiap notification membuka permintaannya sendiri
        PendingIntent p = PendingIntent.getActivity(c, id.hashCode(),
                new Intent(c, MainActivity.class).setAction("my.workshift.app.BUKA").putExtra("buka", id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        m.notify(id, 1, new Notification.Builder(c, SALURAN)
                .setSmallIcon(ikon(c))
                .setContentTitle(tajuk)
                .setContentText(isi)
                .setStyle(new Notification.BigTextStyle().bigText(isi))
                .setColor(0xFF006836)
                .setContentIntent(p)
                .setAutoCancel(true)
                .build());
    }

    static int ikon(Context c) {
        return c.getResources().getIdentifier("ic_notis", "drawable", c.getPackageName());
    }
}
