package com.revilodev.avarice.card;

public enum BoosterRarity {
    COMMON(0.01D, 0.03D, 0.0F, 0.0F, 1.2D),
    UNCOMMON(0.03D, 0.05D, 0.0F, 0.0F, 1.2D),
    RARE(0.05D, 0.08D, 0.12F, 0.0F, 1.8D),
    EPIC(0.08D, 0.12D, 0.35F, 0.15F, 2.3D),
    LEGENDARY(0.12D, 0.18D, 1.0F, 0.35F, 3.0D);

    private final double minPercent;
    private final double maxPercent;
    private final float multiplierChance;
    private final float loadoutChance;
    private final double maxMultiplier;

    BoosterRarity(double minPercent, double maxPercent, float multiplierChance, float loadoutChance, double maxMultiplier) {
        this.minPercent = minPercent;
        this.maxPercent = maxPercent;
        this.multiplierChance = multiplierChance;
        this.loadoutChance = loadoutChance;
        this.maxMultiplier = maxMultiplier;
    }

    public double minPercent() { return minPercent; }
    public double maxPercent() { return maxPercent; }
    public float multiplierChance() { return multiplierChance; }
    public float loadoutChance() { return loadoutChance; }
    public double maxMultiplier() { return maxMultiplier; }
    public boolean allowsMultiplier() { return multiplierChance > 0.0F; }
    public boolean allowsLoadout() { return loadoutChance > 0.0F; }
}
