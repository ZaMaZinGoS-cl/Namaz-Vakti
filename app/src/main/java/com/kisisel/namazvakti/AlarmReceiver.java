package com.kisisel.namazvakti;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Vakit/hatırlatma zamanı geldiğinde bildirimi gösterir, sesi çalar ve sıradakini kurar. */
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
            int notifId = 100 + idx * 2 + (before ? 1 : 0);

            Intent open = new Intent(context, MainActivity.class);
            open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent contentPi = PendingIntent.getActivity(context, 0, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            Notification.Builder b = new Notification.Builder(context,
                    before ? AlarmScheduler.CH_ONCE : AlarmScheduler.CH_VAKIT)
                    .setSmallIcon(R.drawable.ic_notif)
                    .setContentTitle(title)
                    .setContentText(text)
                    .setCategory(Notification.CATEGORY_REMINDER)
                    .setAutoCancel(true)
                    .setContentIntent(contentPi);

            NotificationManager nm = context.getSystemService(NotificationManager.class);
            boolean playSound = !before && Prefs.soundMode(context) != Prefs.SOUND_SILENT && ringerNormal(context);

            boolean started = false;
            if (playSound) {
                Intent stop = new Intent(context, SoundService.class).setAction(SoundService.ACTION_STOP);
                PendingIntent stopPi = PendingIntent.getService(context, 2, stop,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                b.addAction(new Notification.Action.Builder(null, "Sesi durdur", stopPi).build());
                b.setDeleteIntent(stopPi);

                Intent play = new Intent(context, SoundService.class).setAction(SoundService.ACTION_PLAY);
                play.putExtra(SoundService.EX_NOTIF, b.build());
                play.putExtra(SoundService.EX_NOTIF_ID, notifId);
                try {
                    context.startForegroundService(play);
                    started = true;
                } catch (Exception e) {
                    // Arka plandan servis başlatılamadı (ör. tam zamanlı alarm izni yok): kısa çalmaya düş
                    b.setActions();
                    b.setDeleteIntent(null);
                }
            }

            if (!started && nm != null) {
                try {
                    nm.notify(notifId, b.build());
                } catch (SecurityException ignored) {
                    // Bildirim izni verilmemiş
                }
                if (playSound) playShort(context);
            }
        }

        AlarmScheduler.scheduleNext(context);
        VakitWidget.updateAll(context);
    }

    private static boolean ringerNormal(Context c) {
        AudioManager am = c.getSystemService(AudioManager.class);
        return am == null || am.getRingerMode() == AudioManager.RINGER_MODE_NORMAL;
    }

    private static void playShort(Context c) {
        try {
            Uri u = Prefs.soundUri(c);
            if (u == null) u = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            Ringtone r = RingtoneManager.getRingtone(c, u);
            if (r != null) r.play();
        } catch (Exception ignored) {}
    }
}
