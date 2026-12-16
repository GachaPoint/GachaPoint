package ru.menshovanton.gachapoint.ui.fragment.statistics.model;

public final class LuckAssessment {

    public enum LuckTier {
        GODLIKE,
        LUCKY,
        AVERAGE,
        UNLUCKY,
        CURSED,
        NOT_ENOUGH_DATA
    }

    private final Float pityLuckPercentile;
    private final Float winRateLuckPercentile;
    private final LuckTier overallLuckTier;

    public LuckAssessment(Float pityLuckPercentile, Float winRateLuckPercentile, LuckTier overallLuckTier) {
        this.pityLuckPercentile = pityLuckPercentile;
        this.winRateLuckPercentile = winRateLuckPercentile;
        this.overallLuckTier = overallLuckTier != null ? overallLuckTier : LuckTier.NOT_ENOUGH_DATA;
    }

    public Float getPityLuckPercentile() { return pityLuckPercentile; }
    public Float getWinRateLuckPercentile() { return winRateLuckPercentile; }
    public LuckTier getOverallLuckTier() { return overallLuckTier; }
}
