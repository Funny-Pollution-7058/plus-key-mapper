package local.pluskey.mapper;

import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class KeyListener extends Service {
    static volatile boolean isListening;
    private static final String TAG = "PlusKeyMapper";
    private static final int TAP_GAP_MS = 350;
    private static final int LONG_MS = 500;
    private static final int TRIPLE_SLOT = 3;
    private static final int SHORTCUT_NOTIFICATION = 2;
    private static final String SHORTCUT_CHANNEL = "shortcuts";
    private static final Pattern KEY = Pattern.compile(
        "overrideInterceptKeyBeforeQueueing:KeyEvent.*action=ACTION_(DOWN|UP), keyCode=KEYCODE_ACTION_BUTTON_CLICK, scanCode=735,.*?repeatCount=(\\d+), eventTime=(\\d+), downTime=(\\d+)");
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable finishTaps = this::dispatchTaps;
    private final Runnable hold = () -> {
        if (this.downTime >= 0 && this.running) {
            clearTaps();
            held = true;
            launch(2);
        }
    };
    private volatile Process logcat;
    private volatile boolean running;
    private long downTime = -1;
    private long lastRelease = -1;
    private int tapCount;
    private boolean held;

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        updateStatus("Waiting for Android log access");
        if (!running) {
            running = true;
            isListening = true;
            ListeningWidget.refresh(this);
            new Thread(this::listen, "plus-key-log").start();
        }
        return START_NOT_STICKY;
    }

    private void listen() {
        Process process = null;
        try {
            process = new ProcessBuilder("/system/bin/logcat", "--uid=1000", "-T", "1", "-v", "brief",
                "KEYLOG_PhoneWindowManagerExtImpl:D", "*:S").redirectErrorStream(true).start();
            logcat = process;
            if (!running) return;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                for (String line; running && (line = reader.readLine()) != null;) {
                    Matcher match = KEY.matcher(line);
                    if (!match.find() || !"0".equals(match.group(2))) continue;
                    boolean down = "DOWN".equals(match.group(1));
                    long eventNanos = Long.parseLong(match.group(3));
                    long originalDown = Long.parseLong(match.group(4));
                    handler.post(() -> accept(down, eventNanos, originalDown));
                }
            }
        } catch (IOException error) {
            Log.w(TAG, "Log reader stopped", error);
        } finally {
            if (process != null) process.destroy();
            handler.post(() -> {
                if (running) {
                    running = false;
                    isListening = false;
                    ListeningWidget.refresh(this);
                    cancelShortcutNotification();
                    updateStatus("Log access stopped. Open the app and start listening again.");
                }
            });
        }
    }

    private void accept(boolean down, long eventNanos, long originalDown) {
        if (!running) {
            clearTaps();
            handler.removeCallbacks(hold);
            downTime = -1;
            return;
        }
        long eventMillis = eventNanos / 1_000_000;
        long age = SystemClock.uptimeMillis() - eventMillis;
        if (age > 1500 || age < -100) return;
        if (down) {
            if (tapCount > 0) {
                if (eventMillis - lastRelease <= TAP_GAP_MS) handler.removeCallbacks(finishTaps);
                else dispatchTaps();
            }
            handler.removeCallbacks(hold);
            downTime = originalDown;
            held = false;
            handler.postDelayed(hold, Math.max(0, LONG_MS - age));
            return;
        }
        if (downTime != originalDown) return;
        handler.removeCallbacks(hold);
        downTime = -1;
        if (held) return;
        if ((eventNanos - originalDown) / 1_000_000 >= LONG_MS) {
            clearTaps();
            launch(2);
        } else {
            lastRelease = eventMillis;
            tapCount++;
            boolean hasTriple = getSharedPreferences("mappings", MODE_PRIVATE)
                .contains("target" + TRIPLE_SLOT);
            if (tapCount == 3 || (tapCount == 2 && !hasTriple)) dispatchTaps();
            else handler.postDelayed(finishTaps, Math.max(0, TAP_GAP_MS - age));
        }
    }

    private void clearTaps() {
        handler.removeCallbacks(finishTaps);
        tapCount = 0;
        lastRelease = -1;
    }

    private void dispatchTaps() {
        int count = tapCount;
        clearTaps();
        if (count != 0) launch(count == 3 ? TRIPLE_SLOT : count - 1);
    }

    private void launch(int slot) {
        if (!running) return;
        String[] gestures = {"Single press", "Double press", "Long press", "Triple press"};
        String target = getSharedPreferences("mappings", MODE_PRIVATE).getString("target" + slot, null);
        Log.i(TAG, "Detected " + gestures[slot]);
        if (target == null) {
            updateStatus(gestures[slot] + " · Unassigned");
            return;
        }
        Intent intent;
        if (target.startsWith("settings:")) {
            intent = new Intent(target.substring("settings:".length()));
        } else {
            ComponentName component = ComponentName.unflattenFromString(target.substring("app:".length()));
            if (component == null) return;
            intent = Intent.makeMainActivity(component);
        }
        try {
            KeyguardManager keyguard = getSystemService(KeyguardManager.class);
            boolean requiresUnlock = keyguard.isKeyguardLocked() || keyguard.isDeviceLocked()
                || !getSystemService(android.os.PowerManager.class).isInteractive();
            Intent secured = new Intent(this, UnlockActionActivity.class)
                .putExtra(UnlockActionActivity.TARGET, intent)
                .putExtra(UnlockActionActivity.REQUEST_TIME, SystemClock.elapsedRealtime())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            Intent direct = requiresUnlock ? secured : intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (!ShortcutLauncherService.launch(direct)) {
                postShortcutNotification(secured);
                return;
            }
            String label = getSharedPreferences("mappings", MODE_PRIVATE).getString("label" + slot, "");
            updateStatus(gestures[slot] + " · " + label);
        } catch (RuntimeException error) {
            Log.w(TAG, "Could not open mapped action", error);
            updateStatus(gestures[slot] + " · Could not open action");
        }
    }

    private void postShortcutNotification(Intent secured) {
        NotificationManager notifications = getSystemService(NotificationManager.class);
        notifications.createNotificationChannel(new NotificationChannel(
            SHORTCUT_CHANNEL, "Plus Key shortcuts", NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent open = PendingIntent.getActivity(this, SHORTCUT_NOTIFICATION, secured,
            PendingIntent.FLAG_CANCEL_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        notifications.notify(SHORTCUT_NOTIFICATION, new Notification.Builder(this, SHORTCUT_CHANNEL)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Open your Plus Key shortcut")
            .setContentText("Tap to open your mapped action.")
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setTimeoutAfter(30_000)
            .build());
    }

    private void cancelShortcutNotification() {
        getSystemService(NotificationManager.class).cancel(SHORTCUT_NOTIFICATION);
    }

    private void updateStatus(String message) {
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("listener", "Plus Key listener", NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MapperActivity.class),
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        startForeground(1, new Notification.Builder(this, "listener").setContentTitle("Plus Key Mapper")
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentText(message).setSmallIcon(android.R.drawable.ic_media_play).setOngoing(true)
            .setContentIntent(open).build());
    }

    @Override public void onDestroy() {
        running = false;
        isListening = false;
        ListeningWidget.refresh(this);
        cancelShortcutNotification();
        handler.removeCallbacksAndMessages(null);
        Process process = logcat;
        if (process != null) process.destroy();
        super.onDestroy();
    }
}
