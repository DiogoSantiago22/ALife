package com.diogo.entity;

import com.diogo.genetics.Genome;
import java.util.Random;

public class Herbivore extends Creature {
    public Herbivore(long id, double x, double y, double angle, double energy, Genome genome) {
        super(id, x, y, angle, energy, Diet.HERBIVORE, genome);
    }

    @Override
    public Creature reproduce(double reproductionThreshold, long childId, Random random) {
        if (getEnergy() >= reproductionThreshold) {
            double splitEnergy = (getEnergy() * 0.5) - 15.0;
            setEnergy(splitEnergy);
            Genome childGenome = getGenome().mutate(random);
            return new Herbivore(childId, getX(), getY(), random.nextDouble(Math.PI * 2), splitEnergy, childGenome);
        }
        return null;
    }
}