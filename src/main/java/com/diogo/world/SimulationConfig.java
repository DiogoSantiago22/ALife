package com.diogo.world;

public final class SimulationConfig {
    private final int maxPlants;
    private final int plantsPerTick;
    private final int initialHerbivores;
    private final int initialCarnivores;
    private final int initialBushes;
    private final double mutationMultiplier;
    private final boolean camouflageEnabled;
    private final TerrainLayout terrainLayout;
    private final double droughtMultiplier;
    private final TemperatureMode temperatureMode;
    private final String presetName;

    public SimulationConfig(int maxPlants, int plantsPerTick, int initialHerbivores,
                            int initialCarnivores, int initialBushes, double mutationMultiplier,
                            boolean camouflageEnabled, TerrainLayout terrainLayout,
                            double droughtMultiplier, TemperatureMode temperatureMode,
                            String presetName) {
        if (maxPlants < 0 || plantsPerTick < 0 || initialHerbivores < 0
                || initialCarnivores < 0 || initialBushes < 0) {
            throw new IllegalArgumentException("Os limites e as populações não podem ser negativos");
        }
        if (!Double.isFinite(mutationMultiplier) || mutationMultiplier < 0.0
                || !Double.isFinite(droughtMultiplier) || droughtMultiplier < 0.0) {
            throw new IllegalArgumentException("Os multiplicadores têm de ser finitos e não negativos");
        }
        if (terrainLayout == null || temperatureMode == null
                || presetName == null || presetName.isBlank()) {
            throw new IllegalArgumentException("O terreno, modo de temperatura e preset são obrigatórios");
        }
        this.maxPlants = maxPlants;
        this.plantsPerTick = plantsPerTick;
        this.initialHerbivores = initialHerbivores;
        this.initialCarnivores = initialCarnivores;
        this.initialBushes = initialBushes;
        this.mutationMultiplier = mutationMultiplier;
        this.camouflageEnabled = camouflageEnabled;
        this.terrainLayout = terrainLayout;
        this.droughtMultiplier = droughtMultiplier;
        this.temperatureMode = temperatureMode;
        this.presetName = presetName;
    }

    public static SimulationConfig defaultBalanced() {
        return new SimulationConfig(900, 9, 500, 12, 28, 1.0, true,
                TerrainLayout.NATURAL, 1.0, TemperatureMode.SEASONAL, "DEFAULT_BALANCED");
    }

    public int getMaxPlants() { return maxPlants; }
    public int getPlantsPerTick() { return plantsPerTick; }
    public int getInitialHerbivores() { return initialHerbivores; }
    public int getInitialCarnivores() { return initialCarnivores; }
    public int getInitialBushes() { return initialBushes; }
    public double getMutationMultiplier() { return mutationMultiplier; }
    public boolean isCamouflageEnabled() { return camouflageEnabled; }
    public TerrainLayout getTerrainLayout() { return terrainLayout; }
    public double getDroughtMultiplier() { return droughtMultiplier; }
    public TemperatureMode getTemperatureMode() { return temperatureMode; }
    public String getPresetName() { return presetName; }
}
