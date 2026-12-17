package ru.menshovanton.gachapoint.domain.calculator;

import androidx.annotation.NonNull;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import ru.menshovanton.gachapoint.data.db.entities.SubscriptionEntity;
import ru.menshovanton.gachapoint.domain.enums.BannerType;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.enums.PityStatus;
import ru.menshovanton.gachapoint.domain.enums.RareType;
import ru.menshovanton.gachapoint.domain.models.BannerInfo;
import ru.menshovanton.gachapoint.domain.models.CatalogItem;
import ru.menshovanton.gachapoint.domain.models.Pull;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.BannerFilter;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.CharacterRecords;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.EconomyStatisticsData;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.FiveStarDropItem;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.LuckAssessment;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.MonthlyPullStat;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.PityBucket;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.PullsStatisticsData;

public final class StatisticsCalculator {

    @FunctionalInterface
    public interface CatalogItemResolver {
        CatalogItem resolve(GameType gameType, String name);
    }

    private static final class MutableFreq {
        final String displayName;
        final CatalogItem catalogItem;
        int count;

        MutableFreq(String displayName, CatalogItem catalogItem) {
            this.displayName = displayName;
            this.catalogItem = catalogItem;
        }
    }

    private static final class MutableMonth {
        int total;
        int fiveStar;
        int fourStar;
    }

    private static final class IndexedFiveStar {
        final FiveStarDropItem drop;
        final long epochSeconds;
        final long orderIndex;
        final int id;

        IndexedFiveStar(FiveStarDropItem drop, long epochSeconds, long orderIndex, int id) {
            this.drop = drop;
            this.epochSeconds = epochSeconds;
            this.orderIndex = orderIndex;
            this.id = id;
        }
    }

    private StatisticsCalculator() {}

    public static PullsStatisticsData calculatePullsStatistics(
            GameType gameType,
            List<Pull> rawPulls,
            BannerFilter filter,
            CatalogItemResolver catalogResolver
    ) {
        GameType safeGame = gameType != null ? gameType : GameType.GENSHIN;
        BannerFilter safeFilter = filter != null ? filter : BannerFilter.all();

        List<Pull> chronological = new ArrayList<>();
        if (rawPulls != null) {
            chronological.addAll(rawPulls);
        }
        chronological.sort(Comparator
                .comparingLong(Pull::getOrderIndex)
                .thenComparingInt(Pull::getId));

        Map<String, Integer> allBannerCounts = new LinkedHashMap<>();
        for (BannerInfo info : safeGame.getBanners()) {
            allBannerCounts.put(info.getDbKey(), 0);
        }
        for (Pull pull : chronological) {
            String bKey = resolveBannerKey(pull);
            allBannerCounts.compute(bKey, (k, c) -> (c != null ? c : 0) + 1);
        }

        List<BannerFilter> availableFilters = BannerFilter.availableFilters(safeGame, allBannerCounts);

        int totalPulls = 0;
        int c5 = 0;
        int c4 = 0;
        int c3 = 0;
        int win5050 = 0;
        int loss5050 = 0;
        int guaranteedCount = 0;

        int bestWinStreak = 0;
        int currentStreak = 0;

        Map<String, Integer> bannerRunningCounters = new HashMap<>();
        Map<String, Boolean> bannerGuaranteedState = new HashMap<>();
        Map<String, Integer> filteredBannerCounts = new LinkedHashMap<>();
        for (BannerInfo info : safeGame.getBanners()) {
            filteredBannerCounts.put(info.getDbKey(), 0);
        }

        List<FiveStarDropItem> chronologicalFiveStars = new ArrayList<>();
        List<IndexedFiveStar> indexedFiveStars = new ArrayList<>();
        List<BannerInfo> fiveStarBanners = new ArrayList<>();
        Map<String, MutableFreq> fiveStarFreq = new LinkedHashMap<>();
        Map<String, MutableFreq> fourStarFreq = new LinkedHashMap<>();
        Map<YearMonth, MutableMonth> monthMap = new HashMap<>();
        Map<String, CatalogItem> localCatalogCache = new HashMap<>();
        Map<String, YearMonth> localDateCache = new HashMap<>();
        YearMonth minMonth = null;
        YearMonth maxMonth = null;

        String targetBannerKey = safeFilter.isAll() ? null : safeFilter.getDbKey();

        for (Pull pull : chronological) {
            String bKey = resolveBannerKey(pull);
            if (targetBannerKey != null && !targetBannerKey.equals(bKey)) {
                continue;
            }

            totalPulls++;
            filteredBannerCounts.compute(bKey, (k, fbCount) -> (fbCount != null ? fbCount : 0) + 1);

            Integer runningObj = bannerRunningCounters.get(bKey);
            int runningPity = (runningObj != null ? runningObj : 0) + 1;

            RareType rarity = RareType.from(pull.getDropRare(), safeGame);
            BannerInfo bannerInfo = safeGame.getBannerInfo(bKey);
            boolean bannerHas5050 = bannerInfo != null && bannerInfo.hasFiftyFifty();
            int softPity = bannerInfo != null ? bannerInfo.getSoftPityStart5Star() : 74;

            String rawDate = pull.getDateTime();
            YearMonth ym = null;
            if (rawDate != null && rawDate.length() >= 10) {
                String dateKey = rawDate.substring(0, 10);
                if (localDateCache.containsKey(dateKey)) {
                    ym = localDateCache.get(dateKey);
                } else {
                    ym = parseYearMonth(dateKey);
                    localDateCache.put(dateKey, ym);
                }
            }
            if (ym != null) {
                MutableMonth mm = monthMap.get(ym);
                if (mm == null) {
                    mm = new MutableMonth();
                    monthMap.put(ym, mm);
                }
                mm.total++;
                if (rarity == RareType.LEGENDARY) {
                    mm.fiveStar++;
                } else if (rarity == RareType.EPIC) {
                    mm.fourStar++;
                }
                if (minMonth == null || ym.isBefore(minMonth)) minMonth = ym;
                if (maxMonth == null || ym.isAfter(maxMonth)) maxMonth = ym;
            }

            CatalogItem item = null;
            String rawDropType = pull.getDropType();
            if (rarity != RareType.COMMON && catalogResolver != null && rawDropType != null && !rawDropType.trim().isEmpty()) {
                String cacheKey = rawDropType.trim();
                if (localCatalogCache.containsKey(cacheKey)) {
                    item = localCatalogCache.get(cacheKey);
                } else {
                    item = catalogResolver.resolve(safeGame, cacheKey);
                    localCatalogCache.put(cacheKey, item);
                }
            }
            String itemName = resolveDisplayName(rawDropType, item);

            if (rarity == RareType.LEGENDARY) {
                c5++;
                PityStatus status = pull.getPityStatus();

                if (bannerHas5050) {
                    boolean isCurrentlyGuaranteed = Boolean.TRUE.equals(bannerGuaranteedState.get(bKey));
                    if (status == null || status == PityStatus.NONE) {
                        boolean isStd = item != null && item.isStandard();
                        if (isStd) {
                            status = PityStatus.LOSS_50_50;
                        } else {
                            status = isCurrentlyGuaranteed ? PityStatus.GUARANTEED : PityStatus.WIN_50_50;
                        }
                    }

                    if (status == PityStatus.LOSS_50_50) {
                        loss5050++;
                        bannerGuaranteedState.put(bKey, true);
                        currentStreak = currentStreak < 0 ? currentStreak - 1 : -1;
                    } else if (status == PityStatus.WIN_50_50) {
                        win5050++;
                        bannerGuaranteedState.put(bKey, false);
                        currentStreak = currentStreak > 0 ? currentStreak + 1 : 1;
                        if (currentStreak > bestWinStreak) {
                            bestWinStreak = currentStreak;
                        }
                    } else if (status == PityStatus.GUARANTEED) {
                        guaranteedCount++;
                        bannerGuaranteedState.put(bKey, false);
                    }
                } else if (status == null) {
                    status = PityStatus.NONE;
                }

                FiveStarDropItem dropItem = new FiveStarDropItem(
                        itemName,
                        item,
                        runningPity,
                        status,
                        bKey,
                        pull.getDateTime(),
                        FiveStarDropItem.resolvePityTier(runningPity, softPity)
                );
                chronologicalFiveStars.add(dropItem);
                indexedFiveStars.add(new IndexedFiveStar(dropItem, parseEpochSeconds(rawDate), pull.getOrderIndex(), pull.getId()));
                if (bannerInfo != null) {
                    fiveStarBanners.add(bannerInfo);
                }

                recordFrequency(fiveStarFreq, itemName, item);
                runningPity = 0;
            } else if (rarity == RareType.EPIC) {
                c4++;
                recordFrequency(fourStarFreq, itemName, item);
                if (pull.isResetPity()) {
                    runningPity = 0;
                }
            } else {
                c3++;
                if (pull.isResetPity()) {
                    runningPity = 0;
                }
            }

            bannerRunningCounters.put(bKey, runningPity);
        }

        long currencySpent = (long) totalPulls * safeGame.getPullCost();
        float p5 = totalPulls > 0 ? (c5 * 100f / totalPulls) : 0f;
        float p4 = totalPulls > 0 ? (c4 * 100f / totalPulls) : 0f;
        float p3 = totalPulls > 0 ? (c3 * 100f / totalPulls) : 0f;

        float avgPity = 0f;
        int minPity = 0;
        int maxPity = 0;
        FiveStarDropItem luckiest = null;
        FiveStarDropItem unluckiest = null;

        if (!chronologicalFiveStars.isEmpty()) {
            int sum = 0;
            for (FiveStarDropItem drop : chronologicalFiveStars) {
                int p = drop.getPity();
                sum += p;
                if (luckiest == null || p <= luckiest.getPity()) {
                    luckiest = drop;
                }
                if (unluckiest == null || p >= unluckiest.getPity()) {
                    unluckiest = drop;
                }
            }
            minPity = luckiest.getPity();
            maxPity = unluckiest.getPity();
            avgPity = (float) sum / chronologicalFiveStars.size();
        }

        int total5050 = win5050 + loss5050;
        boolean hasFiftyFiftyData = total5050 > 0;
        float winRate5050 = hasFiftyFiftyData ? (win5050 * 100f / total5050) : 0f;

        CharacterRecords records = new CharacterRecords(
                luckiest,
                unluckiest,
                findTopFrequency(fiveStarFreq, 2),
                findTopFrequency(fourStarFreq, 1),
                bestWinStreak,
                currentStreak
        );

        indexedFiveStars.sort((a, b) -> {
            int cmp = Long.compare(b.epochSeconds, a.epochSeconds);
            if (cmp != 0) return cmp;
            cmp = Long.compare(b.orderIndex, a.orderIndex);
            if (cmp != 0) return cmp;
            return Integer.compare(b.id, a.id);
        });
        List<FiveStarDropItem> recentFiveStars = new ArrayList<>(indexedFiveStars.size());
        for (IndexedFiveStar item : indexedFiveStars) {
            recentFiveStars.add(item.drop);
        }

        BannerInfo bucketBanner = safeFilter.isAll()
                ? safeGame.getBannerInfo(BannerType.EVENT.getDbKey())
                : safeGame.getBannerInfo(safeFilter.getDbKey());
        List<PityBucket> pityBuckets = buildPityBuckets(chronologicalFiveStars, bucketBanner);
        List<MonthlyPullStat> monthlyStats = buildMonthlyStats(monthMap, minMonth, maxMonth);

        LuckAssessment luck = assessLuck(
                chronologicalFiveStars,
                fiveStarBanners,
                avgPity,
                win5050,
                loss5050,
                safeFilter.isAll() ? safeGame.hasAnyFiftyFifty() : (bucketBanner != null && bucketBanner.hasFiftyFifty())
        );

        Map<String, Integer> nonEmptyBreakdown = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : filteredBannerCounts.entrySet()) {
            if (entry.getValue() != null && entry.getValue() > 0) {
                nonEmptyBreakdown.put(entry.getKey(), entry.getValue());
            }
        }

        return new PullsStatisticsData(
                safeGame,
                safeFilter,
                availableFilters,
                totalPulls,
                currencySpent,
                c5, c4, c3,
                p5, p4, p3,
                avgPity, minPity, maxPity,
                win5050, loss5050, guaranteedCount,
                winRate5050, hasFiftyFiftyData,
                pityBuckets,
                monthlyStats,
                recentFiveStars,
                records,
                luck,
                nonEmptyBreakdown
        );
    }

    public static EconomyStatisticsData calculateEconomyStatistics(
            GameType gameType,
            List<SubscriptionEntity> subs,
            int completedDailiesCount,
            int targetPulls,
            int totalProgressPulls,
            int manualPulls,
            int subsPulls,
            int dailiesPulls,
            long pullsCurrencySpent
    ) {
        return calculateEconomyStatistics(
                gameType,
                subs,
                completedDailiesCount,
                targetPulls,
                totalProgressPulls,
                manualPulls,
                subsPulls,
                dailiesPulls,
                pullsCurrencySpent,
                LocalDate.now()
        );
    }

    public static EconomyStatisticsData calculateEconomyStatistics(
            GameType gameType,
            List<SubscriptionEntity> subs,
            int completedDailiesCount,
            int targetPulls,
            int totalProgressPulls,
            int manualPulls,
            int subsPulls,
            int dailiesPulls,
            long pullsCurrencySpent,
            LocalDate today
    ) {
        GameType safeGame = gameType != null ? gameType : GameType.GENSHIN;
        LocalDate safeToday = today != null ? today : LocalDate.now();
        long todayEpoch = safeToday.toEpochDay();

        int totalSubs = 0;
        int totalSubDays = 0;
        int subClaimed = 0;
        int subMissed = 0;
        int subWaiting = 0;
        int effectiveActivityTotal = 0;

        if (subs != null) {
            int currencyPerDay = safeGame.getCurrencyPerDay();
            for (SubscriptionEntity s : subs) {
                totalSubs += s.count;
                long days = Math.max(1L, s.endDate - s.startDate + 1);
                totalSubDays += (int) days;
                boolean inDays = isSubscriptionStoredInDays(s, days);
                int claimedCurrency = inDays ? s.claimed * currencyPerDay : s.claimed;
                int missedCurrency = inDays ? s.missed * currencyPerDay : s.missed;
                int waitingCurrency = inDays ? s.wait * currencyPerDay : s.wait;

                subClaimed += claimedCurrency;
                subMissed += missedCurrency;
                subWaiting += waitingCurrency;

                long expectedTotalCurrency = days * currencyPerDay;
                if (todayEpoch > s.endDate) {
                    effectiveActivityTotal += (int) Math.max((long) claimedCurrency + missedCurrency, expectedTotalCurrency);
                } else {
                    effectiveActivityTotal += claimedCurrency + missedCurrency;
                }
            }
        }

        float attendanceRate = (effectiveActivityTotal > 0)
                ? Math.min(100f, subClaimed * 100f / effectiveActivityTotal)
                : 100f;
        int dailiesCurrency = completedDailiesCount * safeGame.getDailyReward();

        return new EconomyStatisticsData(
                safeGame,
                totalSubs,
                totalSubDays,
                subClaimed,
                subMissed,
                subWaiting,
                attendanceRate,
                subs != null ? subs : Collections.emptyList(),
                targetPulls,
                totalProgressPulls,
                manualPulls,
                subsPulls,
                dailiesPulls,
                completedDailiesCount,
                dailiesCurrency,
                pullsCurrencySpent
        );
    }

    public static int calculateSubscriptionProgress(SubscriptionEntity item, GameType gameType) {
        if (item == null) return 0;
        GameType safeGame = gameType != null ? gameType : GameType.GENSHIN;
        long totalDays = Math.max(1L, item.endDate - item.startDate + 1);
        int currencyPerDay = safeGame.getCurrencyPerDay();
        boolean inDays = isSubscriptionStoredInDays(item, totalDays);
        long effectiveClaimed = inDays ? (long) item.claimed * currencyPerDay : item.claimed;
        long totalExpectedCurrency = totalDays * currencyPerDay;
        if (totalExpectedCurrency <= 0) {
            return 0;
        }
        int progress = Math.round((effectiveClaimed * 100f) / totalExpectedCurrency);
        return Math.max(0, Math.min(100, progress));
    }

    private static boolean isSubscriptionStoredInDays(SubscriptionEntity item, long totalDays) {
        long sum = (long) item.claimed + item.missed + item.wait;
        return sum > 0 && sum <= totalDays;
    }

    private static String resolveBannerKey(Pull pull) {
        String key = pull.getBannerType();
        return (key != null && !key.trim().isEmpty()) ? key : BannerType.EVENT.getDbKey();
    }

    private static String resolveDisplayName(String dropType, CatalogItem item) {
        if (dropType != null && !dropType.trim().isEmpty()) {
            return dropType.trim();
        }
        if (item != null && !item.getName().trim().isEmpty()) {
            return item.getName().trim();
        }
        return "";
    }

    private static void recordFrequency(Map<String, MutableFreq> freqMap, String name, CatalogItem item) {
        if (name == null || name.isEmpty()) return;
        String key = item != null ? item.getName().toLowerCase(Locale.ROOT) : name.toLowerCase(Locale.ROOT);
        MutableFreq freq = freqMap.computeIfAbsent(key, k -> new MutableFreq(name, item));
        freq.count++;
    }

    private static CharacterRecords.FrequentItem findTopFrequency(Map<String, MutableFreq> freqMap, int minCount) {
        MutableFreq best = null;
        for (MutableFreq candidate : freqMap.values()) {
            if (candidate.count >= minCount && (best == null || candidate.count > best.count)) {
                best = candidate;
            }
        }
        return best != null ? new CharacterRecords.FrequentItem(best.displayName, best.catalogItem, best.count) : null;
    }

    private static YearMonth parseYearMonth(String rawDate) {
        if (rawDate == null) return null;
        String trimmed = rawDate.trim();
        if (trimmed.length() < 10) return null;
        try {
            LocalDate date = LocalDate.parse(trimmed.substring(0, 10));
            return YearMonth.from(date);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static long parseEpochSeconds(String rawDate) {
        if (rawDate == null) return Long.MIN_VALUE;
        String trimmed = rawDate.trim();
        if (trimmed.isEmpty()) return Long.MIN_VALUE;
        if (trimmed.length() >= 19) {
            try {
                String iso = trimmed.substring(0, 19).replace(' ', 'T');
                return LocalDateTime.parse(iso).toEpochSecond(ZoneOffset.UTC);
            } catch (Exception ignored) {}
        }
        if (trimmed.length() >= 10) {
            try {
                return LocalDate.parse(trimmed.substring(0, 10)).atStartOfDay(ZoneOffset.UTC).toEpochSecond();
            } catch (Exception ignored) {}
        }
        return Long.MIN_VALUE;
    }

    private static List<PityBucket> buildPityBuckets(List<FiveStarDropItem> drops, BannerInfo bannerInfo) {
        int hard = bannerInfo != null ? bannerInfo.getMaxPity5Star() : 90;
        int soft = bannerInfo != null ? bannerInfo.getSoftPityStart5Star() : 74;

        List<int[]> ranges = new ArrayList<>();
        List<PityBucket.Tier> tiers = new ArrayList<>();

        if (hard <= 20) {
            ranges.add(new int[]{1, 5}); tiers.add(PityBucket.Tier.EARLY);
            ranges.add(new int[]{6, 10}); tiers.add(PityBucket.Tier.NORMAL);
            ranges.add(new int[]{11, Math.max(11, soft - 1)}); tiers.add(PityBucket.Tier.NORMAL);
            ranges.add(new int[]{soft, Math.max(soft, hard - 3)}); tiers.add(PityBucket.Tier.SOFT_PITY);
            ranges.add(new int[]{Math.max(soft + 1, hard - 2), hard}); tiers.add(PityBucket.Tier.HARD_PITY);
        } else if (hard <= 50) {
            ranges.add(new int[]{1, 15}); tiers.add(PityBucket.Tier.EARLY);
            ranges.add(new int[]{16, 30}); tiers.add(PityBucket.Tier.NORMAL);
            ranges.add(new int[]{31, soft - 1}); tiers.add(PityBucket.Tier.NORMAL);
            ranges.add(new int[]{soft, hard - 3}); tiers.add(PityBucket.Tier.SOFT_PITY);
            ranges.add(new int[]{hard - 2, hard}); tiers.add(PityBucket.Tier.HARD_PITY);
        } else if (hard <= 60) {
            ranges.add(new int[]{1, 15}); tiers.add(PityBucket.Tier.EARLY);
            ranges.add(new int[]{16, 30}); tiers.add(PityBucket.Tier.NORMAL);
            ranges.add(new int[]{31, soft - 1}); tiers.add(PityBucket.Tier.NORMAL);
            ranges.add(new int[]{soft, 52}); tiers.add(PityBucket.Tier.SOFT_PITY);
            ranges.add(new int[]{53, hard}); tiers.add(PityBucket.Tier.HARD_PITY);
        } else if (hard <= 80) {
            ranges.add(new int[]{1, 20}); tiers.add(PityBucket.Tier.EARLY);
            ranges.add(new int[]{21, 40}); tiers.add(PityBucket.Tier.NORMAL);
            ranges.add(new int[]{41, soft - 1}); tiers.add(PityBucket.Tier.NORMAL);
            ranges.add(new int[]{soft, 72}); tiers.add(PityBucket.Tier.SOFT_PITY);
            ranges.add(new int[]{73, hard}); tiers.add(PityBucket.Tier.HARD_PITY);
        } else if (hard <= 90) {
            ranges.add(new int[]{1, 20}); tiers.add(PityBucket.Tier.EARLY);
            ranges.add(new int[]{21, 40}); tiers.add(PityBucket.Tier.NORMAL);
            ranges.add(new int[]{41, 60}); tiers.add(PityBucket.Tier.NORMAL);
            ranges.add(new int[]{61, soft - 1}); tiers.add(PityBucket.Tier.NORMAL);
            ranges.add(new int[]{soft, 80}); tiers.add(PityBucket.Tier.SOFT_PITY);
            ranges.add(new int[]{81, hard}); tiers.add(PityBucket.Tier.HARD_PITY);
        } else {
            ranges.add(new int[]{1, 25}); tiers.add(PityBucket.Tier.EARLY);
            ranges.add(new int[]{26, 50}); tiers.add(PityBucket.Tier.NORMAL);
            ranges.add(new int[]{51, soft - 1}); tiers.add(PityBucket.Tier.NORMAL);
            ranges.add(new int[]{soft, 88}); tiers.add(PityBucket.Tier.SOFT_PITY);
            ranges.add(new int[]{89, hard}); tiers.add(PityBucket.Tier.HARD_PITY);
        }

        int[] counts = new int[ranges.size()];
        for (FiveStarDropItem drop : drops) {
            int p = drop.getPity();
            boolean placed = false;
            for (int i = 0; i < ranges.size(); i++) {
                if (p >= ranges.get(i)[0] && p <= ranges.get(i)[1]) {
                    counts[i]++;
                    placed = true;
                    break;
                }
            }
            if (!placed && counts.length > 0) {
                counts[counts.length - 1]++;
            }
        }

        List<PityBucket> result = new ArrayList<>(ranges.size());
        for (int i = 0; i < ranges.size(); i++) {
            String label = ranges.get(i)[0] + "-" + ranges.get(i)[1];
            result.add(new PityBucket(label, counts[i], tiers.get(i)));
        }
        return Collections.unmodifiableList(result);
    }

    private static List<MonthlyPullStat> buildMonthlyStats(
            Map<YearMonth, MutableMonth> monthMap,
            YearMonth minMonth,
            YearMonth maxMonth
    ) {
        if (minMonth == null || maxMonth == null) {
            return Collections.emptyList();
        }
        YearMonth windowStart = maxMonth.minusMonths(11);
        YearMonth start = minMonth.isAfter(windowStart) ? minMonth : windowStart;

        List<MonthlyPullStat> stats = new ArrayList<>();
        YearMonth cur = start;
        while (!cur.isAfter(maxMonth)) {
            MutableMonth mm = monthMap.get(cur);
            stats.add(new MonthlyPullStat(
                    cur.getYear(),
                    cur.getMonthValue(),
                    mm != null ? mm.total : 0,
                    mm != null ? mm.fiveStar : 0,
                    mm != null ? mm.fourStar : 0
            ));
            cur = cur.plusMonths(1);
        }
        return Collections.unmodifiableList(stats);
    }

    private static LuckAssessment assessLuck(
            List<FiveStarDropItem> fiveStars,
            List<BannerInfo> fiveStarBanners,
            float avgPity,
            int win5050,
            int loss5050,
            boolean hasFiftyFiftyMechanic
    ) {
        Float pityPercentile = null;
        int n5 = fiveStars.size();
        if (n5 >= 2) {
            double expectedMeanSum = 0.0;
            double varianceSum = 0.0;
            for (int i = 0; i < n5; i++) {
                BannerInfo bi = i < fiveStarBanners.size() ? fiveStarBanners.get(i) : null;
                int hard = bi != null ? bi.getMaxPity5Star() : 90;
                double mean;
                double sd;
                if (hard >= 95) {
                    mean = 68.0;
                    sd = 26.0;
                } else if (hard >= 85) {
                    mean = 62.5;
                    sd = 24.0;
                } else if (hard >= 75) {
                    mean = 53.5;
                    sd = 21.0;
                } else if (hard >= 55) {
                    mean = 38.0;
                    sd = 16.0;
                } else {
                    mean = hard * 0.69;
                    sd = hard * 0.27;
                }
                expectedMeanSum += mean;
                varianceSum += sd * sd;
            }
            double expectedMean = expectedMeanSum / n5;
            double se = Math.sqrt(varianceSum) / n5;
            double z = se > 0 ? (expectedMean - avgPity) / se : 0.0;
            float pct = (float) (normalCdf(z) * 100.0);
            pityPercentile = Math.max(0.1f, Math.min(99.9f, pct));
        }

        Float winRatePercentile = null;
        int total5050 = win5050 + loss5050;
        if (hasFiftyFiftyMechanic && total5050 >= 2) {
            double midP = binomialMidP(win5050, total5050);
            winRatePercentile = Math.max(0.1f, Math.min(99.9f, (float) (midP * 100.0)));
        }

        LuckAssessment.LuckTier tier = getTier(pityPercentile, winRatePercentile);

        return new LuckAssessment(pityPercentile, winRatePercentile, tier);
    }

    @NonNull
    private static LuckAssessment.LuckTier getTier(Float pityPercentile, Float winRatePercentile) {
        LuckAssessment.LuckTier tier;
        if (pityPercentile == null && winRatePercentile == null) {
            tier = LuckAssessment.LuckTier.NOT_ENOUGH_DATA;
        } else {
            double combined;
            if (pityPercentile != null && winRatePercentile != null) {
                combined = pityPercentile * 0.6 + winRatePercentile * 0.4;
            } else {
                combined = pityPercentile != null ? pityPercentile : winRatePercentile;
            }
            if (combined >= 85.0) {
                tier = LuckAssessment.LuckTier.GODLIKE;
            } else if (combined >= 62.0) {
                tier = LuckAssessment.LuckTier.LUCKY;
            } else if (combined >= 38.0) {
                tier = LuckAssessment.LuckTier.AVERAGE;
            } else if (combined >= 15.0) {
                tier = LuckAssessment.LuckTier.UNLUCKY;
            } else {
                tier = LuckAssessment.LuckTier.CURSED;
            }
        }
        return tier;
    }

    private static double normalCdf(double z) {
        return 0.5 * (1.0 + erf(z / Math.sqrt(2.0)));
    }

    private static double erf(double x) {
        double sign = x < 0 ? -1.0 : 1.0;
        double absX = Math.abs(x);
        double t = 1.0 / (1.0 + 0.3275911 * absX);
        double y = 1.0 - (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t * Math.exp(-absX * absX);
        return sign * y;
    }

    private static double binomialMidP(int k, int n) {
        double[] probs = new double[n + 1];
        double logHalfN = n * Math.log(0.5);
        double logComb = 0.0;
        probs[0] = Math.exp(logHalfN);
        for (int i = 1; i <= n; i++) {
            logComb += Math.log(n - i + 1) - Math.log(i);
            probs[i] = Math.exp(logComb + logHalfN);
        }
        double sum = 0.0;
        for (int i = 0; i < k; i++) {
            sum += probs[i];
        }
        sum += 0.5 * probs[k];
        return sum;
    }
}
