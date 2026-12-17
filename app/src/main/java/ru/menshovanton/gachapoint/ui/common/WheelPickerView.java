package ru.menshovanton.gachapoint.ui.common;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.LinearSnapHelper;
import androidx.recyclerview.widget.RecyclerView;

import ru.menshovanton.gachapoint.R;

public class WheelPickerView extends RecyclerView {

    public interface ValueFormatter {
        @NonNull
        String format(int value);
    }

    public interface OnValueChangedListener {
        void onValueChange(@NonNull WheelPickerView picker, int oldVal, int newVal);
    }

    private static final int LOOP_MULTIPLIER = 1000;

    private final LinearLayoutManager layoutManager;
    private final WheelAdapter adapter;

    private int minValue = 0;
    private int maxValue = 0;
    private int currentValue = 0;
    private boolean wrapSelectorWheel = false;
    private String[] displayedValues = null;
    private ValueFormatter formatter = null;
    private OnValueChangedListener onValueChangedListener = null;

    private float textSizeSp = 20f;
    private int itemHeightPx;
    private final int textColor;
    private final Typeface wheelTypeface;
    private boolean suppressScrollCallback = false;

    public WheelPickerView(@NonNull Context context) {
        this(context, null);
    }

    public WheelPickerView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public WheelPickerView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOverScrollMode(OVER_SCROLL_NEVER);
        setClipToPadding(false);
        setItemAnimator(null);

        textColor = ContextCompat.getColor(context, R.color.text);
        wheelTypeface = ResourcesCompat.getFont(context, R.font.genshin_font);
        itemHeightPx = computeItemHeightPx();

        layoutManager = new LinearLayoutManager(context, VERTICAL, false);
        setLayoutManager(layoutManager);

        LinearSnapHelper snapHelper = new LinearSnapHelper();
        snapHelper.attachToRecyclerView(this);

        adapter = new WheelAdapter();
        setAdapter(adapter);

        addOnScrollListener(new OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                if (newState == SCROLL_STATE_IDLE) {
                    suppressScrollCallback = false;
                    updateChildTransforms();
                    int centerPos = findCenterAdapterPosition();
                    if (centerPos != NO_POSITION) {
                        int snappedVal = valueFromAdapterPos(centerPos);
                        if (snappedVal != currentValue) {
                            int oldVal = currentValue;
                            currentValue = snappedVal;
                            if (onValueChangedListener != null) {
                                onValueChangedListener.onValueChange(WheelPickerView.this, oldVal, snappedVal);
                            }
                        }
                    }
                }
            }

            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                updateChildTransforms();
                if (!suppressScrollCallback && (dy != 0 || getScrollState() != SCROLL_STATE_IDLE)) {
                    int centerPos = findCenterAdapterPosition();
                    if (centerPos != NO_POSITION) {
                        int newVal = valueFromAdapterPos(centerPos);
                        if (newVal != currentValue) {
                            int oldVal = currentValue;
                            currentValue = newVal;
                            HapticHelper.performWheelTick(getContext(), WheelPickerView.this);
                            if (onValueChangedListener != null) {
                                onValueChangedListener.onValueChange(WheelPickerView.this, oldVal, newVal);
                            }
                        }
                    }
                }
            }
        });
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ev.getActionMasked() == MotionEvent.ACTION_DOWN && getParent() != null) {
            getParent().requestDisallowInterceptTouchEvent(true);
        }
        return super.dispatchTouchEvent(ev);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (h != oldh) {
            applyCenterPadding(h);
            scrollToCurrentValue();
        }
    }

    public int getItemHeightPx() {
        return itemHeightPx;
    }

    public void setTextSizeSp(float sp) {
        this.textSizeSp = sp;
        this.itemHeightPx = computeItemHeightPx();
        applyCenterPadding(getHeight());
        adapter.notifyItemRangeChanged(0, adapter.getItemCount());
        scrollToCurrentValue();
    }

    @SuppressLint("NotifyDataSetChanged")
    public void setRange(int min, int max) {
        this.minValue = min;
        this.maxValue = Math.max(min, max);
        this.currentValue = clampValue(this.currentValue);
        adapter.notifyDataSetChanged();
        scrollToCurrentValue();
    }

    public void setMinValue(int min) {
        setRange(min, Math.max(min, this.maxValue));
    }

    public void setMaxValue(int max) {
        setRange(this.minValue, max);
    }

    public int getMinValue() {
        return minValue;
    }

    public int getMaxValue() {
        return maxValue;
    }

    public void setDisplayedValues(@Nullable String[] values) {
        this.displayedValues = values;
        adapter.notifyItemRangeChanged(0, adapter.getItemCount());
        post(this::updateChildTransforms);
    }

    public void setFormatter(@Nullable ValueFormatter formatter) {
        this.formatter = formatter;
        adapter.notifyItemRangeChanged(0, adapter.getItemCount());
        post(this::updateChildTransforms);
    }

    @SuppressLint("NotifyDataSetChanged")
    public void setWrapSelectorWheel(boolean wrap) {
        if (this.wrapSelectorWheel == wrap) {
            return;
        }
        this.wrapSelectorWheel = wrap;
        adapter.notifyDataSetChanged();
        scrollToCurrentValue();
    }

    public void setValue(int value) {
        setValue(value, false);
    }

    public void setValue(int value, boolean smooth) {
        int clamped = clampValue(value);
        boolean changed = this.currentValue != clamped;
        this.currentValue = clamped;
        if (smooth && getHeight() > 0 && changed) {
            int targetPos = adapterPosForValue(clamped);
            suppressScrollCallback = false;
            smoothScrollToPosition(targetPos);
        } else {
            scrollToCurrentValue();
        }
    }

    public int getValue() {
        return currentValue;
    }

    public void setOnValueChangedListener(@Nullable OnValueChangedListener listener) {
        this.onValueChangedListener = listener;
    }

    private int getValueCount() {
        return Math.max(1, maxValue - minValue + 1);
    }

    private int clampValue(int value) {
        return Math.max(minValue, Math.min(maxValue, value));
    }

    private int valueFromAdapterPos(int adapterPos) {
        int count = getValueCount();
        int idx = wrapSelectorWheel ? (adapterPos % count) : Math.max(0, Math.min(count - 1, adapterPos));
        return minValue + idx;
    }

    private int adapterPosForValue(int value) {
        int count = getValueCount();
        int idx = Math.max(0, Math.min(count - 1, value - minValue));
        if (!wrapSelectorWheel) {
            return idx;
        }
        int centerPos = findCenterAdapterPosition();
        if (centerPos == NO_POSITION) {
            return (LOOP_MULTIPLIER / 2) * count + idx;
        }
        int currentCycleStart = (centerPos / count) * count;
        int candidate = currentCycleStart + idx;
        int diff = candidate - centerPos;
        if (diff > count / 2) {
            candidate -= count;
        } else if (diff < -count / 2) {
            candidate += count;
        }
        if (candidate < 0 || candidate >= count * LOOP_MULTIPLIER) {
            return (LOOP_MULTIPLIER / 2) * count + idx;
        }
        return candidate;
    }

    private void scrollToCurrentValue() {
        int targetPos = adapterPosForValue(currentValue);
        suppressScrollCallback = true;
        layoutManager.scrollToPositionWithOffset(targetPos, 0);
        post(() -> {
            updateChildTransforms();
            suppressScrollCallback = false;
        });
    }

    private void applyCenterPadding(int height) {
        if (height <= 0) {
            return;
        }
        int pad = Math.max(0, (height - itemHeightPx) / 2);
        if (getPaddingTop() != pad || getPaddingBottom() != pad) {
            setPadding(0, pad, 0, pad);
        }
    }

    private int computeItemHeightPx() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int minHeightPx = getResources().getDimensionPixelSize(R.dimen.wheel_item_height);
        Paint paint = new Paint();
        paint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, textSizeSp, dm));
        if (wheelTypeface != null) {
            paint.setTypeface(Typeface.create(wheelTypeface, Typeface.BOLD));
        }
        Paint.FontMetrics fm = paint.getFontMetrics();
        int textHeight = Math.round(fm.descent - fm.ascent);
        int extraPx = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 14, dm));
        return Math.max(minHeightPx, textHeight + extraPx);
    }

    private int findCenterAdapterPosition() {
        int height = getHeight();
        if (height <= 0 || getChildCount() == 0) {
            return NO_POSITION;
        }
        float centerY = height / 2f;
        View closest = null;
        float minDist = Float.MAX_VALUE;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            float childCenter = (child.getTop() + child.getBottom()) / 2f;
            float dist = Math.abs(childCenter - centerY);
            if (dist < minDist) {
                minDist = dist;
                closest = child;
            }
        }
        return closest != null ? getChildAdapterPosition(closest) : NO_POSITION;
    }

    private void updateChildTransforms() {
        int height = getHeight();
        if (height <= 0 || itemHeightPx <= 0) {
            return;
        }
        float centerY = height / 2f;
        float cameraDist = 8000f * getResources().getDisplayMetrics().density;

        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            float childCenterY = (child.getTop() + child.getBottom()) / 2f;
            float signedOffset = (childCenterY - centerY) / itemHeightPx;
            float absOffset = Math.min(1.6f, Math.abs(signedOffset));

            float scaleX;
            float scaleY;
            float alpha;
            float rotationX;

            if (absOffset <= 1.0f) {
                scaleX = 1.0f - 0.14f * absOffset;
                scaleY = 1.0f - 0.18f * absOffset;
                alpha = 1.0f - 0.60f * absOffset;
                rotationX = -signedOffset * 20f;
            } else {
                float t = (absOffset - 1.0f) / 0.6f;
                scaleX = 0.86f - 0.10f * t;
                scaleY = 0.82f - 0.14f * t;
                alpha = 0.40f - 0.24f * t;
                rotationX = -Math.signum(signedOffset) * (20f + 14f * t);
            }

            child.setCameraDistance(cameraDist);
            child.setScaleX(scaleX);
            child.setScaleY(scaleY);
            child.setAlpha(alpha);
            child.setRotationX(rotationX);
        }
    }

    @NonNull
    private String formatValue(int value) {
        int idx = value - minValue;
        if (displayedValues != null && idx >= 0 && idx < displayedValues.length) {
            return displayedValues[idx];
        }
        if (formatter != null) {
            return formatter.format(value);
        }
        return String.valueOf(value);
    }

    private final class WheelAdapter extends RecyclerView.Adapter<WheelViewHolder> {

        @NonNull
        @Override
        public WheelViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            TextView tv = new TextView(parent.getContext());
            tv.setLayoutParams(new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, itemHeightPx));
            tv.setGravity(Gravity.CENTER);
            tv.setMaxLines(1);
            tv.setIncludeFontPadding(false);
            tv.setFontFeatureSettings("tnum");
            tv.setTextColor(textColor);
            if (wheelTypeface != null) {
                tv.setTypeface(wheelTypeface, Typeface.BOLD);
            } else {
                tv.setTypeface(Typeface.DEFAULT_BOLD);
            }
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp);
            return new WheelViewHolder(tv);
        }

        @Override
        public void onBindViewHolder(@NonNull WheelViewHolder holder, int position) {
            ViewGroup.LayoutParams lp = holder.textView.getLayoutParams();
            if (lp.height != itemHeightPx) {
                lp.height = itemHeightPx;
                holder.textView.setLayoutParams(lp);
            }
            holder.textView.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp);
            holder.textView.setText(formatValue(valueFromAdapterPos(position)));
            holder.itemView.setOnClickListener(v -> {
                int pos = holder.getBindingAdapterPosition();
                if (pos != NO_POSITION && pos != findCenterAdapterPosition()) {
                    suppressScrollCallback = false;
                    smoothScrollToPosition(pos);
                }
            });
        }

        @Override
        public int getItemCount() {
            int count = getValueCount();
            return wrapSelectorWheel ? count * LOOP_MULTIPLIER : count;
        }
    }

    private static final class WheelViewHolder extends RecyclerView.ViewHolder {
        final TextView textView;

        WheelViewHolder(@NonNull TextView itemView) {
            super(itemView);
            this.textView = itemView;
        }
    }
}
