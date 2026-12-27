package com.diogo.world;

import com.diogo.entity.Creature;
import com.diogo.entity.Carcass;
import com.diogo.entity.Plant;
import com.diogo.entity.Bush;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class SpatialGrid {
    private final double width;
    private final double height;
    private final double cellSize;
    private final int cols;
    private final int rows;

    private final List<Creature>[] creatureCells;
    private final List<Carcass>[] carcassCells;
    private final List<Plant>[] plantCells;
    private final List<Bush>[] bushCells;

    @SuppressWarnings("unchecked")
    public SpatialGrid(double width, double height, double cellSize) {
        this.width = width;
        this.height = height;
        this.cellSize = cellSize;
        this.cols = (int) Math.ceil(width / cellSize);
        this.rows = (int) Math.ceil(height / cellSize);

        int totalCells = cols * rows;
        this.creatureCells = new ArrayList[totalCells];
        this.carcassCells = new ArrayList[totalCells];
        this.plantCells = new ArrayList[totalCells];
        this.bushCells = new ArrayList[totalCells];

        for (int i = 0; i < totalCells; i++) {
            creatureCells[i] = new ArrayList<>(16);
            carcassCells[i] = new ArrayList<>(4);
            plantCells[i] = new ArrayList<>(16);
            bushCells[i] = new ArrayList<>(4);
        }
    }

    public void clear() {
        for (int i = 0; i < creatureCells.length; i++) {
            creatureCells[i].clear();
            carcassCells[i].clear();
            plantCells[i].clear();
        }
    }

    public void clearBushes() {
        for (int i = 0; i < bushCells.length; i++) {
            bushCells[i].clear();
        }
    }

    public void insertCreature(Creature creature) {
        creatureCells[getCellIndex(creature.getX(), creature.getY())].add(creature);
    }

    public void insertCarcass(Carcass carcass) {
        carcassCells[getCellIndex(carcass.getX(), carcass.getY())].add(carcass);
    }

    public void insertPlant(Plant plant) {
        plantCells[getCellIndex(plant.getX(), plant.getY())].add(plant);
    }

    public void insertBush(Bush bush) {
        bushCells[getCellIndex(bush.getX(), bush.getY())].add(bush);
    }

    public void forEachCreatureNear(double x, double y, double radius, Consumer<Creature> action) {
        int centerCol = wrapCol((int) (x / cellSize));
        int centerRow = wrapRow((int) (y / cellSize));
        int cellRadius = (int) Math.ceil(radius / cellSize);

        for (int dy = -cellRadius; dy <= cellRadius; dy++) {
            int row = wrapRow(centerRow + dy);
            int rowOffset = row * cols;

            for (int dx = -cellRadius; dx <= cellRadius; dx++) {
                int col = wrapCol(centerCol + dx);
                List<Creature> bucket = creatureCells[rowOffset + col];

                for (int i = 0; i < bucket.size(); i++) {
                    action.accept(bucket.get(i));
                }
            }
        }
    }

    public void forEachPlantNear(double x, double y, double radius, Consumer<Plant> action) {
        int centerCol = wrapCol((int) (x / cellSize));
        int centerRow = wrapRow((int) (y / cellSize));
        int cellRadius = (int) Math.ceil(radius / cellSize);

        for (int dy = -cellRadius; dy <= cellRadius; dy++) {
            int row = wrapRow(centerRow + dy);
            int rowOffset = row * cols;

            for (int dx = -cellRadius; dx <= cellRadius; dx++) {
                int col = wrapCol(centerCol + dx);
                List<Plant> bucket = plantCells[rowOffset + col];

                for (int i = 0; i < bucket.size(); i++) {
                    action.accept(bucket.get(i));
                }
            }
        }
    }

    private int getCellIndex(double x, double y) {
        int col = wrapCol((int) (x / cellSize));
        int row = wrapRow((int) (y / cellSize));
        return row * cols + col;
    }

    public int getCols() { return cols; }
    public int getRows() { return rows; }
    public double getCellSize() { return cellSize; }
    public int wrapCol(int col) { int mod = col % cols; return mod < 0 ? mod + cols : mod; }
    public int wrapRow(int row) { int mod = row % rows; return mod < 0 ? mod + rows : mod; }
    public List<Creature> getCreatureBucket(int row, int col) { return creatureCells[row * cols + col]; }
    public List<Carcass> getCarcassBucket(int row, int col) { return carcassCells[row * cols + col]; }
    public List<Plant> getPlantBucket(int row, int col) { return plantCells[row * cols + col]; }
    public List<Bush> getBushBucket(int row, int col) { return bushCells[row * cols + col]; }
}