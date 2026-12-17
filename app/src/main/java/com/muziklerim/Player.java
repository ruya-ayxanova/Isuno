package com.muziklerim;

import android.app.*;
import android.content.Intent;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.audiofx.BassBoost;
import android.media.audiofx.Equalizer;
import android.net.Uri;
import android.os.*;
import java.util.*;

public class Player extends Service {
    static final ArrayList<Uri> uris = new ArrayList<>();
    static final ArrayList<String> names = new ArrayList<>();
    static int index = 0;
    static boolean shuffle = false, repeat = false;
    static float speed = 1f;
    static Player self;

    MediaPlayer mp;
    Equalizer eq;
    BassBoost bass;
    boolean ready = false;
    private int session, errors = 0;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable sleep = () -> stopSelf();

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        self = this;
        session = getSystemService(AudioManager.class).generateAudioSessionId();
        try {
            eq = new Equalizer(0, session);
            eq.setEnabled(true);
            bass = new BassBoost(0, session);
            bass.setEnabled(true);
        } catch (Exception ignored) { }
    }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        String a = i == null ? null : i.getAction();
        if ("stop".equals(a) || uris.isEmpty()) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if ("toggle".equals(a) && mp != null) {
            if (ready) {
                if (mp.isPlaying()) mp.pause();
                else { mp.start(); applySpeed(); }
            }
            notifyNow();
        } else if ("next".equals(a)) {
            move(1);
        } else if ("prev".equals(a)) {
            move(-1);
        } else {
            play();
        }
        return START_NOT_STICKY;
    }

    private void move(int step) {
        int n = uris.size();
        if (shuffle && n > 1) {
            int next;
            do { next = new Random().nextInt(n); } while (next == index);
            index = next;
        } else {
            index = (index + step + n) % n;
        }
        play();
    }

    private void play() {
        if (mp != null) mp.release();
        ready = false;
        mp = new MediaPlayer();
        mp.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
        mp.setAudioSessionId(session);
        notifyNow();
        try {
            mp.setDataSource(this, uris.get(index));
            mp.setOnPreparedListener(p -> {
                errors = 0;
                ready = true;
                p.start();
                applySpeed();
                notifyNow();
            });
            mp.setOnCompletionListener(p -> { if (repeat) play(); else move(1); });
            mp.setOnErrorListener((p, x, y) -> { failed(); return true; });
            mp.prepareAsync();
        } catch (Exception e) {
            failed();
        }
    }

    void applySpeed() {
        if (ready && mp.isPlaying()) {
            try {
                mp.setPlaybackParams(mp.getPlaybackParams().setSpeed(speed));
            } catch (Exception ignored) { }
        }
    }

    void sleepIn(int minutes) {
        handler.removeCallbacks(sleep);
        if (minutes > 0) handler.postDelayed(sleep, minutes * 60000L);
    }

    private void failed() {
        if (++errors < uris.size()) move(1); else stopSelf();
    }

    private PendingIntent button(String action, int code) {
        return PendingIntent.getService(this, code,
                new Intent(this, Player.class).setAction(action),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private void notifyNow() {
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel("muzik", "Müzik", NotificationManager.IMPORTANCE_LOW));
        Notification n = new Notification.Builder(this, "muzik")
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(names.get(index))
                .setStyle(new Notification.MediaStyle().setShowActionsInCompactView(0, 1, 2))
                .addAction(android.R.drawable.ic_media_previous, "Önceki", button("prev", 1))
                .addAction(android.R.drawable.ic_media_play, "Oynat", button("toggle", 2))
                .addAction(android.R.drawable.ic_media_next, "Sonraki", button("next", 3))
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Kapat", button("stop", 4))
                .build();
        startForeground(1, n);
    }

    @Override public void onDestroy() {
        handler.removeCallbacks(sleep);
        if (mp != null) mp.release();
        if (eq != null) eq.release();
        if (bass != null) bass.release();
        mp = null;
        ready = false;
        self = null;
        super.onDestroy();
    }
}
