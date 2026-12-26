package com.diogo.entity.sensor;

public class SensorHit {
    public double distSq;
    public double dx;
    public double dy;

    public SensorHit() {
        reset();
    }

    public void reset() {
        this.distSq = Double.MAX_VALUE;
        this.dx = 0.0;
        this.dy = 0.0;
    }

    public boolean detected() {
        return distSq < Double.MAX_VALUE;
    }
}