package ru.menshovanton.gachapoint.ui.fragment.statistics.views;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import ru.menshovanton.gachapoint.R;

public class BannerStackedBarView extends View {

    public static final class Segment {
        public final String label;
        public final int count;
        public final float percentage;

        public Segment(String label, int count, float percentage) {
            this.label = label;
            this.count = count;
            this.percentage = percentage;
        }
    }

    private static final int[] PALETTE = new int[]{
            Color.parseColor("#60A5FA"),
            Color.parseColor("#FBBF24"),
            Color.parseColor("#34D399"),
            Color.parseColor("#A78BFA"),
            Color.parseColor("#F87171"),
            Color.parseColor("#2DD4BF")
    };

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint segPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final TextPaint ellipsizePaint = new TextPaint();
    private final Path clipPath = new Path();
    private final RectF barRect = new RectF();
    private final RectF segRect = new RectF();
    private final Paint.FontMetrics labelFm = new Paint.FontMetrics();

    private List<Segment> segments = Collections.emptyList();
    private final List<String> countLabels = new ArrayList<>();
    private final List<String> ellipsizedTitles = new ArrayList<>();
    private int totalPulls = 0;
    private float animationProgress = 1f;
    private ValueAnimator animator;
    private float density;

    public BannerStackedBarView(Context context) {
        super(context);
        init(context);
    }

    public BannerStackedBarView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public BannerStackedBarView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        density = context.getResources().getDisplayMetrics().density;
        int textColor = ContextCompat.getColor(context, R.color.text);
        int secondaryColor = ContextCompat.getColor(context, R.color.text_secondary);

        trackPaint.setColor(ContextCompat.getColor(context, R.color.divider_color));

        Typeface appFont = null;
        try {
            appFont = ResourcesCompat.getFont(context, R.font.genshin_font);
        } catch (Exception ignored) {}

        labelPaint.setColor(textColor);
        labelPaint.setTextSize(12f * density);
        if (appFont != null) labelPaint.setTypeface(appFont);

        valuePaint.setColor(secondaryColor);
        valuePaint.setTextSize(11.5f * density);
        valuePaint.setTextAlign(Paint.Align.RIGHT);
        if (appFont != null) valuePaint.setTypeface(appFont);

        ellipsizePaint.set(labelPaint);
        labelPaint.getFontMetrics(labelFm);
    }

    public void setSegments(List<Segment> newSegments, int totalPulls, boolean animate) {
        this.segments = newSegments != null ? new ArrayList<>(newSegments) : Collections.emptyList();
        this.totalPulls = totalPulls;
        prepareCountLabels();
        prepareEllipsizedTitles(getWidth());
        requestLayout();

        if (animator != null) {
            animator.cancel();
        }
        if (animate && !this.segments.isEmpty() && totalPulls > 0) {
            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(520);
            animator.setInterpolator(new DecelerateInterpolator());
            animator.addUpdateListener(a -> {
                animationProgress = (float) a.getAnimatedValue();
                invalidate();
            });
            animator.start();
        } else {
            animationProgress = 1f;
            invalidate();
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        prepareEllipsizedTitles(w);
    }

    private void prepareCountLabels() {
        countLabels.clear();
        Locale locale = Locale.getDefault();
        for (int i = 0; i < segments.size(); i++) {
            Segment seg = segments.get(i);
            countLabels.add(String.format(locale, "%d (%.1f%%)", seg.count, seg.percentage));
        }
    }

    private void prepareEllipsizedTitles(int width) {
        ellipsizedTitles.clear();
        if (segments.isEmpty()) {
            return;
        }
        float w = width;
        for (int i = 0; i < segments.size(); i++) {
            Segment seg = segments.get(i);
            if (w <= 0f) {
                ellipsizedTitles.add(seg.label);
            } else {
                String countPart = i < countLabels.size() ? countLabels.get(i) : "";
                float countWidth = valuePaint.measureText(countPart);
                float maxTitleW = Math.max(40f * density, w - 24f * density - countWidth);
                ellipsizedTitles.add(TextUtils.ellipsize(seg.label, ellipsizePaint, maxTitleW, TextUtils.TruncateAt.END).toString());
            }
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int rows = segments.size();
        float barH = 14f * density;
        float gapToLegend = 12f * density;
        float rowH = 26f * density;
        int desiredHeight = Math.round(barH + (rows > 0 ? gapToLegend + rows * rowH : 0f));
        int h = resolveSize(desiredHeight, heightMeasureSpec);
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        if (w <= 0f || segments.isEmpty()) return;

        float barH = 14f * density;
        float cornerRadius = barH / 2f;
        barRect.set(0f, 0f, w, barH);
        canvas.drawRoundRect(barRect, cornerRadius, cornerRadius, trackPaint);

        if (totalPulls > 0) {
            float gap = segments.size() > 1 ? 2.5f * density : 0f;
            float usableWidth = Math.max(0f, w - gap * (segments.size() - 1));

            int saveCount = canvas.save();
            clipPath.reset();
            clipPath.addRoundRect(barRect, cornerRadius, cornerRadius, Path.Direction.CW);
            canvas.clipPath(clipPath);

            float curX = 0f;
            for (int i = 0; i < segments.size(); i++) {
                Segment seg = segments.get(i);
                float segW = Math.max(4f * density, (seg.count / (float) totalPulls) * usableWidth) * animationProgress;
                segPaint.setColor(PALETTE[i % PALETTE.length]);
                segRect.set(curX, 0f, curX + segW, barH);
                canvas.drawRect(segRect, segPaint);
                curX += segW + gap * animationProgress;
            }
            canvas.restoreToCount(saveCount);
        }

        float legendTop = barH + 12f * density;
        float rowH = 26f * density;
        float fmCenterOffset = (labelFm.ascent + labelFm.descent) / 2f;

        for (int i = 0; i < segments.size(); i++) {
            float cy = legendTop + i * rowH + rowH / 2f;
            float baseline = cy - fmCenterOffset;

            dotPaint.setColor(PALETTE[i % PALETTE.length]);
            canvas.drawCircle(5f * density, cy, 4.2f * density, dotPaint);

            String title = i < ellipsizedTitles.size() ? ellipsizedTitles.get(i) : segments.get(i).label;
            String countPart = i < countLabels.size() ? countLabels.get(i) : "";

            canvas.drawText(title, 16f * density, baseline, labelPaint);
            canvas.drawText(countPart, w, baseline, valuePaint);
        }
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
