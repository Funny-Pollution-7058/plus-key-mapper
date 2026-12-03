package local.pluskey.mapper;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;
import android.view.Gravity;
import android.widget.TextView;

public final class UnlockActionActivity extends Activity {
    static final String TARGET = "target";
    static final String REQUEST_TIME = "request_time";
    private static final long MAX_REQUEST_AGE_MS = 30_000;
    private boolean requested;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        TextView message = new TextView(this);
        message.setText("Unlock to open your Plus Key action");
        message.setTextSize(18);
        message.setGravity(Gravity.CENTER);
        setContentView(message);
        message.postDelayed(this::finish, MAX_REQUEST_AGE_MS);
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (!focused || requested || isFinishing()) return;
        requested = true;
        if (!isCurrentRequest()) {
            finish();
            return;
        }
        KeyguardManager keyguard = getSystemService(KeyguardManager.class);
        if (!keyguard.isKeyguardLocked() && !keyguard.isDeviceLocked()) {
            openAction();
            return;
        }
        keyguard.requestDismissKeyguard(this, new KeyguardManager.KeyguardDismissCallback() {
            @Override public void onDismissSucceeded() { openAction(); }
            @Override public void onDismissCancelled() { finish(); }
            @Override public void onDismissError() { finish(); }
        });
    }

    private boolean isCurrentRequest() {
        long requestedAt = getIntent().getLongExtra(REQUEST_TIME, -1);
        return KeyListener.isListening && requestedAt >= 0
            && SystemClock.elapsedRealtime() - requestedAt < MAX_REQUEST_AGE_MS;
    }

    private void openAction() {
        KeyguardManager keyguard = getSystemService(KeyguardManager.class);
        Intent target = getIntent().getParcelableExtra(TARGET, Intent.class);
        if (!isFinishing() && isCurrentRequest() && target != null && !keyguard.isDeviceLocked()) {
            try {
                startActivity(target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (RuntimeException error) {
                Log.w("PlusKeyMapper", "Could not open action after unlock", error);
            }
        }
        finish();
    }
}
