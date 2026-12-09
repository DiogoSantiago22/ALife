package com.diogo.entity.sensor;

public record SensorReading(double distSq, double relAngle) {
    public static final SensorReading NONE = new SensorReading(Double.MAX_VALUE, 0.0);

    public boolean detected() {
        return distSq < Double.MAX_VALUE;
    }
}