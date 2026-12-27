package com.diogo.world;

public enum Season {
    SPRING(1.35, 0.95, 0.90),
    SUMMER(1.00, 1.00, 1.45),
    AUTUMN(0.75, 1.05, 0.85),
    WINTER(0.38, 1.25, 0.70);

    private final double plantGrowthMultiplier;
    private final double metabolicMultiplier;
    private final double thirstMultiplier;

    Season(double plantGrowthMultiplier, double metabolicMultiplier, double thirstMultiplier) {
        this.plantGrowthMultiplier = plantGrowthMultiplier;
        this.metabolicMultiplier = metabolicMultiplier;
        this.thirstMultiplier = thirstMultiplier;
    }

    public double getPlantGrowthMultiplier() { return plantGrowthMultiplier; }
    public double getMetabolicMultiplier() { return metabolicMultiplier; }
    public double getThirstMultiplier() { return thirstMultiplier; }
}
