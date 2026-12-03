package local.pluskey.mapper;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.view.accessibility.AccessibilityEvent;

public final class ShortcutLauncherService extends AccessibilityService {
    private static ShortcutLauncherService connected;

    static boolean isConnected() {
        return connected != null;
    }

    static boolean launch(Intent intent) {
        if (connected == null) return false;
        connected.startActivity(intent);
        return true;
    }

    @Override protected void onServiceConnected() {
        connected = this;

    }

    @Override public boolean onUnbind(Intent intent) {
        disconnect();
        return super.onUnbind(intent);
    }

    @Override public void onDestroy() {
        disconnect();
        super.onDestroy();
    }

    private void disconnect() {
        if (connected != this) return;
        connected = null;

    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {}
    @Override public void onInterrupt() {}
}
