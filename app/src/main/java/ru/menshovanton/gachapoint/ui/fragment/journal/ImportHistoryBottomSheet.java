package ru.menshovanton.gachapoint.ui.fragment.journal;

import android.annotation.SuppressLint;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.checkbox.MaterialCheckBox;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.data.db.AppDatabase;
import ru.menshovanton.gachapoint.data.local.NetworkExecutor;
import ru.menshovanton.gachapoint.data.network.GachaLogApiClient;
import ru.menshovanton.gachapoint.data.repository.WishMergeEngine;
import ru.menshovanton.gachapoint.domain.enums.GameType;

public class ImportHistoryBottomSheet {

    private static final String KNOWLEDGE_BASE_URL = "https://gachapoint.github.io";

    private final Context context;
    private final JournalViewModel viewModel;
    private final GachaLogApiClient apiClient;

    private BottomSheetDialog dialog;
    private View dialogView;

    private MaterialCardView cardTabUrl;
    private MaterialCardView cardTabFile;
    private TextView tvTabUrl;
    private TextView tvTabFile;
    private LinearLayout llUrlContainer;
    private View llFileStub;

    private LinearLayout llStateInput;
    private LinearLayout llStateProgress;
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

    private TextView tvProgressBanner;
    private TextView tvProgressCount;
    private MaterialButton btnCancel;

    private TextView tvPreviewGameUid;
    private TextView tvPreviewTotalVal;
    private TextView tvPreviewNewVal;
    private TextView tvPreviewDuplicatesVal;
    private MaterialCheckBox cbReplaceOverlap;
    private TextView tvOverlapWarning;
    private MaterialButton btnPreviewBack;
    private MaterialButton btnCommit;

    private AtomicBoolean activeCancellation;
    private GameType fetchedGameType;
    private String fetchedUid;
    private List<WishMergeEngine.ImportedPull> fetchedPulls = Collections.emptyList();
    private boolean isHowToExpanded = false;
    private boolean isHowToPhoneSelected = true;

    private ImportHistoryBottomSheet(@NonNull Context context, @NonNull JournalViewModel viewModel) {
        this.context = context;
        this.viewModel = viewModel;
        this.apiClient = new GachaLogApiClient(context);
    }

    public static void show(@NonNull Context context, @NonNull JournalViewModel viewModel) {
        new ImportHistoryBottomSheet(context, viewModel).showInternal();
    }

    @SuppressLint("InflateParams")
    private void showInternal() {
        dialog = new BottomSheetDialog(context, R.style.ThemeOverlay_GachaPoint_BottomSheetDialog);
        dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_import_history, null);
        dialog.setContentView(dialogView);

        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }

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
            if (activeCancellation != null) {
                activeCancellation.set(true);
            }
            clearSensitiveUrlInput();
            fetchedPulls = Collections.emptyList();
            fetchedUid = null;
        });

        bindViews();
        setupModeTabs();
        setupInputState();
        setupHowToSection();
        setupProgressState();
        setupPreviewState();
        highlightPasteIfClipboardHasUrl();

        dialog.show();
    }

    private void bindViews() {
        ImageButton btnClose = dialogView.findViewById(R.id.btn_import_close);
        btnClose.setOnClickListener(v -> dialog.dismiss());

        cardTabUrl = dialogView.findViewById(R.id.card_import_tab_url);
        cardTabFile = dialogView.findViewById(R.id.card_import_tab_file);
        tvTabUrl = dialogView.findViewById(R.id.tv_import_tab_url);
        tvTabFile = dialogView.findViewById(R.id.tv_import_tab_file);
        llUrlContainer = dialogView.findViewById(R.id.ll_import_url_container);
        llFileStub = dialogView.findViewById(R.id.ll_import_file_stub);

        llStateInput = dialogView.findViewById(R.id.ll_import_state_input);
        llStateProgress = dialogView.findViewById(R.id.ll_import_state_progress);
        llStatePreview = dialogView.findViewById(R.id.ll_import_state_preview);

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

        tvProgressBanner = dialogView.findViewById(R.id.tv_progress_banner);
        tvProgressCount = dialogView.findViewById(R.id.tv_progress_count);
        btnCancel = dialogView.findViewById(R.id.btn_import_cancel);

        tvPreviewGameUid = dialogView.findViewById(R.id.tv_preview_game_uid);
        tvPreviewTotalVal = dialogView.findViewById(R.id.tv_preview_total_val);
        tvPreviewNewVal = dialogView.findViewById(R.id.tv_preview_new_val);
        tvPreviewDuplicatesVal = dialogView.findViewById(R.id.tv_preview_duplicates_val);
        cbReplaceOverlap = dialogView.findViewById(R.id.cb_replace_manual_overlap);
        tvOverlapWarning = dialogView.findViewById(R.id.tv_overlap_warning);
        btnPreviewBack = dialogView.findViewById(R.id.btn_preview_back);
        btnCommit = dialogView.findViewById(R.id.btn_import_commit);
    }

    private void setupModeTabs() {
        cardTabUrl.setOnClickListener(v -> selectModeTab(true));
        cardTabFile.setOnClickListener(v -> selectModeTab(false));
        selectModeTab(true);
    }

    private void selectModeTab(boolean isUrlTab) {
        int accentColor = ContextCompat.getColor(context, R.color.accent);
        int whiteColor = ContextCompat.getColor(context, R.color.white);
        int inactiveColor = ContextCompat.getColor(context, R.color.text_secondary);

        cardTabUrl.setCardBackgroundColor(isUrlTab ? accentColor : Color.TRANSPARENT);
        tvTabUrl.setTextColor(isUrlTab ? whiteColor : inactiveColor);
        tvTabUrl.setTypeface(tvTabUrl.getTypeface(), isUrlTab ? Typeface.BOLD : Typeface.NORMAL);

        cardTabFile.setCardBackgroundColor(isUrlTab ? Color.TRANSPARENT : accentColor);
        tvTabFile.setTextColor(isUrlTab ? inactiveColor : whiteColor);
        tvTabFile.setTypeface(tvTabFile.getTypeface(), isUrlTab ? Typeface.NORMAL : Typeface.BOLD);

        llUrlContainer.setVisibility(isUrlTab ? View.VISIBLE : View.GONE);
        llFileStub.setVisibility(isUrlTab ? View.GONE : View.VISIBLE);
    }

    private void setupInputState() {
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
                Toast.makeText(context, R.string.import_clipboard_empty, Toast.LENGTH_SHORT).show();
            }
        });

        btnLoad.setOnClickListener(v -> startFetch());
    }

    private void highlightPasteIfClipboardHasUrl() {
        String clipText = readClipboardText();
        if (clipText != null && clipText.contains("getGachaLog")) {
            int accentColor = ContextCompat.getColor(context, R.color.accent);
            int whiteColor = ContextCompat.getColor(context, R.color.white);
            btnPaste.setBackgroundTintList(ColorStateList.valueOf(accentColor));
            btnPaste.setStrokeColor(ColorStateList.valueOf(accentColor));
            btnPaste.setTextColor(whiteColor);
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
        CharSequence text = clip.getItemAt(0).coerceToText(context);
        return text != null ? text.toString() : null;
    }

    private void updateDetectedGameBadge(@NonNull String rawInput) {
        if (rawInput.trim().isEmpty()) {
            cardDetectedGame.setVisibility(View.GONE);
            return;
        }
        try {
            GachaLogApiClient.ParsedGachaUrl parsed = apiClient.parseAndValidateUrl(rawInput);
            GameType detected = parsed.getGameType();
            parsed.clear();
            tvDetectedGame.setText(context.getString(R.string.import_detected_game, context.getString(detected.getNameResId())));
            cardDetectedGame.setVisibility(View.VISIBLE);
        } catch (GachaLogApiClient.ApiException ignored) {
            cardDetectedGame.setVisibility(View.GONE);
        }
    }

    private void setupHowToSection() {
        llHowToToggle.setOnClickListener(v -> {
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
        isHowToPhoneSelected = phoneTab;
        int accentColor = ContextCompat.getColor(context, R.color.accent);
        int whiteColor = ContextCompat.getColor(context, R.color.white);
        int inactiveColor = ContextCompat.getColor(context, R.color.text_secondary);

        cardHowToPhone.setCardBackgroundColor(isHowToPhoneSelected ? accentColor : Color.TRANSPARENT);
        tvHowToPhone.setTextColor(isHowToPhoneSelected ? whiteColor : inactiveColor);
        tvHowToPhone.setTypeface(tvHowToPhone.getTypeface(), isHowToPhoneSelected ? Typeface.BOLD : Typeface.NORMAL);

        cardHowToPc.setCardBackgroundColor(isHowToPhoneSelected ? Color.TRANSPARENT : accentColor);
        tvHowToPc.setTextColor(isHowToPhoneSelected ? inactiveColor : whiteColor);
        tvHowToPc.setTypeface(tvHowToPc.getTypeface(), isHowToPhoneSelected ? Typeface.NORMAL : Typeface.BOLD);

        tvHowToSteps.setText(isHowToPhoneSelected
                ? R.string.import_howto_phone_steps
                : R.string.import_howto_pc_steps);
    }

    private void setupProgressState() {
        btnCancel.setOnClickListener(v -> {
            if (activeCancellation != null) {
                activeCancellation.set(true);
            }
            showState(State.INPUT);
        });
    }

    private void setupPreviewState() {
        btnPreviewBack.setOnClickListener(v -> {
            fetchedPulls = Collections.emptyList();
            fetchedUid = null;
            showState(State.INPUT);
        });

        btnCommit.setOnClickListener(v -> commitImport());
    }

    private void startFetch() {
        Editable editable = etImportUrl.getText();
        String rawInput = editable != null ? editable.toString() : "";
        GachaLogApiClient.ParsedGachaUrl validated;
        try {
            validated = apiClient.parseAndValidateUrl(rawInput);
        } catch (GachaLogApiClient.ApiException e) {
            showInputError(e.getMessage());
            return;
        }
        GameType targetGame = validated.getGameType();
        validated.clear();

        showState(State.PROGRESS);
        tvProgressBanner.setText(context.getString(R.string.import_progress_starting, context.getString(targetGame.getNameResId())));
        tvProgressCount.setText(context.getString(R.string.import_progress_count, 1, 0));

        final AtomicBoolean cancellation = new AtomicBoolean(false);
        this.activeCancellation = cancellation;

        NetworkExecutor.execute(() -> {
            try {
                GachaLogApiClient.FetchResult result = apiClient.fetchHistory(
                        rawInput,
                        cancellation,
                        (bannerType, page, totalFetched) -> NetworkExecutor.postToMain(() -> {
                            if (dialog == null || !dialog.isShowing() || cancellation.get()) {
                                return;
                            }
                            String bannerLabel = targetGame.getBannerLabel(context, bannerType.getDbKey());
                            tvProgressBanner.setText(context.getString(R.string.import_progress_banner, bannerLabel));
                            tvProgressCount.setText(context.getString(R.string.import_progress_count, page, totalFetched));
                        })
                );

                if (cancellation.get()) {
                    return;
                }

                WishMergeEngine engine = new WishMergeEngine(context);
                WishMergeEngine.ImportPreview preview = engine.preview(result.getGameType(), result.getPulls());

                NetworkExecutor.postToMain(() -> {
                    if (dialog == null || !dialog.isShowing() || cancellation.get()) {
                        return;
                    }
                    fetchedGameType = result.getGameType();
                    fetchedUid = result.getUid();
                    fetchedPulls = result.getPulls();
                    renderPreview(preview);
                    showState(State.PREVIEW);
                });
            } catch (GachaLogApiClient.ApiException e) {
                if (e.getErrorCode() == GachaLogApiClient.ErrorCode.CANCELLED || cancellation.get()) {
                    return;
                }
                NetworkExecutor.postToMain(() -> {
                    if (dialog == null || !dialog.isShowing()) {
                        return;
                    }
                    showState(State.INPUT);
                    showInputError(e.getMessage());
                });
            } catch (Exception e) {
                if (cancellation.get()) {
                    return;
                }
                NetworkExecutor.postToMain(() -> {
                    if (dialog == null || !dialog.isShowing()) {
                        return;
                    }
                    showState(State.INPUT);
                    showInputError(context.getString(R.string.import_error_network));
                });
            }
        });
    }

    private void renderPreview(@NonNull WishMergeEngine.ImportPreview preview) {
        String gameName = context.getString(fetchedGameType.getNameResId());
        if (fetchedUid != null && !fetchedUid.isEmpty()) {
            tvPreviewGameUid.setText(context.getString(R.string.import_preview_game_uid, gameName, fetchedUid));
        } else {
            tvPreviewGameUid.setText(gameName);
        }

        tvPreviewTotalVal.setText(String.valueOf(preview.getTotalInSource()));
        tvPreviewNewVal.setText(String.valueOf(preview.getNewUniqueCount()));
        tvPreviewDuplicatesVal.setText(String.valueOf(preview.getDuplicateCount()));

        int overlap = preview.getOverlappingManualCount();
        int newCount = preview.getNewUniqueCount();
        cbReplaceOverlap.setOnCheckedChangeListener(null);
        tvOverlapWarning.setVisibility(View.GONE);
        if (overlap > 0) {
            cbReplaceOverlap.setVisibility(View.VISIBLE);
            cbReplaceOverlap.setChecked(false);
            cbReplaceOverlap.setText(context.getString(R.string.import_preview_replace_overlap, overlap));
            cbReplaceOverlap.setOnCheckedChangeListener((buttonView, isChecked) -> {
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

        boolean canCommit = preview.getNewUniqueCount() > 0;
        btnCommit.setEnabled(canCommit);
        btnCommit.setAlpha(canCommit ? 1f : 0.45f);
    }

    private void commitImport() {
        if (fetchedGameType == null || fetchedPulls == null || fetchedPulls.isEmpty()) {
            dialog.dismiss();
            return;
        }
        final GameType gameToCommit = fetchedGameType;
        final List<WishMergeEngine.ImportedPull> pullsToCommit = fetchedPulls;
        final boolean replaceOverlap = cbReplaceOverlap.getVisibility() == View.VISIBLE && cbReplaceOverlap.isChecked();

        btnCommit.setEnabled(false);
        btnCommit.setAlpha(0.45f);
        btnPreviewBack.setEnabled(false);

        AppDatabase.getExecutor().execute(() -> {
            WishMergeEngine engine = new WishMergeEngine(context);
            WishMergeEngine.ImportResult result = engine.commit(gameToCommit, pullsToCommit, replaceOverlap);
            AppDatabase.postToMain(() -> {
                if (viewModel.getCurrentGameType() != gameToCommit) {
                    viewModel.setGameType(gameToCommit);
                } else {
                    viewModel.refreshData();
                }
                Toast.makeText(
                        context,
                        context.getString(R.string.import_success_toast, result.getAddedCount()),
                        Toast.LENGTH_LONG
                ).show();
                fetchedPulls = Collections.emptyList();
                fetchedUid = null;
                clearSensitiveUrlInput();
                if (dialog != null && dialog.isShowing()) {
                    dialog.dismiss();
                }
            });
        });
    }

    private void showInputError(@Nullable String message) {
        if (message == null || message.trim().isEmpty()) {
            tvImportError.setVisibility(View.GONE);
            return;
        }
        tvImportError.setText(message);
        tvImportError.setVisibility(View.VISIBLE);
    }

    private void clearSensitiveUrlInput() {
        if (etImportUrl != null && etImportUrl.getText() != null && etImportUrl.getText().length() > 0) {
            etImportUrl.setText("");
        }
    }

    private enum State {
        INPUT,
        PROGRESS,
        PREVIEW
    }

    private void showState(@NonNull State state) {
        llStateInput.setVisibility(state == State.INPUT ? View.VISIBLE : View.GONE);
        llStateProgress.setVisibility(state == State.PROGRESS ? View.VISIBLE : View.GONE);
        llStatePreview.setVisibility(state == State.PREVIEW ? View.VISIBLE : View.GONE);
    }
}
