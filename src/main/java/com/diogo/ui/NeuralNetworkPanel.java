package com.diogo.ui;

import com.diogo.entity.Creature;
import com.diogo.entity.Diet;
import com.diogo.genetics.NeuralNetwork;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

public final class NeuralNetworkPanel extends JPanel {
    private static final String[] HERBIVORE_INPUT_LABELS = {
            "Plant distance", "Plant forward", "Plant lateral",
            "Predator distance", "Predator forward", "Predator lateral",
            "Flock separation", "Flock forward", "Flock lateral",
            "Water distance", "Water forward", "Water lateral",
            "Bush distance", "Bush forward", "Bush lateral",
            "Energy", "Stomach", "Hydration", "Hidden",
            "Temperature", "Moisture", "Stamina", "Maturity", "Light", "Bias"
    };
    private static final String[] CARNIVORE_INPUT_LABELS = {
            "Prey distance", "Prey forward", "Prey lateral",
            "Flock separation", "Flock forward", "Flock lateral",
            "Water distance", "Water forward", "Water lateral",
            "Bush distance", "Bush forward", "Bush lateral",
            "Energy", "Stomach", "Hydration", "Hidden",
            "Temperature", "Moisture", "Stamina", "Maturity", "Light", "Bias"
    };
    private static final String[] OUTPUT_LABELS = {"Turn", "Throttle"};
    private static final String[] HIDDEN_SHORT_LABELS = {
            "H1", "H2", "H3", "H4", "H5", "H6",
            "H7", "H8", "H9", "H10", "H11", "H12"
    };
    private static final String[] HIDDEN_LABELS = {
            "Hidden neuron 1", "Hidden neuron 2", "Hidden neuron 3", "Hidden neuron 4",
            "Hidden neuron 5", "Hidden neuron 6", "Hidden neuron 7", "Hidden neuron 8",
            "Hidden neuron 9", "Hidden neuron 10", "Hidden neuron 11", "Hidden neuron 12"
    };
    private static final Color BG = new Color(20, 24, 30);
    private static final Color TEXT = new Color(218, 226, 236);
    private static final Color MUTED = new Color(132, 145, 160);
    private static final Color NODE_OUTLINE = new Color(12, 16, 21);
    private static final Color[] EDGE_COLORS = new Color[16];
    private static final Color[] DIM_EDGE_COLORS = new Color[16];
    private static final Color[] ACTIVATION_COLORS = new Color[8];
    private static final BasicStroke[] EDGE_STROKES = new BasicStroke[8];
    private static final Font COMPACT_FONT = new Font(Font.MONOSPACED, Font.PLAIN, 8);
    private static final Font LARGE_FONT = new Font(Font.MONOSPACED, Font.PLAIN, 10);
    private static final Font HEADER_FONT = new Font(Font.MONOSPACED, Font.BOLD, 9);

    static {
        for (int level = 0; level < 8; level++) {
            int alpha = 24 + level * 30;
            int dimAlpha = 8 + level * 4;
            EDGE_COLORS[level] = new Color(55, 220, 173, alpha);
            EDGE_COLORS[level + 8] = new Color(255, 111, 82, alpha);
            DIM_EDGE_COLORS[level] = new Color(55, 220, 173, dimAlpha);
            DIM_EDGE_COLORS[level + 8] = new Color(255, 111, 82, dimAlpha);
            ACTIVATION_COLORS[level] = new Color(
                    35 + level * 17, 74 + level * 20, 91 + level * 22);
            EDGE_STROKES[level] = new BasicStroke(0.55f + level * 0.28f);
        }
    }

    private final boolean largeMode;
    private final int[] inputY = new int[25];
    private final int[] hiddenY = new int[12];
    private final char[] numberBuffer = new char[12];
    private Creature creature;
    private Runnable openLargeAction;
    private int hoverLayer = -1;
    private int hoverIndex = -1;
    private String hoverText;

    public NeuralNetworkPanel() {
        this(false);
    }

    public NeuralNetworkPanel(boolean largeMode) {
        this.largeMode = largeMode;
        setOpaque(true);
        setBackground(BG);
        setPreferredSize(largeMode ? new Dimension(900, 560) : new Dimension(300, 195));
        setMinimumSize(largeMode ? new Dimension(700, 440) : new Dimension(260, 175));
        addMouseMotionListener(new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                updateHover(e.getX(), e.getY());
            }
        });
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseExited(MouseEvent e) {
                clearHover();
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (!largeMode && e.getClickCount() >= 2 && openLargeAction != null) {
                    openLargeAction.run();
                }
            }
        });
    }

    public void setOpenLargeAction(Runnable openLargeAction) {
        this.openLargeAction = openLargeAction;
    }

    public void setCreature(Creature creature) {
        this.creature = creature != null && creature.isAlive() ? creature : null;
        if (this.creature == null) {
            clearHover();
        } else if (hoverLayer >= 0) {
            updateHoverText();
        }
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g2 = (Graphics2D) graphics;
        Color oldColor = g2.getColor();
        Font oldFont = g2.getFont();
        Stroke oldStroke = g2.getStroke();

        Creature current = creature;
        if (current == null || !current.isAlive()) {
            g2.setFont(COMPACT_FONT);
            g2.setColor(MUTED);
            g2.drawString("Select a living creature", 10, Math.max(24, getHeight() / 2));
            restoreGraphics(g2, oldColor, oldFont, oldStroke);
            return;
        }

        NeuralNetwork brain = current.getGenome().getBrain();
        int inputCount = brain.getInputSize();
        int hiddenCount = brain.getHiddenSize();
        int outputCount = brain.getOutputSize();
        int top = largeMode ? 48 : 34;
        int bottom = Math.max(top + 1, getHeight() - (largeMode ? 40 : 22));
        int inputX = largeMode ? Math.max(205, getWidth() / 4) : 28;
        int hiddenX = largeMode ? getWidth() * 62 / 100 : getWidth() / 2;
        int outputX = largeMode ? getWidth() - 170 : getWidth() - 82;
        int outputLabelX = outputX + (largeMode ? 14 : 8);
        int hiddenBiasY = largeMode ? bottom + 10 : bottom - 13;
        fillNodePositions(inputY, inputCount, top, bottom);
        fillNodePositions(hiddenY, hiddenCount, top, bottom);

        g2.setFont(largeMode ? LARGE_FONT : COMPACT_FONT);
        g2.setColor(TEXT);
        drawHeaders(g2, inputX, hiddenX, outputX);
        int previousStroke = -1;
        for (int h = 0; h < hiddenCount; h++) {
            double hiddenActivation = brain.getHiddenActivation(h);
            for (int i = 0; i < inputCount; i++) {
                double weight = brain.getWeightIH(h, i);
                int strength = strengthLevel(weight, brain.getInputActivation(i), hiddenActivation);
                boolean highlighted = (hoverLayer == 0 && hoverIndex == i)
                        || (hoverLayer == 1 && hoverIndex == h);
                g2.setColor(edgeColor(weight, strength, highlighted));
                if (strength != previousStroke) {
                    g2.setStroke(EDGE_STROKES[strength]);
                    previousStroke = strength;
                }
                g2.drawLine(inputX + 4, inputY[i], hiddenX - 5, hiddenY[h]);
            }
        }

        for (int o = 0; o < outputCount; o++) {
            int outY = outputY(o, outputCount, top, bottom);
            double outputActivation = brain.getOutputActivation(o);
            for (int h = 0; h < hiddenCount; h++) {
                double weight = brain.getWeightHO(o, h);
                int strength = strengthLevel(weight, brain.getHiddenActivation(h), outputActivation);
                boolean highlighted = (hoverLayer == 1 && hoverIndex == h)
                        || (hoverLayer == 2 && hoverIndex == o);
                g2.setColor(edgeColor(weight, strength, highlighted));
                if (strength != previousStroke) {
                    g2.setStroke(EDGE_STROKES[strength]);
                    previousStroke = strength;
                }
                g2.drawLine(hiddenX + 5, hiddenY[h], outputX - 6, outY);
            }
            double biasWeight = brain.getWeightHO(o, hiddenCount);
            int biasStrength = strengthLevel(biasWeight, 1.0, outputActivation);
            boolean biasHighlighted = hoverLayer == 2 && hoverIndex == o;
            g2.setColor(edgeColor(biasWeight, biasStrength, biasHighlighted));
            if (biasStrength != previousStroke) {
                g2.setStroke(EDGE_STROKES[biasStrength]);
                previousStroke = biasStrength;
            }
            g2.drawLine(hiddenX + 8, hiddenBiasY, outputX - 6, outY);
        }

        String[] labels = current.getDiet() == Diet.HERBIVORE
                ? HERBIVORE_INPUT_LABELS : CARNIVORE_INPUT_LABELS;
        for (int i = 0; i < inputCount; i++) {
            if (largeMode) {
                g2.setColor(TEXT);
                g2.drawString(labels[Math.min(i, labels.length - 1)], 8, inputY[i] + 4);
                drawValue(g2, brain.getInputActivation(i), inputX - 48, inputY[i] + 4);
            }
            drawNode(g2, inputX, inputY[i], largeMode ? 5 : 2,
                    activationLevel(brain.getInputActivation(i)));
        }
        for (int h = 0; h < hiddenCount; h++) {
            drawNode(g2, hiddenX, hiddenY[h], largeMode ? 6 : 3,
                    activationLevel(brain.getHiddenActivation(h)));
            if (largeMode) {
                g2.setColor(TEXT);
                g2.drawString(HIDDEN_SHORT_LABELS[Math.min(h, HIDDEN_SHORT_LABELS.length - 1)],
                        hiddenX + 12, hiddenY[h] - 2);
                drawValue(g2, brain.getHiddenActivation(h), hiddenX + 12, hiddenY[h] + 12);
            }
        }
        if (largeMode) {
            drawNode(g2, hiddenX + 8, hiddenBiasY, 4, 7);
            g2.setColor(TEXT);
            g2.drawString("Bias", hiddenX + 16, hiddenBiasY + 3);
        } else {
            drawNode(g2, hiddenX + 8, hiddenBiasY, 2, 7);
        }
        for (int o = 0; o < outputCount; o++) {
            int y = outputY(o, outputCount, top, bottom);
            drawNode(g2, outputX, y, largeMode ? 7 : 4,
                    activationLevel(brain.getOutputActivation(o)));
            g2.setColor(TEXT);
            g2.drawString(OUTPUT_LABELS[Math.min(o, OUTPUT_LABELS.length - 1)],
                    outputLabelX, y - 2);
            if (largeMode) {
                drawValue(g2, brain.getOutputActivation(o), outputLabelX, y + 13);
            } else {
                drawValue(g2, brain.getOutputActivation(o), outputLabelX, y + 10);
            }
        }

        g2.setColor(TEXT);
        g2.drawString("Verde + | Vermelho - | Brilho = ativação", 8, getHeight() - 5);
        if (largeMode && hoverText != null) {
            g2.setColor(TEXT);
            g2.drawString(hoverText, 8, getHeight() - 20);
        }
        restoreGraphics(g2, oldColor, oldFont, oldStroke);
    }

    private void drawHeaders(Graphics2D g2, int inputX, int hiddenX, int outputX) {
        g2.setFont(HEADER_FONT);
        g2.setColor(TEXT);
        if (largeMode) {
            g2.drawString("INPUTS", 8, 24);
            g2.drawString("HIDDEN", hiddenX - 22, 24);
            g2.drawString("OUTPUTS", outputX - 24, 24);
        } else {
            g2.drawString("IN", inputX - 7, 15);
            g2.drawString("HIDDEN", hiddenX - 18, 15);
            g2.drawString("OUT", outputX - 9, 15);
        }
        g2.setFont(largeMode ? LARGE_FONT : COMPACT_FONT);
    }

    private Color edgeColor(double weight, int strength, boolean highlighted) {
        int index = (weight < 0.0 ? 8 : 0) + strength;
        if (hoverLayer >= 0 && !highlighted) {
            return DIM_EDGE_COLORS[index];
        }
        return EDGE_COLORS[index];
    }

    private void updateHover(int x, int y) {
        Creature current = creature;
        if (!largeMode || current == null || !current.isAlive()) {
            clearHover();
            return;
        }
        NeuralNetwork brain = current.getGenome().getBrain();
        int top = 48;
        int bottom = Math.max(top + 1, getHeight() - 40);
        int inputX = Math.max(205, getWidth() / 4);
        int hiddenX = getWidth() * 62 / 100;
        int outputX = getWidth() - 170;
        fillNodePositions(inputY, brain.getInputSize(), top, bottom);
        fillNodePositions(hiddenY, brain.getHiddenSize(), top, bottom);

        int nextLayer = -1;
        int nextIndex = -1;
        int bestDistance = 100;
        int inputLimit = brain.getInputSize();
        for (int i = 0; i < inputLimit; i++) {
            int dx = x - inputX;
            int dy = y - inputY[i];
            int distance = dx * dx + dy * dy;
            if (distance <= 100 && distance < bestDistance) {
                bestDistance = distance;
                nextLayer = 0;
                nextIndex = i;
            }
        }
        for (int h = 0; h < brain.getHiddenSize(); h++) {
            int dx = x - hiddenX;
            int dy = y - hiddenY[h];
            int distance = dx * dx + dy * dy;
            if (distance <= 100 && distance < bestDistance) {
                bestDistance = distance;
                nextLayer = 1;
                nextIndex = h;
            }
        }
        for (int o = 0; o < brain.getOutputSize(); o++) {
            int dx = x - outputX;
            int dy = y - outputY(o, brain.getOutputSize(), top, bottom);
            int distance = dx * dx + dy * dy;
            if (distance <= 100 && distance < bestDistance) {
                bestDistance = distance;
                nextLayer = 2;
                nextIndex = o;
            }
        }
        if (nextLayer != hoverLayer || nextIndex != hoverIndex) {
            hoverLayer = nextLayer;
            hoverIndex = nextIndex;
            updateHoverText();
            repaint();
        }
    }

    private void updateHoverText() {
        if (creature == null || hoverLayer < 0 || hoverIndex < 0) {
            hoverText = null;
            setToolTipText(null);
            return;
        }
        NeuralNetwork brain = creature.getGenome().getBrain();
        String label;
        double value;
        if (hoverLayer == 0) {
            String[] labels = creature.getDiet() == Diet.HERBIVORE
                    ? HERBIVORE_INPUT_LABELS : CARNIVORE_INPUT_LABELS;
            label = labels[Math.min(hoverIndex, labels.length - 1)];
            value = brain.getInputActivation(hoverIndex);
            hoverText = "Input: " + label + " = " + Double.toString(value);
        } else if (hoverLayer == 1) {
            label = HIDDEN_LABELS[Math.min(hoverIndex, HIDDEN_LABELS.length - 1)];
            value = brain.getHiddenActivation(hoverIndex);
            hoverText = label + " = " + Double.toString(value);
        } else {
            label = OUTPUT_LABELS[Math.min(hoverIndex, OUTPUT_LABELS.length - 1)];
            value = brain.getOutputActivation(hoverIndex);
            hoverText = "Output: " + label + " = " + Double.toString(value);
        }
        setToolTipText(hoverText);
    }

    private void clearHover() {
        if (hoverLayer != -1 || hoverIndex != -1 || hoverText != null) {
            hoverLayer = -1;
            hoverIndex = -1;
            hoverText = null;
            setToolTipText(null);
            repaint();
        }
    }

    private void drawValue(Graphics2D g2, double value, int x, int y) {
        if (!Double.isFinite(value)) {
            g2.setColor(TEXT);
            g2.drawString("n/a", x, y);
            return;
        }
        long scaled = Math.round(Math.clamp(value, -9999.99, 9999.99) * 100.0);
        boolean negative = scaled < 0;
        long magnitude = Math.abs(scaled);
        int position = numberBuffer.length;
        numberBuffer[--position] = (char) ('0' + magnitude % 10);
        magnitude /= 10;
        numberBuffer[--position] = (char) ('0' + magnitude % 10);
        magnitude /= 10;
        numberBuffer[--position] = '.';
        do {
            numberBuffer[--position] = (char) ('0' + magnitude % 10);
            magnitude /= 10;
        } while (magnitude > 0 && position > 1);
        if (negative) {
            numberBuffer[--position] = '-';
        }
        g2.setColor(TEXT);
        g2.drawChars(numberBuffer, position, numberBuffer.length - position, x, y);
    }

    private static void fillNodePositions(int[] positions, int count, int top, int bottom) {
        if (count <= 1) {
            if (count == 1) positions[0] = (top + bottom) / 2;
            return;
        }
        double step = (double) (bottom - top) / (count - 1);
        for (int i = 0; i < count; i++) {
            positions[i] = top + (int) Math.round(i * step);
        }
    }

    private static int outputY(int index, int count, int top, int bottom) {
        return count <= 1 ? (top + bottom) / 2
                : top + (int) Math.round(index * (double) (bottom - top) / (count - 1));
    }

    private static int strengthLevel(double weight, double sourceActivation, double targetActivation) {
        double strength = Math.min(1.0, Math.abs(weight) / 5.0)
                * (0.25 + 0.75 * Math.max(Math.abs(sourceActivation), Math.abs(targetActivation)));
        return Math.min(7, (int) (strength * 8.0));
    }

    private static int activationLevel(double activation) {
        return Math.min(7, (int) (Math.abs(activation) * 8.0));
    }

    private static void drawNode(Graphics2D g2, int x, int y, int radius, int level) {
        g2.setColor(ACTIVATION_COLORS[level]);
        g2.fillOval(x - radius, y - radius, radius * 2, radius * 2);
        g2.setColor(NODE_OUTLINE);
        g2.drawOval(x - radius, y - radius, radius * 2, radius * 2);
    }

    private static void restoreGraphics(Graphics2D g2, Color color, Font font, Stroke stroke) {
        g2.setColor(color);
        g2.setFont(font);
        g2.setStroke(stroke);
    }
}
