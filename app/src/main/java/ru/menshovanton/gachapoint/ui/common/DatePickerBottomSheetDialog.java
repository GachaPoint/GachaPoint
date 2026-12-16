package ru.menshovanton.gachapoint.ui.common;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Build;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.NumberPicker;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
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

        View btnClose = sheetView.findViewById(R.id.btn_date_sheet_close);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }

        NumberPicker npDay = sheetView.findViewById(R.id.np_day);
        NumberPicker npMonth = sheetView.findViewById(R.id.np_month);
        NumberPicker npYear = sheetView.findViewById(R.id.np_year);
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

        npYear.setMinValue(minYear);
        npYear.setMaxValue(maxYear);
        npYear.setWrapSelectorWheel(false);
        npYear.setValue(start.getYear());

        npMonth.setMinValue(1);
        npMonth.setMaxValue(12);
        npMonth.setDisplayedValues(monthLabels);
        npMonth.setWrapSelectorWheel(true);
        npMonth.setValue(start.getMonthValue());

        npDay.setMinValue(1);
        npDay.setMaxValue(31);
        npDay.setFormatter(val -> String.format(Locale.getDefault(), "%02d", val));
        npDay.setWrapSelectorWheel(true);
        npDay.setValue(start.getDayOfMonth());

        setupNumberPicker(context, npDay, 20);
        setupNumberPicker(context, npMonth, 18);
        setupNumberPicker(context, npYear, 20);

        Runnable syncBoundsAndPresets = () -> {
            int year = npYear.getValue();
            int allowedMaxMonth = (maxToday && year == today.getYear()) ? today.getMonthValue() : 12;
            int month = Math.min(npMonth.getValue(), allowedMaxMonth);
            if (npMonth.getMaxValue() != allowedMaxMonth) {
                npMonth.setDisplayedValues(null);
                npMonth.setMaxValue(allowedMaxMonth);
                String[] sliced = new String[allowedMaxMonth];
                System.arraycopy(monthLabels, 0, sliced, 0, allowedMaxMonth);
                npMonth.setDisplayedValues(sliced);
                npMonth.setWrapSelectorWheel(allowedMaxMonth == 12);
            }
            if (npMonth.getValue() != month) {
                npMonth.setValue(month);
            }

            int daysInMonth = YearMonth.of(year, month).lengthOfMonth();
            int allowedMaxDay = (maxToday && year == today.getYear() && month == today.getMonthValue())
                    ? Math.min(daysInMonth, today.getDayOfMonth())
                    : daysInMonth;
            int day = Math.min(npDay.getValue(), allowedMaxDay);
            if (npDay.getMaxValue() != allowedMaxDay) {
                npDay.setMaxValue(allowedMaxDay);
            }
            if (npDay.getValue() != day) {
                npDay.setValue(day);
            }

            LocalDate current = LocalDate.of(year, month, day);
            applyPresetStyle(context, mcvToday, tvToday, current.equals(today));
            applyPresetStyle(context, mcvYesterday, tvYesterday, current.equals(today.minusDays(1)));
        };

        syncBoundsAndPresets.run();

        NumberPicker.OnValueChangeListener changeListener = (picker, oldVal, newVal) -> syncBoundsAndPresets.run();
        npYear.setOnValueChangedListener(changeListener);
        npMonth.setOnValueChangedListener(changeListener);
        npDay.setOnValueChangedListener(changeListener);

        if (mcvToday != null) {
            mcvToday.setOnClickListener(v -> {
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
            labels[i] = raw;
        }
        return labels;
    }

    private static void applyPresetStyle(@NonNull Context context,
                                         @Nullable MaterialCardView card,
                                         @Nullable TextView label,
                                         boolean isSelected) {
        if (card == null || label == null) {
            return;
        }
        if (isSelected) {
            card.setCardBackgroundColor(ContextCompat.getColor(context, R.color.accent));
            card.setStrokeWidth(0);
            label.setTextColor(ContextCompat.getColor(context, R.color.white));
        } else {
            card.setCardBackgroundColor(ContextCompat.getColor(context, R.color.pull_row_bg));
            card.setStrokeColor(ContextCompat.getColor(context, R.color.pull_row_stroke));
            card.setStrokeWidth(1);
            label.setTextColor(ContextCompat.getColor(context, R.color.text));
        }
    }

    private static void setupNumberPicker(@NonNull Context context, @NonNull NumberPicker np, int textSizeSp) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            np.setTextSize(TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_SP, textSizeSp, context.getResources().getDisplayMetrics()));
            np.setTextColor(ContextCompat.getColor(context, R.color.text));
            np.setSelectionDividerHeight(0);
        } else {
            for (int i = 0; i < np.getChildCount(); i++) {
                View child = np.getChildAt(i);
                if (child instanceof EditText) {
                    ((EditText) child).setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp);
                    ((EditText) child).setTextColor(ContextCompat.getColor(context, R.color.text));
                }
            }
        }
    }
}
