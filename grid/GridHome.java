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
        header.addView(clock, new LinearLayout.LayoutParams(0, -2, 1));
        control(header, "Wi-Fi", LineIcon.wifi(), () -> open(new Intent(Settings.ACTION_WIFI_SETTINGS)));
        control(header, "Settings", LineIcon.settings(), () -> open(new Intent(Settings.ACTION_SETTINGS)));
        control(header, "Disable PatchWall", LineIcon.block(), this::patchWallSettings);
        control(header, "Version", LineIcon.versions(), this::versions);
        control(header, "Add apps", LineIcon.add(), this::addApps);
        ScrollView screen = new ScrollView(this);
        screen.setFillViewport(true);
        screen.setVerticalScrollBarEnabled(false);
        int side = Math.round(width * .066f);
        screen.setPadding(side, dp(12), side, Math.round(height * .145f));
        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        screen.addView(center);
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(5);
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
                    tile.setPadding(dp(3), dp(3), dp(3), dp(3));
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
                        view.animate().scaleX(active ? 1.025f : 1f).scaleY(active ? 1.025f : 1f)
                                .setDuration(150).start();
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
                    params.width = (width - 2 * side) / 5 - 2 * dp(7);
                    params.height = (params.width - dp(6)) * 9 / 16 + dp(6);
                    params.setMargins(dp(7), dp(9), dp(7), dp(9));
                    grid.addView(tile, params);
                    if (focus == null || pkg.equals(restore)) focus = tile;
                } catch (PackageManager.NameNotFoundException ignored) { /* Removed during refresh. */ }
            }
        if (focus == null) {
            TextView empty = new TextView(this);
            empty.setText("No configured apps are installed.");
            grid.addView(empty);
        }
        scene.addView(screen, new LinearLayout.LayoutParams(-1, 0, 1));
        View headerFocus = restore == null ? null : header.findViewWithTag(restore);
        if (headerFocus != null) headerFocus.requestFocus();
        else if (focus != null) focus.requestFocus();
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

    private void control(LinearLayout row, String title, Drawable icon, Runnable action) {
        ImageButton button = new ImageButton(this);
        button.setImageDrawable(icon);
        button.setContentDescription(title);
        button.setTag(title);
        button.setScaleType(ImageView.ScaleType.FIT_CENTER);
        button.setPadding(dp(11), dp(11), dp(11), dp(11));
        button.setFocusable(true);
        button.setBackground(surface(false));
        button.setOnFocusChangeListener((v, active) -> {
            v.setBackground(surface(active));
            if (active) selected = title;
        });
        button.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(46), dp(46));
        params.leftMargin = dp(8);
        row.addView(button, params);
    }

    private void open(Intent intent) {
        try { startActivity(intent); }
        catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, "Unavailable on this TV", Toast.LENGTH_SHORT).show();
        }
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
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(24), dp(20), dp(24), dp(18));
        GradientDrawable background = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff334052, 0xff222838, 0xff181c28});
        background.setCornerRadius(dp(22));
        background.setStroke(dp(1), 0x55c1cde2);
        panel.setBackground(background);

        TextView title = new TextView(this);
        title.setText("Add to grid");
        title.setTextSize(24);
        title.setTypeface(font);
        title.setTextColor(Color.WHITE);
        panel.addView(title);

        int width = Math.min(dp(560), getResources().getDisplayMetrics().widthPixels - dp(48));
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
        hint.setTextColor(0xffbac5d8);
        hint.setPadding(0, dp(10), 0, 0);
        panel.addView(hint);
        dialog.setContentView(panel);
        dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        dialog.getWindow().setLayout(width, -2);
        dialog.getWindow().setDimAmount(0.72f);
        dialog.show();
        cards.getChildAt(0).requestFocus();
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
        GradientDrawable ring = new GradientDrawable();
        ring.setColor(Color.TRANSPARENT);
        ring.setCornerRadius(dp(13));
        ring.setStroke(dp(3), 0xff9ff9df);
        return ring;
    }

    private GradientDrawable surface(boolean focused) {
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                focused ? new int[]{0xff485364, 0xff353e50} : new int[]{0xe637404d, 0xea1c202a});
        shape.setCornerRadius(dp(13));
        shape.setStroke(dp(focused ? 2 : 1), focused ? Color.WHITE : 0x40ffffff);
        return shape;
    }

    @Override public void onBackPressed() { /* Stay on Home. */ }
}
