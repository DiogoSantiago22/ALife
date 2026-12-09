package com.diogo.entity;

import java.util.Random;

public class Carnivore extends Creature{


    public Carnivore(long id, double x, double y, double angle, double energy, double radius, double baseSpeed, double frontRadius, double frontHalfAngle, double proximityRadius) {
        super(id, x, y, angle, energy, radius, baseSpeed, Diet.CARNIVORE, frontRadius, frontHalfAngle, proximityRadius);
    }

    public Creature reproduce(double reproductionThreshold, long nextEntityId, Random random){
        if (getEnergy() >= reproductionThreshold){
            double splitEnergy = (getEnergy() / 2.0) - 30.0;
            setEnergy(splitEnergy);

            double mutatedSpeed = Math.clamp(getBaseSpeed() * random.nextDouble(0.95, 1.05), 1.2, 2.9);
            return new Carnivore(nextEntityId, getX(),getY(),random.nextDouble(Math.PI * 2),splitEnergy, getRadius(), mutatedSpeed , getFrontRadius(),getFrontHalfAngle(),getProximityRadius());

        }
        return null;
    }
}
