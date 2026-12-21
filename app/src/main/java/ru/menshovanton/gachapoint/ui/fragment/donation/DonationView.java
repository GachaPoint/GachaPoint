package ru.menshovanton.gachapoint.ui.fragment.donation;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.button.MaterialButton;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.ui.common.ChromeCustomTabsHelper;

public class DonationView extends Fragment {

    private DonationViewModel viewModel;
    private ImageButton btnBack;
    private MaterialButton btnDonate;
    private View rowFreeGithub;
    private View rowFreeTelegram;
    private View rowFreeShare;

    public DonationView() {}

    public static DonationView newInstance() {
        return new DonationView();
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_donation, container, false);
        btnBack = view.findViewById(R.id.btn_back);
        btnDonate = view.findViewById(R.id.btn_donate);
        rowFreeGithub = view.findViewById(R.id.row_free_github);
        rowFreeTelegram = view.findViewById(R.id.row_free_telegram);
        rowFreeShare = view.findViewById(R.id.row_free_share);
        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(DonationViewModel.class);

        btnBack.setOnClickListener(v -> viewModel.onBackClicked());
        bindUrlClick(btnDonate, R.string.cloudtips_url);
        bindUrlClick(rowFreeGithub, R.string.github_url);
        bindUrlClick(rowFreeTelegram, R.string.telegram_url);
        if (rowFreeShare != null) {
            rowFreeShare.setOnClickListener(v -> shareApp());
        }

        observeViewModel();
    }

    private void bindUrlClick(@Nullable View target, int urlResId) {
        if (target == null) return;
        target.setOnClickListener(v -> ChromeCustomTabsHelper.openUrl(requireContext(), getString(urlResId)));
    }

    private void shareApp() {
        String shareText = getString(R.string.donation_share_text, getString(R.string.website_url));
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_TEXT, shareText);
        startActivity(Intent.createChooser(shareIntent, getString(R.string.donation_share_chooser)));
    }

    private void observeViewModel() {
        viewModel.getNavigateBackEvent().observe(getViewLifecycleOwner(), unused ->
                NavHostFragment.findNavController(this).popBackStack());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        btnBack = null;
        btnDonate = null;
        rowFreeGithub = null;
        rowFreeTelegram = null;
        rowFreeShare = null;
    }
}
