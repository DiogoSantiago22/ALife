package com.diogo.telemetry;

import com.diogo.entity.Creature;
import com.diogo.entity.Diet;
import com.diogo.entity.Plant;
import com.diogo.world.World;



public class ConsoleTelemetry
{
    public void report(World world) {
        report(world, false);
    }

    public void report(World world, boolean force) {
        if ((!force && world.getTickCount() % 500 == 0) || (force && world.getTickCount() % 500 != 0)){
            long nPlants = world.getPlants().size();
            long nCreatures = world.getCreatures().size();

            // Contar por dieta
            long nHerbivores = world.getCreatures().stream().filter(c -> c.getDiet() == Diet.HERBIVORE).count();
            long nCarnivores = world.getCreatures().stream().filter(c -> c.getDiet() == Diet.CARNIVORE).count();

            // Media
            double avgHerbivoreSpeed = world.getCreatures().stream()
                    .filter(c -> c.getDiet() == Diet.HERBIVORE)
                    .mapToDouble(Creature::getBaseSpeed)
                    .average()
                    .orElse(0.0);

            double avgHerbivoreEnergy = world.getCreatures().stream()
                    .filter(c -> c.getDiet() == Diet.HERBIVORE)
                    .mapToDouble(Creature::getEnergy)
                    .average()
                    .orElse(0.0);

            double avgCarnivoreSpeed = world.getCreatures().stream()
                    .filter(c -> c.getDiet() == Diet.CARNIVORE)
                    .mapToDouble(Creature::getBaseSpeed)
                    .average()
                    .orElse(0.0);

            double avgCarnivoreEnergy = world.getCreatures().stream()
                    .filter(c -> c.getDiet() == Diet.CARNIVORE)
                    .mapToDouble(Creature::getEnergy)
                    .average()
                    .orElse(0.0);

            // Somar energia total
            double plantsEnergy = world.getPlants().stream().mapToDouble(Plant::getEnergy).sum();
            double creatureEnergy = world.getCreatures().stream().mapToDouble(Creature::getEnergy).sum();

            double totalEnergy = plantsEnergy + creatureEnergy;

            System.out.printf(
                    "Tick %5d | Plants: %4d | Herbivores: %4d (Speed: %.2f, Energy: %6.2f) |Carnivores: %4d (Speed: %.2f, Energy: %6.2f) | TotalEnergy: %9.2f%n",
                    world.getTickCount(),
                    nPlants,
                    nHerbivores,
                    avgHerbivoreSpeed,
                    avgHerbivoreEnergy,
                    nCarnivores,
                    avgCarnivoreSpeed,
                    avgCarnivoreEnergy,
                    totalEnergy
            );

        }
    }
}
