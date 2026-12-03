package com.kisisel.namazvakti;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

/**
 * Vakit girdiğinde seçilen sesi (ezan dosyası dahil) sonuna kadar çalar.
 * Bildirimdeki "Sesi durdur" ile kesilebilir. Bitince bildirim ekranda kalır.
 */
public class SoundService extends Service {

    public static final String ACTION_PLAY = "com.kisisel.namazvakti.PLAY";
    public static final String ACTION_STOP = "com.kisisel.namazvakti.STOP";
    public static final String EX_NOTIF = "notif";
    public static final String EX_NOTIF_ID = "notif_id";

    private static final long MAX_PLAY_MS = 10 * 60_000L; // güvenlik: en fazla 10 dk

    private MediaPlayer player;
    private AudioFocusRequest focusRequest;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int notifId;
    private Notification notif;

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override
    @SuppressWarnings("deprecation")
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || ACTION_STOP.equals(intent.getAction())) {
            finish();
            return START_NOT_STICKY;
        }

        Notification n = intent.getParcelableExtra(EX_NOTIF);
        int id = intent.getIntExtra(EX_NOTIF_ID, 100);
        if (n == null) { stopSelf(); return START_NOT_STICKY; }

        // Önceki çalma sürüyorsa kes
        releasePlayer();
        notif = n;
        notifId = id;

        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(id, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } else {
            startForeground(id, n);
        }

        Uri uri = Prefs.soundUri(this);
        if (uri == null) { finish(); return START_NOT_STICKY; }

        try {
            AudioAttributes aa = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build();
            requestFocus(aa);
            player = new MediaPlayer();
            player.setAudioAttributes(aa);
            player.setDataSource(this, uri);
            player.setOnCompletionListener(mp -> finish());
            player.setOnErrorListener((mp, w, e) -> { finish(); return true; });
            player.setOnPreparedListener(MediaPlayer::start);
            player.prepareAsync();
            handler.postDelayed(this::finish, MAX_PLAY_MS);
        } catch (Exception e) {
            finish();
        }
        return START_NOT_STICKY;
    }

    private void requestFocus(AudioAttributes aa) {
        AudioManager am = getSystemService(AudioManager.class);
        if (am == null) return;
        focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(aa)
                .build();
        am.requestAudioFocus(focusRequest);
    }

    private void releasePlayer() {
        handler.removeCallbacksAndMessages(null);
        if (player != null) {
            try { player.stop(); } catch (Exception ignored) {}
            player.release();
            player = null;
        }
        AudioManager am = getSystemService(AudioManager.class);
        if (am != null && focusRequest != null) am.abandonAudioFocusRequest(focusRequest);
        focusRequest = null;
    }

    private void finish() {
        releasePlayer();
        stopForeground(STOP_FOREGROUND_DETACH);
        // Bildirim ekranda kalsın ama "durdur" düğmesi olmadan yeniden gösterilsin
        if (notif != null) {
            NotificationManager nm = getSystemService(NotificationManager.class);
            try {
                if (nm != null) {
                    Notification.Builder b = Notification.Builder.recoverBuilder(this, notif);
                    b.setActions();
                    b.setOngoing(false);
                    nm.notify(notifId, b.build());
                }
            } catch (Exception ignored) {}
            notif = null;
        }
        stopSelf();
    }

    @Override public void onDestroy() {
        releasePlayer();
        super.onDestroy();
    }
}
