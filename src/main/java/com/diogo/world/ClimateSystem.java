package com.diogo.world;

import java.util.Random;

public final class ClimateSystem {
    public static final int TICKS_PER_SEASON = 1200;
    public static final int YEAR_TICKS = TICKS_PER_SEASON * 4;
    public static final int DAY_LENGTH_TICKS = 400;
    public static final int MIN_WEATHER_DURATION = 220;
    public static final int MAX_WEATHER_DURATION = 480;

    private static final Season[] SEASONS = Season.values();

    private int year = 1;
    private Season currentSeason = Season.SPRING;
    private WeatherState currentWeather = WeatherState.CLEAR;
    private int weatherTicksRemaining;
    private double temperature;
    private double seasonProgress;
    private double plantGrowthMultiplier;
    private double metabolicMultiplier;
    private double thirstMultiplier;
    private double visionRangeMultiplier;
    private double lightLevel;
    private boolean night;
    private double dayNightVisionMultiplier;

    public ClimateSystem(Random random) {
        weatherTicksRemaining = random.nextInt(MIN_WEATHER_DURATION, MAX_WEATHER_DURATION + 1);
        updateMultipliers(0L);
    }

    public void update(long tickCount, Random random) {
        year = 1 + (int) (tickCount / YEAR_TICKS);
        int yearTick = (int) (tickCount % YEAR_TICKS);
        currentSeason = SEASONS[yearTick / TICKS_PER_SEASON];

        weatherTicksRemaining--;
        if (weatherTicksRemaining <= 0) {
            currentWeather = chooseWeather(currentSeason, random.nextDouble());
            weatherTicksRemaining = random.nextInt(MIN_WEATHER_DURATION, MAX_WEATHER_DURATION + 1);
        }

        updateMultipliers(tickCount);
    }

    private void updateMultipliers(long tickCount) {
        double dayPhase = (2.0 * Math.PI * (tickCount % DAY_LENGTH_TICKS)) / DAY_LENGTH_TICKS;
        lightLevel = 0.5 + 0.5 * Math.sin(dayPhase);
        night = lightLevel < 0.35;
        dayNightVisionMultiplier = 0.72 + 0.28 * lightLevel;

        int yearTick = (int) (tickCount % YEAR_TICKS);
        double phase = (2.0 * Math.PI * yearTick) / YEAR_TICKS;
        temperature = Math.clamp(
                Math.sin(phase - (Math.PI * 0.25)) + currentWeather.getTemperatureOffset(),
                -1.0, 1.0
        );
        seasonProgress = (yearTick % TICKS_PER_SEASON) / (double) TICKS_PER_SEASON;
        plantGrowthMultiplier = currentSeason.getPlantGrowthMultiplier()
                * currentWeather.getPlantGrowthMultiplier();
        metabolicMultiplier = currentSeason.getMetabolicMultiplier()
                * currentWeather.getMetabolicMultiplier();
        thirstMultiplier = currentSeason.getThirstMultiplier()
                * currentWeather.getThirstMultiplier();
        visionRangeMultiplier = currentWeather.getVisionRangeMultiplier();
    }

    private static WeatherState chooseWeather(Season season, double roll) {
        return switch (season) {
            case SPRING -> roll < 0.45 ? WeatherState.CLEAR
                    : roll < 0.90 ? WeatherState.RAIN : WeatherState.DROUGHT;
            case SUMMER -> roll < 0.45 ? WeatherState.CLEAR
                    : roll < 0.60 ? WeatherState.RAIN : WeatherState.DROUGHT;
            case AUTUMN -> roll < 0.50 ? WeatherState.CLEAR
                    : roll < 0.90 ? WeatherState.RAIN : WeatherState.DROUGHT;
            case WINTER -> roll < 0.65 ? WeatherState.CLEAR
                    : roll < 0.95 ? WeatherState.RAIN : WeatherState.DROUGHT;
        };
    }

    public int getYear() { return year; }
    public Season getCurrentSeason() { return currentSeason; }
    public WeatherState getCurrentWeather() { return currentWeather; }
    public double getTemperature() { return temperature; }
    public double getMoistureSignal() { return currentWeather.getMoistureSignal(); }
    public double getPlantGrowthMultiplier() { return plantGrowthMultiplier; }
    public double getMetabolicMultiplier() { return metabolicMultiplier; }
    public double getThirstMultiplier() { return thirstMultiplier; }
    public double getVisionRangeMultiplier() { return visionRangeMultiplier; }
    public double getLightLevel() { return lightLevel; }
    public boolean isNight() { return night; }
    public double getDayNightVisionMultiplier() { return dayNightVisionMultiplier; }
    public double getSeasonProgress() { return seasonProgress; }
}
