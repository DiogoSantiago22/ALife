package com.diogo;

import com.diogo.ui.SimulationFrame;
import com.diogo.world.World;

import javax.swing.*;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            SimulationFrame frame = new SimulationFrame(() -> {
                World world = new World(1000, 1000, 9, 1000, 25.0, 180.0, 0.35);
                world.init(800, 500, 12);
                return world;
            });
            frame.setVisible(true);
        });
    }
}