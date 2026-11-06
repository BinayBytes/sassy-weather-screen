package tv.sassyweather;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

/** Animated layered ambient background based on the supplied glass-dashboard reference. */
public final class SassyBackdrop extends View {
    private static final long FRAME_MS = 50L, PALETTE_MS = 25_000L, FADE_MS = 8_000L;
    private static final int[][] PALETTES = {
            {0xFF052D83, 0xFF4730EE, 0xFF9B09CF, 0xFFF65C86, 0xFFFF9C51},
            {0xFF003B86, 0xFF0B77E9, 0xFF782BD0, 0xFFE72DBE, 0xFFFF8C6B},
            {0xFF07265E, 0xFF3E36BC, 0xFFB027DC, 0xFFF03F8E, 0xFFFFC078},
            {0xFF00395B, 0xFF177CB0, 0xFF7036E7, 0xFFEC3D8F, 0xFFF28A53},
            {0xFF14256D, 0xFF5150EC, 0xFF9C28DB, 0xFFFC579B, 0xFFFFAC65}
    };
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Path wave = new Path();

    public SassyBackdrop(Context context, AttributeSet attrs) { super(context, attrs); setWillNotDraw(false); }

    @Override protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        long now = SystemClock.elapsedRealtime();
        int step = (int) (now / PALETTE_MS);
        float fade = Math.min(1f, (now % PALETTE_MS) / (float) FADE_MS);
        int[] from = PALETTES[step % PALETTES.length], to = PALETTES[(step + 1) % PALETTES.length], c = new int[5];
        for (int i = 0; i < c.length; i++) c[i] = mix(from[i], to[i], fade);

        paint.setShader(new LinearGradient(0, h, w, 0, new int[]{c[0], c[2], c[3]}, new float[]{0f, .68f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        radial(canvas, w * .05f, h * .80f, w * .54f, alpha(c[1], 235));
        radial(canvas, w * .53f, h * .40f, w * .60f, alpha(c[2], 158));
        radial(canvas, w * .64f, h * .76f, w * .55f, alpha(c[3], 138));
        radial(canvas, w * .94f, h * .47f, w * .43f, alpha(c[4], 224));
        float drift = (float) Math.sin(now / 11_000d) * .035f;
        lowerWave(canvas, w, h, drift, c);
        upperHaze(canvas, w, h, -drift, c);
        radial(canvas, w * .50f, h * .52f, w * .50f, 0x251F00A0);
        paint.setShader(null);
        postInvalidateDelayed(FRAME_MS);
    }

    private void radial(Canvas c, float x, float y, float r, int center) {
        paint.setShader(new RadialGradient(x, y, r, new int[]{center, alpha(center, 0)}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, paint);
    }

    /** Soft, filled cyan-to-magenta silhouette: there is intentionally no thin outline. */
    private void lowerWave(Canvas c, float w, float h, float shift, int[] colors) {
        wave.reset(); wave.moveTo(-w * .16f, h * (.71f + shift));
        wave.cubicTo(w * .08f, h * (.50f + shift), w * .24f, h * (.62f + shift), w * .43f, h * (.69f + shift));
        wave.cubicTo(w * .61f, h * (.75f + shift), w * .79f, h * (.57f + shift), w * 1.16f, h * (.49f + shift));
        wave.lineTo(w * 1.16f, h * 1.14f); wave.lineTo(-w * .16f, h * 1.14f); wave.close();
        paint.setShader(new LinearGradient(0, h * .58f, w, h, new int[]{alpha(colors[1], 208), alpha(colors[2], 162), alpha(colors[3], 186)}, null, Shader.TileMode.CLAMP));
        c.drawPath(wave, paint);
        radial(c, w * .12f, h * .66f, w * .47f, 0x4F23D5FF);
    }

    private void upperHaze(Canvas c, float w, float h, float shift, int[] colors) {
        wave.reset(); wave.moveTo(w * .22f, -h * .06f);
        wave.cubicTo(w * .56f, h * (.03f + shift), w * .78f, h * (.20f + shift), w * 1.12f, h * .17f);
        wave.lineTo(w * 1.12f, h * .66f);
        wave.cubicTo(w * .82f, h * (.56f + shift), w * .59f, h * (.49f + shift), w * .25f, h * .38f); wave.close();
        paint.setShader(new LinearGradient(w * .25f, h * .12f, w, h * .57f, new int[]{0x003000A0, alpha(colors[2], 72), alpha(colors[3], 104)}, null, Shader.TileMode.CLAMP));
        c.drawPath(wave, paint);
    }

    private static int alpha(int color, int alpha) { return (color & 0x00FFFFFF) | (alpha << 24); }
    private static int mix(int a, int b, float t) { return Color.rgb(Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t), Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t), Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t)); }
}
