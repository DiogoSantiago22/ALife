package com.diogo.engine;

import com.diogo.telemetry.ConsoleTelemetry;
import com.diogo.world.World;

public class SimulationEngine {
    private final World world;
    private final ConsoleTelemetry telemetry;

    public SimulationEngine(World world, ConsoleTelemetry telemetry) {
        this.world = world;
        this.telemetry = telemetry;
    }

    public void run(long maxTicks) {
        telemetry.report(world, true);

        long startTime = System.nanoTime();

        while (!world.getCreatures().isEmpty() && world.getTickCount() < maxTicks) {
            world.tick();
            telemetry.report(world);
        }

        long elapsedNanos = System.nanoTime() - startTime;
        double elapsedMs = elapsedNanos / 1_000_000.0;
        long executedTicks = world.getTickCount();
        double tps = elapsedNanos > 0 ? (executedTicks * 1_000_000_000.0) / elapsedNanos : 0;

        telemetry.report(world, true);

        if (world.getCreatures().isEmpty()) {
            System.out.printf("Extinção total no tick %d!%n", executedTicks);
        }
        System.out.printf("Simulação terminada em %.2f ms (%d ticks | %.0f TPS).%n", elapsedMs, executedTicks, tps);
    }
}