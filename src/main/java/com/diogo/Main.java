package com.diogo;

import com.diogo.ui.SimulationFrame;
import com.diogo.world.World;

import javax.swing.*;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            SimulationFrame frame = new SimulationFrame(() -> {
                World world = new World(1000, 1000, 6, 900, 25.0, 250.0, 0.55);
                world.init(600, 250, 18);
                return world;
            });
            frame.setVisible(true);
        });
    }
}