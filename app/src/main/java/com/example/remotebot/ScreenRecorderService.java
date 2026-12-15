package com.example.remotebot;

import android.app.*;
import android.content.Context;
import android.content.Intent;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.MediaRecorder;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.IBinder;
import android.util.DisplayMetrics;
import android.view.WindowManager;

import androidx.core.app.NotificationCompat;

import java.io.File;

public class ScreenRecorderService extends Service {

    public static final String EXTRA_DATA = "data";
    public static final String EXTRA_SECONDS = "seconds";
    public static final String EXTRA_OUTFILE = "outfile";
    private static final String CHANNEL = "rec_channel";
    private static final int NOTIF = 2002;

    @Override
    public void onCreate() {
        super.onCreate();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Recorder",
                    NotificationManager.IMPORTANCE_LOW);
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startForeground(NOTIF, new NotificationCompat.Builder(this, CHANNEL)
                .setContentTitle("Recording screen")
                .setSmallIcon(android.R.drawable.ic_menu_camera)
                .build());

        int resultCode = intent.getIntExtra("code", 0);
        Intent data = intent.getParcelableExtra(EXTRA_DATA);
        int seconds = intent.getIntExtra(EXTRA_SECONDS, 10);
        String outPath = intent.getStringExtra(EXTRA_OUTFILE);

        new Thread(() -> record(resultCode, data, seconds, outPath)).start();
        return START_NOT_STICKY;
    }

    private void record(int resultCode, Intent data, int seconds, String outPath) {
        MediaProjection mp = null;
        VirtualDisplay vd = null;
        MediaRecorder rec = null;
        try {
            MediaProjectionManager mpm = (MediaProjectionManager)
                    getSystemService(Context.MEDIA_PROJECTION_SERVICE);
            mp = mpm.getMediaProjection(resultCode, data);

            DisplayMetrics dm = new DisplayMetrics();
            WindowManager wm = (WindowManager) getSystemService(WINDOW_SERVICE);
            wm.getDefaultDisplay().getMetrics(dm);
            int w = dm.widthPixels, h = dm.heightPixels, dpi = dm.densityDpi;

            File out = new File(outPath);
            if (out.getParentFile() != null) out.getParentFile().mkdirs();

            rec = new MediaRecorder();
            rec.setVideoSource(MediaRecorder.VideoSource.SURFACE);
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            rec.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
            rec.setVideoSize(w, h);
            rec.setVideoFrameRate(30);
            rec.setVideoEncodingBitRate(4_000_000);
            rec.setOutputFile(out.getAbsolutePath());
            rec.prepare();

            vd = mp.createVirtualDisplay("rec", w, h, dpi,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    rec.getSurface(), null, null);
            rec.start();
            Thread.sleep(seconds * 1000L);
            rec.stop();
            apiSend("Screen recording saved: " + out.getAbsolutePath()
                    + " (" + out.length() + " bytes)");
        } catch (Exception e) {
            apiSend("ScreenRec error: " + e.getMessage());
        } finally {
            try { if (rec != null) rec.release(); } catch (Exception ignored) {}
            try { if (vd != null) vd.release(); } catch (Exception ignored) {}
            try { if (mp != null) mp.stop(); } catch (Exception ignored) {}
            stopSelf();
        }
    }

    private void apiSend(String text) {
        try {
            String token = getSharedPreferences("bot_prefs", MODE_PRIVATE).getString("token", null);
            long chat = getSharedPreferences("bot_prefs", MODE_PRIVATE).getLong("chat", 0);
            if (token != null && chat != 0)
                new TelegramApi(token).sendMessage(chat, text);
        } catch (Exception ignored) {}
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}