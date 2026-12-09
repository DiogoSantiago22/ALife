package com.diogo.entity.sensor;

public class SensorHit {
    public double distSq;
    public double relAngle;

    public SensorHit() {
        reset();
    }

    public void reset() {
        this.distSq = Double.MAX_VALUE;
        this.relAngle = 0.0;
    }

    public boolean detected() {
        return distSq < Double.MAX_VALUE;
    }
}