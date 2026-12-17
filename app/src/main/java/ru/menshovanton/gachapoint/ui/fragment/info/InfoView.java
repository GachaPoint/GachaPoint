package ru.menshovanton.gachapoint.ui.fragment.info;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.bottomsheet.BottomSheetDialog;

import ru.menshovanton.gachapoint.BuildConfig;
import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.ui.common.ChromeCustomTabsHelper;

public class InfoView extends Fragment {

    private InfoViewModel viewModel;
    private ImageButton back;
    private TextView tvAppVersion;

    private View rowDataSources;
    private View rowWebsite;
    private View rowGithub;
    private View rowTelegram;
    private View rowDonation;
    private View rowDeveloper;

    public InfoView() {}

    public static InfoView newInstance() {
        return new InfoView();
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_info, container, false);
        back = view.findViewById(R.id.btn_back);
        tvAppVersion = view.findViewById(R.id.tv_app_version);
        rowDataSources = view.findViewById(R.id.row_data_sources);
        rowWebsite = view.findViewById(R.id.row_website);
        rowGithub = view.findViewById(R.id.row_github);
        rowTelegram = view.findViewById(R.id.row_telegram);
        rowDonation = view.findViewById(R.id.row_donation);
        rowDeveloper = view.findViewById(R.id.row_developer);
        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(InfoViewModel.class);

        back.setOnClickListener(v -> viewModel.onBackToMenuClicked());
        if (tvAppVersion != null) {
            tvAppVersion.setText(getString(R.string.about_version_badge_format, BuildConfig.VERSION_NAME));
        }
        if (rowDataSources != null) {
            rowDataSources.setOnClickListener(v -> showDataSourcesSheet());
        }
        if (rowWebsite != null) {
            rowWebsite.setOnClickListener(v -> openUrl(getString(R.string.website_url)));
        }
        if (rowGithub != null) {
            rowGithub.setOnClickListener(v -> openUrl("https://github.com/GachaPoint/GachaPoint/"));
        }
        if (rowTelegram != null) {
            rowTelegram.setOnClickListener(v -> openUrl("https://t.me/GachaPoint_official"));
        }
        if (rowDonation != null) {
            rowDonation.setOnClickListener(v -> viewModel.onDonationClicked());
        }
        if (rowDeveloper != null) {
            rowDeveloper.setOnClickListener(v -> openUrl("https://github.com/MenshovAnton"));
        }

        observeViewModel();
    }

    private void observeViewModel() {
        viewModel.getNavigateToMenuEvent().observe(getViewLifecycleOwner(), unused ->
                NavHostFragment.findNavController(this).popBackStack());

        viewModel.getNavigateToDonationEvent().observe(getViewLifecycleOwner(), unused ->
                NavHostFragment.findNavController(this).navigate(R.id.action_info_to_donation));
    }

    private void showDataSourcesSheet() {
        BottomSheetDialog dialog = new BottomSheetDialog(requireContext(), R.style.ThemeOverlay_GachaPoint_BottomSheetDialog);
        @SuppressLint("InflateParams") View sheetView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_about_data_sources_sheet, null);
        dialog.setContentView(sheetView);

        View rowDataRepo = sheetView.findViewById(R.id.row_data_repo);
        if (rowDataRepo != null) {
            rowDataRepo.setOnClickListener(v -> {
                dialog.dismiss();
                openUrl("https://github.com/GachaPoint/GachaPoint-Data");
            });
        }

        dialog.show();
    }

    private void openUrl(String url) {
        if (url == null || url.trim().isEmpty()) return;
        ChromeCustomTabsHelper.openUrl(requireContext(), url.trim());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        back = null;
        tvAppVersion = null;
        rowDataSources = null;
        rowWebsite = null;
        rowGithub = null;
        rowTelegram = null;
        rowDonation = null;
        rowDeveloper = null;
    }
}
