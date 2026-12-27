package com.diogo.ui;

import com.diogo.entity.Creature;
import com.diogo.entity.Diet;
import com.diogo.entity.Plant;
import com.diogo.world.Season;
import com.diogo.world.World;
import com.diogo.world.WeatherState;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.function.Supplier;

public class SimulationFrame extends JFrame {
    private static final Color BG_MAIN = new Color(18, 20, 23);
    private static final Color BG_PANEL = new Color(25, 28, 33);
    private static final Color BORDER_COLOR = new Color(42, 47, 56);
    private static final Color TEXT_PRIMARY = new Color(226, 232, 240);
    private static final Color TEXT_MUTED = new Color(139, 148, 158);
    private static final Color ACCENT_BLUE = new Color(56, 189, 248);
    private static final Color ACCENT_RED = new Color(248, 113, 113);
    private static final Color ACCENT_GREEN = new Color(74, 222, 128);
    private static final Color CLIMATE_SUMMER = new Color(251, 191, 36);
    private static final Color CLIMATE_AUTUMN = new Color(217, 119, 6);
    private static final Color CLIMATE_WINTER = new Color(125, 211, 252);

    private final Supplier<World> worldFactory;
    private World world;
    private final WorldCanvas canvas;
    private final SimulationHistory history;
    private final PopulationChartPanel chartPanel;

    private boolean paused = false;
    private int ticksPerFrame = 2;
    private double measuredTps = 0.0;
    private double measuredFps = 60.0;
    private long lastFrameNanos = System.nanoTime();

    // Labels de telemetria
    private JLabel headerTickLabel;
    private JLabel headerTpsLabel;
    private JLabel headerFpsLabel;
    private JLabel headerClimateLabel;

    private JLabel plantsStatLabel;
    private JLabel herbivoresStatLabel;
    private JLabel carnivoresStatLabel;
    private JLabel totalEnergyLabel;
    private JLabel inspectorLabel;
    private JButton playPauseButton;

    public SimulationFrame(Supplier<World> worldFactory) {
        this.worldFactory = worldFactory;
        this.world = worldFactory.get();
        this.history = new SimulationHistory(280);
        this.canvas = new WorldCanvas(world);
        this.chartPanel = new PopulationChartPanel(history);

        recordSample();
        initWindow();
        startLoop();
    }

    private void initWindow() {
        setTitle("ALife // Ecosystem Observatory");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1340, 960);
        setMinimumSize(new Dimension(1080, 760));
        setLocationRelativeTo(null);
        getContentPane().setBackground(BG_MAIN);
        setLayout(new BorderLayout());

        add(buildTopBar(), BorderLayout.NORTH);
        add(canvas, BorderLayout.CENTER);
        add(buildSidebar(), BorderLayout.EAST);

        canvas.setOnSelectionChanged(this::updateInspector);
        refreshTelemetry();

        // Atalho Barra de Espaço para Play/Pause
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e -> {
            if (e.getID() == KeyEvent.KEY_PRESSED && e.getKeyCode() == KeyEvent.VK_SPACE) {
                togglePause();
                return true;
            }
            return false;
        });
    }

    private JPanel buildTopBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(BG_PANEL);
        bar.setBorder(BorderFactory.createCompoundBorder(
                new MatteBorder(0, 0, 1, 0, BORDER_COLOR),
                new EmptyBorder(10, 18, 10, 18)
        ));

        JLabel title = new JLabel("ALIFE // ECOSYSTEM SIMULATION");
        title.setForeground(TEXT_PRIMARY);
        title.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));

        JPanel metrics = new JPanel(new FlowLayout(FlowLayout.RIGHT, 20, 0));
        metrics.setOpaque(false);

        headerTickLabel = createMonoLabel("TICK: 0", TEXT_PRIMARY, 13);
        headerTpsLabel = createMonoLabel("SIM: 0 TPS", ACCENT_GREEN, 13);
        headerClimateLabel = createMonoLabel("Y1 SPRING // CLEAR", ACCENT_GREEN, 13);
        headerFpsLabel = createMonoLabel("UI: 60 FPS", TEXT_MUTED, 13);

        metrics.add(headerTickLabel);
        metrics.add(headerTpsLabel);
        metrics.add(headerClimateLabel);
        metrics.add(headerFpsLabel);

        bar.add(title, BorderLayout.WEST);
        bar.add(metrics, BorderLayout.EAST);
        return bar;
    }

    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel();
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBackground(BG_PANEL);
        sidebar.setPreferredSize(new Dimension(340, 0));
        sidebar.setBorder(BorderFactory.createCompoundBorder(
                new MatteBorder(0, 1, 0, 0, BORDER_COLOR),
                new EmptyBorder(16, 16, 16, 16)
        ));

        // 1. Controlos de Execução
        sidebar.add(createSectionTitle("EXECUTION CONTROLS"));
        sidebar.add(Box.createVerticalStrut(8));

        JPanel btnRow = new JPanel(new GridLayout(1, 3, 6, 0));
        btnRow.setOpaque(false);
        btnRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        btnRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        playPauseButton = createActionButton("PAUSE");
        playPauseButton.addActionListener(e -> togglePause());

        JButton stepButton = createActionButton("STEP +1");
        stepButton.addActionListener(e -> stepOnce());

        JButton resetButton = createActionButton("RESET");
        resetButton.addActionListener(e -> resetSimulation());

        btnRow.add(playPauseButton);
        btnRow.add(stepButton);
        btnRow.add(resetButton);
        sidebar.add(btnRow);
        sidebar.add(Box.createVerticalStrut(12));

        JLabel speedLabel = createMonoLabel("SPEED: 2 TICKS / FRAME", TEXT_MUTED, 11);
        speedLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        sidebar.add(speedLabel);

        JSlider speedSlider = new JSlider(1, 40, ticksPerFrame);
        speedSlider.setBackground(BG_PANEL);
        speedSlider.setFocusable(false);
        speedSlider.setAlignmentX(Component.LEFT_ALIGNMENT);
        speedSlider.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
        speedSlider.addChangeListener(e -> {
            ticksPerFrame = speedSlider.getValue();
            speedLabel.setText("SPEED: " + ticksPerFrame + " TICKS / FRAME");
        });
        sidebar.add(speedSlider);
        sidebar.add(createDivider());

        // 2. Telemetria em Tempo Real
        sidebar.add(createSectionTitle("TROPHIC TELEMETRY"));
        sidebar.add(Box.createVerticalStrut(10));

        plantsStatLabel = createMonoLabel("", ACCENT_GREEN, 12);
        herbivoresStatLabel = createMonoLabel("", ACCENT_BLUE, 12);
        carnivoresStatLabel = createMonoLabel("", ACCENT_RED, 12);
        totalEnergyLabel = createMonoLabel("", TEXT_MUTED, 12);

        sidebar.add(plantsStatLabel);
        sidebar.add(Box.createVerticalStrut(6));
        sidebar.add(herbivoresStatLabel);
        sidebar.add(Box.createVerticalStrut(6));
        sidebar.add(carnivoresStatLabel);
        sidebar.add(Box.createVerticalStrut(8));
        sidebar.add(totalEnergyLabel);
        sidebar.add(createDivider());

        // 3. Gráfico Histórico Lotka-Volterra
        sidebar.add(createSectionTitle("POPULATION DYNAMICS (CARN. x5)"));
        sidebar.add(Box.createVerticalStrut(8));

        chartPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        chartPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 155));
        chartPanel.setPreferredSize(new Dimension(300, 155));
        sidebar.add(chartPanel);
        sidebar.add(createDivider());

        // 4. Sobreposições Visuais
        sidebar.add(createSectionTitle("VIEWPORT OVERLAYS"));
        sidebar.add(Box.createVerticalStrut(8));

        JCheckBox gridCheck = createCheckBox(
                String.format("Spatial Hash Grid (%dx%d)", world.getGridCols(), world.getGridRows()), true);
        gridCheck.addActionListener(e -> canvas.setShowGrid(gridCheck.isSelected()));

        JCheckBox terrainCheck = createCheckBox("Terrain Biomes", true);
        terrainCheck.addActionListener(e -> canvas.setShowTerrain(terrainCheck.isSelected()));

        JCheckBox bushesCheck = createCheckBox("Stealth Bushes", true);
        bushesCheck.addActionListener(e -> canvas.setShowBushes(bushesCheck.isSelected()));

        JCheckBox climateCheck = createCheckBox("Climate Overlay", true);
        climateCheck.addActionListener(e -> canvas.setShowClimateOverlay(climateCheck.isSelected()));

        JCheckBox conesCheck = createCheckBox("All Vision Cones", false);
        conesCheck.addActionListener(e -> canvas.setShowAllVisionCones(conesCheck.isSelected()));

        sidebar.add(gridCheck);
        sidebar.add(Box.createVerticalStrut(4));
        sidebar.add(terrainCheck);
        sidebar.add(Box.createVerticalStrut(4));
        sidebar.add(bushesCheck);
        sidebar.add(Box.createVerticalStrut(4));
        sidebar.add(climateCheck);
        sidebar.add(Box.createVerticalStrut(4));
        sidebar.add(conesCheck);
        sidebar.add(createDivider());

        // 5. Inspetor de Agente Individual
        sidebar.add(createSectionTitle("AGENT INSPECTOR"));
        sidebar.add(Box.createVerticalStrut(8));

        inspectorLabel = new JLabel("<html><span style='color:#8B949E'>Click any creature on the map<br>to inspect vision & metrics.</span></html>");
        inspectorLabel.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        inspectorLabel.setForeground(TEXT_PRIMARY);
        inspectorLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        sidebar.add(inspectorLabel);

        sidebar.add(Box.createVerticalGlue());
        return sidebar;
    }

    private void startLoop() {
        Timer timer = new Timer(16, e -> {
            long now = System.nanoTime();
            double frameSec = (now - lastFrameNanos) / 1_000_000_000.0;
            lastFrameNanos = now;
            if (frameSec > 0) {
                measuredFps = measuredFps * 0.9 + (1.0 / frameSec) * 0.1;
            }

            if (!paused && !world.getCreatures().isEmpty()) {
                long simStart = System.nanoTime();
                int executed = 0;

                for (int i = 0; i < ticksPerFrame; i++) {
                    if (world.getCreatures().isEmpty()) break;
                    world.tick();
                    executed++;

                    if (world.getTickCount() % 10 == 0) {
                        recordSample();
                    }
                    // Orçamento de 12ms por frame para manter a UI sempre fluida
                    if (System.nanoTime() - simStart > 12_000_000L) {
                        break;
                    }
                }

                long simElapsed = System.nanoTime() - simStart;
                if (executed > 0 && simElapsed > 0) {
                    double instantTps = (executed * 1_000_000_000.0) / simElapsed;
                    measuredTps = (measuredTps == 0) ? instantTps : (measuredTps * 0.8 + instantTps * 0.2);
                }
            } else {
                measuredTps = 0.0;
            }

            refreshTelemetry();
            canvas.repaint();
            chartPanel.repaint();
        });
        timer.start();
    }

    private void togglePause() {
        paused = !paused;
        playPauseButton.setText(paused ? "PLAY" : "PAUSE");
    }

    private void stepOnce() {
        if (!paused) {
            togglePause();
        }
        if (!world.getCreatures().isEmpty()) {
            world.tick();
            if (world.getTickCount() % 10 == 0) {
                recordSample();
            }
            refreshTelemetry();
            canvas.repaint();
            chartPanel.repaint();
        }
    }

    private void resetSimulation() {
        this.world = worldFactory.get();
        this.history.clear();
        recordSample();
        canvas.setWorld(world);
        refreshTelemetry();
        chartPanel.repaint();
    }

    private void recordSample() {
        int hCount = 0;
        int cCount = 0;
        List<Creature> creatures = world.getCreatures();
        for (int i = 0; i < creatures.size(); i++) {
            Creature c = creatures.get(i);
            if (!c.isAlive()) continue;
            if (c.getDiet() == Diet.HERBIVORE) hCount++;
            else if (c.getDiet() == Diet.CARNIVORE) cCount++;
        }
        history.record(world.getPlants().size(), hCount, cCount);
    }

    private void refreshTelemetry() {
        int nPlants = world.getPlants().size();
        int nHerb = 0;
        int nCarn = 0;
        double hSpeedSum = 0, hEnergySum = 0;
        double cSpeedSum = 0, cEnergySum = 0;
        double totalEnergy = 0;

        List<Plant> plants = world.getPlants();
        for (int i = 0; i < plants.size(); i++) {
            totalEnergy += plants.get(i).getEnergy();
        }

        List<Creature> creatures = world.getCreatures();
        for (int i = 0; i < creatures.size(); i++) {
            Creature c = creatures.get(i);
            if (!c.isAlive()) continue;
            totalEnergy += c.getEnergy() + c.getStomachEnergy();
            if (c.getDiet() == Diet.HERBIVORE) {
                nHerb++;
                hSpeedSum += c.getBaseSpeed();
                hEnergySum += c.getEnergy();
            } else {
                nCarn++;
                cSpeedSum += c.getBaseSpeed();
                cEnergySum += c.getEnergy();
            }
        }

        headerTickLabel.setText(String.format("TICK: %d", world.getTickCount()));
        headerTpsLabel.setText(String.format("SIM: %.0f TPS", measuredTps));
        headerFpsLabel.setText(String.format("UI: %.0f FPS", measuredFps));
        var climate = world.getClimate();
        headerClimateLabel.setText(String.format("Y%d %s // %s",
                climate.getYear(), climate.getCurrentSeason(), climate.getCurrentWeather()));
        headerClimateLabel.setForeground(switch (climate.getCurrentSeason()) {
            case SPRING -> ACCENT_GREEN;
            case SUMMER -> CLIMATE_SUMMER;
            case AUTUMN -> CLIMATE_AUTUMN;
            case WINTER -> CLIMATE_WINTER;
        });

        plantsStatLabel.setText(String.format("PLANTS     : %4d", nPlants));
        herbivoresStatLabel.setText(String.format("HERBIVORES : %4d (v=%.2f | E=%.0f)",
                nHerb, nHerb > 0 ? hSpeedSum / nHerb : 0.0, nHerb > 0 ? hEnergySum / nHerb : 0.0));
        carnivoresStatLabel.setText(String.format("CARNIVORES : %4d (v=%.2f | E=%.0f)",
                nCarn, nCarn > 0 ? cSpeedSum / nCarn : 0.0, nCarn > 0 ? cEnergySum / nCarn : 0.0));
        totalEnergyLabel.setText(String.format("SYS ENERGY : %.0f", totalEnergy));

        updateInspector(canvas.getSelectedCreature());
    }

    private void updateInspector(Creature c) {
        if (c == null) {
            inspectorLabel.setText("<html><span style='color:#8B949E'>Click any creature on the map<br>to inspect vision & metrics.</span></html>");
            return;
        }
        String status = c.isAlive() ? "<span style='color:#4ADE80'>ALIVE</span>" : "<span style='color:#F87171'>DECEASED</span>";
        String waterStatus = world.getTerrain().isNearWater(c.getX(), c.getY()) ? "NEAR" : "FAR";
        String stealthStatus = c.isHidden() ? "HIDDEN" : "VISIBLE";
        double displayEnergy = Math.max(0.0, c.getEnergy());
        inspectorLabel.setText(String.format(
                "<html>ID #%d [%s] %s<br>Energy  : %.1f<br>Stomach : %.1f / %.0f (%.0f%%)<br>Hydration: %.1f / %.0f (%.0f%%)<br>Biome   : %s<br>Water   : %s<br>Stealth : %s<br>Speed   : %.2f<br>Age     : %d ticks<br>Vision  : %.0fpx / %.0f°<br>Pos     : (%.0f, %.0f)</html>",
                c.getId(),
                c.getDiet().name(),
                status,
                displayEnergy,
                c.getStomachEnergy(),
                c.getMaxStomachCapacity(),
                c.getStomachRatio() * 100.0,
                c.getHydration(),
                c.getMaxHydration(),
                c.getHydrationRatio() * 100.0,
                world.getBiomeAt(c.getX(), c.getY()).name(),
                waterStatus,
                stealthStatus,
                c.getBaseSpeed(),
                c.getAge(),
                c.getFrontRadius(),
                Math.toDegrees(c.getFrontHalfAngle() * 2.0),
                c.getX(),
                c.getY()
        ));
    }

    private JLabel createSectionTitle(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(TEXT_MUTED);
        label.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    private JLabel createMonoLabel(String text, Color color, int size) {
        JLabel label = new JLabel(text);
        label.setForeground(color);
        label.setFont(new Font(Font.MONOSPACED, Font.PLAIN, size));
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    private JButton createActionButton(String text) {
        JButton btn = new JButton(text);
        btn.setFont(new Font(Font.MONOSPACED, Font.BOLD, 11));
        btn.setForeground(TEXT_PRIMARY);
        btn.setBackground(new Color(35, 40, 48));
        btn.setFocusPainted(false);
        btn.setBorder(BorderFactory.createLineBorder(BORDER_COLOR));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private JCheckBox createCheckBox(String text, boolean selected) {
        JCheckBox cb = new JCheckBox(text, selected);
        cb.setForeground(TEXT_PRIMARY);
        cb.setBackground(BG_PANEL);
        cb.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        cb.setFocusPainted(false);
        cb.setAlignmentX(Component.LEFT_ALIGNMENT);
        return cb;
    }

    private Component createDivider() {
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.setBorder(new EmptyBorder(12, 0, 12, 0));
        wrapper.setMaximumSize(new Dimension(Integer.MAX_VALUE, 25));
        wrapper.setAlignmentX(Component.LEFT_ALIGNMENT);

        JSeparator sep = new JSeparator();
        sep.setForeground(BORDER_COLOR);
        sep.setBackground(BORDER_COLOR);
        wrapper.add(sep, BorderLayout.CENTER);
        return wrapper;
    }

    private static class PopulationChartPanel extends JPanel {
        private final SimulationHistory history;

        PopulationChartPanel(SimulationHistory history) {
            this.history = history;
            setBackground(new Color(17, 19, 23));
            setBorder(BorderFactory.createLineBorder(BORDER_COLOR));
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            int n = history.size();
            if (n < 2) return;

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            int pad = 8;

            int maxVal = 100;
            for (int i = 0; i < n; i++) {
                maxVal = Math.max(maxVal, history.getPlants(i));
                maxVal = Math.max(maxVal, history.getHerbivores(i));
                maxVal = Math.max(maxVal, history.getCarnivores(i) * 5);
            }

            g2.setColor(new Color(30, 35, 42));
            g2.drawLine(pad, h / 2, w - pad, h / 2);

            drawSeries(g2, ACCENT_GREEN, n, w, h, pad, maxVal, false);
            drawSeries(g2, ACCENT_BLUE, n, w, h, pad, maxVal, true);
            drawCarnivoreSeries(g2, ACCENT_RED, n, w, h, pad, maxVal);

            g2.setColor(TEXT_MUTED);
            g2.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 10));
            g2.drawString("MAX: " + maxVal, pad + 2, pad + 10);

            g2.dispose();
        }

        private void drawSeries(Graphics2D g2, Color color, int n, int w, int h, int pad, int maxVal, boolean isHerb) {
            g2.setColor(color);
            g2.setStroke(new BasicStroke(1.5f));
            double stepX = (double) (w - 2 * pad) / (n - 1);

            for (int i = 1; i < n; i++) {
                int v1 = isHerb ? history.getHerbivores(i - 1) : history.getPlants(i - 1);
                int v2 = isHerb ? history.getHerbivores(i) : history.getPlants(i);
                int x1 = (int) (pad + (i - 1) * stepX);
                int y1 = (int) (h - pad - ((double) v1 / maxVal) * (h - 2 * pad));
                int x2 = (int) (pad + i * stepX);
                int y2 = (int) (h - pad - ((double) v2 / maxVal) * (h - 2 * pad));
                g2.drawLine(x1, y1, x2, y2);
            }
        }

        private void drawCarnivoreSeries(Graphics2D g2, Color color, int n, int w, int h, int pad, int maxVal) {
            g2.setColor(color);
            g2.setStroke(new BasicStroke(1.6f));
            double stepX = (double) (w - 2 * pad) / (n - 1);

            for (int i = 1; i < n; i++) {
                int v1 = history.getCarnivores(i - 1) * 5;
                int v2 = history.getCarnivores(i) * 5;
                int x1 = (int) (pad + (i - 1) * stepX);
                int y1 = (int) (h - pad - ((double) v1 / maxVal) * (h - 2 * pad));
                int x2 = (int) (pad + i * stepX);
                int y2 = (int) (h - pad - ((double) v2 / maxVal) * (h - 2 * pad));
                g2.drawLine(x1, y1, x2, y2);
            }
        }
    }
}