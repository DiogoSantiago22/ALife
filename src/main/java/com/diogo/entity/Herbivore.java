package com.diogo.entity;

import java.util.Random;

public class Herbivore extends Creature{

    public Herbivore(long id, double x, double y, double angle, double energy, double radius, double baseSpeed) {
        super(id, x, y, angle, energy, radius, baseSpeed, Diet.HERBIVORE);
    }
    public Creature reproduce(double reproductionThreshold, long nextEntityId, Random random){
        if (getEnergy() >= reproductionThreshold){
            double splitEnergy = (getEnergy() / 2.0) - 30.0;
            setEnergy(splitEnergy);

            return new Herbivore(nextEntityId, getX(),getY(),getAngle(),splitEnergy, getRadius(), getBaseSpeed() * random.nextDouble(0.95, 1.05));

        }
        return null;
    }
}
