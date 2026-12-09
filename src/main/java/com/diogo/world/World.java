package com.diogo.world;

import com.diogo.entity.*;
import com.diogo.entity.sensor.SensorReading;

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

        // Perceção de Decisão
        handleSensingAndSteering();
        // Movimento e Metabolismo
        for (Creature creature : creatures) {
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
        for (Creature creature : creatures) {
            if (!creature.isAlive()) continue;

            if (creature.getDiet() == Diet.HERBIVORE) {
                for (Plant plant : plants) {
                    if (plant.isAlive() && creature.collidesWith(plant)) {
                        creature.setEnergy(creature.getEnergy() + plant.getEnergy());
                        plant.consume();
                    }
                }
            } else if (creature.getDiet() == Diet.CARNIVORE) {
                for (Creature prey : creatures) {
                    if (prey.isAlive() && prey.getDiet() == Diet.HERBIVORE && creature.collidesWith(prey)) {
                        creature.setEnergy(creature.getEnergy() + (prey.getEnergy() * predatorAbsorptionRate));
                        prey.die();
                        break; // 1 presa por tick
                    }
                }
            }
        }
    }

    private void handleReproduction() {
        List<Creature> newborns = new ArrayList<>();
        for (Creature creature : creatures) {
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
        creatures.add(new Carnivore(nextEntityId++, x, y, angle, 200.0, 6.0, 2.25, 105.0, 0.35, 20.0));
    }

    private void handleSensingAndSteering() {
        double maxTurnRate = 0.75; // ~20 graus por tick

        for (Creature creature : creatures) {
            if (!creature.isAlive()) continue;

            if (creature.getDiet() == Diet.HERBIVORE) {
                SensorReading closestThreat = SensorReading.NONE;
                for (Creature other : creatures) {
                    if (other.isAlive() && other.getDiet() == Diet.CARNIVORE) {
                        closestThreat = creature.senseClosest(other.getX(), other.getY(), width, height, closestThreat);
                    }
                }

                if (closestThreat.detected()) {
                    creature.steerAwayFrom(closestThreat.relAngle(), maxTurnRate);
                } else {
                    SensorReading closestPlant = SensorReading.NONE;
                    for (Plant plant : plants) {
                        if (plant.isAlive()) {
                            closestPlant = creature.senseClosest(plant.getX(), plant.getY(), width, height, closestPlant);
                        }
                    }

                    if (closestPlant.detected()) {
                        creature.steerToward(closestPlant.relAngle(), maxTurnRate);
                    } else {
                        creature.wander(random);
                    }
                }
            } else if (creature.getDiet() == Diet.CARNIVORE) {
                SensorReading closestPrey = SensorReading.NONE;
                for (Creature prey : creatures) {
                    if (prey.isAlive() && prey.getDiet() == Diet.HERBIVORE) {
                        closestPrey = creature.senseClosest(prey.getX(), prey.getY(), width, height, closestPrey);
                    }
                }

                if (closestPrey.detected()) {
                    creature.steerToward(closestPrey.relAngle(), maxTurnRate);
                } else {
                    creature.wander(random);
                }
            }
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
}