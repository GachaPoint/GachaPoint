package ru.menshovanton.gachapoint.ui.fragment.feedback;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import java.io.File;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.data.local.AppLogger;
import ru.menshovanton.gachapoint.ui.common.ChromeCustomTabsHelper;

public class FeedbackView extends Fragment {

    private FeedbackViewModel viewModel;

    private ImageButton btnBack;
    private View rowReportBug;
    private View rowSuggestFeature;
    private View rowLeaveReview;
    private View rowTelegram;
    private View rowGithubIssues;
    private View rowGoogleForms;
    private View rowShareDiagnosticLog;

    public FeedbackView() {}

    public static FeedbackView newInstance() {
        return new FeedbackView();
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_feedback, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(FeedbackViewModel.class);

        initViews(view);
        setupListeners();
        observeViewModel();
        setupBackPressed();
    }

    private void initViews(View view) {
        btnBack = view.findViewById(R.id.btn_back);
        rowReportBug = view.findViewById(R.id.row_report_bug);
        rowSuggestFeature = view.findViewById(R.id.row_suggest_feature);
        rowLeaveReview = view.findViewById(R.id.row_leave_review);
        rowTelegram = view.findViewById(R.id.row_telegram);
        rowGithubIssues = view.findViewById(R.id.row_github_issues);
        rowGoogleForms = view.findViewById(R.id.row_google_forms);
        rowShareDiagnosticLog = view.findViewById(R.id.row_share_diagnostic_log);
    }

    private void setupListeners() {
        btnBack.setOnClickListener(v -> viewModel.onBackTriggered());

        if (rowReportBug != null) {
            rowReportBug.setOnClickListener(v -> openFeedbackFormSheet(FeedbackViewModel.TYPE_BUG));
        }
        if (rowSuggestFeature != null) {
            rowSuggestFeature.setOnClickListener(v -> openFeedbackFormSheet(FeedbackViewModel.TYPE_FEATURE));
        }
        if (rowLeaveReview != null) {
            rowLeaveReview.setOnClickListener(v -> openFeedbackFormSheet(FeedbackViewModel.TYPE_REVIEW));
        }
        if (rowTelegram != null) {
            rowTelegram.setOnClickListener(v -> viewModel.openTelegram());
        }
        if (rowGithubIssues != null) {
            rowGithubIssues.setOnClickListener(v -> viewModel.openGithubIssues());
        }
        if (rowGoogleForms != null) {
            rowGoogleForms.setOnClickListener(v -> viewModel.openGoogleForm());
        }
        if (rowShareDiagnosticLog != null) {
            rowShareDiagnosticLog.setOnClickListener(v -> shareDiagnosticLog());
        }
    }

    private void openFeedbackFormSheet(int type) {
        if (getContext() == null) return;
        viewModel.setSelectedType(type);
        String diagnosticInfo = getDiagnosticInfo();

        FeedbackFormSheetDialog.show(requireContext(), type, diagnosticInfo, new FeedbackFormSheetDialog.OnSubmitListener() {
            @Override
            public void onSendEmail(int rating, String subject, String message, String steps, boolean attachDiagnostics) {
                viewModel.setRating(rating);
                viewModel.onSendEmailClicked(subject, message, steps, attachDiagnostics, diagnosticInfo);
            }

            @Override
            public void onSendGithub(int rating, String subject, String message, String steps, boolean attachDiagnostics) {
                viewModel.setRating(rating);
                viewModel.onSendGithubClicked(subject, message, steps, attachDiagnostics, diagnosticInfo);
            }

            @Override
            public void onCopyText(int rating, String subject, String message, String steps, boolean attachDiagnostics) {
                viewModel.setRating(rating);
                viewModel.onCopyTelegramClicked(subject, message, steps, attachDiagnostics, diagnosticInfo);
            }
        });
    }

    private void observeViewModel() {
        viewModel.getSendEmailEvent().observe(getViewLifecycleOwner(), data -> {
            if (data == null) return;
            String mailtoUri = "mailto:" + Uri.encode(data.email)
                    + "?subject=" + Uri.encode(data.subject)
                    + "&body=" + Uri.encode(data.body);
            Intent intent = new Intent(Intent.ACTION_SENDTO, Uri.parse(mailtoUri));
            intent.putExtra(Intent.EXTRA_EMAIL, new String[]{data.email});
            intent.putExtra(Intent.EXTRA_SUBJECT, data.subject);
            intent.putExtra(Intent.EXTRA_TEXT, data.body);
            try {
                startActivity(Intent.createChooser(intent, getString(R.string.feedback_email_chooser_title)));
            } catch (ActivityNotFoundException e) {
                Toast.makeText(requireContext(), R.string.feedback_email_client_not_found, Toast.LENGTH_SHORT).show();
            }
        });

        viewModel.getOpenUrlEvent().observe(getViewLifecycleOwner(), this::openUrl);

        viewModel.getCopyToClipboardEvent().observe(getViewLifecycleOwner(), text -> {
            if (text == null) return;
            ClipboardManager clipboard = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
            ClipData clip = ClipData.newPlainText("GachaPoint Feedback", text);
            if (clipboard != null) {
                clipboard.setPrimaryClip(clip);
            }
            Toast.makeText(requireContext(), R.string.feedback_copied_toast, Toast.LENGTH_SHORT).show();
        });

        viewModel.getPopBackStack().observe(getViewLifecycleOwner(), unused -> {
            if (isAdded()) {
                NavHostFragment.findNavController(this).popBackStack();
            }
        });

        viewModel.getErrorMessage().observe(getViewLifecycleOwner(), unused -> {
            if (getContext() != null) {
                Toast.makeText(getContext(), getString(R.string.form_load_error), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setupBackPressed() {
        requireActivity().getOnBackPressedDispatcher().addCallback(
                getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        NavHostFragment.findNavController(FeedbackView.this).popBackStack();
                    }
                }
        );
    }

    private String getDiagnosticInfo() {
        String device = Build.MANUFACTURER + " " + Build.MODEL;
        String androidVersion = Build.VERSION.RELEASE;
        int apiLevel = Build.VERSION.SDK_INT;
        String appVersion = "0.3.2";
        try {
            appVersion = requireContext().getPackageManager()
                    .getPackageInfo(requireContext().getPackageName(), 0).versionName;
        } catch (Exception ignored) {}

        return getString(R.string.feedback_device_info_format, device, androidVersion, apiLevel, appVersion);
    }

    private void openUrl(String url) {
        if (url == null || url.isEmpty() || getContext() == null) return;
        ChromeCustomTabsHelper.openUrl(requireContext(), url);
    }

    private void shareDiagnosticLog() {
        File logFile = AppLogger.getLogFile(requireContext());
        if (logFile == null || !logFile.exists() || logFile.length() == 0) {
            Toast.makeText(requireContext(), R.string.feedback_log_empty, Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            Uri logUri = FileProvider.getUriForFile(
                    requireContext(),
                    requireContext().getPackageName() + ".fileprovider",
                    logFile
            );

            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("text/plain");
            shareIntent.putExtra(Intent.EXTRA_STREAM, logUri);
            shareIntent.putExtra(Intent.EXTRA_SUBJECT, "GachaPoint Diagnostic Log - " + Build.MODEL);
            shareIntent.putExtra(Intent.EXTRA_TEXT, getDiagnosticInfo());
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

            startActivity(Intent.createChooser(shareIntent, getString(R.string.feedback_share_log_chooser)));
        } catch (Exception e) {
            AppLogger.e("FeedbackView", "Failed to share diagnostic log", e);
            Toast.makeText(requireContext(), R.string.feedback_share_log_error, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        btnBack = null;
        rowReportBug = null;
        rowSuggestFeature = null;
        rowLeaveReview = null;
        rowTelegram = null;
        rowGithubIssues = null;
        rowGoogleForms = null;
        rowShareDiagnosticLog = null;
    }
}
