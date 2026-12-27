package org.remotehelper.keylauncher;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.Intent;
import android.os.SystemClock;
import android.util.Log;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/**
 * The remote's grid button emits KEYCODE_BUTTON_5 (192). The window manager
 * consumes that key before an accessibility filter can see it, so onKeyEvent
 * never fires for it. The press is logged through WindowManager as
 * "keycode=192 " and "KEYCODE_BUTTON_5"; this service follows those log lines
 * and launches the configured target app.
 *
 * Lines from before the watcher started are ignored, so restarting the service
 * does not replay old log entries and launch the app on its own.
 */
public class RemoteKeyService extends AccessibilityService implements Runnable {
    private static final String TAG = "AppsKey";
    private static final long DEBOUNCE_MS = 500;
    private static boolean watchStarted;

    private long lastLaunch;
    private long startMs;

    private void launchTarget() {
        long now = SystemClock.uptimeMillis();
        if (now - lastLaunch < DEBOUNCE_MS) {
            return;
        }
        lastLaunch = now;
        try {
            Intent intent = new Intent();
            intent.setClassName(
                    "org.smarttube.stable",
                    "com.liskovsoft.smartyoutubetv2.tv.ui.main.SplashActivity");
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            Log.i(TAG, "open");
        } catch (Exception e) {
            Log.e(TAG, "open fail", e);
        }
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        AccessibilityServiceInfo info = getServiceInfo();
        if (info != null) {
            info.flags |= AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
            setServiceInfo(info);
        }
        if (!watchStarted) {
            watchStarted = true;
            new Thread(this, "appskey-log").start();
            Log.i(TAG, "connected");
        }
    }

    @Override
    public boolean onKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        // 192 normally never arrives here; KEYCODE_ALL_APPS (284) is handled as a fallback.
        if (code != KeyEvent.KEYCODE_BUTTON_5 && code != KeyEvent.KEYCODE_ALL_APPS) {
            return false;
        }
        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            launchTarget();
        }
        return true;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public void run() {
        Log.i(TAG, "watch");
        startMs = System.currentTimeMillis();
        while (true) {
            Process process = null;
            try {
                process = new ProcessBuilder(
                        "/system/bin/logcat",
                        "-v", "epoch",
                        "-b", "main",
                        "-b", "system",
                        "WindowManager:D",
                        "*:S")
                        .redirectErrorStream(false)
                        .start();
                BufferedReader in = new BufferedReader(
                        new InputStreamReader(process.getInputStream()));
                String line;
                while ((line = in.readLine()) != null) {
                    if (isNewButtonPress(line)) {
                        launchTarget();
                    }
                }
                BufferedReader err = new BufferedReader(
                        new InputStreamReader(process.getErrorStream()));
                String error = err.readLine();
                if (error != null) {
                    Log.e(TAG, error);
                }
                Thread.sleep(2000);
            } catch (Throwable t) {
                Log.e(TAG, "watch fail", t);
                try {
                    Thread.sleep(2000);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                    return;
                }
            } finally {
                if (process != null) {
                    process.destroy();
                }
            }
        }
    }

    private boolean isNewButtonPress(String raw) {
        String line = raw.trim();
        int space = line.indexOf(' ');
        if (space <= 0) {
            return false;
        }
        long timestamp;
        try {
            timestamp = Math.round(Double.parseDouble(line.substring(0, space)) * 1000.0);
        } catch (NumberFormatException e) {
            return false;
        }
        if (timestamp < startMs) {
            return false;
        }
        return line.contains("keycode=192 ") || line.contains("KEYCODE_BUTTON_5");
    }
}
