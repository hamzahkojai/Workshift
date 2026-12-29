package my.workshift.app;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInstaller;
import android.os.Build;
import java.io.IOException;
import java.io.OutputStream;
import java.util.function.Consumer;

/**
 * Memasang APK baru dari dalam app. APK sudah disemak oleh Kemas, dan Android sendiri menolak APK yang ditandatangani
 * dengan kunci lain. Android 12 ke atas boleh memasang update app sendiri tanpa bertanya; yang lain menunjukkan
 * tetingkap "Update". App ditutup oleh Android semasa dipasang, jadi satu notification membukanya semula.
 */
public class Pasang extends BroadcastReceiver {
    static final String TANDA = "kemas/siap";

    /** Halaman yang sedang dibuka: "tanya", "batal" atau "ralat". */
    static volatile Consumer<String> hasil;

    static void mula(Context c, byte[] apk, String tajuk, String isi) throws IOException {
        PackageInstaller p = c.getPackageManager().getPackageInstaller();
        simpan(c).edit().clear().commit(); // supaya jawapan percubaan lama diabaikan
        for (PackageInstaller.SessionInfo i : p.getMySessions()) p.abandonSession(i.getSessionId());
        PackageInstaller.SessionParams o = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        o.setAppPackageName(c.getPackageName());
        o.setSize(apk.length);
        if (Build.VERSION.SDK_INT >= 31) o.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
        int id = p.createSession(o);
        try (PackageInstaller.Session s = p.openSession(id)) {
            try (OutputStream w = s.openWrite("app", 0, apk.length)) {
                w.write(apk);
                s.fsync(w);
            }
            simpan(c).edit().putString("t", tajuk).putString("b", isi).putInt("id", id).commit();
            int f = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            s.commit(PendingIntent.getBroadcast(c, 5, new Intent(c, Pasang.class), f).getIntentSender());
        }
    }

    @Override
    public void onReceive(Context c, Intent i) {
        // Jawapan untuk percubaan lama yang dibuang oleh mula()
        if (i.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1) != simpan(c).getInt("id", -2)) return;
        int s = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (s == PackageInstaller.STATUS_SUCCESS) return;
        if (s == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent t = i.getParcelableExtra(Intent.EXTRA_INTENT);
            if (t != null) {
                c.startActivity(t.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                beritahu("tanya");
                return;
            }
        }
        simpan(c).edit().clear().apply();
        beritahu(s == PackageInstaller.STATUS_FAILURE_ABORTED ? "batal" : "ralat");
    }

    private static void beritahu(String s) {
        Consumer<String> h = hasil;
        if (h != null) h.accept(s);
    }

    /** Dipanggil oleh versi baru sebaik ia dipasang. */
    static void selesai(Context c) {
        String t = simpan(c).getString("t", null);
        if (t == null) return;
        String b = simpan(c).getString("b", "");
        simpan(c).edit().clear().apply();
        Peringat.tunjuk(c, TANDA, t, b);
    }

    private static SharedPreferences simpan(Context c) {
        return c.getSharedPreferences("pasang", Context.MODE_PRIVATE);
    }
}
