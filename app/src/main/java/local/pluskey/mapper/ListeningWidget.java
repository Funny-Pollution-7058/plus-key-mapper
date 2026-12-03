package local.pluskey.mapper;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.SizeF;
import android.view.View;
import android.widget.RemoteViews;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ListeningWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        publish(context, manager, ids);
    }

    @Override public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager,
                                                    int id, Bundle options) {
        publish(context, manager, new int[]{id});
    }

    static void refresh(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, ListeningWidget.class));
        publish(context, manager, ids);
    }

    private static void publish(Context context, AppWidgetManager manager, int[] ids) {
        if (ids.length == 0) return;
        Intent toggle = new Intent(context, WidgetToggleActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        PendingIntent click = PendingIntent.getActivity(context, 0, toggle, PendingIntent.FLAG_IMMUTABLE);
        Map<SizeF, RemoteViews> sizes = new LinkedHashMap<>();
        boolean listening = KeyListener.isListening;
        sizes.put(new SizeF(112, 44), layout(context, click, listening, false));
        sizes.put(new SizeF(206, 44), layout(context, click, listening, true));
        manager.updateAppWidget(ids, new RemoteViews(sizes));
    }

    private static RemoteViews layout(Context context, PendingIntent click, boolean listening, boolean wide) {
        RemoteViews view = new RemoteViews(context.getPackageName(), R.layout.listening_widget);
        view.setViewVisibility(R.id.widget_title, wide ? View.VISIBLE : View.GONE);
        view.setViewVisibility(R.id.widget_icon, wide ? View.VISIBLE : View.GONE);
        view.setTextViewText(R.id.widget_action, listening ? "Stop" : "Start");
        view.setCompoundButtonChecked(R.id.widget_switch, listening);
        view.setContentDescription(android.R.id.background,
            listening ? "Plus Key Mapper listening. Stop." : "Plus Key Mapper stopped. Start.");
        view.setOnClickPendingIntent(android.R.id.background, click);
        view.setOnClickPendingIntent(R.id.widget_switch, click);
        return view;
    }
}
