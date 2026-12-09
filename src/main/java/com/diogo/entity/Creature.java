package com.diogo.entity;

import com.diogo.entity.sensor.SensorHit;
import com.diogo.entity.sensor.SensorReading;

import java.util.Random;

public abstract class Creature{
    private final long id;
    private double x, y,angle, energy,radius, baseSpeed;
    private int age;
    private boolean alive;
    private final Diet diet;
    private double frontRadius, frontHalfAngle,proximityRadius;
    private final double frontRadiusSq;
    private final double proximityRadiusSq;
    private final double cosHalfAngleSq;

    public Creature(long id, double x, double y,double angle, double energy, double radius, double baseSpeed, Diet diet, double frontRadius, double frontHalfAngle, double proximityRadius){
        this.id = id;
        this.x = x;
        this.y = y;
        this.angle = angle;
        this.energy = energy;
        this.radius = radius;
        this.baseSpeed = baseSpeed;
        this.age = 0;
        this.alive = true;
        this.diet = diet;
        this.frontRadius = frontRadius;
        this.frontHalfAngle = frontHalfAngle;
        this.proximityRadius= proximityRadius;
        this.frontRadiusSq = frontRadius * frontRadius;
        this.proximityRadiusSq = proximityRadius * proximityRadius;
        double cosHalf = Math.cos(frontHalfAngle);
        this.cosHalfAngleSq = cosHalf * cosHalf;
    }

    public void move(double slowdownThreshold, Random random, double width, double height) {
        double effectiveSpeed = getEffectiveSpeed(slowdownThreshold);
        double angle = this.angle;


        double rawX = this.x + Math.cos(angle) * effectiveSpeed;
        double rawY = this.y + Math.sin(angle) * effectiveSpeed;

        // Wrap-around toroidal
        this.x = ((rawX % width) + width) % width;
        this.y = ((rawY % height) + height) % height;
        this.age++;
    }

    public void metabolism(double slowdownThreshold){
        double effectiveSpeed = getEffectiveSpeed(slowdownThreshold);
        double energy = getEnergy();
        energy -= ((0.05 * getRadius()) + (0.02 * effectiveSpeed * effectiveSpeed));

        setEnergy(energy);

        if(energy <= 0){die();}

    }
    public abstract Creature reproduce(double reproductionThreshold, long childId, Random random);

    public void die(){
        setAlive(false);
    }

    public boolean collidesWith(Plant plant) {
        double dx = this.x - plant.getX();
        double dy = this.y - plant.getY();
        double radiusSum = this.radius + plant.getRadius();
        return (dx * dx + dy * dy) <= (radiusSum * radiusSum);
    }

    public boolean collidesWith(Creature other) {
        double dx = this.x - other.getX();
        double dy = this.y - other.getY();
        double radiusSum = this.radius + other.getRadius();
        return (dx * dx + dy * dy) <= (radiusSum * radiusSum);
    }

    private double getEffectiveSpeed(double slowdownThreshold){
        double effectiveSpeed;
        double baseSpeed = getBaseSpeed();

        if (energy <= slowdownThreshold) {
            effectiveSpeed = baseSpeed * 0.5;
        }
        else effectiveSpeed = baseSpeed;
        return effectiveSpeed;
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
            // dot > 0 garante que está à frente; dot^2 >= distSq * cos^2(halfAngle) valida o cone
            inFrontCone = dot > 0.0 && (dot * dot) >= (distSq * cosHalfAngleSq);
        }

        if (inProximity || inFrontCone) {
            bestHit.distSq = distSq;
            // Só calcula atan2 quando encontra efetivamente um alvo válido mais próximo
            double cross = dx * dirY - dy * dirX;
            double dot = dx * dirX + dy * dirY;
            bestHit.relAngle = Math.atan2(-cross, dot);
        }
    }

    public void steerToward(double relAngle, double maxTurnRate) {
        double turn = Math.max(-maxTurnRate, Math.min(maxTurnRate, relAngle));
        this.angle += turn;
    }

    public void steerAwayFrom(double relAngle, double maxTurnRate) {
        double oppositeAngle = Math.atan2(Math.sin(relAngle + Math.PI), Math.cos(relAngle + Math.PI));
        steerToward(oppositeAngle, maxTurnRate);
    }

    public void wander(Random random) {
        this.angle += random.nextDouble(-0.25, 0.25);
    }

    public long getId() {
        return id;
    }

    public double getX() {
        return x;
    }

    public void setX(double x) {
        this.x = x;
    }

    public double getY() {
        return y;
    }

    public void setY(double y) {
        this.y = y;
    }

    public double getAngle() {
        return angle;
    }

    public void setAngle(double angle) {
        this.angle = angle;
    }

    public double getEnergy() {
        return energy;
    }

    public void setEnergy(double energy) {
        this.energy = energy;
    }

    public double getRadius() {
        return radius;
    }

    public void setRadius(double radius) {
        this.radius = radius;
    }

    public double getBaseSpeed() {
        return baseSpeed;
    }

    public void setBaseSpeed(double baseSpeed) {
        this.baseSpeed = baseSpeed;
    }

    public int getAge() {
        return age;
    }

    public void setAge(int age) {
        this.age = age;
    }

    public boolean isAlive() {
        return alive;
    }

    public void setAlive(boolean alive) {
        this.alive = alive;
    }

    public Diet getDiet() {
        return diet;
    }

    public double getFrontRadius() {
        return frontRadius;
    }

    public void setFrontRadius(double frontRadius) {
        this.frontRadius = frontRadius;
    }

    public double getFrontHalfAngle() {
        return frontHalfAngle;
    }

    public void setFrontHalfAngle(double frontHalfAngle) {
        this.frontHalfAngle = frontHalfAngle;
    }

    public double getProximityRadius() {
        return proximityRadius;
    }

    public void setProximityRadius(double proximityRadius) {
        this.proximityRadius = proximityRadius;
    }
}
