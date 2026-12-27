package com.diogo.entity;

public final class Carcass {
    public static final double MAX_ENERGY = 12.0;

    private final double x;
    private final double y;
    private double energy;
    private int decayTicksRemaining;
    private final int maxDecayTicks;

    public Carcass(double x, double y, double energy, int maxDecayTicks) {
        if (energy <= 0.0 || maxDecayTicks <= 0) {
            throw new IllegalArgumentException("energy e maxDecayTicks têm de ser positivos");
        }
        this.x = x;
        this.y = y;
        this.energy = Math.min(MAX_ENERGY, energy);
        this.decayTicksRemaining = maxDecayTicks;
        this.maxDecayTicks = maxDecayTicks;
    }

    public void decay() {
        if (decayTicksRemaining > 0) decayTicksRemaining--;
        energy = Math.max(0.0, energy - Math.max(0.01, energy / maxDecayTicks));
    }

    public boolean isExpired() {
        return decayTicksRemaining <= 0 || energy <= 0.0;
    }

    public double consume(double amount) {
        if (amount <= 0.0 || energy <= 0.0) return 0.0;
        double consumed = Math.min(amount, energy);
        energy -= consumed;
        return consumed;
    }

    public double getX() { return x; }
    public double getY() { return y; }
    public double getEnergy() { return energy; }
    public int getDecayTicksRemaining() { return decayTicksRemaining; }
    public int getMaxDecayTicks() { return maxDecayTicks; }
}
