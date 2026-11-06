package tv.sassyweather;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/** Two geometrically centred clock dots; avoids font-specific colon baseline drift. */
public final class ClockColonView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public ClockColonView(Context context, AttributeSet attrs) {
        super(context, attrs);
        paint.setColor(0xF7FFFFFF);
    }

    /** Follows the clock digits' colour, so the colon dims with them in Night and Sleep. */
    void setColor(int color) {
        if (paint.getColor() != color) {
            paint.setColor(color);
            invalidate();
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        float radius = getWidth() * .265f;
        float x = getWidth() * .5f;
        // Reference crop: dot centres at 27% and 73% of the numeral height.
        canvas.drawCircle(x, getHeight() * .27f, radius, paint);
        canvas.drawCircle(x, getHeight() * .73f, radius, paint);
    }
}
