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

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.enums.RareType;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.MonthlyPullStat;

public class MonthlyPullsChartView extends View {

    private static final int COLOR_BAR = Color.parseColor("#60A5FA");
    private static final int COLOR_FIVE_STAR = Color.parseColor("#FBBF24");

    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint basePillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotHaloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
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
    private LinearGradient barGradient;
    private DateTimeFormatter shortMonthFmt;
    private DateTimeFormatter tooltipMonthFmt;

    private List<MonthlyPullStat> stats = Collections.emptyList();
    private GameType gameType = GameType.GENSHIN;
    private int maxPulls = 1;
    private int selectedIndex = -1;
    private float animationProgress = 1f;
    private ValueAnimator animator;
    private float density;
    private int textColor;

    public MonthlyPullsChartView(Context context) {
        super(context);
        init(context);
    }

    public MonthlyPullsChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public MonthlyPullsChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        density = context.getResources().getDisplayMetrics().density;
        textColor = ContextCompat.getColor(context, R.color.text);
        int secondaryColor = ContextCompat.getColor(context, R.color.text_secondary);

        gridPaint.setColor(Color.argb(28, Color.red(textColor), Color.green(textColor), Color.blue(textColor)));
        gridPaint.setStrokeWidth(1f * density);

        basePillPaint.setColor(Color.argb(30, Color.red(textColor), Color.green(textColor), Color.blue(textColor)));
        dotPaint.setColor(COLOR_FIVE_STAR);
        dotHaloPaint.setColor(Color.argb(70, Color.red(COLOR_FIVE_STAR), Color.green(COLOR_FIVE_STAR), Color.blue(COLOR_FIVE_STAR)));

        Typeface appFont = null;
        try {
            appFont = ResourcesCompat.getFont(context, R.font.genshin_font);
        } catch (Exception ignored) {}

        countPaint.setTextAlign(Paint.Align.CENTER);
        countPaint.setTextSize(10f * density);
        countPaint.setColor(textColor);
        countPaint.setFakeBoldText(true);
        if (appFont != null) countPaint.setTypeface(appFont);

        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTextSize(10f * density);
        labelPaint.setColor(secondaryColor);
        if (appFont != null) labelPaint.setTypeface(appFont);

        tooltipBgPaint.setColor(ContextCompat.getColor(context, R.color.pull_pity_badge_bg));
        tooltipStrokePaint.setStyle(Paint.Style.STROKE);
        tooltipStrokePaint.setStrokeWidth(1f * density);
        tooltipStrokePaint.setColor(ContextCompat.getColor(context, R.color.card_stroke));

        tooltipTextPaint.setTextAlign(Paint.Align.CENTER);
        tooltipTextPaint.setTextSize(11.5f * density);
        tooltipTextPaint.setColor(textColor);
        tooltipTextPaint.setFakeBoldText(true);
        if (appFont != null) tooltipTextPaint.setTypeface(appFont);

        float cornerRadius = 5f * density;
        cornerRadii[0] = cornerRadius;
        cornerRadii[1] = cornerRadius;
        cornerRadii[2] = cornerRadius;
        cornerRadii[3] = cornerRadius;

        int topColor = Color.argb(255, Color.red(COLOR_BAR), Color.green(COLOR_BAR), Color.blue(COLOR_BAR));
        int bottomColor = Color.argb(95, Color.red(COLOR_BAR), Color.green(COLOR_BAR), Color.blue(COLOR_BAR));
        barGradient = new LinearGradient(0f, 0f, 0f, 1f, topColor, bottomColor, Shader.TileMode.CLAMP);

        shortMonthFmt = DateTimeFormatter.ofPattern("LLL", Locale.getDefault());
        tooltipMonthFmt = DateTimeFormatter.ofPattern("LLL yyyy", Locale.getDefault());
    }

    public void setMonthlyStats(List<MonthlyPullStat> newStats, GameType gameType, boolean animate) {
        this.stats = newStats != null ? new ArrayList<>(newStats) : Collections.emptyList();
        this.gameType = gameType != null ? gameType : GameType.GENSHIN;
        this.selectedIndex = -1;
        this.maxPulls = 1;
        for (MonthlyPullStat s : this.stats) {
            if (s.getTotalPulls() > maxPulls) {
                maxPulls = s.getTotalPulls();
            }
        }
        updateBarHitRects(getWidth(), getHeight());

        if (animator != null) {
            animator.cancel();
        }
        if (animate && !this.stats.isEmpty()) {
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
    }

    private void updateBarHitRects(int w, int h) {
        barHitRects.clear();
        if (w <= 0 || h <= 0 || stats.isEmpty()) return;
        float topReserve = 30f * density;
        float sidePad = 4f * density;
        float chartLeft = sidePad;
        float chartRight = w - sidePad;
        float chartTop = topReserve + 26f * density;
        int n = stats.size();
        float slotWidth = (chartRight - chartLeft) / n;
        for (int i = 0; i < n; i++) {
            barHitRects.add(new RectF(chartLeft + slotWidth * i, chartTop - 22f * density, chartLeft + slotWidth * (i + 1), h));
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int desiredHeight = Math.round(200f * density);
        int h = resolveSize(desiredHeight, heightMeasureSpec);
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0f || h <= 0f || stats.isEmpty()) return;

        float topReserve = 30f * density;
        float bottomReserve = 24f * density;
        float sidePad = 4f * density;
        float chartLeft = sidePad;
        float chartRight = w - sidePad;
        float chartTop = topReserve + 26f * density;
        float chartBottom = h - bottomReserve;
        float chartHeight = Math.max(20f * density, chartBottom - chartTop);

        canvas.drawLine(chartLeft, chartBottom, chartRight, chartBottom, gridPaint);
        canvas.drawLine(chartLeft, chartTop + chartHeight * 0.5f, chartRight, chartTop + chartHeight * 0.5f, gridPaint);

        int n = stats.size();
        float slotWidth = (chartRight - chartLeft) / n;
        float barWidth = Math.min(26f * density, slotWidth * 0.56f);

        int labelStep = slotWidth < 34f * density ? 2 : 1;

        Paint.FontMetrics labelFm = labelPaint.getFontMetrics();
        float labelBaseline = chartBottom + 14f * density - (labelFm.ascent + labelFm.descent) / 2f;
        Paint.FontMetrics countFm = countPaint.getFontMetrics();

        for (int i = 0; i < n; i++) {
            MonthlyPullStat item = stats.get(i);
            float centerX = chartLeft + slotWidth * (i + 0.5f);
            float barLeft = centerX - barWidth / 2f;
            float barRight = centerX + barWidth / 2f;

            boolean isDimmed = selectedIndex >= 0 && selectedIndex != i;
            float alphaFactor = isDimmed ? 0.45f : 1f;

            if (item.getTotalPulls() <= 0) {
                float pillH = 2.5f * density;
                rectF.set(barLeft, chartBottom - pillH, barRight, chartBottom);
                basePillPaint.setAlpha(Math.round(30 * alphaFactor));
                canvas.drawRoundRect(rectF, pillH / 2f, pillH / 2f, basePillPaint);
            } else {
                float targetH = Math.max(8f * density, (item.getTotalPulls() / (float) maxPulls) * chartHeight);
                float barH = targetH * animationProgress;
                float barTop = chartBottom - barH;

                shaderMatrix.setScale(1f, Math.max(1f, barH));
                shaderMatrix.postTranslate(0f, barTop);
                barGradient.setLocalMatrix(shaderMatrix);
                barPaint.setShader(barGradient);
                barPaint.setAlpha(Math.round(255 * alphaFactor));

                barPath.reset();
                rectF.set(barLeft, barTop, barRight, chartBottom);
                barPath.addRoundRect(rectF, cornerRadii, Path.Direction.CW);
                canvas.drawPath(barPath, barPaint);

                float topTextY = barTop - 6f * density - countFm.descent;
                if (item.getFiveStarCount() > 0) {
                    float dotY = barTop - 9f * density;
                    dotHaloPaint.setAlpha(Math.round(70 * alphaFactor));
                    dotPaint.setAlpha(Math.round(255 * alphaFactor));
                    canvas.drawCircle(centerX, dotY, 6.5f * density, dotHaloPaint);
                    canvas.drawCircle(centerX, dotY, 3.8f * density, dotPaint);
                    topTextY = dotY - 7f * density - countFm.descent;
                }

                if (slotWidth >= 30f * density || selectedIndex == i) {
                    countPaint.setAlpha(Math.round(230 * alphaFactor));
                    canvas.drawText(String.valueOf(item.getTotalPulls()), centerX, topTextY, countPaint);
                }
            }

            if (i % labelStep == 0 || i == n - 1 || selectedIndex == i) {
                String rawMonth = YearMonth.of(item.getYear(), item.getMonth()).format(shortMonthFmt);
                String monthLabel = capitalizeShort(rawMonth);
                labelPaint.setAlpha(Math.round((selectedIndex == i ? 255 : 200) * alphaFactor));
                canvas.drawText(monthLabel, centerX, labelBaseline, labelPaint);
            }
        }

        if (selectedIndex >= 0 && selectedIndex < n) {
            drawTooltip(canvas, w, stats.get(selectedIndex), chartLeft + slotWidth * (selectedIndex + 0.5f));
        }
    }

    private void drawTooltip(Canvas canvas, float viewWidth, MonthlyPullStat item, float anchorX) {
        String monthTitle = capitalizeShort(YearMonth.of(item.getYear(), item.getMonth()).format(tooltipMonthFmt));
        String pullsStr = getContext().getResources().getQuantityString(R.plurals.stat_pulls_plural, item.getTotalPulls(), item.getTotalPulls());
        String text;
        if (item.getFiveStarCount() > 0) {
            String rankLabel = RareType.LEGENDARY.getDisplayRank(gameType, getContext());
            text = getContext().getString(R.string.stat_monthly_tooltip_with_drops, monthTitle, pullsStr, rankLabel, item.getFiveStarCount());
        } else {
            text = getContext().getString(R.string.stat_monthly_tooltip_no_drops, monthTitle, pullsStr);
        }

        float textWidth = tooltipTextPaint.measureText(text);
        float padH = 12f * density;
        float boxW = textWidth + padH * 2f;
        float boxH = 26f * density;

        float left = Math.max(4f * density, Math.min(viewWidth - boxW - 4f * density, anchorX - boxW / 2f));
        float top = 2f * density;
        rectF.set(left, top, left + boxW, top + boxH);

        canvas.drawRoundRect(rectF, 8f * density, 8f * density, tooltipBgPaint);
        canvas.drawRoundRect(rectF, 8f * density, 8f * density, tooltipStrokePaint);

        Paint.FontMetrics fm = tooltipTextPaint.getFontMetrics();
        float textY = (rectF.top + rectF.bottom) / 2f - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(text, rectF.centerX(), textY, tooltipTextPaint);
    }

    private String capitalizeShort(String s) {
        if (s == null || s.isEmpty()) return "";
        String clean = s.replace(".", "").trim();
        if (clean.isEmpty()) return "";
        return clean.substring(0, 1).toUpperCase(Locale.getDefault()) + clean.substring(1);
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
