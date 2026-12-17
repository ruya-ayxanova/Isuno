package com.muziklerim;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private final ArrayList<Uri> uris = new ArrayList<>();
    private final ArrayList<String> names = new ArrayList<>();
    private ArrayAdapter<String> adapter;
    private SharedPreferences prefs;
    private boolean onlyMine = false;
    private TextView title, time;
    private SeekBar bar;
    private Button playButton;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            Player p = Player.self;
            boolean ok = p != null && p.ready;
            if (p != null && !Player.names.isEmpty()) title.setText(Player.names.get(Player.index));
            if (ok) {
                bar.setMax(p.mp.getDuration());
                bar.setProgress(p.mp.getCurrentPosition());
                time.setText(clock(p.mp.getCurrentPosition()) + " / " + clock(p.mp.getDuration()));
            }
            playButton.setText(ok && p.mp.isPlaying() ? "❚❚" : "▶");
            handler.postDelayed(this, 500);
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("liste", MODE_PRIVATE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        root.setBackgroundColor(Color.rgb(12, 16, 28));

        title = label("Bir şarkı seç", 18, Color.rgb(90, 200, 250));
        title.setSingleLine();
        time = label("0:00 / 0:00", 14, Color.LTGRAY);
        bar = new SeekBar(this);
        bar.setOnSeekBarChangeListener(change((v, user) -> {
            if (user && Player.self != null && Player.self.ready) Player.self.mp.seekTo(v);
        }));

        Button mine = button("Tümü", null);
        mine.setOnClickListener(v -> {
            onlyMine = !onlyMine;
            mine.setText(onlyMine ? "Listem" : "Tümü");
            load();
        });
        Button mix = button("Karışık: Kapalı", null);
        mix.setOnClickListener(v -> {
            Player.shuffle = !Player.shuffle;
            mix.setText(Player.shuffle ? "Karışık: Açık" : "Karışık: Kapalı");
        });
        Button again = button("Tekrar: Kapalı", null);
        again.setOnClickListener(v -> {
            Player.repeat = !Player.repeat;
            again.setText(Player.repeat ? "Tekrar: Açık" : "Tekrar: Kapalı");
        });
        playButton = button("▶", v -> send("toggle"));

        ListView list = new ListView(this);
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, names);
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) -> {
            Player.uris.clear();
            Player.uris.addAll(uris);
            Player.names.clear();
            Player.names.addAll(names);
            Player.index = pos;
            startForegroundService(new Intent(this, Player.class));
        });
        list.setOnItemLongClickListener((p, v, pos, id) -> {
            String key = uris.get(pos).toString();
            boolean had = prefs.contains(key);
            if (had) prefs.edit().remove(key).apply();
            else prefs.edit().putBoolean(key, true).apply();
            toast(had ? "Listemden çıkarıldı" : "Listeme eklendi");
            if (onlyMine) load();
            return true;
        });

        root.addView(title);
        root.addView(bar);
        root.addView(time);
        root.addView(row(button("⏮", v -> send("prev")), playButton,
                button("⏭", v -> send("next"))));
        root.addView(row(mine, mix, again));
        root.addView(row(button("Ekolayzer", v -> equalizer()), button("Hız", v -> speed()),
                button("Uyku", v -> sleep()), button("Video", v -> watch())));
        root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{Manifest.permission.READ_MEDIA_AUDIO,
                    Manifest.permission.READ_MEDIA_VIDEO,
                    Manifest.permission.POST_NOTIFICATIONS}, 1);
        } else {
            requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, 1);
        }
    }

    private TextView label(String s, int size, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setPadding(24, 16, 24, 16);
        return t;
    }

    private Button button(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout row(View... views) {
        LinearLayout r = new LinearLayout(this);
        for (View v : views) r.addView(v, new LinearLayout.LayoutParams(0, -2, 1));
        return r;
    }

    interface Change { void on(int value, boolean user); }

    private SeekBar.OnSeekBarChangeListener change(Change c) {
        return new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int v, boolean u) { c.on(v, u); }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        };
    }

    private String clock(int ms) {
        return String.format(Locale.ROOT, "%d:%02d", ms / 60000, ms / 1000 % 60);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private void send(String action) {
        if (Player.self == null) toast("Önce bir şarkı seç");
        else startService(new Intent(this, Player.class).setAction(action));
    }

    private void equalizer() {
        Player p = Player.self;
        if (p == null || p.eq == null) {
            toast("Önce bir şarkı çal");
            return;
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        short[] range = p.eq.getBandLevelRange();
        for (short i = 0; i < p.eq.getNumberOfBands(); i++) {
            short band = i;
            box.addView(label(p.eq.getCenterFreq(band) / 1000 + " Hz", 14, Color.LTGRAY));
            SeekBar s = new SeekBar(this);
            s.setMax(range[1] - range[0]);
            s.setProgress(p.eq.getBandLevel(band) - range[0]);
            s.setOnSeekBarChangeListener(change((v, u) -> {
                if (u && Player.self == p) p.eq.setBandLevel(band, (short) (v + range[0]));
            }));
            box.addView(s);
        }
        if (p.bass != null) {
            box.addView(label("Bas güçlendirme", 14, Color.LTGRAY));
            SeekBar s = new SeekBar(this);
            s.setMax(1000);
            s.setProgress(p.bass.getRoundedStrength());
            s.setOnSeekBarChangeListener(change((v, u) -> {
                if (u && Player.self == p) p.bass.setStrength((short) v);
            }));
            box.addView(s);
        }
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        new AlertDialog.Builder(this).setTitle("Ekolayzer").setView(scroll)
                .setPositiveButton("Tamam", null).show();
    }

    private void speed() {
        float[] values = {0.75f, 1f, 1.25f, 1.5f};
        new AlertDialog.Builder(this).setTitle("Çalma hızı")
                .setItems(new String[]{"0.75x", "1x", "1.25x", "1.5x"}, (d, i) -> {
                    Player.speed = values[i];
                    if (Player.self != null) Player.self.applySpeed();
                }).show();
    }

    private void sleep() {
        if (Player.self == null) {
            toast("Önce bir şarkı çal");
            return;
        }
        int[] minutes = {0, 15, 30, 60};
        new AlertDialog.Builder(this).setTitle("Uyku zamanlayıcı")
                .setItems(new String[]{"Kapalı", "15 dakika", "30 dakika", "60 dakika"}, (d, i) -> {
                    if (Player.self != null) Player.self.sleepIn(minutes[i]);
                }).show();
    }

    @Override protected void onResume() {
        super.onResume();
        load();
        handler.post(tick);
    }

    @Override protected void onPause() {
        handler.removeCallbacks(tick);
        super.onPause();
    }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
        load();
    }

    private void load() {
        uris.clear();
        names.clear();
        String perm = Build.VERSION.SDK_INT >= 33
                ? Manifest.permission.READ_MEDIA_AUDIO
                : Manifest.permission.READ_EXTERNAL_STORAGE;
        if (checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED) {
            Uri base = MediaStore.Files.getContentUri("external");
            String where = "_data LIKE '%/Download/%' AND "
                    + "(mime_type LIKE 'audio/%' OR mime_type LIKE 'video/%')";
            try (Cursor c = getContentResolver().query(base,
                    new String[]{"_id", "_display_name"}, where, null, "date_added DESC")) {
                while (c != null && c.moveToNext()) {
                    Uri u = ContentUris.withAppendedId(base, c.getLong(0));
                    if (onlyMine && !prefs.contains(u.toString())) continue;
                    uris.add(u);
                    names.add(c.getString(1));
                }
            }
        }
        adapter.notifyDataSetChanged();
    }

    private void watch() {
        if (Player.self == null
                || !Player.names.get(Player.index).toLowerCase(Locale.ROOT).endsWith(".mp4")) {
            toast("Önce bir MP4 seç");
            return;
        }
        Intent i = new Intent(Intent.ACTION_VIEW)
                .setDataAndType(Player.uris.get(Player.index), "video/mp4")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        stopService(new Intent(this, Player.class));
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            toast("Video oynatıcı bulunamadı");
        }
    }
                }
