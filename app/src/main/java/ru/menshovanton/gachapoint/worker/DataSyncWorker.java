package ru.menshovanton.gachapoint.worker;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import ru.menshovanton.gachapoint.App;
import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.data.local.AppLogger;
import ru.menshovanton.gachapoint.data.local.Preferences;
import ru.menshovanton.gachapoint.data.repository.BannerScheduleRepository;
import ru.menshovanton.gachapoint.data.repository.PromocodeRepository;
import ru.menshovanton.gachapoint.di.AppContainer;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.models.BannerScheduleItem;
import ru.menshovanton.gachapoint.domain.models.PromoCode;
import ru.menshovanton.gachapoint.ui.main.MainActivityView;

public class DataSyncWorker extends Worker {

    public static final String WORK_NAME = "GachaPointDataSyncWorker";
    public static final String CHANNEL_BANNERS = "channel_banners";
    private static final String NOTIFICATION_GROUP_BANNERS = "ru.menshovanton.gachapoint.BANNERS";
    private static final String NOTIFICATION_GROUP_PROMOS = "ru.menshovanton.gachapoint.PROMOS";

    public DataSyncWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
    }

    public static void enqueuePeriodicWork(@NonNull Context context) {
        try {
            Constraints constraints = new Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build();

            PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(
                    DataSyncWorker.class,
                    3, TimeUnit.HOURS,
                    30, TimeUnit.MINUTES
            )
                    .setConstraints(constraints)
                    .build();

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
            );
            AppLogger.i("DataSyncWorker", "Periodic data sync work enqueued successfully (every 3h with network constraint).");
        } catch (Exception e) {
            AppLogger.e("DataSyncWorker", "Failed to enqueue periodic data sync work", e);
        }
    }

    @NonNull
    @Override
    public Result doWork() {
        Context context = getApplicationContext();
        AppContainer container = context instanceof App ? ((App) context).getAppContainer() : null;
        Preferences prefs = container != null ? container.getPreferences() : new Preferences(context);

        if (!prefs.getBooleanPreference(Preferences.ALLOW_NOTIFICATIONS, true)) {
            AppLogger.d("DataSyncWorker", "Notifications disabled in settings. Skipping background notifications.");
            return Result.success();
        }
        if (!prefs.isNotifyPromocodesEnabled() && !prefs.isNotifyBannersEnabled()) {
            AppLogger.d("DataSyncWorker", "Promocode and banner notifications disabled. Skipping background sync.");
            return Result.success();
        }

        try {
            createChannels(context);
            checkPromocodes(context, prefs);
            checkBanners(context, prefs);
            return Result.success();
        } catch (Exception e) {
            AppLogger.e("DataSyncWorker", "Error during background sync work", e);
            if (getRunAttemptCount() >= 3) {
                return Result.failure();
            }
            return Result.retry();
        }
    }

    private void createChannels(Context context) {
        DailyNotificationWorker.createNotificationChannels(context);
        PromocodeSyncTask.createNotificationChannel(context);

        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            NotificationChannel bannerChannel = new NotificationChannel(
                    CHANNEL_BANNERS,
                    context.getString(R.string.channel_banners_name),
                    NotificationManager.IMPORTANCE_DEFAULT
            );
            bannerChannel.setDescription(context.getString(R.string.channel_banners_desc));
            bannerChannel.enableVibration(true);
            nm.createNotificationChannel(bannerChannel);
        }
    }

    public static void checkStreamPromocodesSync(@NonNull Context context) {
        Context appContext = context.getApplicationContext();
        AppContainer container = appContext instanceof App ? ((App) appContext).getAppContainer() : null;
        Preferences prefs = container != null ? container.getPreferences() : new Preferences(appContext);
        if (!prefs.getBooleanPreference(Preferences.ALLOW_NOTIFICATIONS, true)
                || !prefs.isNotifyPromocodesEnabled()) {
            return;
        }
        DailyNotificationWorker.createNotificationChannels(appContext);
        PromocodeSyncTask.createNotificationChannel(appContext);

        PromocodeRepository repo = container != null
                ? container.getPromocodeRepository()
                : PromocodeRepository.getInstance(appContext);
        List<PromoCode> unnotifiedStream = repo.getUnnotifiedStreamCodes();
        if (unnotifiedStream != null) {
            for (PromoCode code : unnotifiedStream) {
                GameType game = GameType.fromId(code.getGameType());
                if (game == null || !prefs.isGameEnabled(game)) {
                    continue;
                }
                if (hasNotificationPermission(appContext)) {
                    showCodeNotification(appContext, code, true);
                    repo.markAsNotified(code.getId());
                }
            }
        }
    }

    private void checkPromocodes(Context context, Preferences prefs) {
        if (!prefs.isNotifyPromocodesEnabled()) {
            return;
        }
        AppContainer container = context instanceof App ? ((App) context).getAppContainer() : null;
        PromocodeRepository repo = container != null
                ? container.getPromocodeRepository()
                : PromocodeRepository.getInstance(context);
        List<PromoCode> unnotifiedStream = repo.getUnnotifiedStreamCodes();

        if (unnotifiedStream != null) {
            for (PromoCode code : unnotifiedStream) {
                GameType game = GameType.fromId(code.getGameType());
                if (game == null || !prefs.isGameEnabled(game)) {
                    continue;
                }
                if (hasNotificationPermission(context)) {
                    showCodeNotification(context, code, true);
                    repo.markAsNotified(code.getId());
                }
            }
        }

        List<PromoCode> allCodes = repo.getPromoCodes(null, false);
        Instant now = Instant.now();
        Map<GameType, List<PromoCode>> expiringByGame = new LinkedHashMap<>();

        for (PromoCode code : allCodes) {
            if (!code.isActive() || code.isRedeemed() || code.isExpiredByUser() || code.isPermanent()) {
                continue;
            }

            GameType game = GameType.fromId(code.getGameType());
            if (game == null || !prefs.isGameEnabled(game)) {
                continue;
            }

            String expiresAtStr = code.getExpiresAt();
            if (expiresAtStr == null || expiresAtStr.isEmpty()) {
                continue;
            }

            try {
                Instant expiry = Instant.parse(expiresAtStr);
                Duration diff = Duration.between(now, expiry);

                if (!diff.isNegative() && !diff.isZero() && diff.toHours() < 24) {
                    String notifyKey = "notified_expiring_" + code.getId();
                    if (!prefs.getStringPreference(notifyKey, "").equals(expiresAtStr)) {
                        expiringByGame.computeIfAbsent(game, k -> new ArrayList<>()).add(code);
                    }
                }
            } catch (Exception ignored) {}
        }

        if (!expiringByGame.isEmpty() && hasNotificationPermission(context)) {
            for (Map.Entry<GameType, List<PromoCode>> entry : expiringByGame.entrySet()) {
                List<PromoCode> codes = entry.getValue();
                if (codes.size() == 1) {
                    showCodeNotification(context, codes.get(0), false);
                } else {
                    showExpiringCodesSummaryNotification(context, entry.getKey(), codes);
                }
                for (PromoCode c : codes) {
                    if (c.getExpiresAt() != null) {
                        prefs.saveStringPreference("notified_expiring_" + c.getId(), c.getExpiresAt());
                    }
                }
            }
        }
    }

    private void checkBanners(Context context, Preferences prefs) {
        if (!prefs.isNotifyBannersEnabled()) {
            return;
        }
        AppContainer container = context instanceof App ? ((App) context).getAppContainer() : null;
        BannerScheduleRepository bannerRepo = container != null
                ? container.getBannerScheduleRepository()
                : BannerScheduleRepository.getInstance(context);
        bannerRepo.reload(false);

        LocalDate today = LocalDate.now();
        DateTimeFormatter fmt = DateTimeFormatter.ISO_LOCAL_DATE;

        for (GameType game : prefs.getEnabledGames()) {
            List<BannerScheduleItem> banners = bannerRepo.getBanners(game);

            for (BannerScheduleItem banner : banners) {
                String bannerId = banner.getId();
                if (bannerId.isEmpty()) {
                    continue;
                }
                LocalDate start = null;
                LocalDate end = null;
                try {
                    start = LocalDate.parse(banner.getStartDate(), fmt);
                    end = LocalDate.parse(banner.getEndDate(), fmt);
                } catch (Exception ignored) {}

                if (start == null || end == null) continue;

                String gameTitle = context.getString(game.getDisplayNameResId());
                String heroes = String.join(", ", banner.getFeaturedFiveStars(context));
                long daysUntil = ChronoUnit.DAYS.between(today, start);

                if ("ANNOUNCED".equalsIgnoreCase(banner.getStatus()) && today.isBefore(start)) {
                    if (!prefs.isBannerNotifiedAnnounced(bannerId)) {
                        if (daysUntil <= 7 && hasNotificationPermission(context)) {
                            String title = context.getString(R.string.notification_banner_announced_title, gameTitle);
                            String phaseStr = context.getString(R.string.banner_phase_format, banner.getPhase());
                            String text = "v" + banner.getVersion() + " (" + phaseStr + "): " + heroes;
                            showBannerNotification(context, banner, title, text, bannerId.hashCode() + 1);
                            prefs.setBannerNotifiedAnnounced(bannerId);
                        }
                    }
                }

                if (daysUntil == 1) {
                    if (!prefs.isBannerNotifiedUpcoming(bannerId)) {
                        if (hasNotificationPermission(context)) {
                            String title = context.getString(R.string.notification_banner_upcoming_title, gameTitle);
                            String text = heroes + " (" + banner.getStartDate() + " — " + banner.getEndDate() + ")";
                            showBannerNotification(context, banner, title, text, bannerId.hashCode() + 2);
                            prefs.setBannerNotifiedUpcoming(bannerId);
                        }
                    }
                }

                boolean isLive = !today.isBefore(start) && !today.isAfter(end);
                if (isLive && "CURRENT".equalsIgnoreCase(banner.getStatus())) {
                    if (!prefs.isBannerNotifiedActive(bannerId)) {
                        if (today.isEqual(start) && hasNotificationPermission(context)) {
                            String title = context.getString(R.string.notification_banner_active_title, gameTitle);
                            String text = context.getString(R.string.notification_banner_active_text, heroes);
                            showBannerNotification(context, banner, title, text, bannerId.hashCode() + 3);
                            prefs.setBannerNotifiedActive(bannerId);
                        }
                    }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private static void showCodeNotification(Context context, PromoCode code, boolean isStream) {
        GameType game = GameType.fromId(code.getGameType());
        String gameTitle = game != null ? context.getString(game.getDisplayNameResId()) : "";

        Intent intent = new Intent(context, MainActivityView.class);
        intent.putExtra("navigate_to", "promocodes");
        intent.putExtra("game_type", code.getGameType());
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        PendingIntent pi = PendingIntent.getActivity(
                context,
                code.getId().hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        String title = isStream
                ? context.getString(R.string.promocode_stream_push_title, gameTitle)
                : context.getString(R.string.notification_hot_code_title, gameTitle, code.getCode());

        String content = isStream
                ? context.getString(R.string.promocode_stream_push_text, code.getCode(), code.getRewardsDescription(context))
                : context.getString(R.string.notification_hot_code_desc);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, PromocodeSyncTask.CHANNEL_PROMOCODES)
                .setSmallIcon(R.drawable.icon_notification)
                .setContentTitle(title)
                .setContentText(content)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(content))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .setGroup(NOTIFICATION_GROUP_PROMOS);

        if (hasNotificationPermission(context)) {
            NotificationManagerCompat.from(context).notify(code.getId().hashCode(), builder.build());
        }
    }

    @SuppressLint("MissingPermission")
    private static void showExpiringCodesSummaryNotification(
            Context context,
            GameType game,
            List<PromoCode> codes
    ) {
        String gameTitle = context.getString(game.getDisplayNameResId());
        StringBuilder codeNames = new StringBuilder();
        for (int i = 0; i < codes.size(); i++) {
            if (i > 0) {
                codeNames.append(", ");
            }
            codeNames.append(codes.get(i).getCode());
        }

        Intent intent = new Intent(context, MainActivityView.class);
        intent.putExtra("navigate_to", "promocodes");
        intent.putExtra("game_type", game.getId());
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        int notifId = ("hot_summary_" + game.name()).hashCode();
        PendingIntent pi = PendingIntent.getActivity(
                context,
                notifId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        String title = context.getString(R.string.notification_hot_codes_summary_title, gameTitle, codes.size());
        String content = context.getString(R.string.notification_hot_codes_summary_desc, codeNames.toString());

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, PromocodeSyncTask.CHANNEL_PROMOCODES)
                .setSmallIcon(R.drawable.icon_notification)
                .setContentTitle(title)
                .setContentText(content)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(content))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .setGroup(NOTIFICATION_GROUP_PROMOS);

        if (hasNotificationPermission(context)) {
            NotificationManagerCompat.from(context).notify(notifId, builder.build());
        }
    }

    @SuppressLint("MissingPermission")
    private void showBannerNotification(Context context, BannerScheduleItem banner, String title, String text, int notifId) {
        Intent intent = new Intent(context, MainActivityView.class);
        intent.putExtra("navigate_to", "banners");
        intent.putExtra("game_type", banner.getGameType());
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        PendingIntent pi = PendingIntent.getActivity(
                context,
                notifId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_BANNERS)
                .setSmallIcon(R.drawable.icon_notification)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .setGroup(NOTIFICATION_GROUP_BANNERS);

        if (hasNotificationPermission(context)) {
            NotificationManagerCompat.from(context).notify(notifId, builder.build());
        }
    }

    public static boolean hasNotificationPermission(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }
}
