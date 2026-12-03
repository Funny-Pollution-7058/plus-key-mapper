package local.pluskey.mapper;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

public final class WidgetToggleActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (KeyListener.isListening) {
            stopService(new Intent(this, KeyListener.class));
        } else {
            ListeningWidget.refresh(this);
            MapperActivity.startFromWidget = true;
            startActivity(new Intent(this, MapperActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        }
        finish();
    }
}
