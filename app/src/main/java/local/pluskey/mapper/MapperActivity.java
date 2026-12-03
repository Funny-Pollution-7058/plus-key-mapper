package local.pluskey.mapper;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.app.NotificationManager;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Locale;

public final class MapperActivity extends Activity {
    static boolean startFromWidget;
    private static final int SURFACE = 0xff24272b;
    private static final int INK = 0xfffaf3eb;
    private static final int MUTED = 0xffb9b3af;
    private static final int COPPER = 0xffffa064;
    private static final int LINE = 0xff42464a;
    private static final String[] GESTURES = {"Single press", "Double press", "Long press", "Triple press"};
    private static final String[] MARKS = {"•", "••", "—", "•••"};
    private static final String[] SETTINGS_LABELS = {"Settings", "Wi-Fi", "Bluetooth", "Display", "Sound", "Battery", "Accessibility"};
    private static final String[] SETTINGS_ACTIONS = {
        Settings.ACTION_SETTINGS, Settings.ACTION_WIFI_SETTINGS, Settings.ACTION_BLUETOOTH_SETTINGS,
        Settings.ACTION_DISPLAY_SETTINGS, Settings.ACTION_SOUND_SETTINGS,
        Settings.ACTION_BATTERY_SAVER_SETTINGS, Settings.ACTION_ACCESSIBILITY_SETTINGS
    };
    private final Handler handler = new Handler(android.os.Looper.getMainLooper());
    private LinearLayout content;
    private TextView listenerLabel;
    private TextView listenerButton;
    private FrameLayout listenerTrack;
    private final Runnable refreshState = new Runnable() {
        @Override public void run() {
            updateListening();
            handler.postDelayed(this, 350);
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackground(gradient(0, 0xff303439, 0xff1a1b1f, 0));
        content = column();
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            android.graphics.Insets safe = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return insets;
        });
        content.setPadding(dp(22), dp(18), dp(22), dp(24));
        scroll.addView(content);
        setContentView(scroll);
    }

    @Override public void onResume() {
        super.onResume();
        render();
        ListeningWidget.refresh(this);
        if (startFromWidget) {
            startFromWidget = false;
            if (!KeyListener.isListening) toggleListener();
        }
        handler.post(refreshState);
    }

    @Override public void onPause() {
        handler.removeCallbacks(refreshState);
        super.onPause();
    }

    private void render() {
        content.removeAllViews();
        LinearLayout header = row();
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.mapper_icon);
        icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        icon.setBackground(gradient(13, SURFACE, SURFACE, 0));
        icon.setClipToOutline(true);
        header.addView(icon, new LinearLayout.LayoutParams(dp(48), dp(48)));
        TextView title = text("Plus Key Mapper", 24, INK, true);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(0, -2, 1);
        titleParams.leftMargin = dp(13);
        header.addView(title, titleParams);
        add(content, header, 0);

        LinearLayout status = column();
        status.setGravity(Gravity.CENTER_HORIZONTAL);
        status.setPadding(dp(18), dp(21), dp(18), dp(20));
        status.setBackground(gradient(27, 0xff34393e, 0xff202226, LINE));
        status.setElevation(dp(5));
        listenerLabel = text("", 15, INK, true);
        status.addView(listenerLabel);
        listenerTrack = new FrameLayout(this);
        listenerTrack.setOnClickListener(view -> toggleListener());
        listenerTrack.setFocusable(true);
        listenerButton = text("", 16, INK, true);
        listenerButton.setGravity(Gravity.CENTER);
        listenerButton.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        listenerButton.setElevation(dp(5));
        listenerTrack.addView(listenerButton);
        LinearLayout.LayoutParams control = new LinearLayout.LayoutParams(dp(205), dp(81));
        control.topMargin = dp(15);
        status.addView(listenerTrack, control);
        TextView stateHint = text("If your phone is locked, unlock it to open the mapped action.", 13, MUTED, false);
        stateHint.setGravity(Gravity.CENTER);
        add(status, stateHint, 12);
        add(content, status, 23);
        updateListening();

        add(content, text("Button actions", 21, INK, true), 25);
        for (int slot = 0; slot < GESTURES.length; slot++) add(content, gestureCard(slot), 10);

        boolean logAccess = checkSelfPermission(Manifest.permission.READ_LOGS) == PackageManager.PERMISSION_GRANTED;
        boolean notifications = getSystemService(NotificationManager.class).areNotificationsEnabled();
        if (!logAccess || !notifications) {
            add(content, text("Setup", 19, INK, true), 24);
        }
        if (!logAccess) {
            TextView command = text("Grant log access over USB\nadb shell pm grant local.pluskey.mapper android.permission.READ_LOGS", 13, MUTED, false);
            command.setTextIsSelectable(true);
            add(content, command, 8);
        }
        if (!notifications) {
            add(content, button("Enable shortcut notifications", this::enableNotifications), 8);
        }
        AppWidgetManager widgets = AppWidgetManager.getInstance(this);
        if (widgets.isRequestPinAppWidgetSupported()) {
            add(content, button("Add Home screen widget", () ->
                widgets.requestPinAppWidget(new ComponentName(this, ListeningWidget.class), null, null)), 19);
        }
        boolean overlayFree = ShortcutLauncherService.isConnected();
        add(content, button(overlayFree ? "Direct launches enabled" : "Enable direct launches",
            () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))), 8);
        add(content, text("Without the Accessibility service, press the Plus Key and tap the shortcut notification.", 13, MUTED, false), 8);
        add(content, text("Keep the OnePlus Plus Key action set to None.", 13, MUTED, false), 19);
    }

    private void updateListening() {
        if (listenerLabel == null) return;
        boolean active = KeyListener.isListening;
        String label = active ? "Listening on" : "Listening stopped";
        if (label.contentEquals(listenerLabel.getText())) return;
        listenerLabel.setText(label);
        listenerLabel.setTextColor(active ? COPPER : MUTED);
        listenerButton.setText(active ? "■  Stop" : "▶  Start");
        listenerTrack.setContentDescription(active ? "Stop listening" : "Start listening");
        listenerTrack.setBackground(interactive(44, active ? 0xffffa064 : 0xff15171a,
            active ? 0xffc44829 : 0xff303338, active ? 0xffe17c4c : 0xff494e53));
        FrameLayout.LayoutParams cap = new FrameLayout.LayoutParams(dp(113), dp(65),
            Gravity.CENTER_VERTICAL | (active ? Gravity.END : Gravity.START));
        cap.setMarginStart(dp(8));
        cap.setMarginEnd(dp(8));
        listenerButton.setLayoutParams(cap);
        listenerButton.setBackground(gradient(37, 0xff41474c, 0xff202226, 0xff4d5155));
    }

    private View gestureCard(int slot) {
        LinearLayout card = row();
        card.setPadding(dp(13), dp(11), dp(16), dp(11));
        card.setBackground(interactive(21, 0xff353a40, 0xff232529, LINE));
        card.setElevation(dp(3));
        TextView mark = text(MARKS[slot], 19, COPPER, true);
        mark.setGravity(Gravity.CENTER);
        mark.setBackground(gradient(17, 0xff34383d, 0xff1d1f22, 0xff494c50));
        mark.setElevation(dp(2));
        card.addView(mark, new LinearLayout.LayoutParams(dp(47), dp(47)));
        LinearLayout details = column();
        LinearLayout.LayoutParams detailsParams = new LinearLayout.LayoutParams(0, -2, 1);
        detailsParams.setMarginStart(dp(13));
        detailsParams.setMarginEnd(dp(8));
        card.addView(details, detailsParams);
        add(details, text(GESTURES[slot], 16, INK, true), 0);
        String label = getSharedPreferences("mappings", MODE_PRIVATE).getString("label" + slot, "Choose an action");
        TextView subtitle = text(label, 13, MUTED, false);
        subtitle.setMaxLines(1);
        subtitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        add(details, subtitle, 3);
        card.addView(text("›", 22, COPPER, false));
        card.setContentDescription(GESTURES[slot] + ", " + label);
        card.setFocusable(true);
        card.setOnClickListener(view -> choose(slot));
        return card;
    }

    private void toggleListener() {
        if (KeyListener.isListening) {
            stopService(new Intent(this, KeyListener.class));
        } else if (checkSelfPermission(Manifest.permission.READ_LOGS) == PackageManager.PERMISSION_GRANTED) {
            if (ShortcutLauncherService.isConnected()
                    || getSystemService(NotificationManager.class).areNotificationsEnabled()) {
                startForegroundService(new Intent(this, KeyListener.class));
            } else {
                enableNotifications();
            }
        } else {
            android.widget.Toast.makeText(this, "Grant log access using the USB command in Setup.", android.widget.Toast.LENGTH_LONG).show();
        }
    }

    private void enableNotifications() {
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        } else {
            startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
        }
    }

    private void choose(int slot) {
        Dialog dialog = new Dialog(this);
        LinearLayout sheet = column();
        sheet.setPadding(dp(19), dp(13), dp(19), dp(14));
        sheet.setBackground(gradient(28, 0xff34393e, 0xff202226, LINE));
        View grab = new View(this);
        grab.setBackground(gradient(4, 0xff6b6662, 0xff6b6662, 0));
        LinearLayout.LayoutParams handle = new LinearLayout.LayoutParams(dp(38), dp(4));
        handle.gravity = Gravity.CENTER_HORIZONTAL;
        sheet.addView(grab, handle);
        add(sheet, text(GESTURES[slot], 13, COPPER, true), 14);
        add(sheet, text("Choose an action", 26, INK, true), 3);

        ArrayList<Choice> apps = new ArrayList<>();
        PackageManager manager = getPackageManager();
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo app : manager.queryIntentActivities(launcher, 0)) {
            if (getPackageName().equals(app.activityInfo.packageName)) continue;
            ComponentName component = new ComponentName(app.activityInfo.packageName, app.activityInfo.name);
            apps.add(new Choice(app.loadLabel(manager).toString(), "app:" + component.flattenToString(), app));
        }
        apps.sort(Comparator.comparing(choice -> choice.label, String.CASE_INSENSITIVE_ORDER));
        ArrayList<Choice> settings = new ArrayList<>();
        for (int i = 0; i < SETTINGS_LABELS.length; i++) {
            settings.add(new Choice(SETTINGS_LABELS[i], "settings:" + SETTINGS_ACTIONS[i], null));
        }

        EditText search = new EditText(this);
        search.setSingleLine();
        search.setTextSize(15);
        search.setTextColor(INK);
        search.setHintTextColor(MUTED);
        search.setPadding(dp(16), dp(10), dp(16), dp(10));
        search.setBackground(gradient(24, 0xff17181a, 0xff17181a, LINE));
        search.setHint("Search apps");
        ListView results = new ListView(this);
        results.setDivider(new ColorDrawable(0xff383434));
        results.setDividerHeight(dp(1));
        results.setKeyboardNavigationCluster(true);
        String selected = getSharedPreferences("mappings", MODE_PRIVATE).getString("target" + slot, "");
        ArrayList<Choice> filtered = new ArrayList<>(apps);
        ArrayAdapter<Choice> adapter = new ArrayAdapter<Choice>(this, 0, filtered) {
            @Override public View getView(int index, View old, android.view.ViewGroup parent) {
                Choice choice = getItem(index);
                LinearLayout line = row();
                line.setPadding(dp(5), dp(8), dp(5), dp(8));
                ImageView image = new ImageView(MapperActivity.this);
                if (choice.app == null) image.setImageResource(android.R.drawable.ic_menu_manage);
                else image.setImageDrawable(choice.app.loadIcon(manager));
                line.addView(image, new LinearLayout.LayoutParams(dp(32), dp(32)));
                TextView label = text(choice.label, 16, INK, false);
                LinearLayout.LayoutParams name = new LinearLayout.LayoutParams(0, -2, 1);
                name.leftMargin = dp(13);
                line.addView(label, name);
                boolean current = selected.equals(choice.target);
                TextView dot = text(current ? "◉" : "○", 22, current ? COPPER : MUTED, false);
                line.addView(dot);
                return line;
            }
        };
        results.setAdapter(adapter);
        results.setOnItemClickListener((parent, view, position, id) -> {
            Choice choice = adapter.getItem(position);
            save(slot, choice.label, choice.target);
            dialog.dismiss();
        });

        final boolean[] showingSettings = {false};
        Runnable filter = () -> {
            String query = search.getText().toString().trim().toLowerCase(Locale.ROOT);
            filtered.clear();
            for (Choice choice : showingSettings[0] ? settings : apps) {
                if (choice.label.toLowerCase(Locale.ROOT).contains(query)) filtered.add(choice);
            }
            adapter.notifyDataSetChanged();
            results.setSelection(0);
        };
        if (slot == 1 || slot == 3) {
            LinearLayout tabs = row();
            TextView appTab = button("Apps", () -> { showingSettings[0] = false; search.setHint("Search apps"); filter.run(); });
            TextView settingsTab = button("Settings", () -> { showingSettings[0] = true; search.setHint("Search settings"); filter.run(); });
            tabs.addView(appTab, new LinearLayout.LayoutParams(0, -2, 1));
            LinearLayout.LayoutParams second = new LinearLayout.LayoutParams(0, -2, 1);
            second.leftMargin = dp(8);
            tabs.addView(settingsTab, second);
            add(sheet, tabs, 12);
        }
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { filter.run(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        add(sheet, search, 12);
        LinearLayout.LayoutParams listLayout = new LinearLayout.LayoutParams(-1, 0, 1);
        listLayout.topMargin = dp(6);
        sheet.addView(results, listLayout);
        if (!selected.isEmpty()) {
            add(sheet, button("Clear mapping", () -> { save(slot, null, null); dialog.dismiss(); }), 5);
        }
        sheet.setFocusableInTouchMode(true);
        sheet.requestFocus();
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(sheet);
        Window window = dialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setGravity(Gravity.BOTTOM);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dialog.show();
        window.setLayout(-1, (int) (getResources().getDisplayMetrics().heightPixels * 0.70));
    }

    private void save(int slot, String label, String target) {
        getSharedPreferences("mappings", MODE_PRIVATE).edit().putString("label" + slot, label)
            .putString("target" + slot, target).apply();
        render();
    }

    private LinearLayout column() {
        LinearLayout view = new LinearLayout(this);
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }

    private LinearLayout row() {
        LinearLayout view = new LinearLayout(this);
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }

    private void add(LinearLayout parent, View view, int gap) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(gap);
        parent.addView(view, params);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        if (bold) text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return text;
    }

    private TextView button(String title, Runnable action) {
        TextView button = text(title, 14, COPPER, true);
        button.setMinHeight(dp(46));
        button.setGravity(Gravity.CENTER);
        button.setBackground(interactive(14, SURFACE, SURFACE, LINE));
        button.setOnClickListener(view -> action.run());
        button.setFocusable(true);
        return button;
    }

    private GradientDrawable gradient(int radius, int top, int bottom, int border) {
        GradientDrawable drawable = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{top, bottom});
        drawable.setCornerRadius(dp(radius));
        if (border != 0) drawable.setStroke(dp(1), border);
        return drawable;
    }

    private RippleDrawable interactive(int radius, int top, int bottom, int border) {
        return new RippleDrawable(ColorStateList.valueOf(0x32ffffff), gradient(radius, top, bottom, border), null);
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static final class Choice {
        final String label;
        final String target;
        final ResolveInfo app;

        Choice(String label, String target, ResolveInfo app) {
            this.label = label;
            this.target = target;
            this.app = app;
        }
    }
}
