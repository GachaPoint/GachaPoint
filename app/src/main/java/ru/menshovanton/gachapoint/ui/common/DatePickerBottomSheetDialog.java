package ru.menshovanton.gachapoint.ui.common;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.os.LocaleListCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.Locale;

import ru.menshovanton.gachapoint.R;

public final class DatePickerBottomSheetDialog {

    public interface OnDateSelectedListener {
        void onDateSelected(@NonNull LocalDate date);
    }

    private static final int MIN_YEAR = 2020;

    private DatePickerBottomSheetDialog() {}

    public static void show(@NonNull Context context,
                            @Nullable LocalDate initialDate,
                            @NonNull OnDateSelectedListener listener) {
        show(context, initialDate, true, listener);
    }

    public static void show(@NonNull Context context,
                            @Nullable LocalDate initialDate,
                            boolean maxToday,
                            @NonNull OnDateSelectedListener listener) {
        LocalDate today = LocalDate.now();
        LocalDate start = initialDate != null ? initialDate : today;
        if (maxToday && start.isAfter(today)) {
            start = today;
        }
        int minYear = Math.min(MIN_YEAR, start.getYear());
        int maxYear = maxToday ? Math.max(today.getYear(), start.getYear()) : Math.max(today.getYear() + 5, start.getYear());

        BottomSheetDialog dialog = new BottomSheetDialog(context, R.style.ThemeOverlay_GachaPoint_BottomSheetDialog);
        @SuppressLint("InflateParams")
        View sheetView = LayoutInflater.from(context).inflate(R.layout.dialog_date_picker_sheet, null);
        dialog.setContentView(sheetView);

        PickerSheetHelper.setupHeader(sheetView, R.string.select_date, dialog);

        View wheelContainer = sheetView.findViewById(R.id.fl_date_wheel_container);
        View selectionLens = sheetView.findViewById(R.id.view_date_selection_lens);
        View topFade = sheetView.findViewById(R.id.view_date_fade_top);
        View bottomFade = sheetView.findViewById(R.id.view_date_fade_bottom);
        WheelPickerView npDay = sheetView.findViewById(R.id.np_day);
        WheelPickerView npMonth = sheetView.findViewById(R.id.np_month);
        WheelPickerView npYear = sheetView.findViewById(R.id.np_year);
        MaterialCardView mcvToday = sheetView.findViewById(R.id.mcv_date_today);
        MaterialCardView mcvYesterday = sheetView.findViewById(R.id.mcv_date_yesterday);
        TextView tvToday = sheetView.findViewById(R.id.tv_date_today);
        TextView tvYesterday = sheetView.findViewById(R.id.tv_date_yesterday);
        MaterialButton btnSave = sheetView.findViewById(R.id.btn_save_date);

        Locale locale = LocaleListCompat.getDefault().get(0);
        if (locale == null) {
            locale = Locale.getDefault();
        }
        String[] monthLabels = buildMonthLabels(locale);

        npDay.setTextSizeSp(20f);
        npMonth.setTextSizeSp(18f);
        npYear.setTextSizeSp(20f);

        PickerSheetHelper.setupWheelContainer(context, wheelContainer, selectionLens, topFade, bottomFade, npDay, npMonth, npYear);

        npYear.setRange(minYear, maxYear);
        npYear.setWrapSelectorWheel(false);
        npYear.setValue(start.getYear());

        npMonth.setRange(1, 12);
        npMonth.setDisplayedValues(monthLabels);
        npMonth.setWrapSelectorWheel(!(maxToday && start.getYear() == today.getYear()));
        npMonth.setValue(start.getMonthValue());

        npDay.setRange(1, 31);
        npDay.setFormatter(val -> String.format(Locale.getDefault(), "%02d", val));
        npDay.setWrapSelectorWheel(!(maxToday && start.getYear() == today.getYear() && start.getMonthValue() == today.getMonthValue()));
        npDay.setValue(start.getDayOfMonth());

        Runnable syncBoundsAndPresets = () -> {
            int year = npYear.getValue();
            boolean atMaxYear = maxToday && year == today.getYear();
            int allowedMaxMonth = atMaxYear ? today.getMonthValue() : 12;
            int month = Math.min(npMonth.getValue(), allowedMaxMonth);
            if (npMonth.getMaxValue() != allowedMaxMonth) {
                npMonth.setMaxValue(allowedMaxMonth);
                String[] sliced = new String[allowedMaxMonth];
                System.arraycopy(monthLabels, 0, sliced, 0, allowedMaxMonth);
                npMonth.setDisplayedValues(sliced);
            }
            npMonth.setWrapSelectorWheel(!atMaxYear);
            if (npMonth.getValue() != month) {
                npMonth.setValue(month);
            }

            boolean atMaxMonth = atMaxYear && month == today.getMonthValue();
            int daysInMonth = YearMonth.of(year, month).lengthOfMonth();
            int allowedMaxDay = atMaxMonth ? Math.min(daysInMonth, today.getDayOfMonth()) : daysInMonth;
            int day = Math.min(npDay.getValue(), allowedMaxDay);
            if (npDay.getMaxValue() != allowedMaxDay) {
                npDay.setMaxValue(allowedMaxDay);
            }
            npDay.setWrapSelectorWheel(!atMaxMonth);
            if (npDay.getValue() != day) {
                npDay.setValue(day);
            }

            LocalDate current = LocalDate.of(year, month, day);
            PickerSheetHelper.applyPresetChipStyle(context, mcvToday, tvToday, null, current.equals(today));
            PickerSheetHelper.applyPresetChipStyle(context, mcvYesterday, tvYesterday, null, current.equals(today.minusDays(1)));
        };

        syncBoundsAndPresets.run();

        WheelPickerView.OnValueChangedListener changeListener = (picker, oldVal, newVal) -> syncBoundsAndPresets.run();
        npYear.setOnValueChangedListener(changeListener);
        npMonth.setOnValueChangedListener(changeListener);
        npDay.setOnValueChangedListener(changeListener);

        if (mcvToday != null) {
            mcvToday.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(context, v);
                npYear.setValue(today.getYear());
                syncBoundsAndPresets.run();
                npMonth.setValue(today.getMonthValue());
                syncBoundsAndPresets.run();
                npDay.setValue(today.getDayOfMonth());
                syncBoundsAndPresets.run();
            });
        }

        if (mcvYesterday != null) {
            LocalDate yesterday = today.minusDays(1);
            mcvYesterday.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(context, v);
                npYear.setValue(yesterday.getYear());
                syncBoundsAndPresets.run();
                npMonth.setValue(yesterday.getMonthValue());
                syncBoundsAndPresets.run();
                npDay.setValue(yesterday.getDayOfMonth());
                syncBoundsAndPresets.run();
            });
        }

        if (btnSave != null) {
            btnSave.setOnClickListener(v -> {
                LocalDate selected = LocalDate.of(npYear.getValue(), npMonth.getValue(), npDay.getValue());
                listener.onDateSelected(selected);
                dialog.dismiss();
            });
        }

        dialog.show();
    }

    @NonNull
    private static String[] buildMonthLabels(@NonNull Locale locale) {
        String[] labels = new String[12];
        for (int i = 0; i < 12; i++) {
            String raw = Month.of(i + 1).getDisplayName(TextStyle.SHORT_STANDALONE, locale);
            if (!raw.isEmpty()) {
                raw = raw.substring(0, 1).toUpperCase(locale) + raw.substring(1);
            }
            if (raw.endsWith(".")) {
                raw = raw.substring(0, raw.length() - 1);
            }
            if (raw.length() > 3) {
                raw = raw.substring(0, 3);
            }
            labels[i] = raw;
        }
        return labels;
    }
}
