package ru.menshovanton.gachapoint.ui.fragment.statistics.model;

import ru.menshovanton.gachapoint.domain.models.CatalogItem;

public final class CharacterRecords {

    public static final class FrequentItem {
        private final String name;
        private final CatalogItem catalogItem;
        private final int count;

        public FrequentItem(String name, CatalogItem catalogItem, int count) {
            this.name = name;
            this.catalogItem = catalogItem;
            this.count = count;
        }

        public String getName() { return name; }
        public CatalogItem getCatalogItem() { return catalogItem; }
        public int getCount() { return count; }
    }

    private final FiveStarDropItem luckiestFiveStar;
    private final FiveStarDropItem unluckiestFiveStar;
    private final FrequentItem mostFrequentFiveStar;
    private final FrequentItem mostFrequentFourStar;
    private final int bestWinStreak5050;
    private final int currentStreak5050;

    public CharacterRecords(
            FiveStarDropItem luckiestFiveStar,
            FiveStarDropItem unluckiestFiveStar,
            FrequentItem mostFrequentFiveStar,
            FrequentItem mostFrequentFourStar,
            int bestWinStreak5050,
            int currentStreak5050
    ) {
        this.luckiestFiveStar = luckiestFiveStar;
        this.unluckiestFiveStar = unluckiestFiveStar;
        this.mostFrequentFiveStar = mostFrequentFiveStar;
        this.mostFrequentFourStar = mostFrequentFourStar;
        this.bestWinStreak5050 = bestWinStreak5050;
        this.currentStreak5050 = currentStreak5050;
    }

    public FiveStarDropItem getLuckiestFiveStar() { return luckiestFiveStar; }
    public FiveStarDropItem getUnluckiestFiveStar() { return unluckiestFiveStar; }
    public FrequentItem getMostFrequentFiveStar() { return mostFrequentFiveStar; }
    public FrequentItem getMostFrequentFourStar() { return mostFrequentFourStar; }
    public int getBestWinStreak5050() { return bestWinStreak5050; }
    public int getCurrentStreak5050() { return currentStreak5050; }
}
