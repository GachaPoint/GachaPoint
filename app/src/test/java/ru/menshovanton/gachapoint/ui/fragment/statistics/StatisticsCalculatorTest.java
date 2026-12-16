package ru.menshovanton.gachapoint.ui.fragment.statistics;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import ru.menshovanton.gachapoint.data.db.entities.SubscriptionEntity;
import ru.menshovanton.gachapoint.domain.calculator.StatisticsCalculator;
import ru.menshovanton.gachapoint.domain.enums.BannerType;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.enums.PityStatus;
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

public class StatisticsCalculatorTest {

    private Pull pull(int id, String rare, String name, String date, BannerType banner, boolean resetPity, PityStatus status, long orderIndex) {
        return new Pull(id, rare, name, date, banner.getDbKey(), resetPity, status, orderIndex);
    }

    @Test
    public void emptyPullsList_returnsSafeDefaults() {
        PullsStatisticsData data = StatisticsCalculator.calculatePullsStatistics(
                GameType.GENSHIN,
                Collections.emptyList(),
                BannerFilter.all(),
                (g, n) -> null
        );

        assertEquals(0, data.getTotalPulls());
        assertEquals(0L, data.getCurrencySpent());
        assertEquals(0, data.getFiveStarCount());
        assertEquals(0, data.getFourStarCount());
        assertEquals(0f, data.getAvgFiveStarPity(), 0.01f);
        assertFalse(data.hasFiftyFiftyData());
        assertTrue(data.getRecentFiveStars().isEmpty());
        assertTrue(data.getMonthlyStats().isEmpty());
        assertTrue(data.getBannerBreakdown().isEmpty());
        assertEquals(1, data.getAvailableFilters().size());
        assertTrue(data.getAvailableFilters().get(0).isAll());
        assertEquals(LuckAssessment.LuckTier.NOT_ENOUGH_DATA, data.getLuck().getOverallLuckTier());
        assertNull(data.getLuck().getPityLuckPercentile());
        assertNull(data.getLuck().getWinRateLuckPercentile());
    }

    @Test
    public void isResetPity_andZzzRanks_parsedCorrectly() {
        List<Pull> pulls = new ArrayList<>();
        pulls.add(pull(1, "B", "W-Engine", "2026-01-01", BannerType.EVENT, false, PityStatus.NONE, 1));
        pulls.add(pull(2, "B", "W-Engine", "2026-01-01", BannerType.EVENT, true, PityStatus.NONE, 2));
        pulls.add(pull(3, "A", "Anby", "2026-01-02", BannerType.EVENT, false, PityStatus.NONE, 3));
        pulls.add(pull(4, "S", "Miyabi", "2026-01-03", BannerType.EVENT, true, PityStatus.WIN_50_50, 4));

        PullsStatisticsData data = StatisticsCalculator.calculatePullsStatistics(
                GameType.ZZZ,
                pulls,
                BannerFilter.all(),
                (g, n) -> null
        );

        assertEquals(4, data.getTotalPulls());
        assertEquals(1, data.getFiveStarCount());
        assertEquals(1, data.getFourStarCount());
        assertEquals(2, data.getThreeStarCount());
        assertEquals(2f, data.getAvgFiveStarPity(), 0.01f);
        assertEquals(1, data.getRecentFiveStars().size());
        assertEquals(2, data.getRecentFiveStars().get(0).getPity());
        assertEquals("Miyabi", data.getRecentFiveStars().get(0).getName());
    }

    @Test
    public void fiftyFiftyAndStreaks_excludeStandardBanner() {
        Map<String, CatalogItem> catalog = new HashMap<>();
        catalog.put("Diluc", new CatalogItem("Diluc", "Дилюк", "Diluc", "5★", "CHARACTER", true, null));
        catalog.put("Furina", new CatalogItem("Furina", "Фурина", "Furina", "5★", "CHARACTER", false, null));
        catalog.put("Mona", new CatalogItem("Mona", "Мона", "Mona", "5★", "CHARACTER", true, null));

        List<Pull> pulls = new ArrayList<>();
        pulls.add(pull(1, "5★", "Furina", "2026-01-01", BannerType.EVENT, true, PityStatus.WIN_50_50, 1));
        pulls.add(pull(2, "5★", "Furina", "2026-01-02", BannerType.EVENT, true, PityStatus.WIN_50_50, 2));
        pulls.add(pull(3, "5★", "Diluc", "2026-01-03", BannerType.EVENT, true, PityStatus.NONE, 3));
        pulls.add(pull(4, "5★", "Furina", "2026-01-04", BannerType.EVENT, true, PityStatus.NONE, 4));
        pulls.add(pull(5, "5★", "Mona", "2026-01-05", BannerType.STANDARD, true, PityStatus.NONE, 5));
        pulls.add(pull(6, "5★", "Diluc", "2026-01-06", BannerType.EVENT, true, PityStatus.LOSS_50_50, 6));
        pulls.add(pull(7, "5★", "Mona", "2026-01-07", BannerType.EVENT, true, PityStatus.LOSS_50_50, 7));

        PullsStatisticsData data = StatisticsCalculator.calculatePullsStatistics(
                GameType.GENSHIN,
                pulls,
                BannerFilter.all(),
                (g, n) -> catalog.get(n)
        );

        assertEquals(2, data.getWin5050());
        assertEquals(3, data.getLoss5050());
        assertEquals(1, data.getGuaranteedCount());
        assertEquals(40f, data.getWinRate5050(), 0.01f);
        assertEquals(2, data.getRecords().getBestWinStreak5050());
        assertEquals(-3, data.getRecords().getCurrentStreak5050());
    }

    @Test
    public void hidesEmptyAndSpecialBanners_andFiltersBySpecificBanner() {
        List<Pull> pulls = new ArrayList<>();
        for (int i = 1; i <= 75; i++) {
            String rare = i == 75 ? "5★" : "3★";
            String name = i == 75 ? "Hu Tao" : "Sword";
            pulls.add(pull(i, rare, name, "2026-02-01", BannerType.EVENT, i == 75, PityStatus.WIN_50_50, i));
        }
        for (int i = 76; i <= 140; i++) {
            String rare = i == 140 ? "5★" : "3★";
            String name = i == 140 ? "Homa" : "Bow";
            pulls.add(pull(i, rare, name, "2026-02-10", BannerType.WEAPON, i == 140, PityStatus.WIN_50_50, i));
        }

        PullsStatisticsData allData = StatisticsCalculator.calculatePullsStatistics(
                GameType.GENSHIN,
                pulls,
                BannerFilter.all(),
                (g, n) -> null
        );

        assertEquals(3, allData.getAvailableFilters().size());
        assertEquals(2, allData.getBannerBreakdown().size());
        assertFalse(allData.getBannerBreakdown().containsKey(BannerType.SPECIAL.getDbKey()));
        assertFalse(allData.getBannerBreakdown().containsKey(BannerType.STANDARD.getDbKey()));

        PullsStatisticsData weaponData = StatisticsCalculator.calculatePullsStatistics(
                GameType.GENSHIN,
                pulls,
                BannerFilter.of(BannerType.WEAPON),
                (g, n) -> null
        );

        assertEquals(65, weaponData.getTotalPulls());
        assertEquals(1, weaponData.getFiveStarCount());
        assertEquals(65f, weaponData.getAvgFiveStarPity(), 0.01f);
        List<PityBucket> weaponBuckets = weaponData.getPityBuckets();
        assertEquals("73-80", weaponBuckets.get(weaponBuckets.size() - 1).getLabel());
        assertEquals(1, weaponBuckets.get(weaponBuckets.size() - 2).getCount());
    }

    @Test
    public void characterRecords_identifiesLuckiestUnluckiestAndMostFrequent() {
        List<Pull> pulls = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            pulls.add(pull(i, i == 10 ? "5★" : "3★", i == 10 ? "Zhongli" : "3★", "2026-01-01", BannerType.EVENT, i == 10, PityStatus.WIN_50_50, i));
        }
        for (int i = 11; i <= 20; i++) {
            pulls.add(pull(i, i == 20 ? "5★" : "4★", i == 20 ? "Zhongli" : "Bennett", "2026-01-02", BannerType.EVENT, i == 20, PityStatus.WIN_50_50, i));
        }
        for (int i = 21; i <= 100; i++) {
            pulls.add(pull(i, i == 100 ? "5★" : "3★", i == 100 ? "Keqing" : "3★", "2026-01-03", BannerType.EVENT, i == 100, PityStatus.LOSS_50_50, i));
        }

        PullsStatisticsData data = StatisticsCalculator.calculatePullsStatistics(
                GameType.GENSHIN,
                pulls,
                BannerFilter.all(),
                (g, n) -> null
        );

        CharacterRecords records = data.getRecords();
        assertNotNull(records.getLuckiestFiveStar());
        assertEquals(10, records.getLuckiestFiveStar().getPity());
        assertEquals("Zhongli", records.getLuckiestFiveStar().getName());
        assertEquals("2026-01-02", records.getLuckiestFiveStar().getDateTime());

        assertNotNull(records.getUnluckiestFiveStar());
        assertEquals(80, records.getUnluckiestFiveStar().getPity());
        assertEquals("Keqing", records.getUnluckiestFiveStar().getName());

        assertNotNull(records.getMostFrequentFiveStar());
        assertEquals("Zhongli", records.getMostFrequentFiveStar().getName());
        assertEquals(2, records.getMostFrequentFiveStar().getCount());

        assertNotNull(records.getMostFrequentFourStar());
        assertEquals("Bennett", records.getMostFrequentFourStar().getName());
        assertEquals(9, records.getMostFrequentFourStar().getCount());
    }

    @Test
    public void monthlyStats_fillsEmptyMonths_andLuckAssessmentReflectsPity() {
        List<Pull> earlyPulls = new ArrayList<>();
        int id = 1;
        for (int drop = 0; drop < 4; drop++) {
            String date = drop == 0 ? "2026-01-15" : "2026-04-15";
            for (int p = 1; p <= 15; p++) {
                earlyPulls.add(pull(id, p == 15 ? "5★" : "3★", p == 15 ? "Venti" : "3★", date, BannerType.EVENT, p == 15, PityStatus.WIN_50_50, id));
                id++;
            }
        }

        PullsStatisticsData earlyData = StatisticsCalculator.calculatePullsStatistics(
                GameType.GENSHIN,
                earlyPulls,
                BannerFilter.all(),
                (g, n) -> null
        );

        List<MonthlyPullStat> months = earlyData.getMonthlyStats();
        assertEquals(4, months.size());
        assertEquals(1, months.get(0).getMonth());
        assertEquals(15, months.get(0).getTotalPulls());
        assertEquals(2, months.get(1).getMonth());
        assertEquals(0, months.get(1).getTotalPulls());
        assertEquals(3, months.get(2).getMonth());
        assertEquals(0, months.get(2).getTotalPulls());
        assertEquals(4, months.get(3).getMonth());
        assertEquals(45, months.get(3).getTotalPulls());

        assertNotNull(earlyData.getLuck().getPityLuckPercentile());
        assertTrue(earlyData.getLuck().getPityLuckPercentile() > 85f);
        assertEquals(LuckAssessment.LuckTier.GODLIKE, earlyData.getLuck().getOverallLuckTier());

        List<Pull> latePulls = new ArrayList<>();
        id = 1;
        for (int drop = 0; drop < 4; drop++) {
            for (int p = 1; p <= 83; p++) {
                latePulls.add(pull(id, p == 83 ? "5★" : "3★", p == 83 ? "Qiqi" : "3★", "2026-04-15", BannerType.EVENT, p == 83, PityStatus.LOSS_50_50, id));
                id++;
            }
        }

        PullsStatisticsData lateData = StatisticsCalculator.calculatePullsStatistics(
                GameType.GENSHIN,
                latePulls,
                BannerFilter.all(),
                (g, n) -> null
        );

        assertNotNull(lateData.getLuck().getPityLuckPercentile());
        assertTrue(lateData.getLuck().getPityLuckPercentile() < 15f);
        assertEquals(LuckAssessment.LuckTier.CURSED, lateData.getLuck().getOverallLuckTier());
    }

    @Test
    public void finishedSubscription_withFiveClaimedAndZeroMissed_isNot100Percent() {
        LocalDate start = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.of(2026, 1, 30);
        SubscriptionEntity finishedSub = new SubscriptionEntity(
                GameType.GENSHIN.getCode(),
                1,
                start.toEpochDay(),
                end.toEpochDay(),
                5 * 90,
                0,
                25 * 90
        );

        int progress = StatisticsCalculator.calculateSubscriptionProgress(finishedSub, GameType.GENSHIN);
        assertEquals(17, progress);

        EconomyStatisticsData econ = StatisticsCalculator.calculateEconomyStatistics(
                GameType.GENSHIN,
                Collections.singletonList(finishedSub),
                10,
                180,
                50,
                30,
                10,
                10,
                16000L,
                LocalDate.of(2026, 2, 15)
        );
        assertEquals(16.67f, econ.getSubAttendanceRate(), 0.5f);
    }

    @Test
    public void subscriptionsStoredInDays_calculate71PercentAndPerCardProgress() {
        List<SubscriptionEntity> subs = new ArrayList<>();
        subs.add(new SubscriptionEntity(GameType.GENSHIN.getCode(), 1, LocalDate.of(2026, 1, 1).toEpochDay(), LocalDate.of(2026, 1, 30).toEpochDay(), 5, 25, 0));
        subs.add(new SubscriptionEntity(GameType.GENSHIN.getCode(), 1, LocalDate.of(2026, 2, 1).toEpochDay(), LocalDate.of(2026, 3, 2).toEpochDay(), 29, 1, 0));
        subs.add(new SubscriptionEntity(GameType.GENSHIN.getCode(), 1, LocalDate.of(2026, 3, 3).toEpochDay(), LocalDate.of(2026, 4, 1).toEpochDay(), 30, 0, 0));

        assertEquals(17, StatisticsCalculator.calculateSubscriptionProgress(subs.get(0), GameType.GENSHIN));
        assertEquals(97, StatisticsCalculator.calculateSubscriptionProgress(subs.get(1), GameType.GENSHIN));
        assertEquals(100, StatisticsCalculator.calculateSubscriptionProgress(subs.get(2), GameType.GENSHIN));

        EconomyStatisticsData econ = StatisticsCalculator.calculateEconomyStatistics(
                GameType.GENSHIN,
                subs,
                0,
                180,
                0,
                0,
                0,
                0,
                0L,
                LocalDate.of(2026, 5, 1)
        );
        assertEquals(71.11f, econ.getSubAttendanceRate(), 0.1f);
        assertEquals(64 * 90, econ.getTotalSubClaimedCurrency());
    }

    @Test
    public void recentFiveStars_sortedByDateDescRegardlessOfOrderIndex() {
        List<Pull> pulls = new ArrayList<>();
        pulls.add(pull(1, "5★", "Furina", "2026-09-28", BannerType.EVENT, true, PityStatus.WIN_50_50, 10));
        pulls.add(pull(2, "5★", "Jean", "2026-05-18", BannerType.STANDARD, true, PityStatus.NONE, 500));

        PullsStatisticsData data = StatisticsCalculator.calculatePullsStatistics(
                GameType.GENSHIN,
                pulls,
                BannerFilter.all(),
                (g, n) -> null
        );

        assertEquals(2, data.getRecentFiveStars().size());
        assertEquals("Furina", data.getRecentFiveStars().get(0).getName());
        assertEquals("2026-09-28", data.getRecentFiveStars().get(0).getDateTime());
        assertEquals("Jean", data.getRecentFiveStars().get(1).getName());
        assertEquals("2026-05-18", data.getRecentFiveStars().get(1).getDateTime());
    }

    @Test
    public void hi3_uses280PullCost_ranksSA_noFiftyFifty_andWeaponStandardBuckets() {
        List<Pull> pulls = new ArrayList<>();
        for (int i = 1; i <= 59; i++) {
            pulls.add(pull(i, "B", "Weapon B", "2026-05-01", BannerType.WEAPON, false, PityStatus.NONE, i));
        }
        pulls.add(pull(60, "S", "Signature Weapon", "2026-05-01", BannerType.WEAPON, true, PityStatus.NONE, 60));
        pulls.add(pull(61, "A", "Stigmata A", "2026-05-01", BannerType.EVENT, false, PityStatus.NONE, 61));

        PullsStatisticsData allData = StatisticsCalculator.calculatePullsStatistics(
                GameType.HI3,
                pulls,
                BannerFilter.all(),
                (g, n) -> null
        );
        assertEquals(61, allData.getTotalPulls());
        assertEquals(61L * 280L, allData.getCurrencySpent());
        assertEquals(1, allData.getFiveStarCount());
        assertEquals(1, allData.getFourStarCount());
        assertFalse(allData.hasFiftyFiftyData());

        PullsStatisticsData weaponData = StatisticsCalculator.calculatePullsStatistics(
                GameType.HI3,
                pulls,
                BannerFilter.of(BannerType.WEAPON),
                (g, n) -> null
        );
        assertEquals(60, weaponData.getTotalPulls());
        assertEquals(1, weaponData.getFiveStarCount());
        assertEquals(60f, weaponData.getAvgFiveStarPity(), 0.01f);
        assertFalse(weaponData.getPityBuckets().isEmpty());
        PityBucket lastBucket = weaponData.getPityBuckets().get(weaponData.getPityBuckets().size() - 1);
        assertTrue(lastBucket.getLabel().endsWith("-60"));
        assertEquals(1, lastBucket.getCount());
    }

    @Test
    public void zzz_ranksSA_andBangbooBannerBuckets() {
        List<Pull> pulls = new ArrayList<>();
        for (int i = 1; i <= 74; i++) {
            pulls.add(pull(i, "B", "W-Engine B", "2026-06-01", BannerType.BANGBOO, false, PityStatus.NONE, i));
        }
        pulls.add(pull(75, "S", "Butler", "2026-06-01", BannerType.BANGBOO, true, PityStatus.NONE, 75));
        pulls.add(pull(76, "A", "Nicole", "2026-06-01", BannerType.EVENT, false, PityStatus.NONE, 76));

        PullsStatisticsData bangbooData = StatisticsCalculator.calculatePullsStatistics(
                GameType.ZZZ,
                pulls,
                BannerFilter.of(BannerType.BANGBOO),
                (g, n) -> null
        );
        assertEquals(75, bangbooData.getTotalPulls());
        assertEquals(1, bangbooData.getFiveStarCount());
        assertFalse(bangbooData.hasFiftyFiftyData());
        assertEquals(75f, bangbooData.getAvgFiveStarPity(), 0.01f);
        PityBucket lastBucket = bangbooData.getPityBuckets().get(bangbooData.getPityBuckets().size() - 1);
        assertTrue(lastBucket.getLabel().endsWith("-80"));

        PullsStatisticsData allData = StatisticsCalculator.calculatePullsStatistics(
                GameType.ZZZ,
                pulls,
                BannerFilter.all(),
                (g, n) -> null
        );
        assertEquals(1, allData.getFiveStarCount());
        assertEquals(1, allData.getFourStarCount());
    }

    @Test
    public void nonZeroPullsWithZeroFiveStars_noDivisionByZero_andNotEnoughDataLuck() {
        List<Pull> pulls = new ArrayList<>();
        for (int i = 1; i <= 15; i++) {
            String rare = (i % 10 == 0) ? "4★" : "3★";
            String name = (i % 10 == 0) ? "Bennett" : "Debate Club";
            pulls.add(pull(i, rare, name, "2026-07-01", BannerType.EVENT, false, PityStatus.NONE, i));
        }

        PullsStatisticsData data = StatisticsCalculator.calculatePullsStatistics(
                GameType.GENSHIN,
                pulls,
                BannerFilter.all(),
                (g, n) -> null
        );
        assertEquals(15, data.getTotalPulls());
        assertEquals(0, data.getFiveStarCount());
        assertEquals(1, data.getFourStarCount());
        assertEquals(0f, data.getAvgFiveStarPity(), 0.01f);
        assertEquals(0f, data.getWinRate5050(), 0.01f);
        assertFalse(data.hasFiftyFiftyData());
        assertTrue(data.getRecentFiveStars().isEmpty());
        assertNull(data.getRecords().getLuckiestFiveStar());
        assertNull(data.getRecords().getUnluckiestFiveStar());
        assertNotNull(data.getRecords().getMostFrequentFourStar());
        assertEquals(LuckAssessment.LuckTier.NOT_ENOUGH_DATA, data.getLuck().getOverallLuckTier());
    }

    @Test
    public void singleFiveStar_setsLuckiestAndUnluckiestSafely() {
        List<Pull> pulls = new ArrayList<>();
        for (int i = 1; i <= 41; i++) {
            pulls.add(pull(i, "3★", "Sword", "2026-08-01", BannerType.EVENT, false, PityStatus.NONE, i));
        }
        pulls.add(pull(42, "5★", "Navia", "2026-08-01", BannerType.EVENT, true, PityStatus.WIN_50_50, 42));

        PullsStatisticsData data = StatisticsCalculator.calculatePullsStatistics(
                GameType.GENSHIN,
                pulls,
                BannerFilter.all(),
                (g, n) -> null
        );
        assertEquals(1, data.getFiveStarCount());
        assertEquals(42f, data.getAvgFiveStarPity(), 0.01f);
        assertEquals(42, data.getMinPity());
        assertEquals(42, data.getMaxPity());
        assertNotNull(data.getRecords().getLuckiestFiveStar());
        assertNotNull(data.getRecords().getUnluckiestFiveStar());
        assertEquals("Navia", data.getRecords().getLuckiestFiveStar().getName());
        assertEquals("Navia", data.getRecords().getUnluckiestFiveStar().getName());
        assertEquals(42, data.getRecords().getLuckiestFiveStar().getPity());
    }
}
