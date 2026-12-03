package com.kisisel.namazvakti;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * Namaz vakti hesabı — Diyanet İşleri Başkanlığı yöntemi.
 * İmsak: güneş ufkun 18° altında, Yatsı: 17°, İkindi: gölge boyu 1 kat (Şafii/standart).
 * Diyanet temkinleri: Güneş -7, Öğle +5, İkindi +4, Akşam +7 dakika.
 */
public final class PrayerCalc {

    public static final String[] NAMES = {"İmsak", "Güneş", "Öğle", "İkindi", "Akşam", "Yatsı"};
    private static final int[] TEMKIN = {0, -7, 5, 4, 7, 0};

    private PrayerCalc() {}

    /** Verilen gün için 6 vaktin milisaniye (epoch) değerlerini döndürür. */
    public static long[] compute(int year, int month, int day, double lat, double lng, TimeZone tz) {
        Calendar noon = Calendar.getInstance(tz);
        noon.clear();
        noon.set(year, month - 1, day, 12, 0, 0);
        double tzHours = tz.getOffset(noon.getTimeInMillis()) / 3600000.0;

        double jDate = julian(year, month, day) - lng / (15.0 * 24.0);

        // Başlangıç tahminleri (saat)
        double[] t = {5, 6, 12, 13, 18, 18};
        for (int iter = 0; iter < 2; iter++) {
            double[] p = new double[6];
            for (int i = 0; i < 6; i++) p[i] = t[i] / 24.0;
            t[0] = sunAngleTime(18.0, p[0], true, jDate, lat);
            t[1] = sunAngleTime(0.833, p[1], true, jDate, lat);
            t[2] = midDay(p[2], jDate);
            t[3] = asrTime(1.0, p[3], jDate, lat);
            t[4] = sunAngleTime(0.833, p[4], false, jDate, lat);
            t[5] = sunAngleTime(17.0, p[5], false, jDate, lat);
        }

        long[] out = new long[6];
        Calendar c = Calendar.getInstance(tz);
        for (int i = 0; i < 6; i++) {
            double local = t[i] + tzHours - lng / 15.0;
            int totalMin = (int) Math.round(local * 60.0) + TEMKIN[i];
            c.clear();
            c.set(year, month - 1, day, 0, 0, 0);
            c.add(Calendar.MINUTE, totalMin);
            out[i] = c.getTimeInMillis();
        }
        return out;
    }

    public static long[] compute(Calendar date, double lat, double lng) {
        return compute(date.get(Calendar.YEAR), date.get(Calendar.MONTH) + 1,
                date.get(Calendar.DAY_OF_MONTH), lat, lng, date.getTimeZone());
    }

    // ---- astronomi ----

    private static double julian(int year, int month, int day) {
        if (month <= 2) { year -= 1; month += 12; }
        double a = Math.floor(year / 100.0);
        double b = 2 - a + Math.floor(a / 4.0);
        return Math.floor(365.25 * (year + 4716)) + Math.floor(30.6001 * (month + 1)) + day + b - 1524.5;
    }

    /** [deklinasyon(derece), zaman denklemi(saat)] */
    private static double[] sunPosition(double jd) {
        double d = jd - 2451545.0;
        double g = fixAngle(357.529 + 0.98560028 * d);
        double q = fixAngle(280.459 + 0.98564736 * d);
        double l = fixAngle(q + 1.915 * dsin(g) + 0.020 * dsin(2 * g));
        double e = 23.439 - 0.00000036 * d;
        double ra = darctan2(dcos(e) * dsin(l), dcos(l)) / 15.0;
        double eqt = q / 15.0 - fixHour(ra);
        double decl = darcsin(dsin(e) * dsin(l));
        return new double[]{decl, eqt};
    }

    private static double midDay(double timeFrac, double jDate) {
        double eqt = sunPosition(jDate + timeFrac)[1];
        return fixHour(12 - eqt);
    }

    private static double sunAngleTime(double angle, double timeFrac, boolean beforeNoon, double jDate, double lat) {
        double decl = sunPosition(jDate + timeFrac)[0];
        double noon = midDay(timeFrac, jDate);
        double cosV = (-dsin(angle) - dsin(decl) * dsin(lat)) / (dcos(decl) * dcos(lat));
        cosV = Math.max(-1, Math.min(1, cosV));
        double v = darccos(cosV) / 15.0;
        return noon + (beforeNoon ? -v : v);
    }

    private static double asrTime(double factor, double timeFrac, double jDate, double lat) {
        double decl = sunPosition(jDate + timeFrac)[0];
        double angle = -darccot(factor + dtan(Math.abs(lat - decl)));
        return sunAngleTime(angle, timeFrac, false, jDate, lat);
    }

    private static double dsin(double d) { return Math.sin(Math.toRadians(d)); }
    private static double dcos(double d) { return Math.cos(Math.toRadians(d)); }
    private static double dtan(double d) { return Math.tan(Math.toRadians(d)); }
    private static double darcsin(double x) { return Math.toDegrees(Math.asin(x)); }
    private static double darccos(double x) { return Math.toDegrees(Math.acos(x)); }
    private static double darctan2(double y, double x) { return Math.toDegrees(Math.atan2(y, x)); }
    private static double darccot(double x) { return Math.toDegrees(Math.atan(1.0 / x)); }
    private static double fixAngle(double a) { a = a - 360.0 * Math.floor(a / 360.0); return a < 0 ? a + 360 : a; }
    private static double fixHour(double a) { a = a - 24.0 * Math.floor(a / 24.0); return a < 0 ? a + 24 : a; }
}
