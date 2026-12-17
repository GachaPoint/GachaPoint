package ru.menshovanton.gachapoint.ui.common;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.util.Locale;

import ru.menshovanton.gachapoint.R;

public final class TimePickerBottomSheetDialog {

    public interface OnTimeSelectedListener {
        void onTimeSelected(int hour, int minute);
    }

    private TimePickerBottomSheetDialog() {}

    public static void show(@NonNull Context context,
                            int initialHour,
                            int initialMinute,
                            @NonNull OnTimeSelectedListener listener) {
        BottomSheetDialog dialog = new BottomSheetDialog(context, R.style.ThemeOverlay_GachaPoint_BottomSheetDialog);
        @SuppressLint("InflateParams")
        View sheetView = LayoutInflater.from(context).inflate(R.layout.dialog_time_picker_sheet, null);
        dialog.setContentView(sheetView);

        PickerSheetHelper.setupHeader(sheetView, R.string.time_picker_title, dialog);

        View wheelContainer = sheetView.findViewById(R.id.fl_time_wheel_container);
        View selectionLens = sheetView.findViewById(R.id.view_time_selection_lens);
        View topFade = sheetView.findViewById(R.id.view_time_fade_top);
        View bottomFade = sheetView.findViewById(R.id.view_time_fade_bottom);
        WheelPickerView npHours = sheetView.findViewById(R.id.np_hours);
        WheelPickerView npMinutes = sheetView.findViewById(R.id.np_minutes);
        MaterialButton btnSave = sheetView.findViewById(R.id.btn_save_time);

        npHours.setTextSizeSp(24f);
        npMinutes.setTextSizeSp(24f);

        PickerSheetHelper.setupWheelContainer(context, wheelContainer, selectionLens, topFade, bottomFade, npHours, npMinutes);

        npHours.setRange(0, 23);
        npHours.setFormatter(val -> String.format(Locale.getDefault(), "%02d", val));
        npHours.setWrapSelectorWheel(true);
        npHours.setValue(Math.max(0, Math.min(23, initialHour)));

        npMinutes.setRange(0, 59);
        npMinutes.setFormatter(val -> String.format(Locale.getDefault(), "%02d", val));
        npMinutes.setWrapSelectorWheel(true);
        npMinutes.setValue(Math.max(0, Math.min(59, initialMinute)));

        MaterialCardView mcvPreset09 = sheetView.findViewById(R.id.mcv_preset_09);
        MaterialCardView mcvPreset13 = sheetView.findViewById(R.id.mcv_preset_13);
        MaterialCardView mcvPreset18 = sheetView.findViewById(R.id.mcv_preset_18);
        MaterialCardView mcvPreset21 = sheetView.findViewById(R.id.mcv_preset_21);

        TextView tvTime09 = sheetView.findViewById(R.id.tv_preset_time_09);
        TextView tvTime13 = sheetView.findViewById(R.id.tv_preset_time_13);
        TextView tvTime18 = sheetView.findViewById(R.id.tv_preset_time_18);
        TextView tvTime21 = sheetView.findViewById(R.id.tv_preset_time_21);

        TextView tvPeriod09 = sheetView.findViewById(R.id.tv_preset_period_09);
        TextView tvPeriod13 = sheetView.findViewById(R.id.tv_preset_period_13);
        TextView tvPeriod18 = sheetView.findViewById(R.id.tv_preset_period_18);
        TextView tvPeriod21 = sheetView.findViewById(R.id.tv_preset_period_21);

        Runnable syncPresets = () -> {
            int h = npHours.getValue();
            int m = npMinutes.getValue();
            PickerSheetHelper.applyPresetChipStyle(context, mcvPreset09, tvTime09, tvPeriod09, h == 9 && m == 0);
            PickerSheetHelper.applyPresetChipStyle(context, mcvPreset13, tvTime13, tvPeriod13, h == 13 && m == 0);
            PickerSheetHelper.applyPresetChipStyle(context, mcvPreset18, tvTime18, tvPeriod18, h == 18 && m == 0);
            PickerSheetHelper.applyPresetChipStyle(context, mcvPreset21, tvTime21, tvPeriod21, h == 21 && m == 0);
        };
        syncPresets.run();

        int[] presetHours = {9, 13, 18, 21};
        MaterialCardView[] presetCards = {mcvPreset09, mcvPreset13, mcvPreset18, mcvPreset21};
        for (int i = 0; i < presetCards.length; i++) {
            MaterialCardView card = presetCards[i];
            if (card == null) {
                continue;
            }
            int targetHour = presetHours[i];
            card.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(context, v);
                npHours.setValue(targetHour);
                npMinutes.setValue(0);
                syncPresets.run();
            });
        }

        WheelPickerView.OnValueChangedListener changeListener = (picker, oldVal, newVal) -> syncPresets.run();
        npHours.setOnValueChangedListener(changeListener);
        npMinutes.setOnValueChangedListener(changeListener);

        if (btnSave != null) {
            btnSave.setOnClickListener(v -> {
                listener.onTimeSelected(npHours.getValue(), npMinutes.getValue());
                dialog.dismiss();
            });
        }

        dialog.show();
    }
}
