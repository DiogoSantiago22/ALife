package com.diogo.world;

public enum WeatherState {
    CLEAR(1.00, 1.00, 1.00, 1.00, 0.00, 0.0),
    RAIN(1.30, 0.35, 0.88, 1.05, -0.10, 1.0),
    DROUGHT(0.45, 1.65, 1.05, 1.08, 0.15, -1.0);

    private final double plantGrowthMultiplier;
    private final double thirstMultiplier;
    private final double visionRangeMultiplier;
    private final double metabolicMultiplier;
    private final double temperatureOffset;
    private final double moistureSignal;

    WeatherState(double plantGrowthMultiplier, double thirstMultiplier,
                 double visionRangeMultiplier, double metabolicMultiplier,
                 double temperatureOffset, double moistureSignal) {
        this.plantGrowthMultiplier = plantGrowthMultiplier;
        this.thirstMultiplier = thirstMultiplier;
        this.visionRangeMultiplier = visionRangeMultiplier;
        this.metabolicMultiplier = metabolicMultiplier;
        this.temperatureOffset = temperatureOffset;
        this.moistureSignal = moistureSignal;
    }

    public double getPlantGrowthMultiplier() { return plantGrowthMultiplier; }
    public double getThirstMultiplier() { return thirstMultiplier; }
    public double getVisionRangeMultiplier() { return visionRangeMultiplier; }
    public double getMetabolicMultiplier() { return metabolicMultiplier; }
    public double getTemperatureOffset() { return temperatureOffset; }
    public double getMoistureSignal() { return moistureSignal; }
}
