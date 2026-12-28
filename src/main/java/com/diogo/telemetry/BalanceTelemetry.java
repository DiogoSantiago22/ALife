package com.diogo.telemetry;

import com.diogo.entity.Creature;
import com.diogo.entity.DeathCause;
import com.diogo.entity.Diet;
import com.diogo.entity.Plant;
import com.diogo.world.BiomeType;
import com.diogo.world.ClimateSystem;
import com.diogo.world.Season;
import com.diogo.world.WeatherState;
import com.diogo.world.World;

import java.util.List;
import java.util.Locale;

public final class BalanceTelemetry {
    private static final int HERBIVORE = 0;
    private static final int CARNIVORE = 1;
    private static final int TRAIT_COUNT = 7;
    private static final int EXPOSURE_STATE_COUNT = 7;
    private static final int MAX_SAMPLES = 64;
    private static final int LIVE_METRIC_COUNT = 13;
    private static final Season[] SEASONS = Season.values();
    private static final WeatherState[] WEATHER_STATES = WeatherState.values();
    private static final String[] LIVE_METRIC_NAMES = {
            "speed", "radius", "vision", "halfAngleDeg", "proxRadius", "mutRate",
            "energy", "stomachRatio", "hydrationRatio", "throttle", "age", "generation", "coatTone"
    };
    private static final String[] EXPOSURE_STATE_NAMES = {
            "hidden", "digesting", "fullSatiety", "nearWater",
            "lowHydration", "dehydrated", "lowEnergy"
    };
    private static final String CSV_FORMAT =
            "%d,%s,%s,%.3f,%d,%d,%d,%.2f,%.2f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.2f,%.2f,%.2f,%.2f,%.4f,%.4f,%.3f,%.3f,%d,%d,%d,%d,%d,%d,%d,%.2f%n";

    private final double[] herbSpeciesConfig = new double[7];
    private final double[] carnSpeciesConfig = new double[7];
    private boolean herbSpeciesConfigCaptured;
    private boolean carnSpeciesConfigCaptured;

    private int initialPlants;
    private int initialHerbivores;
    private int initialCarnivores;
    private int initialBushes;
    private int currentHerbivores;
    private int currentCarnivores;

    private long herbBirths;
    private long carnBirths;
    private long firstHerbReproTick = -1;
    private long firstCarnReproTick = -1;
    private long herbExtinctionTick = -1;
    private long carnExtinctionTick = -1;
    private int maxHerbivoreGeneration;
    private int maxCarnivoreGeneration;

    private long herbDeathsStarvation;
    private long herbDeathsDehydration;
    private long herbDeathsPredation;
    private long herbDeathsOldAge;
    private long carnDeathsStarvation;
    private long carnDeathsDehydration;
    private long carnDeathsOldAge;
    private final long[] herbDeathsBySeason = new long[4];
    private final long[] herbPredationBySeason = new long[4];
    private final long[] carnDeathsBySeason = new long[4];
    private final long[] herbDeathsByWeather = new long[3];
    private final long[] carnDeathsByWeather = new long[3];

    private final long[] deathCount = new long[2];
    private final long[] deathAgeSum = new long[2];
    private final int[] maxAgeAtDeath = new int[2];
    private final double[][] deathTraitSums = new double[2][TRAIT_COUNT];
    private final long[] reproCount = new long[2];
    private final double[] reproParentEnergySum = new double[2];
    private final double[][] reproTraitSums = new double[2][TRAIT_COUNT];

    private long plantsEaten;
    private double plantEnergyRaw;
    private double plantEnergyTaken;
    private long predationMeals;
    private double predationEnergyRaw;
    private double predationEnergyTaken;
    private long carcassesCreated;
    private long carcassMeals;
    private double carcassEnergyTaken;

    private final long[] ticksTotal = new long[2];
    private final long[][] ticksByBiome = new long[2][4];
    private final long[][] ticksByExposureState = new long[2][EXPOSURE_STATE_COUNT];

    private int minPlants = Integer.MAX_VALUE;
    private long minPlantsTick = -1;
    private int maxPlants = Integer.MIN_VALUE;
    private long maxPlantsTick = -1;
    private int peakHerbivores;
    private long peakHerbTick = -1;
    private int peakCarnivores;
    private long peakCarnTick = -1;
    private int minHerbivores = Integer.MAX_VALUE;
    private long minHerbTick = -1;
    private int minCarnivores = Integer.MAX_VALUE;
    private long minCarnTick = -1;

    private long sampleInterval = 50;
    private long nextSampleTick;
    private int sampleCount;

    private final long[] sampleTicks = new long[MAX_SAMPLES];
    private final int[] sampleSeasonOrd = new int[MAX_SAMPLES];
    private final int[] sampleWeatherOrd = new int[MAX_SAMPLES];
    private final int[] samplePlants = new int[MAX_SAMPLES];
    private final int[] sampleHerbCount = new int[MAX_SAMPLES];
    private final int[] sampleCarnCount = new int[MAX_SAMPLES];
    private final int[] sampleHerbMaxGen = new int[MAX_SAMPLES];
    private final int[] sampleCarnMaxGen = new int[MAX_SAMPLES];
    private final long[] sampleHerbDeathP = new long[MAX_SAMPLES];
    private final long[] sampleHerbDeathS = new long[MAX_SAMPLES];
    private final long[] sampleHerbDeathD = new long[MAX_SAMPLES];
    private final long[] sampleCarnDeathS = new long[MAX_SAMPLES];
    private final long[] sampleCarnDeathD = new long[MAX_SAMPLES];
    private final double[] sampleTemperature = new double[MAX_SAMPLES];
    private final double[] sampleHerbAvgEnergy = new double[MAX_SAMPLES];
    private final double[] sampleCarnAvgEnergy = new double[MAX_SAMPLES];
    private final double[] sampleHerbAvgHydration = new double[MAX_SAMPLES];
    private final double[] sampleCarnAvgHydration = new double[MAX_SAMPLES];
    private final double[] sampleHerbAvgSpeed = new double[MAX_SAMPLES];
    private final double[] sampleCarnAvgSpeed = new double[MAX_SAMPLES];
    private final double[] sampleHerbAvgRadius = new double[MAX_SAMPLES];
    private final double[] sampleCarnAvgRadius = new double[MAX_SAMPLES];
    private final double[] sampleHerbAvgVision = new double[MAX_SAMPLES];
    private final double[] sampleCarnAvgVision = new double[MAX_SAMPLES];
    private final double[] sampleHerbAvgHalfAngleDeg = new double[MAX_SAMPLES];
    private final double[] sampleCarnAvgHalfAngleDeg = new double[MAX_SAMPLES];
    private final double[] sampleHerbAvgMutationRate = new double[MAX_SAMPLES];
    private final double[] sampleCarnAvgMutationRate = new double[MAX_SAMPLES];
    private final double[] sampleHerbAvgCoatTone = new double[MAX_SAMPLES];
    private final double[] sampleCarnAvgCoatTone = new double[MAX_SAMPLES];
    private final double[] sampleTotalSysEnergy = new double[MAX_SAMPLES];

    public void initialize(World world, int initialPlants, int initialHerbivores,
                           int initialCarnivores, int initialBushes) {
        reset();
        this.initialPlants = initialPlants;
        this.initialHerbivores = initialHerbivores;
        this.initialCarnivores = initialCarnivores;
        this.initialBushes = initialBushes;
        this.currentHerbivores = initialHerbivores;
        this.currentCarnivores = initialCarnivores;

        List<Creature> creatures = world.getCreatures();
        for (int i = 0; i < creatures.size(); i++) {
            Creature creature = creatures.get(i);
            captureSpeciesConfig(creature);
            updateMaximumGeneration(creature);
        }
        sampleIfDue(world);
    }

    private void reset() {
        herbSpeciesConfigCaptured = false;
        carnSpeciesConfigCaptured = false;
        initialPlants = 0;
        initialHerbivores = 0;
        initialCarnivores = 0;
        initialBushes = 0;
        currentHerbivores = 0;
        currentCarnivores = 0;
        herbBirths = 0;
        carnBirths = 0;
        firstHerbReproTick = -1;
        firstCarnReproTick = -1;
        herbExtinctionTick = -1;
        carnExtinctionTick = -1;
        maxHerbivoreGeneration = 0;
        maxCarnivoreGeneration = 0;
        herbDeathsStarvation = 0;
        herbDeathsDehydration = 0;
        herbDeathsPredation = 0;
        herbDeathsOldAge = 0;
        carnDeathsStarvation = 0;
        carnDeathsDehydration = 0;
        carnDeathsOldAge = 0;
        plantsEaten = 0;
        plantEnergyRaw = 0.0;
        plantEnergyTaken = 0.0;
        predationMeals = 0;
        predationEnergyRaw = 0.0;
        predationEnergyTaken = 0.0;
        carcassesCreated = 0;
        carcassMeals = 0;
        carcassEnergyTaken = 0.0;
        minPlants = Integer.MAX_VALUE;
        minPlantsTick = -1;
        maxPlants = Integer.MIN_VALUE;
        maxPlantsTick = -1;
        peakHerbivores = 0;
        peakHerbTick = -1;
        peakCarnivores = 0;
        peakCarnTick = -1;
        minHerbivores = Integer.MAX_VALUE;
        minHerbTick = -1;
        minCarnivores = Integer.MAX_VALUE;
        minCarnTick = -1;
        sampleInterval = 50;
        nextSampleTick = 0;
        sampleCount = 0;
        clear(herbSpeciesConfig);
        clear(carnSpeciesConfig);
        clear(herbDeathsBySeason);
        clear(herbPredationBySeason);
        clear(carnDeathsBySeason);
        clear(herbDeathsByWeather);
        clear(carnDeathsByWeather);
        clear(deathCount);
        clear(deathAgeSum);
        clear(maxAgeAtDeath);
        clear(reproCount);
        clear(reproParentEnergySum);
        clear(ticksTotal);
        for (int species = 0; species < 2; species++) {
            clear(deathTraitSums[species]);
            clear(reproTraitSums[species]);
            clear(ticksByBiome[species]);
            clear(ticksByExposureState[species]);
        }
    }

    private static void clear(long[] values) {
        for (int i = 0; i < values.length; i++) values[i] = 0L;
    }

    private static void clear(int[] values) {
        for (int i = 0; i < values.length; i++) values[i] = 0;
    }

    private static void clear(double[] values) {
        for (int i = 0; i < values.length; i++) values[i] = 0.0;
    }

    public void captureSpeciesConfig(Creature creature) {
        double[] target;
        if (creature.getDiet() == Diet.HERBIVORE) {
            if (herbSpeciesConfigCaptured) return;
            herbSpeciesConfigCaptured = true;
            target = herbSpeciesConfig;
        } else if (creature.getDiet() == Diet.CARNIVORE) {
            if (carnSpeciesConfigCaptured) return;
            carnSpeciesConfigCaptured = true;
            target = carnSpeciesConfig;
        } else {
            return;
        }
        target[0] = creature.getMaxStomachCapacity();
        target[1] = creature.getDigestionRate();
        target[2] = creature.getSatietyThresholdRatio();
        target[3] = creature.getDigestionSlowdownFactor();
        target[4] = creature.getMaxHydration();
        target[5] = creature.getThirstRate();
        target[6] = creature.getDrinkRate();
    }

    public void recordCreatureExposure(Creature creature, BiomeType biome,
                                       boolean nearWater, double slowdownThreshold) {
        int species = speciesIndex(creature);
        if (species < 0) return;
        ticksTotal[species]++;
        ticksByBiome[species][biome.ordinal()]++;
        if (creature.isHidden()) ticksByExposureState[species][0]++;
        if (creature.isDigesting()) ticksByExposureState[species][1]++;
        if (!creature.canEat()) ticksByExposureState[species][2]++;
        if (nearWater) ticksByExposureState[species][3]++;
        if (creature.getHydration() <= 25.0) ticksByExposureState[species][4]++;
        if (creature.getHydration() <= 0.0) ticksByExposureState[species][5]++;
        if (creature.getEnergy() <= slowdownThreshold) ticksByExposureState[species][6]++;
    }

    public void recordDeath(Creature creature, Season season, WeatherState weather, long tick) {
        recordDeathWithCause(creature, creature.getDeathCause(), season, weather);
    }

    public void recordPlantEaten(double rawEnergy, double energyTaken) {
        plantsEaten++;
        plantEnergyRaw += rawEnergy;
        plantEnergyTaken += energyTaken;
    }

    public void recordPredation(double rawEnergy, double energyTaken, Creature prey,
                                Season season, WeatherState weather, long tick) {
        predationMeals++;
        predationEnergyRaw += rawEnergy;
        predationEnergyTaken += energyTaken;
        recordDeathWithCause(prey, DeathCause.PREDATION, season, weather);
    }

    public void recordCarcassCreated() {
        carcassesCreated++;
    }

    public void recordCarcassMeal(double energyTaken) {
        if (energyTaken <= 0.0) return;
        carcassMeals++;
        carcassEnergyTaken += energyTaken;
    }

    private void recordDeathWithCause(Creature creature, DeathCause cause,
                                      Season season, WeatherState weather) {
        int species = speciesIndex(creature);
        if (species < 0) return;
        deathCount[species]++;
        deathAgeSum[species] += creature.getAge();
        maxAgeAtDeath[species] = Math.max(maxAgeAtDeath[species], creature.getAge());
        addTraits(deathTraitSums[species], creature);

        int seasonIndex = season.ordinal();
        int weatherIndex = weather.ordinal();
        if (species == HERBIVORE) {
            herbDeathsBySeason[seasonIndex]++;
            herbDeathsByWeather[weatherIndex]++;
            if (cause == DeathCause.STARVATION) herbDeathsStarvation++;
            else if (cause == DeathCause.DEHYDRATION) herbDeathsDehydration++;
            else if (cause == DeathCause.PREDATION) {
                herbDeathsPredation++;
                herbPredationBySeason[seasonIndex]++;
            } else if (cause == DeathCause.OLD_AGE) herbDeathsOldAge++;
            if (currentHerbivores > 0) currentHerbivores--;
        } else {
            carnDeathsBySeason[seasonIndex]++;
            carnDeathsByWeather[weatherIndex]++;
            if (cause == DeathCause.STARVATION) carnDeathsStarvation++;
            else if (cause == DeathCause.DEHYDRATION) carnDeathsDehydration++;
            else if (cause == DeathCause.OLD_AGE) carnDeathsOldAge++;
            if (currentCarnivores > 0) currentCarnivores--;
        }
    }

    public void recordBirth(Creature parent, Creature child, double parentEnergyBefore, long tick) {
        int species = speciesIndex(parent);
        if (species < 0) return;
        reproCount[species]++;
        reproParentEnergySum[species] += parentEnergyBefore;
        addTraits(reproTraitSums[species], parent);
        updateMaximumGeneration(child);
        if (species == HERBIVORE) {
            herbBirths++;
            currentHerbivores++;
            if (firstHerbReproTick < 0) firstHerbReproTick = tick;
        } else {
            carnBirths++;
            currentCarnivores++;
            if (firstCarnReproTick < 0) firstCarnReproTick = tick;
        }
    }

    public void onEndOfTick(World world) {
        long tick = world.getTickCount();
        if (currentHerbivores == 0 && herbExtinctionTick < 0) herbExtinctionTick = tick;
        if (currentCarnivores == 0 && carnExtinctionTick < 0) carnExtinctionTick = tick;
        sampleIfDue(world);
    }

    private void sampleIfDue(World world) {
        long tick = world.getTickCount();
        if (tick < nextSampleTick) return;
        if (sampleCount == MAX_SAMPLES) compactSamples();

        int index = sampleCount;
        int plants = world.getPlants().size();
        int herbs = 0;
        int carns = 0;
        double systemEnergy = 0.0;
        double herbEnergy = 0.0, carnEnergy = 0.0;
        double herbHydration = 0.0, carnHydration = 0.0;
        double herbSpeed = 0.0, carnSpeed = 0.0;
        double herbRadius = 0.0, carnRadius = 0.0;
        double herbVision = 0.0, carnVision = 0.0;
        double herbHalfAngle = 0.0, carnHalfAngle = 0.0;
        double herbMutation = 0.0, carnMutation = 0.0;
        double herbCoatTone = 0.0, carnCoatTone = 0.0;

        List<Plant> plantList = world.getPlants();
        for (int i = 0; i < plantList.size(); i++) systemEnergy += plantList.get(i).getEnergy();
        List<Creature> creatures = world.getCreatures();
        for (int i = 0; i < creatures.size(); i++) {
            Creature creature = creatures.get(i);
            if (!creature.isAlive()) continue;
            systemEnergy += creature.getEnergy() + creature.getStomachEnergy();
            if (creature.getDiet() == Diet.HERBIVORE) {
                herbs++;
                herbEnergy += creature.getEnergy();
                herbHydration += creature.getHydration();
                herbSpeed += creature.getBaseSpeed();
                herbRadius += creature.getRadius();
                herbVision += creature.getFrontRadius();
                herbHalfAngle += Math.toDegrees(creature.getFrontHalfAngle());
                herbMutation += creature.getGenome().getMutationRate();
                herbCoatTone += creature.getCoatTone();
            } else {
                carns++;
                carnEnergy += creature.getEnergy();
                carnHydration += creature.getHydration();
                carnSpeed += creature.getBaseSpeed();
                carnRadius += creature.getRadius();
                carnVision += creature.getFrontRadius();
                carnHalfAngle += Math.toDegrees(creature.getFrontHalfAngle());
                carnMutation += creature.getGenome().getMutationRate();
                carnCoatTone += creature.getCoatTone();
            }
        }

        sampleTicks[index] = tick;
        ClimateSystem climate = world.getClimate();
        sampleSeasonOrd[index] = climate.getCurrentSeason().ordinal();
        sampleWeatherOrd[index] = climate.getCurrentWeather().ordinal();
        sampleTemperature[index] = climate.getTemperature();
        samplePlants[index] = plants;
        sampleHerbCount[index] = herbs;
        sampleCarnCount[index] = carns;
        sampleHerbAvgEnergy[index] = average(herbEnergy, herbs);
        sampleCarnAvgEnergy[index] = average(carnEnergy, carns);
        sampleHerbAvgHydration[index] = average(herbHydration, herbs);
        sampleCarnAvgHydration[index] = average(carnHydration, carns);
        sampleHerbAvgSpeed[index] = average(herbSpeed, herbs);
        sampleCarnAvgSpeed[index] = average(carnSpeed, carns);
        sampleHerbAvgRadius[index] = average(herbRadius, herbs);
        sampleCarnAvgRadius[index] = average(carnRadius, carns);
        sampleHerbAvgVision[index] = average(herbVision, herbs);
        sampleCarnAvgVision[index] = average(carnVision, carns);
        sampleHerbAvgHalfAngleDeg[index] = average(herbHalfAngle, herbs);
        sampleCarnAvgHalfAngleDeg[index] = average(carnHalfAngle, carns);
        sampleHerbAvgMutationRate[index] = average(herbMutation, herbs);
        sampleCarnAvgMutationRate[index] = average(carnMutation, carns);
        sampleHerbAvgCoatTone[index] = average(herbCoatTone, herbs);
        sampleCarnAvgCoatTone[index] = average(carnCoatTone, carns);
        sampleHerbMaxGen[index] = maxHerbivoreGeneration;
        sampleCarnMaxGen[index] = maxCarnivoreGeneration;
        sampleHerbDeathP[index] = herbDeathsPredation;
        sampleHerbDeathS[index] = herbDeathsStarvation;
        sampleHerbDeathD[index] = herbDeathsDehydration;
        sampleCarnDeathS[index] = carnDeathsStarvation;
        sampleCarnDeathD[index] = carnDeathsDehydration;
        sampleTotalSysEnergy[index] = systemEnergy;

        updatePopulationMilestones(tick, plants, herbs, carns, sampleCount == 0);
        sampleCount++;
        nextSampleTick = tick + sampleInterval;
    }

    private void updatePopulationMilestones(long tick, int plants, int herbs, int carns, boolean first) {
        if (first || plants < minPlants) {
            minPlants = plants;
            minPlantsTick = tick;
        }
        if (first || plants > maxPlants) {
            maxPlants = plants;
            maxPlantsTick = tick;
        }
        if (first || herbs > peakHerbivores) {
            peakHerbivores = herbs;
            peakHerbTick = tick;
        }
        if (first || carns > peakCarnivores) {
            peakCarnivores = carns;
            peakCarnTick = tick;
        }
        if (first || herbs < minHerbivores) {
            minHerbivores = herbs;
            minHerbTick = tick;
        }
        if (first || carns < minCarnivores) {
            minCarnivores = carns;
            minCarnTick = tick;
        }
    }

    private void compactSamples() {
        compact(sampleTicks);
        compact(sampleSeasonOrd);
        compact(sampleWeatherOrd);
        compact(samplePlants);
        compact(sampleHerbCount);
        compact(sampleCarnCount);
        compact(sampleHerbMaxGen);
        compact(sampleCarnMaxGen);
        compact(sampleHerbDeathP);
        compact(sampleHerbDeathS);
        compact(sampleHerbDeathD);
        compact(sampleCarnDeathS);
        compact(sampleCarnDeathD);
        compact(sampleTemperature);
        compact(sampleHerbAvgEnergy);
        compact(sampleCarnAvgEnergy);
        compact(sampleHerbAvgHydration);
        compact(sampleCarnAvgHydration);
        compact(sampleHerbAvgSpeed);
        compact(sampleCarnAvgSpeed);
        compact(sampleHerbAvgRadius);
        compact(sampleCarnAvgRadius);
        compact(sampleHerbAvgVision);
        compact(sampleCarnAvgVision);
        compact(sampleHerbAvgHalfAngleDeg);
        compact(sampleCarnAvgHalfAngleDeg);
        compact(sampleHerbAvgMutationRate);
        compact(sampleCarnAvgMutationRate);
        compact(sampleHerbAvgCoatTone);
        compact(sampleCarnAvgCoatTone);
        compact(sampleTotalSysEnergy);
        sampleCount = MAX_SAMPLES / 2;
        sampleInterval *= 2;
        nextSampleTick = sampleTicks[sampleCount - 1] + sampleInterval;
    }

    private static void compact(long[] values) {
        for (int i = 0; i < MAX_SAMPLES / 2; i++) values[i] = values[i * 2];
    }

    private static void compact(int[] values) {
        for (int i = 0; i < MAX_SAMPLES / 2; i++) values[i] = values[i * 2];
    }

    private static void compact(double[] values) {
        for (int i = 0; i < MAX_SAMPLES / 2; i++) values[i] = values[i * 2];
    }

    private void updateMaximumGeneration(Creature creature) {
        if (creature.getDiet() == Diet.HERBIVORE) {
            maxHerbivoreGeneration = Math.max(maxHerbivoreGeneration, creature.getGeneration());
        } else if (creature.getDiet() == Diet.CARNIVORE) {
            maxCarnivoreGeneration = Math.max(maxCarnivoreGeneration, creature.getGeneration());
        }
    }

    private static int speciesIndex(Creature creature) {
        if (creature.getDiet() == Diet.HERBIVORE) return HERBIVORE;
        if (creature.getDiet() == Diet.CARNIVORE) return CARNIVORE;
        return -1;
    }

    private static void addTraits(double[] sums, Creature creature) {
        sums[0] += creature.getBaseSpeed();
        sums[1] += creature.getRadius();
        sums[2] += creature.getFrontRadius();
        sums[3] += Math.toDegrees(creature.getFrontHalfAngle());
        sums[4] += creature.getProximityRadius();
        sums[5] += creature.getGenome().getMutationRate();
        sums[6] += creature.getCoatTone();
    }

    private static double average(double sum, long count) {
        return count == 0 ? 0.0 : sum / count;
    }

    private static double percent(long value, long total) {
        return total == 0 ? 0.0 : (100.0 * value) / total;
    }

    public long getHerbDeathsStarvation() { return herbDeathsStarvation; }
    public long getHerbDeathsDehydration() { return herbDeathsDehydration; }
    public long getHerbDeathsPredation() { return herbDeathsPredation; }
    public long getHerbDeathsOldAge() { return herbDeathsOldAge; }
    public long getCarnDeathsStarvation() { return carnDeathsStarvation; }
    public long getCarnDeathsDehydration() { return carnDeathsDehydration; }
    public long getCarnDeathsOldAge() { return carnDeathsOldAge; }
    public int getMaxHerbivoreGeneration() { return maxHerbivoreGeneration; }
    public int getMaxCarnivoreGeneration() { return maxCarnivoreGeneration; }

    public String buildReport(World world) {
        StringBuilder report = new StringBuilder(16000);
        appendConfig(report, world);
        appendTerrain(report, world);
        appendMilestones(report, world);
        appendSelection(report);
        appendEnergy(report);
        appendExposure(report);
        report.append("[LIVING SNAPSHOT]\n");
        appendLivingSnapshot(report, world, Diet.HERBIVORE, "HERBIVORE");
        appendLivingSnapshot(report, world, Diet.CARNIVORE, "CARNIVORE");
        appendTimeSeries(report, world);
        return report.toString();
    }

    private void appendConfig(StringBuilder report, World world) {
        report.append("[CONFIG]\n");
        appendFormat(report, "seed=%d%n", world.getSeed());
        appendFormat(report, "preset=%s terrainLayout=%s mutationMultiplier=%.3f droughtMultiplier=%.3f temperatureMode=%s%n",
                world.getPresetName(), world.getTerrainLayout(), world.getMutationMultiplier(),
                world.getDroughtMultiplier(), world.getTemperatureMode());
        WeatherState weatherOverride = world.getClimate().getWeatherOverride();
        appendFormat(report, "weatherOverride=%s%n",
                weatherOverride == null ? "AUTO" : weatherOverride.name());
        appendFormat(report, "camouflage=%s%n", world.isCamouflageEnabled());
        appendFormat(report, "world=%.1fx%.1f plantsPerTick=%d maxPlants=%d slowdownThreshold=%.3f reproductionThreshold=%.3f predatorAbsorptionRate=%.3f%n",
                world.getWidth(), world.getHeight(), world.getPlantsPerTick(), world.getMaxPlants(),
                world.getSlowdownThreshold(), world.getReproductionThreshold(), world.getPredatorAbsorptionRate());
        appendFormat(report, "turnRate herbivore=%.3f carnivore=%.3f predationBaseEnergy=%.3f%n",
                world.getHerbivoreMaxTurnRate(), world.getCarnivoreMaxTurnRate(), world.getPredationBaseEnergy());
        appendFormat(report, "initial plants=%d herb=%d carn=%d bushes=%d%n",
                initialPlants, initialHerbivores, initialCarnivores, initialBushes);
        appendSpeciesConfig(report, "HERBIVORE", herbSpeciesConfigCaptured, herbSpeciesConfig);
        appendSpeciesConfig(report, "CARNIVORE", carnSpeciesConfigCaptured, carnSpeciesConfig);
    }

    private static void appendSpeciesConfig(StringBuilder report, String name,
                                            boolean captured, double[] config) {
        if (!captured) {
            report.append(name).append(" config=unavailable\n");
            return;
        }
        appendFormat(report,
                "%s stomachMax=%.2f digestionRate=%.3f satietyRatio=%.3f digestionSlowdown=%.3f maxHydration=%.2f thirstRate=%.4f drinkRate=%.2f%n",
                name, config[0], config[1], config[2], config[3], config[4], config[5], config[6]);
    }

    private static void appendTerrain(StringBuilder report, World world) {
        long[] biomeCells = new long[4];
        int cols = world.getTerrain().getCols();
        int rows = world.getTerrain().getRows();
        long total = (long) cols * rows;
        for (int i = 0; i < total; i++) {
            biomeCells[world.getTerrain().getBiomeAtCell(i).ordinal()]++;
        }
        report.append("[TERRAIN]\n");
        appendFormat(report, "WATER=%.2f%% FERTILE=%.2f%% PLAINS=%.2f%% DESERT=%.2f%%%n",
                percent(biomeCells[BiomeType.WATER.ordinal()], total),
                percent(biomeCells[BiomeType.FERTILE.ordinal()], total),
                percent(biomeCells[BiomeType.PLAINS.ordinal()], total),
                percent(biomeCells[BiomeType.DESERT.ordinal()], total));
    }

    private void appendMilestones(StringBuilder report, World world) {
        ClimateSystem climate = world.getClimate();
        report.append("[MILESTONES & SUMMARY]\n");
        appendFormat(report, "tick=%d year=%d season=%s weather=%s temperature=%.3f progress=%.3f%n",
                world.getTickCount(), climate.getYear(), climate.getCurrentSeason(),
                climate.getCurrentWeather(), climate.getTemperature(), climate.getSeasonProgress());
        appendFormat(report, "extinction herb=%d carn=%d firstReproduction herb=%d carn=%d%n",
                herbExtinctionTick, carnExtinctionTick, firstHerbReproTick, firstCarnReproTick);
        appendFormat(report, "plants min=%d@%d max=%d@%d%n",
                minPlants, minPlantsTick, maxPlants, maxPlantsTick);
        appendFormat(report, "herbivores min=%d@%d peak=%d@%d | carnivores min=%d@%d peak=%d@%d%n",
                minHerbivores, minHerbTick, peakHerbivores, peakHerbTick,
                minCarnivores, minCarnTick, peakCarnivores, peakCarnTick);
        appendFormat(report, "maxGen herb=%d carn=%d births herb=%d carn=%d%n",
                maxHerbivoreGeneration, maxCarnivoreGeneration, herbBirths, carnBirths);
        appendFormat(report, "deaths herb starvation=%d dehydration=%d predation=%d oldAge=%d | carn starvation=%d dehydration=%d oldAge=%d%n",
                herbDeathsStarvation, herbDeathsDehydration, herbDeathsPredation, herbDeathsOldAge,
                carnDeathsStarvation, carnDeathsDehydration, carnDeathsOldAge);
        appendFormat(report, "deathAge herb avg=%.2f max=%d | carn avg=%.2f max=%d%n",
                average(deathAgeSum[HERBIVORE], deathCount[HERBIVORE]), maxAgeAtDeath[HERBIVORE],
                average(deathAgeSum[CARNIVORE], deathCount[CARNIVORE]), maxAgeAtDeath[CARNIVORE]);
    }

    private void appendSelection(StringBuilder report) {
        report.append("[SELECTION & TRAITS]\n");
        appendTraitComparison(report, "HERBIVORE", HERBIVORE);
        appendTraitComparison(report, "CARNIVORE", CARNIVORE);
    }

    private void appendTraitComparison(StringBuilder report, String name, int species) {
        report.append(name).append(' ');
        appendTraitSide(report, "died", deathCount[species], deathTraitSums[species]);
        report.append(" | ");
        appendTraitSide(report, "reproduced", reproCount[species], reproTraitSums[species]);
        appendFormat(report, " parentEnergyAvg=%.2f%n",
                average(reproParentEnergySum[species], reproCount[species]));
    }

    private static void appendTraitSide(StringBuilder report, String label, long count, double[] sums) {
        appendFormat(report, "%s[n=%d speed=%.3f radius=%.3f vision=%.3f halfAngleDeg=%.2f proxRadius=%.3f mutRate=%.4f coatTone=%.3f]",
                label, count, average(sums[0], count), average(sums[1], count),
                average(sums[2], count), average(sums[3], count),
                average(sums[4], count), average(sums[5], count), average(sums[6], count));
    }

    private void appendEnergy(StringBuilder report) {
        report.append("[ENERGY & FEEDING]\n");
        appendFormat(report, "plants meals=%d raw=%.2f absorbed=%.2f wasted=%.2f%n",
                plantsEaten, plantEnergyRaw, plantEnergyTaken, plantEnergyRaw - plantEnergyTaken);
        appendFormat(report, "predation meals=%d raw=%.2f absorbed=%.2f wasted=%.2f%n",
                predationMeals, predationEnergyRaw, predationEnergyTaken,
                predationEnergyRaw - predationEnergyTaken);
        appendFormat(report, "carcasses created=%d meals=%d energyTaken=%.2f%n",
                carcassesCreated, carcassMeals, carcassEnergyTaken);
        appendFormat(report, "parentEnergyAvg herb=%.2f carn=%.2f%n",
                average(reproParentEnergySum[HERBIVORE], reproCount[HERBIVORE]),
                average(reproParentEnergySum[CARNIVORE], reproCount[CARNIVORE]));
    }

    private void appendExposure(StringBuilder report) {
        report.append("[EXPOSURE & CONTEXT]\n");
        appendExposureForSpecies(report, HERBIVORE, "HERBIVORE");
        appendExposureForSpecies(report, CARNIVORE, "CARNIVORE");
        report.append("deathsBySeason herb=");
        appendSeasonValues(report, herbDeathsBySeason);
        report.append(" predation=");
        appendSeasonValues(report, herbPredationBySeason);
        report.append(" carn=");
        appendSeasonValues(report, carnDeathsBySeason);
        report.append('\n').append("deathsByWeather herb=");
        appendWeatherValues(report, herbDeathsByWeather);
        report.append(" carn=");
        appendWeatherValues(report, carnDeathsByWeather);
        report.append('\n');
    }

    private void appendExposureForSpecies(StringBuilder report, int species, String name) {
        long total = ticksTotal[species];
        report.append(name).append(" creatureTicks=").append(total).append(" biomes=");
        for (int biome = 0; biome < 4; biome++) {
            if (biome > 0) report.append(',');
            appendFormat(report, "%s:%.1f%%", BiomeType.values()[biome],
                    percent(ticksByBiome[species][biome], total));
        }
        report.append(" states=");
        for (int state = 0; state < EXPOSURE_STATE_COUNT; state++) {
            if (state > 0) report.append(',');
            appendFormat(report, "%s:%.1f%%", EXPOSURE_STATE_NAMES[state],
                    percent(ticksByExposureState[species][state], total));
        }
        report.append('\n');
    }

    private static void appendSeasonValues(StringBuilder report, long[] values) {
        for (int season = 0; season < values.length; season++) {
            if (season > 0) report.append(',');
            report.append(SEASONS[season]).append(':').append(values[season]);
        }
    }

    private static void appendWeatherValues(StringBuilder report, long[] values) {
        for (int weather = 0; weather < values.length; weather++) {
            if (weather > 0) report.append(',');
            report.append(WEATHER_STATES[weather]).append(':').append(values[weather]);
        }
    }

    private void appendLivingSnapshot(StringBuilder report, World world, Diet diet, String name) {
        double[] sums = new double[LIVE_METRIC_COUNT];
        double[] minima = new double[LIVE_METRIC_COUNT];
        double[] maxima = new double[LIVE_METRIC_COUNT];
        for (int metric = 0; metric < LIVE_METRIC_COUNT; metric++) {
            minima[metric] = Double.MAX_VALUE;
            maxima[metric] = -Double.MAX_VALUE;
        }
        int count = 0;
        List<Creature> creatures = world.getCreatures();
        for (int i = 0; i < creatures.size(); i++) {
            Creature creature = creatures.get(i);
            if (!creature.isAlive() || creature.getDiet() != diet) continue;
            count++;
            addLiveMetric(sums, minima, maxima, 0, creature.getBaseSpeed());
            addLiveMetric(sums, minima, maxima, 1, creature.getRadius());
            addLiveMetric(sums, minima, maxima, 2, creature.getFrontRadius());
            addLiveMetric(sums, minima, maxima, 3, Math.toDegrees(creature.getFrontHalfAngle()));
            addLiveMetric(sums, minima, maxima, 4, creature.getProximityRadius());
            addLiveMetric(sums, minima, maxima, 5, creature.getGenome().getMutationRate());
            addLiveMetric(sums, minima, maxima, 6, creature.getEnergy());
            addLiveMetric(sums, minima, maxima, 7, creature.getStomachRatio());
            addLiveMetric(sums, minima, maxima, 8, creature.getHydrationRatio());
            addLiveMetric(sums, minima, maxima, 9, creature.getThrottle());
            addLiveMetric(sums, minima, maxima, 10, creature.getAge());
            addLiveMetric(sums, minima, maxima, 11, creature.getGeneration());
            addLiveMetric(sums, minima, maxima, 12, creature.getCoatTone());
        }
        if (count == 0) {
            report.append(name).append(": none\n");
            return;
        }
        report.append(name).append(" count=").append(count);
        for (int metric = 0; metric < LIVE_METRIC_COUNT; metric++) {
            appendFormat(report, " %s=%.3f[%.3f,%.3f]", LIVE_METRIC_NAMES[metric],
                    sums[metric] / count, minima[metric], maxima[metric]);
        }
        report.append('\n');
    }

    private static void addLiveMetric(double[] sums, double[] minima, double[] maxima,
                                      int index, double value) {
        sums[index] += value;
        minima[index] = Math.min(minima[index], value);
        maxima[index] = Math.max(maxima[index], value);
    }

    private void appendTimeSeries(StringBuilder report, World world) {
        report.append("[TIME_SERIES_CSV]\n");
        report.append("tick,season,weather,temp,plants,h,c,hE,cE,hHyd,cHyd,hSpd,cSpd,hRad,cRad,hVis,cVis,hAng,cAng,hMut,cMut,hCoat,cCoat,hMaxGen,cMaxGen,hDP,hDS,hDD,cDS,cDD,sysE\n");
        for (int i = 0; i < sampleCount; i++) {
            appendSampleCsvRow(report, i);
        }
        long currentTick = world.getTickCount();
        if (sampleCount == 0 || currentTick > sampleTicks[sampleCount - 1]) {
            appendCurrentCsvRow(report, world);
        }
    }

    private void appendSampleCsvRow(StringBuilder report, int i) {
        appendCsvRow(report, sampleTicks[i], SEASONS[sampleSeasonOrd[i]], WEATHER_STATES[sampleWeatherOrd[i]],
                sampleTemperature[i], samplePlants[i], sampleHerbCount[i], sampleCarnCount[i],
                sampleHerbAvgEnergy[i], sampleCarnAvgEnergy[i], sampleHerbAvgHydration[i],
                sampleCarnAvgHydration[i], sampleHerbAvgSpeed[i], sampleCarnAvgSpeed[i],
                sampleHerbAvgRadius[i], sampleCarnAvgRadius[i], sampleHerbAvgVision[i],
                sampleCarnAvgVision[i], sampleHerbAvgHalfAngleDeg[i], sampleCarnAvgHalfAngleDeg[i],
                sampleHerbAvgMutationRate[i], sampleCarnAvgMutationRate[i],
                sampleHerbAvgCoatTone[i], sampleCarnAvgCoatTone[i], sampleHerbMaxGen[i],
                sampleCarnMaxGen[i], sampleHerbDeathP[i], sampleHerbDeathS[i], sampleHerbDeathD[i],
                sampleCarnDeathS[i], sampleCarnDeathD[i], sampleTotalSysEnergy[i]);
    }

    private void appendCurrentCsvRow(StringBuilder report, World world) {
        int herbs = 0, carns = 0;
        double herbEnergy = 0.0, carnEnergy = 0.0;
        double herbHydration = 0.0, carnHydration = 0.0;
        double herbSpeed = 0.0, carnSpeed = 0.0;
        double herbRadius = 0.0, carnRadius = 0.0;
        double herbVision = 0.0, carnVision = 0.0;
        double herbHalfAngle = 0.0, carnHalfAngle = 0.0;
        double herbMutation = 0.0, carnMutation = 0.0;
        double herbCoatTone = 0.0, carnCoatTone = 0.0;
        double systemEnergy = 0.0;
        List<Plant> plants = world.getPlants();
        for (int i = 0; i < plants.size(); i++) systemEnergy += plants.get(i).getEnergy();
        List<Creature> creatures = world.getCreatures();
        for (int i = 0; i < creatures.size(); i++) {
            Creature creature = creatures.get(i);
            if (!creature.isAlive()) continue;
            systemEnergy += creature.getEnergy() + creature.getStomachEnergy();
            if (creature.getDiet() == Diet.HERBIVORE) {
                herbs++;
                herbEnergy += creature.getEnergy();
                herbHydration += creature.getHydration();
                herbSpeed += creature.getBaseSpeed();
                herbRadius += creature.getRadius();
                herbVision += creature.getFrontRadius();
                herbHalfAngle += Math.toDegrees(creature.getFrontHalfAngle());
                herbMutation += creature.getGenome().getMutationRate();
                herbCoatTone += creature.getCoatTone();
            } else {
                carns++;
                carnEnergy += creature.getEnergy();
                carnHydration += creature.getHydration();
                carnSpeed += creature.getBaseSpeed();
                carnRadius += creature.getRadius();
                carnVision += creature.getFrontRadius();
                carnHalfAngle += Math.toDegrees(creature.getFrontHalfAngle());
                carnMutation += creature.getGenome().getMutationRate();
                carnCoatTone += creature.getCoatTone();
            }
        }
        ClimateSystem climate = world.getClimate();
        appendCsvRow(report, world.getTickCount(), climate.getCurrentSeason(), climate.getCurrentWeather(),
                climate.getTemperature(), plants.size(), herbs, carns, average(herbEnergy, herbs),
                average(carnEnergy, carns), average(herbHydration, herbs), average(carnHydration, carns),
                average(herbSpeed, herbs), average(carnSpeed, carns), average(herbRadius, herbs),
                average(carnRadius, carns), average(herbVision, herbs), average(carnVision, carns),
                average(herbHalfAngle, herbs), average(carnHalfAngle, carns),
                average(herbMutation, herbs), average(carnMutation, carns),
                average(herbCoatTone, herbs), average(carnCoatTone, carns), maxHerbivoreGeneration,
                maxCarnivoreGeneration, herbDeathsPredation, herbDeathsStarvation, herbDeathsDehydration,
                carnDeathsStarvation, carnDeathsDehydration, systemEnergy);
    }

    private static void appendCsvRow(StringBuilder report, long tick, Season season, WeatherState weather,
                                     double temperature, int plants, int herbs, int carns,
                                     double herbEnergy, double carnEnergy, double herbHydration,
                                     double carnHydration, double herbSpeed, double carnSpeed,
                                     double herbRadius, double carnRadius, double herbVision,
                                     double carnVision, double herbHalfAngle, double carnHalfAngle,
                                     double herbMutation, double carnMutation,
                                     double herbCoatTone, double carnCoatTone, int herbMaxGen,
                                     int carnMaxGen, long herbDeathP, long herbDeathS, long herbDeathD,
                                     long carnDeathS, long carnDeathD, double systemEnergy) {
        report.append(String.format(Locale.US, CSV_FORMAT, tick, season, weather, temperature,
                plants, herbs, carns, herbEnergy, carnEnergy, herbHydration, carnHydration,
                herbSpeed, carnSpeed, herbRadius, carnRadius, herbVision, carnVision,
                herbHalfAngle, carnHalfAngle, herbMutation, carnMutation,
                herbCoatTone, carnCoatTone, herbMaxGen, carnMaxGen,
                herbDeathP, herbDeathS, herbDeathD, carnDeathS, carnDeathD, systemEnergy));
    }

    private static void appendFormat(StringBuilder report, String format, Object... values) {
        report.append(String.format(Locale.US, format, values));
    }
}

