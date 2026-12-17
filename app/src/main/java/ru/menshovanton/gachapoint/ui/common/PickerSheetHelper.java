package ru.menshovanton.gachapoint.ui.common;

import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import com.google.android.material.card.MaterialCardView;

import ru.menshovanton.gachapoint.R;

public final class PickerSheetHelper {

    private PickerSheetHelper() {}

    public static void setupHeader(@NonNull View sheetView,
                                   @StringRes int titleResId,
                                   @NonNull Dialog dialog) {
        TextView tvTitle = sheetView.findViewById(R.id.tv_sheet_title);
        if (tvTitle != null) {
            tvTitle.setText(titleResId);
        }
        View btnClose = sheetView.findViewById(R.id.btn_sheet_close);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }
    }

    public static void applyPresetChipStyle(@NonNull Context context,
                                            @Nullable MaterialCardView card,
                                            @Nullable TextView primaryLabel,
                                            @Nullable TextView secondaryLabel,
                                            boolean isSelected) {
        if (card == null) {
            return;
        }
        if (isSelected) {
            int strokeWidthPx = Math.round(TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_DIP, 2f, context.getResources().getDisplayMetrics()));
            card.setStrokeWidth(strokeWidthPx);
            card.setCardBackgroundColor(ContextCompat.getColor(context, R.color.accent));
            card.setStrokeColor(ContextCompat.getColor(context, R.color.check));
            int white = ContextCompat.getColor(context, R.color.white);
            if (primaryLabel != null) {
                primaryLabel.setTextColor(white);
            }
            if (secondaryLabel != null) {
                secondaryLabel.setTextColor(white);
            }
        } else {
            int strokeWidthPx = Math.round(TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_DIP, 1f, context.getResources().getDisplayMetrics()));
            card.setStrokeWidth(strokeWidthPx);
            card.setCardBackgroundColor(ContextCompat.getColor(context, R.color.card_bg));
            card.setStrokeColor(ContextCompat.getColor(context, R.color.card_stroke));
            if (primaryLabel != null) {
                primaryLabel.setTextColor(ContextCompat.getColor(context, R.color.text));
            }
            if (secondaryLabel != null) {
                secondaryLabel.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
            }
        }
    }

    public static void setupWheelContainer(@NonNull Context context,
                                           @Nullable View container,
                                           @Nullable View selectionLens,
                                           @Nullable View topFade,
                                           @Nullable View bottomFade,
                                           @NonNull WheelPickerView... wheels) {
        int containerBg = ContextCompat.getColor(context, R.color.card_bg);
        int transparentBg = ColorUtils.setAlphaComponent(containerBg, 0);

        if (topFade != null) {
            topFade.setBackground(new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{containerBg, transparentBg}));
        }
        if (bottomFade != null) {
            bottomFade.setBackground(new GradientDrawable(
                    GradientDrawable.Orientation.BOTTOM_TOP,
                    new int[]{containerBg, transparentBg}));
        }
        if (selectionLens != null) {
            GradientDrawable lensDrawable = new GradientDrawable();
            lensDrawable.setShape(GradientDrawable.RECTANGLE);
            lensDrawable.setCornerRadius(TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_DIP, 12f, context.getResources().getDisplayMetrics()));
            lensDrawable.setColor(ContextCompat.getColor(context, R.color.pull_row_selected_bg));
            selectionLens.setBackground(lensDrawable);
        }

        syncWheelContainerMetrics(container, selectionLens, wheels);
    }

    private static void syncWheelContainerMetrics(@Nullable View container,
                                                  @Nullable View selectionLens,
                                                  @NonNull WheelPickerView... wheels) {
        if (container == null || selectionLens == null || wheels.length == 0) {
            return;
        }
        int maxItemHeight = 0;
        for (WheelPickerView wheel : wheels) {
            if (wheel != null) {
                maxItemHeight = Math.max(maxItemHeight, wheel.getItemHeightPx());
            }
        }
        if (maxItemHeight <= 0) {
            return;
        }

        ViewGroup.LayoutParams lensLp = selectionLens.getLayoutParams();
        if (lensLp != null && lensLp.height != maxItemHeight) {
            lensLp.height = maxItemHeight;
            selectionLens.setLayoutParams(lensLp);
        }

        int defaultItemHeight = container.getResources().getDimensionPixelSize(R.dimen.wheel_item_height);
        if (maxItemHeight > defaultItemHeight) {
            int targetContainerHeight = Math.round(maxItemHeight * 3.1f);
            ViewGroup.LayoutParams containerLp = container.getLayoutParams();
            if (containerLp != null && containerLp.height != targetContainerHeight) {
                containerLp.height = targetContainerHeight;
                container.setLayoutParams(containerLp);
            }
        }
    }
}
