package com.example.remotebot;

import android.app.Activity;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.os.Bundle;

public class ScreenCaptureActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MediaProjectionManager mpm = (MediaProjectionManager)
                getSystemService(MEDIA_PROJECTION_SERVICE);
        startActivityForResult(mpm.createScreenCaptureIntent(), 100);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 100) {
            if (resultCode == RESULT_OK && data != null) {
                Intent svc = new Intent(this, ScreenRecorderService.class);
                svc.putExtra("code", resultCode);
                svc.putExtra(ScreenRecorderService.EXTRA_DATA, data);
                long chat = getSharedPreferences("bot_prefs", MODE_PRIVATE)
                        .getLong("pending_rec_chat", 0);
                int secs = getSharedPreferences("bot_prefs", MODE_PRIVATE)
                        .getInt("pending_rec_secs", 10);
                svc.putExtra(ScreenRecorderService.EXTRA_SECONDS, secs);
                svc.putExtra(ScreenRecorderService.EXTRA_OUTFILE,
                        new java.io.File(getExternalFilesDir(null),
                                "screen_" + System.currentTimeMillis() + ".mp4").getAbsolutePath());
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O)
                    startForegroundService(svc);
                else
                    startService(svc);
            }
            finish();
        }
    }
}
