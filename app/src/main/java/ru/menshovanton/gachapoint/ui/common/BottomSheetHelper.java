package ru.menshovanton.gachapoint.ui.common;

import android.view.View;
import android.view.Window;

import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;

public final class BottomSheetHelper {

    private BottomSheetHelper() {}

    public static void applyImeInsets(@NonNull BottomSheetDialog dialog, @NonNull View sheetView) {
        Window window = dialog.getWindow();
        if (window != null) {
            WindowCompat.setDecorFitsSystemWindows(window, false);
        }
        int initialBottomPadding = sheetView.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(sheetView, (v, insets) -> {
            Insets imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(
                    v.getPaddingLeft(),
                    v.getPaddingTop(),
                    v.getPaddingRight(),
                    initialBottomPadding + imeInsets.bottom
            );
            return insets;
        });
    }
}
