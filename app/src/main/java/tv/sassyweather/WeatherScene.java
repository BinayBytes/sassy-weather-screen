package tv.sassyweather;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Live weather data rendered on a fixed 1600 x 900 reference artboard. */
final class WeatherScene {
    private static final long REFRESH_MS = 15 * 60_000L;
    private static final long STALE_MS = 20 * 60_000L;
    private static final long TOO_OLD_MS = 6 * 60 * 60_000L;
    private static final float ART_W = 1600f;
    private static final float ART_H = 900f;

    private final Context context;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final FrameLayout content, weather;
    private final LinearLayout clock;
    private final TextView clockHours, clockMinutes, date, nowTemp, nowDegree,
            nowUnit, nowText, nowDetail, place;
    private final WeatherIconView nowIcon;
    private final ClockColonView clockColon;
    private final LinearLayout nowCard, nowWords, days, placeCard;
    private final ImageView placePin;
    private final View divider;
    private boolean running;
    private boolean hasForecast;
    /** The lighting mode the glass capsules were last built for. */
    private String appliedMode;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            updateClockAndLighting();
            if (running) handler.postDelayed(this, 1_000L);
        }
    };

    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            fetch();
            handler.postDelayed(this, REFRESH_MS);
        }
    };

    WeatherScene(Context context, View root) {
        this.context = context;
        content = root.findViewById(R.id.content);
        weather = root.findViewById(R.id.weather);
        clock = root.findViewById(R.id.clock);
        clockHours = root.findViewById(R.id.clockHours);
        clockColon = root.findViewById(R.id.clockColon);
        clockMinutes = root.findViewById(R.id.clockMinutes);
        date = root.findViewById(R.id.date);
        nowIcon = root.findViewById(R.id.nowIcon);
        nowTemp = root.findViewById(R.id.nowTemp);
        nowDegree = root.findViewById(R.id.nowDegree);
        nowUnit = root.findViewById(R.id.nowUnit);
        nowText = root.findViewById(R.id.nowText);
        nowDetail = root.findViewById(R.id.nowDetail);
        place = root.findViewById(R.id.place);
        nowCard = root.findViewById(R.id.nowCard);
        nowWords = root.findViewById(R.id.nowWords);
        days = root.findViewById(R.id.days);
        placeCard = root.findViewById(R.id.placeCard);
        placePin = root.findViewById(R.id.placePin);
        divider = root.findViewById(R.id.divider);
    }

    void start() {
        running = true;
        Weather.Forecast cached = Weather.cached(context);
        show(cached);
        content.setAlpha(0f);
        content.post(() -> {
            layoutReferenceGrid();
            content.animate().alpha(1f).setDuration(900).start();
        });
        handler.removeCallbacksAndMessages(null);
        handler.post(tick);
        boolean stale = cached == null || System.currentTimeMillis() - cached.fetchedAt > STALE_MS;
        handler.postDelayed(refresh, stale ? 0 : REFRESH_MS);
    }

    void stop() {
        running = false;
        handler.removeCallbacksAndMessages(null);
        content.animate().cancel();
    }

    void destroy() {
        stop();
        io.shutdownNow();
    }

    private void fetch() {
        io.execute(() -> {
            Weather.Forecast forecast;
            try {
                forecast = Weather.fetch(context);
            } catch (Exception ignored) {
                return;
            }
            Weather.Forecast result = forecast;
            handler.post(() -> {
                if (running && result != null) show(result);
            });
        });
    }

    private void show(Weather.Forecast forecast) {
        if (forecast == null || System.currentTimeMillis() - forecast.fetchedAt > TOO_OLD_MS) {
            hasForecast = false;
            weather.setVisibility(View.GONE);
            return;
        }
        hasForecast = true;
        nowIcon.setWeather(forecast.code, forecast.day);
        nowTemp.setText(Integer.toString(forecast.temp));
        nowText.setText(Weather.describe(forecast.code));
        nowDetail.setText("H " + forecast.max + "°   L " + forecast.min + "°   ·   Feels " + forecast.feels + "°");
        place.setText(forecast.place);

        days.removeAllViews();
        for (Weather.Day dayForecast : forecast.days) {
            LinearLayout card = new LinearLayout(context);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);

            TextView day = label(dayForecast.name, 18, 0xF2FFFFFF, R.font.outfit_medium, 0f);
            WeatherIconView icon = new WeatherIconView(context);
            icon.setWeather(dayForecast.code, true);
            TextView temps = label(dayForecast.max + "°  " + dayForecast.min + "°", 19,
                    0xFFFFFFFF, R.font.outfit_medium, 0.01f);
            day.setGravity(Gravity.CENTER);
            temps.setGravity(Gravity.CENTER);
            card.addView(day);
            card.addView(icon);
            card.addView(temps);
            days.addView(card);
        }
        weather.setVisibility(hideWeatherForSleep() ? View.GONE : View.VISIBLE);
        content.post(this::layoutReferenceGrid);
    }

    /** Maps the uploaded 16:9 reference to any panel without changing its proportions. */
    private void layoutReferenceGrid() {
        int panelW = content.getWidth();
        int panelH = content.getHeight();
        if (panelW == 0 || panelH == 0) return;
        appliedMode = DashboardPrefs.resolvedMode(context);

        float scale = Math.min(panelW / ART_W, panelH / ART_H);
        int originX = Math.round((panelW - ART_W * scale) / 2f);
        int originY = Math.round((panelH - ART_H * scale) / 2f);

        // Clock and date: fixed baselines from the reference, not a flowing vertical stack.
        box(clock, originX, refY(74, scale, originY), Math.round(ART_W * scale), wrap());
        clockHours.setTextSize(TypedValue.COMPLEX_UNIT_PX, 156f * scale);
        clockMinutes.setTextSize(TypedValue.COMPLEX_UNIT_PX, 156f * scale);
        LinearLayout.LayoutParams colonLp = new LinearLayout.LayoutParams(ref(45, scale), ref(156, scale));
        colonLp.gravity = Gravity.CENTER_VERTICAL;
        clockColon.setLayoutParams(colonLp);
        clockColon.setTranslationY(0f);
        box(date, originX, refY(278, scale, originY), Math.round(ART_W * scale), wrap());
        date.setTextSize(TypedValue.COMPLEX_UNIT_PX, 34f * scale);

        // Main card: x 374, y 364, width 852, height 155 on the 1600 x 900 artboard.
        int mainW = ref(852, scale), mainH = ref(155, scale);
        box(nowCard, refX(374, scale, originX), refY(364, scale, originY), mainW, mainH);
        nowCard.setPadding(ref(52, scale), 0, ref(52, scale), 0);
        nowCard.setBackground(glassPx(ref(30, scale)));
        styleMain(scale);

        // Three identical cards: 270 x 171 with a fixed 25-pixel reference gap.
        int smallW = ref(270, scale), smallH = ref(171, scale), gap = ref(25, scale);
        int smallX = refX(371, scale, originX), smallY = refY(547, scale, originY);
        int groupW = smallW * 3 + gap * 2;
        box(days, smallX, smallY, groupW, smallH);
        for (int i = 0; i < days.getChildCount(); i++) {
            LinearLayout card = (LinearLayout) days.getChildAt(i);
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(smallW, smallH);
            if (i > 0) cardLp.setMarginStart(gap);
            card.setLayoutParams(cardLp);
            card.setPadding(0, 0, 0, 0);
            card.setBackground(glassPx(ref(25, scale)));
            styleForecast(card, scale);
        }

        // The reference location pill is always 296 x 67; its live city label is centred inside.
        int placeW = ref(296, scale), placeH = ref(67, scale);
        box(placeCard, refX(652, scale, originX), refY(750, scale, originY), placeW, placeH);
        placeCard.setBackground(glassPx(ref(30, scale)));
        placeCard.setPadding(ref(23, scale), 0, ref(23, scale), 0);
        place.setTextSize(TypedValue.COMPLEX_UNIT_PX, 20f * scale);
        place.setSingleLine(true);
        place.setMaxWidth(ref(220, scale));
        LinearLayout.LayoutParams pinLp = new LinearLayout.LayoutParams(ref(24, scale), ref(24, scale));
        pinLp.setMarginEnd(ref(12, scale));
        placePin.setLayoutParams(pinLp);
    }

    private void styleMain(float scale) {
        nowTemp.setTextSize(TypedValue.COMPLEX_UNIT_PX, 90f * scale);
        nowDegree.setTextSize(TypedValue.COMPLEX_UNIT_PX, 34f * scale);
        nowUnit.setTextSize(TypedValue.COMPLEX_UNIT_PX, 37f * scale);
        nowText.setTextSize(TypedValue.COMPLEX_UNIT_PX, 29f * scale);
        nowDetail.setTextSize(TypedValue.COMPLEX_UNIT_PX, 20f * scale);

        LinearLayout.LayoutParams iconLp = linear(nowIcon);
        iconLp.width = ref(88, scale);
        iconLp.height = ref(88, scale);
        iconLp.gravity = Gravity.CENTER_VERTICAL;
        nowIcon.setLayoutParams(iconLp);
        LinearLayout.LayoutParams tempLp = linear(nowTemp);
        tempLp.setMarginStart(ref(24, scale));
        tempLp.gravity = Gravity.CENTER_VERTICAL;
        nowTemp.setLayoutParams(tempLp);
        LinearLayout.LayoutParams degreeLp = linear(nowDegree);
        degreeLp.gravity = Gravity.TOP;
        degreeLp.topMargin = ref(34, scale);
        nowDegree.setLayoutParams(degreeLp);
        LinearLayout.LayoutParams unitLp = linear(nowUnit);
        unitLp.gravity = Gravity.TOP;
        unitLp.topMargin = ref(37, scale);
        nowUnit.setLayoutParams(unitLp);
        LinearLayout.LayoutParams dividerLp = linear(divider);
        dividerLp.width = 1;
        dividerLp.height = ref(81, scale);
        dividerLp.setMarginStart(ref(42, scale));
        dividerLp.setMarginEnd(ref(42, scale));
        dividerLp.gravity = Gravity.CENTER_VERTICAL;
        divider.setLayoutParams(dividerLp);
        LinearLayout.LayoutParams wordsLp = linear(nowWords);
        wordsLp.gravity = Gravity.CENTER_VERTICAL;
        nowWords.setLayoutParams(wordsLp);
    }

    private void styleForecast(LinearLayout card, float scale) {
        TextView day = (TextView) card.getChildAt(0);
        WeatherIconView icon = (WeatherIconView) card.getChildAt(1);
        TextView temps = (TextView) card.getChildAt(2);
        day.setTextSize(TypedValue.COMPLEX_UNIT_PX, 25f * scale);
        temps.setTextSize(TypedValue.COMPLEX_UNIT_PX, 23f * scale);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(ref(48, scale), ref(48, scale));
        iconLp.topMargin = ref(5, scale);
        iconLp.bottomMargin = ref(5, scale);
        icon.setLayoutParams(iconLp);
    }

    private LinearLayout.LayoutParams linear(View view) {
        return (LinearLayout.LayoutParams) view.getLayoutParams();
    }

    private TextView label(String value, int sp, int color, int font, float spacing) {
        TextView text = new TextView(context);
        text.setText(value);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        text.setTextColor(color);
        text.setLetterSpacing(spacing);
        if (font != 0) text.setTypeface(context.getResources().getFont(font));
        return text;
    }

    private void box(View view, int x, int y, int width, int height) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(width, height);
        lp.leftMargin = x;
        lp.topMargin = y;
        view.setLayoutParams(lp);
    }

    private int ref(float value, float scale) { return Math.round(value * scale); }
    private int refX(float value, float scale, int origin) { return origin + ref(value, scale); }
    private int refY(float value, float scale, int origin) { return origin + ref(value, scale); }
    private int wrap() { return FrameLayout.LayoutParams.WRAP_CONTENT; }

    /** One shared reference-style gradient glass material for all capsules. */
    private GradientGlassDrawable glassPx(int radius) {
        return new GradientGlassDrawable(radius, DashboardPrefs.glass(context), DashboardPrefs.resolvedMode(context));
    }

    private boolean hideWeatherForSleep() {
        return DashboardPrefs.SLEEP.equals(DashboardPrefs.resolvedMode(context))
                && DashboardPrefs.get(context).getBoolean(DashboardPrefs.HIDE_SLEEP, false);
    }

    private void updateClockAndLighting() {
        boolean is24 = DashboardPrefs.get(context).getBoolean("twentyFour", true);
        TimeZone kolkata = DashboardPrefs.ZONE;
        Date now = new Date();
        clockHours.setText(format(is24 ? "HH" : "h", now, kolkata));
        clockMinutes.setText(format("mm", now, kolkata));
        date.setText(format("EEEE, d MMMM", now, kolkata));
        String mode = DashboardPrefs.resolvedMode(context);
        // The glass is built for one mode; rebuild it when Auto crosses 18:00, 21:00, 23:00 or 06:00.
        if (!mode.equals(appliedMode)) layoutReferenceGrid();
        nudge();
        int text = DashboardPrefs.SLEEP.equals(mode) ? 0x4F8B9EAA
                : DashboardPrefs.NIGHT.equals(mode) ? 0xC8D9E4EE : 0xF7FFFFFF;
        text = (text & 0x00FFFFFF) | (Math.round(((text >>> 24) & 0xFF) * DashboardPrefs.clock(context)) << 24);
        clockHours.setTextColor(text); clockMinutes.setTextColor(text); date.setTextColor(text);
        clockColon.setColor(text);
        // Weather text and capsules follow the same dimming as the clock after dark.
        weather.setAlpha(DashboardPrefs.SLEEP.equals(mode) ? .35f : DashboardPrefs.NIGHT.equals(mode) ? .75f : 1f);
        if (hasForecast) weather.setVisibility(hideWeatherForSleep() ? View.GONE : View.VISIBLE);
    }

    /** Burn-in protection: shifts the whole scene a few pixels, to a new spot every minute. */
    private void nudge() {
        long minute = System.currentTimeMillis() / 60_000L;
        float d = context.getResources().getDisplayMetrics().density;
        content.setTranslationX((((minute * 7) % 25) - 12) * d);
        content.setTranslationY((((minute * 11) % 25) - 12) * d);
    }

    private static String format(String pattern, Date date, TimeZone zone) {
        SimpleDateFormat out = new SimpleDateFormat(pattern, Locale.getDefault());
        out.setTimeZone(zone);
        return out.format(date);
    }
}
