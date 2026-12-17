package ru.menshovanton.gachapoint.ui.common;

import android.content.Context;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.view.HapticFeedbackConstants;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import ru.menshovanton.gachapoint.data.local.Preferences;

public final class HapticHelper {

    private HapticHelper() {}

    public static void performClickHaptic(@NonNull Context context, @Nullable View view) {
        Preferences prefs = new Preferences(context);
        boolean vibrationEnabled = prefs.getBooleanPreference(Preferences.VIBRATION_MODE, true);
        if (!vibrationEnabled) {
            return;
        }

        if (view != null) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            return;
        }

        try {
            vibrate(context, 25);
        } catch (Exception ignored) {}
    }

    public static void performWheelTick(@NonNull Context context, @Nullable View view) {
        Preferences prefs = new Preferences(context);
        if (!prefs.getBooleanPreference(Preferences.VIBRATION_MODE, true) || view == null) {
            return;
        }
        int constant = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
                ? HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
                : HapticFeedbackConstants.CLOCK_TICK;
        view.performHapticFeedback(constant);
    }

    public static void vibrate(@NonNull Context context, long durationMs) {
        Preferences prefs = new Preferences(context);
        if (!prefs.getBooleanPreference(Preferences.VIBRATION_MODE, true)) {
            return;
        }
        try {
            Vibrator vibrator = getVibrator(context);
            if (vibrator != null && vibrator.hasVibrator()) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE));
            }
        } catch (Exception ignored) {}
    }

    @Nullable
    private static Vibrator getVibrator(@NonNull Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            VibratorManager manager = (VibratorManager) context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
            return manager != null ? manager.getDefaultVibrator() : null;
        }
        return getLegacyVibrator(context);
    }

    @SuppressWarnings("deprecation")
    @Nullable
    private static Vibrator getLegacyVibrator(@NonNull Context context) {
        return (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
    }
}
