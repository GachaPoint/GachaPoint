package ru.menshovanton.gachapoint.ui.fragment.statistics.model;

public final class PityBucket {

    public enum Tier {
        EARLY,
        NORMAL,
        SOFT_PITY,
        HARD_PITY
    }

    private final String label;
    private final int count;
    private final Tier tier;

    public PityBucket(String label, int count, Tier tier) {
        this.label = label;
        this.count = count;
        this.tier = tier;
    }

    public String getLabel() { return label; }
    public int getCount() { return count; }
    public Tier getTier() { return tier; }
}
