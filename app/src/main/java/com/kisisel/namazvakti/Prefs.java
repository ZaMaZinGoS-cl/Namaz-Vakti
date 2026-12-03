package com.kisisel.namazvakti;

import android.content.Context;
import android.content.SharedPreferences;

/** Ayarlar ve son bilinen konum. */
public final class Prefs {
    private static final String FILE = "namaz_ayarlar";

    // Konum alınamazsa varsayılan: İstanbul
    public static final double DEF_LAT = 41.0082;
    public static final double DEF_LNG = 28.9784;

    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static double lat(Context c) { return Double.longBitsToDouble(sp(c).getLong("lat", Double.doubleToLongBits(DEF_LAT))); }
    public static double lng(Context c) { return Double.longBitsToDouble(sp(c).getLong("lng", Double.doubleToLongBits(DEF_LNG))); }
    public static boolean hasLocation(Context c) { return sp(c).contains("lat"); }
    public static String place(Context c) { return sp(c).getString("place", ""); }

    public static void setLocation(Context c, double lat, double lng) {
        sp(c).edit()
                .putLong("lat", Double.doubleToLongBits(lat))
                .putLong("lng", Double.doubleToLongBits(lng))
                .apply();
    }

    public static void setPlace(Context c, String place) { sp(c).edit().putString("place", place).apply(); }

    /** i: 0=İmsak 1=Güneş 2=Öğle 3=İkindi 4=Akşam 5=Yatsı. Güneş varsayılan kapalı. */
    public static boolean enabled(Context c, int i) { return sp(c).getBoolean("on_" + i, i != 1); }
    public static void setEnabled(Context c, int i, boolean on) { sp(c).edit().putBoolean("on_" + i, on).apply(); }

    /** Vakitten kaç dakika önce ek hatırlatma (0 = yok). */
    public static int reminderMinutes(Context c) { return sp(c).getInt("once_dk", 10); }
    public static void setReminderMinutes(Context c, int m) { sp(c).edit().putInt("once_dk", m).apply(); }
}
