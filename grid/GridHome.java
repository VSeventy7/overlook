package com.ansub.tvhome.grid;

import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.UnderlineSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import com.ansub.tvhome.LineIcon;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;

// Overlook Grid, dressed in the Blood editorial visual language:
// warm ink-black ground, printed grain, monospaced lowercase type, one red ink,
// hairline rules, red focus stamps and off-white focus outlines.
public final class GridHome extends Activity {
    private static final String PATCHWALL = "com.mitv.tvhome.atv";
    private static final int DEFAULT_COLUMNS = 6;
    private static final int DEFAULT_ROWS = 2;
    private static final String COLUMNS = "columns";
    private static final String ROWS = "rows";

    private static final int GROUND = 0xff090909;
    private static final int PANEL = 0xff0e0e0e;
    private static final int RAISED = 0xff151515;
    private static final int INK = 0xffecebe6;
    private static final int COPY = 0xffdfddd7;
    private static final int MUTED = 0xff8d8a84;
    private static final int DIM = 0xff625f5a;
    private static final int PAPER = 0xfff2f0eb;
    private static final int RED = 0xffdc1f3a;
    private static final int HOT = 0xffff4258;
    private static final int HAIRLINE = 0xff242424;
    private static final int HAIRLINE_SOFT = 0xff1d1d1d;
    private static final int TOOL_FILL = 0x59090909;
    private static final int TOOL_LINE = 0xff242424;
    private static final int TOOL_INK = 0xffaaa7a1;
    private static final float TILE_RATIO = 1.785f;

    private String selected;
    private String openTool;
    private Typeface regular;
    private Typeface bold;
    private Typeface italic;
    private LinearLayout scene;
    private FrameLayout layers;
    private LinearLayout toolbarBox;
    private View metaBar;
    private View toastBar;
    private TextView toolbarLabel;
    private View toolbarLabelAnchor;
    private TextView dateView;
    private ImageButton wifiButton;
    private View firstTile;
    private boolean appsChanged = true;
    private final Handler ticker = new Handler(Looper.getMainLooper());

    private final Runnable hideToast = new Runnable() {
        @Override public void run() {
            if (toastBar != null) {
                layers.removeView(toastBar);
                toastBar = null;
            }
        }
    };

    private final Runnable dateTick = new Runnable() {
        @Override public void run() {
            applyDate();
            long now = System.currentTimeMillis();
            ticker.postDelayed(this, 60000L - (now % 60000L) + 250L);
        }
    };

    private final BroadcastReceiver packageChanges = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            Uri data = intent.getData();
            if (data != null && packages().contains(data.getSchemeSpecificPart())) {
                appsChanged = true;
                if (hasWindowFocus()) renderHome();
            }
        }
    };

    private int wf(float fraction) {
        return Math.round(getResources().getDisplayMetrics().widthPixels * fraction);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private int ringWidthPx() {
        return Math.max(2, Math.round(wf(.0016f)));
    }

    private int ringGapPx() {
        return Math.max(2, Math.round(wf(.0015f)));
    }

    private float hairlinePx() {
        return Math.max(1f, wf(.0008f));
    }

    private static String spaced(int number) {
        return String.format(Locale.US, "%02d", number);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) selected = state.getString("selected");
        regular = Typeface.createFromAsset(getAssets(), "OpenMonoKinky-Regular.ttf");
        italic = Typeface.createFromAsset(getAssets(), "OpenMonoKinky-Italic.ttf");
        bold = Typeface.createFromAsset(getAssets(), "OpenMonoKinky-Bold.ttf");
        layers = new FrameLayout(this);
        scene = new LinearLayout(this);
        scene.setOrientation(LinearLayout.VERTICAL);
        scene.setBackground(new Backdrop());
        scene.setClipChildren(true);
        scene.setClipToPadding(true);
        layers.addView(scene, new FrameLayout.LayoutParams(-1, -1));

        toolbarLabel = text("", .0114f, INK, regular);
        toolbarLabel.setLetterSpacing(.015f);
        toolbarLabel.setSingleLine(true);
        toolbarLabel.setPadding(wf(.0090f), wf(.0058f), wf(.0088f), wf(.0058f));
        toolbarLabel.setBackground(new TagBackground(Math.max(2, Math.round(wf(.0016f)))));
        toolbarLabel.setElevation(dp(2));
        toolbarLabel.setVisibility(View.GONE);
        layers.addView(toolbarLabel, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END));
        setContentView(layers);

        IntentFilter changes = new IntentFilter();
        changes.addAction(Intent.ACTION_PACKAGE_ADDED);
        changes.addAction(Intent.ACTION_PACKAGE_REMOVED);
        changes.addAction(Intent.ACTION_PACKAGE_CHANGED);
        changes.addDataScheme("package");
        if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(packageChanges, changes, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(packageChanges, changes);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("selected", selected);
    }

    @Override protected void onResume() {
        super.onResume();
        ticker.removeCallbacks(dateTick);
        ticker.post(dateTick);
        if (appsChanged) renderHome();
    }

    @Override protected void onPause() {
        ticker.removeCallbacks(dateTick);
        super.onPause();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) {
            if (appsChanged) renderHome();
            if (getCurrentFocus() == null) restoreFocus();
            View current = getCurrentFocus();
            if (current != null && toolbarBox != null) {
                for (int i = 0; i < toolbarBox.getChildCount(); i++) {
                    if (toolbarBox.getChildAt(i) == current) {
                        showToolTag(current, (String) current.getTag());
                        break;
                    }
                }
            }
        } else if (openTool == null) {
            toolbarLabel.setVisibility(View.GONE);
            toolbarLabelAnchor = null;
        }
    }

    @Override protected void onDestroy() {
        unregisterReceiver(packageChanges);
        ticker.removeCallbacks(dateTick);
        ticker.removeCallbacks(hideToast);
        super.onDestroy();
    }

    private void renderHome() {
        appsChanged = false;
        final String restore = selected;
        final int columns = getPreferences(0).getInt(COLUMNS, DEFAULT_COLUMNS);
        final int rows = getPreferences(0).getInt(ROWS, DEFAULT_ROWS);
        final int width = getResources().getDisplayMetrics().widthPixels;
        final int height = getResources().getDisplayMetrics().heightPixels;
        scene.removeAllViews();
        toolbarBox = null;
        wifiButton = null;
        firstTile = null;
        dateView = null;
        toolbarLabel.setVisibility(View.GONE);
        toolbarLabelAnchor = null;
        if (metaBar != null) { layers.removeView(metaBar); metaBar = null; }
        if (toastBar != null) { layers.removeView(toastBar); toastBar = null; }
        ticker.removeCallbacks(hideToast);

        final int side = wf(.06f);
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setPadding(side, wf(.058f), side, 0);
        header.setGravity(Gravity.TOP);
        header.setClipChildren(false);
        header.setClipToPadding(false);

        LinearLayout clockBox = new LinearLayout(this);
        clockBox.setOrientation(LinearLayout.VERTICAL);
        clockBox.setClipChildren(false);
        TextClock clock = new TextClock(this);
        clock.setFormat12Hour("h:mm");
        clock.setFormat24Hour("HH:mm");
        clock.setTextColor(0xffe9e7e2);
        clock.setTypeface(regular);
        clock.setTextSize(TypedValue.COMPLEX_UNIT_PX, wf(.060f));
        clock.setIncludeFontPadding(false);
        clock.setLetterSpacing(-.065f);
        clock.setLineSpacing(0f, .94f);
        clock.setFontFeatureSettings("\"calt\" 0");
        clockBox.addView(clock, new LinearLayout.LayoutParams(-1, -2));

        dateView = text("", .0108f, 0xff7f7c77, regular);
        dateView.setLetterSpacing(.13f);
        dateView.setSingleLine(true);
        LinearLayout.LayoutParams dateLp = new LinearLayout.LayoutParams(-2, -2);
        dateLp.topMargin = wf(.0078f);
        clockBox.addView(dateView, dateLp);
        applyDate();
        header.addView(clockBox, new LinearLayout.LayoutParams(0, -2, 1f));

        LinearLayout tools = new LinearLayout(this);
        tools.setOrientation(LinearLayout.HORIZONTAL);
        tools.setGravity(Gravity.TOP);
        tools.setClipChildren(false);
        tools.setClipToPadding(false);
        toolbarBox = tools;
        header.addView(tools, new LinearLayout.LayoutParams(-2, -2));

        wifiButton = control(tools, "wi-fi", "Wi-Fi", LineIcon.wifi(TOOL_INK),
                () -> open(new Intent(Settings.ACTION_WIFI_SETTINGS)));
        control(tools, "grid settings", "Grid settings", LineIcon.settings(TOOL_INK), this::showSettings);
        control(tools, "patchwall", "PatchWall", LineIcon.block(TOOL_INK), this::patchWallSettings);
        control(tools, "versions", "Versions", LineIcon.versions(TOOL_INK), this::versions);
        ImageButton add = control(tools, "add apps", "Add apps", LineIcon.add(TOOL_INK), this::addApps);

        header.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int headerHeight = header.getMeasuredHeight();
        scene.addView(header, new LinearLayout.LayoutParams(-1, -2));

        final int ring = Math.max(2, Math.round(width * .00625f));
        int stageTop = Math.round(width * .145f);
        int stageBottom = Math.round(width * .082f);
        int maxW = Math.round(width * .88f);
        int minTop = Math.max(stageTop, headerHeight + Math.round(width * .012f));
        int maxH = Math.max(1, height - stageBottom - minTop);
        int artW = Math.max(1, (maxW - columns * 2 * ring) / columns);
        int artH = Math.max(1, Math.round(artW / TILE_RATIO));
        int maxArtH = (maxH - rows * 2 * ring) / rows;
        if (maxArtH > 0 && artH > maxArtH) {
            artH = maxArtH;
            artW = Math.max(1, Math.round(artH * TILE_RATIO));
        }
        final int tileW = artW + 2 * ring;
        final int tileH = artH + 2 * ring;

        ScrollView screen = new ScrollView(this);
        screen.setFillViewport(true);
        screen.setVerticalScrollBarEnabled(false);
        screen.setVerticalFadingEdgeEnabled(false);
        screen.setOverScrollMode(View.OVER_SCROLL_NEVER);
        screen.setClipChildren(true);
        screen.setClipToPadding(true);
        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        center.setClipChildren(false);
        center.setClipToPadding(false);
        screen.addView(center, new ScrollView.LayoutParams(-1, -2));
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(columns);
        grid.setClipChildren(false);
        center.addView(grid, new LinearLayout.LayoutParams(-2, -2));

        View focus = null;
        PackageManager pm = getPackageManager();
        for (String pkg : packages()) {
            Intent intent = pm.getLeanbackLaunchIntentForPackage(pkg);
            if (intent == null) intent = pm.getLaunchIntentForPackage(pkg);
            if (intent == null) continue;
            try {
                FrameLayout tile = new FrameLayout(this);
                tile.setPadding(ring, ring, ring, ring);
                tile.setClipChildren(false);
                tile.setClipToPadding(false);
                CharSequence name = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0));
                tile.setContentDescription(name);
                tile.setTag(pkg);
                ImageView face = new ImageView(this);
                Drawable banner = pm.getActivityBanner(intent);
                if (banner == null) banner = pm.getApplicationBanner(pkg);
                boolean isIcon = banner == null;
                face.setImageDrawable(isIcon ? pm.getApplicationIcon(pkg) : banner);
                face.setScaleType(isIcon ? ImageView.ScaleType.FIT_CENTER : ImageView.ScaleType.CENTER_CROP);
                if (isIcon) face.setPadding(wf(.008f), wf(.008f), wf(.008f), wf(.008f));
                GradientDrawable backing = new GradientDrawable();
                backing.setColor(0xff121212);
                backing.setCornerRadius(Math.max(2, dp(3)));
                face.setBackground(backing);
                face.setClipToOutline(true);
                tile.addView(face, new FrameLayout.LayoutParams(-1, -1));
                TileFocus ringDrawable = new TileFocus(ring, Math.max(3f, ring * .58f),
                        Math.max(2, Math.round(ring * .47f)), Math.max(1f, ring * .17f));
                tile.setBackground(ringDrawable);
                tile.setFocusable(true);
                tile.setOnFocusChangeListener((view, active) -> {
                    ringDrawable.setFocused(active);
                    if (active) selected = pkg;
                });
                final Intent launch = intent;
                tile.setOnClickListener(view -> {
                    try { startActivity(launch); }
                    catch (ActivityNotFoundException | SecurityException e) { notify("app unavailable"); }
                });
                GridLayout.LayoutParams params = new GridLayout.LayoutParams();
                params.width = tileW;
                params.height = tileH;
                grid.addView(tile, params);
                tile.setId(View.generateViewId());
                if (firstTile == null) firstTile = tile;
                if (focus == null || pkg.equals(restore)) focus = tile;
            } catch (PackageManager.NameNotFoundException ignored) { /* Removed during refresh. */ }
        }
        if (grid.getChildCount() == 0) {
            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            empty.setPadding(0, Math.round(tileH * .28f), 0, 0);
            TextView title = text("no apps on home yet.", .0142f, COPY, italic);
            empty.addView(title, new LinearLayout.LayoutParams(-2, -2));
            TextView hint = text("use add apps in the toolbar to pick installed apps.", .0118f, MUTED, regular);
            LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(-2, -2);
            hintLp.topMargin = wf(.006f);
            empty.addView(hint, hintLp);
            center.addView(empty, new LinearLayout.LayoutParams(-1, -2));
        }

        int appCount = grid.getChildCount();
        int shortcuts = tools.getChildCount();
        for (int index = 0; index < appCount; index++) {
            View tile = grid.getChildAt(index);
            if (index < columns) {
                int shortcutIndex = columns <= 1 ? 0 : Math.round(index * (shortcuts - 1f) / (columns - 1));
                tile.setNextFocusUpId(tools.getChildAt(shortcutIndex).getId());
            } else {
                tile.setNextFocusUpId(grid.getChildAt(index - columns).getId());
            }
            int nextRow = (index / columns + 1) * columns;
            if (nextRow < appCount) {
                int next = Math.min(index + columns, appCount - 1);
                tile.setNextFocusDownId(grid.getChildAt(next).getId());
            }
        }
        for (int index = 0; index < shortcuts && appCount > 0; index++) {
            int column = shortcuts <= 1 ? 0 : Math.round(index * (columns - 1f) / (shortcuts - 1));
            tools.getChildAt(index).setNextFocusDownId(grid.getChildAt(Math.min(column, appCount - 1)).getId());
        }

        scene.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f));
        LinearLayout.LayoutParams viewport = new LinearLayout.LayoutParams(-1, rows * tileH);
        viewport.bottomMargin = stageBottom;
        scene.addView(screen, viewport);

        metaBar = buildMetaBar(rows, columns, appCount, side);
        layers.addView(metaBar, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        toolbarLabel.bringToFront();

        if (openTool != null) pinTool(openTool);
        if (openTool == null) {
            View headerFocus = restore == null ? null : scene.findViewWithTag(restore);
            if (headerFocus != null) headerFocus.requestFocus();
            else if (focus != null) focus.requestFocus();
            else if (add != null) add.requestFocus();
        }
    }

    private void applyDate() {
        if (dateView == null) return;
        String value = new SimpleDateFormat("EEE / dd MMM", Locale.ENGLISH).format(new Date()).toLowerCase(Locale.ENGLISH);
        SpannableString text = new SpannableString(value);
        int slash = value.indexOf('/');
        if (slash >= 0) text.setSpan(new ForegroundColorSpan(HOT), slash, slash + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        dateView.setText(text);
    }

    private LinearLayout buildMetaBar(int rows, int columns, int appCount, int side) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(side, 0, side, wf(.033f));
        bar.setClickable(false);
        bar.setFocusable(false);

        View mark = new View(this);
        mark.setBackgroundColor(RED);
        LinearLayout.LayoutParams markLp = new LinearLayout.LayoutParams(wf(.0050f), wf(.0050f));
        markLp.rightMargin = wf(.0055f);
        bar.addView(mark, markLp);
        TextView left = text("grid / " + spaced(rows) + " × " + spaced(columns), .0105f, 0xff66635e, regular);
        left.setLetterSpacing(.13f);
        left.setSingleLine(true);
        bar.addView(left, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView right = text(appCount + (appCount == 1 ? " app" : " apps"), .0105f, 0xff85827c, regular);
        right.setLetterSpacing(.13f);
        right.setSingleLine(true);
        bar.addView(right, new LinearLayout.LayoutParams(-2, -2));
        return bar;
    }

    private ImageButton control(LinearLayout row, String label, String description, LineIcon icon, Runnable action) {
        ImageButton button = new ImageButton(this);
        button.setId(View.generateViewId());
        button.setImageDrawable(icon);
        button.setContentDescription(description);
        button.setTag(label);
        button.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int size = wf(.037f);
        int inset = wf(.0087f);
        button.setPadding(inset, inset, inset, inset);
        button.setFocusable(true);
        button.setBackground(new InkDrawable(TOOL_FILL, TOOL_LINE, 1f, Math.max(2, dp(2)), PAPER, 0f, 0f));
        button.setOnFocusChangeListener((v, active) -> {
            String id = (String) v.getTag();
            if (active) {
                selected = id;
                styleTool(button, true);
                showToolTag(v, id);
            } else {
                boolean pinned = id.equals(openTool);
                styleTool(button, pinned);
                if (toolbarLabelAnchor == v && !pinned) {
                    toolbarLabel.setVisibility(View.GONE);
                    toolbarLabelAnchor = null;
                }
            }
        });
        button.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
        if (row.getChildCount() > 0) params.leftMargin = wf(.0055f);
        row.addView(button, params);
        return button;
    }

    private void styleTool(ImageButton button, boolean lit) {
        Drawable bg = button.getBackground();
        if (bg instanceof InkDrawable) ((InkDrawable) bg).setColors(lit ? RED : TOOL_FILL, lit ? RED : TOOL_LINE);
        Drawable icon = button.getDrawable();
        if (icon instanceof LineIcon) ((LineIcon) icon).tint(lit ? GROUND : TOOL_INK);
        button.setSelected(lit);
    }

    private void pinTool(String label) {
        openTool = label;
        if (toolbarBox == null) return;
        for (int i = 0; i < toolbarBox.getChildCount(); i++) {
            View child = toolbarBox.getChildAt(i);
            if (label.equals(child.getTag()) && child instanceof ImageButton) {
                styleTool((ImageButton) child, true);
                showToolTag(child, label);
                break;
            }
        }
    }

    private void showToolTag(View anchor, String label) {
        toolbarLabelAnchor = anchor;
        toolbarLabel.setText(label);
        toolbarLabel.setVisibility(View.VISIBLE);
        positionToolTag(anchor);
    }

    private void positionToolTag(View anchor) {
        if (anchor.getWidth() == 0) {
            anchor.post(() -> {
                if (toolbarLabelAnchor == anchor && toolbarLabel.getVisibility() == View.VISIBLE) positionToolTag(anchor);
            });
            return;
        }
        int[] a = new int[2];
        int[] b = new int[2];
        anchor.getLocationInWindow(a);
        layers.getLocationInWindow(b);
        int width = getResources().getDisplayMetrics().widthPixels;
        FrameLayout.LayoutParams position = (FrameLayout.LayoutParams) toolbarLabel.getLayoutParams();
        position.topMargin = (a[1] - b[1]) + anchor.getHeight() + wf(.0060f);
        position.rightMargin = width - ((a[0] - b[0]) + anchor.getWidth());
        toolbarLabel.setLayoutParams(position);
    }

    private TextView text(CharSequence value, float cqw, int color, Typeface face) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, wf(cqw));
        view.setTypeface(face);
        view.setTextColor(color);
        view.setIncludeFontPadding(false);
        view.setFontFeatureSettings("\"calt\" 0");
        return view;
    }

    private void restoreFocus() {
        View target = selected == null ? null : scene.findViewWithTag(selected);
        if (target == null) target = firstTile != null ? firstTile : wifiButton;
        if (target != null) target.requestFocus();
    }

    private void notify(String message) {
        if (toastBar != null) {
            layers.removeView(toastBar);
            toastBar = null;
        }
        ticker.removeCallbacks(hideToast);
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        strip.setPadding(wf(.012f), wf(.008f), wf(.014f), wf(.008f));
        strip.setBackground(new ToastBackground(Math.max(2, Math.round(wf(.0024f)))));
        strip.setElevation(dp(3));
        TextView arrow = text("›", .0122f, RED, bold);
        LinearLayout.LayoutParams arrowLp = new LinearLayout.LayoutParams(-2, -2);
        arrowLp.rightMargin = wf(.0075f);
        strip.addView(arrow, arrowLp);
        TextView body = text(message, .0118f, 0xff0a0a0a, bold);
        body.setLineSpacing(0f, 1.2f);
        body.setMaxWidth(wf(.50f));
        strip.addView(body, new LinearLayout.LayoutParams(-2, -2));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START);
        lp.leftMargin = wf(.06f);
        lp.bottomMargin = wf(.031f);
        layers.addView(strip, lp);
        strip.bringToFront();
        toastBar = strip;
        ticker.postDelayed(hideToast, 2400L);
    }

    private void open(Intent intent) {
        try { startActivity(intent); }
        catch (ActivityNotFoundException | SecurityException e) { notify("unavailable on this tv"); }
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

    private int countInstalled(PackageManager pm) {
        int count = 0;
        for (String pkg : packages()) {
            Intent intent = pm.getLeanbackLaunchIntentForPackage(pkg);
            if (intent == null) intent = pm.getLaunchIntentForPackage(pkg);
            if (intent != null) count++;
        }
        return count;
    }

    private LinearLayout newPanel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(wf(.0255f), wf(.029f), wf(.0255f), wf(.0235f));
        panel.setBackground(new PanelBackground());
        panel.setClipChildren(false);
        panel.setClipToPadding(false);
        return panel;
    }

    private void panelHeader(LinearLayout panel, String eyebrow, String title, String aside) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        View mark = new View(this);
        mark.setBackgroundColor(RED);
        LinearLayout.LayoutParams markLp = new LinearLayout.LayoutParams(wf(.0052f), wf(.0052f));
        markLp.rightMargin = wf(.0052f);
        row.addView(mark, markLp);
        TextView eyebrowView = text(eyebrow, .0105f, HOT, regular);
        eyebrowView.setLetterSpacing(.17f);
        eyebrowView.setAllCaps(true);
        eyebrowView.setSingleLine(true);
        row.addView(eyebrowView);
        panel.addView(row, new LinearLayout.LayoutParams(-1, -2));

        TextView heading = text(title, .0272f, PAPER, bold);
        heading.setLetterSpacing(-.055f);
        heading.setSingleLine(true);
        LinearLayout.LayoutParams headingLp = new LinearLayout.LayoutParams(-2, -2);
        headingLp.topMargin = wf(.0082f);
        panel.addView(heading, headingLp);

        TextView asideView = text(aside, .0128f, MUTED, italic);
        asideView.setLetterSpacing(-.01f);
        asideView.setLineSpacing(0f, 1.2f);
        LinearLayout.LayoutParams asideLp = new LinearLayout.LayoutParams(-2, -2);
        asideLp.topMargin = wf(.0072f);
        panel.addView(asideView, asideLp);

        FrameLayout rule = new FrameLayout(this);
        rule.setBackgroundColor(HAIRLINE);
        View red = new View(this);
        red.setBackgroundColor(RED);
        rule.addView(red, new FrameLayout.LayoutParams(wf(.021f), -1));
        LinearLayout.LayoutParams ruleLp = new LinearLayout.LayoutParams(-1, Math.max(1, Math.round(hairlinePx())));
        ruleLp.topMargin = wf(.015f);
        panel.addView(rule, ruleLp);
    }

    private void addFooter(LinearLayout panel, TextView left, TextView right) {
        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        footer.setClipChildren(false);
        footer.setClipToPadding(false);
        int height = wf(.0372f);
        if (left != null) footer.addView(left, new LinearLayout.LayoutParams(-2, height));
        footer.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        if (right != null) footer.addView(right, new LinearLayout.LayoutParams(-2, height));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = wf(.0135f);
        panel.addView(footer, lp);
    }

    private TextView inkButton(String label, String arrow, boolean primary, String description) {
        int arrowColor = primary ? GROUND : HOT;
        String full = arrow == null ? label : label + " " + arrow;
        SpannableString span = new SpannableString(full);
        if (arrow != null) {
            span.setSpan(new ForegroundColorSpan(arrowColor), label.length() + 1, full.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        TextView button = text(span, .0127f, primary ? GROUND : COPY, bold);
        button.setGravity(Gravity.CENTER);
        button.setSingleLine(true);
        button.setFocusable(true);
        int padH = primary ? wf(.0150f) : wf(.0118f);
        button.setPadding(padH, 0, padH, 0);
        if (description != null) button.setContentDescription(description);
        float border = hairlinePx();
        float radius = Math.max(2, dp(2));
        InkDrawable bg = primary
                ? new InkDrawable(PAPER, PAPER, border, radius, HOT, ringWidthPx(), ringGapPx())
                : new InkDrawable(0, 0xff343434, border, radius, PAPER, ringWidthPx(), ringGapPx());
        button.setBackground(bg);
        button.setOnFocusChangeListener((v, active) -> bg.setFocused(active));
        return button;
    }

    private void showPanel(final Dialog dialog, LinearLayout panel, View first) {
        dialog.setContentView(panel);
        Window window = dialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN);
        window.setDimAmount(.70f);
        dialog.setCancelable(true);
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnDismissListener(d -> {
            String wasOpen = openTool;
            openTool = null;
            if (wasOpen != null && toolbarBox != null) {
                for (int i = 0; i < toolbarBox.getChildCount(); i++) {
                    View child = toolbarBox.getChildAt(i);
                    if (child instanceof ImageButton && wasOpen.equals(child.getTag())) {
                        styleTool((ImageButton) child, false);
                    }
                }
            }
            toolbarLabel.setVisibility(View.GONE);
            toolbarLabelAnchor = null;
            scene.post(this::restoreFocus);
        });
        dialog.show();
        toolbarLabel.setVisibility(View.GONE);
        toolbarLabelAnchor = null;
        WindowManager.LayoutParams lp = window.getAttributes();
        lp.gravity = Gravity.TOP | Gravity.END;
        lp.x = 0;
        lp.y = 0;
        lp.width = wf(.405f);
        lp.height = getResources().getDisplayMetrics().heightPixels;
        window.setAttributes(lp);
        window.setLayout(wf(.405f), getResources().getDisplayMetrics().heightPixels);
        if (first != null) first.requestFocus();
    }

    private void showSettings() {
        pinTool("grid settings");
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout panel = newPanel();
        panelHeader(panel, "home / grid", "grid settings", "changes save as you go.");
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setClipChildren(false);
        body.setClipToPadding(false);
        body.setPadding(0, wf(.0025f), 0, 0);
        panel.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));
        TextView[] first = new TextView[1];
        addGridGroup(body, "visible rows", ROWS, DEFAULT_ROWS, 1, 4, first);
        addGridGroup(body, "apps per row", COLUMNS, DEFAULT_COLUMNS, 4, 8, null);
        TextView tvSettings = inkButton("tv settings", "↗", false, "TV settings");
        tvSettings.setOnClickListener(v -> {
            dialog.dismiss();
            open(new Intent(Settings.ACTION_SETTINGS));
        });
        TextView done = inkButton("done", "→", true, "Done");
        done.setOnClickListener(v -> dialog.dismiss());
        addFooter(panel, tvSettings, done);
        showPanel(dialog, panel, first[0] != null ? first[0] : done);
    }

    private void addGridGroup(final LinearLayout body, final String title, final String key,
                              int fallback, final int min, final int max, TextView[] firstOut) {
        final int current = getPreferences(0).getInt(key, fallback);
        LinearLayout group = new LinearLayout(this);
        group.setOrientation(LinearLayout.VERTICAL);
        group.setPadding(0, wf(.0132f), 0, wf(.0138f));
        group.setClipChildren(false);
        group.setClipToPadding(false);

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.HORIZONTAL);
        labels.setGravity(Gravity.CENTER_VERTICAL);
        TextView label = text(title, .0130f, COPY, regular);
        final TextView count = text(spaced(current), .0102f, HOT, regular);
        count.setLetterSpacing(.1f);
        labels.addView(label, new LinearLayout.LayoutParams(0, -2, 1f));
        labels.addView(count, new LinearLayout.LayoutParams(-2, -2));
        group.addView(labels, new LinearLayout.LayoutParams(-1, -2));

        final LinearLayout choices = new LinearLayout(this);
        choices.setOrientation(LinearLayout.HORIZONTAL);
        choices.setClipChildren(false);
        choices.setClipToPadding(false);
        LinearLayout.LayoutParams choicesLp = new LinearLayout.LayoutParams(-1, -2);
        choicesLp.topMargin = wf(.0072f);
        group.addView(choices, choicesLp);

        for (int number = min; number <= max; number++) {
            final int value = number;
            final TextView chip = text(String.valueOf(number), .0134f, 0xffc9c6bf, bold);
            chip.setGravity(Gravity.CENTER);
            chip.setSingleLine(true);
            chip.setFocusable(true);
            chip.setPadding(0, 0, 0, 0);
            final InkDrawable bg = new InkDrawable(0xff111111, 0xff2d2d2d, hairlinePx(),
                    Math.max(2, dp(2)), PAPER, ringWidthPx(), ringGapPx());
            chip.setBackground(bg);
            chip.setOnFocusChangeListener((v, active) -> bg.setFocused(active));
            markChip(chip, title, value, value == current);
            chip.setOnClickListener(v -> {
                getPreferences(0).edit().putInt(key, value).apply();
                for (int i = 0; i < choices.getChildCount(); i++) {
                    TextView option = (TextView) choices.getChildAt(i);
                    markChip(option, title, min + i, min + i == value);
                }
                count.setText(spaced(value));
                renderHome();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, wf(.0362f), 1f);
            if (number > min) lp.leftMargin = wf(.0052f);
            choices.addView(chip, lp);
            if (value == current && firstOut != null) firstOut[0] = chip;
        }
        body.addView(group, new LinearLayout.LayoutParams(-1, -2));
        View hairline = new View(this);
        hairline.setBackgroundColor(HAIRLINE_SOFT);
        body.addView(hairline, new LinearLayout.LayoutParams(-1, Math.max(1, Math.round(hairlinePx()))));
    }

    private void markChip(TextView chip, String label, int value, boolean saved) {
        chip.setSelected(saved);
        chip.setTextColor(saved ? GROUND : 0xffc9c6bf);
        Drawable bg = chip.getBackground();
        if (bg instanceof InkDrawable) {
            ((InkDrawable) bg).setColors(saved ? RED : 0xff111111, saved ? RED : 0xff2d2d2d);
        }
        chip.setContentDescription(label + ": " + value + (saved ? ", selected" : ""));
    }

    private LinearLayout appRow(PackageManager pm, ResolveInfo app, String name, int index,
                                float barWidth, float ringWidth, Runnable onAdd) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(wf(.0078f), 0, wf(.0078f), 0);
        row.setFocusable(true);
        row.setClipChildren(false);
        row.setClipToPadding(false);
        final RowDrawable bg = new RowDrawable(0, 0xff161616, 0xff222222, barWidth, ringWidth);
        row.setBackground(bg);
        row.setOnFocusChangeListener((v, active) -> bg.setFocused(active));
        row.setOnClickListener(v -> onAdd.run());

        TextView number = text(spaced(index + 1), .0100f, 0xff6e6b65, regular);
        number.setLetterSpacing(.06f);
        number.setSingleLine(true);
        number.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(number, new LinearLayout.LayoutParams(wf(.0205f), -1));

        FrameLayout mark = new FrameLayout(this);
        GradientDrawable markBg = new GradientDrawable();
        markBg.setColor(0xff1c1c1c);
        markBg.setCornerRadius(Math.max(2, dp(3)));
        markBg.setStroke(Math.max(1, Math.round(hairlinePx())), 0xff2b2b2b);
        mark.setBackground(markBg);
        ImageView icon = new ImageView(this);
        icon.setImageDrawable(app.loadIcon(pm));
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setPadding(wf(.0042f), wf(.0042f), wf(.0042f), wf(.0042f));
        mark.addView(icon, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams markLp = new LinearLayout.LayoutParams(wf(.0262f), wf(.0262f));
        markLp.leftMargin = wf(.0078f);
        row.addView(mark, markLp);

        TextView label = text(name, .0140f, COPY, regular);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(0, -1, 1f);
        labelLp.leftMargin = wf(.0078f);
        row.addView(label, labelLp);

        TextView end = text("+ add", .0117f, HOT, bold);
        end.setSingleLine(true);
        end.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams endLp = new LinearLayout.LayoutParams(-2, -1);
        endLp.leftMargin = wf(.0078f);
        row.addView(end, endLp);
        return row;
    }

    private void addApps() {
        pinTool("add apps");
        final PackageManager pm = getPackageManager();
        LinkedHashSet<String> seen = packages();
        List<ResolveInfo> choices = new ArrayList<>();
        for (String category : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            for (ResolveInfo app : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(category), 0)) {
                if (seen.add(app.activityInfo.packageName)) choices.add(app);
            }
        }
        Collections.sort(choices, new ResolveInfo.DisplayNameComparator(pm));
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout panel = newPanel();
        panelHeader(panel, "home / apps", "add apps", "installed apps you can add to home.");

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setVerticalFadingEdgeEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setClipChildren(false);
        scroll.setClipToPadding(false);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setClipChildren(false);
        list.setClipToPadding(false);
        list.setPadding(0, wf(.008f), 0, wf(.002f));
        scroll.addView(list, new ScrollView.LayoutParams(-1, -2));
        panel.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        View first = null;
        float barWidth = Math.max(3f, wf(.0024f));
        float ringWidth = Math.max(1f, wf(.0009f));
        if (choices.isEmpty()) {
            TextView empty = text("all available apps are already on home.", .0135f, MUTED, italic);
            empty.setPadding(0, wf(.016f), 0, wf(.016f));
            list.addView(empty, new LinearLayout.LayoutParams(-1, -2));
        } else {
            View topRule = new View(this);
            topRule.setBackgroundColor(0xff262626);
            list.addView(topRule, new LinearLayout.LayoutParams(-1, Math.max(1, Math.round(hairlinePx()))));
            for (int index = 0; index < choices.size(); index++) {
                final ResolveInfo app = choices.get(index);
                final String name = app.loadLabel(pm).toString();
                final String pkg = app.activityInfo.packageName;
                final Runnable add = () -> {
                    String added = getPreferences(0).getString("added", "");
                    getPreferences(0).edit().putString("added", added.isEmpty() ? pkg : added + "," + pkg).apply();
                    selected = pkg;
                    dialog.dismiss();
                    renderHome();
                    int capacity = getPreferences(0).getInt(ROWS, DEFAULT_ROWS)
                            * getPreferences(0).getInt(COLUMNS, DEFAULT_COLUMNS);
                    int total = countInstalled(pm);
                    notify(name.toLowerCase(Locale.ROOT) + " added to home"
                            + (total > capacity ? " · scroll to see it" : ""));
                };
                View row = appRow(pm, app, name, index, barWidth, ringWidth, add);
                row.setContentDescription("Add " + name);
                list.addView(row, new LinearLayout.LayoutParams(-1, wf(.0435f)));
                if (first == null) first = row;
            }
        }
        TextView done = inkButton("done", "→", true, "Done");
        done.setOnClickListener(v -> dialog.dismiss());
        addFooter(panel, null, done);
        showPanel(dialog, panel, first != null ? first : done);
    }

    private void versions() {
        pinTool("versions");
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout panel = newPanel();
        panelHeader(panel, "home / layouts", "versions", "home always returns to grid.");

        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setClipChildren(false);
        list.setClipToPadding(false);
        list.setPadding(0, wf(.008f), 0, wf(.002f));
        panel.addView(list, new LinearLayout.LayoutParams(-1, 0, 1f));
        View topRule = new View(this);
        topRule.setBackgroundColor(0xff262626);
        list.addView(topRule, new LinearLayout.LayoutParams(-1, Math.max(1, Math.round(hairlinePx()))));

        final String[] names = {"grid", "couch tv", "scenic dock", "classic home"};
        final String[] ends = {"current home", "v3", "v2", "v1"};
        float barWidth = Math.max(3f, wf(.0024f));
        float ringWidth = Math.max(1f, wf(.0009f));
        View currentView = null;
        for (int i = 0; i < names.length; i++) {
            final boolean current = i == 0;
            final String version = "v" + (4 - i);
            final String name = names[i];
            final String endLabel = ends[i];
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(wf(.0078f), 0, wf(.0078f), 0);
            row.setFocusable(true);
            row.setClipChildren(false);
            row.setClipToPadding(false);
            final RowDrawable bg = new RowDrawable(current ? 0xff1b0f11 : 0,
                    current ? 0xff171214 : 0xff161616, 0xff222222, barWidth, ringWidth);
            row.setBackground(bg);
            row.setOnFocusChangeListener((v, active) -> bg.setFocused(active));

            TextView number = text(spaced(i + 1), .0100f, 0xff6e6b65, regular);
            number.setLetterSpacing(.06f);
            number.setSingleLine(true);
            number.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(number, new LinearLayout.LayoutParams(wf(.0205f), -1));

            TextView nameView = text(name, .0140f, current ? PAPER : COPY, current ? bold : regular);
            nameView.setSingleLine(true);
            nameView.setEllipsize(TextUtils.TruncateAt.END);
            nameView.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(0, -1, 1f);
            nameLp.leftMargin = wf(.0078f);
            row.addView(nameView, nameLp);

            TextView end = text(endLabel, .0117f, current ? HOT : 0xff87847e, current ? italic : regular);
            end.setSingleLine(true);
            end.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams endLp = new LinearLayout.LayoutParams(-2, -1);
            endLp.leftMargin = wf(.0078f);
            row.addView(end, endLp);
            row.setContentDescription(name + ", " + endLabel);

            if (current) {
                row.setOnClickListener(v -> dialog.dismiss());
                currentView = row;
            } else {
                row.setOnClickListener(v -> {
                    dialog.dismiss();
                    open(new Intent().setClassName("com.ansub.tvhome", "com.ansub.tvhome.MainActivity")
                            .putExtra("options", "version=" + version)
                            .putExtra("overlook-rebuild", true));
                });
            }
            list.addView(row, new LinearLayout.LayoutParams(-1, wf(.0435f)));
        }
        TextView done = inkButton("done", "→", true, "Done");
        done.setOnClickListener(v -> dialog.dismiss());
        addFooter(panel, null, done);
        showPanel(dialog, panel, currentView != null ? currentView : done);
    }

    private void patchWallSettings() {
        pinTool("patchwall");
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout panel = newPanel();
        panelHeader(panel, "home / system", "patchwall", "the vendor home screen, when it is present.");

        boolean enabled = false;
        boolean installed = true;
        try {
            enabled = getPackageManager().getApplicationInfo(PATCHWALL, 0).enabled;
        } catch (PackageManager.NameNotFoundException absent) {
            installed = false;
        }
        final String status = !installed ? "not installed" : enabled ? "enabled" : "disabled";

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setClipChildren(false);
        body.setClipToPadding(false);
        panel.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout statusRow = new LinearLayout(this);
        statusRow.setOrientation(LinearLayout.HORIZONTAL);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        View mark = new View(this);
        mark.setBackgroundColor(RED);
        LinearLayout.LayoutParams markLp = new LinearLayout.LayoutParams(wf(.0105f), wf(.0105f));
        markLp.rightMargin = wf(.0085f);
        statusRow.addView(mark, markLp);
        TextView statusView = text(status, .0245f, PAPER, bold);
        statusView.setLetterSpacing(-.045f);
        statusView.setSingleLine(true);
        statusRow.addView(statusView);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(-1, -2);
        statusLp.topMargin = wf(.0165f);
        body.addView(statusRow, statusLp);

        String detailText = !installed ? "patchwall can’t launch on this tv profile."
                : enabled ? "open app info and select disable if your tv offers it."
                : "patchwall is disabled on this tv profile.";
        TextView detail = text(detailText, .0132f, MUTED, regular);
        detail.setLineSpacing(0f, 1.3f);
        LinearLayout.LayoutParams detailLp = new LinearLayout.LayoutParams(-2, -2);
        detailLp.topMargin = wf(.009f);
        body.addView(detail, detailLp);

        TextView action = null;
        if (enabled) {
            action = inkButton("open app info", "↗", false, "Open app info");
            action.setOnClickListener(v -> {
                dialog.dismiss();
                open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", PATCHWALL, null)));
            });
            LinearLayout.LayoutParams actionLp = new LinearLayout.LayoutParams(-2, wf(.0372f));
            actionLp.topMargin = wf(.022f);
            actionLp.gravity = Gravity.START;
            body.addView(action, actionLp);
        } else {
            View hair = new View(this);
            hair.setBackgroundColor(HAIRLINE_SOFT);
            LinearLayout.LayoutParams hairLp = new LinearLayout.LayoutParams(-1, Math.max(1, Math.round(hairlinePx())));
            hairLp.topMargin = wf(.014f);
            body.addView(hair, hairLp);
            String noteText = "if a system update brings it back, open app info here to disable it. grid does not disable patchwall on its own.";
            SpannableString note = new SpannableString(noteText);
            int start = noteText.indexOf("app info");
            if (start >= 0) {
                note.setSpan(new ForegroundColorSpan(PAPER), start, start + "app info".length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                note.setSpan(new UnderlineSpan(), start, start + "app info".length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            TextView noteView = text(note, .0125f, 0xffa8a59f, regular);
            noteView.setLineSpacing(0f, 1.3f);
            noteView.setPadding(0, wf(.012f), 0, 0);
            body.addView(noteView, new LinearLayout.LayoutParams(-1, -2));
        }

        TextView done = inkButton("done", "→", true, "Done");
        done.setOnClickListener(v -> dialog.dismiss());
        addFooter(panel, null, done);
        showPanel(dialog, panel, action != null ? action : done);
    }

    // ——— Drawables ———

    private static Bitmap sInkTile;
    private static Bitmap sPaperTile;

    private static synchronized Bitmap inkTile() {
        if (sInkTile == null) sInkTile = makeNoiseTile(256, 0x51ed270bL);
        return sInkTile;
    }

    private static synchronized Bitmap paperTile() {
        if (sPaperTile == null) sPaperTile = makeNoiseTile(256, 0x0b270e1dL);
        return sPaperTile;
    }

    private static Bitmap makeNoiseTile(int size, long seed) {
        Random random = new Random(seed);
        float[] coarse = new float[64 * 64];
        float[] fine = new float[256 * 256];
        for (int i = 0; i < coarse.length; i++) coarse[i] = random.nextFloat();
        for (int i = 0; i < fine.length; i++) fine[i] = random.nextFloat();
        int[] pixels = new int[size * size];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float u = x / (float) size;
                float v = y / (float) size;
                float n = .62f * valueNoise(coarse, 64, u * 64f, v * 64f)
                        + .38f * valueNoise(fine, 256, u * 256f, v * 256f);
                float g = Math.max(0f, Math.min(1f, 4f * n - 1.1f));
                int gray = 30 + Math.round(225f * g);
                pixels[y * size + x] = 0xff000000 | (gray << 16) | (gray << 8) | gray;
            }
        }
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        bitmap.setPixels(pixels, 0, size, 0, 0, size, size);
        return bitmap;
    }

    private static Bitmap sDarkTile;
    private static Bitmap sFiberTile;

    private static synchronized Bitmap darkTile() {
        if (sDarkTile == null) sDarkTile = makeAlphaTile(256, 0x51ed270bL, false, 26);
        return sDarkTile;
    }

    private static synchronized Bitmap fiberTile() {
        if (sFiberTile == null) sFiberTile = makeAlphaTile(256, 0x0b270e1dL, true, 9);
        return sFiberTile;
    }

    private static Bitmap makeAlphaTile(int size, long seed, boolean light, int maxAlpha) {
        Random random = new Random(seed);
        float[] coarse = new float[64 * 64];
        float[] fine = new float[256 * 256];
        for (int i = 0; i < coarse.length; i++) coarse[i] = random.nextFloat();
        for (int i = 0; i < fine.length; i++) fine[i] = random.nextFloat();
        int[] pixels = new int[size * size];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float u = x / (float) size;
                float v = y / (float) size;
                float n = .62f * valueNoise(coarse, 64, u * 64f, v * 64f)
                        + .38f * valueNoise(fine, 256, u * 256f, v * 256f);
                float g = Math.max(0f, Math.min(1f, 4f * n - 1.1f));
                int alpha = Math.max(0, Math.min(255, Math.round(255f * g * maxAlpha / 255f)));
                int rgb = light ? 0x00f2f0eb : 0x00000000;
                pixels[y * size + x] = (alpha << 24) | rgb;
            }
        }
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        bitmap.setPixels(pixels, 0, size, 0, 0, size, size);
        return bitmap;
    }

    private static float valueNoise(float[] grid, int cells, float x, float y) {
        int x0 = (int) Math.floor(x);
        int y0 = (int) Math.floor(y);
        float fx = x - x0;
        float fy = y - y0;
        fx = fx * fx * (3f - 2f * fx);
        fy = fy * fy * (3f - 2f * fy);
        int xa = ((x0 % cells) + cells) % cells;
        int ya = ((y0 % cells) + cells) % cells;
        int xb = (xa + 1) % cells;
        int yb = (ya + 1) % cells;
        float v00 = grid[ya * cells + xa];
        float v10 = grid[ya * cells + xb];
        float v01 = grid[yb * cells + xa];
        float v11 = grid[yb * cells + xb];
        float top = v00 + (v10 - v00) * fx;
        float bottom = v01 + (v11 - v01) * fx;
        return top + (bottom - top) * fy;
    }

    private static final class Backdrop extends Drawable {
        private final Paint fill = new Paint();
        private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint grain = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint paper = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Rect rect = new Rect();
        private int cachedW;
        private int cachedH;
        private Shader glowTop;
        private Shader glowBottom;

        Backdrop() {
            fill.setColor(GROUND);
            grain.setAlpha(56);
            grain.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.MULTIPLY));
            paper.setAlpha(9);
            paper.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SCREEN));
        }

        private void ensure(int width, int height) {
            if (width == cachedW && height == cachedH) return;
            cachedW = width;
            cachedH = height;
            glowTop = new RadialGradient(0, 0, width * .52f,
                    new int[]{0x2bdc1f3a, 0x0edc1f3a, 0x00dc1f3a},
                    new float[]{0f, .54f, 1f}, Shader.TileMode.CLAMP);
            glowBottom = new RadialGradient(0, 0, width * .38f,
                    new int[]{0x12dc1f3a, 0x08dc1f3a, 0x00dc1f3a},
                    new float[]{0f, .48f, 1f}, Shader.TileMode.CLAMP);
            grain.setShader(new BitmapShader(inkTile(), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
            paper.setShader(new BitmapShader(paperTile(), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        }

        @Override public void draw(Canvas canvas) {
            rect.set(getBounds());
            if (rect.isEmpty()) return;
            int width = rect.width();
            int height = rect.height();
            ensure(width, height);
            canvas.save();
            canvas.clipRect(rect);
            canvas.drawRect(rect, fill);

            canvas.save();
            canvas.translate(rect.left + width * .84f, rect.top + height * .11f);
            canvas.scale(1f, .72f);
            glow.setShader(glowTop);
            canvas.drawCircle(0, 0, width * .52f, glow);
            canvas.restore();

            canvas.save();
            canvas.translate(rect.left + width * .04f, rect.top + height * 1.04f);
            canvas.scale(1f, .60f);
            glow.setShader(glowBottom);
            canvas.drawCircle(0, 0, width * .38f, glow);
            canvas.restore();

            canvas.drawRect(rect, grain);
            canvas.drawRect(rect, paper);
            canvas.restore();
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(ColorFilter cf) { }
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    private static final class PanelBackground extends Drawable {
        private final Paint fill = new Paint();
        private final Paint grain = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint paper = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint line = new Paint();
        private final Paint red = new Paint();
        private final Rect rect = new Rect();

        PanelBackground() {
            fill.setColor(PANEL);
            grain.setShader(new BitmapShader(darkTile(), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
            paper.setShader(new BitmapShader(fiberTile(), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
            line.setColor(0xff2d2d2d);
            red.setColor(RED);
        }

        @Override public void draw(Canvas canvas) {
            rect.set(getBounds());
            if (rect.isEmpty()) return;
            canvas.save();
            canvas.clipRect(rect);
            canvas.drawRect(rect, fill);
            canvas.drawRect(rect, grain);
            canvas.drawRect(rect, paper);
            float lineW = Math.max(1f, rect.width() * .002f);
            canvas.drawRect(rect.left, rect.top, rect.left + lineW, rect.bottom, line);
            float barW = Math.max(2f, rect.width() * .07f);
            float barH = Math.max(2f, rect.width() * .0042f);
            canvas.drawRect(rect.left, rect.top, rect.left + barW, rect.top + barH, red);
            canvas.restore();
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(ColorFilter cf) { }
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    private static final class InkDrawable extends Drawable {
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private int fillColor;
        private int borderColor;
        private final float strokeWidth;
        private final float radius;
        private final int ringColor;
        private final float ringWidth;
        private final float ringGap;
        private boolean focused;

        InkDrawable(int fillColor, int borderColor, float strokeWidth, float radius,
                    int ringColor, float ringWidth, float ringGap) {
            this.fillColor = fillColor;
            this.borderColor = borderColor;
            this.strokeWidth = strokeWidth;
            this.radius = radius;
            this.ringColor = ringColor;
            this.ringWidth = ringWidth;
            this.ringGap = ringGap;
            fillPaint.setStyle(Paint.Style.FILL);
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(strokeWidth);
            ringPaint.setStyle(Paint.Style.STROKE);
            ringPaint.setStrokeWidth(ringWidth);
            ringPaint.setColor(ringColor);
        }

        void setColors(int fill, int border) {
            fillColor = fill;
            borderColor = border;
            invalidateSelf();
        }

        void setFocused(boolean value) {
            if (focused != value) {
                focused = value;
                invalidateSelf();
            }
        }

        @Override public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) return;
            if ((fillColor >>> 24) != 0) {
                fillPaint.setColor(fillColor);
                rect.set(b.left, b.top, b.right, b.bottom);
                canvas.drawRoundRect(rect, radius, radius, fillPaint);
            }
            if (strokeWidth > 0f && (borderColor >>> 24) != 0) {
                strokePaint.setColor(borderColor);
                float in = strokeWidth / 2f;
                rect.set(b.left + in, b.top + in, b.right - in, b.bottom - in);
                canvas.drawRoundRect(rect, radius, radius, strokePaint);
            }
            if (focused && ringWidth > 0f) {
                float off = ringGap + ringWidth / 2f;
                rect.set(b.left - off, b.top - off, b.right + off, b.bottom + off);
                float r = radius + off;
                canvas.drawRoundRect(rect, r, r, ringPaint);
            }
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(ColorFilter cf) {
            fillPaint.setColorFilter(cf);
            strokePaint.setColorFilter(cf);
            ringPaint.setColorFilter(cf);
            invalidateSelf();
        }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private static final class TileFocus extends Drawable {
        private final Paint redPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint paperPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final float corner;
        private final float paperInset;
        private boolean focused;

        TileFocus(int ringSpace, float corner, float redWidth, float paperWidth) {
            this.corner = corner;
            redPaint.setStyle(Paint.Style.STROKE);
            redPaint.setColor(RED);
            redPaint.setStrokeWidth(redWidth);
            paperPaint.setStyle(Paint.Style.STROKE);
            paperPaint.setColor(PAPER);
            paperPaint.setStrokeWidth(paperWidth);
            float gapToArt = Math.max(2f, ringSpace * .25f);
            paperInset = Math.max(redWidth, Math.max(redWidth, ringSpace - gapToArt - paperWidth / 2f));
        }

        void setFocused(boolean value) {
            if (focused != value) {
                focused = value;
                invalidateSelf();
            }
        }

        @Override public void draw(Canvas canvas) {
            if (!focused) return;
            Rect b = getBounds();
            if (b.isEmpty()) return;
            float rw = redPaint.getStrokeWidth();
            float rRed = corner + rw / 2f;
            rect.set(b.left + rw / 2f, b.top + rw / 2f, b.right - rw / 2f, b.bottom - rw / 2f);
            canvas.drawRoundRect(rect, rRed, rRed, redPaint);
            rect.set(b.left + paperInset, b.top + paperInset, b.right - paperInset, b.bottom - paperInset);
            canvas.drawRoundRect(rect, Math.max(2f, corner), Math.max(2f, corner), paperPaint);
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(ColorFilter cf) {
            redPaint.setColorFilter(cf);
            paperPaint.setColorFilter(cf);
            invalidateSelf();
        }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private static final class RowDrawable extends Drawable {
        private final Paint fillPaint = new Paint();
        private final Paint linePaint = new Paint();
        private final Paint barPaint = new Paint();
        private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final int fillColor;
        private final int focusFillColor;
        private final int bottomLine;
        private final float barWidth;
        private final float ringWidth;
        private boolean focused;

        RowDrawable(int fillColor, int focusFillColor, int bottomLine, float barWidth, float ringWidth) {
            this.fillColor = fillColor;
            this.focusFillColor = focusFillColor;
            this.bottomLine = bottomLine;
            this.barWidth = barWidth;
            this.ringWidth = ringWidth;
            barPaint.setColor(RED);
            ringPaint.setColor(PAPER);
            ringPaint.setStyle(Paint.Style.STROKE);
            ringPaint.setStrokeWidth(ringWidth);
        }

        void setFocused(boolean value) {
            if (focused != value) {
                focused = value;
                invalidateSelf();
            }
        }

        @Override public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) return;
            int bg = focused ? focusFillColor : fillColor;
            if ((bg >>> 24) != 0) {
                fillPaint.setColor(bg);
                canvas.drawRect(b, fillPaint);
            }
            if (bottomLine != 0) {
                linePaint.setColor(bottomLine);
                float lw = Math.max(1f, b.width() * .002f);
                canvas.drawRect(b.left, b.bottom - lw, b.right, b.bottom, linePaint);
            }
            if (focused) {
                canvas.drawRect(b.left, b.top, b.left + barWidth, b.bottom, barPaint);
                float in = ringWidth / 2f + .5f;
                rect.set(b.left + in, b.top + in, b.right - in, b.bottom - in);
                canvas.drawRect(rect, ringPaint);
            }
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(ColorFilter cf) {
            fillPaint.setColorFilter(cf);
            linePaint.setColorFilter(cf);
            barPaint.setColorFilter(cf);
            ringPaint.setColorFilter(cf);
            invalidateSelf();
        }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private static final class TagBackground extends Drawable {
        private final Paint paint = new Paint();
        private final float bar;

        TagBackground(float bar) {
            this.bar = bar;
        }

        @Override public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) return;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xff353535);
            canvas.drawRect(b, paint);
            int inset = Math.max(1, Math.round(b.width() * .004f));
            paint.setColor(PANEL);
            canvas.drawRect(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset, paint);
            paint.setColor(RED);
            canvas.drawRect(b.left, b.top, b.left + bar, b.bottom, paint);
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(ColorFilter cf) { }
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    private static final class ToastBackground extends Drawable {
        private final Paint paint = new Paint();
        private final float bar;

        ToastBackground(float bar) {
            this.bar = bar;
        }

        @Override public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) return;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(PAPER);
            canvas.drawRect(b, paint);
            paint.setColor(RED);
            canvas.drawRect(b.left, b.top, b.left + bar, b.bottom, paint);
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(ColorFilter cf) { }
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    @Override public void onBackPressed() { /* Stay on Home. */ }
}
