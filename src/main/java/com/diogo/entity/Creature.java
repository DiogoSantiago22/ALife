package com.diogo.entity;

import com.diogo.entity.sensor.SensorHit;
import com.diogo.genetics.Genome;

import java.util.Random;

public abstract class Creature {
    private final long id;
    private final Genome genome;
    private final Diet diet;

    private double x, y, angle, energy;
    private double throttle; // [0.0, 1.0] controlado pela rede neuronal
    private int age;
    private boolean alive;

    private final double frontRadiusSq;
    private final double proximityRadiusSq;
    private final double cosHalfAngleSq;
    private final double visionMetabolicCost;



    public Creature(long id, double x, double y, double angle, double energy, Diet diet, Genome genome) {
        this.id = id;
        this.genome = genome;
        this.diet = diet;
        this.x = x;
        this.y = y;
        this.angle = angle;
        this.energy = energy;
        this.throttle = 0.6;
        this.age = 0;
        this.alive = true;

        double fr = genome.getFrontRadius();
        double pr = genome.getProximityRadius();
        double halfAngle = genome.getFrontHalfAngle();

        this.frontRadiusSq = fr * fr;
        this.proximityRadiusSq = pr * pr;
        double cosHalf = Math.cos(halfAngle);
        this.cosHalfAngleSq = cosHalf * cosHalf;

        // Olhos maiores e mais largos têm custo energético contínuo
        this.visionMetabolicCost = 0.00035 * fr * (0.5 + halfAngle);
    }

    public void applyBrainOutputs(double turnSignal, double throttleSignal, double maxTurnRate) {
        this.angle += Math.clamp(turnSignal, -1.0, 1.0) * maxTurnRate;
        this.throttle = Math.clamp((throttleSignal + 1.0) * 0.5, 0.0, 1.0);
    }

    public void move(double slowdownThreshold, double width, double height) {
        double effectiveSpeed = getEffectiveSpeed(slowdownThreshold);

        double rawX = this.x + Math.cos(this.angle) * effectiveSpeed;
        double rawY = this.y + Math.sin(this.angle) * effectiveSpeed;

        this.x = ((rawX % width) + width) % width;
        this.y = ((rawY % height) + height) % height;
        this.age++;
    }

    public void metabolism(double slowdownThreshold) {
        double effectiveSpeed = getEffectiveSpeed(slowdownThreshold);
        double bodyCost = 0.03 * genome.getRadius();
        double moveCost = 0.032 * effectiveSpeed * effectiveSpeed;

        this.energy -= (bodyCost + visionMetabolicCost + moveCost);

        if (this.energy <= 0) {
            die();
        }
    }

    public abstract Creature reproduce(double reproductionThreshold, long childId, Random random);

    public void die() {
        this.alive = false;
    }

    public boolean collidesWith(Plant plant) {
        double dx = this.x - plant.getX();
        double dy = this.y - plant.getY();
        double radiusSum = genome.getRadius() + plant.getRadius();
        return (dx * dx + dy * dy) <= (radiusSum * radiusSum);
    }

    public boolean collidesWith(Creature other) {
        double dx = this.x - other.getX();
        double dy = this.y - other.getY();
        double radiusSum = genome.getRadius() + other.getRadius();
        return (dx * dx + dy * dy) <= (radiusSum * radiusSum);
    }

    private double getEffectiveSpeed(double slowdownThreshold) {
        double speed = genome.getBaseSpeed() * throttle;
        if (energy <= slowdownThreshold) {
            speed *= 0.5;
        }
        return speed;
    }

    public void senseClosest(double targetX, double targetY, double dirX, double dirY,
                             double width, double height, SensorHit bestHit) {
        double dx = targetX - this.x;
        double dy = targetY - this.y;

        if (dx > width * 0.5) dx -= width;
        else if (dx < -width * 0.5) dx += width;

        if (dy > height * 0.5) dy -= height;
        else if (dy < -height * 0.5) dy += height;

        double distSq = dx * dx + dy * dy;

        if (distSq > frontRadiusSq || distSq >= bestHit.distSq || distSq == 0.0) {
            return;
        }

        boolean inProximity = distSq <= proximityRadiusSq;
        boolean inFrontCone = false;

        if (!inProximity) {
            double dot = dx * dirX + dy * dirY;
            inFrontCone = dot > 0.0 && (dot * dot) >= (distSq * cosHalfAngleSq);
        }

        if (inProximity || inFrontCone) {
            bestHit.distSq = distSq;
            bestHit.dx = dx;
            bestHit.dy = dy;
        }
    }

    public long getId() { return id; }
    public Genome getGenome() { return genome; }
    public Diet getDiet() { return diet; }
    public double getX() { return x; }
    public double getY() { return y; }
    public double getAngle() { return angle; }
    public double getEnergy() { return energy; }
    public void setEnergy(double energy) { this.energy = energy; }
    public double getThrottle() { return throttle; }
    public int getAge() { return age; }
    public boolean isAlive() { return alive; }

    // Getters de UI e SpatialGrid
    public double getRadius() { return genome.getRadius(); }
    public double getBaseSpeed() { return genome.getBaseSpeed(); }
    public double getFrontRadius() { return genome.getFrontRadius(); }
    public double getFrontHalfAngle() { return genome.getFrontHalfAngle(); }
    public double getProximityRadius() { return genome.getProximityRadius(); }
}