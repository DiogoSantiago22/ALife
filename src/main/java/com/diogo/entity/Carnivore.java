package com.diogo.entity;

import java.util.Random;

public class Carnivore extends Creature{

    public Carnivore(long id, double x, double y, double angle, double energy, double radius, double baseSpeed) {
        super(id, x, y, angle, energy, radius, baseSpeed, Diet.CARNIVORE);
    }
    public Creature reproduce(double reproductionThreshold, long nextEntityId, Random random){
        if (getEnergy() >= reproductionThreshold){
            double splitEnergy = (getEnergy() / 2.0) - 30.0;
            setEnergy(splitEnergy);

            return new Carnivore(nextEntityId, getX(),getY(),getAngle(),splitEnergy, getRadius(), getBaseSpeed() * random.nextDouble(0.95, 1.05));

        }
        return null;
    }
}
