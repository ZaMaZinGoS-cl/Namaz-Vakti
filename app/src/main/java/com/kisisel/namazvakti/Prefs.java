package com.kisisel.namazvakti;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.RingtoneManager;
import android.net.Uri;

import java.io.File;

/** Ayarlar ve son bilinen konum. */
public final class Prefs {
    private static final String FILE = "namaz_ayarlar";

    // Konum alınamazsa varsayılan: İstanbul
    public static final double DEF_LAT = 41.0082;
    public static final double DEF_LNG = 28.9784;

    // Ses modları
    public static final int SOUND_DEFAULT = 0;  // telefonun varsayılan bildirim sesi
    public static final int SOUND_SYSTEM = 1;   // telefon seslerinden seçilen
    public static final int SOUND_FILE = 2;     // kullanıcının seçtiği ses dosyası (ezan vb.)
    public static final int SOUND_SILENT = 3;   // sadece titreşim

    public static final String CUSTOM_SOUND_FILE = "ozel_ses";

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

    // ---- ses ----

    public static int soundMode(Context c) { return sp(c).getInt("ses_mod", SOUND_DEFAULT); }
    public static String soundName(Context c) { return sp(c).getString("ses_ad", ""); }

    public static void setSound(Context c, int mode, String uri, String name) {
        sp(c).edit().putInt("ses_mod", mode).putString("ses_uri", uri).putString("ses_ad", name).apply();
    }

    /** Çalınacak sesin adresi; sessizse null. */
    public static Uri soundUri(Context c) {
        switch (soundMode(c)) {
            case SOUND_SILENT:
                return null;
            case SOUND_SYSTEM: {
                String u = sp(c).getString("ses_uri", null);
                if (u != null && !u.isEmpty()) return Uri.parse(u);
                break;
            }
            case SOUND_FILE: {
                File f = new File(c.getFilesDir(), CUSTOM_SOUND_FILE);
                if (f.exists()) return Uri.fromFile(f);
                break;
            }
            default:
                break;
        }
        return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
    }

    public static String soundLabel(Context c) {
        switch (soundMode(c)) {
            case SOUND_SILENT: return "Sessiz (sadece titreşim)";
            case SOUND_SYSTEM:
            case SOUND_FILE: {
                String n = soundName(c);
                return n.isEmpty() ? "Seçilen ses" : n;
            }
            default: return "Telefonun varsayılan bildirim sesi";
        }
    }
}
