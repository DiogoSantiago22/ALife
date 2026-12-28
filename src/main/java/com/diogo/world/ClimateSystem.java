package com.diogo.world;

import java.util.Random;

public final class ClimateSystem {
    public static final int TICKS_PER_SEASON = 1200;
    public static final int YEAR_TICKS = TICKS_PER_SEASON * 4;
    public static final int DAY_LENGTH_TICKS = 400;
    public static final int MIN_WEATHER_DURATION = 220;
    public static final int MAX_WEATHER_DURATION = 480;

    private static final Season[] SEASONS = Season.values();

    private final double droughtMultiplier;
    private final TemperatureMode temperatureMode;
    private WeatherState weatherOverride;
    private long lastTickCount;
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
        this(random, 1.0, TemperatureMode.SEASONAL);
    }

    public ClimateSystem(Random random, double droughtMultiplier,
                         TemperatureMode temperatureMode) {
        if (!Double.isFinite(droughtMultiplier) || droughtMultiplier < 0.0
                || temperatureMode == null) {
            throw new IllegalArgumentException("A configuração climática não é válida");
        }
        this.droughtMultiplier = droughtMultiplier;
        this.temperatureMode = temperatureMode;
        if (temperatureMode == TemperatureMode.PERPETUAL_WINTER) {
            currentSeason = Season.WINTER;
        }
        weatherTicksRemaining = random.nextInt(MIN_WEATHER_DURATION, MAX_WEATHER_DURATION + 1);
        updateMultipliers(0L);
    }

    public void update(long tickCount, Random random) {
        lastTickCount = tickCount;
        year = 1 + (int) (tickCount / YEAR_TICKS);
        int yearTick = (int) (tickCount % YEAR_TICKS);
        currentSeason = temperatureMode == TemperatureMode.PERPETUAL_WINTER
                ? Season.WINTER : SEASONS[yearTick / TICKS_PER_SEASON];

        if (weatherOverride == null) {
            weatherTicksRemaining--;
            if (weatherTicksRemaining <= 0) {
                currentWeather = chooseWeather(currentSeason, random.nextDouble(), droughtMultiplier);
                weatherTicksRemaining = random.nextInt(MIN_WEATHER_DURATION, MAX_WEATHER_DURATION + 1);
            }
        } else {
            currentWeather = weatherOverride;
        }

        updateMultipliers(tickCount);
    }

    public void setWeatherOverride(WeatherState weatherOverride) {
        if (this.weatherOverride == weatherOverride) return;
        this.weatherOverride = weatherOverride;
        if (weatherOverride != null) {
            currentWeather = weatherOverride;
            updateMultipliers(lastTickCount);
        } else {
            weatherTicksRemaining = 0;
        }
    }

    private void updateMultipliers(long tickCount) {
        double dayPhase = (2.0 * Math.PI * (tickCount % DAY_LENGTH_TICKS)) / DAY_LENGTH_TICKS;
        lightLevel = 0.5 + 0.5 * Math.sin(dayPhase);
        night = lightLevel < 0.35;
        dayNightVisionMultiplier = 0.72 + 0.28 * lightLevel;

        int yearTick = (int) (tickCount % YEAR_TICKS);
        double phase = (2.0 * Math.PI * yearTick) / YEAR_TICKS;
        if (temperatureMode == TemperatureMode.SEASONAL) {
            temperature = Math.clamp(
                    Math.sin(phase - (Math.PI * 0.25)) + currentWeather.getTemperatureOffset(),
                    -1.0, 1.0
            );
        } else {
            temperature = -0.75;
        }
        seasonProgress = (yearTick % TICKS_PER_SEASON) / (double) TICKS_PER_SEASON;
        double droughtIntensity = currentWeather == WeatherState.DROUGHT ? droughtMultiplier : 1.0;
        double basePlantGrowth = currentSeason.getPlantGrowthMultiplier()
                * currentWeather.getPlantGrowthMultiplier();
        plantGrowthMultiplier = droughtIntensity == 1.0 ? basePlantGrowth
                : droughtIntensity > 0.0 ? basePlantGrowth / droughtIntensity : basePlantGrowth;
        metabolicMultiplier = currentSeason.getMetabolicMultiplier()
                * currentWeather.getMetabolicMultiplier();
        double baseThirst = currentSeason.getThirstMultiplier() * currentWeather.getThirstMultiplier();
        thirstMultiplier = droughtIntensity == 1.0 ? baseThirst : baseThirst * droughtIntensity;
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

    private static WeatherState chooseWeather(Season season, double roll, double droughtMultiplier) {
        if (droughtMultiplier == 1.0) {
            return chooseWeather(season, roll);
        }
        double clearProbability;
        double rainProbability;
        double droughtProbability;
        switch (season) {
            case SPRING -> {
                clearProbability = 0.45;
                rainProbability = 0.45;
                droughtProbability = 0.10;
            }
            case SUMMER -> {
                clearProbability = 0.45;
                rainProbability = 0.15;
                droughtProbability = 0.40;
            }
            case AUTUMN -> {
                clearProbability = 0.50;
                rainProbability = 0.40;
                droughtProbability = 0.10;
            }
            case WINTER -> {
                clearProbability = 0.65;
                rainProbability = 0.30;
                droughtProbability = 0.05;
            }
            default -> throw new IllegalStateException("Estação desconhecida: " + season);
        }
        double weightedDrought = droughtProbability * droughtMultiplier;
        double totalWeight = clearProbability + rainProbability + weightedDrought;
        double clearThreshold = clearProbability / totalWeight;
        double rainThreshold = (clearProbability + rainProbability) / totalWeight;
        return roll < clearThreshold ? WeatherState.CLEAR
                : roll < rainThreshold ? WeatherState.RAIN : WeatherState.DROUGHT;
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
    public double getDroughtMultiplier() { return droughtMultiplier; }
    public TemperatureMode getTemperatureMode() { return temperatureMode; }
    public WeatherState getWeatherOverride() { return weatherOverride; }
}
