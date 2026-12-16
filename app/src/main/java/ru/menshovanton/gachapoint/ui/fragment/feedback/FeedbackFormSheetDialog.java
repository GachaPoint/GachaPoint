package ru.menshovanton.gachapoint.ui.fragment.feedback;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.materialswitch.MaterialSwitch;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.ui.common.BottomSheetHelper;

public class FeedbackFormSheetDialog {

    public interface OnSubmitListener {
        void onSendEmail(int rating, String subject, String message, String steps, boolean attachDiagnostics);
        void onSendGithub(int rating, String subject, String message, String steps, boolean attachDiagnostics);
        void onCopyText(int rating, String subject, String message, String steps, boolean attachDiagnostics);
    }

    public static void show(
            @NonNull Context context,
            int type,
            @NonNull String diagnosticInfo,
            @NonNull OnSubmitListener listener
    ) {
        BottomSheetDialog dialog = new BottomSheetDialog(context, R.style.ThemeOverlay_GachaPoint_BottomSheetDialog);
        @SuppressLint("InflateParams")
        View sheetView = LayoutInflater.from(context).inflate(R.layout.dialog_feedback_form_sheet, null);
        dialog.setContentView(sheetView);

        BottomSheetHelper.applyImeInsets(dialog, sheetView);

        dialog.setOnShowListener(d -> {
            FrameLayout bottomSheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                BottomSheetBehavior<FrameLayout> behavior = BottomSheetBehavior.from(bottomSheet);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
            }
        });

        ImageView ivIcon = sheetView.findViewById(R.id.iv_sheet_icon);
        TextView tvTitle = sheetView.findViewById(R.id.tv_sheet_title);
        View layoutRating = sheetView.findViewById(R.id.layout_rating_container);
        ChipGroup cgRating = sheetView.findViewById(R.id.cg_rating);
        MaterialCardView tilSubject = sheetView.findViewById(R.id.til_feedback_subject);
        EditText tietSubject = sheetView.findViewById(R.id.tiet_feedback_subject);
        MaterialCardView tilMessage = sheetView.findViewById(R.id.til_feedback_message);
        EditText tietMessage = sheetView.findViewById(R.id.tiet_feedback_message);
        MaterialCardView tilSteps = sheetView.findViewById(R.id.til_feedback_steps);
        EditText tietSteps = sheetView.findViewById(R.id.tiet_feedback_steps);
        MaterialSwitch switchDeviceInfo = sheetView.findViewById(R.id.switch_device_info);
        MaterialCardView mcvPreview = sheetView.findViewById(R.id.mcv_device_info_preview);
        TextView tvPreview = sheetView.findViewById(R.id.tv_device_info_preview);
        MaterialButton btnSendEmail = sheetView.findViewById(R.id.btn_send_email);
        MaterialButton btnSendGithub = sheetView.findViewById(R.id.btn_send_github);
        MaterialButton btnCopy = sheetView.findViewById(R.id.btn_copy_telegram);

        tvPreview.setText(diagnosticInfo);
        switchDeviceInfo.setOnCheckedChangeListener((buttonView, isChecked) ->
                mcvPreview.setVisibility(isChecked ? View.VISIBLE : View.GONE)
        );

        switch (type) {
            case FeedbackViewModel.TYPE_FEATURE:
                ivIcon.setImageResource(R.drawable.icon_sparkle);
                tvTitle.setText(R.string.feedback_action_feature_title);
                tietSubject.setHint(context.getString(R.string.feedback_subject_hint_feature));
                tietMessage.setHint(context.getString(R.string.feedback_message_hint_feature));
                tilSteps.setVisibility(View.GONE);
                layoutRating.setVisibility(View.GONE);
                btnSendGithub.setVisibility(View.VISIBLE);
                break;
            case FeedbackViewModel.TYPE_REVIEW:
                ivIcon.setImageResource(R.drawable.icon_star_rounded);
                tvTitle.setText(R.string.feedback_action_review_title);
                tietSubject.setHint(context.getString(R.string.feedback_subject_hint_review));
                tietMessage.setHint(context.getString(R.string.feedback_message_hint_review));
                tilSteps.setVisibility(View.GONE);
                layoutRating.setVisibility(View.VISIBLE);
                btnSendGithub.setVisibility(View.GONE);
                break;
            case FeedbackViewModel.TYPE_BUG:
            default:
                ivIcon.setImageResource(R.drawable.icon_feedback);
                tvTitle.setText(R.string.feedback_action_bug_title);
                tietSubject.setHint(context.getString(R.string.feedback_subject_hint_bug));
                tietMessage.setHint(context.getString(R.string.feedback_message_hint_bug));
                tilSteps.setVisibility(View.VISIBLE);
                layoutRating.setVisibility(View.GONE);
                btnSendGithub.setVisibility(View.VISIBLE);
                break;
        }

        btnSendEmail.setOnClickListener(v -> {
            String message = getText(tietMessage);
            if (isMessageInvalid(context, tilMessage, tietMessage, message)) return;
            listener.onSendEmail(
                    getSelectedRating(cgRating),
                    getText(tietSubject),
                    message,
                    getText(tietSteps),
                    switchDeviceInfo.isChecked()
            );
            dialog.dismiss();
        });

        btnSendGithub.setOnClickListener(v -> {
            String message = getText(tietMessage);
            if (isMessageInvalid(context, tilMessage, tietMessage, message)) return;
            listener.onSendGithub(
                    getSelectedRating(cgRating),
                    getText(tietSubject),
                    message,
                    getText(tietSteps),
                    switchDeviceInfo.isChecked()
            );
            dialog.dismiss();
        });

        btnCopy.setOnClickListener(v -> {
            String message = getText(tietMessage);
            if (isMessageInvalid(context, tilMessage, tietMessage, message)) return;
            listener.onCopyText(
                    getSelectedRating(cgRating),
                    getText(tietSubject),
                    message,
                    getText(tietSteps),
                    switchDeviceInfo.isChecked()
            );
            dialog.dismiss();
        });

        dialog.show();
    }

    private static boolean isMessageInvalid(
            @NonNull Context context,
            @NonNull MaterialCardView tilMessage,
            @NonNull EditText tietMessage,
            @NonNull String message
    ) {
        tietMessage.setError(null);
        tilMessage.setStrokeColor(ContextCompat.getColor(context, R.color.pull_row_stroke));
        if (message.trim().isEmpty()) {
            tietMessage.setError(context.getString(R.string.feedback_error_empty_message));
            tilMessage.setStrokeColor(ContextCompat.getColor(context, R.color.missed));
            tietMessage.requestFocus();
            return true;
        }
        return false;
    }

    private static int getSelectedRating(@NonNull ChipGroup cgRating) {
        int checkedId = cgRating.getCheckedChipId();
        if (checkedId == R.id.chip_star_1) return 1;
        if (checkedId == R.id.chip_star_2) return 2;
        if (checkedId == R.id.chip_star_3) return 3;
        if (checkedId == R.id.chip_star_4) return 4;
        return 5;
    }

    @NonNull
    private static String getText(EditText editText) {
        if (editText == null || editText.getText() == null) {
            return "";
        }
        return editText.getText().toString();
    }
}
