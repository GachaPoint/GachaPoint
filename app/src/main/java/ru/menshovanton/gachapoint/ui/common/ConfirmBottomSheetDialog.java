package ru.menshovanton.gachapoint.ui.common;

import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;

import ru.menshovanton.gachapoint.R;

public class ConfirmBottomSheetDialog extends BottomSheetDialogFragment {

    public static final String REQUEST_KEY_DEFAULT = "confirm_bottom_sheet_result";
    public static final String RESULT_KEY_CONFIRMED = "confirmed";

    private static final String ARG_REQUEST_KEY = "arg_request_key";
    private static final String ARG_TITLE = "arg_title";
    private static final String ARG_MESSAGE = "arg_message";
    private static final String ARG_CONFIRM_TEXT = "arg_confirm_text";
    private static final String ARG_CANCEL_TEXT = "arg_cancel_text";
    private static final String ARG_IS_DESTRUCTIVE = "arg_is_destructive";
    private static final String ARG_PAYLOAD = "arg_payload";

    private boolean confirmed = false;

    public static ConfirmBottomSheetDialog newInstance(
            @NonNull String requestKey,
            @NonNull String title,
            @NonNull String message,
            @NonNull String confirmText,
            @Nullable String cancelText,
            boolean isDestructive
    ) {
        return newInstance(requestKey, title, message, confirmText, cancelText, isDestructive, null);
    }

    public static ConfirmBottomSheetDialog newInstance(
            @NonNull String requestKey,
            @NonNull String title,
            @NonNull String message,
            @NonNull String confirmText,
            @Nullable String cancelText,
            boolean isDestructive,
            @Nullable Bundle payload
    ) {
        ConfirmBottomSheetDialog dialog = new ConfirmBottomSheetDialog();
        Bundle args = new Bundle();
        args.putString(ARG_REQUEST_KEY, requestKey);
        args.putString(ARG_TITLE, title);
        args.putString(ARG_MESSAGE, message);
        args.putString(ARG_CONFIRM_TEXT, confirmText);
        args.putString(ARG_CANCEL_TEXT, cancelText);
        args.putBoolean(ARG_IS_DESTRUCTIVE, isDestructive);
        if (payload != null) {
            args.putBundle(ARG_PAYLOAD, payload);
        }
        dialog.setArguments(args);
        return dialog;
    }

    public static ConfirmBottomSheetDialog newInstance(
            @NonNull String title,
            @NonNull String message,
            @NonNull String confirmText,
            @Nullable String cancelText,
            boolean isDestructive
    ) {
        return newInstance(REQUEST_KEY_DEFAULT, title, message, confirmText, cancelText, isDestructive, null);
    }

    @Override
    public int getTheme() {
        return R.style.ThemeOverlay_GachaPoint_BottomSheetDialog;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.dialog_tracker_confirm_sheet, container, false);

        TextView tvTitle = view.findViewById(R.id.tv_tracker_confirm_title);
        TextView tvMessage = view.findViewById(R.id.tv_tracker_confirm_message);
        ImageButton btnClose = view.findViewById(R.id.btn_tracker_confirm_close);
        MaterialButton btnCancel = view.findViewById(R.id.btn_tracker_confirm_cancel);
        MaterialButton btnOk = view.findViewById(R.id.btn_tracker_confirm_ok);

        Bundle args = getArguments();
        String requestKey = args != null ? args.getString(ARG_REQUEST_KEY, REQUEST_KEY_DEFAULT) : REQUEST_KEY_DEFAULT;
        String title = args != null ? args.getString(ARG_TITLE, "") : "";
        String message = args != null ? args.getString(ARG_MESSAGE, "") : "";
        String confirmText = args != null ? args.getString(ARG_CONFIRM_TEXT) : null;
        String cancelText = args != null ? args.getString(ARG_CANCEL_TEXT) : null;
        boolean isDestructive = args != null && args.getBoolean(ARG_IS_DESTRUCTIVE, false);

        if (tvTitle != null) tvTitle.setText(title);
        if (tvMessage != null) tvMessage.setText(message);
        if (btnClose != null) btnClose.setOnClickListener(v -> dismiss());

        if (btnCancel != null) {
            if (cancelText == null || cancelText.isEmpty()) {
                btnCancel.setVisibility(View.GONE);
                if (btnOk != null && btnOk.getLayoutParams() instanceof LinearLayout.LayoutParams) {
                    LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) btnOk.getLayoutParams();
                    lp.setMarginStart(0);
                    btnOk.setLayoutParams(lp);
                }
            } else {
                btnCancel.setVisibility(View.VISIBLE);
                btnCancel.setText(cancelText);
                btnCancel.setOnClickListener(v -> dismiss());
            }
        }

        if (btnOk != null) {
            if (confirmText != null && !confirmText.isEmpty()) {
                btnOk.setText(confirmText);
            }
            if (isDestructive) {
                btnOk.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.missed)));
                btnOk.setTextColor(ContextCompat.getColor(requireContext(), R.color.white));
            }
            btnOk.setOnClickListener(v -> {
                confirmed = true;
                sendResult(requestKey, args, true);
                dismiss();
            });
        }

        return view;
    }

    @Override
    public void onDismiss(@NonNull DialogInterface dialog) {
        super.onDismiss(dialog);
        if (!confirmed && isAdded()) {
            Bundle args = getArguments();
            String requestKey = args != null ? args.getString(ARG_REQUEST_KEY, REQUEST_KEY_DEFAULT) : REQUEST_KEY_DEFAULT;
            sendResult(requestKey, args, false);
        }
    }

    private void sendResult(@NonNull String requestKey, @Nullable Bundle args, boolean isConfirmed) {
        Bundle result = new Bundle();
        Bundle payload = args != null ? args.getBundle(ARG_PAYLOAD) : null;
        if (payload != null) {
            result.putAll(payload);
        }
        result.putBoolean(RESULT_KEY_CONFIRMED, isConfirmed);
        getParentFragmentManager().setFragmentResult(requestKey, result);
    }
}
