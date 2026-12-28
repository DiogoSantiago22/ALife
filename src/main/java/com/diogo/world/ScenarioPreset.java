package com.diogo.world;

import static com.diogo.world.TemperatureMode.SEASONAL;
import static com.diogo.world.TerrainLayout.NATURAL;
import static com.diogo.world.TerrainLayout.SPLIT_BIOMES;

public enum ScenarioPreset {
    DEFAULT_BALANCED("Balanced baseline",
            "Control case using the current population, growth, terrain, and seasonal climate settings.",
            config("DEFAULT_BALANCED", 1.0, true, NATURAL, 1.0, SEASONAL)),
    SPLIT_CAMOUFLAGE("Split + camouflage",
            "Compare camouflage on fertile and desert halves of the map, each with a small pond.",
            config("SPLIT_CAMOUFLAGE", 1.0, true, SPLIT_BIOMES, 1.0, SEASONAL, 0)),
    NO_CAMOUFLAGE_CONTROL("Split control (no camouflage)",
            "A/B control: the same split map as the camouflage scenario, with camouflage disabled.",
            config("NO_CAMOUFLAGE_CONTROL", 1.0, false, SPLIT_BIOMES, 1.0, SEASONAL, 0)),
    NO_MUTATION_CONTROL("No mutation",
            "Keeps inherited genomes unchanged so ecological selection can be observed alone.",
            config("NO_MUTATION_CONTROL", 0.0, true, NATURAL, 1.0, SEASONAL)),
    NO_BUSHES("No refuges",
            "Removes bushes to compare predator ambush opportunities with prey escape.",
            config("NO_BUSHES", 1.0, true, NATURAL, 1.0, SEASONAL, 0)),
    SEVERE_DROUGHT("Severe drought",
            "Makes drought weather more frequent and intensifies its plant-growth and thirst effects.",
            config("SEVERE_DROUGHT", 1.0, true, NATURAL, 2.5, SEASONAL)),
    PERPETUAL_WINTER("Perpetual winter",
            "Maintains winter conditions to demonstrate selection on body size and Bergmann's rule.",
            config("PERPETUAL_WINTER", 1.0, true, NATURAL, 1.0,
                    TemperatureMode.PERPETUAL_WINTER));

    private final String shortName;
    private final String description;
    private final SimulationConfig config;

    ScenarioPreset(String shortName, String description, SimulationConfig config) {
        this.shortName = shortName;
        this.description = description;
        this.config = config;
    }

    private static SimulationConfig config(String presetName, double mutationMultiplier, boolean camouflageEnabled,
                                           TerrainLayout terrainLayout,
                                           double droughtMultiplier,
                                           TemperatureMode temperatureMode) {
        return config(presetName, mutationMultiplier, camouflageEnabled, terrainLayout, droughtMultiplier,
                temperatureMode, 28);
    }

    private static SimulationConfig config(String presetName, double mutationMultiplier, boolean camouflageEnabled,
                                           TerrainLayout terrainLayout,
                                           double droughtMultiplier,
                                           TemperatureMode temperatureMode,
                                           int initialBushes) {
        return new SimulationConfig(900, 9, 500, 12, initialBushes, mutationMultiplier,
                camouflageEnabled, terrainLayout, droughtMultiplier, temperatureMode, presetName);
    }

    public String getShortName() { return shortName; }
    public String getDescription() { return description; }
    public SimulationConfig getConfig() { return config; }
}
