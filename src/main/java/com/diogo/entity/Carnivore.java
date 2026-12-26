package com.diogo.entity;

import com.diogo.genetics.Genome;
import java.util.Random;

public class Carnivore extends Creature {
    public Carnivore(long id, double x, double y, double angle, double energy, Genome genome) {
        super(id, x, y, angle, energy, Diet.CARNIVORE, genome);
    }

    @Override
    public Creature reproduce(double reproductionThreshold, long childId, Random random) {
        if (getEnergy() >= reproductionThreshold) {
            double splitEnergy = (getEnergy() * 0.5) - 25.0;
            setEnergy(splitEnergy);
            Genome childGenome = getGenome().mutate(random);
            return new Carnivore(childId, getX(), getY(), random.nextDouble(Math.PI * 2), splitEnergy, childGenome);
        }
        return null;
    }
}