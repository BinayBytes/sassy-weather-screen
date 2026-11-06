package tv.sassyweather;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/** Consistent resolution-independent weather artwork, replacing platform-dependent emoji glyphs. */
public final class WeatherIconView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int code;
    private boolean day = true;

    public WeatherIconView(Context context, AttributeSet attrs) { super(context, attrs); }
    public WeatherIconView(Context context) { super(context); }
    public void setWeather(int code, boolean day) { this.code = code; this.day = day; invalidate(); }

    @Override protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight(), s = Math.min(w, h);
        if (s <= 0f) return;
        canvas.save();
        canvas.translate((w - s) / 2f, (h - s) / 2f);
        float u = s / 100f;
        boolean rain = (code >= 51 && code <= 67) || (code >= 80 && code <= 82);
        boolean snow = (code >= 71 && code <= 77) || code == 85 || code == 86;
        // Sun or moon only behind clear and partly cloudy skies; overcast, fog, rain, snow and storms are all cloud.
        if (code <= 2) { if (day) sun(canvas, u, code == 0 ? 1f : .88f); else moon(canvas, u); }
        if (code >= 1) cloud(canvas, u);
        if (rain) rain(canvas, u);
        if (snow) snow(canvas, u);
        if (code >= 95) bolt(canvas, u);
        canvas.restore();
    }

    private void sun(Canvas c, float u, float alpha) {
        paint.setColor((int) (alpha * 255) << 24 | 0x00FFC928); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(5f * u); paint.setStrokeCap(Paint.Cap.ROUND);
        float cx = 66f * u, cy = 34f * u;
        for (int i = 0; i < 8; i++) { double a = i * Math.PI / 4d; c.drawLine(cx + (float)Math.cos(a) * 25f*u, cy + (float)Math.sin(a) * 25f*u, cx + (float)Math.cos(a) * 35f*u, cy + (float)Math.sin(a) * 35f*u, paint); }
        paint.setStyle(Paint.Style.FILL); c.drawCircle(cx, cy, 18f * u, paint);
    }

    private void cloud(Canvas c, float u) {
        paint.setStyle(Paint.Style.FILL); paint.setColor(0xFFF8FBFF);
        c.drawCircle(37f*u, 54f*u, 19f*u, paint); c.drawCircle(55f*u, 45f*u, 24f*u, paint); c.drawCircle(75f*u, 57f*u, 17f*u, paint);
        c.drawRoundRect(new RectF(19f*u, 55f*u, 91f*u, 76f*u), 12f*u, 12f*u, paint);
        paint.setColor(0x25000045); c.drawRoundRect(new RectF(21f*u, 67f*u, 89f*u, 77f*u), 9f*u, 9f*u, paint);
    }

    private void rain(Canvas c, float u) {
        paint.setColor(0xFF58D8FF); paint.setStyle(Paint.Style.STROKE); paint.setStrokeCap(Paint.Cap.ROUND); paint.setStrokeWidth(5f*u);
        c.drawLine(36f*u, 81f*u, 32f*u, 93f*u, paint); c.drawLine(56f*u, 81f*u, 52f*u, 95f*u, paint); c.drawLine(76f*u, 81f*u, 72f*u, 93f*u, paint);
    }

    private void snow(Canvas c, float u) {
        paint.setColor(0xFFFFFFFF); paint.setStyle(Paint.Style.FILL);
        c.drawCircle(36f*u, 87f*u, 4f*u, paint); c.drawCircle(56f*u, 91f*u, 4f*u, paint); c.drawCircle(76f*u, 87f*u, 4f*u, paint);
    }

    private void bolt(Canvas c, float u) {
        paint.setColor(0xFFFFD343); paint.setStyle(Paint.Style.FILL);
        android.graphics.Path p = new android.graphics.Path();
        p.moveTo(58f*u, 74f*u); p.lineTo(44f*u, 90f*u); p.lineTo(54f*u, 90f*u); p.lineTo(48f*u, 100f*u);
        p.lineTo(68f*u, 82f*u); p.lineTo(57f*u, 82f*u); p.close();
        c.drawPath(p, paint);
    }

    private void moon(Canvas c, float u) {
        paint.setStyle(Paint.Style.FILL); paint.setColor(0xFFFFD343); c.drawCircle(51f*u, 48f*u, 29f*u, paint);
        paint.setColor(0xFF30218C); c.drawCircle(64f*u, 34f*u, 28f*u, paint);
        paint.setColor(0x55C69100); c.drawCircle(38f*u, 63f*u, 5f*u, paint); c.drawCircle(50f*u, 70f*u, 3.5f*u, paint);
    }
}
