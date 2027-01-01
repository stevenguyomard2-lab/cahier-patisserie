package fr.cahier.patisserie;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Programme les minuteurs comme des alarmes du téléphone et les fait sonner, même écran éteint. */
public class TimerReceiver extends BroadcastReceiver {
    private static final String CANAL = "minuteurs";

    @Override
    public void onReceive(Context c, Intent i) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) {
            // Les alarmes sont perdues quand le téléphone redémarre.
            String l = memoire(c).getString("liste", "[]");
            programmer(c, l);
            return;
        }
        int id = i.getIntExtra("id", 0);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        canal(nm);
        Notification n = new Notification.Builder(c, CANAL)
                .setSmallIcon(R.drawable.ic_minuteur)
                .setContentTitle("Minuteur terminé")
                .setContentText(i.getStringExtra("texte"))
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setColor(0xFF1F4A40)
                .setContentIntent(ouvrir(c))
                .setAutoCancel(true)
                .setTimeoutAfter(5 * 60 * 1000)
                .build();
        n.flags |= Notification.FLAG_INSISTENT;
        nm.notify(id, n);
    }

    static boolean autorise(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        canal(nm);
        NotificationChannel k = nm.getNotificationChannel(CANAL);
        return nm.areNotificationsEnabled() && k != null && k.getImportance() >= NotificationManager.IMPORTANCE_DEFAULT;
    }

    /** Remplace la liste : arrête les minuteurs retirés, puis programme les autres. */
    static synchronized void synchroniser(Context c, String json) {
        try {
            JSONArray avant = new JSONArray(memoire(c).getString("liste", "[]"));
            JSONArray apres = new JSONArray(json);
            for (int i = 0; i < avant.length(); i++) {
                int id = id(avant.getJSONObject(i));
                boolean garde = false;
                for (int j = 0; j < apres.length(); j++) garde |= id(apres.getJSONObject(j)) == id;
                if (!garde) {
                    c.getSystemService(AlarmManager.class).cancel(alarme(c, id, ""));
                    c.getSystemService(NotificationManager.class).cancel(id);
                }
            }
            memoire(c).edit().putString("liste", json).apply();
            programmer(c, json);
        } catch (JSONException ignore) {
            // Liste illisible : on garde les alarmes déjà programmées.
        }
    }

    private static void programmer(Context c, String json) {
        try {
            JSONArray l = new JSONArray(json);
            AlarmManager am = c.getSystemService(AlarmManager.class);
            for (int i = 0; i < l.length(); i++) {
                JSONObject t = l.getJSONObject(i);
                long fin = t.getLong("e");
                if (fin <= System.currentTimeMillis()) continue;
                PendingIntent p = alarme(c, id(t), t.optString("l"));
                try {
                    am.setAlarmClock(new AlarmManager.AlarmClockInfo(fin, ouvrir(c)), p);
                } catch (SecurityException e) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fin, p);
                }
            }
        } catch (JSONException ignore) {
            // Rien à programmer.
        }
    }

    private static int id(JSONObject t) throws JSONException {
        return (int) (t.getLong("e") % 2000000000L);
    }

    private static PendingIntent alarme(Context c, int id, String texte) {
        Intent i = new Intent(c, TimerReceiver.class).putExtra("id", id).putExtra("texte", texte);
        return PendingIntent.getBroadcast(c, id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent ouvrir(Context c) {
        return PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
    }

    private static android.content.SharedPreferences memoire(Context c) {
        return c.getSharedPreferences("minuteurs", Context.MODE_PRIVATE);
    }

    private static void canal(NotificationManager nm) {
        Uri son = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (son == null) son = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        NotificationChannel k = new NotificationChannel(CANAL, "Minuteurs", NotificationManager.IMPORTANCE_HIGH);
        k.setSound(son, new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
        k.enableVibration(true);
        k.setVibrationPattern(new long[] {0, 500, 300, 500});
        nm.createNotificationChannel(k);
    }
}
