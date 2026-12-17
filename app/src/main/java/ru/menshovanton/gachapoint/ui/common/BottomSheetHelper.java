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
            Insets systemInsets = insets.getInsets(WindowInsetsCompat.Type.ime() | WindowInsetsCompat.Type.navigationBars());
            View bottomSheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            int parentBottomPadding = (bottomSheet != null && bottomSheet != v) ? bottomSheet.getPaddingBottom() : 0;
            int targetBottomPadding = Math.max(0, systemInsets.bottom - parentBottomPadding);
            v.setPadding(
                    v.getPaddingLeft(),
                    v.getPaddingTop(),
                    v.getPaddingRight(),
                    initialBottomPadding + targetBottomPadding
            );
            return insets;
        });
    }
}
