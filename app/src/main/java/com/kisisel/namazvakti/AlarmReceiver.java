package com.kisisel.namazvakti;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Vakit/hatırlatma zamanı geldiğinde bildirimi gösterir ve sıradakini kurar. */
public class AlarmReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        AlarmScheduler.createChannels(context);

        int idx = intent.getIntExtra(AlarmScheduler.EX_INDEX, -1);
        boolean before = intent.getBooleanExtra(AlarmScheduler.EX_BEFORE, false);
        long time = intent.getLongExtra(AlarmScheduler.EX_TIME, 0);

        if (idx >= 0 && idx < 6) {
            String name = PrayerCalc.NAMES[idx];
            String hhmm = new SimpleDateFormat("HH:mm", new Locale("tr")).format(new Date(time));
            String title, text;
            if (before) {
                int m = Prefs.reminderMinutes(context);
                title = name + " vaktine " + m + " dakika kaldı";
                text = name + " vakti " + hhmm + "'de giriyor.";
            } else if (idx == 1) {
                title = "Güneş doğdu (" + hhmm + ")";
                text = "Sabah namazı vakti çıktı.";
            } else {
                title = name + " vakti girdi";
                text = name + " ezanı: " + hhmm;
            }

            Intent open = new Intent(context, MainActivity.class);
            open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent contentPi = PendingIntent.getActivity(context, 0, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            Notification n = new Notification.Builder(context,
                    before ? AlarmScheduler.CH_ONCE : AlarmScheduler.CH_VAKIT)
                    .setSmallIcon(R.drawable.ic_notif)
                    .setContentTitle(title)
                    .setContentText(text)
                    .setCategory(Notification.CATEGORY_REMINDER)
                    .setAutoCancel(true)
                    .setContentIntent(contentPi)
                    .build();

            NotificationManager nm = context.getSystemService(NotificationManager.class);
            if (nm != null) {
                try {
                    nm.notify(100 + idx * 2 + (before ? 1 : 0), n);
                } catch (SecurityException ignored) {
                    // Bildirim izni verilmemiş
                }
            }
        }

        AlarmScheduler.scheduleNext(context);
    }
}
