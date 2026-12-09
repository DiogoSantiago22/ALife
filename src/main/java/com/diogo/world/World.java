package com.diogo.world;

import com.diogo.entity.*;
import com.diogo.entity.sensor.SensorHit;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class World {
    private final double width;
    private final double height;
    private final List<Plant> plants;
    private final List<Creature> creatures;

    private long tickCount;
    private long nextEntityId;

    private final int plantsPerTick;
    private final int maxPlants;
    private final double slowdownThreshold;
    private final double reproductionThreshold;
    private final double predatorAbsorptionRate;
    private final Random random;
    private final SpatialGrid grid;
    private final SensorHit sensorHit;

    public World(double width, double height, int plantsPerTick, int maxPlants,
                 double slowdownThreshold, double reproductionThreshold, double predatorAbsorptionRate) {
        this.width = width;
        this.height = height;
        this.plants = new ArrayList<>();
        this.creatures = new ArrayList<>();
        this.tickCount = 0;
        this.nextEntityId = 1;
        this.plantsPerTick = plantsPerTick;
        this.maxPlants = maxPlants;
        this.slowdownThreshold = slowdownThreshold;
        this.reproductionThreshold = reproductionThreshold;
        this.predatorAbsorptionRate = predatorAbsorptionRate;
        this.random = new Random(123);
        this.grid = new SpatialGrid(width, height, 125.0);
        this.sensorHit = new SensorHit();
    }

    public void init(int initialPlants, int initialHerbivores, int initialCarnivores) {
        for (int i = 0; i < initialPlants; i++) {
            spawnPlant();
        }
        for (int i = 0; i < initialHerbivores; i++) {
            spawnHerbivore();
        }
        for (int i = 0; i < initialCarnivores; i++) {
            spawnCarnivore();
        }
    }

    public void tick() {
        // Sol -> Plantas
        spawnDailyPlants();

        // Reconstrói o índice espacial uma única vez por tick (O(N))
        rebuildGrid();

        // Perceção e Decisão
        handleSensingAndSteering();

        // Movimento e Metabolismo
        for (int i = 0; i < creatures.size(); i++) {
            Creature creature = creatures.get(i);
            if (!creature.isAlive()) continue;
            creature.move(slowdownThreshold, random, width, height);
            creature.metabolism(slowdownThreshold);
        }

        // Alimentação/Colisões
        handleFeeding();

        // Limpeza
        plants.removeIf(plant -> !plant.isAlive());
        creatures.removeIf(creature -> !creature.isAlive());

        // Reprodução
        handleReproduction();

        tickCount++;
    }

    private void spawnDailyPlants() {
        for (int i = 0; i < plantsPerTick; i++) {
            if (plants.size() >= maxPlants) {
                break;
            }
            spawnPlant();
        }
    }

    private void handleFeeding() {
        double cellSize = grid.getCellSize();

        for (int i = 0; i < creatures.size(); i++) {
            Creature creature = creatures.get(i);
            if (!creature.isAlive()) continue;

            int centerCol = grid.wrapCol((int) (creature.getX() / cellSize));
            int centerRow = grid.wrapRow((int) (creature.getY() / cellSize));

            if (creature.getDiet() == Diet.HERBIVORE) {
                for (int dy = -1; dy <= 1; dy++) {
                    int row = grid.wrapRow(centerRow + dy);
                    for (int dx = -1; dx <= 1; dx++) {
                        int col = grid.wrapCol(centerCol + dx);
                        List<Plant> bucket = grid.getPlantBucket(row, col);
                        for (int j = 0; j < bucket.size(); j++) {
                            Plant plant = bucket.get(j);
                            if (plant.isAlive() && creature.collidesWith(plant)) {
                                creature.setEnergy(creature.getEnergy() + plant.getEnergy());
                                plant.consume();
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
                            if (prey.isAlive() && prey.getDiet() == Diet.HERBIVORE && creature.collidesWith(prey)) {
                                creature.setEnergy(creature.getEnergy() + (prey.getEnergy() * predatorAbsorptionRate));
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

    private void handleReproduction() {
        List<Creature> newborns = new ArrayList<>();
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
        double x = random.nextDouble(width);
        double y = random.nextDouble(height);
        plants.add(new Plant(x, y, 20.0, 2.0));
    }

    private void spawnHerbivore() {
        double x = random.nextDouble(width);
        double y = random.nextDouble(height);
        double angle = random.nextDouble(Math.PI * 2);
        creatures.add(new Herbivore(nextEntityId++, x, y, angle, 50.0, 4.0, 2.0, 115.0, 1.57, 35.0));
    }

    private void spawnCarnivore() {
        double x = random.nextDouble(width);
        double y = random.nextDouble(height);
        double angle = random.nextDouble(Math.PI * 2);
        creatures.add(new Carnivore(nextEntityId++, x, y, angle, 200.0, 6.0, 2.25, 125.0, 0.35, 20.0));
    }

    private void handleSensingAndSteering() {
        double maxTurnRate = 0.75;
        double cellSize = grid.getCellSize();

        for (int i = 0; i < creatures.size(); i++) {
            Creature creature = creatures.get(i);
            if (!creature.isAlive()) continue;

            double dirX = Math.cos(creature.getAngle());
            double dirY = Math.sin(creature.getAngle());
            int centerCol = grid.wrapCol((int) (creature.getX() / cellSize));
            int centerRow = grid.wrapRow((int) (creature.getY() / cellSize));
            int cellRadius = (int) Math.ceil(creature.getFrontRadius() / cellSize);

            if (creature.getDiet() == Diet.HERBIVORE) {
                sensorHit.reset();
                for (int dy = -cellRadius; dy <= cellRadius; dy++) {
                    int row = grid.wrapRow(centerRow + dy);
                    for (int dx = -cellRadius; dx <= cellRadius; dx++) {
                        int col = grid.wrapCol(centerCol + dx);
                        List<Creature> bucket = grid.getCreatureBucket(row, col);
                        for (int j = 0; j < bucket.size(); j++) {
                            Creature other = bucket.get(j);
                            if (other.isAlive() && other.getDiet() == Diet.CARNIVORE) {
                                creature.senseClosest(other.getX(), other.getY(), dirX, dirY, width, height, sensorHit);
                            }
                        }
                    }
                }

                if (sensorHit.detected()) {
                    creature.steerAwayFrom(sensorHit.relAngle, maxTurnRate);
                } else {
                    sensorHit.reset();
                    for (int dy = -cellRadius; dy <= cellRadius; dy++) {
                        int row = grid.wrapRow(centerRow + dy);
                        for (int dx = -cellRadius; dx <= cellRadius; dx++) {
                            int col = grid.wrapCol(centerCol + dx);
                            List<Plant> bucket = grid.getPlantBucket(row, col);
                            for (int j = 0; j < bucket.size(); j++) {
                                Plant plant = bucket.get(j);
                                if (plant.isAlive()) {
                                    creature.senseClosest(plant.getX(), plant.getY(), dirX, dirY, width, height, sensorHit);
                                }
                            }
                        }
                    }

                    if (sensorHit.detected()) {
                        creature.steerToward(sensorHit.relAngle, maxTurnRate);
                    } else {
                        creature.wander(random);
                    }
                }
            } else if (creature.getDiet() == Diet.CARNIVORE) {
                sensorHit.reset();
                for (int dy = -cellRadius; dy <= cellRadius; dy++) {
                    int row = grid.wrapRow(centerRow + dy);
                    for (int dx = -cellRadius; dx <= cellRadius; dx++) {
                        int col = grid.wrapCol(centerCol + dx);
                        List<Creature> bucket = grid.getCreatureBucket(row, col);
                        for (int j = 0; j < bucket.size(); j++) {
                            Creature prey = bucket.get(j);
                            if (prey.isAlive() && prey.getDiet() == Diet.HERBIVORE) {
                                creature.senseClosest(prey.getX(), prey.getY(), dirX, dirY, width, height, sensorHit);
                            }
                        }
                    }
                }

                if (sensorHit.detected()) {
                    creature.steerToward(sensorHit.relAngle, maxTurnRate);
                } else {
                    creature.wander(random);
                }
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
    }

    public long getTickCount() {
        return tickCount;
    }

    public List<Plant> getPlants() {
        return plants;
    }

    public List<Creature> getCreatures() {
        return creatures;
    }
    public double getWidth() {
        return width;
    }

    public double getHeight() {
        return height;
    }
}