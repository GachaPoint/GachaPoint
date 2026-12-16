package ru.menshovanton.gachapoint.ui.fragment.journal;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import java.util.ArrayList;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.ui.common.HapticHelper;

public class JournalBannerPickerSheetDialog extends BottomSheetDialogFragment {

    public static final String REQUEST_KEY = "journal_banner_picker_request";
    public static final String RESULT_BANNER_KEY = "banner_key";
    public static final String RESULT_BANNER_LABEL = "banner_label";

    private static final String ARG_LABELS = "arg_labels";
    private static final String ARG_KEYS = "arg_keys";
    private static final String ARG_SELECTED_KEY = "arg_selected_key";

    public static JournalBannerPickerSheetDialog newInstance(
            @NonNull ArrayList<String> labels,
            @NonNull ArrayList<String> keys,
            @Nullable String selectedKey
    ) {
        JournalBannerPickerSheetDialog dialog = new JournalBannerPickerSheetDialog();
        Bundle args = new Bundle();
        args.putStringArrayList(ARG_LABELS, labels);
        args.putStringArrayList(ARG_KEYS, keys);
        args.putString(ARG_SELECTED_KEY, selectedKey);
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
        View view = inflater.inflate(R.layout.dialog_journal_banner_picker, container, false);

        ImageButton btnClose = view.findViewById(R.id.btn_banner_picker_close);
        LinearLayout llOptions = view.findViewById(R.id.ll_banner_picker_options);

        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dismiss());
        }

        Bundle args = getArguments();
        ArrayList<String> labels = args != null ? args.getStringArrayList(ARG_LABELS) : null;
        ArrayList<String> keys = args != null ? args.getStringArrayList(ARG_KEYS) : null;
        String selectedKey = args != null ? args.getString(ARG_SELECTED_KEY) : null;

        if (llOptions != null && labels != null && keys != null) {
            int count = Math.min(labels.size(), keys.size());
            float density = getResources().getDisplayMetrics().density;
            int dividerColor = getResources().getColor(R.color.divider_color, requireContext().getTheme());

            for (int i = 0; i < count; i++) {
                String label = labels.get(i);
                String key = keys.get(i);
                boolean isSelected = key != null && key.equals(selectedKey);

                TextView itemView = (TextView) inflater.inflate(R.layout.item_dropdown_option, llOptions, false);
                itemView.setText(label);
                itemView.setActivated(isSelected);
                itemView.setSelected(isSelected);
                itemView.setOnClickListener(v -> {
                    HapticHelper.performClickHaptic(requireContext(), v);
                    Bundle result = new Bundle();
                    result.putString(RESULT_BANNER_KEY, key);
                    result.putString(RESULT_BANNER_LABEL, label);
                    getParentFragmentManager().setFragmentResult(REQUEST_KEY, result);
                    dismiss();
                });
                llOptions.addView(itemView);

                if (i < count - 1) {
                    View divider = new View(requireContext());
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            Math.max(1, (int) density)
                    );
                    lp.setMargins((int) (14 * density), 0, (int) (14 * density), 0);
                    divider.setLayoutParams(lp);
                    divider.setBackgroundColor(dividerColor);
                    llOptions.addView(divider);
                }
            }
        }

        return view;
    }
}
