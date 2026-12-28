package com.diogo.ui;

public enum MapTool {
    INSPECT("INSPECT"),
    PLANT("PLANT"),
    HERBIVORE("HERBIVORE"),
    CARNIVORE("CARNIVORE"),
    BUSH("BUSH"),
    WATER("WATER");

    private final String label;

    MapTool(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
