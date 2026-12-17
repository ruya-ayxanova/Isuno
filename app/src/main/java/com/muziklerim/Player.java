package com.muziklerim;

import android.app.*;
import android.content.Intent;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.IBinder;
import android.os.PowerManager;
import java.util.ArrayList;

public class Player extends Service {
    static final ArrayList<Uri> uris = new ArrayList<>();
    static final ArrayList<String> names = new ArrayList<>();
    static int index = 0;
    private MediaPlayer mp;
    private int errors = 0;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        String action = i == null ? null : i.getAction();
        if ("stop".equals(action) || uris.isEmpty()) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if ("toggle".equals(action) && mp != null) {
            if (mp.isPlaying()) mp.pause(); else mp.start();
            notifyNow();
        } else if ("next".equals(action)) {
            index = (index + 1) % uris.size();
            play();
        } else {
            play();
        }
        return START_NOT_STICKY;
    }

    private void play() {
        if (mp != null) mp.release();
        mp = new MediaPlayer();
        mp.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
        notifyNow();
        try {
            mp.setDataSource(this, uris.get(index));
            mp.setOnPreparedListener(p -> { errors = 0; p.start(); notifyNow(); });
            mp.setOnCompletionListener(p -> skip());
            mp.setOnErrorListener((p, a, b) -> { failed(); return true; });
            mp.prepareAsync();
        } catch (Exception e) {
            failed();
        }
    }

    private void skip() {
        index = (index + 1) % uris.size();
        play();
    }

    private void failed() {
        if (++errors < uris.size()) skip(); else stopSelf();
    }

    private PendingIntent button(String action, int code) {
        return PendingIntent.getService(this, code,
                new Intent(this, Player.class).setAction(action),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private void notifyNow() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(
                "muzik", "Müzik", NotificationManager.IMPORTANCE_LOW));
        Notification n = new Notification.Builder(this, "muzik")
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(names.get(index))
                .addAction(0, "Duraklat/Devam", button("toggle", 1))
                .addAction(0, "Sonraki", button("next", 2))
                .addAction(0, "Kapat", button("stop", 3))
                .build();
        startForeground(1, n);
    }

    @Override public void onDestroy() {
        if (mp != null) mp.release();
        mp = null;
        super.onDestroy();
    }
                                     }
