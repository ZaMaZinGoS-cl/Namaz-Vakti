package com.kisisel.namazvakti;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.os.Build;

import java.util.Calendar;

/** Bir sonraki bildirimi kurar. Her bildirim çaldığında sıradaki yeniden kurulur. */
public final class AlarmScheduler {

    public static final String CH_VAKIT = "vakit_girdi_v2";
    public static final String CH_ONCE = "vakit_yaklasiyor";

    public static final String EX_INDEX = "index";
    public static final String EX_BEFORE = "before";
    public static final String EX_TIME = "time";

    private AlarmScheduler() {}

    public static void createChannels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        AudioAttributes aa = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();

        // Eski sürümdeki sesli kanal kaldırılır; ses artık uygulama tarafından (SoundService) çalınıyor
        nm.deleteNotificationChannel("vakit_girdi");

        NotificationChannel vakit = new NotificationChannel(CH_VAKIT, "Vakit girdi", NotificationManager.IMPORTANCE_HIGH);
        vakit.setDescription("Namaz vakti girdiğinde bildirim (ses uygulama içinden seçilir)");
        vakit.enableVibration(true);
        vakit.setVibrationPattern(new long[]{0, 400, 250, 400});
        vakit.setSound(null, null);
        nm.createNotificationChannel(vakit);

        NotificationChannel once = new NotificationChannel(CH_ONCE, "Vakit yaklaşıyor", NotificationManager.IMPORTANCE_HIGH);
        once.setDescription("Vakitten birkaç dakika önce hatırlatma");
        once.enableVibration(true);
        once.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION), aa);
        nm.createNotificationChannel(once);
    }

    /** Sıradaki olayı bulur ve kurar. Kurulan zamanı döndürür (yoksa -1). */
    public static long scheduleNext(Context c) {
        double lat = Prefs.lat(c), lng = Prefs.lng(c);
        int before = Prefs.reminderMinutes(c);
        long now = System.currentTimeMillis() + 1000;

        long bestTime = Long.MAX_VALUE;
        int bestIndex = -1;
        boolean bestIsBefore = false;
        long bestPrayerTime = 0;

        Calendar day = Calendar.getInstance();
        for (int d = 0; d < 3; d++) {
            long[] times = PrayerCalc.compute(day, lat, lng);
            for (int i = 0; i < 6; i++) {
                if (!Prefs.enabled(c, i)) continue;
                long t = times[i];
                if (t > now && t < bestTime) {
                    bestTime = t; bestIndex = i; bestIsBefore = false; bestPrayerTime = t;
                }
                if (before > 0) {
                    long tb = t - before * 60_000L;
                    if (tb > now && tb < bestTime) {
                        bestTime = tb; bestIndex = i; bestIsBefore = true; bestPrayerTime = t;
                    }
                }
            }
            day.add(Calendar.DAY_OF_MONTH, 1);
        }

        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return -1;

        Intent base = new Intent(c, AlarmReceiver.class);
        PendingIntent old = PendingIntent.getBroadcast(c, 1, base,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (old != null) am.cancel(old);

        if (bestIndex < 0) return -1;

        Intent i = new Intent(c, AlarmReceiver.class);
        i.putExtra(EX_INDEX, bestIndex);
        i.putExtra(EX_BEFORE, bestIsBefore);
        i.putExtra(EX_TIME, bestPrayerTime);
        PendingIntent pi = PendingIntent.getBroadcast(c, 1, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        if (canExact(c)) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, bestTime, pi);
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, bestTime, pi);
        }
        return bestTime;
    }

    public static boolean canExact(Context c) {
        if (Build.VERSION.SDK_INT < 31) return true;
        AlarmManager am = c.getSystemService(AlarmManager.class);
        return am != null && am.canScheduleExactAlarms();
    }
}
