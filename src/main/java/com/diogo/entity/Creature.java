package com.diogo.entity;

import com.diogo.entity.sensor.SensorHit;
import com.diogo.genetics.Genome;
import com.diogo.world.BiomeType;

import java.util.Random;

public abstract class Creature {
    public static final int MATURITY_AGE = 250;

    private final long id;
    private final Genome genome;
    private final Diet diet;

    private double x, y, angle, energy;
    private double throttle; // [0.0, 1.0] controlado pela rede neuronal
    private int age;
    private boolean alive;
    private boolean hidden;

    private final double frontRadiusSq;
    private final double proximityRadiusSq;
    private final double cosHalfAngleSq;
    private final double visionMetabolicCost;

    private double stomachEnergy;
    private final double maxStomachCapacity;
    private final double digestionRate;
    private final double satietyThresholdRatio;
    private final double digestionSlowdownFactor;
    private double hydration;
    private final double maxHydration;
    private final double thirstRate;
    private final double drinkRate;
    private final double maxStamina = 100.0;
    private double stamina = 100.0;
    private final double staminaDrainRate;
    private final double staminaRecoveryRate;
    private final int maxAge;
    private double lastMoveSpeed;
    private boolean herdSupported;
    private int generation = 1;
    private long parentId = 0L;
    private DeathCause deathCause = DeathCause.ALIVE;

    public Creature(long id, double x, double y, double angle, double energy, Diet diet, Genome genome,
                    double maxStomachCapacity, double digestionRate, double satietyThresholdRatio,
                    double digestionSlowdownFactor, double maxHydration, double thirstRate, double drinkRate,
                    double staminaDrainRate, double staminaRecoveryRate, int maxAge) {
        if (maxStomachCapacity <= 0.0) {
            throw new IllegalArgumentException("maxStomachCapacity tem de ser > 0");
        }
        if (digestionRate < 0.0) {
            throw new IllegalArgumentException("digestionRate não pode ser negativa");
        }
        if (maxHydration <= 0.0 || thirstRate < 0.0 || drinkRate < 0.0
                || staminaDrainRate < 0.0 || staminaRecoveryRate < 0.0 || maxAge <= 0) {
            throw new IllegalArgumentException("Os parâmetros de hidratação, stamina e idade têm de ser válidos");
        }

        this.id = id;
        this.genome = genome;
        this.diet = diet;
        this.x = x;
        this.y = y;
        this.angle = angle;
        this.energy = energy;
        this.stomachEnergy = 0.0;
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

        this.maxStomachCapacity = maxStomachCapacity;
        this.digestionRate = digestionRate;
        this.satietyThresholdRatio = Math.clamp(satietyThresholdRatio, 0.0, 1.0);
        this.digestionSlowdownFactor = Math.clamp(digestionSlowdownFactor, 0.0, 0.8);
        this.hydration = maxHydration;
        this.maxHydration = maxHydration;
        this.thirstRate = thirstRate;
        this.drinkRate = drinkRate;
        this.staminaDrainRate = staminaDrainRate;
        this.staminaRecoveryRate = staminaRecoveryRate;
        this.maxAge = maxAge;
    }

    public boolean canEat() {
        return stomachEnergy < (getEffectiveMaxStomach() * satietyThresholdRatio);
    }

    public double eat(double incomingEnergy) {
        if (!canEat() || incomingEnergy <= 0.0) {
            return 0.0;
        }
        double freeSpace = getEffectiveMaxStomach() - stomachEnergy;
        double taken = Math.min(freeSpace, incomingEnergy);
        stomachEnergy += taken;
        return taken;
    }

    public void digest() {
        if (stomachEnergy <= 0.0) {
            return;
        }
        double digested = Math.min(stomachEnergy, digestionRate);
        stomachEnergy -= digested;
        this.energy += digested;
    }

    public void applyBrainOutputs(double turnSignal, double throttleSignal, double maxTurnRate) {
        this.angle += Math.clamp(turnSignal, -1.0, 1.0) * maxTurnRate;
        this.throttle = Math.clamp((throttleSignal + 1.0) * 0.5, 0.0, 1.0);
    }

    public void move(double slowdownThreshold, double width, double height, BiomeType biome) {
        double effectiveSpeed = getEffectiveSpeed(slowdownThreshold, biome);
        lastMoveSpeed = effectiveSpeed;

        double rawX = this.x + Math.cos(this.angle) * effectiveSpeed;
        double rawY = this.y + Math.sin(this.angle) * effectiveSpeed;

        this.x = ((rawX % width) + width) % width;
        this.y = ((rawY % height) + height) % height;
        this.age++;
        if (throttle > 0.75 && stamina > 0.0) {
            stamina = Math.max(0.0, stamina - staminaDrainRate * (throttle - 0.75));
        } else if (throttle <= 0.75) {
            stamina = Math.min(maxStamina, stamina + staminaRecoveryRate);
        }
    }

    public void metabolism(double slowdownThreshold, BiomeType biome) {
        metabolism(slowdownThreshold, biome, 1.0, 1.0, 0.0);
    }

    public void metabolism(double slowdownThreshold, BiomeType biome,
                           double climateMetabolicMult, double climateThirstMult, double temperature) {
        if (age >= maxAge) {
            die(DeathCause.OLD_AGE);
            return;
        }
        double bodyCost = 0.03 * getEffectiveRadius() * (herdSupported ? 0.90 : 1.0);
        double moveCost = 0.032 * lastMoveSpeed * lastMoveSpeed * biome.getMoveCostMultiplier();
        double coldSizeFactor = 1.0;
        if (temperature < 0.0) {
            double coldIntensity = -temperature;
            coldSizeFactor = Math.clamp(
                    1.0 + coldIntensity * (0.28 - 0.04 * genome.getRadius()),
                    0.85, 1.25
            );
        }

        double senescenceMultiplier = 1.0;
        int senescenceStart = (int) (maxAge * 0.75);
        if (age > senescenceStart) {
            senescenceMultiplier += 0.5 * (age - senescenceStart) / (maxAge - senescenceStart);
        }

        hydration = Math.max(0.0,
                hydration - (thirstRate * biome.getThirstMultiplier() * climateThirstMult));
        this.energy -= ((bodyCost + visionMetabolicCost) * climateMetabolicMult
                * coldSizeFactor * senescenceMultiplier)
                + moveCost;
        if (hydration <= 0.0) {
            this.energy -= 0.6;
        }

        if (this.energy <= 0) {
            this.energy = 0.0;
            die(hydration <= 0.0 ? DeathCause.DEHYDRATION : DeathCause.STARVATION);
        }
    }

    public void drink() {
        hydration = Math.min(maxHydration, hydration + drinkRate);
    }

    public abstract Creature reproduce(double reproductionThreshold, long childId, Random random);

    public Creature reproduce(double reproductionThreshold, long childId,
                              Random random, double mutationMultiplier) {
        return reproduce(reproductionThreshold, childId, random);
    }

    public void die() {
        if (deathCause == DeathCause.ALIVE) {
            die(DeathCause.STARVATION);
        }
    }

    public void die(DeathCause cause) {
        if (alive && deathCause == DeathCause.ALIVE) {
            deathCause = cause;
        }
        alive = false;
    }

    public boolean collidesWith(Plant plant, double width, double height) {
        return collidesWithPoint(plant.getX(), plant.getY(), plant.getRadius(), width, height);
    }

    public boolean collidesWith(Creature other, double width, double height) {
        return collidesWithPoint(other.getX(), other.getY(), other.getEffectiveRadius(), width, height);
    }

    private boolean collidesWithPoint(double targetX, double targetY, double targetRadius,
                                      double width, double height) {
        double dx = targetX - this.x;
        double dy = targetY - this.y;

        double halfW = width * 0.5;
        double halfH = height * 0.5;
        if (dx > halfW) dx -= width;
        else if (dx < -halfW) dx += width;
        if (dy > halfH) dy -= height;
        else if (dy < -halfH) dy += height;

        double radiusSum = getEffectiveRadius() + targetRadius;
        return (dx * dx + dy * dy) <= (radiusSum * radiusSum);
    }

    private double getEffectiveSpeed(double slowdownThreshold, BiomeType biome) {
        double speed = genome.getBaseSpeed() * throttle;
        if (energy <= slowdownThreshold) {
            speed *= 0.5;
        }
        speed *= biome.getSpeedMultiplier();
        if (hydration <= 25.0) {
            speed *= 0.7;
        }
        if (stamina <= 5.0) {
            speed *= 0.65;
        }
        // A penalização digestiva varia consoante a espécie
        double digestionMultiplier = 1.0 - (digestionSlowdownFactor * getStomachRatio());
        return speed * digestionMultiplier;
    }

    public void senseClosest(double targetX, double targetY, double dirX, double dirY,
                             double width, double height, SensorHit bestHit) {
        senseClosest(targetX, targetY, dirX, dirY, width, height, false, 1.0, bestHit);
    }

    public void senseClosest(double targetX, double targetY, double dirX, double dirY,
                             double width, double height, boolean targetHidden, SensorHit bestHit) {
        senseClosest(targetX, targetY, dirX, dirY, width, height, targetHidden, 1.0, bestHit);
    }

    public void senseClosest(double targetX, double targetY, double dirX, double dirY,
                             double width, double height, double visionMultiplier, SensorHit bestHit) {
        senseClosest(targetX, targetY, dirX, dirY, width, height, false, visionMultiplier, bestHit);
    }

    public void senseClosest(double targetX, double targetY, double dirX, double dirY,
                             double width, double height, boolean targetHidden,
                             double visionMultiplier, SensorHit bestHit) {
        senseClosest(targetX, targetY, dirX, dirY, width, height, targetHidden,
                visionMultiplier, 1.0, bestHit);
    }

    public void senseClosest(double targetX, double targetY, double dirX, double dirY,
                             double width, double height, boolean targetHidden,
                             double visionMultiplier, double targetDetectionMultiplier,
                             SensorHit bestHit) {
        double dx = targetX - this.x;
        double dy = targetY - this.y;

        if (dx > width * 0.5) dx -= width;
        else if (dx < -width * 0.5) dx += width;

        if (dy > height * 0.5) dy -= height;
        else if (dy < -height * 0.5) dy += height;

        double distSq = dx * dx + dy * dy;
        double effectiveMultiplier = visionMultiplier * targetDetectionMultiplier;
        double multiplierSq = effectiveMultiplier * effectiveMultiplier;
        double effectiveFrontRadiusSq = frontRadiusSq * multiplierSq;
        double effectiveProximityRadiusSq = proximityRadiusSq * multiplierSq;

        if (distSq > effectiveFrontRadiusSq || distSq >= bestHit.distSq || distSq == 0.0) {
            return;
        }

        boolean inProximity = distSq <= effectiveProximityRadiusSq;
        boolean inFrontCone = false;

        if (!inProximity && !targetHidden) {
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
    public void setInitialAge(int age) {
        if (!alive || this.age != 0 || age < 0 || age >= maxAge) {
            throw new IllegalArgumentException("A idade inicial tem de ser válida e definida antes do primeiro tick");
        }
        this.age = age;
    }
    public boolean isAlive() { return alive; }
    public boolean isHidden() { return hidden; }
    public void setHidden(boolean hidden) { this.hidden = hidden; }
    public void setLineage(int generation, long parentId) {
        this.generation = generation;
        this.parentId = parentId;
    }
    public int getGeneration() { return generation; }
    public long getParentId() { return parentId; }
    public DeathCause getDeathCause() { return deathCause; }

    // Getters de UI e SpatialGrid
    public double getRadius() { return genome.getRadius(); }
    public double getCoatTone() { return genome.getCoatTone(); }
    public double getBaseSpeed() { return genome.getBaseSpeed(); }
    public double getFrontRadius() { return genome.getFrontRadius(); }
    public double getFrontRadiusSq() { return frontRadiusSq; }
    public double getFrontHalfAngle() { return genome.getFrontHalfAngle(); }
    public double getProximityRadius() { return genome.getProximityRadius(); }
    public double getProximityRadiusSq() { return proximityRadiusSq; }

    // Getters de digestão
    public double getStomachEnergy() { return stomachEnergy; }
    public double getMaxStomachCapacity() { return maxStomachCapacity; }
    public double getStomachRatio() { return stomachEnergy / getEffectiveMaxStomach(); }
    public double getDigestionRate() { return digestionRate; }
    public double getSatietyThresholdRatio() { return satietyThresholdRatio; }
    public double getDigestionSlowdownFactor() { return digestionSlowdownFactor; }
    public double getThirstRate() { return thirstRate; }
    public double getDrinkRate() { return drinkRate; }
    public boolean isDigesting() { return stomachEnergy > 0.0; }
    public double getHydration() { return hydration; }
    public double getMaxHydration() { return maxHydration; }
    public double getHydrationRatio() { return hydration / maxHydration; }
    public boolean isDehydrated() { return hydration <= 0.0; }
    public double getStamina() { return stamina; }
    public double getMaxStamina() { return maxStamina; }
    public double getStaminaRatio() { return stamina / maxStamina; }
    public double getMaturityRatio() { return Math.clamp((double) age / MATURITY_AGE, 0.0, 1.0); }
    public boolean isAdult() { return age >= MATURITY_AGE; }
    public int getMaxAge() { return maxAge; }
    public double getEffectiveRadius() {
        return genome.getRadius() * (0.55 + 0.45 * getMaturityRatio());
    }
    public double getEffectiveMaxStomach() {
        return maxStomachCapacity * (0.55 + 0.45 * getMaturityRatio());
    }
    public void setHerdSupported(boolean herdSupported) {
        this.herdSupported = herdSupported;
    }
}