package com.diogo.entity;

public class Plant {
    private double x, y, energy, radius;
    private boolean alive;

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

    public boolean isAlive() {
        return alive;
    }

    public void setAlive(boolean alive) {
        this.alive = alive;
    }

    public Plant(double x, double y, double energy, double radius){
        this.x = x;
        this.y = y;
        this.energy = energy;
        this.radius = radius;
        this.alive = true;
    }

    public void consume() {
        setAlive(false);
    }
}
