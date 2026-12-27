package com.diogo.world;

public enum BiomeType {
    WATER(0.55, 2.80, 0.00, 0.00),
    FERTILE(1.00, 1.00, 0.85, 1.00),
    PLAINS(1.00, 1.00, 1.00, 0.55),
    DESERT(0.88, 1.25, 1.75, 0.12);

    private final double speedMultiplier;
    private final double moveCostMultiplier;
    private final double thirstMultiplier;
    private final double plantSpawnWeight;

    BiomeType(double speedMultiplier, double moveCostMultiplier,
              double thirstMultiplier, double plantSpawnWeight) {
        this.speedMultiplier = speedMultiplier;
        this.moveCostMultiplier = moveCostMultiplier;
        this.thirstMultiplier = thirstMultiplier;
        this.plantSpawnWeight = plantSpawnWeight;
    }

    public double getSpeedMultiplier() { return speedMultiplier; }
    public double getMoveCostMultiplier() { return moveCostMultiplier; }
    public double getThirstMultiplier() { return thirstMultiplier; }
    public double getPlantSpawnWeight() { return plantSpawnWeight; }
}
