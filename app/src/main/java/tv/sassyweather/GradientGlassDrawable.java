package tv.sassyweather;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** One low-opacity, single-rim glass material for all weather capsules. */
final class GradientGlassDrawable extends Drawable {
    private final float radius;
    private final float opacity;
    private final boolean dark;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint highlight = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    GradientGlassDrawable(float radius, float opacity, String mode) {
        this.radius = radius;
        this.opacity = Math.max(.35f, Math.min(1.5f, opacity));
        this.dark = DashboardPrefs.NIGHT.equals(mode) || DashboardPrefs.SLEEP.equals(mode);
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(1.5f);
    }

    @Override protected void onBoundsChange(android.graphics.Rect bounds) {
        rect.set(bounds.left + .75f, bounds.top + .75f, bounds.right - .75f, bounds.bottom - .75f);
        float x0 = rect.left, y0 = rect.top, x1 = rect.right, y1 = rect.bottom;
        // 14% -> 10% white keeps the ambient scene visible rather than looking frosted.
        int brightTop = Math.round((dark ? 16f : 36f) * opacity);
        int brightBottom = Math.round((dark ? 10f : 26f) * opacity);
        int rimTop = Math.round((dark ? 86f : 184f) * opacity);
        int rimBottom = Math.round((dark ? 52f : 140f) * opacity);
        fill.setShader(new LinearGradient(x0, y0, x1, y1,
                new int[]{0x00FFFFFF | (brightTop << 24), 0x00FFFFFF | (brightBottom << 24)}, null, Shader.TileMode.CLAMP));
        border.setShader(new LinearGradient(x0, y0, x1, y1,
                new int[]{0x00FFFFFF | (rimTop << 24), 0x00FFFFFF | (rimBottom << 24)}, null, Shader.TileMode.CLAMP));
        highlight.setShader(new LinearGradient(x0, y0, x0, y0 + rect.height() * .34f,
                new int[]{0x38FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
        shade.setShader(new LinearGradient(x0, y0 + rect.height() * .52f, x0, y1,
                new int[]{0x000E0030, 0x260E0030}, null, Shader.TileMode.CLAMP));
    }

    @Override public void draw(Canvas canvas) {
        float r = Math.max(0f, radius - .75f);
        canvas.drawRoundRect(rect, r, r, fill);
        canvas.save();
        canvas.clipRect(rect.left, rect.top, rect.right, rect.top + rect.height() * .42f);
        canvas.drawRoundRect(rect, r, r, highlight);
        canvas.restore();
        canvas.save();
        canvas.clipRect(rect.left, rect.top + rect.height() * .55f, rect.right, rect.bottom);
        canvas.drawRoundRect(rect, r, r, shade);
        canvas.restore();
        canvas.drawRoundRect(rect, r, r, border);
    }

    @Override public void setAlpha(int alpha) { }
    @Override public void setColorFilter(ColorFilter colorFilter) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
