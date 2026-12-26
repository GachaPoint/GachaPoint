package ru.menshovanton.gachapoint.ui.main;

import android.Manifest;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.os.LocaleListCompat;
import androidx.core.splashscreen.SplashScreen;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.data.local.AppLogger;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.worker.NotificationScheduler;

public class MainActivityView extends AppCompatActivity {

    public interface OnBottomNavReselectedListener {
        void onBottomNavReselected(int itemId);
    }

    private MainActivityViewModel viewModel;
    private OnBottomNavReselectedListener bottomNavReselectedListener;
    private long lastBadgesRevision = -1L;
    private static boolean uiStartupTasksScheduled = false;

    public void setOnBottomNavReselectedListener(OnBottomNavReselectedListener listener) {
        this.bottomNavReselectedListener = listener;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SplashScreen splashScreen = SplashScreen.installSplashScreen(this);

        super.onCreate(savedInstanceState);

        viewModel = new ViewModelProvider(this).get(MainActivityViewModel.class);

        int themeMode = viewModel.getAppTheme();
        AppCompatDelegate.setDefaultNightMode(themeMode);

        String langCode = viewModel.getAppLanguage();
        if (langCode.equals("sys")) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList());
        } else {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(langCode));
        }

        if (!viewModel.isOnboardingCompleted()) {
            Intent intent = new Intent(this, ru.menshovanton.gachapoint.ui.onboarding.OnboardingActivity.class);
            startActivity(intent);
            finish();
            return;
        }

        splashScreen.setKeepOnScreenCondition(() -> !Boolean.TRUE.equals(viewModel.isDbReady().getValue()));

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        View bottomBarContainer = findViewById(R.id.mcv_bottom_bar);
        int baseBottomBarMargin = 0;
        if (bottomBarContainer.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            baseBottomBarMargin = ((ViewGroup.MarginLayoutParams) bottomBarContainer.getLayoutParams()).bottomMargin;
        }
        final int finalBaseBottomBarMargin = baseBottomBarMargin;

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.cl_main), (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets navigationBars = insets.getInsets(WindowInsetsCompat.Type.navigationBars());
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, 0);

            if (bottomBarContainer.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) bottomBarContainer.getLayoutParams();
                int targetBottomMargin = finalBaseBottomBarMargin + navigationBars.bottom;
                if (params.bottomMargin != targetBottomMargin) {
                    params.bottomMargin = targetBottomMargin;
                    bottomBarContainer.setLayoutParams(params);
                }
            }
            return insets;
        });

        BottomNavigationView navigation = findViewById(R.id.bnv_main);
        ViewCompat.setOnApplyWindowInsetsListener(navigation, (v, insets) -> {
            v.setPadding(
                    v.getPaddingLeft(),
                    v.getPaddingTop(),
                    v.getPaddingRight(),
                    0
            );
            return insets;
        });

        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment);

        if (navHostFragment != null) {
            NavController navController = navHostFragment.getNavController();
            NavigationUI.setupWithNavController(navigation, navController);
            navigation.setOnItemReselectedListener(item -> {
                int itemId = item.getItemId();
                if (itemId == R.id.nav_menu) {
                    navController.popBackStack(R.id.moreView, false);
                } else if (itemId == R.id.nav_home) {
                    navController.popBackStack(R.id.homeView, false);
                } else {
                    navController.popBackStack(itemId, false);
                }
                if (bottomNavReselectedListener != null) {
                    bottomNavReselectedListener.onBottomNavReselected(itemId);
                }
            });
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            checkAndRequestPermissions();
        }

        NotificationScheduler.scheduleDailyNotification(this, false);
        if (!uiStartupTasksScheduled) {
            uiStartupTasksScheduled = true;
            android.content.Context appCtx = getApplicationContext();
            if (appCtx instanceof ru.menshovanton.gachapoint.App) {
                ru.menshovanton.gachapoint.di.AppContainer container =
                        ((ru.menshovanton.gachapoint.App) appCtx).getAppContainer();
                if (container != null) {
                    container.warmUpUiRepositories();
                }
            }
            ru.menshovanton.gachapoint.data.network.NetworkExecutor.execute(() -> {
                ru.menshovanton.gachapoint.worker.DataSyncWorker.enqueuePeriodicWork(appCtx);
                ru.menshovanton.gachapoint.worker.PromocodeSyncTask.checkStreamPromocodesAsync(appCtx);
            });
        }
        viewModel.getMenuBadgeCountLiveData().observe(this, this::applyMenuBadgeCount);
        lastBadgesRevision = ru.menshovanton.gachapoint.di.DataRevisionManager.getInstance(this).getMoreBadgesRevision();
        ru.menshovanton.gachapoint.di.DataRevisionManager.getInstance(this)
                .getMoreBadgesRevisionLiveData()
                .observe(this, rev -> {
                    if (rev != null && rev != lastBadgesRevision) {
                        lastBadgesRevision = rev;
                        updatePromocodesBadge();
                    }
                });
        handleNotificationIntent(getIntent());
    }

    @Override
    protected void onNewIntent(@NonNull Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleNotificationIntent(intent);
    }

    private void handleNotificationIntent(Intent intent) {
        if (intent == null) return;
        String navigateTo = intent.getStringExtra("navigate_to");
        if (navigateTo == null || navigateTo.isEmpty()) return;

        int gameType = intent.getIntExtra("game_type", -1);
        if (gameType >= 0 && viewModel != null) {
            viewModel.setSubType(gameType);
        }

        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment);
        if (navHostFragment != null) {
            NavController navController = navHostFragment.getNavController();
            Bundle bundle = new Bundle();
            if (gameType >= 0) {
                bundle.putInt("game_type", gameType);
            }
            try {
                if ("promocodes".equals(navigateTo)) {
                    if (navController.getCurrentDestination() == null
                            || navController.getCurrentDestination().getId() != R.id.promocodesView) {
                        navController.navigate(R.id.promocodesView, bundle);
                    }
                } else if ("banners".equals(navigateTo)) {
                    if (navController.getCurrentDestination() == null
                            || navController.getCurrentDestination().getId() != R.id.bannersView) {
                        navController.navigate(R.id.bannersView, bundle);
                    }
                }
            } catch (Exception e) {
                AppLogger.e("MainActivityView", "Failed to navigate from intent: " + navigateTo, e);
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        lastBadgesRevision = ru.menshovanton.gachapoint.di.DataRevisionManager.getInstance(this).getMoreBadgesRevision();
        updatePromocodesBadge();
    }

    public void updatePromocodesBadge() {
        if (viewModel != null) {
            viewModel.refreshMenuBadgeCount(false);
        }
    }

    private void applyMenuBadgeCount(Integer count) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        int totalUnviewed = count != null ? count : 0;
        BottomNavigationView navigation = findViewById(R.id.bnv_main);
        if (navigation != null) {
            if (totalUnviewed > 0) {
                com.google.android.material.badge.BadgeDrawable badge = navigation.getOrCreateBadge(R.id.nav_menu);
                badge.setVisible(true);
                badge.setNumber(totalUnviewed);
                badge.setBackgroundColor(androidx.core.content.ContextCompat.getColor(this, R.color.missed));
                badge.setBadgeTextColor(android.graphics.Color.WHITE);
            } else {
                navigation.removeBadge(R.id.nav_menu);
            }
        }
    }

    @Override
    public void recreate() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0);
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0);
        } else {
            applyLegacyPendingTransition();
        }
        super.recreate();
    }

    @SuppressWarnings("deprecation")
    private void applyLegacyPendingTransition() {
        overridePendingTransition(0, 0);
    }

    private void checkAndRequestPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            String[] permissions = {
                    Manifest.permission.POST_NOTIFICATIONS
            };

            List<String> permissionsToRequest = new ArrayList<>();

            for (String permission : permissions) {
                if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                    permissionsToRequest.add(permission);
                }
            }

            if (!permissionsToRequest.isEmpty()) {
                int REQUEST_CODE = 123;
                ActivityCompat.requestPermissions(
                        this,
                        permissionsToRequest.toArray(new String[0]),
                        REQUEST_CODE
                );
            }
        }
    }

    public interface OnCalendarMenuClickListener {
        void onAdd();
        void onRestore();
        void onDel();
        void onRecovery();
        void onCancel();
        void onMultiSelect();
    }

    public void showCalendarMenu(OnCalendarMenuClickListener listener) {
        final BottomSheetDialog dialog = new BottomSheetDialog(this, R.style.ThemeOverlay_GachaPoint_BottomSheetDialog);
        dialog.setContentView(R.layout.calendar_more_sheet);

        setDialogClickListener(dialog, R.id.ll_multi_select, listener::onMultiSelect);
        setDialogClickListener(dialog, R.id.ll_add, listener::onAdd);
        setDialogClickListener(dialog, R.id.ll_restore_sub, listener::onRestore);
        setDialogClickListener(dialog, R.id.ll_delete, listener::onDel);
        setDialogClickListener(dialog, R.id.ll_mark_up_missed_day, listener::onRecovery);
        setDialogClickListener(dialog, R.id.ll_cancel_mark, listener::onCancel);

        dialog.show();
    }

    public interface OnPiggyBankMenuClickListener {
        void onAddOnePity();
        void onAddTwoPity();
        void onAddSixPity();
        void onClearAutoProgress();
        void onReset();
    }

    public void showPiggyBankMenu(OnPiggyBankMenuClickListener listener) {
        final BottomSheetDialog dialog = new BottomSheetDialog(this, R.style.ThemeOverlay_GachaPoint_BottomSheetDialog);
        dialog.setContentView(R.layout.piggy_bank_more_sheet);

        setDialogClickListener(dialog, R.id.layoutAddOneGarant, listener::onAddOnePity);
        setDialogClickListener(dialog, R.id.layoutAddTwoGarant, listener::onAddTwoPity);
        setDialogClickListener(dialog, R.id.layoutAddSixGarant, listener::onAddSixPity);
        setDialogClickListener(dialog, R.id.layoutClearAutoProgress, listener::onClearAutoProgress);
        setDialogClickListener(dialog, R.id.layoutResetGoal, listener::onReset);

        dialog.show();
    }

    private void setDialogClickListener(Dialog dialog, int viewId, Runnable action) {
        View view = dialog.findViewById(viewId);
        if (view != null) {
            view.setOnClickListener(v -> {
                action.run();
                dialog.dismiss();
            });
        }
    }

    public MainActivityViewModel getMainActivityViewModel() {
        return viewModel;
    }

    public List<GameType> getEnabledGames() {
        return viewModel != null ? viewModel.getEnabledGames() : Collections.singletonList(GameType.GENSHIN);
    }

    public void refreshGamesConfig() {
        ru.menshovanton.gachapoint.di.DataRevisionManager.getInstance(this).markGamesConfigDirty();
        if (viewModel != null) {
            viewModel.refreshEnabledGames();
        }
        updatePromocodesBadge();
    }

    public GameType getSubType() {
        return viewModel != null ? viewModel.getSubType() : GameType.GENSHIN;
    }

    public void setSubType(GameType value) {
        if (viewModel != null) {
            viewModel.setSubType(value);
        }
    }

    public void setSubType(int code) {
        if (viewModel != null) {
            viewModel.setSubType(code);
        }
    }

    public void restartApp() {
        Intent intent = getPackageManager().getLaunchIntentForPackage(getPackageName());
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finishAffinity();
        } else {
            recreate();
        }
    }
}
