package com.ansub.tvhome.grid;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.graphics.Color;
import android.content.pm.ResolveInfo;
import android.provider.Settings;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ImageButton;
import com.ansub.tvhome.LineIcon;
import android.widget.LinearLayout;
import android.widget.GridLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.TextClock;
import android.text.TextUtils;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Collections;
import java.util.List;

public final class GridHome extends Activity {
    private static final String PATCHWALL = "com.mitv.tvhome.atv";
    private static final int DEFAULT_COLUMNS = 6;
    private static final int DEFAULT_ROWS = 2;
    private static final String COLUMNS = "columns";
    private static final String ROWS = "rows";
    private static final int PANEL = 0xff171d26;
    private static final int CONTROL = 0xff252e39;
    private static final int LINE = 0xff35414e;
    private static final int INK = 0xfff1f4f7;
    private static final int MUTED = 0xffadb8c6;
    private static final int MINT = 0xff9ff9df;
    private static final int SELECTED = 0xff294941;
    private String selected;
    private Typeface font;
    private LinearLayout scene;

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) selected = state.getString("selected");
        scene = new LinearLayout(this);
        scene.setOrientation(LinearLayout.VERTICAL);
        scene.setBackground(new LayerDrawable(new Drawable[]{
                new ColorDrawable(0xff101724), glow(0xff393659, .08f, .90f, .55f),
                glow(0xff234c50, .77f, .74f, .59f)}));
        font = Typeface.createFromAsset(getAssets(), "Inter-SemiBold.ttf");
        setContentView(scene);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("selected", selected);
    }

    @Override protected void onResume() {
        super.onResume();
        renderHome();
    }

    private void renderHome() {
        String restore = selected;
        int columns = getPreferences(0).getInt(COLUMNS, DEFAULT_COLUMNS);
        int rows = getPreferences(0).getInt(ROWS, DEFAULT_ROWS);
        scene.removeAllViews();
        LinearLayout header = new LinearLayout(this);
        int width = getResources().getDisplayMetrics().widthPixels;
        int height = getResources().getDisplayMetrics().heightPixels;
        header.setPadding(width / 20, Math.round(height * .07f), width / 20, 0);
        header.setGravity(Gravity.CENTER_VERTICAL);
        scene.addView(header, -1, -2);
        TextClock clock = new TextClock(this);
        clock.setTextColor(Color.WHITE);
        clock.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, width * .068f);
        clock.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        clock.setIncludeFontPadding(false);
        clock.setFormat12Hour("h:mm");
        clock.setFormat24Hour("HH:mm");
        clock.setLetterSpacing(-.055f);
        header.addView(clock, new LinearLayout.LayoutParams(0, -2, 1));
        control(header, "Wi-Fi", LineIcon.wifi(), () -> open(new Intent(Settings.ACTION_WIFI_SETTINGS)));
        control(header, "Settings", LineIcon.settings(), this::showSettings);
        control(header, "Disable PatchWall", LineIcon.block(), this::patchWallSettings);
        control(header, "Version", LineIcon.versions(), this::versions);
        View add = control(header, "Add apps", LineIcon.add(), this::addApps);
        ScrollView screen = new ScrollView(this);
        screen.setFillViewport(true);
        screen.setVerticalScrollBarEnabled(false);
        int ringSpace = Math.round(width * .006f);
        int gap = Math.round(width * .015f);
        int side = Math.round(width * .073f) - ringSpace;
        int bannerWidth = (width - 2 * (side + ringSpace) - (columns - 1) * gap) / columns;
        int margin = Math.max(0, gap / 2 - ringSpace);
        int bottom = Math.round(height * .161f) - ringSpace - margin;
        header.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int maxBannerHeight = (height - header.getMeasuredHeight() - bottom - dp(12)) / rows
                - 2 * (ringSpace + margin);
        int bannerHeight = Math.max(1, Math.min(Math.round(bannerWidth / 1.79f), maxBannerHeight));
        int rowHeight = bannerHeight + 2 * (ringSpace + margin);
        screen.setPadding(side - margin, 0, side - margin, 0);
        screen.setVerticalFadingEdgeEnabled(false);
        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        screen.addView(center);
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(columns);
        grid.setClipChildren(false);
        center.addView(grid);
        View focus = null;
        PackageManager pm = getPackageManager();
            for (String pkg : packages()) {
                Intent intent = pm.getLeanbackLaunchIntentForPackage(pkg);
                if (intent == null) intent = pm.getLaunchIntentForPackage(pkg);
                if (intent == null) continue;
                try {
                    LinearLayout tile = new LinearLayout(this);
                    tile.setOrientation(LinearLayout.VERTICAL);
                    tile.setPadding(ringSpace, ringSpace, ringSpace, ringSpace);
                    tile.setBackgroundColor(Color.TRANSPARENT);
                    CharSequence name = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0));
                    tile.setContentDescription(name);
                    ImageView face = new ImageView(this);
                    Drawable banner = pm.getActivityBanner(intent);
                    if (banner == null) banner = pm.getApplicationBanner(pkg);
                    face.setImageDrawable(banner == null ? pm.getApplicationIcon(pkg) : banner);
                    face.setScaleType(banner == null ? ImageView.ScaleType.FIT_CENTER : ImageView.ScaleType.CENTER_CROP);
                    if (banner == null) face.setPadding(dp(10), dp(10), dp(10), dp(10));
                    GradientDrawable backing = new GradientDrawable();
                    backing.setColor(0xff242935);
                    backing.setCornerRadius(dp(10));
                    face.setBackground(backing);
                    face.setClipToOutline(true);
                    tile.addView(face, new LinearLayout.LayoutParams(-1, 0, 1));
                    tile.setFocusable(true);
                    tile.setOnFocusChangeListener((view, active) -> {
                        view.setBackground(active ? highlight() : null);
                        view.setElevation(dp(active ? 9 : 3));
                        if (active) selected = pkg;
                    });
                    final Intent launch = intent;
                    tile.setOnClickListener(view -> {
                        try { startActivity(launch); }
                        catch (ActivityNotFoundException | SecurityException e) {
                            Toast.makeText(this, "App unavailable", Toast.LENGTH_SHORT).show();
                        }
                    });
                    GridLayout.LayoutParams params = new GridLayout.LayoutParams();
                    params.width = bannerWidth + 2 * ringSpace;
                    params.height = bannerHeight + 2 * ringSpace;
                    params.setMargins(margin, margin, margin, margin);
                    grid.addView(tile, params);
                    tile.setId(View.generateViewId());
                    if (focus == null || pkg.equals(restore)) focus = tile;
                } catch (PackageManager.NameNotFoundException ignored) { /* Removed during refresh. */ }
            }
        int appCount = grid.getChildCount();
        int shortcuts = header.getChildCount() - 1; // The clock is not a shortcut.
        for (int index = 0; index < appCount; index++) {
            View tile = grid.getChildAt(index);
            if (index < columns) {
                int shortcutIndex = index * (shortcuts - 1) / (columns - 1);
                View shortcut = header.getChildAt(shortcutIndex + 1);
                tile.setNextFocusUpId(shortcut.getId());
            } else {
                tile.setNextFocusUpId(grid.getChildAt(index - columns).getId());
            }
            int nextRow = (index / columns + 1) * columns;
            if (nextRow < appCount) {
                // Down from any column can enter a partially filled last row.
                int next = Math.min(index + columns, appCount - 1);
                tile.setNextFocusDownId(grid.getChildAt(next).getId());
            }
        }
        for (int index = 0; index < shortcuts && appCount > 0; index++) {
            int column = Math.round(index * (columns - 1f) / (shortcuts - 1));
            header.getChildAt(index + 1).setNextFocusDownId(grid.getChildAt(Math.min(column, appCount - 1)).getId());
        }
        if (focus == null) {
            TextView empty = new TextView(this);
            empty.setText("No configured apps are installed.");
            grid.addView(empty);
        }
        scene.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1));
        LinearLayout.LayoutParams viewport = new LinearLayout.LayoutParams(-1, rows * rowHeight);
        viewport.bottomMargin = bottom;
        scene.addView(screen, viewport);
        screen.setVerticalScrollBarEnabled(appCount > rows * columns);
        View headerFocus = restore == null ? null : header.findViewWithTag(restore);
        if (headerFocus != null) headerFocus.requestFocus();
        else if (focus != null) focus.requestFocus();
        else add.requestFocus();
    }

    private LinkedHashSet<String> packages() {
        LinkedHashSet<String> packages = new LinkedHashSet<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(getAssets().open("apps.txt"), "UTF-8"))) {
            String line;
            while ((line = reader.readLine()) != null) packages.add(line.trim());
        } catch (IOException e) { throw new IllegalStateException("Missing bundled app list", e); }
        String extra = getPreferences(0).getString("added", "");
        if (!extra.isEmpty()) Collections.addAll(packages, extra.split(","));
        return packages;
    }

    private View control(LinearLayout row, String title, Drawable icon, Runnable action) {
        ImageButton button = new ImageButton(this);
        button.setId(View.generateViewId());
        button.setImageDrawable(icon);
        button.setContentDescription(title);
        button.setTag(title);
        button.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int width = getResources().getDisplayMetrics().widthPixels;
        int inset = Math.round(width * .009f);
        button.setPadding(inset, inset, inset, inset);
        button.setFocusable(true);
        GradientDrawable resting = new GradientDrawable();
        resting.setColor(0x10ffffff);
        resting.setCornerRadius(width * .0115f);
        button.setBackground(resting);
        button.setOnFocusChangeListener((v, active) -> {
            v.setBackground(active ? highlight() : resting);
            if (active) selected = title;
        });
        button.setOnClickListener(v -> action.run());
        int size = Math.round(width * .038f);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
        params.leftMargin = Math.round(width * .008f);
        row.addView(button, params);
        return button;
    }

    private void open(Intent intent) {
        try { startActivity(intent); }
        catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, "Unavailable on this TV", Toast.LENGTH_SHORT).show();
        }
    }

    private void showSettings() {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout panel = modalPanel("Grid settings");
        TextView hint = modalText("Changes save automatically", 14, MUTED);
        hint.setTypeface(Typeface.DEFAULT);
        panel.addView(hint);
        View first = gridOptions(panel, "Visible rows", ROWS, DEFAULT_ROWS, 1, 4);
        gridOptions(panel, "Apps per row", COLUMNS, DEFAULT_COLUMNS, 4, 8);

        divider(panel);
        LinearLayout footer = new LinearLayout(this);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        TextView tvSettings = settingsButton("TV settings");
        tvSettings.setOnClickListener(v -> {
            dialog.dismiss();
            open(new Intent(Settings.ACTION_SETTINGS));
        });
        footer.addView(tvSettings, dp(112), dp(44));
        footer.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        TextView done = settingsButton("Done");
        done.setActivated(true);
        styleSettingsButton(done);
        done.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams doneSize = new LinearLayout.LayoutParams(dp(88), dp(44));
        footer.addView(done, doneSize);
        LinearLayout.LayoutParams footerSize = new LinearLayout.LayoutParams(-1, -2);
        footerSize.topMargin = dp(16);
        panel.addView(footer, footerSize);
        showPanel(dialog, panel, modalWidth());
        first.requestFocus();
    }

    private View gridOptions(LinearLayout panel, String title, String key, int fallback, int min, int max) {
        divider(panel);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowSize = new LinearLayout.LayoutParams(-1, -2);
        rowSize.topMargin = dp(12);
        panel.addView(row, rowSize);
        TextView label = modalText(title, 16, INK);
        row.addView(label, dp(152), -2);
        LinearLayout choices = new LinearLayout(this);
        row.addView(choices, new LinearLayout.LayoutParams(0, -2, 1));
        int current = getPreferences(0).getInt(key, fallback);
        for (int number = min; number <= max; number++) {
            final int value = number;
            TextView option = settingsButton(String.valueOf(value));
            option.setOnClickListener(v -> {
                getPreferences(0).edit().putInt(key, value).apply();
                for (int i = 0; i < choices.getChildCount(); i++) {
                    markChoice((TextView) choices.getChildAt(i), title, min + i, min + i == value);
                }
                renderHome();
            });
            markChoice(option, title, value, value == current);
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0, dp(44), 1);
            if (value > min) size.leftMargin = dp(8);
            choices.addView(option, size);
        }
        return choices.getChildAt(current - min);
    }

    private TextView settingsButton(String label) {
        TextView button = modalText(label, 15, INK);
        button.setGravity(Gravity.CENTER);
        button.setFocusable(true);
        styleSettingsButton(button);
        button.setOnFocusChangeListener((v, active) -> styleSettingsButton((TextView) v));
        return button;
    }

    private void markChoice(TextView option, String label, int value, boolean selected) {
        option.setSelected(selected);
        styleSettingsButton(option);
        option.setContentDescription(label + ": " + value + (selected ? ", selected" : ""));
    }

    private void styleSettingsButton(TextView button) {
        int fill = button.isActivated() ? MINT : button.isSelected() ? SELECTED : CONTROL;
        button.setTextColor(button.isActivated() ? PANEL : button.isSelected() ? MINT : INK);
        boolean focused = button.hasFocus();
        button.setBackground(shape(fill, 8, focused ? 2 : 0,
                button.isActivated() ? INK : MINT));
    }

    private void divider(LinearLayout panel) {
        View divider = new View(this);
        divider.setBackgroundColor(LINE);
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, dp(1));
        size.topMargin = dp(16);
        panel.addView(divider, size);
    }

    private void patchWallSettings() {
        try {
            if (getPackageManager().getApplicationInfo(PATCHWALL, 0).enabled) {
                open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", PATCHWALL, null)));
                Toast.makeText(this, "Select Disable in PatchWall app info", Toast.LENGTH_LONG).show();
                return;
            }
            Toast.makeText(this, "PatchWall is already disabled", Toast.LENGTH_LONG).show();
        } catch (PackageManager.NameNotFoundException absent) {
            Toast.makeText(this, "PatchWall is not installed for this profile", Toast.LENGTH_LONG).show();
        }
    }

    private void versions() {
        String[] names = {"Grid · current Home", "v3 · Couch TV", "v2 · Scenic dock", "v1 · Classic home"};
        new AlertDialog.Builder(this).setTitle("Open layout · Home returns to Grid")
                .setItems(names, (dialog, index) -> {
                    if (index != 0) open(new Intent().setClassName("com.ansub.tvhome", "com.ansub.tvhome.MainActivity")
                            .putExtra("options", "version=v" + (4 - index))
                            .putExtra("overlook-rebuild", true));
                }).show();
    }

    private void addApps() {
        PackageManager pm = getPackageManager();
        LinkedHashSet<String> seen = packages();
        List<ResolveInfo> choices = new ArrayList<>();
        for (String category : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            for (ResolveInfo app : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(category), 0)) {
                if (seen.add(app.activityInfo.packageName)) choices.add(app);
            }
        }
        Collections.sort(choices, new ResolveInfo.DisplayNameComparator(pm));
        if (choices.isEmpty()) {
            Toast.makeText(this, "All available apps are already in the grid", Toast.LENGTH_SHORT).show();
            return;
        }
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout panel = modalPanel("Add to grid");
        int width = modalWidth();
        int cellWidth = (width - dp(48)) / 3;
        ScrollView scroll = new ScrollView(this);
        GridLayout cards = new GridLayout(this);
        cards.setColumnCount(3);
        scroll.addView(cards);
        int rows = (choices.size() + 2) / 3;
        int viewport = Math.min(rows * dp(94), getResources().getDisplayMetrics().heightPixels / 2);
        LinearLayout.LayoutParams listParams = new LinearLayout.LayoutParams(-1, viewport);
        listParams.topMargin = dp(12);
        panel.addView(scroll, listParams);
        for (ResolveInfo app : choices) {
            TextView card = new TextView(this);
            card.setText(app.loadLabel(pm));
            card.setTextColor(Color.WHITE);
            card.setTextSize(14);
            card.setTypeface(font);
            card.setSingleLine();
            card.setEllipsize(TextUtils.TruncateAt.END);
            card.setGravity(Gravity.CENTER);
            card.setPadding(dp(8), dp(10), dp(8), dp(6));
            Drawable icon = app.loadIcon(pm);
            icon.setBounds(0, 0, dp(36), dp(36));
            card.setCompoundDrawables(null, icon, null, null);
            card.setBackground(surface(false));
            card.setFocusable(true);
            card.setOnFocusChangeListener((view, active) -> view.setBackground(surface(active)));
            card.setOnClickListener(view -> {
                String pkg = app.activityInfo.packageName;
                String added = getPreferences(0).getString("added", "");
                getPreferences(0).edit().putString("added", added.isEmpty() ? pkg : added + "," + pkg).apply();
                selected = pkg;
                dialog.dismiss();
                renderHome();
            });
            GridLayout.LayoutParams cell = new GridLayout.LayoutParams();
            cell.width = cellWidth - 2 * dp(5);
            cell.height = dp(94) - 2 * dp(5);
            cell.setMargins(dp(5), dp(5), dp(5), dp(5));
            cards.addView(card, cell);
        }
        TextView hint = new TextView(this);
        hint.setText("OK to add   ·   Back to close");
        hint.setTextColor(MUTED);
        hint.setPadding(0, dp(10), 0, 0);
        panel.addView(hint);
        showPanel(dialog, panel, width);
        cards.getChildAt(0).requestFocus();
    }

    private int modalWidth() {
        return Math.min(dp(560), getResources().getDisplayMetrics().widthPixels - dp(48));
    }

    private TextView modalText(String text, int size, int color) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextSize(size);
        label.setTypeface(font);
        label.setTextColor(color);
        return label;
    }

    private LinearLayout modalPanel(String heading) {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(24), dp(24), dp(24), dp(24));
        panel.setBackground(shape(PANEL, 16, 1, LINE));
        panel.addView(modalText(heading, 24, INK));
        return panel;
    }

    private void showPanel(Dialog dialog, LinearLayout panel, int width) {
        dialog.setContentView(panel);
        dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        dialog.getWindow().setLayout(width, -2);
        dialog.getWindow().setDimAmount(0.72f);
        dialog.show();
    }

    private GradientDrawable glow(int color, float x, float y, float radius) {
        GradientDrawable glow = new GradientDrawable();
        glow.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        glow.setColors(new int[]{color, color & 0x00ffffff});
        glow.setGradientCenter(x, y);
        glow.setGradientRadius(getResources().getDisplayMetrics().widthPixels * radius);
        return glow;
    }

    private GradientDrawable highlight() {
        return shape(Color.TRANSPARENT, 13, 3, MINT);
    }

    private GradientDrawable surface(boolean focused) {
        return shape(CONTROL, 8, focused ? 2 : 0, MINT);
    }

    private GradientDrawable shape(int fill, int radius, int stroke, int outline) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(radius));
        drawable.setStroke(dp(stroke), outline);
        return drawable;
    }

    @Override public void onBackPressed() { /* Stay on Home. */ }
}
