package ru.menshovanton.gachapoint.data.repository;

import android.content.Context;
import android.database.sqlite.SQLiteDatabaseCorruptException;

import androidx.annotation.NonNull;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;

import ru.menshovanton.gachapoint.data.db.AppDatabase;
import ru.menshovanton.gachapoint.data.db.entities.CalendarEntity;
import ru.menshovanton.gachapoint.data.db.entities.CalendarGameStatusEntity;
import ru.menshovanton.gachapoint.data.db.entities.PullEntity;
import ru.menshovanton.gachapoint.data.db.entities.SavingsEntity;
import ru.menshovanton.gachapoint.data.db.entities.SubscriptionEntity;
import ru.menshovanton.gachapoint.data.local.AppLogger;
import ru.menshovanton.gachapoint.di.DataRevisionManager;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.enums.PityStatus;
import ru.menshovanton.gachapoint.domain.models.Date;
import ru.menshovanton.gachapoint.domain.models.Pull;

public class DatabaseRepository {

    public interface Callback<T> {
        void onResult(T result);
    }

    private final Context context;

    public DatabaseRepository(Context context) {
        this.context = context.getApplicationContext();
    }

    private AppDatabase getDb() {
        return AppDatabase.getInstance(context);
    }

    private <T> void queryAsyncSafe(Callable<T> query, Callback<T> callback, T fallback) {
        AppDatabase.getExecutor().execute(() -> {
            T result = fallback;
            try {
                result = query.call();
            } catch (SQLiteDatabaseCorruptException e) {
                AppLogger.e("DatabaseRepository", "CRITICAL: Database corrupted during query!", e);
                handleDatabaseCorruption();
            } catch (OutOfMemoryError oom) {
                AppLogger.e("DatabaseRepository", "CRITICAL: OutOfMemoryError in DB query!", oom);
                System.gc();
            } catch (Throwable t) {
                AppLogger.e("DatabaseRepository", "Unexpected DB error in query", t);
            } finally {
                final T finalResult = result;
                if (callback != null) {
                    AppDatabase.postToMain(() -> callback.onResult(finalResult));
                }
            }
        });
    }

    private void executeAsyncSafe(Runnable task, Runnable onComplete) {
        AppDatabase.getExecutor().execute(() -> {
            try {
                task.run();
            } catch (SQLiteDatabaseCorruptException e) {
                AppLogger.e("DatabaseRepository", "CRITICAL: Database corrupted during write!", e);
                handleDatabaseCorruption();
            } catch (OutOfMemoryError oom) {
                AppLogger.e("DatabaseRepository", "CRITICAL: OutOfMemoryError in DB write!", oom);
                System.gc();
            } catch (Throwable t) {
                AppLogger.e("DatabaseRepository", "Unexpected DB error in write", t);
            } finally {
                if (onComplete != null) {
                    AppDatabase.postToMain(onComplete);
                }
            }
        });
    }

    private void handleDatabaseCorruption() {
        try {
            AppDatabase.destroyInstance();
        } catch (Exception e) {
            AppLogger.e("DatabaseRepository", "Error destroying database instance after corruption", e);
        }
    }

    public void getPullsByBanner(GameType gameType, String bannerType, Callback<List<Pull>> callback) {
        queryAsyncSafe(() -> {
            int code = gameType != null ? gameType.getCode() : GameType.GENSHIN.getCode();
            List<PullEntity> entities = getDb().pullDao().getPulls(code, bannerType);
            List<Pull> pulls = new ArrayList<>(entities.size());
            for (PullEntity entity : entities) {
                pulls.add(entity.toWishModel());
            }
            return pulls;
        }, callback, Collections.emptyList());
    }

    public void getRecentPullsByBanner(GameType gameType, String bannerType, int limit, Callback<List<Pull>> callback) {
        queryAsyncSafe(() -> {
            int code = gameType != null ? gameType.getCode() : GameType.GENSHIN.getCode();
            List<PullEntity> entities = getDb().pullDao().getRecentPulls(code, bannerType, limit);
            List<Pull> pulls = new ArrayList<>(entities.size());
            for (PullEntity entity : entities) {
                pulls.add(entity.toWishModel());
            }
            return pulls;
        }, callback, Collections.emptyList());
    }

    public void getAllPullsForGame(GameType gameType, Callback<List<Pull>> callback) {
        queryAsyncSafe(() -> getAllPullsForGameSync(gameType), callback, Collections.emptyList());
    }

    public List<Pull> getAllPullsForGameSync(GameType gameType) {
        int code = gameType != null ? gameType.getCode() : GameType.GENSHIN.getCode();
        List<PullEntity> entities = getDb().pullDao().getAllPullsForGame(code);
        List<Pull> pulls = new ArrayList<>(entities.size());
        for (PullEntity entity : entities) {
            pulls.add(entity.toWishModel());
        }
        return pulls;
    }

    public void getPullsCountForBanner(GameType gameType, String bannerType, Callback<Integer> callback) {
        queryAsyncSafe(() -> {
            int code = gameType != null ? gameType.getCode() : GameType.GENSHIN.getCode();
            return getDb().pullDao().getPullsCountForBanner(code, bannerType);
        }, callback, 0);
    }

    public void addPulls(String dateTime, String dropType, String dropRare, int count,
                         GameType gameType, String bannerType, boolean isResetPity, PityStatus pityStatus, Runnable onComplete) {
        executeAsyncSafe(() -> {
            int gameCode = gameType != null ? gameType.getCode() : GameType.GENSHIN.getCode();
            String statusStr = pityStatus != null ? pityStatus.name() : "NONE";
            Long maxOrder = getDb().pullDao().getMaxOrderIndex(gameCode, bannerType);
            long baseOrder = (maxOrder != null && maxOrder > 0) ? maxOrder : System.currentTimeMillis();
            List<PullEntity> entities = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                boolean currentReset = isResetPity && (i == count - 1);
                String currentStatus = (i == count - 1) ? statusStr : "NONE";
                long pullOrder = baseOrder + i + 1;
                entities.add(new PullEntity(gameCode, dateTime, dropRare, dropType, bannerType, currentReset, currentStatus, pullOrder));
            }
            getDb().pullDao().insertAll(entities);
            DataRevisionManager.getInstance(context).markPullsDirty();
        }, onComplete);
    }

    public void addPullsBatch(GameType gameType, String bannerType, List<Pull> orderedPulls, Runnable onComplete) {
        if (orderedPulls == null || orderedPulls.isEmpty()) {
            if (onComplete != null) onComplete.run();
            return;
        }
        executeAsyncSafe(() -> {
            AppDatabase db = getDb();
            db.runInTransaction(() -> {
                int gameCode = gameType != null ? gameType.getCode() : GameType.GENSHIN.getCode();
                Long maxOrder = db.pullDao().getMaxOrderIndex(gameCode, bannerType);
                long baseOrder = (maxOrder != null && maxOrder > 0) ? maxOrder : System.currentTimeMillis();
                List<PullEntity> entities = new ArrayList<>(orderedPulls.size());
                for (int i = 0; i < orderedPulls.size(); i++) {
                    Pull pull = orderedPulls.get(i);
                    String statusStr = pull.getPityStatus() != null ? pull.getPityStatus().name() : "NONE";
                    long pullOrder = baseOrder + i + 1;
                    entities.add(new PullEntity(
                            gameCode,
                            pull.getDateTime(),
                            pull.getDropRare(),
                            pull.getDropType(),
                            bannerType,
                            pull.isResetPity(),
                            statusStr,
                            pullOrder
                    ));
                }
                db.pullDao().insertAll(entities);
            });
            DataRevisionManager.getInstance(context).markPullsDirty();
        }, onComplete);
    }

    public void updatePullsOrderBatch(List<Pull> reorderedPulls, Runnable onComplete) {
        if (reorderedPulls == null || reorderedPulls.isEmpty()) {
            if (onComplete != null) onComplete.run();
            return;
        }
        executeAsyncSafe(() -> {
            AppDatabase db = getDb();
            db.runInTransaction(() -> {
                int size = reorderedPulls.size();
                long maxOrder = 0;
                for (int i = 0; i < size; i++) {
                    Pull p = reorderedPulls.get(i);
                    long oi = p.getOrderIndex();
                    if (oi <= 0) oi = p.getId();
                    if (oi > maxOrder) maxOrder = oi;
                }

                long baseOrder = Math.max(maxOrder, (long) size * 10L + 1000L);
                for (int i = 0; i < size; i++) {
                    Pull pull = reorderedPulls.get(i);
                    long newOrder = baseOrder - ((long) i * 10L);
                    if (pull.getOrderIndex() != newOrder) {
                        pull.setOrderIndex(newOrder);
                        db.pullDao().updateOrderIndex(pull.getId(), newOrder);
                    }
                }
            });
            DataRevisionManager.getInstance(context).markPullsDirty();
        }, onComplete);
    }

    public void swapPullsOrder(int id1, long order1, int id2, long order2, Runnable onComplete) {
        executeAsyncSafe(() -> {
            getDb().pullDao().updateOrderIndex(id1, order2);
            getDb().pullDao().updateOrderIndex(id2, order1);
            DataRevisionManager.getInstance(context).markPullsDirty();
        }, onComplete);
    }

    public void addPulls(String dateTime, String dropType, String dropRare, int count,
                         GameType gameType, String bannerType, boolean isResetPity, Runnable onComplete) {
        addPulls(dateTime, dropType, dropRare, count, gameType, bannerType, isResetPity, PityStatus.NONE, onComplete);
    }

    public void updatePull(int id, String dateTime, String dropType, String dropRare,
                           GameType gameType, String bannerType, boolean isResetPity, PityStatus pityStatus, Runnable onComplete) {
        executeAsyncSafe(() -> {
            String statusStr = pityStatus != null ? pityStatus.name() : "NONE";
            getDb().pullDao().updatePullFields(id, dateTime, dropType, dropRare, bannerType, isResetPity, statusStr);
            DataRevisionManager.getInstance(context).markPullsDirty();
        }, onComplete);
    }

    public void updatePull(int id, String dateTime, String dropType, String dropRare,
                           GameType gameType, String bannerType, boolean isResetPity, Runnable onComplete) {
        updatePull(id, dateTime, dropType, dropRare, gameType, bannerType, isResetPity, PityStatus.NONE, onComplete);
    }

    public void deletePull(int id, Runnable onComplete) {
        executeAsyncSafe(() -> {
            getDb().pullDao().deletePull(id);
            DataRevisionManager.getInstance(context).markPullsDirty();
        }, onComplete);
    }

    static final int DELETE_BATCH_SIZE = 500;

    static List<List<Integer>> chunkIds(@NonNull List<Integer> ids) {
        List<List<Integer>> chunks = new ArrayList<>();
        for (int i = 0; i < ids.size(); i += DatabaseRepository.DELETE_BATCH_SIZE) {
            chunks.add(ids.subList(i, Math.min(i + DatabaseRepository.DELETE_BATCH_SIZE, ids.size())));
        }
        return chunks;
    }

    public void deletePullsBatch(List<Integer> ids, Runnable onComplete) {
        if (ids == null || ids.isEmpty()) {
            if (onComplete != null) {
                AppDatabase.postToMain(onComplete);
            }
            return;
        }
        executeAsyncSafe(() -> {
            getDb().runInTransaction(() -> {
                for (List<Integer> chunk : chunkIds(ids)) {
                    getDb().pullDao().deletePullsBatch(chunk);
                }
            });
            DataRevisionManager.getInstance(context).markPullsDirty();
        }, onComplete);
    }

    public void hasDataForYear(int year, Callback<Boolean> callback) {
        queryAsyncSafe(() -> getDb().calendarDao().getYearEntriesCount(year) > 0, callback, false);
    }

    public void saveCalendarEntities(List<CalendarEntity> entities, Runnable onComplete) {
        executeAsyncSafe(() -> getDb().calendarDao().insertCalendarDays(entities), onComplete);
    }

    public void getMonthCalendarData(int year, int month, GameType gameType, Callback<List<Date>> callback) {
        queryAsyncSafe(() -> {
            int code = gameType != null ? gameType.getCode() : GameType.GENSHIN.getCode();
            return getDb().calendarDao().getCalendarForMonth(year, month, code);
        }, callback, Collections.emptyList());
    }

    public void getDayCalendarData(int year, int dayOfYear, GameType gameType, Callback<Date> callback) {
        queryAsyncSafe(() -> {
            int code = gameType != null ? gameType.getCode() : GameType.GENSHIN.getCode();
            return getDb().calendarDao().getDay(year, dayOfYear, code);
        }, callback, null);
    }

    public void getDaysRangeData(int year, int startDay, int endDay, GameType gameType, Callback<List<Date>> callback) {
        queryAsyncSafe(() -> {
            int code = gameType != null ? gameType.getCode() : GameType.GENSHIN.getCode();
            return getDb().calendarDao().getDaysRange(year, startDay, endDay, code);
        }, callback, Collections.emptyList());
    }

    public void updateCalendarDay(int year, int dayOfYear, GameType gameType, int status, int subDaysRemaining, Runnable onComplete) {
        setCalendarDaySubscriptionStatus(year, dayOfYear, gameType, status, subDaysRemaining, onComplete);
    }

    public void setCalendarDayDailyStatus(int year, int dayOfYear, GameType gameType, int dailyStatus, Runnable onComplete) {
        executeAsyncSafe(() -> {
            if (gameType != null) {
                CalendarGameStatusEntity entity = getDb().calendarDao().getGameStatus(year, dayOfYear, gameType.getCode());
                if (entity == null) {
                    entity = new CalendarGameStatusEntity(year, dayOfYear, gameType.getCode(), 0, 0, dailyStatus);
                } else {
                    entity.dailyStatus = dailyStatus;
                }
                getDb().calendarDao().insertOrUpdateGameStatus(entity);
                DataRevisionManager.getInstance(context).markTrackerDirty();
            }
        }, onComplete);
    }

    public void setCalendarDaySubscriptionStatus(int year, int dayOfYear, GameType gameType, int status, int subDaysRemaining, Runnable onComplete) {
        executeAsyncSafe(() -> {
            if (gameType != null) {
                CalendarGameStatusEntity entity = getDb().calendarDao().getGameStatus(year, dayOfYear, gameType.getCode());
                if (entity == null) {
                    entity = new CalendarGameStatusEntity(year, dayOfYear, gameType.getCode(), status, subDaysRemaining, 0);
                } else {
                    entity.status = status;
                    entity.subDaysRemaining = subDaysRemaining;
                }
                getDb().calendarDao().insertOrUpdateGameStatus(entity);
                DataRevisionManager.getInstance(context).markTrackerDirty();
            }
        }, onComplete);
    }

    public void updateSubscribeDaysBatch(List<CalendarGameStatusEntity> statusEntities, Runnable onComplete) {
        executeAsyncSafe(() -> {
            getDb().calendarDao().updateSubscribeDaysTransaction(statusEntities);
            DataRevisionManager.getInstance(context).markTrackerDirty();
        }, onComplete);
    }

    private static long dayKey(int year, int dayOfYear) {
        return ((long) year << 16) | (dayOfYear & 0xFFFFL);
    }

    private java.util.Map<Long, CalendarGameStatusEntity> loadExistingStatusesMap(
            AppDatabase db, int gameTypeCode, List<Integer> years
    ) {
        int minYear = Integer.MAX_VALUE;
        int maxYear = Integer.MIN_VALUE;
        for (int y : years) {
            if (y < minYear) minYear = y;
            if (y > maxYear) maxYear = y;
        }
        List<CalendarGameStatusEntity> existing = db.calendarDao().getGameStatusesInYearRange(gameTypeCode, minYear, maxYear);
        java.util.Map<Long, CalendarGameStatusEntity> map = new java.util.HashMap<>(existing != null ? existing.size() : 0);
        if (existing != null) {
            for (CalendarGameStatusEntity e : existing) {
                map.put(dayKey(e.year, e.dayOfYear), e);
            }
        }
        return map;
    }

    public void setCalendarDaysDailyStatusBatch(List<Integer> years, List<Integer> daysOfYear, GameType gameType, int dailyStatus, Runnable onComplete) {
        executeAsyncSafe(() -> {
            if (gameType != null && years != null && daysOfYear != null && !years.isEmpty() && years.size() == daysOfYear.size()) {
                int gameTypeCode = gameType.getCode();
                AppDatabase db = getDb();
                db.runInTransaction(() -> {
                    java.util.Map<Long, CalendarGameStatusEntity> existingMap = loadExistingStatusesMap(db, gameTypeCode, years);
                    List<CalendarGameStatusEntity> entities = new ArrayList<>(years.size());
                    for (int i = 0; i < years.size(); i++) {
                        int y = years.get(i);
                        int d = daysOfYear.get(i);
                        CalendarGameStatusEntity entity = existingMap.get(dayKey(y, d));
                        if (entity == null) {
                            entity = new CalendarGameStatusEntity(y, d, gameTypeCode, 0, 0, dailyStatus);
                        } else {
                            entity.dailyStatus = dailyStatus;
                        }
                        entities.add(entity);
                    }
                    db.calendarDao().insertOrUpdateGameStatusBatch(entities);
                });
                DataRevisionManager.getInstance(context).markTrackerDirty();
            }
        }, onComplete);
    }

    public void setCalendarDaysSubscriptionStatusBatch(List<Integer> years, List<Integer> daysOfYear, GameType gameType, int status, Runnable onComplete) {
        executeAsyncSafe(() -> {
            if (gameType != null && years != null && daysOfYear != null && !years.isEmpty() && years.size() == daysOfYear.size()) {
                int gameTypeCode = gameType.getCode();
                AppDatabase db = getDb();
                db.runInTransaction(() -> {
                    long minEpoch = Long.MAX_VALUE;
                    long maxEpoch = Long.MIN_VALUE;
                    long[] epochs = new long[years.size()];
                    for (int i = 0; i < years.size(); i++) {
                        long ep = LocalDate.ofYearDay(years.get(i), daysOfYear.get(i)).toEpochDay();
                        epochs[i] = ep;
                        if (ep < minEpoch) minEpoch = ep;
                        if (ep > maxEpoch) maxEpoch = ep;
                    }
                    List<SubscriptionEntity> subs = db.subscriptionDao().getSubscriptionsInRange(gameTypeCode, minEpoch, maxEpoch);
                    java.util.Map<Long, CalendarGameStatusEntity> existingMap = loadExistingStatusesMap(db, gameTypeCode, years);
                    List<CalendarGameStatusEntity> entities = new ArrayList<>(years.size());
                    for (int i = 0; i < years.size(); i++) {
                        int y = years.get(i);
                        int d = daysOfYear.get(i);
                        long epoch = epochs[i];
                        int subDaysRemaining = 0;
                        if (subs != null) {
                            for (SubscriptionEntity sub : subs) {
                                if (epoch >= sub.startDate && epoch <= sub.endDate) {
                                    subDaysRemaining = Math.max(0, (int) (sub.endDate - epoch + 1));
                                    break;
                                }
                            }
                        }
                        CalendarGameStatusEntity entity = existingMap.get(dayKey(y, d));
                        if (entity == null) {
                            entity = new CalendarGameStatusEntity(y, d, gameTypeCode, status, subDaysRemaining, 0);
                        } else {
                            entity.status = status;
                            entity.subDaysRemaining = subDaysRemaining;
                        }
                        entities.add(entity);
                    }
                    db.calendarDao().insertOrUpdateGameStatusBatch(entities);
                });
                DataRevisionManager.getInstance(context).markTrackerDirty();
            }
        }, onComplete);
    }

    public void clearCalendarStatusesInRange(GameType gameType, LocalDate startDate, LocalDate endDate, Runnable onComplete) {
        executeAsyncSafe(() -> {
            if (gameType != null && startDate != null && endDate != null) {
                int gameCode = gameType.getCode();
                int startYear = startDate.getYear();
                int endYear = endDate.getYear();

                if (startYear == endYear) {
                    getDb().calendarDao().resetStatusesInRangeSameYear(gameCode, startYear, startDate.getDayOfYear(), endDate.getDayOfYear());
                } else {
                    getDb().calendarDao().resetStatusesInRangeSameYear(gameCode, startYear, startDate.getDayOfYear(), startDate.lengthOfYear());
                    for (int y = startYear + 1; y < endYear; y++) {
                        getDb().calendarDao().resetStatusesInRangeSameYear(gameCode, y, 1, LocalDate.of(y, 1, 1).lengthOfYear());
                    }
                    getDb().calendarDao().resetStatusesInRangeSameYear(gameCode, endYear, 1, endDate.getDayOfYear());
                }
                DataRevisionManager.getInstance(context).markTrackerDirty();
            }
        }, onComplete);
    }

    public void getActiveSubscription(GameType gameType, long epochDay, Callback<SubscriptionEntity> callback) {
        queryAsyncSafe(() -> {
            int code = gameType != null ? gameType.getCode() : GameType.GENSHIN.getCode();
            return getDb().subscriptionDao().getActiveOrUpcomingSubscription(code, epochDay);
        }, callback, null);
    }

    public void getSubscriptionsCountForGame(GameType gameType, Callback<Integer> callback) {
        queryAsyncSafe(() -> {
            int code = gameType != null ? gameType.getCode() : GameType.GENSHIN.getCode();
            return getDb().subscriptionDao().getSubscriptionsCountForGame(code);
        }, callback, 0);
    }

    public void getSubscriptionsInRange(GameType gameType, long startEpoch, long endEpoch, Callback<List<SubscriptionEntity>> callback) {
        queryAsyncSafe(() -> {
            int code = gameType != null ? gameType.getCode() : GameType.GENSHIN.getCode();
            return getDb().subscriptionDao().getSubscriptionsInRange(code, startEpoch, endEpoch);
        }, callback, Collections.emptyList());
    }

    public void getAllSubscriptions(GameType gameType, Callback<List<SubscriptionEntity>> callback) {
        queryAsyncSafe(() -> {
            int code = gameType != null ? gameType.getCode() : GameType.GENSHIN.getCode();
            return getDb().subscriptionDao().getAllSubscriptionsForGame(code);
        }, callback, Collections.emptyList());
    }

    public void insertSubscription(SubscriptionEntity entity, Callback<Long> callback) {
        queryAsyncSafe(() -> {
            long id = getDb().subscriptionDao().insert(entity);
            DataRevisionManager.getInstance(context).markTrackerDirty();
            return id;
        }, callback, -1L);
    }

    public void updateSubscription(SubscriptionEntity entity, Runnable onComplete) {
        executeAsyncSafe(() -> {
            getDb().subscriptionDao().update(entity);
            DataRevisionManager.getInstance(context).markTrackerDirty();
        }, onComplete);
    }

    public void deleteSubscription(SubscriptionEntity entity, Runnable onComplete) {
        executeAsyncSafe(() -> {
            getDb().subscriptionDao().delete(entity);
            DataRevisionManager.getInstance(context).markTrackerDirty();
        }, onComplete);
    }

    public void syncGames(Runnable onComplete) {
        executeAsyncSafe(() -> getDb().syncGames(), onComplete);
    }

    public void getCompletedDailiesCount(GameType gameType, Callback<Integer> callback) {
        queryAsyncSafe(() -> {
            if (gameType != null) {
                return getDb().calendarDao().getCompletedDailiesCount(gameType.getCode());
            }
            return 0;
        }, callback, 0);
    }

    public void getCompletedDailiesCountInRange(GameType gameType, int year, int startDay, int endDay, Callback<Integer> callback) {
        queryAsyncSafe(() -> {
            if (gameType != null) {
                return getDb().calendarDao().getCompletedDailiesCountInRange(gameType.getCode(), year, startDay, endDay);
            }
            return 0;
        }, callback, 0);
    }

    public void getClaimedSubscriptionsCount(GameType gameType, Callback<Integer> callback) {
        queryAsyncSafe(() -> {
            if (gameType != null) {
                LocalDate today = LocalDate.now();
                return getDb().calendarDao().getClaimedSubscriptionsCount(
                        gameType.getCode(),
                        today.getYear(),
                        today.getDayOfYear()
                );
            }
            return 0;
        }, callback, 0);
    }

    public void getSavings(GameType gameType, Callback<SavingsEntity> callback) {
        queryAsyncSafe(() -> {
            if (gameType != null) {
                return getDb().savingsDao().getSavings(gameType.getCode());
            }
            return null;
        }, callback, null);
    }

    public void getAllSavings(Callback<List<SavingsEntity>> callback) {
        queryAsyncSafe(() -> getDb().savingsDao().getAllSavings(), callback, Collections.emptyList());
    }

    public void saveSavingsTarget(GameType gameType, int target, Runnable onComplete) {
        executeAsyncSafe(() -> {
            if (gameType != null) {
                getDb().savingsDao().updateTarget(gameType.getCode(), target);
                DataRevisionManager.getInstance(context).markPiggyBankDirty();
            }
        }, onComplete);
    }

    public void saveSavingsManualProgress(GameType gameType, int progress, Runnable onComplete) {
        executeAsyncSafe(() -> {
            if (gameType != null) {
                getDb().savingsDao().updateManualProgress(gameType.getCode(), progress);
                DataRevisionManager.getInstance(context).markPiggyBankDirty();
            }
        }, onComplete);
    }

    public void saveSavingsManualGems(GameType gameType, int gems, Runnable onComplete) {
        executeAsyncSafe(() -> {
            if (gameType != null) {
                getDb().savingsDao().updateManualGems(gameType.getCode(), gems);
                DataRevisionManager.getInstance(context).markPiggyBankDirty();
            }
        }, onComplete);
    }

    public void saveSavingsManual(GameType gameType, int progress, int gems, Runnable onComplete) {
        executeAsyncSafe(() -> {
            if (gameType != null) {
                getDb().savingsDao().updateManualProgressAndGems(gameType.getCode(), progress, gems);
                DataRevisionManager.getInstance(context).markPiggyBankDirty();
            }
        }, onComplete);
    }

    public void saveSavingsSubsProgress(GameType gameType, int progress, Runnable onComplete) {
        executeAsyncSafe(() -> {
            if (gameType != null) {
                getDb().savingsDao().updateSubsProgress(gameType.getCode(), progress);
                DataRevisionManager.getInstance(context).markPiggyBankDirty();
            }
        }, onComplete);
    }

    public void saveSavingsDailiesProgress(GameType gameType, int progress, Runnable onComplete) {
        executeAsyncSafe(() -> {
            if (gameType != null) {
                getDb().savingsDao().updateDailiesProgress(gameType.getCode(), progress);
                DataRevisionManager.getInstance(context).markPiggyBankDirty();
            }
        }, onComplete);
    }

    public void saveAllSavingsProgress(GameType gameType, int manual, int subs, int dailies, int manualGems, Runnable onComplete) {
        executeAsyncSafe(() -> {
            if (gameType != null) {
                getDb().savingsDao().updateAllProgress(gameType.getCode(), manual, subs, dailies, manualGems);
                DataRevisionManager.getInstance(context).markPiggyBankDirty();
            }
        }, onComplete);
    }

    public void resetSavings(GameType gameType, Runnable onComplete) {
        executeAsyncSafe(() -> {
            if (gameType != null) {
                getDb().savingsDao().reset(gameType.getCode());
                DataRevisionManager.getInstance(context).markPiggyBankDirty();
            }
        }, onComplete);
    }
}
