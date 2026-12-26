package ru.menshovanton.gachapoint.ui.fragment.statistics.views;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.PityBucket;

public class PityHistogramView extends View {

    private static final int COLOR_EARLY = Color.parseColor("#34D399");
    private static final int COLOR_NORMAL = Color.parseColor("#60A5FA");
    private static final int COLOR_SOFT = Color.parseColor("#FBBF24");
    private static final int COLOR_HARD = Color.parseColor("#F87171");

    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint basePillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint countPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint tooltipBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tooltipStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tooltipTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);

    private final Path barPath = new Path();
    private final RectF rectF = new RectF();
    private final List<RectF> barHitRects = new ArrayList<>();
    private final float[] cornerRadii = new float[8];
    private final Matrix shaderMatrix = new Matrix();
    private final Paint.FontMetrics labelFm = new Paint.FontMetrics();
    private final Paint.FontMetrics countFm = new Paint.FontMetrics();
    private final Paint.FontMetrics tooltipFm = new Paint.FontMetrics();
    private LinearGradient earlyGradient;
    private LinearGradient normalGradient;
    private LinearGradient softGradient;
    private LinearGradient hardGradient;

    private List<PityBucket> buckets = Collections.emptyList();
    private final List<String> countLabels = new ArrayList<>();
    private final List<String> tooltipTexts = new ArrayList<>();
    private final List<Float> tooltipWidths = new ArrayList<>();
    private int totalDrops = 0;
    private int maxCount = 1;
    private int selectedIndex = -1;
    private float animationProgress = 1f;
    private ValueAnimator animator;
    private float density;

    public PityHistogramView(Context context) {
        super(context);
        init(context);
    }

    public PityHistogramView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public PityHistogramView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        density = context.getResources().getDisplayMetrics().density;
        int textColor = ContextCompat.getColor(context, R.color.text);
        int secondaryTextColor = ContextCompat.getColor(context, R.color.text_secondary);

        gridPaint.setColor(Color.argb(28, Color.red(textColor), Color.green(textColor), Color.blue(textColor)));
        gridPaint.setStrokeWidth(density);

        basePillPaint.setColor(Color.argb(30, Color.red(textColor), Color.green(textColor), Color.blue(textColor)));

        Typeface appFont = null;
        try {
            appFont = ResourcesCompat.getFont(context, R.font.genshin_font);
        } catch (Exception ignored) {}

        countPaint.setTextAlign(Paint.Align.CENTER);
        countPaint.setTextSize(11f * density);
        countPaint.setColor(textColor);
        countPaint.setFakeBoldText(true);
        if (appFont != null) countPaint.setTypeface(appFont);

        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTextSize(10.5f * density);
        labelPaint.setColor(secondaryTextColor);
        if (appFont != null) labelPaint.setTypeface(appFont);

        tooltipBgPaint.setColor(ContextCompat.getColor(context, R.color.pull_pity_badge_bg));
        tooltipStrokePaint.setStyle(Paint.Style.STROKE);
        tooltipStrokePaint.setStrokeWidth(density);
        tooltipStrokePaint.setColor(ContextCompat.getColor(context, R.color.card_stroke));

        tooltipTextPaint.setTextAlign(Paint.Align.CENTER);
        tooltipTextPaint.setTextSize(11.5f * density);
        tooltipTextPaint.setColor(textColor);
        tooltipTextPaint.setFakeBoldText(true);
        if (appFont != null) tooltipTextPaint.setTypeface(appFont);

        float cornerRadius = 6f * density;
        cornerRadii[0] = cornerRadius;
        cornerRadii[1] = cornerRadius;
        cornerRadii[2] = cornerRadius;
        cornerRadii[3] = cornerRadius;

        earlyGradient = createBarGradient(COLOR_EARLY);
        normalGradient = createBarGradient(COLOR_NORMAL);
        softGradient = createBarGradient(COLOR_SOFT);
        hardGradient = createBarGradient(COLOR_HARD);

        labelPaint.getFontMetrics(labelFm);
        countPaint.getFontMetrics(countFm);
        tooltipTextPaint.getFontMetrics(tooltipFm);
    }

    private LinearGradient createBarGradient(int baseColor) {
        int topColor = Color.argb(255, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor));
        int bottomColor = Color.argb(100, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor));
        return new LinearGradient(0f, 0f, 0f, 1f, topColor, bottomColor, Shader.TileMode.CLAMP);
    }

    public void setBuckets(List<PityBucket> newBuckets, boolean animate) {
        this.buckets = newBuckets != null ? new ArrayList<>(newBuckets) : Collections.emptyList();
        this.selectedIndex = -1;
        this.totalDrops = 0;
        this.maxCount = 1;
        countLabels.clear();
        tooltipTexts.clear();
        tooltipWidths.clear();
        for (PityBucket b : this.buckets) {
            totalDrops += b.getCount();
            if (b.getCount() > maxCount) {
                maxCount = b.getCount();
            }
            countLabels.add(String.valueOf(b.getCount()));
        }
        for (PityBucket b : this.buckets) {
            int pct = totalDrops > 0 ? Math.round(b.getCount() * 100f / totalDrops) : 0;
            String itemsWord = getContext().getResources().getQuantityString(R.plurals.stat_items_plural, b.getCount(), b.getCount());
            String text = getContext().getString(R.string.stat_histogram_tooltip, b.getLabel(), itemsWord, pct);
            tooltipTexts.add(text);
            tooltipWidths.add(tooltipTextPaint.measureText(text));
        }
        updateBarHitRects(getWidth(), getHeight());
        updateLabelSizing(getWidth());

        if (animator != null) {
            animator.cancel();
        }
        if (animate && !this.buckets.isEmpty()) {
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
        updateBarHitRects(w, h);
        updateLabelSizing(w);
    }

    private void updateLabelSizing(int w) {
        if (w <= 0 || buckets.isEmpty()) {
            return;
        }
        float sidePad = 6f * density;
        float chartRight = w - sidePad;
        float slotWidth = (chartRight - sidePad) / buckets.size();
        float fitLabelSize = computeMaxLabelTextSize(slotWidth * 0.92f);
        labelPaint.setTextSize(fitLabelSize);
        labelPaint.getFontMetrics(labelFm);
    }

    private void updateBarHitRects(int w, int h) {
        barHitRects.clear();
        if (w <= 0 || h <= 0 || buckets.isEmpty()) return;
        float topReserve = 28f * density;
        float sidePad = 6f * density;
        float chartRight = w - sidePad;
        float chartTop = topReserve + 12f * density;
        int n = buckets.size();
        float slotWidth = (chartRight - sidePad) / n;
        for (int i = 0; i < n; i++) {
            barHitRects.add(new RectF(sidePad + slotWidth * i, chartTop - 18f * density, sidePad + slotWidth * (i + 1), h));
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int desiredHeight = Math.round(172f * density);
        int h = resolveSize(desiredHeight, heightMeasureSpec);
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0f || h <= 0f || buckets.isEmpty()) return;

        float topReserve = 28f * density;
        float bottomReserve = 24f * density;
        float sidePad = 6f * density;
        float chartRight = w - sidePad;
        float chartTop = topReserve + 12f * density;
        float chartBottom = h - bottomReserve;
        float chartHeight = Math.max(20f * density, chartBottom - chartTop);

        for (int i = 0; i <= 2; i++) {
            float gy = chartTop + (chartHeight * i / 2f);
            canvas.drawLine(sidePad, gy, chartRight, gy, gridPaint);
        }

        int n = buckets.size();
        float slotWidth = (chartRight - sidePad) / n;
        float barWidth = Math.min(34f * density, slotWidth * 0.58f);

        float labelBaseline = chartBottom + 14f * density - (labelFm.ascent + labelFm.descent) / 2f;

        for (int i = 0; i < n; i++) {
            PityBucket bucket = buckets.get(i);
            float centerX = sidePad + slotWidth * (i + 0.5f);
            float barLeft = centerX - barWidth / 2f;
            float barRight = centerX + barWidth / 2f;

            boolean isDimmed = selectedIndex >= 0 && selectedIndex != i;
            float alphaFactor = isDimmed ? 0.45f : 1f;

            if (bucket.getCount() <= 0) {
                float pillH = 2.5f * density;
                rectF.set(barLeft, chartBottom - pillH, barRight, chartBottom);
                basePillPaint.setAlpha(Math.round(30 * alphaFactor));
                canvas.drawRoundRect(rectF, pillH / 2f, pillH / 2f, basePillPaint);
            } else {
                float targetH = Math.max(8f * density, (bucket.getCount() / (float) maxCount) * chartHeight);
                float barH = targetH * animationProgress;
                float barTop = chartBottom - barH;

                LinearGradient gradient = getTierGradient(bucket.getTier());
                shaderMatrix.setScale(1f, Math.max(1f, barH));
                shaderMatrix.postTranslate(0f, barTop);
                gradient.setLocalMatrix(shaderMatrix);
                barPaint.setShader(gradient);
                barPaint.setAlpha(Math.round(255 * alphaFactor));

                barPath.reset();
                rectF.set(barLeft, barTop, barRight, chartBottom);
                barPath.addRoundRect(rectF, cornerRadii, Path.Direction.CW);
                canvas.drawPath(barPath, barPaint);

                countPaint.setAlpha(Math.round(255 * alphaFactor));
                float countBaseline = barTop - 6f * density - countFm.descent;
                canvas.drawText(countLabels.get(i), centerX, countBaseline, countPaint);
            }

            labelPaint.setAlpha(Math.round((selectedIndex == i ? 255 : 200) * alphaFactor));
            canvas.drawText(bucket.getLabel(), centerX, labelBaseline, labelPaint);
        }

        if (selectedIndex >= 0 && selectedIndex < n) {
            drawTooltip(canvas, w, selectedIndex, sidePad + slotWidth * (selectedIndex + 0.5f));
        }
    }

    private void drawTooltip(Canvas canvas, float viewWidth, int index, float anchorX) {
        String text = tooltipTexts.get(index);
        float textWidth = tooltipWidths.get(index);
        float padH = 12f * density;
        float boxW = textWidth + padH * 2f;
        float boxH = 26f * density;

        float left = Math.max(4f * density, Math.min(viewWidth - boxW - 4f * density, anchorX - boxW / 2f));
        float top = 2f * density;
        rectF.set(left, top, left + boxW, top + boxH);

        canvas.drawRoundRect(rectF, 8f * density, 8f * density, tooltipBgPaint);
        canvas.drawRoundRect(rectF, 8f * density, 8f * density, tooltipStrokePaint);

        float textY = (rectF.top + rectF.bottom) / 2f - (tooltipFm.ascent + tooltipFm.descent) / 2f;
        canvas.drawText(text, rectF.centerX(), textY, tooltipTextPaint);
    }

    private float computeMaxLabelTextSize(float maxSlotWidth) {
        float size = 10.5f * density;
        labelPaint.setTextSize(size);
        for (PityBucket b : buckets) {
            while (size > 8f * density && labelPaint.measureText(b.getLabel()) > maxSlotWidth) {
                size -= 0.5f * density;
                labelPaint.setTextSize(size);
            }
        }
        return size;
    }

    private LinearGradient getTierGradient(PityBucket.Tier tier) {
        switch (tier) {
            case EARLY:
                return earlyGradient;
            case SOFT_PITY:
                return softGradient;
            case HARD_PITY:
                return hardGradient;
            case NORMAL:
            default:
                return normalGradient;
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_UP && !barHitRects.isEmpty()) {
            float x = event.getX();
            float y = event.getY();
            int hit = -1;
            for (int i = 0; i < barHitRects.size(); i++) {
                if (barHitRects.get(i).contains(x, y)) {
                    hit = i;
                    break;
                }
            }
            selectedIndex = (hit == selectedIndex) ? -1 : hit;
            invalidate();
            return true;
        }
        return event.getAction() == MotionEvent.ACTION_DOWN || super.onTouchEvent(event);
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
