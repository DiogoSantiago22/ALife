package com.diogo.world;

import com.diogo.entity.sensor.SensorHit;

import java.util.Random;

public class TerrainMap {
    private static final double WATER_THRESHOLD = 0.24;
    private static final double FERTILE_THRESHOLD = 0.48;
    private static final double PLAINS_THRESHOLD = 0.78;

    private final double width;
    private final double height;
    private final double cellSize;
    private final long seed;
    private final TerrainLayout layout;
    private final int cols;
    private final int rows;
    private final BiomeType[] biomes;
    private final boolean[] nearWater;
    private final int[] nearestWaterCell;
    private final double[] plantWeightCdf;
    private final int[] paintedWaterCells;
    private double totalPlantWeight;
    private int waterCellCount;

    public TerrainMap(double width, double height, double cellSize) {
        this(width, height, cellSize, 0L);
    }

    public TerrainMap(double width, double height, double cellSize, long seed) {
        this(width, height, cellSize, seed, TerrainLayout.NATURAL);
    }

    public TerrainMap(double width, double height, double cellSize, long seed,
                      TerrainLayout layout) {
        if (!(width > 0.0) || !(height > 0.0) || !(cellSize > 0.0)
                || !Double.isFinite(width) || !Double.isFinite(height) || !Double.isFinite(cellSize)) {
            throw new IllegalArgumentException("As dimensões do terreno têm de ser finitas e positivas");
        }
        if (layout == null) {
            throw new IllegalArgumentException("O layout do terreno é obrigatório");
        }
        this.width = width;
        this.height = height;
        this.cellSize = cellSize;
        this.seed = seed;
        this.layout = layout;
        this.cols = (int) Math.ceil(width / cellSize);
        this.rows = (int) Math.ceil(height / cellSize);
        if (layout == TerrainLayout.SPLIT_BIOMES && cols < 2) {
            throw new IllegalArgumentException("O terreno dividido precisa de pelo menos duas colunas");
        }
        int cellCount = cols * rows;
        this.biomes = new BiomeType[cellCount];
        this.nearWater = new boolean[cellCount];
        this.nearestWaterCell = new int[cellCount];
        this.plantWeightCdf = new double[cellCount];
        this.paintedWaterCells = new int[cellCount];

        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                BiomeType biome;
                if (layout == TerrainLayout.NATURAL) {
                    double value = periodicNoise(col, row);
                    biome = value < WATER_THRESHOLD ? BiomeType.WATER
                            : value < FERTILE_THRESHOLD ? BiomeType.FERTILE
                            : value < PLAINS_THRESHOLD ? BiomeType.PLAINS : BiomeType.DESERT;
                } else {
                    biome = splitBiome(col, row);
                }
                biomes[row * cols + col] = biome;
            }
        }

        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                int index = row * cols + col;
                boolean adjacentWater = false;
                for (int dy = -1; dy <= 1 && !adjacentWater; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int neighbor = wrapRow(row + dy) * cols + wrapCol(col + dx);
                        if (biomes[neighbor] == BiomeType.WATER) {
                            adjacentWater = true;
                            break;
                        }
                    }
                }
                nearWater[index] = adjacentWater;
            }
        }

        int waterCount = 0;
        for (BiomeType biome : biomes) {
            if (biome == BiomeType.WATER) waterCount++;
        }
        if (waterCount == 0) {
            throw new IllegalStateException("O mapa de terreno tem de conter pelo menos uma célula de água");
        }
        this.waterCellCount = waterCount;
        int[] waterCells = new int[waterCount];
        int waterIndex = 0;
        for (int i = 0; i < cellCount; i++) {
            if (biomes[i] == BiomeType.WATER) waterCells[waterIndex++] = i;
        }

        for (int index = 0; index < cellCount; index++) {
            int row = index / cols;
            int col = index % cols;
            int bestWater = waterCells[0];
            double bestDistanceSq = Double.MAX_VALUE;
            for (int i = 0; i < waterCells.length; i++) {
                int waterCell = waterCells[i];
                int waterRow = waterCell / cols;
                int waterCol = waterCell % cols;
                int dx = Math.abs(col - waterCol);
                int dy = Math.abs(row - waterRow);
                dx = Math.min(dx, cols - dx);
                dy = Math.min(dy, rows - dy);
                double distanceSq = dx * dx + dy * dy;
                if (distanceSq < bestDistanceSq) {
                    bestDistanceSq = distanceSq;
                    bestWater = waterCell;
                }
            }
            nearestWaterCell[index] = bestWater;
        }

        double weightSum = 0.0;
        for (int i = 0; i < cellCount; i++) {
            weightSum += biomes[i].getPlantSpawnWeight();
            plantWeightCdf[i] = weightSum;
        }
        this.totalPlantWeight = weightSum;
        if (!(totalPlantWeight > 0.0)) {
            throw new IllegalStateException("O mapa de terreno não tem células adequadas para plantas");
        }
    }

    private double periodicNoise(int col, int row) {
        double coarse = valueNoise(col, row, 5);
        double fine = valueNoise(col, row, 10);
        return (coarse * 0.65) + (fine * 0.35);
    }

    private BiomeType splitBiome(int col, int row) {
        int splitCol = cols / 2;
        boolean leftSide = col < splitCol;
        int sideWidth = leftSide ? splitCol : cols - splitCol;
        int side = leftSide ? 0 : 1;
        int sideCol = leftSide ? col : col - splitCol;
        int centerCol = sideWidth <= 2 ? sideWidth / 2
                : 1 + Math.floorMod(seedOffset(side, 0x9E3779B97F4A7C15L), sideWidth - 2);
        int centerRow = rows <= 2 ? Math.floorMod(seedOffset(side, 0xC2B2AE3D27D4EB4FL), rows)
                : 1 + Math.floorMod(seedOffset(side, 0xC2B2AE3D27D4EB4FL), rows - 2);
        int dx = Math.abs(sideCol - centerCol);
        int dy = Math.abs(row - centerRow);
        if ((dx * dx) + (dy * dy) <= 2) {
            return BiomeType.WATER;
        }
        return leftSide ? BiomeType.FERTILE : BiomeType.DESERT;
    }

    private int seedOffset(int side, long salt) {
        long value = seed ^ salt ^ ((long) side * 0x165667B19E3779F9L);
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        value ^= value >>> 31;
        return (int) (value ^ (value >>> 32));
    }

    private double valueNoise(int col, int row, int frequency) {
        double x = ((col + 0.5) * frequency) / cols;
        double y = ((row + 0.5) * frequency) / rows;
        int x0 = (int) Math.floor(x);
        int y0 = (int) Math.floor(y);
        double tx = smoothstep(x - x0);
        double ty = smoothstep(y - y0);
        double top = interpolate(latticeValue(x0, y0, frequency),
                latticeValue(x0 + 1, y0, frequency), tx);
        double bottom = interpolate(latticeValue(x0, y0 + 1, frequency),
                latticeValue(x0 + 1, y0 + 1, frequency), tx);
        return interpolate(top, bottom, ty);
    }

    private double latticeValue(int x, int y, int frequency) {
        int wrappedX = Math.floorMod(x, frequency);
        int wrappedY = Math.floorMod(y, frequency);
        long value = ((long) wrappedX * 0x9E3779B97F4A7C15L)
                ^ ((long) wrappedY * 0xC2B2AE3D27D4EB4FL)
                ^ ((long) frequency * 0x165667B19E3779F9L)
                ^ (seed * 0xD6E8FEB86659FD93L);
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        value ^= value >>> 31;
        return (value >>> 11) * 0x1.0p-53;
    }

    private static double smoothstep(double value) {
        return value * value * (3.0 - (2.0 * value));
    }

    private static double interpolate(double from, double to, double amount) {
        return from + ((to - from) * amount);
    }

    public BiomeType getBiomeAt(double x, double y) {
        int col = wrapCol((int) (wrap(x, width) / cellSize));
        int row = wrapRow((int) (wrap(y, height) / cellSize));
        return biomes[row * cols + col];
    }

    public boolean isNearWater(double x, double y) {
        int col = wrapCol((int) (wrap(x, width) / cellSize));
        int row = wrapRow((int) (wrap(y, height) / cellSize));
        return nearWater[row * cols + col];
    }

    public boolean findNearestWater(double x, double y, double maxRadius, SensorHit out) {
        out.reset();
        if (!(maxRadius >= 0.0) || !Double.isFinite(maxRadius)) return false;
        int col = wrapCol((int) (wrap(x, width) / cellSize));
        int row = wrapRow((int) (wrap(y, height) / cellSize));
        int waterCell = nearestWaterCell[row * cols + col];
        int waterCol = waterCell % cols;
        int waterRow = waterCell / cols;
        double waterX = (waterCol * cellSize) + (Math.min(cellSize, width - (waterCol * cellSize)) * 0.5);
        double waterY = (waterRow * cellSize) + (Math.min(cellSize, height - (waterRow * cellSize)) * 0.5);
        double dx = waterX - wrap(x, width);
        double dy = waterY - wrap(y, height);
        if (dx > width * 0.5) dx -= width;
        else if (dx < -width * 0.5) dx += width;
        if (dy > height * 0.5) dy -= height;
        else if (dy < -height * 0.5) dy += height;
        double distanceSq = dx * dx + dy * dy;
        if (distanceSq > maxRadius * maxRadius) return false;
        out.dx = dx;
        out.dy = dy;
        out.distSq = distanceSq;
        return true;
    }

    public boolean paintWaterDisk(double x, double y, double radius) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(radius)
                || radius < 0.0) {
            return false;
        }
        double centerX = wrap(x, width);
        double centerY = wrap(y, height);
        double radiusSq = radius * radius;
        int changedCount = 0;
        double removedPlantWeight = 0.0;

        for (int index = 0; index < biomes.length; index++) {
            if (biomes[index] == BiomeType.WATER) continue;
            int col = index % cols;
            int row = index / cols;
            double cellX = col * cellSize
                    + Math.min(cellSize, width - (col * cellSize)) * 0.5;
            double cellY = row * cellSize
                    + Math.min(cellSize, height - (row * cellSize)) * 0.5;
            double dx = cellX - centerX;
            double dy = cellY - centerY;
            if (dx > width * 0.5) dx -= width;
            else if (dx < -width * 0.5) dx += width;
            if (dy > height * 0.5) dy -= height;
            else if (dy < -height * 0.5) dy += height;
            if ((dx * dx) + (dy * dy) <= radiusSq) {
                paintedWaterCells[changedCount++] = index;
                removedPlantWeight += biomes[index].getPlantSpawnWeight();
            }
        }

        if (changedCount == 0 || totalPlantWeight - removedPlantWeight <= 0.0) {
            return false;
        }

        for (int i = 0; i < changedCount; i++) {
            int waterCell = paintedWaterCells[i];
            biomes[waterCell] = BiomeType.WATER;
            int row = waterCell / cols;
            int col = waterCell % cols;
            for (int dy = -1; dy <= 1; dy++) {
                int neighborRow = wrapRow(row + dy);
                for (int dx = -1; dx <= 1; dx++) {
                    nearWater[neighborRow * cols + wrapCol(col + dx)] = true;
                }
            }
        }

        waterCellCount += changedCount;
        for (int index = 0; index < biomes.length; index++) {
            int nearest = nearestWaterCell[index];
            double nearestDistanceSq = cellDistanceSq(index, nearest);
            for (int i = 0; i < changedCount; i++) {
                int candidate = paintedWaterCells[i];
                double candidateDistanceSq = cellDistanceSq(index, candidate);
                if (candidateDistanceSq < nearestDistanceSq) {
                    nearestDistanceSq = candidateDistanceSq;
                    nearest = candidate;
                }
            }
            nearestWaterCell[index] = nearest;
        }

        double cumulativeWeight = 0.0;
        for (int index = 0; index < biomes.length; index++) {
            cumulativeWeight += biomes[index].getPlantSpawnWeight();
            plantWeightCdf[index] = cumulativeWeight;
        }
        totalPlantWeight = cumulativeWeight;
        return true;
    }

    private double cellDistanceSq(int firstCell, int secondCell) {
        int dx = Math.abs((firstCell % cols) - (secondCell % cols));
        int dy = Math.abs((firstCell / cols) - (secondCell / cols));
        dx = Math.min(dx, cols - dx);
        dy = Math.min(dy, rows - dy);
        return (double) (dx * dx) + (double) (dy * dy);
    }

    public int samplePlantCellIndex(Random random) {
        double sample = random.nextDouble(totalPlantWeight);
        int low = 0;
        int high = plantWeightCdf.length - 1;
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (sample < plantWeightCdf[mid]) high = mid;
            else low = mid + 1;
        }
        return low;
    }

    public BiomeType getBiomeAtCell(int cellIndex) { return biomes[cellIndex]; }
    public int getCols() { return cols; }
    public int getRows() { return rows; }
    public double getCellSize() { return cellSize; }
    public long getSeed() { return seed; }
    public TerrainLayout getLayout() { return layout; }
    public int getWaterCellCount() { return waterCellCount; }

    private int wrapCol(int col) {
        int mod = col % cols;
        return mod < 0 ? mod + cols : mod;
    }

    private int wrapRow(int row) {
        int mod = row % rows;
        return mod < 0 ? mod + rows : mod;
    }

    private static double wrap(double value, double size) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("As coordenadas do terreno têm de ser finitas");
        }
        double wrapped = value % size;
        return wrapped < 0.0 ? wrapped + size : wrapped;
    }
}
