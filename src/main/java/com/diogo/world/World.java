package com.diogo.world;

import com.diogo.entity.*;
import com.diogo.entity.sensor.SensorHit;
import com.diogo.genetics.Genome;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class World {
    private static final double GRID_CELL_SIZE = 125.0; // Divide 1000x1000 em 8x8 células exatas

    private final double width;
    private final double height;
    private final double halfWidth;
    private final double halfHeight;
    private final List<Plant> plants;
    private final List<Creature> creatures;
    private final List<Creature> newborns;

    private long tickCount;
    private long nextEntityId;

    private final int plantsPerTick;
    private final int maxPlants;
    private final double slowdownThreshold;
    private final double reproductionThreshold;
    private final double predatorAbsorptionRate;
    private final Random random;
    private final SpatialGrid grid;

    // Buffers reutilizáveis para zero-allocation
    private final SensorHit plantHit = new SensorHit();
    private final SensorHit creatureHit = new SensorHit();
    private final double[] herbivoreInputs = new double[Genome.HERBIVORE_INPUTS];
    private final double[] carnivoreInputs = new double[Genome.CARNIVORE_INPUTS];

    // Acumuladores primitivos para flocking (zero-allocation)
    private double flockSumDx;
    private double flockSumDy;
    private int flockCount;
    private double flockNearestDistSq;

    public World(double width, double height, int plantsPerTick, int maxPlants,
                 double slowdownThreshold, double reproductionThreshold, double predatorAbsorptionRate) {
        this.width = width;
        this.height = height;
        this.halfWidth = width * 0.5;
        this.halfHeight = height * 0.5;
        this.plants = new ArrayList<>();
        this.creatures = new ArrayList<>();
        this.newborns = new ArrayList<>();
        this.tickCount = 0;
        this.nextEntityId = 1;
        this.plantsPerTick = plantsPerTick;
        this.maxPlants = maxPlants;
        this.slowdownThreshold = slowdownThreshold;
        this.reproductionThreshold = reproductionThreshold;
        this.predatorAbsorptionRate = predatorAbsorptionRate;
        this.random = new Random(123);
        this.grid = new SpatialGrid(width, height, GRID_CELL_SIZE);
    }

    public void init(int initialPlants, int initialHerbivores, int initialCarnivores) {
        for (int i = 0; i < initialPlants; i++) spawnPlant();
        for (int i = 0; i < initialHerbivores; i++) spawnHerbivore();
        for (int i = 0; i < initialCarnivores; i++) spawnCarnivore();
    }

    public void tick() {
        spawnDailyPlants();
        rebuildGrid();
        handleNeuralSensing();

        for (int i = 0; i < creatures.size(); i++) {
            Creature creature = creatures.get(i);
            if (!creature.isAlive()) continue;
            creature.digest();
            creature.move(slowdownThreshold, width, height);
            creature.metabolism(slowdownThreshold);
        }

        handleFeeding();

        plants.removeIf(plant -> !plant.isAlive());
        creatures.removeIf(creature -> !creature.isAlive());

        handleReproduction();
        tickCount++;
    }

    private void handleNeuralSensing() {
        double maxTurnRate = 0.65;
        double cellSize = grid.getCellSize();
        int maxSafeRadius = Math.max(1, (Math.min(grid.getCols(), grid.getRows()) - 1) / 2);

        for (int i = 0; i < creatures.size(); i++) {
            Creature creature = creatures.get(i);
            if (!creature.isAlive()) continue;

            double dirX = Math.cos(creature.getAngle());
            double dirY = Math.sin(creature.getAngle());
            double frontR = creature.getFrontRadius();
            double frontRSq = creature.getFrontRadiusSq();
            double proxR = creature.getProximityRadius();
            double proxRSq = creature.getProximityRadiusSq();

            int centerCol = grid.wrapCol((int) (creature.getX() / cellSize));
            int centerRow = grid.wrapRow((int) (creature.getY() / cellSize));
            // Evita visitar a mesma célula duas vezes se frontR crescer muito num mapa pequeno
            int cellRadius = Math.min((int) Math.ceil(frontR / cellSize), maxSafeRadius);

            resetFlockAccumulator();

            if (creature.getDiet() == Diet.HERBIVORE) {
                plantHit.reset();
                creatureHit.reset();

                for (int dy = -cellRadius; dy <= cellRadius; dy++) {
                    int row = grid.wrapRow(centerRow + dy);
                    for (int dx = -cellRadius; dx <= cellRadius; dx++) {
                        int col = grid.wrapCol(centerCol + dx);

                        List<Plant> pBucket = grid.getPlantBucket(row, col);
                        for (int j = 0; j < pBucket.size(); j++) {
                            Plant plant = pBucket.get(j);
                            if (plant.isAlive()) {
                                creature.senseClosest(plant.getX(), plant.getY(), dirX, dirY, width, height, plantHit);
                            }
                        }

                        List<Creature> cBucket = grid.getCreatureBucket(row, col);
                        for (int j = 0; j < cBucket.size(); j++) {
                            Creature other = cBucket.get(j);
                            if (!other.isAlive() || other == creature) continue;
                            if (other.getDiet() == Diet.CARNIVORE) {
                                creature.senseClosest(other.getX(), other.getY(), dirX, dirY, width, height, creatureHit);
                            } else {
                                accumulateFlock(creature, other, frontRSq);
                            }
                        }
                    }
                }

                fillSensorInputs(herbivoreInputs, 0, plantHit, frontR, dirX, dirY);
                fillSensorInputs(herbivoreInputs, 3, creatureHit, frontR, dirX, dirY);
                fillFlockInputs(herbivoreInputs, 6, proxR, proxRSq, dirX, dirY);
                herbivoreInputs[9] = Math.clamp(creature.getEnergy() / reproductionThreshold, 0.0, 1.5);
                herbivoreInputs[10] = creature.getStomachRatio();
                herbivoreInputs[11] = 1.0; // Bias

                double[] out = creature.getGenome().getBrain().feedForward(herbivoreInputs);
                creature.applyBrainOutputs(out[0], out[1], maxTurnRate);

            } else if (creature.getDiet() == Diet.CARNIVORE) {
                creatureHit.reset();

                for (int dy = -cellRadius; dy <= cellRadius; dy++) {
                    int row = grid.wrapRow(centerRow + dy);
                    for (int dx = -cellRadius; dx <= cellRadius; dx++) {
                        int col = grid.wrapCol(centerCol + dx);
                        List<Creature> cBucket = grid.getCreatureBucket(row, col);
                        for (int j = 0; j < cBucket.size(); j++) {
                            Creature other = cBucket.get(j);
                            if (!other.isAlive() || other == creature) continue;
                            if (other.getDiet() == Diet.HERBIVORE) {
                                creature.senseClosest(other.getX(), other.getY(), dirX, dirY, width, height, creatureHit);
                            } else {
                                accumulateFlock(creature, other, frontRSq);
                            }
                        }
                    }
                }

                fillSensorInputs(carnivoreInputs, 0, creatureHit, frontR, dirX, dirY);
                fillFlockInputs(carnivoreInputs, 3, proxR, proxRSq, dirX, dirY);
                carnivoreInputs[6] = Math.clamp(creature.getEnergy() / reproductionThreshold, 0.0, 1.5);
                carnivoreInputs[7] = creature.getStomachRatio();
                carnivoreInputs[8] = 1.0; // Bias

                double[] out = creature.getGenome().getBrain().feedForward(carnivoreInputs);
                creature.applyBrainOutputs(out[0], out[1], maxTurnRate);
            }
        }
    }

    private void resetFlockAccumulator() {
        flockSumDx = 0.0;
        flockSumDy = 0.0;
        flockCount = 0;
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
        for (int i = 0; i < plantsPerTick; i++) {
            if (plants.size() >= maxPlants) break;
            spawnPlant();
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
                                if (creature.eat(plant.getEnergy()) > 0.0) {
                                    plant.consume();
                                }
                                if (!creature.canEat()) break;
                            }
                        }
                    }
                }
            } else if (creature.getDiet() == Diet.CARNIVORE) {
                boolean ate = false;
                for (int dy = -1; dy <= 1 && !ate; dy++) {
                    int row = grid.wrapRow(centerRow + dy);
                    for (int dx = -1; dx <= 1 && !ate; dx++) {
                        int col = grid.wrapCol(centerCol + dx);
                        List<Creature> bucket = grid.getCreatureBucket(row, col);
                        for (int j = 0; j < bucket.size(); j++) {
                            Creature prey = bucket.get(j);
                            if (prey.isAlive() && prey.getDiet() == Diet.HERBIVORE
                                    && creature.collidesWith(prey, width, height)) {
                                double meal = 18.0 + ((prey.getEnergy() + prey.getStomachEnergy()) * predatorAbsorptionRate);
                                if (creature.eat(meal) > 0.0) {
                                    prey.die();
                                    ate = true;
                                    break;
                                }
                            }
                        }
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

            Creature child = creature.reproduce(reproductionThreshold, nextEntityId, random);
            if (child != null) {
                newborns.add(child);
                nextEntityId++;
            }
        }
        creatures.addAll(newborns);
    }

    private void spawnPlant() {
        plants.add(new Plant(random.nextDouble(width), random.nextDouble(height), 25.0, 2.0));
    }

    private void spawnHerbivore() {
        Genome genome = Genome.createHerbivore(random);
        creatures.add(new Herbivore(nextEntityId++, random.nextDouble(width), random.nextDouble(height),
                random.nextDouble(Math.PI * 2), 115.0, genome));
    }

    private void spawnCarnivore() {
        Genome genome = Genome.createCarnivore(random);
        creatures.add(new Carnivore(nextEntityId++, random.nextDouble(width), random.nextDouble(height),
                random.nextDouble(Math.PI * 2), 110.0, genome));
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
    }

    public long getTickCount() { return tickCount; }
    public List<Plant> getPlants() { return plants; }
    public List<Creature> getCreatures() { return creatures; }
    public double getWidth() { return width; }
    public double getHeight() { return height; }
    public double getGridCellSize() { return grid.getCellSize(); }
    public int getGridCols() { return grid.getCols(); }
    public int getGridRows() { return grid.getRows(); }
}