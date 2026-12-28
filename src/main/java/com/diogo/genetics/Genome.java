package com.diogo.genetics;

import java.util.Random;

public class Genome {
    // Fonte única de verdade para o tamanho das camadas de entrada
    // Herbívoro: sensores, estado, clima, stamina, maturidade, luz e bias = 25
    public static final int HERBIVORE_INPUTS = 25;
    // Carnívoro: sensores, estado, clima, stamina, maturidade, luz e bias = 22
    public static final int CARNIVORE_INPUTS = 22;

    private final NeuralNetwork brain;
    private final double baseSpeed;
    private final double maxSpeedLimit;
    private final double frontRadius;
    private final double frontHalfAngle;
    private final double proximityRadius;
    private final double radius;
    private final double hue;
    private final double coatTone;
    private final double mutationRate;

    public Genome(NeuralNetwork brain, double baseSpeed, double maxSpeedLimit,
                  double frontRadius, double frontHalfAngle, double proximityRadius,
                  double radius, double hue, double mutationRate) {
        this(brain, baseSpeed, maxSpeedLimit, frontRadius, frontHalfAngle, proximityRadius,
                radius, hue, 0.5, mutationRate);
    }

    public Genome(NeuralNetwork brain, double baseSpeed, double maxSpeedLimit,
                  double frontRadius, double frontHalfAngle, double proximityRadius,
                  double radius, double hue, double coatTone, double mutationRate) {
        this.brain = brain;
        this.baseSpeed = baseSpeed;
        this.maxSpeedLimit = maxSpeedLimit;
        this.frontRadius = frontRadius;
        this.frontHalfAngle = frontHalfAngle;
        this.proximityRadius = Math.min(proximityRadius, frontRadius);
        this.radius = radius;
        this.hue = hue;
        this.coatTone = Math.clamp(coatTone, 0.0, 1.0);
        this.mutationRate = mutationRate;
    }

    public static Genome createHerbivore(Random random) {
        NeuralNetwork brain = new NeuralNetwork(HERBIVORE_INPUTS, 12, 2, random);
        double hue = 0.52 + random.nextDouble(-0.04, 0.04); // azul
        double coatTone = random.nextDouble();
        return new Genome(brain, 2.0, 2.85, 95.0, 1.35, 30.0, 4.0,
                wrapHue(hue), coatTone, 0.12);
    }

    public static Genome createCarnivore(Random random) {
        NeuralNetwork brain = new NeuralNetwork(CARNIVORE_INPUTS, 10, 2, random);
        double hue = 0.01 + random.nextDouble(-0.03, 0.03); // vermelho/laranja
        double coatTone = random.nextDouble();
        return new Genome(brain, 2.45, 3.45, 115.0, 0.42, 22.0, 6.0,
                wrapHue(hue), coatTone, 0.12);
    }

    public Genome mutate(Random random) {
        double nextMutRate = Math.clamp(
                mutationRate + (random.nextDouble() < 0.2 ? random.nextGaussian() * 0.015 : 0.0),
                0.03, 0.25
        );

        NeuralNetwork mutatedBrain = brain.copyAndMutate(nextMutRate, random);

        double mSpeed = mutateTrait(baseSpeed, 0.08, 1.1, maxSpeedLimit, nextMutRate, random);
        double mFrontR = mutateTrait(frontRadius, 5.0, 45.0, 135.0, nextMutRate, random);
        double mHalfAngle = mutateTrait(frontHalfAngle, 0.08, 0.25, 2.2, nextMutRate, random);
        double mProxR = Math.min(mutateTrait(proximityRadius, 2.5, 10.0, 45.0, nextMutRate, random), mFrontR);
        double mRadius = mutateTrait(radius, 0.2, 3.5, 7.5, nextMutRate, random);
        double mHue = wrapHue(hue + random.nextGaussian() * 0.012);
        double mCoatTone = mutateTrait(coatTone, 0.12, 0.0, 1.0, nextMutRate, random);

        return new Genome(mutatedBrain, mSpeed, maxSpeedLimit, mFrontR, mHalfAngle,
                mProxR, mRadius, mHue, mCoatTone, nextMutRate);
    }

    public Genome mutate(Random random, double mutationMultiplier) {
        if (!Double.isFinite(mutationMultiplier) || mutationMultiplier < 0.0) {
            throw new IllegalArgumentException("O multiplicador de mutação tem de ser finito e não negativo");
        }
        if (mutationMultiplier == 1.0) {
            return mutate(random);
        }
        if (mutationMultiplier == 0.0) {
            return this;
        }

        double nextMutRate = Math.clamp(
                mutationRate + (random.nextDouble() < Math.min(1.0, 0.2 * mutationMultiplier)
                        ? random.nextGaussian() * 0.015 * mutationMultiplier : 0.0),
                0.03, 0.25
        );
        NeuralNetwork mutatedBrain = brain.copyAndMutate(
                nextMutRate * mutationMultiplier, random, mutationMultiplier);
        double scaledRate = Math.min(1.0, nextMutRate * mutationMultiplier);
        double mSpeed = mutateTraitScaled(baseSpeed, 0.08, 1.1, maxSpeedLimit,
                scaledRate, mutationMultiplier, random);
        double mFrontR = mutateTraitScaled(frontRadius, 5.0, 45.0, 135.0,
                scaledRate, mutationMultiplier, random);
        double mHalfAngle = mutateTraitScaled(frontHalfAngle, 0.08, 0.25, 2.2,
                scaledRate, mutationMultiplier, random);
        double mProxR = Math.min(mutateTraitScaled(proximityRadius, 2.5, 10.0, 45.0,
                scaledRate, mutationMultiplier, random), mFrontR);
        double mRadius = mutateTraitScaled(radius, 0.2, 3.5, 7.5,
                scaledRate, mutationMultiplier, random);
        double mHue = hue;
        if (random.nextDouble() < Math.min(1.0, mutationMultiplier)) {
            mHue = wrapHue(hue + random.nextGaussian() * 0.012 * mutationMultiplier);
        }
        double mCoatTone = mutateTraitScaled(coatTone, 0.12, 0.0, 1.0,
                scaledRate, mutationMultiplier, random);

        return new Genome(mutatedBrain, mSpeed, maxSpeedLimit, mFrontR, mHalfAngle,
                mProxR, mRadius, mHue, mCoatTone, nextMutRate);
    }

    private static double mutateTraitScaled(double value, double stepScale, double min, double max,
                                            double rate, double amplitudeMultiplier, Random random) {
        if (random.nextDouble() < rate) {
            value += random.nextGaussian() * stepScale * amplitudeMultiplier;
        }
        return Math.clamp(value, min, max);
    }

    private static double mutateTrait(double value, double stepScale, double min, double max,
                                      double rate, Random random) {
        if (random.nextDouble() < rate) {
            value += random.nextGaussian() * stepScale;
        }
        return Math.clamp(value, min, max);
    }

    private static double wrapHue(double h) {
        double mod = h % 1.0;
        return mod < 0 ? mod + 1.0 : mod;
    }

    public NeuralNetwork getBrain() { return brain; }
    public double getBaseSpeed() { return baseSpeed; }
    public double getMaxSpeedLimit() { return maxSpeedLimit; }
    public double getFrontRadius() { return frontRadius; }
    public double getFrontHalfAngle() { return frontHalfAngle; }
    public double getProximityRadius() { return proximityRadius; }
    public double getRadius() { return radius; }
    public double getHue() { return hue; }
    public double getCoatTone() { return coatTone; }
    public double getMutationRate() { return mutationRate; }
}