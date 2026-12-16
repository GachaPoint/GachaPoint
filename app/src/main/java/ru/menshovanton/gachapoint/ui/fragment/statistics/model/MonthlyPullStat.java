package ru.menshovanton.gachapoint.ui.fragment.statistics.model;

public final class MonthlyPullStat {

    private final int year;
    private final int month;
    private final int totalPulls;
    private final int fiveStarCount;
    private final int fourStarCount;

    public MonthlyPullStat(int year, int month, int totalPulls, int fiveStarCount, int fourStarCount) {
        this.year = year;
        this.month = month;
        this.totalPulls = totalPulls;
        this.fiveStarCount = fiveStarCount;
        this.fourStarCount = fourStarCount;
    }

    public int getYear() { return year; }
    public int getMonth() { return month; }
    public int getTotalPulls() { return totalPulls; }
    public int getFiveStarCount() { return fiveStarCount; }
    public int getFourStarCount() { return fourStarCount; }
}
