package com.diogo.ui;

public class SimulationHistory {
    private final int capacity;
    private final int[] plants;
    private final int[] herbivores;
    private final int[] carnivores;
    private final double[] herbAvgSpeed;
    private final double[] carnAvgSpeed;
    private final double[] herbAvgRadius;
    private final double[] carnAvgRadius;
    private final double[] herbAvgVision;
    private final double[] carnAvgVision;
    private int count;
    private int head;

    public SimulationHistory(int capacity) {
        this.capacity = capacity;
        this.plants = new int[capacity];
        this.herbivores = new int[capacity];
        this.carnivores = new int[capacity];
        this.herbAvgSpeed = new double[capacity];
        this.carnAvgSpeed = new double[capacity];
        this.herbAvgRadius = new double[capacity];
        this.carnAvgRadius = new double[capacity];
        this.herbAvgVision = new double[capacity];
        this.carnAvgVision = new double[capacity];
        this.count = 0;
        this.head = 0;
    }

    public void record(int plantCount, int herbivoreCount, int carnivoreCount) {
        record(plantCount, herbivoreCount, carnivoreCount,
                0.0, 0.0, 0.0, 0.0, 0.0, 0.0);
    }

    public void record(int plantCount, int herbivoreCount, int carnivoreCount,
                       double herbSpeed, double carnSpeed, double herbRadius, double carnRadius,
                       double herbVision, double carnVision) {
        plants[head] = plantCount;
        herbivores[head] = herbivoreCount;
        carnivores[head] = carnivoreCount;
        herbAvgSpeed[head] = herbSpeed;
        carnAvgSpeed[head] = carnSpeed;
        herbAvgRadius[head] = herbRadius;
        carnAvgRadius[head] = carnRadius;
        herbAvgVision[head] = herbVision;
        carnAvgVision[head] = carnVision;
        head = (head + 1) % capacity;
        if (count < capacity) {
            count++;
        }
    }

    public void clear() {
        count = 0;
        head = 0;
    }

    public int size() {
        return count;
    }

    public int getPlants(int index) {
        return plants[physicalIndex(index)];
    }

    public int getHerbivores(int index) {
        return herbivores[physicalIndex(index)];
    }

    public int getCarnivores(int index) {
        return carnivores[physicalIndex(index)];
    }

    public double getHerbAvgSpeed(int index) { return herbAvgSpeed[physicalIndex(index)]; }
    public double getCarnAvgSpeed(int index) { return carnAvgSpeed[physicalIndex(index)]; }
    public double getHerbAvgRadius(int index) { return herbAvgRadius[physicalIndex(index)]; }
    public double getCarnAvgRadius(int index) { return carnAvgRadius[physicalIndex(index)]; }
    public double getHerbAvgVision(int index) { return herbAvgVision[physicalIndex(index)]; }
    public double getCarnAvgVision(int index) { return carnAvgVision[physicalIndex(index)]; }

    private int physicalIndex(int logicalIndex) {
        int start = (head - count + capacity) % capacity;
        return (start + logicalIndex) % capacity;
    }
}