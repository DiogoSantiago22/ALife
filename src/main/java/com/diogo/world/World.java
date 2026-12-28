package com.diogo.world;

import com.diogo.entity.*;
import com.diogo.entity.sensor.SensorHit;
import com.diogo.genetics.Genome;
import com.diogo.telemetry.BalanceTelemetry;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class World {
    private static final double GRID_CELL_SIZE = 125.0; // Divide 1000x1000 em 8x8 células exatas
    private static final double TERRAIN_CELL_SIZE = 25.0;
    private static final double WATER_SENSE_RADIUS = 240.0;
    private static final double CARCASS_SPAWN_PLANT_CHANCE = 0.15;
    private static final int MAX_CARCASSES = 120;
    private static final int CARCASS_MAX_DECAY_TICKS = 320;
    private static final double CARCASS_BASE_ENERGY = 10.0;
    private static final double MIN_BUSH_RADIUS = 22.0;
    private static final double MAX_BUSH_RADIUS = 38.0;
    private static final double PLANT_NEAR_BUSH_CHANCE = 0.10;
    private static final double MIN_BUSH_SPACING = MAX_BUSH_RADIUS * 2.5;
    private static final int MAX_PLANTS_PER_CELL = 28;
    private static final int MAX_MANUAL_CREATURES = 2400;
    private static final int MAX_MANUAL_BUSHES = 64;
    private static final double MANUAL_BUSH_RADIUS = 30.0;
    public static final double HERBIVORE_MAX_TURN_RATE = 0.85;
    public static final double CARNIVORE_MAX_TURN_RATE = 0.50;
    public static final double PREDATION_BASE_ENERGY = 10.0;

    private final double width;
    private final double height;
    private final double halfWidth;
    private final double halfHeight;
    private final long seed;
    private final SimulationConfig config;
    private final int initialBushes;
    private final List<Plant> plants;
    private final List<Creature> creatures;
    private final List<Creature> newborns;
    private final List<Bush> bushes;
    private final List<Carcass> carcasses = new ArrayList<>();

    private long tickCount;
    private long nextEntityId;

    private int plantsPerTick;
    private final int maxPlants;
    private final double slowdownThreshold;
    private double reproductionThreshold;
    private double mutationMultiplier;
    private final double predatorAbsorptionRate;
    private final Random random;
    private final SpatialGrid grid;
    private final TerrainMap terrain;
    private final ClimateSystem climate;
    private final BalanceTelemetry balanceTelemetry = new BalanceTelemetry();
    private double plantSpawnAccumulator = 0.0;
    private boolean camouflageEnabled = true;

    // Buffers reutilizáveis para zero-allocation
    private final SensorHit plantHit = new SensorHit();
    private final SensorHit creatureHit = new SensorHit();
    private final SensorHit waterHit = new SensorHit();
    private final SensorHit bushHit = new SensorHit();
    private final double[] herbivoreInputs = new double[Genome.HERBIVORE_INPUTS];
    private final double[] carnivoreInputs = new double[Genome.CARNIVORE_INPUTS];
    private final double[] spawnPosBuffer = new double[2];

    // Acumuladores primitivos para flocking (zero-allocation)
    private double flockSumDx;
    private double flockSumDy;
    private int flockCount;
    private int nearbyHerd;
    private double flockNearestDistSq;
    private double nearestBushRadius;

    public World(double width, double height, int plantsPerTick, int maxPlants,
                 double slowdownThreshold, double reproductionThreshold, double predatorAbsorptionRate) {
        this(width, height, plantsPerTick, maxPlants, slowdownThreshold, reproductionThreshold,
                predatorAbsorptionRate, new Random().nextLong());
    }

    public World(double width, double height, int plantsPerTick, int maxPlants,
                 double slowdownThreshold, double reproductionThreshold, double predatorAbsorptionRate,
                 long seed) {
        this(width, height, plantsPerTick, maxPlants, slowdownThreshold, reproductionThreshold,
                predatorAbsorptionRate, seed,
                new SimulationConfig(maxPlants, plantsPerTick, 500, 12, 28, 1.0, true,
                        TerrainLayout.NATURAL, 1.0,
                        TemperatureMode.SEASONAL, "CUSTOM"));
    }

    public World(double width, double height, double slowdownThreshold,
                 double reproductionThreshold, double predatorAbsorptionRate,
                 long seed, SimulationConfig config) {
        this(width, height, config.getPlantsPerTick(), config.getMaxPlants(), slowdownThreshold,
                reproductionThreshold, predatorAbsorptionRate, seed, config);
    }

    private World(double width, double height, int plantsPerTick, int maxPlants,
                  double slowdownThreshold, double reproductionThreshold, double predatorAbsorptionRate,
                  long seed, SimulationConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("A configuração da simulação é obrigatória");
        }
        this.width = width;
        this.height = height;
        this.halfWidth = width * 0.5;
        this.halfHeight = height * 0.5;
        this.seed = seed;
        this.config = config;
        this.initialBushes = config.getInitialBushes();
        this.plants = new ArrayList<>();
        this.creatures = new ArrayList<>();
        this.newborns = new ArrayList<>();
        this.bushes = new ArrayList<>(initialBushes);
        this.tickCount = 0;
        this.nextEntityId = 1;
        this.plantsPerTick = plantsPerTick;
        this.maxPlants = maxPlants;
        this.slowdownThreshold = slowdownThreshold;
        this.reproductionThreshold = reproductionThreshold;
        this.mutationMultiplier = config.getMutationMultiplier();
        this.predatorAbsorptionRate = predatorAbsorptionRate;
        this.camouflageEnabled = config.isCamouflageEnabled();
        this.random = new Random(seed);
        this.grid = new SpatialGrid(width, height, GRID_CELL_SIZE);
        this.terrain = new TerrainMap(width, height, TERRAIN_CELL_SIZE, seed,
                config.getTerrainLayout());
        this.climate = new ClimateSystem(random, config.getDroughtMultiplier(),
                config.getTemperatureMode());
    }

    public void init(int initialPlants, int initialHerbivores, int initialCarnivores) {
        bushes.clear();
        grid.clearBushes();
        for (int i = 0; i < initialBushes; i++) {
            spawnBush();
        }
        for (int i = 0; i < initialPlants; i++) spawnPlant();
        for (int i = 0; i < initialHerbivores; i++) spawnHerbivore();
        for (int i = 0; i < initialCarnivores; i++) spawnCarnivore();
        balanceTelemetry.initialize(this, initialPlants, initialHerbivores,
                initialCarnivores, bushes.size());
    }

    public void tick() {
        climate.update(tickCount, random);
        spawnDailyPlants();
        updateCarcasses();
        rebuildGrid();
        for (int i = 0; i < creatures.size(); i++) {
            Creature creature = creatures.get(i);
            if (creature.isAlive()) {
                creature.setHidden(isInBush(creature.getX(), creature.getY()));
            }
        }
        handleNeuralSensing();

        for (int i = 0; i < creatures.size(); i++) {
            Creature creature = creatures.get(i);
            if (!creature.isAlive()) continue;
            BiomeType biome = terrain.getBiomeAt(creature.getX(), creature.getY());
            boolean nearWater = terrain.isNearWater(creature.getX(), creature.getY());
            if (nearWater) {
                creature.drink();
            }
            balanceTelemetry.recordCreatureExposure(creature, biome, nearWater, slowdownThreshold);
            creature.digest();
            creature.move(slowdownThreshold, width, height, biome);
            creature.metabolism(slowdownThreshold, biome,
                    climate.getMetabolicMultiplier(), climate.getThirstMultiplier(), climate.getTemperature());
            if (!creature.isAlive()) {
                balanceTelemetry.recordDeath(creature, climate.getCurrentSeason(),
                        climate.getCurrentWeather(), tickCount);
                if (creature.getDiet() == Diet.HERBIVORE
                        && (creature.getDeathCause() == DeathCause.OLD_AGE
                        || creature.getDeathCause() == DeathCause.STARVATION
                        || creature.getDeathCause() == DeathCause.DEHYDRATION)) {
                    createCarcass(creature, creature.getEnergy() + creature.getStomachEnergy());
                }
            }
        }

        handleFeeding();

        plants.removeIf(plant -> !plant.isAlive());
        creatures.removeIf(creature -> !creature.isAlive());

        handleReproduction();
        tickCount++;
        balanceTelemetry.onEndOfTick(this);
    }

    public boolean addPlantAt(double x, double y) {
        if (!prepareManualPosition(x, y) || plants.size() >= maxPlants
                || terrain.getBiomeAt(spawnPosBuffer[0], spawnPosBuffer[1]) == BiomeType.WATER) {
            return false;
        }
        int gridCol = grid.wrapCol((int) (spawnPosBuffer[0] / grid.getCellSize()));
        int gridRow = grid.wrapRow((int) (spawnPosBuffer[1] / grid.getCellSize()));
        List<Plant> bucket = grid.getPlantBucket(gridRow, gridCol);
        int livePlantsInCell = 0;
        for (int i = 0; i < bucket.size(); i++) {
            if (bucket.get(i).isAlive()) livePlantsInCell++;
        }
        if (livePlantsInCell >= MAX_PLANTS_PER_CELL) return false;
        Plant plant = new Plant(spawnPosBuffer[0], spawnPosBuffer[1], 25.0, 2.0);
        plants.add(plant);
        grid.insertPlant(plant);
        return true;
    }

    public boolean addHerbivoreAt(double x, double y) {
        if (!prepareManualPosition(x, y) || creatures.size() >= MAX_MANUAL_CREATURES) {
            return false;
        }
        Herbivore herbivore = new Herbivore(nextEntityId++, spawnPosBuffer[0], spawnPosBuffer[1],
                random.nextDouble(Math.PI * 2.0), 115.0, Genome.createHerbivore(random));
        herbivore.setInitialAge(random.nextInt(250, 1601));
        creatures.add(herbivore);
        grid.insertCreature(herbivore);
        return true;
    }

    public boolean addCarnivoreAt(double x, double y) {
        if (!prepareManualPosition(x, y) || creatures.size() >= MAX_MANUAL_CREATURES) {
            return false;
        }
        Carnivore carnivore = new Carnivore(nextEntityId++, spawnPosBuffer[0], spawnPosBuffer[1],
                random.nextDouble(Math.PI * 2.0), 110.0, Genome.createCarnivore(random));
        carnivore.setInitialAge(random.nextInt(250, 1601));
        creatures.add(carnivore);
        grid.insertCreature(carnivore);
        return true;
    }

    public boolean addBushAt(double x, double y) {
        if (!prepareManualPosition(x, y) || bushes.size() >= MAX_MANUAL_BUSHES) {
            return false;
        }
        if (terrain.getBiomeAt(spawnPosBuffer[0], spawnPosBuffer[1]) == BiomeType.WATER) return false;
        Bush bush = new Bush(spawnPosBuffer[0], spawnPosBuffer[1], MANUAL_BUSH_RADIUS);
        bushes.add(bush);
        grid.insertBush(bush);
        return true;
    }

    public boolean paintWaterAt(double x, double y, double radius) {
        if (!Double.isFinite(x) || !Double.isFinite(y)) return false;
        return terrain.paintWaterDisk(wrapCoordinate(x, width), wrapCoordinate(y, height), radius);
    }

    private boolean prepareManualPosition(double x, double y) {
        if (!Double.isFinite(x) || !Double.isFinite(y)) return false;
        spawnPosBuffer[0] = wrapCoordinate(x, width);
        spawnPosBuffer[1] = wrapCoordinate(y, height);
        return true;
    }

    private void handleNeuralSensing() {
        double cellSize = grid.getCellSize();
        double visionMult = climate.getVisionRangeMultiplier()
                * climate.getDayNightVisionMultiplier();
        int maxSafeRadius = Math.max(1, (Math.min(grid.getCols(), grid.getRows()) - 1) / 2);

        for (int i = 0; i < creatures.size(); i++) {
            Creature creature = creatures.get(i);
            if (!creature.isAlive()) continue;
            creature.setHerdSupported(false);

            double dirX = Math.cos(creature.getAngle());
            double dirY = Math.sin(creature.getAngle());
            double frontR = creature.getFrontRadius();
            double proxR = creature.getProximityRadius();
            double effectiveFrontR = frontR * visionMult;
            double effectiveFrontRSq = effectiveFrontR * effectiveFrontR;
            double effectiveProxR = proxR * visionMult;
            double effectiveProxRSq = effectiveProxR * effectiveProxR;

            int centerCol = grid.wrapCol((int) (creature.getX() / cellSize));
            int centerRow = grid.wrapRow((int) (creature.getY() / cellSize));
            // Evita visitar a mesma célula duas vezes se frontR crescer muito num mapa pequeno
            int cellRadius = Math.min((int) Math.ceil((effectiveFrontR + MAX_BUSH_RADIUS) / cellSize), maxSafeRadius);

            resetFlockAccumulator();
            bushHit.reset();
            nearestBushRadius = 0.0;

            if (creature.getDiet() == Diet.HERBIVORE) {
                plantHit.reset();
                creatureHit.reset();

                for (int dy = -cellRadius; dy <= cellRadius; dy++) {
                    int row = grid.wrapRow(centerRow + dy);
                    for (int dx = -cellRadius; dx <= cellRadius; dx++) {
                        int col = grid.wrapCol(centerCol + dx);

                        accumulateBushes(creature, grid.getBushBucket(row, col), effectiveFrontR);

                        List<Plant> pBucket = grid.getPlantBucket(row, col);
                        for (int j = 0; j < pBucket.size(); j++) {
                            Plant plant = pBucket.get(j);
                            if (plant.isAlive()) {
                                creature.senseClosest(plant.getX(), plant.getY(), dirX, dirY,
                                        width, height, visionMult, plantHit);
                            }
                        }

                        List<Creature> cBucket = grid.getCreatureBucket(row, col);
                        for (int j = 0; j < cBucket.size(); j++) {
                            Creature other = cBucket.get(j);
                            if (!other.isAlive() || other == creature) continue;
                            if (other.getDiet() == Diet.CARNIVORE) {
                                creature.senseClosest(other.getX(), other.getY(), dirX, dirY,
                                        width, height, other.isHidden(), visionMult,
                                        getCamouflageDetectionMultiplier(other), creatureHit);
                            } else {
                                accumulateFlock(creature, other, effectiveFrontRSq);
                            }
                        }
                    }
                }

                fillSensorInputs(herbivoreInputs, 0, plantHit, effectiveFrontR, dirX, dirY);
                fillSensorInputs(herbivoreInputs, 3, creatureHit, effectiveFrontR, dirX, dirY);
                fillFlockInputs(herbivoreInputs, 6, effectiveProxR, effectiveProxRSq, dirX, dirY);
                fillWaterInputs(herbivoreInputs, 9, creature, dirX, dirY);
                fillBushInputs(herbivoreInputs, 12, creature, effectiveFrontR, dirX, dirY);
                herbivoreInputs[15] = Math.clamp(creature.getEnergy() / reproductionThreshold, 0.0, 1.5);
                herbivoreInputs[16] = creature.getStomachRatio();
                herbivoreInputs[17] = creature.getHydrationRatio();
                herbivoreInputs[18] = creature.isHidden() ? 1.0 : 0.0;
                herbivoreInputs[19] = climate.getTemperature();
                herbivoreInputs[20] = climate.getMoistureSignal();
                herbivoreInputs[21] = creature.getStaminaRatio();
                herbivoreInputs[22] = creature.getMaturityRatio();
                herbivoreInputs[23] = climate.getLightLevel();
                herbivoreInputs[24] = 1.0; // Bias
                creature.setHerdSupported(nearbyHerd >= 2);

                double[] out = creature.getGenome().getBrain().feedForward(herbivoreInputs);
                creature.applyBrainOutputs(out[0], out[1], HERBIVORE_MAX_TURN_RATE);

            } else if (creature.getDiet() == Diet.CARNIVORE) {
                creatureHit.reset();

                for (int dy = -cellRadius; dy <= cellRadius; dy++) {
                    int row = grid.wrapRow(centerRow + dy);
                    for (int dx = -cellRadius; dx <= cellRadius; dx++) {
                        int col = grid.wrapCol(centerCol + dx);
                        accumulateBushes(creature, grid.getBushBucket(row, col), effectiveFrontR);
                        List<Creature> cBucket = grid.getCreatureBucket(row, col);
                        for (int j = 0; j < cBucket.size(); j++) {
                            Creature other = cBucket.get(j);
                            if (!other.isAlive() || other == creature) continue;
                            if (other.getDiet() == Diet.HERBIVORE) {
                                creature.senseClosest(other.getX(), other.getY(), dirX, dirY,
                                        width, height, other.isHidden(), visionMult,
                                        getCamouflageDetectionMultiplier(other), creatureHit);
                            } else {
                                accumulateFlock(creature, other, effectiveFrontRSq);
                            }
                        }

                    }
                }

                fillSensorInputs(carnivoreInputs, 0, creatureHit, effectiveFrontR, dirX, dirY);
                fillFlockInputs(carnivoreInputs, 3, effectiveProxR, effectiveProxRSq, dirX, dirY);
                fillWaterInputs(carnivoreInputs, 6, creature, dirX, dirY);
                fillBushInputs(carnivoreInputs, 9, creature, effectiveFrontR, dirX, dirY);
                carnivoreInputs[12] = Math.clamp(creature.getEnergy() / reproductionThreshold, 0.0, 1.5);
                carnivoreInputs[13] = creature.getStomachRatio();
                carnivoreInputs[14] = creature.getHydrationRatio();
                carnivoreInputs[15] = creature.isHidden() ? 1.0 : 0.0;
                carnivoreInputs[16] = climate.getTemperature();
                carnivoreInputs[17] = climate.getMoistureSignal();
                carnivoreInputs[18] = creature.getStaminaRatio();
                carnivoreInputs[19] = creature.getMaturityRatio();
                carnivoreInputs[20] = climate.getLightLevel();
                carnivoreInputs[21] = 1.0; // Bias

                double[] out = creature.getGenome().getBrain().feedForward(carnivoreInputs);
                creature.applyBrainOutputs(out[0], out[1], CARNIVORE_MAX_TURN_RATE);
            }
        }
    }

    private double getCamouflageDetectionMultiplier(Creature target) {
        if (!camouflageEnabled) return 1.0;
        BiomeType biome = terrain.getBiomeAt(target.getX(), target.getY());
        if (biome == BiomeType.WATER) return 1.0;
        double idealTone = switch (biome) {
            case FERTILE -> 0.15;
            case PLAINS -> 0.55;
            case DESERT -> 0.90;
            case WATER -> 0.0;
        };
        double toneDifference = Math.abs(target.getCoatTone() - idealTone);
        if (target.getDiet() == Diet.HERBIVORE) {
            return 0.75 + 0.25 * toneDifference;
        }
        return 0.90 + 0.10 * toneDifference;
    }

    private void resetFlockAccumulator() {
        flockSumDx = 0.0;
        flockSumDy = 0.0;
        flockCount = 0;
        nearbyHerd = 0;
        flockNearestDistSq = Double.MAX_VALUE;
    }

    private void accumulateFlock(Creature self, Creature conspecific, double frontRadiusSq) {
        double dx = conspecific.getX() - self.getX();
        double dy = conspecific.getY() - self.getY();

        if (dx > halfWidth) dx -= width;
        else if (dx < -halfWidth) dx += width;

        if (dy > halfHeight) dy -= height;
        else if (dy < -halfHeight) dy += height;

        double distSq = dx * dx + dy * dy;
        if (self.getDiet() == Diet.HERBIVORE && conspecific.getDiet() == Diet.HERBIVORE
                && distSq > 0.0 && distSq <= 55.0 * 55.0) {
            nearbyHerd++;
        }
        if (distSq > frontRadiusSq) {
            return;
        }

        if (distSq < flockNearestDistSq) {
            flockNearestDistSq = distSq;
        }
        if (distSq > 0.0) {
            flockSumDx += dx;
            flockSumDy += dy;
            flockCount++;
        }
    }

    private void fillSensorInputs(double[] buffer, int offset, SensorHit hit,
                                  double frontRadius, double dirX, double dirY) {
        if (hit.detected()) {
            double dist = Math.sqrt(hit.distSq);
            buffer[offset] = Math.clamp(1.0 - (dist / frontRadius), 0.0, 1.0);
            buffer[offset + 1] = (hit.dx * dirX + hit.dy * dirY) / dist; // Alinhamento frontal [-1, 1]
            buffer[offset + 2] = (hit.dy * dirX - hit.dx * dirY) / dist; // Desvio lateral [-1, 1]
        } else {
            buffer[offset] = 0.0;
            buffer[offset + 1] = 0.0;
            buffer[offset + 2] = 0.0;
        }
    }

    private void fillWaterInputs(double[] buffer, int offset, Creature creature,
                                 double dirX, double dirY) {
        if (terrain.isNearWater(creature.getX(), creature.getY())) {
            buffer[offset] = 1.0;
            buffer[offset + 1] = 0.0;
            buffer[offset + 2] = 0.0;
            return;
        }
        terrain.findNearestWater(creature.getX(), creature.getY(), WATER_SENSE_RADIUS, waterHit);
        fillSensorInputs(buffer, offset, waterHit, WATER_SENSE_RADIUS, dirX, dirY);
    }

    private void accumulateBushes(Creature creature, List<Bush> bucket, double frontRadius) {
        for (int i = 0; i < bucket.size(); i++) {
            Bush bush = bucket.get(i);
            double dx = bush.getX() - creature.getX();
            double dy = bush.getY() - creature.getY();
            if (dx > halfWidth) dx -= width;
            else if (dx < -halfWidth) dx += width;
            if (dy > halfHeight) dy -= height;
            else if (dy < -halfHeight) dy += height;

            double distSq = dx * dx + dy * dy;
            double reach = frontRadius + bush.getRadius();
            if (distSq <= reach * reach && distSq < bushHit.distSq) {
                bushHit.distSq = distSq;
                bushHit.dx = dx;
                bushHit.dy = dy;
                nearestBushRadius = bush.getRadius();
            }
        }
    }

    private void fillBushInputs(double[] buffer, int offset, Creature creature,
                                double frontRadius, double dirX, double dirY) {
        if (!bushHit.detected()) {
            buffer[offset] = 0.0;
            buffer[offset + 1] = 0.0;
            buffer[offset + 2] = 0.0;
            return;
        }

        double distSq = bushHit.distSq;
        double dist = Math.sqrt(distSq);
        buffer[offset] = creature.isHidden() ? 1.0
                : Math.clamp(1.0 - (Math.max(0.0, dist - nearestBushRadius) / frontRadius), 0.0, 1.0);
        if (distSq > 1e-9) {
            buffer[offset + 1] = (bushHit.dx * dirX + bushHit.dy * dirY) / dist;
            buffer[offset + 2] = (bushHit.dy * dirX - bushHit.dx * dirY) / dist;
        } else {
            buffer[offset + 1] = 0.0;
            buffer[offset + 2] = 0.0;
        }
    }

    private void fillFlockInputs(double[] buffer, int offset, double proximityRadius,
                                 double proximityRadiusSq, double dirX, double dirY) {
        // Separação: intensidade do congénere mais próximo dentro do raio de proximidade
        if (flockNearestDistSq <= proximityRadiusSq && proximityRadius > 0.0) {
            buffer[offset] = Math.clamp(1.0 - (Math.sqrt(flockNearestDistSq) / proximityRadius), 0.0, 1.0);
        } else {
            buffer[offset] = 0.0;
        }

        // Coesão: direção para o centro de massa local (omnidirecional dentro de frontRadius)
        if (flockCount > 0) {
            double avgDx = flockSumDx / flockCount;
            double avgDy = flockSumDy / flockCount;
            double lenSq = avgDx * avgDx + avgDy * avgDy;
            if (lenSq > 1e-9) {
                double invLen = 1.0 / Math.sqrt(lenSq);
                double ux = avgDx * invLen;
                double uy = avgDy * invLen;
                buffer[offset + 1] = ux * dirX + uy * dirY;
                buffer[offset + 2] = uy * dirX - ux * dirY;
                return;
            }
        }
        buffer[offset + 1] = 0.0;
        buffer[offset + 2] = 0.0;
    }

    private void spawnDailyPlants() {
        plantSpawnAccumulator += plantsPerTick * climate.getPlantGrowthMultiplier();
        while (plantSpawnAccumulator >= 1.0) {
            if (plants.size() >= maxPlants) {
                plantSpawnAccumulator = 0.0;
                break;
            }
            spawnPlant();
            plantSpawnAccumulator -= 1.0;
        }
    }

    private void handleFeeding() {
        double cellSize = grid.getCellSize();

        for (int i = 0; i < creatures.size(); i++) {
            Creature creature = creatures.get(i);
            if (!creature.isAlive() || !creature.canEat()) continue;

            int centerCol = grid.wrapCol((int) (creature.getX() / cellSize));
            int centerRow = grid.wrapRow((int) (creature.getY() / cellSize));

            if (creature.getDiet() == Diet.HERBIVORE) {
                for (int dy = -1; dy <= 1 && creature.canEat(); dy++) {
                    int row = grid.wrapRow(centerRow + dy);
                    for (int dx = -1; dx <= 1 && creature.canEat(); dx++) {
                        int col = grid.wrapCol(centerCol + dx);
                        List<Plant> bucket = grid.getPlantBucket(row, col);
                        for (int j = 0; j < bucket.size(); j++) {
                            Plant plant = bucket.get(j);
                            if (plant.isAlive() && creature.collidesWith(plant, width, height)) {
                                double plantEnergy = plant.getEnergy();
                                double eaten = creature.eat(plantEnergy);
                                if (eaten > 0.0) {
                                    balanceTelemetry.recordPlantEaten(plantEnergy, eaten);
                                    plant.consume();
                                }
                                if (!creature.canEat()) break;
                            }
                        }
                    }
                }
            } else if (creature.getDiet() == Diet.CARNIVORE) {
                boolean ate = false;
                Carcass nearestCarcass = null;
                double nearestCarcassDistSq = Double.MAX_VALUE;
                for (int dy = -1; dy <= 1 && !ate; dy++) {
                    int row = grid.wrapRow(centerRow + dy);
                    for (int dx = -1; dx <= 1 && !ate; dx++) {
                        int col = grid.wrapCol(centerCol + dx);
                        List<Creature> bucket = grid.getCreatureBucket(row, col);
                        for (int j = 0; j < bucket.size(); j++) {
                            Creature prey = bucket.get(j);
                            if (prey.isAlive() && prey.getDiet() == Diet.HERBIVORE
                                    && creature.collidesWith(prey, width, height)) {
                                double meal = PREDATION_BASE_ENERGY
                                        + ((prey.getEnergy() + prey.getStomachEnergy()) * predatorAbsorptionRate);
                                double eaten = creature.eat(meal);
                                if (eaten > 0.0) {
                                    balanceTelemetry.recordPredation(meal, eaten, prey,
                                            climate.getCurrentSeason(), climate.getCurrentWeather(), tickCount);
                                    prey.die(DeathCause.PREDATION);
                                    ate = true;
                                    break;
                                }
                            }
                        }
                        if (!ate) {
                            List<Carcass> carcassBucket = grid.getCarcassBucket(row, col);
                            for (int j = 0; j < carcassBucket.size(); j++) {
                                Carcass carcass = carcassBucket.get(j);
                                if (carcass.isExpired() || carcass.getEnergy() <= 0.0) continue;
                                double carcassDx = carcass.getX() - creature.getX();
                                double carcassDy = carcass.getY() - creature.getY();
                                if (carcassDx > halfWidth) carcassDx -= width;
                                else if (carcassDx < -halfWidth) carcassDx += width;
                                if (carcassDy > halfHeight) carcassDy -= height;
                                else if (carcassDy < -halfHeight) carcassDy += height;
                                double distSq = carcassDx * carcassDx + carcassDy * carcassDy;
                                if (distSq < nearestCarcassDistSq) {
                                    nearestCarcassDistSq = distSq;
                                    nearestCarcass = carcass;
                                }
                            }
                        }
                    }
                }
                if (!ate && nearestCarcass != null && creature.canEat()) {
                    double available = creature.getEffectiveMaxStomach() - creature.getStomachEnergy();
                    double eaten = creature.eat(nearestCarcass.consume(available));
                    if (eaten > 0.0) {
                        balanceTelemetry.recordCarcassMeal(eaten);
                    }
                }
            }
        }
    }

    private void handleReproduction() {
        newborns.clear();
        for (int i = 0; i < creatures.size(); i++) {
            Creature creature = creatures.get(i);
            if (!creature.isAlive()) continue;

            double parentEnergyBefore = creature.getEnergy();
            Creature child = creature.reproduce(reproductionThreshold, nextEntityId, random,
                    mutationMultiplier);
            if (child != null) {
                child.setLineage(creature.getGeneration() + 1, creature.getId());
                balanceTelemetry.recordBirth(creature, child, parentEnergyBefore, tickCount);
                newborns.add(child);
                nextEntityId++;
            }
        }
        creatures.addAll(newborns);
    }

    private void spawnPlant() {
        double cellSize = grid.getCellSize();
        for (int attempt = 0; attempt < 8; attempt++) {
            if (!bushes.isEmpty() && random.nextDouble() < PLANT_NEAR_BUSH_CHANCE) {
                Bush bush = bushes.get(random.nextInt(bushes.size()));
                double angle = random.nextDouble(Math.PI * 2.0);
                double distance = bush.getRadius() + random.nextDouble(5.0, 35.0);
                spawnPosBuffer[0] = wrapCoordinate(bush.getX() + Math.cos(angle) * distance, width);
                spawnPosBuffer[1] = wrapCoordinate(bush.getY() + Math.sin(angle) * distance, height);
            } else {
                int cellIndex = terrain.samplePlantCellIndex(random);
                int col = cellIndex % terrain.getCols();
                int row = cellIndex / terrain.getCols();
                double cellX = col * TERRAIN_CELL_SIZE;
                double cellY = row * TERRAIN_CELL_SIZE;
                double cellWidth = Math.min(TERRAIN_CELL_SIZE, width - cellX);
                double cellHeight = Math.min(TERRAIN_CELL_SIZE, height - cellY);
                spawnPosBuffer[0] = cellX + random.nextDouble(cellWidth);
                spawnPosBuffer[1] = cellY + random.nextDouble(cellHeight);
            }

            if (terrain.getBiomeAt(spawnPosBuffer[0], spawnPosBuffer[1]) == BiomeType.WATER) {
                continue;
            }

            int gridCol = grid.wrapCol((int) (spawnPosBuffer[0] / cellSize));
            int gridRow = grid.wrapRow((int) (spawnPosBuffer[1] / cellSize));
            List<Plant> bucket = grid.getPlantBucket(gridRow, gridCol);
            int livePlantsInCell = 0;
            for (int i = 0; i < bucket.size(); i++) {
                if (bucket.get(i).isAlive()) livePlantsInCell++;
            }
            if (livePlantsInCell >= MAX_PLANTS_PER_CELL) continue;

            Plant plant = new Plant(spawnPosBuffer[0], spawnPosBuffer[1], 25.0, 2.0);
            plants.add(plant);
            grid.insertPlant(plant);
            return;
        }
    }

    private void spawnBush() {
        boolean foundLand = false;
        boolean foundSpacedPosition = false;
        double fallbackX = 0.0;
        double fallbackY = 0.0;

        for (int attempt = 0; attempt < 300; attempt++) {
            spawnPosBuffer[0] = random.nextDouble(width);
            spawnPosBuffer[1] = random.nextDouble(height);
            BiomeType biome = terrain.getBiomeAt(spawnPosBuffer[0], spawnPosBuffer[1]);
            if (biome != BiomeType.FERTILE && biome != BiomeType.PLAINS) continue;

            fallbackX = spawnPosBuffer[0];
            fallbackY = spawnPosBuffer[1];
            foundLand = true;
            if (hasBushSpacing(spawnPosBuffer[0], spawnPosBuffer[1])) {
                foundSpacedPosition = true;
                break;
            }
        }

        if (!foundSpacedPosition && foundLand) {
            spawnPosBuffer[0] = fallbackX;
            spawnPosBuffer[1] = fallbackY;
        } else if (!foundLand) {
            for (int attempt = 0; attempt < 100; attempt++) {
                spawnPosBuffer[0] = random.nextDouble(width);
                spawnPosBuffer[1] = random.nextDouble(height);
                BiomeType biome = terrain.getBiomeAt(spawnPosBuffer[0], spawnPosBuffer[1]);
                if (biome != BiomeType.WATER && biome != BiomeType.DESERT) {
                    foundLand = true;
                    break;
                }
            }
        }

        if (!foundLand) return;
        double radius = random.nextDouble(MIN_BUSH_RADIUS, MAX_BUSH_RADIUS);
        Bush bush = new Bush(spawnPosBuffer[0], spawnPosBuffer[1], radius);
        bushes.add(bush);
        grid.insertBush(bush);
    }

    private boolean hasBushSpacing(double x, double y) {
        double minDistanceSq = MIN_BUSH_SPACING * MIN_BUSH_SPACING;
        for (int i = 0; i < bushes.size(); i++) {
            Bush other = bushes.get(i);
            double dx = other.getX() - x;
            double dy = other.getY() - y;
            if (dx > halfWidth) dx -= width;
            else if (dx < -halfWidth) dx += width;
            if (dy > halfHeight) dy -= height;
            else if (dy < -halfHeight) dy += height;
            if ((dx * dx) + (dy * dy) < minDistanceSq) return false;
        }
        return true;
    }

    private boolean isInBush(double x, double y) {
        double cellSize = grid.getCellSize();
        int centerCol = grid.wrapCol((int) (x / cellSize));
        int centerRow = grid.wrapRow((int) (y / cellSize));
        for (int dy = -1; dy <= 1; dy++) {
            int row = grid.wrapRow(centerRow + dy);
            for (int dx = -1; dx <= 1; dx++) {
                int col = grid.wrapCol(centerCol + dx);
                List<Bush> bucket = grid.getBushBucket(row, col);
                for (int i = 0; i < bucket.size(); i++) {
                    Bush bush = bucket.get(i);
                    double offsetX = bush.getX() - x;
                    double offsetY = bush.getY() - y;
                    if (offsetX > halfWidth) offsetX -= width;
                    else if (offsetX < -halfWidth) offsetX += width;
                    if (offsetY > halfHeight) offsetY -= height;
                    else if (offsetY < -halfHeight) offsetY += height;
                    if ((offsetX * offsetX) + (offsetY * offsetY) <= bush.getRadiusSq()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static double wrapCoordinate(double value, double size) {
        double wrapped = value % size;
        return wrapped < 0.0 ? wrapped + size : wrapped;
    }

    private void spawnHerbivore() {
        Genome genome = Genome.createHerbivore(random);
        findLandSpawnPosition();
        Herbivore herbivore = new Herbivore(nextEntityId++, spawnPosBuffer[0], spawnPosBuffer[1],
                random.nextDouble(Math.PI * 2), 115.0, genome);
        herbivore.setInitialAge(random.nextInt(250, 1601));
        creatures.add(herbivore);
    }

    private void spawnCarnivore() {
        Genome genome = Genome.createCarnivore(random);
        findLandSpawnPosition();
        Carnivore carnivore = new Carnivore(nextEntityId++, spawnPosBuffer[0], spawnPosBuffer[1],
                random.nextDouble(Math.PI * 2), 110.0, genome);
        carnivore.setInitialAge(random.nextInt(250, 1601));
        creatures.add(carnivore);
    }

    private void findLandSpawnPosition() {
        for (int attempt = 0; attempt < 50; attempt++) {
            spawnPosBuffer[0] = random.nextDouble(width);
            spawnPosBuffer[1] = random.nextDouble(height);
            if (terrain.getBiomeAt(spawnPosBuffer[0], spawnPosBuffer[1]) != BiomeType.WATER) {
                return;
            }
        }
    }

    private void rebuildGrid() {
        grid.clear();
        for (int i = 0; i < plants.size(); i++) {
            Plant p = plants.get(i);
            if (p.isAlive()) grid.insertPlant(p);
        }
        for (int i = 0; i < creatures.size(); i++) {
            Creature c = creatures.get(i);
            if (c.isAlive()) grid.insertCreature(c);
        }
        for (int i = 0; i < carcasses.size(); i++) {
            Carcass carcass = carcasses.get(i);
            if (!carcass.isExpired()) grid.insertCarcass(carcass);
        }
    }

    private void updateCarcasses() {
        for (int i = 0; i < carcasses.size();) {
            Carcass carcass = carcasses.get(i);
            carcass.decay();
            if (!carcass.isExpired()) {
                i++;
                continue;
            }

            if (plants.size() < maxPlants && random.nextDouble() < CARCASS_SPAWN_PLANT_CHANCE
                    && terrain.getBiomeAt(carcass.getX(), carcass.getY()) != BiomeType.WATER) {
                plants.add(new Plant(carcass.getX(), carcass.getY(), 25.0, 2.0));
            }

            int lastIndex = carcasses.size() - 1;
            if (i != lastIndex) carcasses.set(i, carcasses.get(lastIndex));
            carcasses.remove(lastIndex);
        }
    }

    private void createCarcass(Creature creature, double residualEnergy) {
        if (carcasses.size() >= MAX_CARCASSES
                || terrain.getBiomeAt(creature.getX(), creature.getY()) == BiomeType.WATER) return;
        double carcassEnergy = Math.min(Carcass.MAX_ENERGY,
                residualEnergy <= 0.0 ? CARCASS_BASE_ENERGY : residualEnergy);
        carcasses.add(new Carcass(creature.getX(), creature.getY(),
                carcassEnergy, CARCASS_MAX_DECAY_TICKS));
        balanceTelemetry.recordCarcassCreated();
    }

    public long getTickCount() { return tickCount; }
    public boolean isCamouflageEnabled() { return camouflageEnabled; }
    public void setCamouflageEnabled(boolean enabled) { camouflageEnabled = enabled; }
    public void setPlantsPerTick(int plantsPerTick) {
        if (plantsPerTick < 0) {
            throw new IllegalArgumentException("plantsPerTick não pode ser negativo");
        }
        this.plantsPerTick = plantsPerTick;
    }
    public void setReproductionThreshold(double reproductionThreshold) {
        if (!(reproductionThreshold > 0.0) || !Double.isFinite(reproductionThreshold)) {
            throw new IllegalArgumentException("reproductionThreshold tem de ser finito e positivo");
        }
        this.reproductionThreshold = reproductionThreshold;
    }
    public void setMutationMultiplier(double mutationMultiplier) {
        if (mutationMultiplier < 0.0 || mutationMultiplier > 2.5
                || !Double.isFinite(mutationMultiplier)) {
            throw new IllegalArgumentException("mutationMultiplier tem de estar entre 0.0 e 2.5");
        }
        this.mutationMultiplier = mutationMultiplier;
    }
    public void setWeatherOverride(WeatherState weatherOverride) {
        climate.setWeatherOverride(weatherOverride);
    }
    public List<Plant> getPlants() { return plants; }
    public List<Creature> getCreatures() { return creatures; }
    public List<Bush> getBushes() { return bushes; }
    public List<Carcass> getCarcasses() { return carcasses; }
    public double getWidth() { return width; }
    public double getHeight() { return height; }
    public long getSeed() { return seed; }
    public SimulationConfig getSimulationConfig() { return config; }
    public String getPresetName() { return config.getPresetName(); }
    public double getMutationMultiplier() { return mutationMultiplier; }
    public double getDroughtMultiplier() { return config.getDroughtMultiplier(); }
    public TemperatureMode getTemperatureMode() { return config.getTemperatureMode(); }
    public TerrainLayout getTerrainLayout() { return config.getTerrainLayout(); }
    public double getGridCellSize() { return grid.getCellSize(); }
    public int getGridCols() { return grid.getCols(); }
    public int getGridRows() { return grid.getRows(); }
    public TerrainMap getTerrain() { return terrain; }
    public ClimateSystem getClimate() { return climate; }
    public BalanceTelemetry getBalanceTelemetry() { return balanceTelemetry; }
    public BiomeType getBiomeAt(double x, double y) { return terrain.getBiomeAt(x, y); }
    public int getPlantsPerTick() { return plantsPerTick; }
    public int getMaxPlants() { return maxPlants; }
    public double getSlowdownThreshold() { return slowdownThreshold; }
    public double getReproductionThreshold() { return reproductionThreshold; }
    public double getPredatorAbsorptionRate() { return predatorAbsorptionRate; }
    public double getHerbivoreMaxTurnRate() { return HERBIVORE_MAX_TURN_RATE; }
    public double getCarnivoreMaxTurnRate() { return CARNIVORE_MAX_TURN_RATE; }
    public double getPredationBaseEnergy() { return PREDATION_BASE_ENERGY; }
}