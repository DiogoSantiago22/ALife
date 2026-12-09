package com.diogo;

import com.diogo.engine.SimulationEngine;
import com.diogo.telemetry.ConsoleTelemetry;
import com.diogo.world.World;

public class Main {
    public static void main(String[] args) {
        World world = new World(1000, 1000, 6, 900, 25.0, 250.0, 0.55);
        world.init(600, 250, 12);

        ConsoleTelemetry telemetry = new ConsoleTelemetry();
        SimulationEngine engine = new SimulationEngine(world, telemetry);

        engine.run(20000);
    }
}