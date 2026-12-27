package com.diogo.ui;

import com.diogo.entity.Creature;
import com.diogo.entity.Diet;
import com.diogo.entity.Plant;
import com.diogo.telemetry.BalanceTelemetry;
import com.diogo.world.Season;
import com.diogo.world.World;
import com.diogo.world.WeatherState;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.datatransfer.StringSelection;
import java.util.List;
import java.util.function.IntConsumer;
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
    private JLabel maxGenerationLabel;
    private JLabel herbDeathsLabel;
    private JLabel carnDeathsLabel;
    private JLabel inspectorLabel;
    private JLabel chartSectionTitle;
    private JButton playPauseButton;
    private JButton copyDataButton;
    private Timer copyResetTimer;

    public SimulationFrame(Supplier<World> worldFactory) {
        this.worldFactory = worldFactory;
        this.world = worldFactory.get();
        this.history = new SimulationHistory(480);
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

        copyDataButton = createActionButton("COPY DATA");
        copyDataButton.setPreferredSize(new Dimension(112, 24));
        copyDataButton.setMaximumSize(new Dimension(112, 24));
        copyDataButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        copyDataButton.addActionListener(e -> copyReportToClipboard());
        sidebar.add(Box.createVerticalStrut(5));
        sidebar.add(copyDataButton);
        sidebar.add(Box.createVerticalStrut(7));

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
        maxGenerationLabel = createMonoLabel("", TEXT_MUTED, 10);
        herbDeathsLabel = createMonoLabel("", ACCENT_BLUE, 10);
        carnDeathsLabel = createMonoLabel("", ACCENT_RED, 10);

        sidebar.add(plantsStatLabel);
        sidebar.add(Box.createVerticalStrut(6));
        sidebar.add(herbivoresStatLabel);
        sidebar.add(Box.createVerticalStrut(6));
        sidebar.add(carnivoresStatLabel);
        sidebar.add(Box.createVerticalStrut(8));
        sidebar.add(totalEnergyLabel);
        sidebar.add(maxGenerationLabel);
        sidebar.add(herbDeathsLabel);
        sidebar.add(carnDeathsLabel);
        sidebar.add(createDivider());

        // 3. Gráfico Histórico Lotka-Volterra
        chartSectionTitle = createSectionTitle("POPULATION DYNAMICS (CARN. x5)");
        sidebar.add(chartSectionTitle);
        sidebar.add(Box.createVerticalStrut(4));

        chartPanel.setModeChangedListener(this::updateChartSectionTitle);
        chartPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        chartPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 130));
        chartPanel.setPreferredSize(new Dimension(300, 130));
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
        double hSpeed = 0.0, cSpeed = 0.0;
        double hRadius = 0.0, cRadius = 0.0;
        double hVision = 0.0, cVision = 0.0;
        List<Creature> creatures = world.getCreatures();
        for (int i = 0; i < creatures.size(); i++) {
            Creature c = creatures.get(i);
            if (!c.isAlive()) continue;
            if (c.getDiet() == Diet.HERBIVORE) {
                hCount++;
                hSpeed += c.getBaseSpeed();
                hRadius += c.getRadius();
                hVision += c.getFrontRadius();
            } else if (c.getDiet() == Diet.CARNIVORE) {
                cCount++;
                cSpeed += c.getBaseSpeed();
                cRadius += c.getRadius();
                cVision += c.getFrontRadius();
            }
        }
        history.record(world.getPlants().size(), hCount, cCount,
                hCount == 0 ? 0.0 : hSpeed / hCount,
                cCount == 0 ? 0.0 : cSpeed / cCount,
                hCount == 0 ? 0.0 : hRadius / hCount,
                cCount == 0 ? 0.0 : cRadius / cCount,
                hCount == 0 ? 0.0 : hVision / hCount,
                cCount == 0 ? 0.0 : cVision / cCount);
    }

    private void copyReportToClipboard() {
        String report = world.getBalanceTelemetry().buildReport(world);
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(report), null);
        copyDataButton.setText("COPIED!");
        if (copyResetTimer != null) {
            copyResetTimer.stop();
        }
        copyResetTimer = new Timer(1500, e -> copyDataButton.setText("COPY DATA"));
        copyResetTimer.setRepeats(false);
        copyResetTimer.start();
    }

    private void updateChartSectionTitle(int mode) {
        chartSectionTitle.setText(chartPanel.getModeTitle(mode));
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
        headerClimateLabel.setText(String.format("Y%d %s %s // %s",
                climate.getYear(), climate.getCurrentSeason(),
                climate.isNight() ? "NIGHT" : "DAY", climate.getCurrentWeather()));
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
        BalanceTelemetry balance = world.getBalanceTelemetry();
        maxGenerationLabel.setText(String.format("MAX GEN   : H=%d | C=%d",
                balance.getMaxHerbivoreGeneration(), balance.getMaxCarnivoreGeneration()));
        herbDeathsLabel.setText(String.format("DEATHS H  : P=%d S=%d D=%d O=%d",
                balance.getHerbDeathsPredation(), balance.getHerbDeathsStarvation(),
                balance.getHerbDeathsDehydration(), balance.getHerbDeathsOldAge()));
        carnDeathsLabel.setText(String.format("DEATHS C  : S=%d D=%d O=%d",
                balance.getCarnDeathsStarvation(), balance.getCarnDeathsDehydration(),
                balance.getCarnDeathsOldAge()));

        updateInspector(canvas.getSelectedCreature());
    }

    private void updateInspector(Creature c) {
        if (c == null) {
            inspectorLabel.setText("<html><span style='color:#8B949E'>Click any creature on the map<br>to inspect vision & metrics.</span></html>");
            return;
        }
        String status = c.isAlive()
                ? "<span style='color:#4ADE80'>ALIVE</span>"
                : "<span style='color:#F87171'>DECEASED (" + c.getDeathCause() + ")</span>";
        String waterStatus = world.getTerrain().isNearWater(c.getX(), c.getY()) ? "NEAR" : "FAR";
        String stealthStatus = c.isHidden() ? "HIDDEN" : "VISIBLE";
        double displayEnergy = Math.max(0.0, c.getEnergy());
        inspectorLabel.setText(String.format(
                "<html>ID #%d [%s] %s<br>Stage   : %s<br>Energy  : %.1f<br>Stomach : %.1f / %.0f (%.0f%%)<br>Hydration: %.1f / %.0f (%.0f%%)<br>Stamina : %.0f%%<br>Biome   : %s<br>Water   : %s<br>Stealth : %s<br>Speed   : %.2f<br>Age     : %d / %d<br>Gen     : %d (Parent #%d)<br>Vision  : %.0fpx / %.0f°<br>Pos     : (%.0f, %.0f)</html>",
                c.getId(),
                c.getDiet().name(),
                status,
                c.isAdult() ? "ADULT" : "JUVENILE",
                displayEnergy,
                c.getStomachEnergy(),
                c.getMaxStomachCapacity(),
                c.getStomachRatio() * 100.0,
                c.getHydration(),
                c.getMaxHydration(),
                c.getHydrationRatio() * 100.0,
                c.getStaminaRatio() * 100.0,
                world.getBiomeAt(c.getX(), c.getY()).name(),
                waterStatus,
                stealthStatus,
                c.getBaseSpeed(),
                c.getAge(),
                c.getMaxAge(),
                c.getGeneration(),
                c.getParentId(),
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
        wrapper.setBorder(new EmptyBorder(8, 0, 8, 0));
        wrapper.setMaximumSize(new Dimension(Integer.MAX_VALUE, 18));
        wrapper.setAlignmentX(Component.LEFT_ALIGNMENT);

        JSeparator sep = new JSeparator();
        sep.setForeground(BORDER_COLOR);
        sep.setBackground(BORDER_COLOR);
        wrapper.add(sep, BorderLayout.CENTER);
        return wrapper;
    }

    private static class PopulationChartPanel extends JPanel {
        private static final int MODE_POP = 0;
        private static final int MODE_SPEED = 1;
        private static final int MODE_SIZE = 2;
        private static final int MODE_VISION = 3;

        private final SimulationHistory history;
        private final JButton[] modeButtons = new JButton[4];
        private final ChartPlot plot;
        private int mode = MODE_POP;
        private IntConsumer modeChangedListener;

        PopulationChartPanel(SimulationHistory history) {
            this.history = history;
            setLayout(new BorderLayout(0, 3));
            setBackground(new Color(17, 19, 23));
            setBorder(BorderFactory.createLineBorder(BORDER_COLOR));

            JPanel controls = new JPanel(new GridLayout(1, 4, 3, 0));
            controls.setOpaque(false);
            addModeButton(controls, "POP", MODE_POP);
            addModeButton(controls, "SPEED", MODE_SPEED);
            addModeButton(controls, "SIZE", MODE_SIZE);
            addModeButton(controls, "VISION", MODE_VISION);
            add(controls, BorderLayout.NORTH);

            plot = new ChartPlot();
            add(plot, BorderLayout.CENTER);
            updateModeButtons();
        }

        private void addModeButton(JPanel controls, String title, int buttonMode) {
            JButton button = new JButton(title);
            button.setFont(new Font(Font.MONOSPACED, Font.BOLD, 9));
            button.setMargin(new Insets(1, 2, 1, 2));
            button.setFocusPainted(false);
            button.addActionListener(e -> setMode(buttonMode));
            modeButtons[buttonMode] = button;
            controls.add(button);
        }

        private void setMode(int mode) {
            this.mode = mode;
            updateModeButtons();
            if (modeChangedListener != null) {
                modeChangedListener.accept(mode);
            }
            plot.repaint();
        }

        private void updateModeButtons() {
            for (int i = 0; i < modeButtons.length; i++) {
                modeButtons[i].setForeground(i == mode ? TEXT_PRIMARY : TEXT_MUTED);
                modeButtons[i].setBackground(i == mode ? new Color(45, 59, 73) : new Color(31, 35, 41));
            }
        }

        void setModeChangedListener(IntConsumer listener) {
            this.modeChangedListener = listener;
        }

        String getModeTitle(int mode) {
            return switch (mode) {
                case MODE_SPEED -> "AVERAGE SPEED";
                case MODE_SIZE -> "AVERAGE SIZE";
                case MODE_VISION -> "AVERAGE VISION";
                default -> "POPULATION DYNAMICS (CARN. x5)";
            };
        }

        private class ChartPlot extends JPanel {
            ChartPlot() {
                setOpaque(false);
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
                if (mode == MODE_POP) {
                    drawPopulationChart(g2, n, w, h, pad);
                } else {
                    drawMetricChart(g2, n, w, h, pad);
                }
                g2.dispose();
            }

            private void drawPopulationChart(Graphics2D g2, int n, int w, int h, int pad) {
                int minVal = Integer.MAX_VALUE;
                int dataMaxVal = 0;
                for (int i = 0; i < n; i++) {
                    minVal = Math.min(minVal, history.getPlants(i));
                    minVal = Math.min(minVal, history.getHerbivores(i));
                    minVal = Math.min(minVal, history.getCarnivores(i) * 5);
                    dataMaxVal = Math.max(dataMaxVal, history.getPlants(i));
                    dataMaxVal = Math.max(dataMaxVal, history.getHerbivores(i));
                    dataMaxVal = Math.max(dataMaxVal, history.getCarnivores(i) * 5);
                }
                int maxVal = Math.max(100, dataMaxVal);

                g2.setColor(new Color(30, 35, 42));
                g2.drawLine(pad, h / 2, w - pad, h / 2);
                drawPopulationSeries(g2, n, w, h, pad, maxVal, 0, ACCENT_GREEN);
                drawPopulationSeries(g2, n, w, h, pad, maxVal, 1, ACCENT_BLUE);
                drawPopulationSeries(g2, n, w, h, pad, maxVal, 2, ACCENT_RED);

                g2.setColor(TEXT_MUTED);
                g2.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 9));
                g2.drawString("MIN: " + minVal + "  MAX: " + dataMaxVal, pad + 2, pad + 9);
            }

            private void drawPopulationSeries(Graphics2D g2, int n, int w, int h, int pad,
                                              int maxVal, int series, Color color) {
                g2.setColor(color);
                g2.setStroke(new BasicStroke(series == 2 ? 1.6f : 1.5f));
                double stepX = (double) (w - 2 * pad) / (n - 1);
                for (int i = 1; i < n; i++) {
                    int previous = populationValue(i - 1, series);
                    int current = populationValue(i, series);
                    int x1 = (int) (pad + (i - 1) * stepX);
                    int y1 = (int) (h - pad - ((double) previous / maxVal) * (h - 2 * pad));
                    int x2 = (int) (pad + i * stepX);
                    int y2 = (int) (h - pad - ((double) current / maxVal) * (h - 2 * pad));
                    g2.drawLine(x1, y1, x2, y2);
                }
            }

            private int populationValue(int index, int series) {
                if (series == 0) return history.getPlants(index);
                if (series == 1) return history.getHerbivores(index);
                return history.getCarnivores(index) * 5;
            }

            private void drawMetricChart(Graphics2D g2, int n, int w, int h, int pad) {
                double min = Double.MAX_VALUE;
                double max = -Double.MAX_VALUE;
                for (int i = 0; i < n; i++) {
                    double herb = metricValue(i, true);
                    double carn = metricValue(i, false);
                    min = Math.min(min, Math.min(herb, carn));
                    max = Math.max(max, Math.max(herb, carn));
                }
                double range = max - min;
                double margin = range > 0.0 ? range * 0.1 : Math.max(Math.abs(max) * 0.1, 0.1);
                double scaleMin = min - margin;
                double scaleMax = max + margin;
                double scaleRange = scaleMax - scaleMin;

                g2.setColor(new Color(30, 35, 42));
                g2.drawLine(pad, h / 2, w - pad, h / 2);
                drawMetricSeries(g2, n, w, h, pad, scaleMin, scaleRange, true, ACCENT_BLUE);
                drawMetricSeries(g2, n, w, h, pad, scaleMin, scaleRange, false, ACCENT_RED);

                g2.setColor(TEXT_MUTED);
                g2.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 9));
                g2.drawString(String.format("MIN: %.2f  MAX: %.2f", min, max), pad + 2, pad + 9);
            }

            private void drawMetricSeries(Graphics2D g2, int n, int w, int h, int pad,
                                          double scaleMin, double scaleRange, boolean herb, Color color) {
                g2.setColor(color);
                g2.setStroke(new BasicStroke(1.5f));
                double stepX = (double) (w - 2 * pad) / (n - 1);
                for (int i = 1; i < n; i++) {
                    double previous = metricValue(i - 1, herb);
                    double current = metricValue(i, herb);
                    int x1 = (int) (pad + (i - 1) * stepX);
                    int y1 = (int) (h - pad - ((previous - scaleMin) / scaleRange) * (h - 2 * pad));
                    int x2 = (int) (pad + i * stepX);
                    int y2 = (int) (h - pad - ((current - scaleMin) / scaleRange) * (h - 2 * pad));
                    g2.drawLine(x1, y1, x2, y2);
                }
            }

            private double metricValue(int index, boolean herb) {
                if (mode == MODE_SPEED) {
                    return herb ? history.getHerbAvgSpeed(index) : history.getCarnAvgSpeed(index);
                }
                if (mode == MODE_SIZE) {
                    return herb ? history.getHerbAvgRadius(index) : history.getCarnAvgRadius(index);
                }
                return herb ? history.getHerbAvgVision(index) : history.getCarnAvgVision(index);
            }
        }
    }
}