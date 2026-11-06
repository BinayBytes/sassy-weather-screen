package tv.sassyweather;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Pick the city for the forecast (or go back to automatic location) and preview the screensaver. Also takes a
 * city from adb, picking the first match: am start -n tv.sassyweather/.SettingsActivity --es city "Budapest",
 * or --ez auto true for automatic.
 */
public class SettingsActivity extends Activity {

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private TextView current;
    private TextView status;
    private EditText query;
    private LinearLayout results;
    private Button lightingButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Typeface light = getResources().getFont(R.font.outfit_light);
        Typeface regular = getResources().getFont(R.font.outfit_regular);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(96), dp(64), dp(96), dp(48));

        TextView title = text(getString(R.string.app_name), 40, 0xE6FFFFFF, light);
        root.addView(title);
        current = text("", 18, 0x99FFFFFF, regular);
        current.setPadding(0, dp(6), 0, dp(28));
        root.addView(current);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        query = new EditText(this);
        query.setHint(R.string.settings_hint);
        query.setSingleLine(true);
        query.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        query.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        query.setOnEditorActionListener((v, actionId, event) -> {
            boolean enter = event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN;
            if (actionId == EditorInfo.IME_ACTION_SEARCH || enter) {
                search(query.getText().toString(), false);
                return true;
            }
            return false;
        });
        row.addView(query, new LinearLayout.LayoutParams(dp(420), ViewGroup.LayoutParams.WRAP_CONTENT));
        Button go = new Button(this);
        go.setText(R.string.search);
        go.setOnClickListener(v -> search(query.getText().toString(), false));
        LinearLayout.LayoutParams goLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        goLp.setMarginStart(dp(16));
        row.addView(go, goLp);
        Button auto = new Button(this);
        auto.setText(R.string.automatic);
        auto.setOnClickListener(v -> useAutomatic());
        row.addView(auto, goLp);
        Button preview = new Button(this);
        preview.setText(R.string.preview);
        preview.setOnClickListener(v -> startActivity(new Intent(this, PreviewActivity.class)));
        row.addView(preview, goLp);
        root.addView(row);

        addDashboardControls(root, regular);

        status = text("", 16, 0x99FFFFFF, regular);
        status.setPadding(0, dp(12), 0, dp(8));
        root.addView(status);
        results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        root.addView(results);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xFF090C14);
        scroll.addView(root);
        setContentView(scroll);
        root.post(() -> styleButtons(root));
        showCurrent();

        if (!handleExtras(getIntent()) && Weather.isAuto(this) && Weather.placeName(this) == null) useAutomatic();
    }

    /** The page is already open: an adb start brings it to the front with the new extras. */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleExtras(intent);
    }

    /** The adb extras: --es city NAME or --ez auto true. False when there were none. */
    private boolean handleExtras(Intent intent) {
        String lighting = intent.getStringExtra("mode");
        if (DashboardPrefs.AUTO.equals(lighting) || DashboardPrefs.DAY.equals(lighting)
                || DashboardPrefs.EVENING.equals(lighting) || DashboardPrefs.NIGHT.equals(lighting)
                || DashboardPrefs.SLEEP.equals(lighting)) {
            // The dream can start immediately after an adb/remote choice; persist before it reads this.
            DashboardPrefs.get(this).edit().putString(DashboardPrefs.MODE, lighting)
                    .putBoolean("manualLighting", !DashboardPrefs.AUTO.equals(lighting)).commit();
            if (lightingButton != null) updateLightingButton(lightingButton);
            return true;
        }
        String city = intent.getStringExtra("city");
        if (city != null && !city.trim().isEmpty()) {
            search(city, true);
            return true;
        }
        if (intent.getBooleanExtra("auto", false)) {
            useAutomatic();
            return true;
        }
        return false;
    }

    /** Switch to the IP-based location and look it up now, so the page can say where it landed. */
    private void useAutomatic() {
        Weather.setAuto(this);
        results.removeAllViews();
        status.setText(R.string.locating);
        showCurrent();
        io.execute(() -> {
            boolean ok;
            try {
                Weather.locateIfNeeded(this);
                ok = true;
            } catch (Exception e) {
                ok = false;
            }
            boolean found = ok;
            main.post(() -> {
                if (isFinishing()) return;
                status.setText(found ? "" : getString(R.string.locate_failed));
                showCurrent();
            });
        });
    }

    @Override
    protected void onDestroy() {
        io.shutdownNow();
        super.onDestroy();
    }

    private void showCurrent() {
        String place = Weather.placeName(this);
        String text = place == null ? getString(R.string.no_city) : "Forecast for " + place;
        if (Weather.isAuto(this)) text += "  ·  " + getString(R.string.automatic_note);
        current.setText(text);
    }

    /** pickFirst: from the adb extra, choose the first match without asking. */
    private void search(String name, boolean pickFirst) {
        if (name.trim().isEmpty()) return;
        status.setText(R.string.searching);
        results.removeAllViews();
        io.execute(() -> {
            List<Weather.Place> found;
            try {
                found = Weather.search(name);
            } catch (Exception e) {
                main.post(() -> status.setText(R.string.search_failed));
                return;
            }
            main.post(() -> {
                if (isFinishing()) return;
                if (found.isEmpty()) {
                    status.setText(R.string.no_results);
                } else if (pickFirst) {
                    choose(found.get(0));
                } else {
                    status.setText("");
                    for (Weather.Place p : found) {
                        Button b = new Button(this);
                        b.setText(p.label);
                        b.setAllCaps(false);
                        b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                        b.setOnClickListener(v -> choose(p));
                        results.addView(b, new LinearLayout.LayoutParams(dp(640), ViewGroup.LayoutParams.WRAP_CONTENT));
                    }
                    results.getChildAt(0).requestFocus();
                }
            });
        });
    }

    private void choose(Weather.Place p) {
        Weather.setPlace(this, p);
        results.removeAllViews();
        status.setText(p.label);
        showCurrent();
    }

    private TextView text(String s, int sp, int color, Typeface face) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(face);
        return t;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    /** Native, D-pad focusable dashboard controls. Preferences apply on the next preview/dream start. */
    private void addDashboardControls(LinearLayout root, Typeface regular) {
        TextView heading = text("Ambient dashboard", 25, 0xE6FFFFFF, regular);
        heading.setPadding(0, dp(34), 0, dp(8));
        root.addView(heading);
        SharedPreferences p = DashboardPrefs.get(this);

        Button lighting = new Button(this);
        lightingButton = lighting;
        updateLightingButton(lighting);
        lighting.setOnClickListener(v -> {
            String current = DashboardPrefs.mode(this);
            String next = DashboardPrefs.AUTO.equals(current) ? DashboardPrefs.DAY
                    : DashboardPrefs.DAY.equals(current) ? DashboardPrefs.EVENING
                    : DashboardPrefs.EVENING.equals(current) ? DashboardPrefs.NIGHT
                    : DashboardPrefs.NIGHT.equals(current) ? DashboardPrefs.SLEEP : DashboardPrefs.AUTO;
            p.edit().putString(DashboardPrefs.MODE, next)
                    .putBoolean("manualLighting", !DashboardPrefs.AUTO.equals(next)).apply(); updateLightingButton(lighting);
        });
        root.addView(lighting, wide());

        addSlider(root, "Background intensity", DashboardPrefs.INTENSITY, .10f, 1.20f);
        addSlider(root, "Clock brightness", DashboardPrefs.CLOCK, .20f, 1.00f);
        addSlider(root, "Animation speed", DashboardPrefs.SPEED, 0f, 1.50f);
        addSlider(root, "Glass transparency", DashboardPrefs.GLASS, .35f, 1.50f);

        addToggle(root, "Random colour switching", DashboardPrefs.RANDOM, true);
        Button palette = new Button(this);
        updatePaletteButton(palette);
        palette.setOnClickListener(v -> { p.edit().putInt("palette", (p.getInt("palette", 0) + 1) % 5).apply(); updatePaletteButton(palette); });
        root.addView(palette, wide());
        addToggle(root, "Enable animation", DashboardPrefs.ANIMATION, true);
        addToggle(root, "Hide weather in Sleep", DashboardPrefs.HIDE_SLEEP, false);
        addToggle(root, "24-hour clock", "twentyFour", true);
    }

    private void addSlider(LinearLayout root, String label, String key, float min, float max) {
        SharedPreferences p = DashboardPrefs.get(this);
        TextView name = text(label + "  " + Math.round(p.getFloat(key, 1f) * 100) + "%", 17, 0xCCFFFFFF, getResources().getFont(R.font.outfit_regular));
        name.setPadding(0, dp(13), 0, 0); root.addView(name);
        SeekBar slider = new SeekBar(this); slider.setMax(100);
        slider.setProgress(Math.round((p.getFloat(key, 1f) - min) * 100f / (max - min)));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seek, int progress, boolean user) {
                float value = min + (max - min) * progress / 100f;
                p.edit().putFloat(key, value).apply(); name.setText(label + "  " + Math.round(value * 100) + "%");
            }
            @Override public void onStartTrackingTouch(SeekBar seek) { }
            @Override public void onStopTrackingTouch(SeekBar seek) { }
        });
        root.addView(slider, new LinearLayout.LayoutParams(dp(620), ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void addToggle(LinearLayout root, String label, String key, boolean fallback) {
        SharedPreferences p = DashboardPrefs.get(this);
        Button b = new Button(this); b.setAllCaps(false);
        b.setText(label + ": " + (p.getBoolean(key, fallback) ? "On" : "Off"));
        b.setOnClickListener(v -> { boolean on = !p.getBoolean(key, fallback); p.edit().putBoolean(key, on).apply(); b.setText(label + ": " + (on ? "On" : "Off")); });
        root.addView(b, wide());
    }

    private void updateLightingButton(Button b) {
        String selected = DashboardPrefs.mode(this);
        b.setText("Lighting: " + selected.substring(0, 1).toUpperCase() + selected.substring(1));
    }

    private void updatePaletteButton(Button b) {
        b.setText("Gradient palette: " + (DashboardPrefs.get(this).getInt("palette", 0) + 1));
    }

    private LinearLayout.LayoutParams wide() { return new LinearLayout.LayoutParams(dp(640), ViewGroup.LayoutParams.WRAP_CONTENT); }

    /** Dark violet focus state keeps the D-pad selection legible on a TV from across the room. */
    private void styleButtons(ViewGroup group) {
        for (int i = 0; i < group.getChildCount(); i++) {
            android.view.View child = group.getChildAt(i);
            if (child instanceof Button) ((Button) child).setBackground(buttonBackground());
            if (child instanceof ViewGroup) styleButtons((ViewGroup) child);
        }
    }

    private StateListDrawable buttonBackground() {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused}, pill(0xFF27105C, 0xFFD7C1FF));
        states.addState(new int[]{android.R.attr.state_pressed}, pill(0xFF30166B, 0xFFFFFFFF));
        states.addState(new int[]{}, pill(0x384B2D82, 0x70FFFFFF));
        return states;
    }

    private GradientDrawable pill(int color, int stroke) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color); shape.setCornerRadius(dp(12)); shape.setStroke(dp(1), stroke);
        return shape;
    }
}
