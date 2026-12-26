package com.diogo.entity;

import com.diogo.genetics.Genome;
import java.util.Random;

public class Carnivore extends Creature {
    // Presa dá mais energia de uma vez, estômago maior e digestão mais lenta
    private static final double MAX_STOMACH_CAPACITY = 90.0;
    private static final double DIGESTION_RATE = 0.70;
    private static final double SATIETY_THRESHOLD_RATIO = 0.10; // só volta a caçar abaixo de 13.5 (~60-70 ticks de pausa!)

    public Carnivore(long id, double x, double y, double angle, double energy, Genome genome) {
        super(id, x, y, angle, energy, Diet.CARNIVORE, genome,
                MAX_STOMACH_CAPACITY, DIGESTION_RATE, SATIETY_THRESHOLD_RATIO);
    }

    @Override
    public Creature reproduce(double reproductionThreshold, long childId, Random random) {
        if (getEnergy() >= reproductionThreshold) {
            double splitEnergy = (getEnergy() * 0.5) - 25.0;
            if (splitEnergy <= 0.0) {
                return null;
            }
            setEnergy(splitEnergy);
            Genome childGenome = getGenome().mutate(random);
            return new Carnivore(childId, getX(), getY(), random.nextDouble(Math.PI * 2), splitEnergy, childGenome);
        }
        return null;
    }
}