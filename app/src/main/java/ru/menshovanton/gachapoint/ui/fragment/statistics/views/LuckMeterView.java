package ru.menshovanton.gachapoint.ui.fragment.statistics.views;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import ru.menshovanton.gachapoint.R;

public class LuckMeterView extends View {

    private static final int COLOR_CORAL = Color.parseColor("#F87171");
    private static final int COLOR_AMBER = Color.parseColor("#FBBF24");
    private static final int COLOR_EMERALD = Color.parseColor("#34D399");

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint markerFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint markerStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF trackRect = new RectF();

    private float targetPercentile = 50f;
    private float animatedPercentile = 0f;
    private ValueAnimator animator;
    private float density;

    public LuckMeterView(Context context) {
        super(context);
        init(context);
    }

    public LuckMeterView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public LuckMeterView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        density = context.getResources().getDisplayMetrics().density;

        int secondaryColor = ContextCompat.getColor(context, R.color.text_secondary);
        tickPaint.setColor(Color.argb(120, Color.red(secondaryColor), Color.green(secondaryColor), Color.blue(secondaryColor)));
        tickPaint.setStrokeWidth(1.5f * density);

        int bgColor = ContextCompat.getColor(context, R.color.card_bg);
        markerStrokePaint.setStyle(Paint.Style.STROKE);
        markerStrokePaint.setStrokeWidth(2.5f * density);
        markerStrokePaint.setColor(bgColor);
    }

    public void setPercentile(float percentile, boolean animate) {
        float clamped = Math.max(0f, Math.min(100f, percentile));
        this.targetPercentile = clamped;

        if (animator != null) {
            animator.cancel();
        }
        if (animate) {
            animator = ValueAnimator.ofFloat(0f, clamped);
            animator.setDuration(520);
            animator.setInterpolator(new DecelerateInterpolator());
            animator.addUpdateListener(a -> {
                animatedPercentile = (float) a.getAnimatedValue();
                invalidate();
            });
            animator.start();
        } else {
            animatedPercentile = clamped;
            invalidate();
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int desiredHeight = Math.round(28f * density);
        int h = resolveSize(desiredHeight, heightMeasureSpec);
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float padH = 10f * density;
        if (w > padH * 2f) {
            trackPaint.setShader(new LinearGradient(
                    padH, 0f, w - padH, 0f,
                    new int[]{COLOR_CORAL, COLOR_AMBER, COLOR_EMERALD},
                    new float[]{0f, 0.5f, 1f},
                    Shader.TileMode.CLAMP
            ));
        }
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0f || h <= 0f) return;

        float padH = 10f * density;
        float trackH = 10f * density;
        float cy = h / 2f;
        float left = padH;
        float right = w - padH;
        float radius = trackH / 2f;

        trackRect.set(left, cy - radius, right, cy + radius);
        canvas.drawRoundRect(trackRect, radius, radius, trackPaint);

        float midX = (left + right) / 2f;
        canvas.drawLine(midX, cy - trackH * 0.85f, midX, cy + trackH * 0.85f, tickPaint);

        float ratio = Math.max(0f, Math.min(1f, animatedPercentile / 100f));
        float markerX = left + ratio * (right - left);

        int markerColor = interpolateMarkerColor(ratio);
        glowPaint.setColor(Color.argb(65, Color.red(markerColor), Color.green(markerColor), Color.blue(markerColor)));
        canvas.drawCircle(markerX, cy, 11f * density, glowPaint);

        markerFillPaint.setColor(markerColor);
        canvas.drawCircle(markerX, cy, 7f * density, markerFillPaint);
        canvas.drawCircle(markerX, cy, 7f * density, markerStrokePaint);
    }

    private int interpolateMarkerColor(float ratio) {
        if (ratio < 0.5f) {
            float t = ratio / 0.5f;
            return blend(COLOR_CORAL, COLOR_AMBER, t);
        }
        float t = (ratio - 0.5f) / 0.5f;
        return blend(COLOR_AMBER, COLOR_EMERALD, t);
    }

    private int blend(int c1, int c2, float t) {
        float inv = 1f - t;
        int r = Math.round(Color.red(c1) * inv + Color.red(c2) * t);
        int g = Math.round(Color.green(c1) * inv + Color.green(c2) * t);
        int b = Math.round(Color.blue(c1) * inv + Color.blue(c2) * t);
        return Color.rgb(r, g, b);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        super.onDetachedFromWindow();
    }
}
