package ru.menshovanton.gachapoint.ui.fragment.journal.dialog;

import android.annotation.SuppressLint;
import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.Observer;
import androidx.transition.AutoTransition;
import androidx.transition.TransitionManager;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.time.LocalDate;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.ui.common.BottomSheetHelper;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.ui.common.UiMessageHelper;
import ru.menshovanton.gachapoint.ui.fragment.journal.JournalViewModel;

public class ImportHistoryBottomSheet {

    public interface FilePickerHost {
        void launchOpenJsonDocument();
        void launchCreateJsonDocument(@NonNull String suggestedFileName);
        void onShowMessage(@NonNull String message);
    }

    private static final String KNOWLEDGE_BASE_URL = "https://gachapoint.github.io/kb/import-and-export";
    private static final long TRANSITION_DURATION_MS = 200L;

    private final Context context;
    private final LifecycleOwner lifecycleOwner;
    private final JournalViewModel viewModel;
    @Nullable
    private final FilePickerHost filePickerHost;
    @Nullable
    private final Runnable onDismissCallback;

    private BottomSheetDialog dialog;
    private View dialogView;

    private MaterialCardView cardTabUrl;
    private MaterialCardView cardTabFile;
    private TextView tvTabUrl;
    private TextView tvTabFile;
    private LinearLayout llUrlContainer;
    private android.view.ViewStub stubFileContainer;
    private View llFileContainer;

    private LinearLayout llStateInput;
    private android.view.ViewStub stubStateProgress;
    private LinearLayout llStateProgress;
    private android.view.ViewStub stubStatePreview;
    private LinearLayout llStatePreview;

    private EditText etImportUrl;
    private ImageButton btnClearUrl;
    private MaterialCardView cardDetectedGame;
    private TextView tvDetectedGame;
    private MaterialButton btnPaste;
    private TextView tvImportError;
    private MaterialButton btnLoad;

    private LinearLayout llHowToToggle;
    private ImageView ivHowToChevron;
    private LinearLayout llHowToContent;
    private MaterialCardView cardHowToPhone;
    private MaterialCardView cardHowToPc;
    private TextView tvHowToPhone;
    private TextView tvHowToPc;
    private TextView tvHowToSteps;
    private MaterialButton btnKnowledgeBase;

    private TextView tvFileImportError;
    private MaterialButton btnFileImportPick;
    private TextView tvFileExportDesc;
    private MaterialButton btnFileExportJson;

    private TextView tvProgressBanner;
    private TextView tvProgressCount;
    private MaterialButton btnCancel;

    private TextView tvPreviewGameUid;
    private TextView tvPreviewTotalVal;
    private TextView tvPreviewNewVal;
    private TextView tvPreviewDuplicatesVal;
    private MaterialSwitch cbReplaceOverlap;
    private TextView tvOverlapWarning;
    private MaterialButton btnPreviewBack;
    private MaterialButton btnCommit;

    private boolean isHowToExpanded = false;
    private boolean isPreviewFromFile = false;
    private boolean isUrlMode = true;
    private ViewTreeObserver.OnWindowFocusChangeListener windowFocusChangeListener;

    private final Observer<JournalViewModel.ImportStep> stepObserver = this::onImportStepChanged;
    private final Observer<JournalViewModel.ImportProgressState> progressObserver = this::onImportProgressChanged;
    private final Observer<JournalViewModel.ImportPreviewState> previewObserver = this::onImportPreviewChanged;
    private final Observer<Boolean> importFileBusyObserver;
    private final Observer<Boolean> exportBusyObserver;
    private final Observer<Boolean> commitBusyObserver;
    private final Observer<String> urlErrorObserver;
    private final Observer<String> fileErrorObserver;
    private final Observer<String> sheetMessageObserver;
    private final Observer<String> completedObserver;

    private ImportHistoryBottomSheet(@NonNull Context context,
                                     @NonNull LifecycleOwner lifecycleOwner,
                                     @NonNull JournalViewModel viewModel,
                                     @Nullable FilePickerHost filePickerHost,
                                     @Nullable Runnable onDismissCallback) {
        this.context = context;
        this.lifecycleOwner = lifecycleOwner;
        this.viewModel = viewModel;
        this.filePickerHost = filePickerHost;
        this.onDismissCallback = onDismissCallback;
        this.importFileBusyObserver = busy -> {
            if (btnFileImportPick != null) {
                btnFileImportPick.setEnabled(!Boolean.TRUE.equals(busy));
            }
        };
        this.exportBusyObserver = busy -> {
            if (btnFileExportJson != null) {
                btnFileExportJson.setEnabled(!Boolean.TRUE.equals(busy) && viewModel.isExportSupported(viewModel.getCurrentGameType()));
            }
        };
        this.commitBusyObserver = busy -> {
            boolean isBusy = Boolean.TRUE.equals(busy);
            if (btnCommit != null && isBusy) {
                btnCommit.setEnabled(false);
                btnCommit.setAlpha(0.45f);
            }
            if (btnPreviewBack != null) {
                btnPreviewBack.setEnabled(!isBusy);
            }
        };
        this.urlErrorObserver = this::showInputError;
        this.fileErrorObserver = this::showFileError;
        this.sheetMessageObserver = message -> {
            if (message != null && !message.trim().isEmpty()) {
                showSheetSnackbar(message);
            }
        };
        this.completedObserver = message -> {
            clearSensitiveUrlInput();
            if (dialog != null && dialog.isShowing()) {
                dialog.dismiss();
            }
            if (message != null && !message.trim().isEmpty() && filePickerHost != null) {
                filePickerHost.onShowMessage(message);
            }
        };
    }

    public static ImportHistoryBottomSheet show(@NonNull Context context,
                                                @NonNull LifecycleOwner lifecycleOwner,
                                                @NonNull JournalViewModel viewModel,
                                                @Nullable FilePickerHost filePickerHost,
                                                @Nullable Runnable onDismissCallback) {
        ImportHistoryBottomSheet sheet = new ImportHistoryBottomSheet(
                context,
                lifecycleOwner,
                viewModel,
                filePickerHost,
                onDismissCallback
        );
        sheet.showInternal();
        return sheet;
    }

    public void dismiss() {
        if (dialog != null && dialog.isShowing()) {
            dialog.dismiss();
        }
    }

    @SuppressLint("InflateParams")
    private void showInternal() {
        dialog = new BottomSheetDialog(context, R.style.ThemeOverlay_GachaPoint_BottomSheetDialog);
        dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_import_history, null);
        dialog.setContentView(dialogView);

        BottomSheetHelper.applyImeInsets(dialog, dialogView);

        dialog.setOnShowListener(d -> {
            BottomSheetDialog bsd = (BottomSheetDialog) d;
            FrameLayout bottomSheet = bsd.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                BottomSheetBehavior<FrameLayout> behavior = BottomSheetBehavior.from(bottomSheet);
                int maxHeight = (int) (context.getResources().getDisplayMetrics().heightPixels * 0.85f);
                behavior.setMaxHeight(maxHeight);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
            }
        });

        dialog.setOnDismissListener(d -> {
            if (dialogView != null && windowFocusChangeListener != null) {
                dialogView.getViewTreeObserver().removeOnWindowFocusChangeListener(windowFocusChangeListener);
                windowFocusChangeListener = null;
            }
            detachObservers();
            viewModel.clearImportSession();
            clearSensitiveUrlInput();
            clearPreviewUi();
            if (onDismissCallback != null) {
                onDismissCallback.run();
            }
        });

        viewModel.clearImportSession();
        bindViews();
        setupModeTabs();
        setupInputState();
        setupHowToSection();
        updatePasteButtonState();
        windowFocusChangeListener = hasFocus -> {
            if (hasFocus) {
                updatePasteButtonState();
            }
        };
        dialogView.getViewTreeObserver().addOnWindowFocusChangeListener(windowFocusChangeListener);
        attachObservers();

        dialog.show();
    }

    private void attachObservers() {
        viewModel.getImportStepLiveData().observe(lifecycleOwner, stepObserver);
        viewModel.getImportProgressLiveData().observe(lifecycleOwner, progressObserver);
        viewModel.getImportPreviewLiveData().observe(lifecycleOwner, previewObserver);
        viewModel.getImportFileBusyLiveData().observe(lifecycleOwner, importFileBusyObserver);
        viewModel.getExportBusyLiveData().observe(lifecycleOwner, exportBusyObserver);
        viewModel.getCommitBusyLiveData().observe(lifecycleOwner, commitBusyObserver);
        viewModel.getImportUrlErrorEvent().observe(lifecycleOwner, urlErrorObserver);
        viewModel.getImportFileErrorEvent().observe(lifecycleOwner, fileErrorObserver);
        viewModel.getImportSheetMessageEvent().observe(lifecycleOwner, sheetMessageObserver);
        viewModel.getImportCompletedEvent().observe(lifecycleOwner, completedObserver);
    }

    private void detachObservers() {
        viewModel.getImportStepLiveData().removeObserver(stepObserver);
        viewModel.getImportProgressLiveData().removeObserver(progressObserver);
        viewModel.getImportPreviewLiveData().removeObserver(previewObserver);
        viewModel.getImportFileBusyLiveData().removeObserver(importFileBusyObserver);
        viewModel.getExportBusyLiveData().removeObserver(exportBusyObserver);
        viewModel.getCommitBusyLiveData().removeObserver(commitBusyObserver);
        viewModel.getImportUrlErrorEvent().removeObserver(urlErrorObserver);
        viewModel.getImportFileErrorEvent().removeObserver(fileErrorObserver);
        viewModel.getImportSheetMessageEvent().removeObserver(sheetMessageObserver);
        viewModel.getImportCompletedEvent().removeObserver(completedObserver);
    }

    private void bindViews() {
        ImageButton btnClose = dialogView.findViewById(R.id.btn_import_close);
        btnClose.setOnClickListener(v -> dialog.dismiss());

        cardTabUrl = dialogView.findViewById(R.id.card_import_tab_url);
        cardTabFile = dialogView.findViewById(R.id.card_import_tab_file);
        tvTabUrl = dialogView.findViewById(R.id.tv_import_tab_url);
        tvTabFile = dialogView.findViewById(R.id.tv_import_tab_file);
        llUrlContainer = dialogView.findViewById(R.id.ll_import_url_container);
        stubFileContainer = dialogView.findViewById(R.id.stub_import_file_container);

        llStateInput = dialogView.findViewById(R.id.ll_import_state_input);
        stubStateProgress = dialogView.findViewById(R.id.stub_import_state_progress);
        stubStatePreview = dialogView.findViewById(R.id.stub_import_state_preview);

        etImportUrl = dialogView.findViewById(R.id.et_import_url);
        btnClearUrl = dialogView.findViewById(R.id.btn_import_clear);
        cardDetectedGame = dialogView.findViewById(R.id.card_detected_game);
        tvDetectedGame = dialogView.findViewById(R.id.tv_detected_game);
        btnPaste = dialogView.findViewById(R.id.btn_import_paste);
        tvImportError = dialogView.findViewById(R.id.tv_import_error);
        btnLoad = dialogView.findViewById(R.id.btn_import_load);

        llHowToToggle = dialogView.findViewById(R.id.ll_how_to_toggle);
        ivHowToChevron = dialogView.findViewById(R.id.iv_how_to_chevron);
        llHowToContent = dialogView.findViewById(R.id.ll_how_to_content);
        cardHowToPhone = dialogView.findViewById(R.id.card_howto_phone);
        cardHowToPc = dialogView.findViewById(R.id.card_howto_pc);
        tvHowToPhone = dialogView.findViewById(R.id.tv_howto_phone);
        tvHowToPc = dialogView.findViewById(R.id.tv_howto_pc);
        tvHowToSteps = dialogView.findViewById(R.id.tv_howto_steps);
        btnKnowledgeBase = dialogView.findViewById(R.id.btn_open_knowledge_base);
    }

    private void ensureFileTabInflated() {
        if (llFileContainer != null || stubFileContainer == null || stubFileContainer.getParent() == null) {
            return;
        }
        llFileContainer = stubFileContainer.inflate();
        tvFileImportError = llFileContainer.findViewById(R.id.tv_file_import_error);
        btnFileImportPick = llFileContainer.findViewById(R.id.btn_file_import_pick);
        tvFileExportDesc = llFileContainer.findViewById(R.id.tv_file_export_desc);
        btnFileExportJson = llFileContainer.findViewById(R.id.btn_file_export_json);
        setupFileTab();
    }

    private void ensureProgressStateInflated() {
        if (llStateProgress != null || stubStateProgress == null || stubStateProgress.getParent() == null) {
            return;
        }
        View inflated = stubStateProgress.inflate();
        llStateProgress = (LinearLayout) inflated;
        tvProgressBanner = inflated.findViewById(R.id.tv_progress_banner);
        tvProgressCount = inflated.findViewById(R.id.tv_progress_count);
        btnCancel = inflated.findViewById(R.id.btn_import_cancel);
        setupProgressState();
    }

    private void ensurePreviewStateInflated() {
        if (llStatePreview != null || stubStatePreview == null || stubStatePreview.getParent() == null) {
            return;
        }
        View inflated = stubStatePreview.inflate();
        llStatePreview = (LinearLayout) inflated;
        tvPreviewGameUid = inflated.findViewById(R.id.tv_preview_game_uid);
        tvPreviewTotalVal = inflated.findViewById(R.id.tv_preview_total_val);
        tvPreviewNewVal = inflated.findViewById(R.id.tv_preview_new_val);
        tvPreviewDuplicatesVal = inflated.findViewById(R.id.tv_preview_duplicates_val);
        cbReplaceOverlap = inflated.findViewById(R.id.cb_replace_manual_overlap);
        tvOverlapWarning = inflated.findViewById(R.id.tv_overlap_warning);
        btnPreviewBack = inflated.findViewById(R.id.btn_preview_back);
        btnCommit = inflated.findViewById(R.id.btn_import_commit);
        setupPreviewState();
    }

    private void setupModeTabs() {
        cardTabUrl.setOnClickListener(v -> selectModeTab(true, true));
        cardTabFile.setOnClickListener(v -> selectModeTab(false, true));
        selectModeTab(true, false);
    }

    private void selectModeTab(boolean isUrlTab, boolean animate) {
        isUrlMode = isUrlTab;
        if (animate) {
            animateTransition();
        }
        viewModel.clearImportSession();
        clearPreviewUi();
        tvImportError.setVisibility(View.GONE);
        if (tvFileImportError != null) tvFileImportError.setVisibility(View.GONE);
        if (btnFileImportPick != null) btnFileImportPick.setEnabled(true);
        if (btnFileExportJson != null) btnFileExportJson.setEnabled(viewModel.isExportSupported(viewModel.getCurrentGameType()));
        showStepInternal(JournalViewModel.ImportStep.INPUT);

        int accentColor = ContextCompat.getColor(context, R.color.accent);
        int whiteColor = ContextCompat.getColor(context, R.color.white);
        int inactiveColor = ContextCompat.getColor(context, R.color.text_secondary);

        cardTabUrl.setCardBackgroundColor(isUrlTab ? accentColor : Color.TRANSPARENT);
        tvTabUrl.setTextColor(isUrlTab ? whiteColor : inactiveColor);
        tvTabUrl.setTypeface(tvTabUrl.getTypeface(), isUrlTab ? Typeface.BOLD : Typeface.NORMAL);

        cardTabFile.setCardBackgroundColor(isUrlTab ? Color.TRANSPARENT : accentColor);
        tvTabFile.setTextColor(isUrlTab ? inactiveColor : whiteColor);
        tvTabFile.setTypeface(tvTabFile.getTypeface(), isUrlTab ? Typeface.NORMAL : Typeface.BOLD);

        if (isUrlTab) {
            updatePasteButtonState();
        }
    }

    private void setupFileTab() {
        GameType currentGame = viewModel.getCurrentGameType();
        if (viewModel.isExportSupported(currentGame)) {
            String formatName;
            if (currentGame == GameType.HSR) {
                formatName = "SRGF v1.0";
            } else if (currentGame == GameType.ZZZ) {
                formatName = "UIGF v4.0";
            } else {
                formatName = "UIGF v3.0";
            }
            tvFileExportDesc.setText(context.getString(
                    R.string.export_file_card_desc_format,
                    context.getString(currentGame.getNameResId()),
                    formatName
            ));
            btnFileExportJson.setEnabled(true);
            btnFileExportJson.setAlpha(1f);
        } else {
            tvFileExportDesc.setText(R.string.export_file_unsupported_hi3);
            btnFileExportJson.setEnabled(false);
            btnFileExportJson.setAlpha(0.45f);
        }

        btnFileImportPick.setOnClickListener(v -> {
            tvFileImportError.setVisibility(View.GONE);
            if (filePickerHost != null) {
                filePickerHost.launchOpenJsonDocument();
            }
        });

        btnFileExportJson.setOnClickListener(v -> {
            if (!viewModel.isExportSupported(currentGame) || filePickerHost == null) {
                return;
            }
            String fileName = "GachaPoint_" + currentGame.getName() + "_" + LocalDate.now().toString() + ".json";
            filePickerHost.launchCreateJsonDocument(fileName);
        });
    }

    public void onImportFileSelected(@NonNull Uri uri) {
        if (dialog == null || !dialog.isShowing()) {
            return;
        }
        viewModel.importFromFileUri(uri);
    }

    public void onExportFileSelected(@NonNull Uri uri) {
        if (dialog == null || !dialog.isShowing()) {
            return;
        }
        viewModel.exportToFileUri(uri);
    }

    private void setupInputState() {
        Typeface existingTypeface = etImportUrl.getTypeface();
        etImportUrl.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        if (existingTypeface != null) {
            etImportUrl.setTypeface(existingTypeface);
        }

        etImportUrl.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                String text = s != null ? s.toString() : "";
                boolean hasText = !text.trim().isEmpty();
                btnClearUrl.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
                btnLoad.setEnabled(hasText);
                btnLoad.setAlpha(hasText ? 1f : 0.45f);
                tvImportError.setVisibility(View.GONE);
                updateDetectedGameBadge(text);
            }
        });

        btnClearUrl.setOnClickListener(v -> {
            clearSensitiveUrlInput();
            tvImportError.setVisibility(View.GONE);
        });

        btnPaste.setOnClickListener(v -> {
            String clipText = readClipboardText();
            if (clipText != null && !clipText.trim().isEmpty()) {
                etImportUrl.setText(clipText.trim());
                if (etImportUrl.getText() != null) {
                    etImportUrl.setSelection(etImportUrl.getText().length());
                }
            } else {
                showInputError(context.getString(R.string.import_clipboard_empty));
                updatePasteButtonState();
            }
        });

        btnLoad.setOnClickListener(v -> {
            Editable editable = etImportUrl.getText();
            String rawInput = editable != null ? editable.toString() : "";
            viewModel.startUrlImport(rawInput);
        });
    }

    private boolean hasClipboardText() {
        ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null || !clipboard.hasPrimaryClip()) {
            return false;
        }
        ClipDescription description = clipboard.getPrimaryClipDescription();
        return description != null && (description.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN)
                || description.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML));
    }

    private void updatePasteButtonState() {
        if (btnPaste == null) {
            return;
        }
        boolean hasText = hasClipboardText();
        btnPaste.setEnabled(hasText);
        btnPaste.setAlpha(hasText ? 1f : 0.45f);
        if (hasText) {
            int accentColor = ContextCompat.getColor(context, R.color.accent);
            int whiteColor = ContextCompat.getColor(context, R.color.white);
            btnPaste.setBackgroundTintList(ColorStateList.valueOf(accentColor));
            btnPaste.setStrokeColor(ColorStateList.valueOf(accentColor));
            btnPaste.setTextColor(whiteColor);
        } else {
            btnPaste.setBackgroundTintList(ColorStateList.valueOf(Color.TRANSPARENT));
            btnPaste.setStrokeColor(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.pull_row_stroke)));
            btnPaste.setTextColor(ContextCompat.getColor(context, R.color.text));
        }
    }

    @Nullable
    private String readClipboardText() {
        ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null || !clipboard.hasPrimaryClip()) {
            return null;
        }
        ClipData clip = clipboard.getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) {
            return null;
        }
        try {
            CharSequence text = clip.getItemAt(0).coerceToText(context);
            return text != null ? text.toString() : null;
        } catch (Exception e) {
            return null;
        }
    }

    private void updateDetectedGameBadge(@NonNull String rawInput) {
        GameType detected = viewModel.detectImportGame(rawInput);
        if (detected != null) {
            tvDetectedGame.setText(context.getString(R.string.import_detected_game, context.getString(detected.getNameResId())));
            cardDetectedGame.setVisibility(View.VISIBLE);
        } else {
            cardDetectedGame.setVisibility(View.GONE);
        }
    }

    private void setupHowToSection() {
        llHowToToggle.setOnClickListener(v -> {
            animateTransition();
            isHowToExpanded = !isHowToExpanded;
            llHowToContent.setVisibility(isHowToExpanded ? View.VISIBLE : View.GONE);
            ivHowToChevron.setRotation(isHowToExpanded ? 180f : 0f);
        });

        cardHowToPhone.setOnClickListener(v -> selectHowToTab(true));
        cardHowToPc.setOnClickListener(v -> selectHowToTab(false));
        selectHowToTab(true);

        btnKnowledgeBase.setOnClickListener(v -> {
            try {
                Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(KNOWLEDGE_BASE_URL));
                context.startActivity(intent);
            } catch (Exception ignored) {
            }
        });
    }

    private void selectHowToTab(boolean phoneTab) {
        int accentColor = ContextCompat.getColor(context, R.color.accent);
        int whiteColor = ContextCompat.getColor(context, R.color.white);
        int inactiveColor = ContextCompat.getColor(context, R.color.text_secondary);

        cardHowToPhone.setCardBackgroundColor(phoneTab ? accentColor : Color.TRANSPARENT);
        tvHowToPhone.setTextColor(phoneTab ? whiteColor : inactiveColor);
        tvHowToPhone.setTypeface(tvHowToPhone.getTypeface(), phoneTab ? Typeface.BOLD : Typeface.NORMAL);

        cardHowToPc.setCardBackgroundColor(phoneTab ? Color.TRANSPARENT : accentColor);
        tvHowToPc.setTextColor(phoneTab ? inactiveColor : whiteColor);
        tvHowToPc.setTypeface(tvHowToPc.getTypeface(), phoneTab ? Typeface.NORMAL : Typeface.BOLD);

        tvHowToSteps.setText(phoneTab
                ? R.string.import_howto_phone_steps
                : R.string.import_howto_pc_steps);
    }

    private void setupProgressState() {
        btnCancel.setOnClickListener(v -> viewModel.clearImportSession());
    }

    private void setupPreviewState() {
        btnPreviewBack.setOnClickListener(v -> {
            if (!isUrlMode || isPreviewFromFile) {
                selectModeTab(false, true);
            } else {
                viewModel.clearImportSession();
                clearPreviewUi();
            }
        });

        btnCommit.setOnClickListener(v -> {
            boolean replaceOverlap = cbReplaceOverlap.getVisibility() == View.VISIBLE && cbReplaceOverlap.isChecked();
            viewModel.commitPendingImport(replaceOverlap);
        });
    }

    private void onImportStepChanged(@Nullable JournalViewModel.ImportStep step) {
        if (step == null || llStateInput == null) {
            return;
        }
        showStep(step);
    }

    private void onImportProgressChanged(@Nullable JournalViewModel.ImportProgressState state) {
        if (state == null) {
            return;
        }
        ensureProgressStateInflated();
        if (tvProgressBanner == null || tvProgressCount == null) {
            return;
        }
        if (state.bannerType == null) {
            tvProgressBanner.setText(context.getString(
                    R.string.import_progress_starting,
                    context.getString(state.gameType.getNameResId())
            ));
        } else {
            String bannerLabel = state.gameType.getBannerLabel(context, state.bannerType.getDbKey());
            tvProgressBanner.setText(context.getString(R.string.import_progress_banner, bannerLabel));
        }
        tvProgressCount.setText(context.getString(R.string.import_progress_count, state.page, state.totalFetched));
    }

    private void onImportPreviewChanged(@Nullable JournalViewModel.ImportPreviewState preview) {
        if (preview == null) {
            clearPreviewUi();
            return;
        }
        ensurePreviewStateInflated();
        isPreviewFromFile = preview.fromFile;
        String gameName = context.getString(preview.gameType.getNameResId());
        if (preview.uid != null && !preview.uid.isEmpty()) {
            tvPreviewGameUid.setText(context.getString(R.string.import_preview_game_uid, gameName, preview.uid));
        } else {
            tvPreviewGameUid.setText(gameName);
        }

        tvPreviewTotalVal.setText(String.valueOf(preview.totalInSource));
        tvPreviewNewVal.setText(String.valueOf(preview.newUniqueCount));
        tvPreviewDuplicatesVal.setText(String.valueOf(preview.duplicateCount));

        int overlap = preview.overlappingManualCount;
        int newCount = preview.newUniqueCount;
        cbReplaceOverlap.setOnCheckedChangeListener(null);
        tvOverlapWarning.setVisibility(View.GONE);
        if (overlap > 0) {
            cbReplaceOverlap.setVisibility(View.VISIBLE);
            cbReplaceOverlap.setChecked(false);
            cbReplaceOverlap.jumpDrawablesToCurrentState();
            cbReplaceOverlap.setText(context.getString(R.string.import_preview_replace_overlap, overlap));
            cbReplaceOverlap.setOnCheckedChangeListener((buttonView, isChecked) -> {
                animateTransition();
                if (isChecked && overlap > newCount) {
                    tvOverlapWarning.setText(context.getString(R.string.import_preview_overlap_warning, overlap, newCount));
                    tvOverlapWarning.setVisibility(View.VISIBLE);
                } else {
                    tvOverlapWarning.setVisibility(View.GONE);
                }
            });
        } else {
            cbReplaceOverlap.setVisibility(View.GONE);
            cbReplaceOverlap.setChecked(false);
        }

        boolean canCommit = newCount > 0;
        btnCommit.setEnabled(canCommit);
        btnCommit.setAlpha(canCommit ? 1f : 0.45f);
        btnPreviewBack.setEnabled(true);
    }

    private void clearPreviewUi() {
        isPreviewFromFile = false;
        if (cbReplaceOverlap != null) {
            cbReplaceOverlap.setOnCheckedChangeListener(null);
            cbReplaceOverlap.setChecked(false);
        }
        if (tvOverlapWarning != null) {
            tvOverlapWarning.setVisibility(View.GONE);
        }
    }

    private void showSheetSnackbar(@NonNull String message) {
        if (dialog != null && dialog.isShowing() && dialog.getWindow() != null) {
            UiMessageHelper.show(dialog.getWindow().getDecorView(), message);
        } else if (filePickerHost != null) {
            filePickerHost.onShowMessage(message);
        }
    }

    private void animateTransition() {
        ViewGroup container = null;
        if (dialog != null) {
            container = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
        }
        if (container == null && dialogView instanceof ViewGroup) {
            container = (ViewGroup) dialogView;
        }
        if (container != null) {
            AutoTransition transition = new AutoTransition();
            transition.setDuration(TRANSITION_DURATION_MS);
            TransitionManager.beginDelayedTransition(container, transition);
        }
    }

    private void showInputError(@Nullable String message) {
        if (tvImportError == null) {
            return;
        }
        animateTransition();
        if (message == null || message.trim().isEmpty()) {
            tvImportError.setVisibility(View.GONE);
            return;
        }
        tvImportError.setText(message);
        tvImportError.setVisibility(View.VISIBLE);
        tvImportError.requestFocus();
    }

    private void showFileError(@Nullable String message) {
        ensureFileTabInflated();
        if (tvFileImportError == null) {
            return;
        }
        animateTransition();
        if (message == null || message.trim().isEmpty()) {
            tvFileImportError.setVisibility(View.GONE);
            return;
        }
        tvFileImportError.setText(message);
        tvFileImportError.setVisibility(View.VISIBLE);
    }

    private void clearSensitiveUrlInput() {
        if (etImportUrl != null && etImportUrl.getText() != null && etImportUrl.getText().length() > 0) {
            etImportUrl.setText("");
        }
    }

    private void showStep(@NonNull JournalViewModel.ImportStep step) {
        animateTransition();
        showStepInternal(step);
    }

    private void showStepInternal(@NonNull JournalViewModel.ImportStep step) {
        boolean showUrlContainer = isUrlMode
                || step == JournalViewModel.ImportStep.PREVIEW
                || step == JournalViewModel.ImportStep.PROGRESS;
        if (!showUrlContainer) {
            ensureFileTabInflated();
        }
        if (step == JournalViewModel.ImportStep.PROGRESS) {
            ensureProgressStateInflated();
        } else if (step == JournalViewModel.ImportStep.PREVIEW) {
            ensurePreviewStateInflated();
        }
        llUrlContainer.setVisibility(showUrlContainer ? View.VISIBLE : View.GONE);
        if (llFileContainer != null) {
            llFileContainer.setVisibility(showUrlContainer ? View.GONE : View.VISIBLE);
        }

        llStateInput.setVisibility(step == JournalViewModel.ImportStep.INPUT ? View.VISIBLE : View.GONE);
        if (llStateProgress != null) {
            llStateProgress.setVisibility(step == JournalViewModel.ImportStep.PROGRESS ? View.VISIBLE : View.GONE);
        }
        if (llStatePreview != null) {
            llStatePreview.setVisibility(step == JournalViewModel.ImportStep.PREVIEW ? View.VISIBLE : View.GONE);
        }
    }
}
