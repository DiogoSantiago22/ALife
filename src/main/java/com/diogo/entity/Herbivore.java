package com.diogo.entity;

import com.diogo.genetics.Genome;
import java.util.Random;

public class Herbivore extends Creature {
    private static final double MAX_STOMACH_CAPACITY = 40.0;
    private static final double DIGESTION_RATE = 0.6;
    private static final double SATIETY_THRESHOLD_RATIO = 0.4;
    private static final double DIGESTION_SLOWDOWN_FACTOR = 0.10;
    private static final double MAX_HYDRATION = 100.0;
    private static final double THIRST_RATE = 0.055;
    private static final double DRINK_RATE = 4.0;
    private static final double STAMINA_DRAIN = 1.6;
    private static final double STAMINA_RECOVERY = 0.55;
    private static final int MAX_AGE = 4200;

    public Herbivore(long id, double x, double y, double angle, double energy, Genome genome) {
        super(id, x, y, angle, energy, Diet.HERBIVORE, genome, MAX_STOMACH_CAPACITY,
                DIGESTION_RATE, SATIETY_THRESHOLD_RATIO, DIGESTION_SLOWDOWN_FACTOR,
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
            double splitEnergy = (getEnergy() * 0.5) - 15.0;
            if (splitEnergy <= 0.0) {
                return null;
            }
            setEnergy(splitEnergy);
            Genome childGenome = getGenome().mutate(random, mutationMultiplier);
            return new Herbivore(childId, getX(), getY(), random.nextDouble(Math.PI * 2), splitEnergy, childGenome);
        }
        return null;
    }
}