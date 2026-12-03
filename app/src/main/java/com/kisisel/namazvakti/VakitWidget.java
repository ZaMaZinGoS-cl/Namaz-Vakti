package com.kisisel.namazvakti;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.SystemClock;
import android.widget.RemoteViews;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Ana ekran widget'ı: sıradaki vakit, canlı geri sayım ve günün 6 vakti. */
public class VakitWidget extends AppWidgetProvider {

    public static final String ACTION_TICK = "com.kisisel.namazvakti.WIDGET_TICK";

    private static final int[] NAME_IDS = {R.id.w_n0, R.id.w_n1, R.id.w_n2, R.id.w_n3, R.id.w_n4, R.id.w_n5};
    private static final int[] TIME_IDS = {R.id.w_t0, R.id.w_t1, R.id.w_t2, R.id.w_t3, R.id.w_t4, R.id.w_t5};
    private static final int GOLD = Color.parseColor("#E5C35C");
    private static final int WHITE = Color.WHITE;
    private static final int DIM = Color.parseColor("#B9D6C4");

    @Override
    public void onUpdate(Context context, AppWidgetManager mgr, int[] ids) {
        updateAll(context);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_TICK.equals(intent.getAction())) updateAll(context);
    }

    @Override
    public void onDisabled(Context context) {
        AlarmManager am = context.getSystemService(AlarmManager.class);
        if (am != null) am.cancel(tickIntent(context));
    }

    public static void updateAll(Context c) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(c);
        if (mgr == null) return;
        int[] ids = mgr.getAppWidgetIds(new ComponentName(c, VakitWidget.class));
        if (ids == null || ids.length == 0) return;

        double lat = Prefs.lat(c), lng = Prefs.lng(c);
        Calendar now = Calendar.getInstance();
        long nowMs = now.getTimeInMillis();
        long[] today = PrayerCalc.compute(now, lat, lng);

        int next = -1;
        for (int i = 0; i < 6; i++) if (today[i] > nowMs) { next = i; break; }
        long[] shown = today;
        if (next < 0) {
            // Yatsıdan sonra: yarının vakitleri gösterilir, sıradaki yarın İmsak
            Calendar t = (Calendar) now.clone();
            t.add(Calendar.DAY_OF_MONTH, 1);
            shown = PrayerCalc.compute(t, lat, lng);
            next = 0;
        }
        long target = shown[next];

        SimpleDateFormat hm = new SimpleDateFormat("HH:mm", new Locale("tr"));
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_vakit);

        String place = Prefs.place(c);
        v.setTextViewText(R.id.w_place, place.isEmpty() ? "Namaz Vakti" : place);
        v.setTextViewText(R.id.w_next, (next == 1 ? "Güneş" : PrayerCalc.NAMES[next]) + "  " + hm.format(new Date(target)));

        long base = SystemClock.elapsedRealtime() + (target - System.currentTimeMillis());
        v.setChronometer(R.id.w_count, base, null, true);
        v.setChronometerCountDown(R.id.w_count, true);

        for (int i = 0; i < 6; i++) {
            v.setTextViewText(TIME_IDS[i], hm.format(new Date(shown[i])));
            int col = i == next ? GOLD : WHITE;
            v.setTextColor(TIME_IDS[i], col);
            v.setTextColor(NAME_IDS[i], i == next ? GOLD : DIM);
        }

        Intent open = new Intent(c, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(c, 3, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        v.setOnClickPendingIntent(R.id.w_root, pi);

        mgr.updateAppWidget(ids, v);

        // Sıradaki vakit girince widget kendini yenilesin
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am != null) {
            long when = target + 1000;
            PendingIntent tick = tickIntent(c);
            if (AlarmScheduler.canExact(c)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, tick);
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, tick);
        }
    }

    private static PendingIntent tickIntent(Context c) {
        Intent i = new Intent(c, VakitWidget.class).setAction(ACTION_TICK);
        return PendingIntent.getBroadcast(c, 4, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
