package ru.menshovanton.gachapoint.ui.onboarding;

import android.Manifest;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.NumberPicker;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.os.LocaleListCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.data.calendar.Calendar;
import ru.menshovanton.gachapoint.data.db.AppDatabase;
import ru.menshovanton.gachapoint.data.db.DatabaseImporter;
import ru.menshovanton.gachapoint.data.local.AppLogger;
import ru.menshovanton.gachapoint.data.local.Preferences;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.ui.animation.NumberCountAnimator;
import ru.menshovanton.gachapoint.ui.common.HapticHelper;
import ru.menshovanton.gachapoint.ui.common.UiMessageHelper;
import ru.menshovanton.gachapoint.ui.main.MainActivityView;
import ru.menshovanton.gachapoint.worker.NotificationScheduler;

public class OnboardingActivity extends AppCompatActivity {

    public static final String EXTRA_FROM_SETTINGS = "extra_from_settings";

    private ViewPager2 viewPager;
    private ImageButton btnBack;
    private MaterialButton btnSkip;
    private MaterialButton btnNext;
    private View dot0;
    private View dot1;
    private View dot2;

    private boolean isFromSettings;
    private volatile boolean isDbWarm = false;
    private volatile boolean isRestoringBackup = false;
    private final CountDownLatch dbWarmLatch = new CountDownLatch(1);

    private final List<GameType> enabledGames = new ArrayList<>();
    private GameType defaultGame = null;
    private boolean notificationsEnabled = true;
    private int alarmHour = 21;
    private int alarmMinute = 0;

    private WelcomeViewHolder welcomeViewHolder;

    private final ActivityResultLauncher<String> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> finishOnboarding());

    private final ActivityResultLauncher<String[]> backupPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    restoreFromBackup(uri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        isFromSettings = getIntent().getBooleanExtra(EXTRA_FROM_SETTINGS, false);
        if (!isFromSettings) {
            AppDatabase.getExecutor().execute(() -> {
                try {
                    AppDatabase db = AppDatabase.getInstance(getApplicationContext());
                    db.getOpenHelper().getWritableDatabase();
                    Calendar calendar = new Calendar(getApplicationContext());
                    calendar.ensureYearInitialized(LocalDate.now().getYear(), null);
                } catch (Throwable t) {
                    AppLogger.e("OnboardingActivity", "DB warm-up error", t);
                } finally {
                    isDbWarm = true;
                    dbWarmLatch.countDown();
                }
            });
        } else {
            isDbWarm = true;
            dbWarmLatch.countDown();
        }

        Preferences preferences = new Preferences(this);
        int themeMode = preferences.getIntPreference(Preferences.APP_THEME);
        AppCompatDelegate.setDefaultNightMode(themeMode);

        String langCode = preferences.getStringPreference(Preferences.APP_LANGUAGE, "sys");
        if (langCode.equals("sys")) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList());
        } else {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(langCode));
        }

        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_onboarding);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.cl_onboarding), (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        viewPager = findViewById(R.id.vp_onboarding);
        btnBack = findViewById(R.id.btn_back);
        btnSkip = findViewById(R.id.btn_skip);
        btnNext = findViewById(R.id.btn_next);
        dot0 = findViewById(R.id.dot_0);
        dot1 = findViewById(R.id.dot_1);
        dot2 = findViewById(R.id.dot_2);

        OnboardingAdapter adapter = new OnboardingAdapter();
        viewPager.setAdapter(adapter);
        viewPager.setOffscreenPageLimit(2);

        viewPager.setPageTransformer((page, position) -> {
            float absPos = Math.abs(position);
            page.setAlpha(1.0f - 0.35f * absPos);
            page.setScaleY(0.94f + 0.06f * (1.0f - absPos));
        });

        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                if (position == 2 && enabledGames.isEmpty()) {
                    viewPager.setCurrentItem(1, true);
                    UiMessageHelper.show(findViewById(R.id.cl_onboarding), R.string.onboarding_games_error_select);
                    return;
                }
                updateNavigationState(position);
            }
        });

        btnBack.setOnClickListener(v -> {
            HapticHelper.performClickHaptic(this, v);
            int current = viewPager.getCurrentItem();
            if (current > 0) {
                viewPager.setCurrentItem(current - 1, true);
            }
        });

        btnSkip.setOnClickListener(v -> {
            HapticHelper.performClickHaptic(this, v);
            int current = viewPager.getCurrentItem();
            if (current < 2) {
                viewPager.setCurrentItem(current + 1, true);
            }
        });

        btnNext.setOnClickListener(v -> {
            HapticHelper.performClickHaptic(this, v);
            int current = viewPager.getCurrentItem();
            if (current == 1 && enabledGames.isEmpty()) {
                UiMessageHelper.show(findViewById(R.id.cl_onboarding), R.string.onboarding_games_error_select);
                return;
            }
            if (current < 2) {
                viewPager.setCurrentItem(current + 1, true);
            } else {
                handleComplete();
            }
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                int current = viewPager.getCurrentItem();
                if (current > 0) {
                    viewPager.setCurrentItem(current - 1, true);
                } else {
                    finish();
                }
            }
        });

        updateNavigationState(0);
    }

    private void updateNavigationState(int position) {
        animateDot(dot0, position == 0);
        animateDot(dot1, position == 1);
        animateDot(dot2, position == 2);

        btnSkip.setVisibility(View.GONE);

        if (position == 0) {
            btnBack.setVisibility(View.INVISIBLE);
            btnNext.setText(R.string.onboarding_btn_start);
            setNextButtonEnabled(!isRestoringBackup);
        } else if (position == 1) {
            btnBack.setVisibility(View.VISIBLE);
            btnNext.setText(R.string.onboarding_btn_next);
            setNextButtonEnabled(!enabledGames.isEmpty());
        } else {
            btnBack.setVisibility(View.VISIBLE);
            btnNext.setText(R.string.onboarding_btn_finish);
            setNextButtonEnabled(true);
        }
    }

    private void setNextButtonEnabled(boolean enabled) {
        btnNext.setEnabled(enabled);
        btnNext.setAlpha(enabled ? 1.0f : 0.5f);
    }

    private void restoreFromBackup(Uri uri) {
        isRestoringBackup = true;
        setNextButtonEnabled(false);
        if (welcomeViewHolder != null) {
            welcomeViewHolder.setRestoringState(true);
        }

        DatabaseImporter.importDatabase(this, uri, new DatabaseImporter.ImportCallback() {
            @Override
            public void onSuccess() {
                if (isFinishing() || isDestroyed()) return;
                Preferences prefs = new Preferences(OnboardingActivity.this);
                prefs.setOnboardingCompleted(true);
                long versionCode = ru.menshovanton.gachapoint.ui.common.WhatsNewSheetDialog.getCurrentVersionCode(OnboardingActivity.this);
                if (versionCode > 0) {
                    prefs.setLastSeenVersionCode(versionCode);
                }
                Toast.makeText(OnboardingActivity.this, R.string.db_import_successful, Toast.LENGTH_SHORT).show();
                launchMainActivity();
            }

            @Override
            public void onError(Exception e) {
                if (isFinishing() || isDestroyed()) return;
                isRestoringBackup = false;
                if (viewPager.getCurrentItem() == 0) {
                    setNextButtonEnabled(true);
                }
                if (welcomeViewHolder != null) {
                    welcomeViewHolder.setRestoringState(false);
                }
                String error = e.getLocalizedMessage() != null ? e.getLocalizedMessage() : getString(R.string.db_import_failed);
                UiMessageHelper.show(findViewById(R.id.cl_onboarding), error);
            }
        });
    }

    private void animateDot(View dot, boolean isActive) {
        int targetWidth = (int) (isActive ? 22 * getResources().getDisplayMetrics().density : 8 * getResources().getDisplayMetrics().density);
        float targetAlpha = isActive ? 1.0f : 0.35f;

        ValueAnimator widthAnimator = ValueAnimator.ofInt(dot.getWidth(), targetWidth);
        widthAnimator.setDuration(220);
        widthAnimator.addUpdateListener(animation -> {
            ViewGroup.LayoutParams params = dot.getLayoutParams();
            params.width = (int) animation.getAnimatedValue();
            dot.setLayoutParams(params);
        });
        widthAnimator.start();

        dot.animate()
                .alpha(targetAlpha)
                .setDuration(220)
                .start();
    }

    private void handleComplete() {
        if (notificationsEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
                return;
            }
        }
        finishOnboarding();
    }

    private void finishOnboarding() {
        List<GameType> orderedGames = new ArrayList<>();
        for (GameType game : GameType.values()) {
            if (enabledGames.contains(game)) {
                orderedGames.add(game);
            }
        }
        if (orderedGames.isEmpty()) {
            orderedGames.add(GameType.GENSHIN);
        }
        GameType resolvedDefault = (defaultGame != null && orderedGames.contains(defaultGame))
                ? defaultGame
                : orderedGames.get(0);

        Preferences preferences = new Preferences(this);
        preferences.setEnabledGames(orderedGames);
        preferences.setDefaultGame(resolvedDefault);
        preferences.saveBooleanPreference(Preferences.ALLOW_NOTIFICATIONS, notificationsEnabled);
        preferences.saveIntPreference(Preferences.ALARM_HOURS, alarmHour);
        preferences.saveIntPreference(Preferences.ALARM_MINUTES, alarmMinute);

        if (notificationsEnabled) {
            NotificationScheduler.scheduleDailyNotification(this);
        } else {
            NotificationScheduler.cancelDailyNotification(this);
        }

        preferences.setOnboardingCompleted(true);
        long versionCode = ru.menshovanton.gachapoint.ui.common.WhatsNewSheetDialog.getCurrentVersionCode(this);
        if (versionCode > 0) {
            preferences.setLastSeenVersionCode(versionCode);
        }

        if (isFromSettings) {
            finish();
            return;
        }

        if (!isDbWarm) {
            setNextButtonEnabled(false);
            btnNext.setText(R.string.onboarding_btn_loading);
            AppDatabase.getExecutor().execute(() -> {
                try {
                    dbWarmLatch.await();
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
                AppDatabase.postToMain(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    launchMainActivity();
                });
            });
        } else {
            launchMainActivity();
        }
    }

    private void launchMainActivity() {
        Intent intent = new Intent(this, MainActivityView.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, android.R.anim.fade_in, android.R.anim.fade_out);
        } else {
            applyLegacyPendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        }
        finish();
    }

    @SuppressWarnings("deprecation")
    private void applyLegacyPendingTransition(int enterAnim, int exitAnim) {
        overridePendingTransition(enterAnim, exitAnim);
    }

    private class OnboardingAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

        @Override
        public int getItemCount() {
            return 3;
        }

        @Override
        public int getItemViewType(int position) {
            return position;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            LayoutInflater inflater = LayoutInflater.from(parent.getContext());
            if (viewType == 0) {
                View view = inflater.inflate(R.layout.item_onboarding_welcome, parent, false);
                welcomeViewHolder = new WelcomeViewHolder(view);
                return welcomeViewHolder;
            } else if (viewType == 1) {
                View view = inflater.inflate(R.layout.item_onboarding_games, parent, false);
                return new GamesViewHolder(view);
            } else {
                View view = inflater.inflate(R.layout.item_onboarding_notifications, parent, false);
                return new NotificationsViewHolder(view);
            }
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            if (holder instanceof WelcomeViewHolder) {
                ((WelcomeViewHolder) holder).bind();
            } else if (holder instanceof GamesViewHolder) {
                ((GamesViewHolder) holder).bind();
            } else if (holder instanceof NotificationsViewHolder) {
                ((NotificationsViewHolder) holder).bind();
            }
        }
    }

    private class WelcomeViewHolder extends RecyclerView.ViewHolder {
        private final MaterialCardView cardRestoreBackup;
        private final TextView tvRestoreAction;

        WelcomeViewHolder(@NonNull View itemView) {
            super(itemView);
            cardRestoreBackup = itemView.findViewById(R.id.mcv_restore_backup);
            tvRestoreAction = itemView.findViewById(R.id.tv_restore_action);
        }

        void bind() {
            setRestoringState(isRestoringBackup);
            cardRestoreBackup.setOnClickListener(v -> {
                if (isRestoringBackup) return;
                HapticHelper.performClickHaptic(itemView.getContext(), v);
                backupPickerLauncher.launch(new String[]{"*/*"});
            });
        }

        void setRestoringState(boolean restoring) {
            cardRestoreBackup.setEnabled(!restoring);
            cardRestoreBackup.setAlpha(restoring ? 0.6f : 1.0f);
            tvRestoreAction.setText(restoring ? R.string.onboarding_restore_loading : R.string.onboarding_restore_backup_action);
        }
    }

    private class GamesViewHolder extends RecyclerView.ViewHolder {
        private final MaterialCardView cardGenshin;
        private final MaterialCardView cardHsr;
        private final MaterialCardView cardZzz;
        private final MaterialCardView cardHi3;

        private final MaterialCardView mcvCheckGenshin;
        private final MaterialCardView mcvCheckHsr;
        private final MaterialCardView mcvCheckZzz;
        private final MaterialCardView mcvCheckHi3;

        private final ImageView ivCheckGenshin;
        private final ImageView ivCheckHsr;
        private final ImageView ivCheckZzz;
        private final ImageView ivCheckHi3;

        private final View llPrimaryGameSection;
        private final MaterialCardView mcvPrimaryGenshin;
        private final MaterialCardView mcvPrimaryHsr;
        private final MaterialCardView mcvPrimaryZzz;
        private final MaterialCardView mcvPrimaryHi3;

        private final TextView tvPrimaryGenshin;
        private final TextView tvPrimaryHsr;
        private final TextView tvPrimaryZzz;
        private final TextView tvPrimaryHi3;

        private final TextView tvGamesFeedback;

        GamesViewHolder(@NonNull View itemView) {
            super(itemView);
            cardGenshin = itemView.findViewById(R.id.mcv_game_genshin);
            cardHsr = itemView.findViewById(R.id.mcv_game_hsr);
            cardZzz = itemView.findViewById(R.id.mcv_game_zzz);
            cardHi3 = itemView.findViewById(R.id.mcv_game_hi3);

            mcvCheckGenshin = itemView.findViewById(R.id.mcv_check_genshin);
            mcvCheckHsr = itemView.findViewById(R.id.mcv_check_hsr);
            mcvCheckZzz = itemView.findViewById(R.id.mcv_check_zzz);
            mcvCheckHi3 = itemView.findViewById(R.id.mcv_check_hi3);

            ivCheckGenshin = itemView.findViewById(R.id.iv_check_genshin);
            ivCheckHsr = itemView.findViewById(R.id.iv_check_hsr);
            ivCheckZzz = itemView.findViewById(R.id.iv_check_zzz);
            ivCheckHi3 = itemView.findViewById(R.id.iv_check_hi3);

            llPrimaryGameSection = itemView.findViewById(R.id.ll_primary_game_section);
            mcvPrimaryGenshin = itemView.findViewById(R.id.mcv_primary_genshin);
            mcvPrimaryHsr = itemView.findViewById(R.id.mcv_primary_hsr);
            mcvPrimaryZzz = itemView.findViewById(R.id.mcv_primary_zzz);
            mcvPrimaryHi3 = itemView.findViewById(R.id.mcv_primary_hi3);

            tvPrimaryGenshin = itemView.findViewById(R.id.tv_primary_genshin);
            tvPrimaryHsr = itemView.findViewById(R.id.tv_primary_hsr);
            tvPrimaryZzz = itemView.findViewById(R.id.tv_primary_zzz);
            tvPrimaryHi3 = itemView.findViewById(R.id.tv_primary_hi3);

            tvGamesFeedback = itemView.findViewById(R.id.tv_games_feedback);
        }

        void bind() {
            cardGenshin.setOnClickListener(v -> toggleGame(GameType.GENSHIN, v));
            cardHsr.setOnClickListener(v -> toggleGame(GameType.HSR, v));
            cardZzz.setOnClickListener(v -> toggleGame(GameType.ZZZ, v));
            cardHi3.setOnClickListener(v -> toggleGame(GameType.HI3, v));

            mcvPrimaryGenshin.setOnClickListener(v -> selectDefaultGame(GameType.GENSHIN, v));
            mcvPrimaryHsr.setOnClickListener(v -> selectDefaultGame(GameType.HSR, v));
            mcvPrimaryZzz.setOnClickListener(v -> selectDefaultGame(GameType.ZZZ, v));
            mcvPrimaryHi3.setOnClickListener(v -> selectDefaultGame(GameType.HI3, v));

            updateAllGamesUI();
        }

        private void toggleGame(GameType game, View clickedView) {
            HapticHelper.performClickHaptic(itemView.getContext(), clickedView);
            if (enabledGames.contains(game)) {
                enabledGames.remove(game);
                if (defaultGame == game) {
                    defaultGame = enabledGames.isEmpty() ? null : enabledGames.get(0);
                }
            } else {
                enabledGames.add(game);
                if (defaultGame == null) {
                    defaultGame = game;
                }
            }
            updateAllGamesUI();
            if (viewPager.getCurrentItem() == 1) {
                setNextButtonEnabled(!enabledGames.isEmpty());
            }
        }

        private void selectDefaultGame(GameType game, View clickedView) {
            if (!enabledGames.contains(game)) return;
            HapticHelper.performClickHaptic(itemView.getContext(), clickedView);
            defaultGame = game;
            updateAllGamesUI();
        }

        private void updateAllGamesUI() {
            updateSingleGameCard(GameType.GENSHIN, cardGenshin, mcvCheckGenshin, ivCheckGenshin);
            updateSingleGameCard(GameType.HSR, cardHsr, mcvCheckHsr, ivCheckHsr);
            updateSingleGameCard(GameType.ZZZ, cardZzz, mcvCheckZzz, ivCheckZzz);
            updateSingleGameCard(GameType.HI3, cardHi3, mcvCheckHi3, ivCheckHi3);

            llPrimaryGameSection.setVisibility(enabledGames.size() >= 2 ? View.VISIBLE : View.GONE);
            updatePrimaryPill(GameType.GENSHIN, mcvPrimaryGenshin, tvPrimaryGenshin);
            updatePrimaryPill(GameType.HSR, mcvPrimaryHsr, tvPrimaryHsr);
            updatePrimaryPill(GameType.ZZZ, mcvPrimaryZzz, tvPrimaryZzz);
            updatePrimaryPill(GameType.HI3, mcvPrimaryHi3, tvPrimaryHi3);

            updateFeedbackText();
        }

        private void updateSingleGameCard(GameType game, MaterialCardView card, MaterialCardView mcvCheck, ImageView ivCheck) {
            Context context = itemView.getContext();
            boolean isEnabled = enabledGames.contains(game);
            float density = context.getResources().getDisplayMetrics().density;

            card.setAlpha(isEnabled ? 1.0f : 0.72f);
            card.animate()
                    .scaleX(isEnabled ? 1.0f : 0.97f)
                    .scaleY(isEnabled ? 1.0f : 0.97f)
                    .setDuration(140)
                    .start();

            if (isEnabled) {
                card.setStrokeColor(ContextCompat.getColor(context, R.color.check));
                card.setStrokeWidth((int) (2f * density));
                mcvCheck.setCardBackgroundColor(ContextCompat.getColor(context, R.color.check));
                mcvCheck.setStrokeWidth(0);
                ivCheck.setVisibility(View.VISIBLE);
            } else {
                card.setStrokeColor(ContextCompat.getColor(context, R.color.card_stroke));
                card.setStrokeWidth((int) (1f * density));
                mcvCheck.setCardBackgroundColor(ContextCompat.getColor(context, android.R.color.transparent));
                mcvCheck.setStrokeColor(ContextCompat.getColor(context, R.color.pull_row_stroke));
                mcvCheck.setStrokeWidth((int) (1.5f * density));
                ivCheck.setVisibility(View.INVISIBLE);
            }
        }

        private void updatePrimaryPill(GameType game, MaterialCardView card, TextView tvTitle) {
            if (!enabledGames.contains(game)) {
                card.setVisibility(View.GONE);
                return;
            }
            card.setVisibility(View.VISIBLE);
            Context context = itemView.getContext();
            boolean isSelected = (defaultGame == game);
            if (isSelected) {
                card.setCardBackgroundColor(ContextCompat.getColor(context, R.color.accent));
                card.setStrokeWidth(0);
                tvTitle.setTextColor(ContextCompat.getColor(context, R.color.white));
            } else {
                card.setCardBackgroundColor(ContextCompat.getColor(context, R.color.pull_row_bg));
                card.setStrokeColor(ContextCompat.getColor(context, R.color.pull_row_stroke));
                card.setStrokeWidth((int) context.getResources().getDisplayMetrics().density);
                tvTitle.setTextColor(ContextCompat.getColor(context, R.color.text));
            }
        }

        private void updateFeedbackText() {
            Context context = itemView.getContext();
            if (enabledGames.isEmpty()) {
                tvGamesFeedback.setText(R.string.onboarding_games_feedback_empty);
                tvGamesFeedback.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
            } else if (enabledGames.size() == 1) {
                GameType sole = enabledGames.get(0);
                tvGamesFeedback.setText(context.getString(R.string.onboarding_games_feedback_single, getGameTitle(sole)));
                tvGamesFeedback.setTextColor(ContextCompat.getColor(context, R.color.check));
            } else {
                GameType primary = defaultGame != null ? defaultGame : enabledGames.get(0);
                tvGamesFeedback.setText(context.getString(R.string.onboarding_games_feedback_multi, enabledGames.size(), getGameTitle(primary)));
                tvGamesFeedback.setTextColor(ContextCompat.getColor(context, R.color.check));
            }
        }

        private String getGameTitle(GameType game) {
            if (game == null) return "";
            switch (game) {
                case HSR:
                    return getString(R.string.hsr);
                case ZZZ:
                    return getString(R.string.zzz);
                case HI3:
                    return getString(R.string.hi3);
                case GENSHIN:
                default:
                    return getString(R.string.genshin);
            }
        }
    }

    private class NotificationsViewHolder extends RecyclerView.ViewHolder {
        private final MaterialSwitch smNotif;
        private final View llTimeSection;
        private final View mcvTimeDisplay;
        private final TextView tvSelectedHour;
        private final TextView tvSelectedMinute;

        private final MaterialCardView mcvPreset09;
        private final MaterialCardView mcvPreset13;
        private final MaterialCardView mcvPreset18;
        private final MaterialCardView mcvPreset21;

        private final TextView tvTime09;
        private final TextView tvPeriod09;
        private final TextView tvTime13;
        private final TextView tvPeriod13;
        private final TextView tvTime18;
        private final TextView tvPeriod18;
        private final TextView tvTime21;
        private final TextView tvPeriod21;

        NotificationsViewHolder(@NonNull View itemView) {
            super(itemView);
            smNotif = itemView.findViewById(R.id.sm_onboarding_notif);
            llTimeSection = itemView.findViewById(R.id.ll_time_section);
            mcvTimeDisplay = itemView.findViewById(R.id.mcv_time_display);
            tvSelectedHour = itemView.findViewById(R.id.tv_selected_hour);
            tvSelectedMinute = itemView.findViewById(R.id.tv_selected_minute);

            mcvPreset09 = itemView.findViewById(R.id.mcv_preset_09);
            mcvPreset13 = itemView.findViewById(R.id.mcv_preset_13);
            mcvPreset18 = itemView.findViewById(R.id.mcv_preset_18);
            mcvPreset21 = itemView.findViewById(R.id.mcv_preset_21);

            tvTime09 = itemView.findViewById(R.id.tv_preset_time_09);
            tvPeriod09 = itemView.findViewById(R.id.tv_preset_period_09);
            tvTime13 = itemView.findViewById(R.id.tv_preset_time_13);
            tvPeriod13 = itemView.findViewById(R.id.tv_preset_period_13);
            tvTime18 = itemView.findViewById(R.id.tv_preset_time_18);
            tvPeriod18 = itemView.findViewById(R.id.tv_preset_period_18);
            tvTime21 = itemView.findViewById(R.id.tv_preset_time_21);
            tvPeriod21 = itemView.findViewById(R.id.tv_preset_period_21);
        }

        void bind() {
            smNotif.setChecked(notificationsEnabled);
            llTimeSection.setVisibility(notificationsEnabled ? View.VISIBLE : View.GONE);

            smNotif.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (buttonView.isPressed()) {
                    HapticHelper.performClickHaptic(itemView.getContext(), buttonView);
                    notificationsEnabled = isChecked;
                    llTimeSection.setVisibility(isChecked ? View.VISIBLE : View.GONE);
                }
            });

            mcvTimeDisplay.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(itemView.getContext(), v);
                showCustomTimePicker();
            });

            mcvPreset09.setOnClickListener(v -> setPresetTime(9, v));
            mcvPreset13.setOnClickListener(v -> setPresetTime(13, v));
            mcvPreset18.setOnClickListener(v -> setPresetTime(18, v));
            mcvPreset21.setOnClickListener(v -> setPresetTime(21, v));

            updateTimeDisplay();
        }

        private void setPresetTime(int h, View v) {
            HapticHelper.performClickHaptic(itemView.getContext(), v);
            alarmHour = h;
            alarmMinute = 0;
            updateTimeDisplay();
        }

        private void updateTimeDisplay() {
            NumberCountAnimator.animate(tvSelectedHour, alarmHour, val -> String.format(Locale.US, "%02d", val));
            NumberCountAnimator.animate(tvSelectedMinute, alarmMinute, val -> String.format(Locale.US, "%02d", val));

            applyPresetStyle(mcvPreset09, tvTime09, tvPeriod09, alarmHour == 9 && alarmMinute == 0);
            applyPresetStyle(mcvPreset13, tvTime13, tvPeriod13, alarmHour == 13 && alarmMinute == 0);
            applyPresetStyle(mcvPreset18, tvTime18, tvPeriod18, alarmHour == 18 && alarmMinute == 0);
            applyPresetStyle(mcvPreset21, tvTime21, tvPeriod21, alarmHour == 21 && alarmMinute == 0);
        }

        private void applyPresetStyle(MaterialCardView card, TextView tvTime, TextView tvPeriod, boolean isSelected) {
            Context context = itemView.getContext();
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

        @SuppressLint({"InflateParams", "DefaultLocale"})
        private void showCustomTimePicker() {
            Context context = itemView.getContext();
            BottomSheetDialog dialog = new BottomSheetDialog(context, R.style.ThemeOverlay_GachaPoint_BottomSheetDialog);
            View sheetView = LayoutInflater.from(context).inflate(R.layout.dialog_time_picker_sheet, null);
            dialog.setContentView(sheetView);

            NumberPicker npHours = sheetView.findViewById(R.id.np_hours);
            NumberPicker npMinutes = sheetView.findViewById(R.id.np_minutes);
            Button btnSave = sheetView.findViewById(R.id.btn_save_time);

            npHours.setMinValue(0);
            npHours.setMaxValue(23);
            npHours.setFormatter(val -> String.format("%02d", val));

            npMinutes.setMinValue(0);
            npMinutes.setMaxValue(59);
            npMinutes.setFormatter(val -> String.format("%02d", val));

            npHours.setValue(alarmHour);
            npMinutes.setValue(alarmMinute);

            setupNumberPicker(npHours, context);
            setupNumberPicker(npMinutes, context);

            btnSave.setOnClickListener(v -> {
                alarmHour = npHours.getValue();
                alarmMinute = npMinutes.getValue();
                updateTimeDisplay();
                dialog.dismiss();
            });

            dialog.show();
        }

        private void setupNumberPicker(NumberPicker np, Context context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                np.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 24, context.getResources().getDisplayMetrics()));
                np.setTextColor(ContextCompat.getColor(context, R.color.text));
                np.setSelectionDividerHeight(0);
            } else {
                for (int i = 0; i < np.getChildCount(); i++) {
                    View child = np.getChildAt(i);
                    if (child instanceof EditText) {
                        ((EditText) child).setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
                        ((EditText) child).setTextColor(ContextCompat.getColor(context, R.color.text));
                    }
                }
            }
        }
    }
}
