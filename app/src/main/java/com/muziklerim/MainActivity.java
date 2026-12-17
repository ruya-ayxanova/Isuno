package com.muziklerim;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private final ArrayList<Uri> uris = new ArrayList<>();
    private final ArrayList<String> names = new ArrayList<>();
    private ArrayAdapter<String> adapter;
    private SharedPreferences prefs;
    private boolean onlyMine = false;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("liste", MODE_PRIVATE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);

        Button toggle = new Button(this);
        toggle.setText("Listemi göster");
        toggle.setOnClickListener(v -> {
            onlyMine = !onlyMine;
            toggle.setText(onlyMine ? "Tümünü göster" : "Listemi göster");
            load();
        });
        Button video = new Button(this);
        video.setText("Çalanın videosunu izle");
        video.setOnClickListener(v -> watch());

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
            Toast.makeText(this, had ? "Listemden çıkarıldı" : "Listeme eklendi",
                    Toast.LENGTH_SHORT).show();
            if (onlyMine) load();
            return true;
        });

        root.addView(toggle);
        root.addView(video);
        root.addView(list);
        setContentView(root);

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{Manifest.permission.READ_MEDIA_AUDIO,
                    Manifest.permission.READ_MEDIA_VIDEO,
                    Manifest.permission.POST_NOTIFICATIONS}, 1);
        } else {
            requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, 1);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        load();
    }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
        load();
    }

    private boolean allowed() {
        String perm = Build.VERSION.SDK_INT >= 33
                ? Manifest.permission.READ_MEDIA_AUDIO
                : Manifest.permission.READ_EXTERNAL_STORAGE;
        return checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED;
    }

    private void load() {
        uris.clear();
        names.clear();
        if (allowed()) {
            Uri base = MediaStore.Files.getContentUri("external");
            String[] cols = {"_id", "_display_name"};
            String where = "_data LIKE '%/Download/%' AND "
                    + "(mime_type LIKE 'audio/%' OR mime_type LIKE 'video/%')";
            try (Cursor c = getContentResolver().query(base, cols, where, null,
                    "date_added DESC")) {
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
        if (Player.uris.isEmpty()) {
            Toast.makeText(this, "Önce bir şarkı seç", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!Player.names.get(Player.index).toLowerCase(Locale.ROOT).endsWith(".mp4")) {
            Toast.makeText(this, "Bu dosya video değil", Toast.LENGTH_SHORT).show();
            return;
        }
        stopService(new Intent(this, Player.class));
        Intent i = new Intent(Intent.ACTION_VIEW)
                .setDataAndType(Player.uris.get(Player.index), "video/mp4")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Video oynatıcı bulunamadı", Toast.LENGTH_SHORT).show();
        }
    }
}
