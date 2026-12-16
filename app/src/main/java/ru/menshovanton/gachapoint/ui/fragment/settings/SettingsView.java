package ru.menshovanton.gachapoint.ui.fragment.settings;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.NumberPicker;
import android.widget.RadioButton;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.core.os.LocaleListCompat;
import androidx.core.widget.CompoundButtonCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.transition.ChangeBounds;
import androidx.transition.Fade;
import androidx.transition.TransitionManager;
import androidx.transition.TransitionSet;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.data.local.AppLogger;
import ru.menshovanton.gachapoint.ui.common.UiMessageHelper;
import ru.menshovanton.gachapoint.ui.fragment.home.HomeWidgetsSheetDialog;
import ru.menshovanton.gachapoint.ui.main.GamesConfigBottomSheetDialog;
import ru.menshovanton.gachapoint.ui.main.MainActivityView;
import ru.menshovanton.gachapoint.ui.onboarding.OnboardingActivity;

public class SettingsView extends Fragment {

    private interface OnSystemOptionChangedListener {
        void onFollowSystem();
        void onOptionSelected(int optionIndex);
    }

    private interface OnToggleChangedListener {
        void onChanged(boolean isChecked);
    }

    private View rowGamesConfig;
    private TextView tvGamesConfigDesc;
    private View rowHomeWidgets;
    private View rowPityGoal;
    private TextView tvPityGoalDesc;
    private View rowThemeSelector;
    private Chip chipThemeValue;
    private View rowLangSelector;
    private Chip chipLangValue;
    private View rowVibro;
    private MaterialSwitch vibrationSwitch;
    private View rowOnboarding;

    private ViewGroup notificationCardContainer;
    private View cardNotifPermissionWarning;
    private View dividerPermWarning;
    private View rowNotificationsMaster;
    private MaterialSwitch notificationsSwitch;
    private View dividerSelectTime;
    private View rowSelectTime;
    private Chip timeChip;
    private View dividerNotifTypes;
    private View rowNotifTypes;
    private TextView tvNotifTypesDesc;

    private View rowExportDatabase;
    private View rowImportDatabase;
    private View rowClearCache;
    private Chip chipCacheSize;
    private View rowResetData;
    private ImageButton back;

    private MainActivityView mainActivityView;
    private SettingsViewModel viewModel;

    private int currentThemeIndex = 0;
    private int currentLangIndex = 0;

    private final ActivityResultLauncher<String> exportDbLauncher =
            registerForActivityResult(new ActivityResultContracts.CreateDocument("*/*"), uri -> {
                if (uri != null && viewModel != null) {
                    viewModel.writeDatabaseToUri(uri);
                }
            });

    private final ActivityResultLauncher<String[]> filePickerLauncher = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri != null) {
                    showQuestionDialog(requireContext(), uri);
                }
            }
    );

    public SettingsView() {}

    public static SettingsView newInstance() {
        return new SettingsView();
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mainActivityView = (MainActivityView) getActivity();
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_settings, container, false);

        mainActivityView = (MainActivityView) getActivity();
        back = view.findViewById(R.id.btn_back);

        rowGamesConfig = view.findViewById(R.id.row_games_config);
        tvGamesConfigDesc = view.findViewById(R.id.tv_games_config_desc);
        rowHomeWidgets = view.findViewById(R.id.row_home_widgets);
        rowPityGoal = view.findViewById(R.id.row_pity_goal);
        tvPityGoalDesc = view.findViewById(R.id.tv_pity_goal_desc);
        rowThemeSelector = view.findViewById(R.id.row_theme_selector);
        chipThemeValue = view.findViewById(R.id.chip_theme_value);
        rowLangSelector = view.findViewById(R.id.row_lang_selector);
        chipLangValue = view.findViewById(R.id.chip_lang_value);
        rowVibro = view.findViewById(R.id.row_vibro);
        vibrationSwitch = view.findViewById(R.id.sm_vibro_switch);
        rowOnboarding = view.findViewById(R.id.row_onboarding);

        notificationCardContainer = view.findViewById(R.id.mcv_notification_settings);
        cardNotifPermissionWarning = view.findViewById(R.id.card_notif_permission_warning);
        dividerPermWarning = view.findViewById(R.id.divider_perm_warning);
        rowNotificationsMaster = view.findViewById(R.id.row_notifications_master);
        notificationsSwitch = view.findViewById(R.id.sm_notification_switch);
        dividerSelectTime = view.findViewById(R.id.divider_select_time);
        rowSelectTime = view.findViewById(R.id.row_select_time);
        timeChip = view.findViewById(R.id.btn_time_chip);
        dividerNotifTypes = view.findViewById(R.id.divider_notif_types);
        rowNotifTypes = view.findViewById(R.id.row_notif_types);
        tvNotifTypesDesc = view.findViewById(R.id.tv_notif_types_desc);

        rowExportDatabase = view.findViewById(R.id.row_export_database);
        rowImportDatabase = view.findViewById(R.id.row_import_database);
        rowClearCache = view.findViewById(R.id.row_clear_cache);
        chipCacheSize = view.findViewById(R.id.chip_cache_size);
        rowResetData = view.findViewById(R.id.row_reset_data);

        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(SettingsViewModel.class);

        setupListeners();
        observeViewModel();
    }

    @Override
    public void onResume() {
        super.onResume();
        updateNotificationControlsState(false);
    }

    @Override
    public void onDestroyView() {
        rowGamesConfig = null;
        tvGamesConfigDesc = null;
        rowHomeWidgets = null;
        rowPityGoal = null;
        tvPityGoalDesc = null;
        rowThemeSelector = null;
        chipThemeValue = null;
        rowLangSelector = null;
        chipLangValue = null;
        rowVibro = null;
        vibrationSwitch = null;
        rowOnboarding = null;

        notificationCardContainer = null;
        cardNotifPermissionWarning = null;
        dividerPermWarning = null;
        rowNotificationsMaster = null;
        notificationsSwitch = null;
        dividerSelectTime = null;
        rowSelectTime = null;
        timeChip = null;
        dividerNotifTypes = null;
        rowNotifTypes = null;
        tvNotifTypesDesc = null;

        rowExportDatabase = null;
        rowImportDatabase = null;
        rowClearCache = null;
        chipCacheSize = null;
        rowResetData = null;
        back = null;
        mainActivityView = null;
        super.onDestroyView();
    }

    private void setupListeners() {
        back.setOnClickListener(view -> viewModel.onBackToMenuClicked());

        rowGamesConfig.setOnClickListener(v ->
                GamesConfigBottomSheetDialog.show(requireContext(), () -> {
                    if (mainActivityView != null) {
                        mainActivityView.refreshGamesConfig();
                    }
                    viewModel.refreshDefaultGame();
                }));

        rowHomeWidgets.setOnClickListener(v ->
                HomeWidgetsSheetDialog.show(requireContext(), null));

        rowPityGoal.setOnClickListener(v -> showPityGoalDialog());

        View.OnClickListener themeClickListener = v -> showThemePickerSheet();
        rowThemeSelector.setOnClickListener(themeClickListener);
        chipThemeValue.setOnClickListener(themeClickListener);

        View.OnClickListener langClickListener = v -> showLanguagePickerSheet();
        rowLangSelector.setOnClickListener(langClickListener);
        chipLangValue.setOnClickListener(langClickListener);

        vibrationSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (buttonView.isPressed()) {
                viewModel.onVibrationModeChanged(isChecked);
            }
        });
        rowVibro.setOnClickListener(v -> {
            if (vibrationSwitch.isEnabled()) {
                vibrationSwitch.toggle();
                viewModel.onVibrationModeChanged(vibrationSwitch.isChecked());
            }
        });

        rowOnboarding.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), OnboardingActivity.class);
            intent.putExtra(OnboardingActivity.EXTRA_FROM_SETTINGS, true);
            startActivity(intent);
        });

        cardNotifPermissionWarning.setOnClickListener(v -> {
            try {
                Intent intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                intent.putExtra(Settings.EXTRA_APP_PACKAGE, requireContext().getPackageName());
                startActivity(intent);
            } catch (Exception e) {
                AppLogger.e("SettingsView", "Could not open system notification settings", e);
            }
        });

        notificationsSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (buttonView.isPressed()) {
                viewModel.onNotificationsChanged(isChecked);
                updateNotificationControlsState(true);
            }
        });
        rowNotificationsMaster.setOnClickListener(v -> {
            if (notificationsSwitch.isEnabled()) {
                notificationsSwitch.toggle();
                viewModel.onNotificationsChanged(notificationsSwitch.isChecked());
                updateNotificationControlsState(true);
            }
        });

        View.OnClickListener timeClickListener = v -> showTimePicker();
        timeChip.setOnClickListener(timeClickListener);
        rowSelectTime.setOnClickListener(timeClickListener);

        rowNotifTypes.setOnClickListener(v -> showNotificationTypesSheet());

        rowExportDatabase.setOnClickListener(v -> viewModel.onExportDatabaseClicked());
        rowImportDatabase.setOnClickListener(v -> viewModel.onImportDatabaseClicked());
        rowClearCache.setOnClickListener(v -> showClearCacheDialog());
        rowResetData.setOnClickListener(v -> showResetDataDialog());
    }

    private void observeViewModel() {
        viewModel.getDefaultGame().observe(getViewLifecycleOwner(), gameType -> {
            if (gameType != null && tvGamesConfigDesc != null) {
                tvGamesConfigDesc.setText(getString(
                        R.string.settings_games_default_prefix,
                        getString(gameType.getNameResId())
                ));
            }
        });

        viewModel.getPityGoalMode().observe(getViewLifecycleOwner(), unused -> updatePityGoalDisplay());
        viewModel.getCustomCharPityGoal().observe(getViewLifecycleOwner(), unused -> updatePityGoalDisplay());
        viewModel.getCustomWeaponPityGoal().observe(getViewLifecycleOwner(), unused -> updatePityGoalDisplay());

        viewModel.getSelectedTheme().observe(getViewLifecycleOwner(), mode -> {
            if (mode == null) return;
            int[] themeRes = {R.string.theme_default, R.string.theme_day, R.string.theme_night};
            if (mode == AppCompatDelegate.MODE_NIGHT_NO) {
                currentThemeIndex = 1;
            } else if (mode == AppCompatDelegate.MODE_NIGHT_YES) {
                currentThemeIndex = 2;
            } else {
                currentThemeIndex = 0;
            }
            if (chipThemeValue != null) {
                chipThemeValue.setText(themeRes[currentThemeIndex]);
            }
        });

        viewModel.getSelectedLanguage().observe(getViewLifecycleOwner(), langCode -> {
            if (langCode == null) return;
            int[] langRes = {R.string.lang_default, R.string.lang_eng, R.string.lang_ru};
            switch (langCode) {
                case "en":
                    currentLangIndex = 1;
                    break;
                case "ru":
                    currentLangIndex = 2;
                    break;
                case "sys":
                default:
                    currentLangIndex = 0;
                    break;
            }
            if (chipLangValue != null) {
                chipLangValue.setText(langRes[currentLangIndex]);
            }
        });

        viewModel.getVibrationMode().observe(getViewLifecycleOwner(), mode -> {
            if (mode != null && vibrationSwitch != null) {
                vibrationSwitch.setChecked(mode);
            }
        });

        viewModel.getNotificationsEnabled().observe(getViewLifecycleOwner(), enabled -> {
            if (enabled != null && notificationsSwitch != null) {
                notificationsSwitch.setChecked(enabled);
                updateNotificationControlsState(false);
            }
        });

        viewModel.getNotifySubscriptions().observe(getViewLifecycleOwner(), unused -> updateNotifTypesSummary());
        viewModel.getNotifyDailies().observe(getViewLifecycleOwner(), unused -> updateNotifTypesSummary());
        viewModel.getNotifyPromocodes().observe(getViewLifecycleOwner(), unused -> updateNotifTypesSummary());
        viewModel.getNotifyBanners().observe(getViewLifecycleOwner(), unused -> updateNotifTypesSummary());

        viewModel.getAlarmHour().observe(getViewLifecycleOwner(), hour -> updateAlarmTimeDisplay());
        viewModel.getAlarmMinute().observe(getViewLifecycleOwner(), minute -> updateAlarmTimeDisplay());

        viewModel.getNavigateToMenuEvent().observe(getViewLifecycleOwner(), unused ->
                NavHostFragment.findNavController(this).popBackStack());

        viewModel.getExportDbEvent().observe(getViewLifecycleOwner(), unused ->
                exportDbLauncher.launch(viewModel.getExportDatabaseFileName()));

        viewModel.getImportDbEvent().observe(getViewLifecycleOwner(), unused ->
                filePickerLauncher.launch(new String[]{"*/*"}));

        viewModel.getRestartAppEvent().observe(getViewLifecycleOwner(), unused -> {
            if (mainActivityView != null) {
                mainActivityView.restartApp();
            }
        });

        viewModel.getImportErrorEvent().observe(getViewLifecycleOwner(), errorMessage -> {
            if (errorMessage != null && getContext() != null) {
                new MaterialAlertDialogBuilder(requireContext(), R.style.Dialog_GachaPoint_AlertDialog)
                        .setTitle(getString(R.string.db_import_failed))
                        .setMessage(errorMessage)
                        .setPositiveButton(getString(R.string.ok_button), (dialog, which) -> dialog.dismiss())
                        .show();
            }
        });

        viewModel.getToastMessageEvent().observe(getViewLifecycleOwner(), resId -> {
            if (resId != null) {
                UiMessageHelper.show(this, resId);
            }
        });

        viewModel.getCacheSizeText().observe(getViewLifecycleOwner(), sizeText -> {
            if (chipCacheSize != null && sizeText != null) {
                chipCacheSize.setText(sizeText);
            }
        });
    }

    private void updateNotificationControlsState(boolean animate) {
        if (getContext() == null) return;
        boolean systemEnabled = NotificationManagerCompat.from(requireContext()).areNotificationsEnabled();
        boolean appEnabled = Boolean.TRUE.equals(viewModel.getNotificationsEnabled().getValue());

        if (cardNotifPermissionWarning != null) {
            cardNotifPermissionWarning.setVisibility(systemEnabled ? View.GONE : View.VISIBLE);
        }
        if (dividerPermWarning != null) {
            dividerPermWarning.setVisibility(systemEnabled ? View.GONE : View.VISIBLE);
        }

        if (notificationsSwitch != null) {
            notificationsSwitch.setEnabled(systemEnabled);
            notificationsSwitch.setAlpha(systemEnabled ? 1.0f : 0.4f);
        }
        if (rowNotificationsMaster != null) {
            rowNotificationsMaster.setEnabled(systemEnabled);
            rowNotificationsMaster.setAlpha(systemEnabled ? 1.0f : 0.4f);
        }

        int targetVisibility = appEnabled ? View.VISIBLE : View.GONE;
        if (animate && notificationCardContainer != null && rowSelectTime != null
                && rowSelectTime.getVisibility() != targetVisibility) {
            TransitionSet transition = new TransitionSet()
                    .addTransition(new ChangeBounds())
                    .addTransition(new Fade())
                    .setDuration(200);
            TransitionManager.beginDelayedTransition(notificationCardContainer, transition);
        }

        if (dividerSelectTime != null) {
            dividerSelectTime.setVisibility(targetVisibility);
        }
        if (rowSelectTime != null) {
            rowSelectTime.setVisibility(targetVisibility);
            rowSelectTime.setEnabled(systemEnabled);
            rowSelectTime.setAlpha(systemEnabled ? 1.0f : 0.4f);
        }
        if (timeChip != null) {
            timeChip.setEnabled(systemEnabled);
        }
        if (dividerNotifTypes != null) {
            dividerNotifTypes.setVisibility(targetVisibility);
        }
        if (rowNotifTypes != null) {
            rowNotifTypes.setVisibility(targetVisibility);
            rowNotifTypes.setEnabled(systemEnabled);
            rowNotifTypes.setAlpha(systemEnabled ? 1.0f : 0.4f);
        }
    }

    private void updateNotifTypesSummary() {
        if (tvNotifTypesDesc == null || getContext() == null) return;
        List<String> active = new ArrayList<>();
        if (Boolean.TRUE.equals(viewModel.getNotifySubscriptions().getValue())) {
            active.add(getString(R.string.settings_notif_type_short_subs));
        }
        if (Boolean.TRUE.equals(viewModel.getNotifyDailies().getValue())) {
            active.add(getString(R.string.settings_notif_type_short_dailies));
        }
        if (Boolean.TRUE.equals(viewModel.getNotifyPromocodes().getValue())) {
            active.add(getString(R.string.settings_notif_type_short_promos));
        }
        if (Boolean.TRUE.equals(viewModel.getNotifyBanners().getValue())) {
            active.add(getString(R.string.settings_notif_type_short_banners));
        }

        if (active.isEmpty()) {
            tvNotifTypesDesc.setText(R.string.settings_notif_types_none);
            return;
        }

        StringBuilder sb = new StringBuilder(active.get(0));
        Locale locale = Locale.getDefault();
        for (int i = 1; i < active.size(); i++) {
            sb.append(", ").append(active.get(i).toLowerCase(locale));
        }
        tvNotifTypesDesc.setText(sb.toString());
    }

    private void showThemePickerSheet() {
        boolean followSystem = currentThemeIndex == 0;
        int nightMask = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        int resolvedSystemIndex = (nightMask == Configuration.UI_MODE_NIGHT_YES) ? 1 : 0;
        int initialOptionIndex = followSystem ? resolvedSystemIndex : (currentThemeIndex == 2 ? 1 : 0);

        showSystemAwareOptionSheet(
                R.string.ui_settings_theme,
                R.string.settings_theme_follow_system,
                new int[]{R.string.theme_day, R.string.theme_night},
                followSystem,
                initialOptionIndex,
                resolvedSystemIndex,
                new OnSystemOptionChangedListener() {
                    @Override
                    public void onFollowSystem() {
                        viewModel.onThemeSelected(0);
                    }

                    @Override
                    public void onOptionSelected(int optionIndex) {
                        viewModel.onThemeSelected(optionIndex == 1 ? 2 : 1);
                    }
                }
        );
    }

    private void showLanguagePickerSheet() {
        boolean followSystem = currentLangIndex == 0;
        Locale sysLocale = LocaleListCompat.getAdjustedDefault().get(0);
        String sysLang = sysLocale != null ? sysLocale.getLanguage() : Locale.getDefault().getLanguage();
        int resolvedSystemIndex = "ru".equals(sysLang) ? 0 : 1;
        int initialOptionIndex = followSystem ? resolvedSystemIndex : (currentLangIndex == 2 ? 0 : 1);

        showSystemAwareOptionSheet(
                R.string.ui_settings_language,
                R.string.settings_lang_follow_system,
                new int[]{R.string.lang_ru, R.string.lang_eng},
                followSystem,
                initialOptionIndex,
                resolvedSystemIndex,
                new OnSystemOptionChangedListener() {
                    @Override
                    public void onFollowSystem() {
                        viewModel.onLanguageSelected(0);
                    }

                    @Override
                    public void onOptionSelected(int optionIndex) {
                        viewModel.onLanguageSelected(optionIndex == 0 ? 2 : 1);
                    }
                }
        );
    }

    private void showSystemAwareOptionSheet(@StringRes int titleRes,
                                            @StringRes int followSystemRes,
                                            @StringRes int[] optionRes,
                                            boolean initialFollowSystem,
                                            int initialOptionIndex,
                                            int resolvedSystemIndex,
                                            OnSystemOptionChangedListener listener) {
        if (!isAdded() || getContext() == null || getActivity() == null || getActivity().isFinishing() || getActivity().isDestroyed()) {
            return;
        }

        BottomSheetDialog dialog = new BottomSheetDialog(requireContext(), R.style.ThemeOverlay_GachaPoint_BottomSheetDialog);
        @SuppressLint("InflateParams") View sheetView = getLayoutInflater().inflate(R.layout.dialog_option_picker_sheet, null);
        dialog.setContentView(sheetView);

        TextView tvTitle = sheetView.findViewById(R.id.tv_option_sheet_title);
        tvTitle.setText(titleRes);

        View rowFollowSystem = sheetView.findViewById(R.id.row_follow_system);
        TextView tvFollowSystem = sheetView.findViewById(R.id.tv_follow_system_title);
        MaterialSwitch switchFollowSystem = sheetView.findViewById(R.id.switch_follow_system);
        View cardChoices = sheetView.findViewById(R.id.card_option_choices);

        tvFollowSystem.setText(followSystemRes);
        switchFollowSystem.setChecked(initialFollowSystem);
        cardChoices.setAlpha(initialFollowSystem ? 0.6f : 1.0f);

        View[] rows = {
                sheetView.findViewById(R.id.row_option_0),
                sheetView.findViewById(R.id.row_option_1)
        };
        RadioButton[] radios = {
                sheetView.findViewById(R.id.rb_option_0),
                sheetView.findViewById(R.id.rb_option_1)
        };
        TextView[] labels = {
                sheetView.findViewById(R.id.tv_option_0),
                sheetView.findViewById(R.id.tv_option_1)
        };

        final int[] currentSelectedOption = {initialOptionIndex};
        ColorStateList radioTint = createRadioTint();
        for (int i = 0; i < 2; i++) {
            final int index = i;
            CompoundButtonCompat.setButtonTintList(radios[i], radioTint);
            radios[i].setChecked(i == initialOptionIndex);
            labels[i].setText(optionRes[i]);
            rows[i].setOnClickListener(v -> {
                currentSelectedOption[0] = index;
                if (switchFollowSystem.isChecked()) {
                    switchFollowSystem.setChecked(false);
                    cardChoices.setAlpha(1.0f);
                }
                for (int j = 0; j < 2; j++) {
                    radios[j].setChecked(j == index);
                }
                listener.onOptionSelected(index);
                dialog.dismiss();
            });
        }

        Runnable applyFollowToggle = () -> {
            boolean checked = switchFollowSystem.isChecked();
            cardChoices.setAlpha(checked ? 0.6f : 1.0f);
            if (checked) {
                currentSelectedOption[0] = resolvedSystemIndex;
                for (int j = 0; j < 2; j++) {
                    radios[j].setChecked(j == resolvedSystemIndex);
                }
                listener.onFollowSystem();
            } else {
                listener.onOptionSelected(currentSelectedOption[0]);
            }
        };

        switchFollowSystem.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (buttonView.isPressed()) {
                applyFollowToggle.run();
            }
        });
        rowFollowSystem.setOnClickListener(v -> {
            switchFollowSystem.toggle();
            applyFollowToggle.run();
        });

        dialog.show();
    }

    private void showNotificationTypesSheet() {
        if (!isAdded() || getContext() == null || getActivity() == null || getActivity().isFinishing() || getActivity().isDestroyed()) {
            return;
        }

        BottomSheetDialog dialog = new BottomSheetDialog(requireContext(), R.style.ThemeOverlay_GachaPoint_BottomSheetDialog);
        @SuppressLint("InflateParams") View sheetView = getLayoutInflater().inflate(R.layout.dialog_notification_types_sheet, null);
        dialog.setContentView(sheetView);

        bindSheetSwitchRow(
                sheetView.findViewById(R.id.row_sheet_notif_subs),
                sheetView.findViewById(R.id.switch_sheet_notif_subs),
                Boolean.TRUE.equals(viewModel.getNotifySubscriptions().getValue()),
                checked -> viewModel.onNotifySubscriptionsChanged(checked)
        );
        bindSheetSwitchRow(
                sheetView.findViewById(R.id.row_sheet_notif_dailies),
                sheetView.findViewById(R.id.switch_sheet_notif_dailies),
                Boolean.TRUE.equals(viewModel.getNotifyDailies().getValue()),
                checked -> viewModel.onNotifyDailiesChanged(checked)
        );
        bindSheetSwitchRow(
                sheetView.findViewById(R.id.row_sheet_notif_promos),
                sheetView.findViewById(R.id.switch_sheet_notif_promos),
                Boolean.TRUE.equals(viewModel.getNotifyPromocodes().getValue()),
                checked -> viewModel.onNotifyPromocodesChanged(checked)
        );
        bindSheetSwitchRow(
                sheetView.findViewById(R.id.row_sheet_notif_banners),
                sheetView.findViewById(R.id.switch_sheet_notif_banners),
                Boolean.TRUE.equals(viewModel.getNotifyBanners().getValue()),
                checked -> viewModel.onNotifyBannersChanged(checked)
        );

        dialog.show();
    }

    private void bindSheetSwitchRow(View row, MaterialSwitch sw, boolean initialValue, OnToggleChangedListener listener) {
        sw.setChecked(initialValue);
        sw.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (buttonView.isPressed()) {
                listener.onChanged(isChecked);
            }
        });
        row.setOnClickListener(v -> {
            sw.toggle();
            listener.onChanged(sw.isChecked());
        });
    }

    private ColorStateList createRadioTint() {
        return new ColorStateList(
                new int[][]{
                        new int[]{android.R.attr.state_checked},
                        new int[]{}
                },
                new int[]{
                        ContextCompat.getColor(requireContext(), R.color.check),
                        ContextCompat.getColor(requireContext(), R.color.text_secondary)
                }
        );
    }

    private void showClearCacheDialog() {
        new MaterialAlertDialogBuilder(requireContext(), R.style.Dialog_GachaPoint_AlertDialog)
                .setTitle(R.string.settings_cache_dialog_title)
                .setMessage(R.string.settings_cache_dialog_msg)
                .setPositiveButton(R.string.settings_cache_clear_button, (dialog, which) -> {
                    viewModel.clearAppCache();
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.cancel, (dialog, which) -> dialog.dismiss())
                .show();
    }

    private void showResetDataDialog() {
        new MaterialAlertDialogBuilder(requireContext(), R.style.Dialog_GachaPoint_AlertDialog)
                .setTitle(R.string.settings_reset_dialog_title)
                .setMessage(R.string.settings_reset_dialog_message)
                .setPositiveButton(R.string.settings_reset_confirm_btn, (dialog, which) -> {
                    viewModel.resetAllData();
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.cancel, (dialog, which) -> dialog.dismiss())
                .show();
    }

    @SuppressLint("DefaultLocale")
    private void updateAlarmTimeDisplay() {
        if (timeChip == null) return;
        Integer hour = viewModel.getAlarmHour().getValue();
        Integer minute = viewModel.getAlarmMinute().getValue();
        int h = hour != null ? hour : 12;
        int m = minute != null ? minute : 0;
        timeChip.setText(String.format("%02d:%02d", h, m));
    }

    @SuppressLint({"SetTextI18n", "DefaultLocale"})
    public void showTimePicker() {
        if (!isAdded() || getContext() == null || getActivity() == null || getActivity().isFinishing() || getActivity().isDestroyed()) {
            return;
        }

        BottomSheetDialog bottomSheetDialog = new BottomSheetDialog(requireContext(), R.style.ThemeOverlay_GachaPoint_BottomSheetDialog);
        @SuppressLint("InflateParams") View sheetView = getLayoutInflater().inflate(R.layout.dialog_time_picker_sheet, null);
        bottomSheetDialog.setContentView(sheetView);

        NumberPicker npHours = sheetView.findViewById(R.id.np_hours);
        NumberPicker npMinutes = sheetView.findViewById(R.id.np_minutes);
        Button btnSave = sheetView.findViewById(R.id.btn_save_time);

        npHours.setMinValue(0);
        npHours.setMaxValue(23);
        npHours.setFormatter(val -> String.format("%02d", val));

        npMinutes.setMinValue(0);
        npMinutes.setMaxValue(59);
        npMinutes.setFormatter(val -> String.format("%02d", val));

        Integer currentHour = viewModel.getAlarmHour().getValue();
        Integer currentMinute = viewModel.getAlarmMinute().getValue();
        int initHour = currentHour != null ? currentHour : 12;
        int initMinute = currentMinute != null ? currentMinute : 0;
        npHours.setValue(initHour);
        npMinutes.setValue(initMinute);

        setupNumberPicker(npHours);
        setupNumberPicker(npMinutes);

        MaterialCardView mcvPreset09 = sheetView.findViewById(R.id.mcv_preset_09);
        MaterialCardView mcvPreset13 = sheetView.findViewById(R.id.mcv_preset_13);
        MaterialCardView mcvPreset18 = sheetView.findViewById(R.id.mcv_preset_18);
        MaterialCardView mcvPreset21 = sheetView.findViewById(R.id.mcv_preset_21);

        TextView tvTime09 = sheetView.findViewById(R.id.tv_preset_time_09);
        TextView tvTime13 = sheetView.findViewById(R.id.tv_preset_time_13);
        TextView tvTime18 = sheetView.findViewById(R.id.tv_preset_time_18);
        TextView tvTime21 = sheetView.findViewById(R.id.tv_preset_time_21);

        TextView tvPeriod09 = sheetView.findViewById(R.id.tv_preset_period_09);
        TextView tvPeriod13 = sheetView.findViewById(R.id.tv_preset_period_13);
        TextView tvPeriod18 = sheetView.findViewById(R.id.tv_preset_period_18);
        TextView tvPeriod21 = sheetView.findViewById(R.id.tv_preset_period_21);

        Runnable syncPresets = () -> {
            int h = npHours.getValue();
            int m = npMinutes.getValue();
            applyTimePresetStyle(mcvPreset09, tvTime09, tvPeriod09, h == 9 && m == 0);
            applyTimePresetStyle(mcvPreset13, tvTime13, tvPeriod13, h == 13 && m == 0);
            applyTimePresetStyle(mcvPreset18, tvTime18, tvPeriod18, h == 18 && m == 0);
            applyTimePresetStyle(mcvPreset21, tvTime21, tvPeriod21, h == 21 && m == 0);
        };
        syncPresets.run();

        int[] presetHours = {9, 13, 18, 21};
        MaterialCardView[] presetCards = {mcvPreset09, mcvPreset13, mcvPreset18, mcvPreset21};
        for (int i = 0; i < presetCards.length; i++) {
            MaterialCardView card = presetCards[i];
            if (card == null) continue;
            final int targetHour = presetHours[i];
            card.setOnClickListener(v -> {
                npHours.setValue(targetHour);
                npMinutes.setValue(0);
                syncPresets.run();
            });
        }

        npHours.setOnValueChangedListener((picker, oldVal, newVal) -> syncPresets.run());
        npMinutes.setOnValueChangedListener((picker, oldVal, newVal) -> syncPresets.run());

        btnSave.setOnClickListener(v -> {
            viewModel.onAlarmTimeChanged(npHours.getValue(), npMinutes.getValue());
            bottomSheetDialog.dismiss();
        });

        bottomSheetDialog.show();
    }

    private void applyTimePresetStyle(@Nullable MaterialCardView card,
                                      @Nullable TextView tvTime,
                                      @Nullable TextView tvPeriod,
                                      boolean isSelected) {
        if (card == null || tvTime == null || tvPeriod == null || getContext() == null) return;
        Context context = requireContext();
        if (isSelected) {
            card.setCardBackgroundColor(ContextCompat.getColor(context, R.color.accent));
            card.setStrokeWidth(0);
            tvTime.setTextColor(ContextCompat.getColor(context, R.color.white));
            tvPeriod.setTextColor(ContextCompat.getColor(context, R.color.white));
        } else {
            card.setCardBackgroundColor(ContextCompat.getColor(context, R.color.pull_row_bg));
            card.setStrokeColor(ContextCompat.getColor(context, R.color.pull_row_stroke));
            card.setStrokeWidth(1);
            tvTime.setTextColor(ContextCompat.getColor(context, R.color.text));
            tvPeriod.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
        }
    }

    private void setupNumberPicker(NumberPicker np) {
        if (getContext() == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            np.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 24, getResources().getDisplayMetrics()));
            np.setTextColor(ContextCompat.getColor(requireContext(), R.color.text));
            np.setSelectionDividerHeight(0);
        } else {
            for (int i = 0; i < np.getChildCount(); i++) {
                View child = np.getChildAt(i);
                if (child instanceof EditText) {
                    ((EditText) child).setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
                    ((EditText) child).setTextColor(ContextCompat.getColor(requireContext(), R.color.text));
                }
            }
        }
    }

    private void updatePityGoalDisplay() {
        if (tvPityGoalDesc == null || getContext() == null) return;
        String mode = viewModel.getPityGoalMode().getValue();
        if (SettingsViewModel.PITY_GOAL_MODE_SOFT.equals(mode)) {
            tvPityGoalDesc.setText(R.string.pity_goal_mode_soft);
        } else if (SettingsViewModel.PITY_GOAL_MODE_CUSTOM.equals(mode)) {
            Integer charGoal = viewModel.getCustomCharPityGoal().getValue();
            Integer weaponGoal = viewModel.getCustomWeaponPityGoal().getValue();
            tvPityGoalDesc.setText(getString(
                    R.string.pity_goal_summary_custom,
                    charGoal != null ? charGoal : SettingsViewModel.DEFAULT_CUSTOM_CHAR_PITY,
                    weaponGoal != null ? weaponGoal : SettingsViewModel.DEFAULT_CUSTOM_WEAPON_PITY
            ));
        } else {
            tvPityGoalDesc.setText(R.string.pity_goal_mode_hard);
        }
    }

    private void showPityGoalDialog() {
        if (!isAdded() || getContext() == null || getActivity() == null || getActivity().isFinishing() || getActivity().isDestroyed()) {
            return;
        }

        BottomSheetDialog dialog = new BottomSheetDialog(requireContext(), R.style.ThemeOverlay_GachaPoint_BottomSheetDialog);
        @SuppressLint("InflateParams") View sheetView = getLayoutInflater().inflate(R.layout.dialog_pity_goal_sheet, null);
        dialog.setContentView(sheetView);

        View rowHard = sheetView.findViewById(R.id.row_pity_mode_hard);
        View rowSoft = sheetView.findViewById(R.id.row_pity_mode_soft);
        View rowCustom = sheetView.findViewById(R.id.row_pity_mode_custom);
        RadioButton rbHard = sheetView.findViewById(R.id.rb_pity_mode_hard);
        RadioButton rbSoft = sheetView.findViewById(R.id.rb_pity_mode_soft);
        RadioButton rbCustom = sheetView.findViewById(R.id.rb_pity_mode_custom);

        ColorStateList radioTint = createRadioTint();
        CompoundButtonCompat.setButtonTintList(rbHard, radioTint);
        CompoundButtonCompat.setButtonTintList(rbSoft, radioTint);
        CompoundButtonCompat.setButtonTintList(rbCustom, radioTint);

        View cardCustomInputs = sheetView.findViewById(R.id.card_pity_custom_inputs);
        EditText etChar = sheetView.findViewById(R.id.et_char_pity);
        EditText etWeapon = sheetView.findViewById(R.id.et_weapon_pity);
        TextView tvCharError = sheetView.findViewById(R.id.tv_char_pity_error);
        TextView tvWeaponError = sheetView.findViewById(R.id.tv_weapon_pity_error);
        Button btnCharMinus = sheetView.findViewById(R.id.btn_char_pity_minus);
        Button btnCharPlus = sheetView.findViewById(R.id.btn_char_pity_plus);
        Button btnWeaponMinus = sheetView.findViewById(R.id.btn_weapon_pity_minus);
        Button btnWeaponPlus = sheetView.findViewById(R.id.btn_weapon_pity_plus);
        Button btnSave = sheetView.findViewById(R.id.btn_save_pity_goal);

        Integer initialChar = viewModel.getCustomCharPityGoal().getValue();
        Integer initialWeapon = viewModel.getCustomWeaponPityGoal().getValue();
        etChar.setText(String.valueOf(initialChar != null ? initialChar : SettingsViewModel.DEFAULT_CUSTOM_CHAR_PITY));
        etWeapon.setText(String.valueOf(initialWeapon != null ? initialWeapon : SettingsViewModel.DEFAULT_CUSTOM_WEAPON_PITY));

        String initialMode = viewModel.getPityGoalMode().getValue();
        final String[] selectedMode = {initialMode != null ? initialMode : SettingsViewModel.PITY_GOAL_MODE_HARD};
        Runnable updateSelectionUi = () -> {
            boolean isHard = SettingsViewModel.PITY_GOAL_MODE_HARD.equals(selectedMode[0]);
            boolean isSoft = SettingsViewModel.PITY_GOAL_MODE_SOFT.equals(selectedMode[0]);
            boolean isCustom = SettingsViewModel.PITY_GOAL_MODE_CUSTOM.equals(selectedMode[0]);
            rbHard.setChecked(isHard);
            rbSoft.setChecked(isSoft);
            rbCustom.setChecked(isCustom);
            int targetVisibility = isCustom ? View.VISIBLE : View.GONE;
            if (cardCustomInputs.getVisibility() != targetVisibility) {
                ViewGroup transitionRoot = sheetView.getParent() instanceof ViewGroup
                        ? (ViewGroup) sheetView.getParent()
                        : (ViewGroup) sheetView;
                TransitionSet transition = new TransitionSet()
                        .addTransition(new ChangeBounds())
                        .addTransition(new Fade())
                        .setDuration(220);
                TransitionManager.beginDelayedTransition(transitionRoot, transition);
                cardCustomInputs.setVisibility(targetVisibility);
            }
            if (!isCustom) {
                tvCharError.setVisibility(View.GONE);
                tvWeaponError.setVisibility(View.GONE);
            }
        };
        rbHard.setChecked(SettingsViewModel.PITY_GOAL_MODE_HARD.equals(selectedMode[0]));
        rbSoft.setChecked(SettingsViewModel.PITY_GOAL_MODE_SOFT.equals(selectedMode[0]));
        rbCustom.setChecked(SettingsViewModel.PITY_GOAL_MODE_CUSTOM.equals(selectedMode[0]));
        cardCustomInputs.setVisibility(SettingsViewModel.PITY_GOAL_MODE_CUSTOM.equals(selectedMode[0]) ? View.VISIBLE : View.GONE);

        rowHard.setOnClickListener(v -> {
            selectedMode[0] = SettingsViewModel.PITY_GOAL_MODE_HARD;
            updateSelectionUi.run();
        });
        rowSoft.setOnClickListener(v -> {
            selectedMode[0] = SettingsViewModel.PITY_GOAL_MODE_SOFT;
            updateSelectionUi.run();
        });
        rowCustom.setOnClickListener(v -> {
            selectedMode[0] = SettingsViewModel.PITY_GOAL_MODE_CUSTOM;
            updateSelectionUi.run();
        });

        setupPityStepper(etChar, tvCharError, btnCharMinus, btnCharPlus,
                SettingsViewModel.DEFAULT_CUSTOM_CHAR_PITY, SettingsViewModel.MAX_CUSTOM_CHAR_PITY);
        setupPityStepper(etWeapon, tvWeaponError, btnWeaponMinus, btnWeaponPlus,
                SettingsViewModel.DEFAULT_CUSTOM_WEAPON_PITY, SettingsViewModel.MAX_CUSTOM_WEAPON_PITY);

        btnSave.setOnClickListener(v -> {
            Integer charVal = null;
            Integer weaponVal = null;
            if (SettingsViewModel.PITY_GOAL_MODE_CUSTOM.equals(selectedMode[0])) {
                charVal = parseValidPityInput(etChar.getText().toString().trim(), SettingsViewModel.MAX_CUSTOM_CHAR_PITY);
                weaponVal = parseValidPityInput(etWeapon.getText().toString().trim(), SettingsViewModel.MAX_CUSTOM_WEAPON_PITY);

                boolean valid = true;
                if (charVal == null) {
                    tvCharError.setText(getString(R.string.pity_goal_error_range, SettingsViewModel.MAX_CUSTOM_CHAR_PITY));
                    tvCharError.setVisibility(View.VISIBLE);
                    valid = false;
                } else {
                    tvCharError.setVisibility(View.GONE);
                }

                if (weaponVal == null) {
                    tvWeaponError.setText(getString(R.string.pity_goal_error_range, SettingsViewModel.MAX_CUSTOM_WEAPON_PITY));
                    tvWeaponError.setVisibility(View.VISIBLE);
                    valid = false;
                } else {
                    tvWeaponError.setVisibility(View.GONE);
                }

                if (!valid) {
                    return;
                }
            }

            viewModel.savePityGoal(selectedMode[0], charVal, weaponVal);
            dialog.dismiss();
        });

        dialog.show();
    }

    private void setupPityStepper(EditText editText, TextView errorView, Button btnMinus, Button btnPlus,
                                  int fallbackValue, int maxValue) {
        editText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                errorView.setVisibility(View.GONE);
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        btnMinus.setOnClickListener(v -> {
            Integer current = parseValidPityInput(editText.getText().toString().trim(), maxValue);
            int next = current != null ? Math.max(1, current - 1) : fallbackValue;
            editText.setText(String.valueOf(next));
            editText.setSelection(editText.getText().length());
            errorView.setVisibility(View.GONE);
        });

        btnPlus.setOnClickListener(v -> {
            Integer current = parseValidPityInput(editText.getText().toString().trim(), maxValue);
            int next = current != null ? Math.min(maxValue, current + 1) : fallbackValue;
            editText.setText(String.valueOf(next));
            editText.setSelection(editText.getText().length());
            errorView.setVisibility(View.GONE);
        });
    }

    @Nullable
    private Integer parseValidPityInput(String text, int maxValue) {
        if (text == null || text.isEmpty()) return null;
        try {
            int val = Integer.parseInt(text);
            if (val < 1 || val > maxValue) return null;
            return val;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public void showQuestionDialog(Context context, Uri fileUri) {
        new MaterialAlertDialogBuilder(context, R.style.Dialog_GachaPoint_AlertDialog)
                .setTitle(getString(R.string.db_import))
                .setMessage(R.string.db_import_message)
                .setPositiveButton(getString(R.string.ok_button), (dialog, which) -> {
                    viewModel.importDatabaseFromUri(fileUri);
                    dialog.dismiss();
                })
                .setNegativeButton(getString(R.string.cancel), (dialog, which) -> dialog.dismiss())
                .show();
    }
}
