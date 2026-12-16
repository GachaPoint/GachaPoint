package ru.menshovanton.gachapoint.ui.fragment.tracker;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;

import ru.menshovanton.gachapoint.R;

public class TrackerConfirmSheetDialog extends BottomSheetDialogFragment {

    public static final String REQUEST_KEY_ADD_SUB = "tracker_confirm_add_sub";

    private static final String ARG_REQUEST_KEY = "arg_request_key";
    private static final String ARG_TITLE = "arg_title";
    private static final String ARG_MESSAGE = "arg_message";

    public static TrackerConfirmSheetDialog newInstance(
            @NonNull String requestKey,
            @NonNull String title,
            @NonNull String message
    ) {
        TrackerConfirmSheetDialog dialog = new TrackerConfirmSheetDialog();
        Bundle args = new Bundle();
        args.putString(ARG_REQUEST_KEY, requestKey);
        args.putString(ARG_TITLE, title);
        args.putString(ARG_MESSAGE, message);
        dialog.setArguments(args);
        return dialog;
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
        String requestKey = args != null ? args.getString(ARG_REQUEST_KEY, REQUEST_KEY_ADD_SUB) : REQUEST_KEY_ADD_SUB;
        String title = args != null ? args.getString(ARG_TITLE, "") : "";
        String message = args != null ? args.getString(ARG_MESSAGE, "") : "";

        if (tvTitle != null) tvTitle.setText(title);
        if (tvMessage != null) tvMessage.setText(message);
        if (btnClose != null) btnClose.setOnClickListener(v -> dismiss());
        if (btnCancel != null) btnCancel.setOnClickListener(v -> dismiss());
        if (btnOk != null) {
            btnOk.setOnClickListener(v -> {
                getParentFragmentManager().setFragmentResult(requestKey, new Bundle());
                dismiss();
            });
        }

        return view;
    }
}
