package ru.menshovanton.gachapoint.ui.fragment.statistics.model;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import ru.menshovanton.gachapoint.domain.enums.GameType;

public final class PullsStatisticsData {

    private final GameType gameType;
    private final BannerFilter bannerFilter;
    private final List<BannerFilter> availableFilters;

    private final int totalPulls;
    private final long currencySpent;
    private final int fiveStarCount;
    private final int fourStarCount;
    private final int threeStarCount;
    private final float fiveStarPercent;
    private final float fourStarPercent;
    private final float threeStarPercent;

    private final float avgFiveStarPity;
    private final int minPity;
    private final int maxPity;

    private final int win5050;
    private final int loss5050;
    private final int guaranteedCount;
    private final float winRate5050;
    private final boolean hasFiftyFiftyData;

    private final List<PityBucket> pityBuckets;
    private final List<MonthlyPullStat> monthlyStats;
    private final List<FiveStarDropItem> recentFiveStars;
    private final CharacterRecords records;
    private final LuckAssessment luck;
    private final Map<String, Integer> bannerBreakdown;

    public PullsStatisticsData(
            GameType gameType,
            BannerFilter bannerFilter,
            List<BannerFilter> availableFilters,
            int totalPulls,
            long currencySpent,
            int fiveStarCount,
            int fourStarCount,
            int threeStarCount,
            float fiveStarPercent,
            float fourStarPercent,
            float threeStarPercent,
            float avgFiveStarPity,
            int minPity,
            int maxPity,
            int win5050,
            int loss5050,
            int guaranteedCount,
            float winRate5050,
            boolean hasFiftyFiftyData,
            List<PityBucket> pityBuckets,
            List<MonthlyPullStat> monthlyStats,
            List<FiveStarDropItem> recentFiveStars,
            CharacterRecords records,
            LuckAssessment luck,
            Map<String, Integer> bannerBreakdown
    ) {
        this.gameType = gameType;
        this.bannerFilter = bannerFilter != null ? bannerFilter : BannerFilter.all();
        this.availableFilters = availableFilters != null ? Collections.unmodifiableList(availableFilters) : Collections.emptyList();
        this.totalPulls = totalPulls;
        this.currencySpent = currencySpent;
        this.fiveStarCount = fiveStarCount;
        this.fourStarCount = fourStarCount;
        this.threeStarCount = threeStarCount;
        this.fiveStarPercent = fiveStarPercent;
        this.fourStarPercent = fourStarPercent;
        this.threeStarPercent = threeStarPercent;
        this.avgFiveStarPity = avgFiveStarPity;
        this.minPity = minPity;
        this.maxPity = maxPity;
        this.win5050 = win5050;
        this.loss5050 = loss5050;
        this.guaranteedCount = guaranteedCount;
        this.winRate5050 = winRate5050;
        this.hasFiftyFiftyData = hasFiftyFiftyData;
        this.pityBuckets = pityBuckets != null ? Collections.unmodifiableList(pityBuckets) : Collections.emptyList();
        this.monthlyStats = monthlyStats != null ? Collections.unmodifiableList(monthlyStats) : Collections.emptyList();
        this.recentFiveStars = recentFiveStars != null ? Collections.unmodifiableList(recentFiveStars) : Collections.emptyList();
        this.records = records;
        this.luck = luck;
        this.bannerBreakdown = bannerBreakdown != null ? Collections.unmodifiableMap(bannerBreakdown) : Collections.emptyMap();
    }

    public GameType getGameType() { return gameType; }
    public BannerFilter getBannerFilter() { return bannerFilter; }
    public List<BannerFilter> getAvailableFilters() { return availableFilters; }
    public int getTotalPulls() { return totalPulls; }
    public long getCurrencySpent() { return currencySpent; }
    public int getFiveStarCount() { return fiveStarCount; }
    public int getFourStarCount() { return fourStarCount; }
    public int getThreeStarCount() { return threeStarCount; }
    public float getFiveStarPercent() { return fiveStarPercent; }
    public float getFourStarPercent() { return fourStarPercent; }
    public float getThreeStarPercent() { return threeStarPercent; }
    public float getAvgFiveStarPity() { return avgFiveStarPity; }
    public int getMinPity() { return minPity; }
    public int getMaxPity() { return maxPity; }
    public int getWin5050() { return win5050; }
    public int getLoss5050() { return loss5050; }
    public int getGuaranteedCount() { return guaranteedCount; }
    public float getWinRate5050() { return winRate5050; }
    public boolean hasFiftyFiftyData() { return hasFiftyFiftyData; }
    public List<PityBucket> getPityBuckets() { return pityBuckets; }
    public List<MonthlyPullStat> getMonthlyStats() { return monthlyStats; }
    public List<FiveStarDropItem> getRecentFiveStars() { return recentFiveStars; }
    public CharacterRecords getRecords() { return records; }
    public LuckAssessment getLuck() { return luck; }
    public Map<String, Integer> getBannerBreakdown() { return bannerBreakdown; }
}
