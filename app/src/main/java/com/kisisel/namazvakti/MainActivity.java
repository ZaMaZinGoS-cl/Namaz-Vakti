package com.kisisel.namazvakti;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.database.Cursor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.provider.OpenableColumns;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int RC_LOC = 10;
    private static final int RC_NOTIF = 11;
    private static final int RC_RINGTONE = 20;
    private static final int RC_FILE = 21;
    private static final int[] REMINDER_OPTIONS = {0, 5, 10, 15, 20, 30, 45};

    private static final int GREEN = Color.parseColor("#0F5132");
    private static final int GREEN_LIGHT = Color.parseColor("#E8F3EC");
    private static final int GOLD = Color.parseColor("#C9A227");

    private final Locale tr = new Locale("tr");
    private final SimpleDateFormat hm = new SimpleDateFormat("HH:mm", tr);
    private final Handler handler = new Handler(Looper.getMainLooper());

    private TextView placeTv, dateTv, nextNameTv, countdownTv, reminderTv, warnTv, soundTv;
    private Button testBtn;
    private MediaPlayer testPlayer;
    private final TextView[] timeTvs = new TextView[6];
    private final LinearLayout[] rows = new LinearLayout[6];
    private long[] today, tomorrow;
    private int todayKey = -1;
    private LocationListener pendingListener;

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            refreshCountdown();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        AlarmScheduler.createChannels(this);
        setContentView(buildUi());
        recompute();
        AlarmScheduler.scheduleNext(this);
        askPermissions();
    }

    @Override protected void onResume() {
        super.onResume();
        recompute();
        updateWarnings();
        handler.post(ticker);
        if (hasLocPermission()) requestLocation(false);
    }

    @Override protected void onPause() {
        super.onPause();
        handler.removeCallbacks(ticker);
        stopLocationUpdates();
        stopTest();
    }

    // ------------------------------------------------------------------ UI

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private View buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#F6F7F5"));
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(root);

        // Üst kart
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(Gravity.CENTER_HORIZONTAL);
        header.setBackgroundColor(GREEN);
        header.setPadding(dp(20), dp(36), dp(20), dp(28));
        root.addView(header);

        placeTv = text(header, "", 15, Color.parseColor("#CFE6D8"), false);
        dateTv = text(header, "", 13, Color.parseColor("#CFE6D8"), false);
        nextNameTv = text(header, "", 18, Color.WHITE, true);
        ((LinearLayout.LayoutParams) nextNameTv.getLayoutParams()).topMargin = dp(18);
        countdownTv = text(header, "", 46, GOLD, true);
        countdownTv.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));

        // Vakit listesi
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(16), dp(16), dp(16), dp(4));
        root.addView(list);

        for (int i = 0; i < 6; i++) {
            final int idx = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(16), dp(12), dp(8), dp(12));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
            rlp.bottomMargin = dp(8);
            row.setLayoutParams(rlp);

            TextView name = new TextView(this);
            name.setText(PrayerCalc.NAMES[i]);
            name.setTextSize(18);
            name.setTextColor(Color.parseColor("#1F2A24"));
            row.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));

            TextView time = new TextView(this);
            time.setTextSize(20);
            time.setTypeface(Typeface.DEFAULT_BOLD);
            time.setTextColor(Color.parseColor("#1F2A24"));
            time.setPadding(0, 0, dp(12), 0);
            row.addView(time);
            timeTvs[i] = time;

            Switch sw = new Switch(this);
            sw.setChecked(Prefs.enabled(this, i));
            sw.setContentDescription(PrayerCalc.NAMES[i] + " bildirimi");
            sw.setOnCheckedChangeListener((v, on) -> {
                Prefs.setEnabled(this, idx, on);
                AlarmScheduler.scheduleNext(this);
            });
            row.addView(sw);

            rows[i] = row;
            list.addView(row);
        }

        // Ayarlar
        LinearLayout settings = new LinearLayout(this);
        settings.setOrientation(LinearLayout.VERTICAL);
        settings.setPadding(dp(16), dp(4), dp(16), dp(24));
        root.addView(settings);

        reminderTv = text(settings, "", 15, Color.parseColor("#33413A"), false);
        reminderTv.setGravity(Gravity.START);
        updateReminderText();

        button(settings, "Önceden hatırlatma süresini değiştir", v -> pickReminder());
        soundTv = text(settings, "", 15, Color.parseColor("#33413A"), false);
        soundTv.setGravity(Gravity.START);
        ((LinearLayout.LayoutParams) soundTv.getLayoutParams()).topMargin = dp(18);
        updateSoundText();
        button(settings, "Vakit bildirim sesini seç", v -> pickSound());
        testBtn = button(settings, "Sesi dene", v -> toggleTest());

        button(settings, "Konumu güncelle (GPS)", v -> {
            if (hasLocPermission()) requestLocation(true);
            else requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION}, RC_LOC);
        });

        warnTv = text(settings, "", 13, Color.parseColor("#8A4B00"), false);
        warnTv.setGravity(Gravity.START);
        button(settings, "Arka planda çalışmaya izin ver (pil ayarı)", v -> openBatterySettings());

        TextView note = text(settings,
                "Vakitler Diyanet yöntemiyle (İmsak 18°, Yatsı 17°, Diyanet temkinleri) telefonda hesaplanır; internet gerekmez. Konum, uygulama her açıldığında güncellenir.",
                12, Color.parseColor("#6B7A72"), false);
        note.setGravity(Gravity.START);
        ((LinearLayout.LayoutParams) note.getLayoutParams()).topMargin = dp(16);

        return scroll;
    }

    private TextView text(LinearLayout parent, String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        parent.addView(t, new LinearLayout.LayoutParams(-1, -2));
        return t;
    }

    private Button button(LinearLayout parent, String s, View.OnClickListener l) {
        Button btn = new Button(this);
        btn.setText(s);
        btn.setAllCaps(false);
        btn.setTextColor(GREEN);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(GREEN_LIGHT);
        bg.setCornerRadius(dp(10));
        btn.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(48));
        lp.topMargin = dp(10);
        btn.setOnClickListener(l);
        parent.addView(btn, lp);
        return btn;
    }

    private void styleRow(int i, boolean isNext) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(12));
        bg.setColor(isNext ? GREEN_LIGHT : Color.WHITE);
        bg.setStroke(dp(isNext ? 2 : 1), isNext ? GREEN : Color.parseColor("#E3E7E4"));
        rows[i].setBackground(bg);
    }

    // ------------------------------------------------------------------ Hesap

    private void recompute() {
        Calendar now = Calendar.getInstance();
        todayKey = now.get(Calendar.YEAR) * 1000 + now.get(Calendar.DAY_OF_YEAR);
        double lat = Prefs.lat(this), lng = Prefs.lng(this);
        today = PrayerCalc.compute(now, lat, lng);
        Calendar t = (Calendar) now.clone();
        t.add(Calendar.DAY_OF_MONTH, 1);
        tomorrow = PrayerCalc.compute(t, lat, lng);

        for (int i = 0; i < 6; i++) timeTvs[i].setText(hm.format(new Date(today[i])));

        String place = Prefs.place(this);
        if (!Prefs.hasLocation(this)) placeTv.setText("Konum alınmadı — İstanbul varsayılıyor");
        else if (place.isEmpty()) placeTv.setText(String.format(Locale.US, "%.3f, %.3f", lat, lng));
        else placeTv.setText(place);
        dateTv.setText(new SimpleDateFormat("d MMMM yyyy, EEEE", tr).format(now.getTime()));
        refreshCountdown();
        VakitWidget.updateAll(this);
    }

    private void refreshCountdown() {
        if (today == null) return;
        Calendar c = Calendar.getInstance();
        if (c.get(Calendar.YEAR) * 1000 + c.get(Calendar.DAY_OF_YEAR) != todayKey) { recompute(); return; }

        long now = System.currentTimeMillis();
        int next = -1;
        long target;
        for (int i = 0; i < 6; i++) if (today[i] > now) { next = i; break; }
        if (next >= 0) target = today[next];
        else { next = 0; target = tomorrow[0]; }

        for (int i = 0; i < 6; i++) styleRow(i, i == next);
        String label = next == 1 ? "Güneşin doğmasına" : PrayerCalc.NAMES[next] + " vaktine";
        nextNameTv.setText(label);
        long s = Math.max(0, (target - now) / 1000);
        countdownTv.setText(String.format(Locale.US, "%02d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60));
    }

    private void updateReminderText() {
        int m = Prefs.reminderMinutes(this);
        reminderTv.setText(m == 0 ? "Önceden hatırlatma: kapalı (sadece vakit girince)"
                : "Önceden hatırlatma: vakitten " + m + " dakika önce");
    }

    private void pickReminder() {
        String[] labels = new String[REMINDER_OPTIONS.length];
        int checked = 0;
        for (int i = 0; i < REMINDER_OPTIONS.length; i++) {
            labels[i] = REMINDER_OPTIONS[i] == 0 ? "Kapalı" : REMINDER_OPTIONS[i] + " dakika önce";
            if (REMINDER_OPTIONS[i] == Prefs.reminderMinutes(this)) checked = i;
        }
        new AlertDialog.Builder(this)
                .setTitle("Önceden hatırlatma")
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    Prefs.setReminderMinutes(this, REMINDER_OPTIONS[which]);
                    updateReminderText();
                    AlarmScheduler.scheduleNext(this);
                    d.dismiss();
                })
                .show();
    }

    // ------------------------------------------------------------------ Ses

    private void updateSoundText() {
        soundTv.setText("Vakit girince çalacak ses: " + Prefs.soundLabel(this)
                + "\n(Telefon sessiz/titreşimdeyse ses çalmaz.)");
    }

    private void pickSound() {
        String[] items = {
                "Telefonun varsayılan bildirim sesi",
                "Telefon seslerinden seç…",
                "Telefondan ses dosyası seç (ör. ezan mp3)…",
                "Sessiz (sadece titreşim)"
        };
        new AlertDialog.Builder(this)
                .setTitle("Vakit bildirim sesi")
                .setItems(items, (d, which) -> {
                    stopTest();
                    if (which == 0) {
                        Prefs.setSound(this, Prefs.SOUND_DEFAULT, "", "");
                        updateSoundText();
                    } else if (which == 1) {
                        Intent i = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER);
                        i.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL);
                        i.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Vakit sesi");
                        i.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false);
                        i.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true);
                        if (Prefs.soundMode(this) == Prefs.SOUND_SYSTEM) {
                            i.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Prefs.soundUri(this));
                        }
                        try { startActivityForResult(i, RC_RINGTONE); }
                        catch (Exception e) { Toast.makeText(this, "Ses seçici açılamadı.", Toast.LENGTH_LONG).show(); }
                    } else if (which == 2) {
                        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                        i.addCategory(Intent.CATEGORY_OPENABLE);
                        i.setType("audio/*");
                        try { startActivityForResult(i, RC_FILE); }
                        catch (Exception e) { Toast.makeText(this, "Dosya seçici açılamadı.", Toast.LENGTH_LONG).show(); }
                    } else {
                        Prefs.setSound(this, Prefs.SOUND_SILENT, "", "");
                        updateSoundText();
                    }
                })
                .show();
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int rc, int result, Intent data) {
        super.onActivityResult(rc, result, data);
        if (result != RESULT_OK || data == null) return;
        if (rc == RC_RINGTONE) {
            Uri u = data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
            if (u == null) return;
            String name = "Seçilen ses";
            try {
                Ringtone r = RingtoneManager.getRingtone(this, u);
                if (r != null) name = r.getTitle(this);
            } catch (Exception ignored) {}
            Prefs.setSound(this, Prefs.SOUND_SYSTEM, u.toString(), name);
            updateSoundText();
        } else if (rc == RC_FILE) {
            Uri u = data.getData();
            if (u != null) importSoundFile(u);
        }
    }

    private void importSoundFile(Uri src) {
        Toast.makeText(this, "Ses dosyası alınıyor…", Toast.LENGTH_SHORT).show();
        final Context app = getApplicationContext();
        new Thread(() -> {
            String name = "Ses dosyası";
            try (Cursor c = getContentResolver().query(src, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                if (c != null && c.moveToFirst() && c.getString(0) != null) name = c.getString(0);
            } catch (Exception ignored) {}

            File tmp = new File(app.getFilesDir(), Prefs.CUSTOM_SOUND_FILE + ".tmp");
            File dst = new File(app.getFilesDir(), Prefs.CUSTOM_SOUND_FILE);
            boolean ok = false;
            try (InputStream in = getContentResolver().openInputStream(src);
                 OutputStream out = new FileOutputStream(tmp)) {
                if (in != null) {
                    byte[] buf = new byte[64 * 1024];
                    long total = 0;
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        total += n;
                        if (total > 30L * 1024 * 1024) throw new Exception("çok büyük");
                        out.write(buf, 0, n);
                    }
                    ok = total > 0;
                }
            } catch (Exception e) {
                ok = false;
            }
            final boolean success = ok && tmp.renameTo(dst);
            if (!success) tmp.delete();
            final String fname = name;
            runOnUiThread(() -> {
                if (success) {
                    Prefs.setSound(app, Prefs.SOUND_FILE, "", fname);
                    updateSoundText();
                    Toast.makeText(this, "Ses ayarlandı: " + fname, Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Dosya alınamadı (en fazla 30 MB).", Toast.LENGTH_LONG).show();
                }
            });
        }).start();
    }

    private void toggleTest() {
        if (testPlayer != null) { stopTest(); return; }
        Uri u = Prefs.soundUri(this);
        if (u == null) { Toast.makeText(this, "Ses kapalı (sadece titreşim).", Toast.LENGTH_SHORT).show(); return; }
        try {
            testPlayer = new MediaPlayer();
            testPlayer.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            testPlayer.setDataSource(this, u);
            testPlayer.setOnCompletionListener(mp -> stopTest());
            testPlayer.prepare();
            testPlayer.start();
            testBtn.setText("Durdur");
        } catch (Exception e) {
            stopTest();
            Toast.makeText(this, "Ses çalınamadı.", Toast.LENGTH_SHORT).show();
        }
    }

    private void stopTest() {
        if (testPlayer != null) {
            try { testPlayer.stop(); } catch (Exception ignored) {}
            testPlayer.release();
            testPlayer = null;
        }
        if (testBtn != null) testBtn.setText("Sesi dene");
    }

    // ------------------------------------------------------------------ İzinler

    private boolean hasLocPermission() {
        return checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private void askPermissions() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, RC_NOTIF);
        } else if (!hasLocPermission()) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION}, RC_LOC);
        }
    }

    @Override
    public void onRequestPermissionsResult(int rc, String[] perms, int[] res) {
        super.onRequestPermissionsResult(rc, perms, res);
        if (rc == RC_NOTIF && !hasLocPermission()) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION}, RC_LOC);
        } else if (rc == RC_LOC) {
            if (hasLocPermission()) requestLocation(true);
            else Toast.makeText(this, "Konum izni yok; İstanbul vakitleri gösteriliyor.", Toast.LENGTH_LONG).show();
        }
        updateWarnings();
    }

    private void updateWarnings() {
        StringBuilder sb = new StringBuilder();
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            sb.append("• Bildirim izni kapalı — hatırlatmalar gösterilemez.\n");
        }
        if (!AlarmScheduler.canExact(this)) {
            sb.append("• Tam zamanlı alarm izni kapalı — bildirimler birkaç dakika gecikebilir.\n");
        }
        PowerManager pm = getSystemService(PowerManager.class);
        if (pm != null && !pm.isIgnoringBatteryOptimizations(getPackageName())) {
            sb.append("• Pil tasarrufu uygulamayı durdurabilir; aşağıdaki düğmeden izin verin.\n");
        }
        warnTv.setText(sb.toString().trim());
        warnTv.setVisibility(sb.length() == 0 ? View.GONE : View.VISIBLE);
    }

    private void openBatterySettings() {
        try {
            PowerManager pm = getSystemService(PowerManager.class);
            if (pm != null && !pm.isIgnoringBatteryOptimizations(getPackageName())) {
                Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                i.setData(Uri.parse("package:" + getPackageName()));
                startActivity(i);
                return;
            }
            if (!AlarmScheduler.canExact(this) && Build.VERSION.SDK_INT >= 31) {
                startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:" + getPackageName())));
                return;
            }
            Toast.makeText(this, "Ayarlar zaten uygun.", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
        }
    }

    // ------------------------------------------------------------------ Konum

    @SuppressWarnings("MissingPermission")
    private void requestLocation(boolean showToast) {
        LocationManager lm = getSystemService(LocationManager.class);
        if (lm == null) return;

        Location best = null;
        for (String p : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER}) {
            try {
                Location l = lm.getLastKnownLocation(p);
                if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
            } catch (Exception ignored) {}
        }
        if (best != null) onLocation(best, false);

        String provider = lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) ? LocationManager.NETWORK_PROVIDER
                : lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ? LocationManager.GPS_PROVIDER : null;
        if (provider == null) {
            if (showToast) Toast.makeText(this, "Telefonun konum servisi kapalı.", Toast.LENGTH_LONG).show();
            return;
        }
        if (showToast) Toast.makeText(this, "Konum alınıyor…", Toast.LENGTH_SHORT).show();
        stopLocationUpdates();
        pendingListener = new LocationListener() {
            @Override public void onLocationChanged(Location l) {
                onLocation(l, showToast);
                stopLocationUpdates();
            }
            @Override public void onStatusChanged(String p, int s, Bundle e) {}
            @Override public void onProviderEnabled(String p) {}
            @Override public void onProviderDisabled(String p) {}
        };
        try {
            lm.requestLocationUpdates(provider, 0, 0, pendingListener, Looper.getMainLooper());
        } catch (Exception e) {
            pendingListener = null;
        }
    }

    private void stopLocationUpdates() {
        if (pendingListener == null) return;
        LocationManager lm = getSystemService(LocationManager.class);
        try { if (lm != null) lm.removeUpdates(pendingListener); } catch (Exception ignored) {}
        pendingListener = null;
    }

    private void onLocation(Location l, boolean showToast) {
        final double lat = l.getLatitude(), lng = l.getLongitude();
        boolean moved = !Prefs.hasLocation(this)
                || Math.abs(Prefs.lat(this) - lat) > 0.01 || Math.abs(Prefs.lng(this) - lng) > 0.01;
        Prefs.setLocation(this, lat, lng);
        recompute();
        AlarmScheduler.scheduleNext(this);
        if (showToast) Toast.makeText(this, "Konum güncellendi.", Toast.LENGTH_SHORT).show();
        if (moved || Prefs.place(this).isEmpty()) resolvePlaceName(lat, lng);
    }

    @SuppressWarnings("deprecation")
    private void resolvePlaceName(double lat, double lng) {
        final Context app = getApplicationContext();
        new Thread(() -> {
            try {
                if (!Geocoder.isPresent()) return;
                List<Address> list = new Geocoder(app, tr).getFromLocation(lat, lng, 1);
                if (list == null || list.isEmpty()) return;
                Address a = list.get(0);
                String district = a.getSubAdminArea() != null ? a.getSubAdminArea() : a.getLocality();
                String city = a.getAdminArea();
                String name = district != null && city != null && !district.equals(city) ? district + " / " + city
                        : city != null ? city : district;
                if (name == null) return;
                Prefs.setPlace(app, name);
                runOnUiThread(this::recompute);
            } catch (Exception ignored) {}
        }).start();
    }
}
