package com.diogo.entity;

import com.diogo.genetics.Genome;
import java.util.Random;

public class Carnivore extends Creature {
    // Presa dá mais energia de uma vez, estômago maior e digestão mais lenta
    private static final double MAX_STOMACH_CAPACITY = 90.0;
    private static final double DIGESTION_RATE = 0.85;
    private static final double SATIETY_THRESHOLD_RATIO = 0.240; // só volta a caçar abaixo de 9.0
    private static final double DIGESTION_SLOWDOWN_FACTOR = 0.25;
    private static final double MAX_HYDRATION = 100.0;
    private static final double THIRST_RATE = 0.045;
    private static final double DRINK_RATE = 4.0;
    private static final double STAMINA_DRAIN = 2.1;
    private static final double STAMINA_RECOVERY = 0.45;
    private static final int MAX_AGE = 3600;

    public Carnivore(long id, double x, double y, double angle, double energy, Genome genome) {
        super(id, x, y, angle, energy, Diet.CARNIVORE, genome,
                MAX_STOMACH_CAPACITY, DIGESTION_RATE, SATIETY_THRESHOLD_RATIO, DIGESTION_SLOWDOWN_FACTOR,
                MAX_HYDRATION, THIRST_RATE, DRINK_RATE, STAMINA_DRAIN, STAMINA_RECOVERY, MAX_AGE);
    }

    @Override
    public Creature reproduce(double reproductionThreshold, long childId, Random random) {
        return reproduce(reproductionThreshold, childId, random, 1.0);
    }

    @Override
    public Creature reproduce(double reproductionThreshold, long childId,
                              Random random, double mutationMultiplier) {
        if (isAdult() && getEnergy() >= reproductionThreshold) {
            double splitEnergy = (getEnergy() * 0.5) - 25.0;
            if (splitEnergy <= 0.0) {
                return null;
            }
            setEnergy(splitEnergy);
            Genome childGenome = getGenome().mutate(random, mutationMultiplier);
            return new Carnivore(childId, getX(), getY(), random.nextDouble(Math.PI * 2), splitEnergy, childGenome);
        }
        return null;
    }
}