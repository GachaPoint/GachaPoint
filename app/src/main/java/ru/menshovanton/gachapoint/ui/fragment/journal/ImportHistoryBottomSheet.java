package ru.menshovanton.gachapoint.ui.fragment.journal;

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
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.transition.AutoTransition;
import androidx.transition.TransitionManager;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.checkbox.MaterialCheckBox;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.data.db.AppDatabase;
import ru.menshovanton.gachapoint.data.db.entities.PullEntity;
import ru.menshovanton.gachapoint.data.local.NetworkExecutor;
import ru.menshovanton.gachapoint.data.network.GachaLogApiClient;
import ru.menshovanton.gachapoint.data.repository.UigfSrgfExporter;
import ru.menshovanton.gachapoint.data.repository.UigfSrgfParser;
import ru.menshovanton.gachapoint.data.repository.WishMergeEngine;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.models.Pull;
import ru.menshovanton.gachapoint.ui.common.UiMessageHelper;

public class ImportHistoryBottomSheet {

    public interface FilePickerHost {
        void launchOpenJsonDocument();
        void launchCreateJsonDocument(@NonNull String suggestedFileName);
        void onShowMessage(@NonNull String message);
    }

    private static final String KNOWLEDGE_BASE_URL = "https://gachapoint.github.io/kb/import-and-export";
    private static final long TRANSITION_DURATION_MS = 200L;

    private final Context context;
    private final JournalViewModel viewModel;
    private final GachaLogApiClient apiClient;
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
    private View llFileContainer;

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
    private MaterialCheckBox cbReplaceOverlap;
    private TextView tvOverlapWarning;
    private MaterialButton btnPreviewBack;
    private MaterialButton btnCommit;

    private AtomicBoolean activeCancellation;
    private int requestToken = 0;
    private GameType fetchedGameType;
    private String fetchedUid;
    private List<WishMergeEngine.ImportedPull> fetchedPulls = Collections.emptyList();
    private boolean isHowToExpanded = false;
    private boolean isHowToPhoneSelected = true;
    private boolean isPreviewFromFile = false;

    private ImportHistoryBottomSheet(@NonNull Context context,
                                     @NonNull JournalViewModel viewModel,
                                     @Nullable FilePickerHost filePickerHost,
                                     @Nullable Runnable onDismissCallback) {
        this.context = context;
        this.viewModel = viewModel;
        this.apiClient = new GachaLogApiClient(context);
        this.filePickerHost = filePickerHost;
        this.onDismissCallback = onDismissCallback;
    }

    public static ImportHistoryBottomSheet show(@NonNull Context context,
                                                @NonNull JournalViewModel viewModel,
                                                @Nullable FilePickerHost filePickerHost,
                                                @Nullable Runnable onDismissCallback) {
        ImportHistoryBottomSheet sheet = new ImportHistoryBottomSheet(context, viewModel, filePickerHost, onDismissCallback);
        sheet.showInternal();
        return sheet;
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
            cancelPendingOperations();
            clearSensitiveUrlInput();
            clearPreviewData();
            if (onDismissCallback != null) {
                onDismissCallback.run();
            }
        });

        bindViews();
        setupModeTabs();
        setupInputState();
        setupFileTab();
        setupHowToSection();
        setupProgressState();
        setupPreviewState();
        highlightPasteIfClipboardHasText();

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
        llFileContainer = dialogView.findViewById(R.id.ll_import_file_container);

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

        tvFileImportError = dialogView.findViewById(R.id.tv_file_import_error);
        btnFileImportPick = dialogView.findViewById(R.id.btn_file_import_pick);
        tvFileExportDesc = dialogView.findViewById(R.id.tv_file_export_desc);
        btnFileExportJson = dialogView.findViewById(R.id.btn_file_export_json);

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
        cardTabUrl.setOnClickListener(v -> selectModeTab(true, true));
        cardTabFile.setOnClickListener(v -> selectModeTab(false, true));
        selectModeTab(true, false);
    }

    private void selectModeTab(boolean isUrlTab, boolean animate) {
        if (animate) {
            animateTransition();
        }
        cancelPendingOperations();
        clearPreviewData();
        tvImportError.setVisibility(View.GONE);
        tvFileImportError.setVisibility(View.GONE);
        btnFileImportPick.setEnabled(true);
        btnFileExportJson.setEnabled(UigfSrgfExporter.isExportSupported(viewModel.getCurrentGameType()));
        showStateInternal(State.INPUT);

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
        llFileContainer.setVisibility(isUrlTab ? View.GONE : View.VISIBLE);
    }

    private void setupFileTab() {
        GameType currentGame = viewModel.getCurrentGameType();
        if (UigfSrgfExporter.isExportSupported(currentGame)) {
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
            if (!UigfSrgfExporter.isExportSupported(currentGame) || filePickerHost == null) {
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
        tvFileImportError.setVisibility(View.GONE);
        btnFileImportPick.setEnabled(false);
        final GameType preferredGame = viewModel.getCurrentGameType();
        final int token = ++requestToken;

        AppDatabase.getExecutor().execute(() -> {
            try {
                String jsonContent = readTextFromUri(uri);
                UigfSrgfParser parser = new UigfSrgfParser(context);
                UigfSrgfParser.ParseResult parsed = parser.parse(jsonContent, preferredGame);
                WishMergeEngine engine = new WishMergeEngine(context);
                WishMergeEngine.ImportPreview preview = engine.preview(parsed.getGameType(), parsed.getPulls());

                AppDatabase.postToMain(() -> {
                    btnFileImportPick.setEnabled(true);
                    if (dialog == null || !dialog.isShowing() || token != requestToken) {
                        return;
                    }
                    animateTransition();
                    isPreviewFromFile = true;
                    fetchedGameType = parsed.getGameType();
                    fetchedUid = parsed.getUid();
                    fetchedPulls = parsed.getPulls();
                    renderPreview(preview);
                    llFileContainer.setVisibility(View.GONE);
                    llUrlContainer.setVisibility(View.VISIBLE);
                    showStateInternal(State.PREVIEW);
                });
            } catch (UigfSrgfParser.ParseException e) {
                AppDatabase.postToMain(() -> {
                    btnFileImportPick.setEnabled(true);
                    if (dialog == null || !dialog.isShowing() || token != requestToken) {
                        return;
                    }
                    String msg = e.getMessage();
                    if (msg != null) {
                        tvFileImportError.setText(msg);
                        tvFileImportError.setVisibility(View.VISIBLE);
                        showSheetSnackbar(msg);
                    }
                });
            } catch (Exception e) {
                AppDatabase.postToMain(() -> {
                    btnFileImportPick.setEnabled(true);
                    if (dialog == null || !dialog.isShowing() || token != requestToken) {
                        return;
                    }
                    tvFileImportError.setText(R.string.import_file_error_read);
                    tvFileImportError.setVisibility(View.VISIBLE);
                    showSheetSnackbar(context.getString(R.string.import_file_error_read));
                });
            }
        });
    }

    public void onExportFileSelected(@NonNull Uri uri) {
        if (dialog == null || !dialog.isShowing()) {
            return;
        }
        final GameType gameType = viewModel.getCurrentGameType();
        if (!UigfSrgfExporter.isExportSupported(gameType)) {
            return;
        }
        btnFileExportJson.setEnabled(false);
        final int token = ++requestToken;

        AppDatabase.getExecutor().execute(() -> {
            try {
                List<PullEntity> entities = AppDatabase.getInstance(context).pullDao().getAllPullsForGame(gameType.getCode());
                List<Pull> pulls = new ArrayList<>(entities.size());
                for (PullEntity entity : entities) {
                    pulls.add(entity.toWishModel());
                }
                UigfSrgfExporter exporter = new UigfSrgfExporter();
                String json = exporter.exportToJson(gameType, pulls, context);

                try (OutputStream os = context.getContentResolver().openOutputStream(uri)) {
                    if (os == null) {
                        throw new IllegalStateException("Cannot open output stream");
                    }
                    os.write(json.getBytes(StandardCharsets.UTF_8));
                    os.flush();
                }

                AppDatabase.postToMain(() -> {
                    btnFileExportJson.setEnabled(true);
                    if (token != requestToken) {
                        return;
                    }
                    String successMsg = context.getString(R.string.export_file_success_toast, pulls.size());
                    if (dialog != null && dialog.isShowing()) {
                        dialog.dismiss();
                    }
                    if (filePickerHost != null) {
                        filePickerHost.onShowMessage(successMsg);
                    }
                });
            } catch (Exception e) {
                AppDatabase.postToMain(() -> {
                    btnFileExportJson.setEnabled(true);
                    if (dialog != null && dialog.isShowing() && token == requestToken) {
                        showSheetSnackbar(context.getString(R.string.export_file_error_write));
                    }
                });
            }
        });
    }

    @NonNull
    private String readTextFromUri(@NonNull Uri uri) throws Exception {
        try (InputStream is = context.getContentResolver().openInputStream(uri)) {
            if (is == null) {
                throw new IllegalStateException("Cannot open input stream");
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
            return sb.toString();
        }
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
                showSheetSnackbar(context.getString(R.string.import_clipboard_empty));
            }
        });

        btnLoad.setOnClickListener(v -> startFetch());
    }

    private void highlightPasteIfClipboardHasText() {
        ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null || !clipboard.hasPrimaryClip()) {
            return;
        }
        ClipDescription description = clipboard.getPrimaryClipDescription();
        if (description != null && (description.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN)
                || description.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML))) {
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
            cancelPendingOperations();
            showState(State.INPUT);
        });
    }

    private void setupPreviewState() {
        btnPreviewBack.setOnClickListener(v -> {
            boolean returnToFileTab = isPreviewFromFile;
            if (returnToFileTab) {
                selectModeTab(false, true);
            } else {
                clearPreviewData();
                showState(State.INPUT);
            }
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

        cancelPendingOperations();
        final AtomicBoolean cancellation = new AtomicBoolean(false);
        this.activeCancellation = cancellation;
        final int token = ++requestToken;

        NetworkExecutor.execute(() -> {
            try {
                GachaLogApiClient.FetchResult result = apiClient.fetchHistory(
                        rawInput,
                        cancellation,
                        (bannerType, page, totalFetched) -> NetworkExecutor.postToMain(() -> {
                            if (dialog == null || !dialog.isShowing() || cancellation.get() || token != requestToken) {
                                return;
                            }
                            String bannerLabel = targetGame.getBannerLabel(context, bannerType.getDbKey());
                            tvProgressBanner.setText(context.getString(R.string.import_progress_banner, bannerLabel));
                            tvProgressCount.setText(context.getString(R.string.import_progress_count, page, totalFetched));
                        })
                );

                if (cancellation.get() || token != requestToken) {
                    return;
                }

                WishMergeEngine engine = new WishMergeEngine(context);
                WishMergeEngine.ImportPreview preview = engine.preview(result.getGameType(), result.getPulls());

                NetworkExecutor.postToMain(() -> {
                    if (dialog == null || !dialog.isShowing() || cancellation.get() || token != requestToken) {
                        return;
                    }
                    isPreviewFromFile = false;
                    fetchedGameType = result.getGameType();
                    fetchedUid = result.getUid();
                    fetchedPulls = result.getPulls();
                    renderPreview(preview);
                    showState(State.PREVIEW);
                });
            } catch (GachaLogApiClient.ApiException e) {
                if (e.getErrorCode() == GachaLogApiClient.ErrorCode.CANCELLED || cancellation.get() || token != requestToken) {
                    return;
                }
                NetworkExecutor.postToMain(() -> {
                    if (dialog == null || !dialog.isShowing() || token != requestToken) {
                        return;
                    }
                    showState(State.INPUT);
                    showInputError(e.getMessage());
                });
            } catch (Exception e) {
                if (cancellation.get() || token != requestToken) {
                    return;
                }
                NetworkExecutor.postToMain(() -> {
                    if (dialog == null || !dialog.isShowing() || token != requestToken) {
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
                String successMsg = context.getString(R.string.import_success_toast, result.getAddedCount());
                clearPreviewData();
                clearSensitiveUrlInput();
                if (dialog != null && dialog.isShowing()) {
                    dialog.dismiss();
                }
                if (filePickerHost != null) {
                    filePickerHost.onShowMessage(successMsg);
                }
            });
        });
    }

    private void cancelPendingOperations() {
        requestToken++;
        if (activeCancellation != null) {
            activeCancellation.set(true);
            activeCancellation = null;
        }
    }

    private void clearPreviewData() {
        isPreviewFromFile = false;
        fetchedPulls = Collections.emptyList();
        fetchedUid = null;
        fetchedGameType = null;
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
        animateTransition();
        showStateInternal(state);
    }

    private void showStateInternal(@NonNull State state) {
        llStateInput.setVisibility(state == State.INPUT ? View.VISIBLE : View.GONE);
        llStateProgress.setVisibility(state == State.PROGRESS ? View.VISIBLE : View.GONE);
        llStatePreview.setVisibility(state == State.PREVIEW ? View.VISIBLE : View.GONE);
    }
}
