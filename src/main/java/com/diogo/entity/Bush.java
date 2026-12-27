package com.diogo.entity;

public final class Bush {
    private final double x;
    private final double y;
    private final double radius;
    private final double radiusSq;

    public Bush(double x, double y, double radius) {
        if (!(radius > 0.0) || !Double.isFinite(radius)) {
            throw new IllegalArgumentException("radius tem de ser finito e > 0");
        }
        this.x = x;
        this.y = y;
        this.radius = radius;
        this.radiusSq = radius * radius;
    }

    public double getX() { return x; }
    public double getY() { return y; }
    public double getRadius() { return radius; }
    public double getRadiusSq() { return radiusSq; }
}
