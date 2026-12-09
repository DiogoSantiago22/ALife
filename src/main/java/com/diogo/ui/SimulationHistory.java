package com.diogo.ui;

public class SimulationHistory {
    private final int capacity;
    private final int[] plants;
    private final int[] herbivores;
    private final int[] carnivores;
    private int count;
    private int head;

    public SimulationHistory(int capacity) {
        this.capacity = capacity;
        this.plants = new int[capacity];
        this.herbivores = new int[capacity];
        this.carnivores = new int[capacity];
        this.count = 0;
        this.head = 0;
    }

    public void record(int plantCount, int herbivoreCount, int carnivoreCount) {
        plants[head] = plantCount;
        herbivores[head] = herbivoreCount;
        carnivores[head] = carnivoreCount;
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

    private int physicalIndex(int logicalIndex) {
        int start = (head - count + capacity) % capacity;
        return (start + logicalIndex) % capacity;
    }
}