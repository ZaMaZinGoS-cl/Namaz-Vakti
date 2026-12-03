package com.kisisel.namazvakti;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Telefon yeniden başladığında, saat/saat dilimi değiştiğinde veya uygulama güncellendiğinde alarmı ve widget'ı yeniler. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        AlarmScheduler.createChannels(context);
        AlarmScheduler.scheduleNext(context);
        VakitWidget.updateAll(context);
    }
}
