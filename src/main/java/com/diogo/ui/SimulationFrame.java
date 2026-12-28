package com.diogo.ui;

import com.diogo.entity.Creature;
import com.diogo.entity.Diet;
import com.diogo.entity.Plant;
import com.diogo.telemetry.BalanceTelemetry;
import com.diogo.world.Season;
import com.diogo.world.ScenarioPreset;
import com.diogo.world.SimulationConfig;
import com.diogo.world.World;
import com.diogo.world.WeatherState;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.basic.BasicToggleButtonUI;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.datatransfer.StringSelection;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.IntConsumer;
import java.util.concurrent.ThreadLocalRandom;

public class SimulationFrame extends JFrame {
    private static final long TELEMETRY_INTERVAL_NANOS = 140_000_000L;
    private static final double METRIC_EMA_ALPHA = 0.2;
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
    private static final Color CHART_GUIDE = new Color(30, 35, 42);
    private static final Color CHART_BUTTON_ACTIVE = new Color(45, 59, 73);
    private static final Color CHART_BUTTON_IDLE = new Color(31, 35, 41);
    private static final Font CHART_LABEL_FONT = new Font(Font.MONOSPACED, Font.PLAIN, 9);
    private static final BasicStroke[] CHART_STROKES = {
            new BasicStroke(1.5f), new BasicStroke(1.5f), new BasicStroke(1.6f)
    };

    private final BiFunction<Long, SimulationConfig, World> worldFactory;
    private World world;
    private ScenarioPreset selectedPreset = ScenarioPreset.DEFAULT_BALANCED;
    private final WorldCanvas canvas;
    private final SimulationHistory history;
    private final PopulationChartPanel chartPanel;

    private boolean paused = false;
    private int ticksPerFrame = 2;
    private double measuredTps = 0.0;
    private double measuredFps = 60.0;
    private double simMs;
    private double telemetryMs;
    private long lastFrameNanos = System.nanoTime();
    private long lastTelemetryNanos;
    private long lastHeaderTick = Long.MIN_VALUE;
    private long lastPlants = Long.MIN_VALUE;
    private long lastHerbCount = Long.MIN_VALUE;
    private long lastHerbSpeed = Long.MIN_VALUE;
    private long lastHerbEnergy = Long.MIN_VALUE;
    private long lastCarnCount = Long.MIN_VALUE;
    private long lastCarnSpeed = Long.MIN_VALUE;
    private long lastCarnEnergy = Long.MIN_VALUE;
    private long lastTotalEnergy = Long.MIN_VALUE;
    private long lastHerbGeneration = Long.MIN_VALUE;
    private long lastCarnGeneration = Long.MIN_VALUE;
    private long lastHerbPredation = Long.MIN_VALUE;
    private long lastHerbStarvation = Long.MIN_VALUE;
    private long lastHerbDehydration = Long.MIN_VALUE;
    private long lastHerbOldAge = Long.MIN_VALUE;
    private long lastCarnStarvation = Long.MIN_VALUE;
    private long lastCarnDehydration = Long.MIN_VALUE;
    private long lastCarnOldAge = Long.MIN_VALUE;
    private int lastTpsDisplay = Integer.MIN_VALUE;
    private int lastFpsDisplay = Integer.MIN_VALUE;
    private int lastPaintDisplay = Integer.MIN_VALUE;
    private int lastClimateYear = Integer.MIN_VALUE;
    private int lastClimateSeason = -1;
    private int lastClimateWeather = -1;
    private boolean lastClimateNight;
    private Creature lastInspectorCreature;
    private long lastInspectorTick = Long.MIN_VALUE;
    private boolean presentationMode;
    private int lastPresentationPlants = Integer.MIN_VALUE;
    private int lastPresentationHerbivores = Integer.MIN_VALUE;
    private int lastPresentationCarnivores = Integer.MIN_VALUE;
    private int lastPresentationYear = Integer.MIN_VALUE;
    private int lastPresentationSeason = -1;
    private boolean lastPresentationNight;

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
    private NeuralNetworkPanel neuralNetworkPanel;
    private NeuralNetworkPanel expandedNeuralNetworkPanel;
    private JDialog neuralNetworkDialog;
    private JPanel sidebar;
    private JPanel topBarCards;
    private CardLayout topBarLayout;
    private JLabel presentationClimateLabel;
    private JLabel presentationPopulationLabel;
    private JLabel chartSectionTitle;
    private JTextField seedField;
    private JComboBox<ScenarioPreset> scenarioSelector;
    private JComboBox<MapTool> mapToolSelector;
    private JComboBox<String> weatherOverrideSelector;
    private JCheckBox camouflageCheck;
    private JCheckBox gridCheck;
    private JSlider plantsPerTickSlider;
    private JSlider reproductionThresholdSlider;
    private JSlider mutationMultiplierSlider;
    private JLabel plantsPerTickValueLabel;
    private JLabel reproductionThresholdValueLabel;
    private JLabel mutationMultiplierValueLabel;
    private JButton playPauseButton;
    private JButton presentationPlayPauseButton;
    private JButton copyDataButton;
    private Timer copyResetTimer;
    private Timer simulationTimer;

    public SimulationFrame(BiFunction<Long, SimulationConfig, World> worldFactory) {
        this.worldFactory = worldFactory;
        this.world = worldFactory.apply(ThreadLocalRandom.current().nextLong(),
                selectedPreset.getConfig());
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

        topBarLayout = new CardLayout();
        topBarCards = new JPanel(topBarLayout);
        topBarCards.add(buildTopBar(), "LAB");
        topBarCards.add(buildPresentationTopBar(), "PRESENT");
        add(topBarCards, BorderLayout.NORTH);
        add(canvas, BorderLayout.CENTER);
        sidebar = buildSidebar();
        add(sidebar, BorderLayout.EAST);

        canvas.setOnSelectionChanged(this::updateInspector);
        canvas.setOnMapEdited(() -> {
            refreshTelemetry(true);
            canvas.repaint();
        });
        installMapToolBindings();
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

    private void installMapToolBindings() {
        for (MapTool tool : MapTool.values()) {
            String actionKey = "map-tool-" + tool.ordinal();
            getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                    .put(KeyStroke.getKeyStroke(KeyEvent.VK_1 + tool.ordinal(), 0), actionKey);
            getRootPane().getActionMap().put(actionKey, new AbstractAction() {
                @Override
                public void actionPerformed(java.awt.event.ActionEvent e) {
                    Component focusOwner = KeyboardFocusManager.getCurrentKeyboardFocusManager()
                            .getFocusOwner();
                    if (!(focusOwner instanceof JTextComponent)) selectMapTool(tool);
                }
            });
        }
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "map-tool-inspect");
        getRootPane().getActionMap().put("map-tool-inspect", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                selectMapTool(MapTool.INSPECT);
            }
        });
    }

    private void selectMapTool(MapTool tool) {
        canvas.setMapTool(tool);
        if (mapToolSelector != null && mapToolSelector.getSelectedItem() != tool) {
            mapToolSelector.setSelectedItem(tool);
        }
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
        headerFpsLabel = createMonoLabel("UI: 60 FPS (P:0ms)", TEXT_MUTED, 13);
        headerFpsLabel.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                headerFpsLabel.setToolTipText(canvas.getPaintBreakdown(telemetryMs, simMs));
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                System.out.println(canvas.getPaintBreakdown(telemetryMs, simMs));
            }
        });
        headerFpsLabel.addMouseMotionListener(new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                headerFpsLabel.setToolTipText(canvas.getPaintBreakdown(telemetryMs, simMs));
            }
        });

        metrics.add(headerTickLabel);
        metrics.add(headerTpsLabel);
        metrics.add(headerClimateLabel);
        metrics.add(headerFpsLabel);
        JButton presentButton = createActionButton("PRESENT");
        presentButton.setFont(new Font(Font.MONOSPACED, Font.BOLD, 10));
        presentButton.setToolTipText("Hide lab controls for a clean view of the ecosystem.");
        presentButton.addActionListener(e -> setPresentationMode(true));
        metrics.add(presentButton);

        bar.add(title, BorderLayout.WEST);
        bar.add(metrics, BorderLayout.EAST);
        return bar;
    }

    private JPanel buildPresentationTopBar() {
        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setBackground(BG_PANEL);
        bar.setBorder(BorderFactory.createCompoundBorder(
                new MatteBorder(0, 0, 1, 0, BORDER_COLOR),
                new EmptyBorder(9, 16, 9, 16)
        ));
        JLabel title = new JLabel("ALIFE");
        title.setForeground(TEXT_PRIMARY);
        title.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        presentationClimateLabel = createMonoLabel("SPRING // DAY", ACCENT_GREEN, 12);
        presentationPopulationLabel = createMonoLabel("PLANTS 0  H 0  C 0", TEXT_PRIMARY, 12);
        JPanel status = new JPanel(new FlowLayout(FlowLayout.CENTER, 16, 0));
        status.setOpaque(false);
        status.add(presentationClimateLabel);
        status.add(presentationPopulationLabel);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        actions.setOpaque(false);
        presentationPlayPauseButton = createActionButton("PAUSE");
        presentationPlayPauseButton.setFont(new Font(Font.MONOSPACED, Font.BOLD, 10));
        presentationPlayPauseButton.setToolTipText("Pause or resume the ecosystem.");
        presentationPlayPauseButton.addActionListener(e -> togglePause());
        JButton labButton = createActionButton("LAB");
        labButton.setFont(new Font(Font.MONOSPACED, Font.BOLD, 10));
        labButton.setToolTipText("Return to the full set of observation and tuning controls.");
        labButton.addActionListener(e -> setPresentationMode(false));
        actions.add(presentationPlayPauseButton);
        actions.add(labButton);

        bar.add(title, BorderLayout.WEST);
        bar.add(status, BorderLayout.CENTER);
        bar.add(actions, BorderLayout.EAST);
        return bar;
    }

    private void setPresentationMode(boolean enabled) {
        if (presentationMode == enabled) return;
        presentationMode = enabled;
        topBarLayout.show(topBarCards, enabled ? "PRESENT" : "LAB");
        sidebar.setVisible(!enabled);
        if (enabled) {
            canvas.setShowGrid(false);
        } else if (gridCheck != null) {
            canvas.setShowGrid(gridCheck.isSelected());
        }
        topBarCards.revalidate();
        getContentPane().revalidate();
        getContentPane().repaint();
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

        JPanel seedRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        seedRow.setOpaque(false);
        seedRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        seedRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        seedRow.add(createMonoLabel("SEED", TEXT_MUTED, 10));
        seedField = new JTextField(Long.toString(world.getSeed()), 14);
        seedField.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));
        seedField.setForeground(TEXT_PRIMARY);
        seedField.setBackground(BG_MAIN);
        seedField.setCaretColor(TEXT_PRIMARY);
        seedField.setToolTipText("Reuse a seed to recreate the same landscape and starting population.");
        seedField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_COLOR), new EmptyBorder(3, 5, 3, 5)));
        seedRow.add(seedField);
        JButton randomSeedButton = createActionButton("RND");
        randomSeedButton.setFont(new Font(Font.MONOSPACED, Font.BOLD, 9));
        randomSeedButton.setMargin(new Insets(1, 4, 1, 4));
        randomSeedButton.setPreferredSize(new Dimension(44, 24));
        randomSeedButton.setToolTipText("Choose a fresh seed for a different landscape.");
        randomSeedButton.addActionListener(e ->
                seedField.setText(Long.toString(ThreadLocalRandom.current().nextLong())));
        seedRow.add(randomSeedButton);
        sidebar.add(Box.createVerticalStrut(7));
        sidebar.add(seedRow);

        JPanel toolRow = new JPanel(new BorderLayout(6, 0));
        toolRow.setOpaque(false);
        toolRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        toolRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        JLabel toolLabel = createMonoLabel("MAP TOOL", TEXT_MUTED, 10);
        toolLabel.setToolTipText("Choose what a left click or drag does on the map.");
        mapToolSelector = new JComboBox<>(MapTool.values());
        mapToolSelector.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 10));
        mapToolSelector.setBackground(BG_MAIN);
        mapToolSelector.setForeground(TEXT_PRIMARY);
        mapToolSelector.setFocusable(false);
        mapToolSelector.setToolTipText(
                "Choose a map action. Keys 1–6 select tools; Escape returns to inspection.");
        mapToolSelector.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list,
                        value instanceof MapTool tool ? tool.getLabel() : value,
                        index, isSelected, cellHasFocus);
                setOpaque(true);
                setBackground(isSelected ? CHART_BUTTON_ACTIVE : BG_MAIN);
                setForeground(isSelected ? TEXT_PRIMARY : TEXT_MUTED);
                return this;
            }
        });
        mapToolSelector.addActionListener(e -> {
            Object selected = mapToolSelector.getSelectedItem();
            if (selected instanceof MapTool tool) canvas.setMapTool(tool);
        });
        toolRow.add(toolLabel, BorderLayout.WEST);
        toolRow.add(mapToolSelector, BorderLayout.CENTER);
        sidebar.add(Box.createVerticalStrut(5));
        sidebar.add(toolRow);

        JPanel scenarioRow = new JPanel(new BorderLayout(6, 0));
        scenarioRow.setOpaque(false);
        scenarioRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        scenarioRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        scenarioRow.add(createMonoLabel("SCENARIO", TEXT_MUTED, 10), BorderLayout.WEST);
        scenarioSelector = new JComboBox<>(ScenarioPreset.values());
        scenarioSelector.setSelectedItem(selectedPreset);
        scenarioSelector.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 10));
        scenarioSelector.setBackground(BG_MAIN);
        scenarioSelector.setForeground(TEXT_PRIMARY);
        scenarioSelector.setFocusable(false);
        scenarioSelector.setToolTipText(selectedPreset.getDescription()
                + " Selecting a scenario loads it immediately using the current seed.");
        scenarioSelector.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list,
                        value instanceof ScenarioPreset preset ? preset.getShortName() : value,
                        index, isSelected, cellHasFocus);
                setOpaque(true);
                setBackground(isSelected ? CHART_BUTTON_ACTIVE : BG_MAIN);
                setForeground(isSelected ? TEXT_PRIMARY : TEXT_MUTED);
                if (value instanceof ScenarioPreset preset) {
                    setToolTipText(preset.getDescription());
                }
                return this;
            }
        });
        scenarioSelector.addActionListener(e -> {
            Object value = scenarioSelector.getSelectedItem();
            if (value instanceof ScenarioPreset preset && preset != selectedPreset) {
                selectedPreset = preset;
                scenarioSelector.setToolTipText(preset.getDescription()
                        + " Selecting a scenario loads it immediately using the current seed.");
                resetSimulation();
            }
        });
        scenarioRow.add(scenarioSelector, BorderLayout.CENTER);
        sidebar.add(Box.createVerticalStrut(5));
        sidebar.add(scenarioRow);

        copyDataButton = createActionButton("COPY DATA");
        copyDataButton.setPreferredSize(new Dimension(112, 24));
        copyDataButton.setMaximumSize(new Dimension(112, 24));
        copyDataButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        copyDataButton.setToolTipText("Copy population, climate, and ecological measurements.");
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
        speedSlider.setToolTipText("Change how many simulation steps run between screen updates.");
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

        // 4. View overlays and live parameters
        sidebar.add(buildViewTuningTabs());
        sidebar.add(createDivider());

        // 5. Inspetor de Agente Individual
        sidebar.add(createSectionTitle("AGENT INSPECTOR"));
        sidebar.add(Box.createVerticalStrut(8));

        inspectorLabel = new JLabel("<html><span style='color:#8B949E'>Click any creature on the map<br>to inspect vision & metrics.</span></html>");
        inspectorLabel.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        inspectorLabel.setForeground(TEXT_PRIMARY);
        inspectorLabel.setOpaque(true);
        inspectorLabel.setBackground(BG_PANEL);
        inspectorLabel.setBorder(new EmptyBorder(7, 7, 7, 7));
        inspectorLabel.setToolTipText("A selected creature's condition, habitat, and inherited traits.");

        JScrollPane statsScroll = new JScrollPane(inspectorLabel,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        statsScroll.setToolTipText("The selected creature's condition, habitat, and inherited traits.");
        statsScroll.setBorder(BorderFactory.createLineBorder(BORDER_COLOR));
        statsScroll.setOpaque(true);
        statsScroll.setBackground(BG_PANEL);
        statsScroll.getViewport().setOpaque(true);
        statsScroll.getViewport().setBackground(BG_PANEL);
        JScrollBar statsBar = statsScroll.getVerticalScrollBar();
        statsBar.setBackground(BG_PANEL);
        statsBar.setForeground(TEXT_MUTED);
        statsBar.setUI(new BasicScrollBarUI() {
            @Override
            protected void configureScrollBarColors() {
                thumbColor = new Color(70, 79, 91);
                trackColor = BG_MAIN;
            }

            @Override
            protected JButton createDecreaseButton(int orientation) {
                return createHiddenScrollButton();
            }

            @Override
            protected JButton createIncreaseButton(int orientation) {
                return createHiddenScrollButton();
            }

            private JButton createHiddenScrollButton() {
                JButton button = new JButton();
                button.setPreferredSize(new Dimension(0, 0));
                button.setMinimumSize(new Dimension(0, 0));
                button.setMaximumSize(new Dimension(0, 0));
                button.setBackground(BG_MAIN);
                button.setBorder(null);
                return button;
            }
        });

        neuralNetworkPanel = new NeuralNetworkPanel();
        neuralNetworkPanel.setOpenLargeAction(this::openLargeNeuralNetwork);
        neuralNetworkPanel.setToolTipText("See how the selected creature combines senses to choose actions.");
        JButton openLargeBrainButton = createActionButton("OPEN LARGE VIEW");
        openLargeBrainButton.setUI(new BasicButtonUI());
        openLargeBrainButton.setOpaque(true);
        openLargeBrainButton.setBackground(CHART_BUTTON_ACTIVE);
        openLargeBrainButton.setPreferredSize(new Dimension(0, 27));
        openLargeBrainButton.addActionListener(e -> openLargeNeuralNetwork());

        JPanel brainCard = new JPanel(new BorderLayout(0, 4));
        brainCard.setOpaque(true);
        brainCard.setBackground(BG_PANEL);
        brainCard.add(openLargeBrainButton, BorderLayout.NORTH);
        brainCard.add(neuralNetworkPanel, BorderLayout.CENTER);

        CardLayout inspectorCardLayout = new CardLayout();
        JPanel inspectorCards = new JPanel(inspectorCardLayout);
        inspectorCards.setOpaque(true);
        inspectorCards.setBackground(BG_PANEL);
        inspectorCards.add(statsScroll, "STATS");
        inspectorCards.add(brainCard, "BRAIN");

        JToggleButton statsToggle = createInspectorToggle("STATS", true);
        JToggleButton brainToggle = createInspectorToggle("BRAIN", false);
        statsToggle.setToolTipText("Read the selected creature's condition and traits.");
        brainToggle.setToolTipText("See how the selected creature senses and responds.");
        ButtonGroup inspectorGroup = new ButtonGroup();
        inspectorGroup.add(statsToggle);
        inspectorGroup.add(brainToggle);
        statsToggle.addActionListener(e -> {
            inspectorCardLayout.show(inspectorCards, "STATS");
            styleInspectorToggle(statsToggle, true);
            styleInspectorToggle(brainToggle, false);
        });
        brainToggle.addActionListener(e -> {
            inspectorCardLayout.show(inspectorCards, "BRAIN");
            styleInspectorToggle(statsToggle, false);
            styleInspectorToggle(brainToggle, true);
        });
        JPanel inspectorToggleRow = new JPanel(new GridLayout(1, 2, 4, 0));
        inspectorToggleRow.setOpaque(true);
        inspectorToggleRow.setBackground(BG_PANEL);
        inspectorToggleRow.add(statsToggle);
        inspectorToggleRow.add(brainToggle);

        JPanel inspectorContent = new JPanel(new BorderLayout(0, 5));
        inspectorContent.setOpaque(true);
        inspectorContent.setBackground(BG_PANEL);
        inspectorContent.add(inspectorToggleRow, BorderLayout.NORTH);
        inspectorContent.add(inspectorCards, BorderLayout.CENTER);
        inspectorContent.setAlignmentX(Component.LEFT_ALIGNMENT);
        inspectorContent.setPreferredSize(new Dimension(308, 250));
        inspectorContent.setMaximumSize(new Dimension(Integer.MAX_VALUE, 250));
        sidebar.add(inspectorContent);

        sidebar.add(Box.createVerticalGlue());
        return sidebar;
    }

    private JPanel buildViewTuningTabs() {
        JPanel viewCard = new JPanel();
        viewCard.setLayout(new BoxLayout(viewCard, BoxLayout.Y_AXIS));
        viewCard.setOpaque(true);
        viewCard.setBackground(BG_PANEL);
        viewCard.add(createSectionTitle("VIEWPORT OVERLAYS"));
        viewCard.add(Box.createVerticalStrut(5));

        gridCheck = createCheckBox(
                String.format("Spatial Hash Grid (%dx%d)", world.getGridCols(), world.getGridRows()), true);
        gridCheck.setToolTipText("Show the map's 8×8 neighborhoods used to organize nearby life.");
        gridCheck.addActionListener(e -> {
            if (!presentationMode) canvas.setShowGrid(gridCheck.isSelected());
        });

        JCheckBox terrainCheck = createCheckBox("Terrain Biomes", true);
        terrainCheck.setToolTipText("Show habitats that shape food, water, and visibility.");
        terrainCheck.addActionListener(e -> canvas.setShowTerrain(terrainCheck.isSelected()));

        camouflageCheck = createCheckBox("Biome Camouflage", world.isCamouflageEnabled());
        camouflageCheck.setToolTipText("Let coat colors make creatures harder to notice in matching habitats.");
        camouflageCheck.addActionListener(e -> world.setCamouflageEnabled(camouflageCheck.isSelected()));

        JCheckBox bushesCheck = createCheckBox("Stealth Bushes", true);
        bushesCheck.setToolTipText("Show refuges that can hide creatures from direct view.");
        bushesCheck.addActionListener(e -> canvas.setShowBushes(bushesCheck.isSelected()));

        JCheckBox climateCheck = createCheckBox("Climate Overlay", true);
        climateCheck.setToolTipText("Show daylight and weather across the landscape.");
        climateCheck.addActionListener(e -> canvas.setShowClimateOverlay(climateCheck.isSelected()));

        JCheckBox conesCheck = createCheckBox("All Vision Cones", false);
        conesCheck.setToolTipText("Show the directions and reach of every creature's vision.");
        conesCheck.addActionListener(e -> canvas.setShowAllVisionCones(conesCheck.isSelected()));

        addViewCheck(viewCard, gridCheck);
        addViewCheck(viewCard, terrainCheck);
        addViewCheck(viewCard, camouflageCheck);
        addViewCheck(viewCard, bushesCheck);
        addViewCheck(viewCard, climateCheck);
        addViewCheck(viewCard, conesCheck);

        JPanel tuningCard = new JPanel();
        tuningCard.setLayout(new BoxLayout(tuningCard, BoxLayout.Y_AXIS));
        tuningCard.setOpaque(true);
        tuningCard.setBackground(BG_PANEL);
        tuningCard.add(createSectionTitle("LIVE PARAMETERS"));
        tuningCard.add(Box.createVerticalStrut(4));

        plantsPerTickSlider = createCompactSlider(0, 30, world.getPlantsPerTick());
        plantsPerTickValueLabel = createMonoLabel(
                Integer.toString(world.getPlantsPerTick()), TEXT_PRIMARY, 10);
        plantsPerTickSlider.setToolTipText("More new plants each turn means more food throughout the map.");
        plantsPerTickSlider.addChangeListener(e -> {
            int value = plantsPerTickSlider.getValue();
            world.setPlantsPerTick(value);
            plantsPerTickValueLabel.setText(Integer.toString(value));
        });
        tuningCard.add(createSliderRow("Plants / tick", plantsPerTickSlider,
                plantsPerTickValueLabel, "More new plants each turn means more food throughout the map."));

        reproductionThresholdSlider = createCompactSlider(
                50, 400, (int) Math.round(world.getReproductionThreshold()));
        reproductionThresholdValueLabel = createMonoLabel(
                Integer.toString((int) Math.round(world.getReproductionThreshold())), TEXT_PRIMARY, 10);
        reproductionThresholdSlider.addChangeListener(e -> {
            int value = reproductionThresholdSlider.getValue();
            world.setReproductionThreshold(value);
            reproductionThresholdValueLabel.setText(Integer.toString(value));
        });
        tuningCard.add(createSliderRow("Reproduction energy", reproductionThresholdSlider,
                reproductionThresholdValueLabel,
                "Sets the energy level a creature needs before it can reproduce."));

        mutationMultiplierSlider = createCompactSlider(
                0, 250, (int) Math.round(world.getMutationMultiplier() * 100.0));
        mutationMultiplierValueLabel = createMonoLabel(
                String.format("%.2fx", world.getMutationMultiplier()), TEXT_PRIMARY, 10);
        mutationMultiplierSlider.addChangeListener(e -> {
            double value = mutationMultiplierSlider.getValue() / 100.0;
            world.setMutationMultiplier(value);
            mutationMultiplierValueLabel.setText(String.format("%.2fx", value));
        });
        tuningCard.add(createSliderRow("Mutation scale", mutationMultiplierSlider,
                mutationMultiplierValueLabel,
                "Increase inherited variation; zero keeps each parent's traits unchanged."));

        JPanel weatherRow = new JPanel(new BorderLayout(6, 0));
        weatherRow.setOpaque(false);
        weatherRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
        JLabel weatherLabel = createMonoLabel("Weather override", TEXT_MUTED, 9);
        weatherOverrideSelector = new JComboBox<>(new String[]{"AUTO", "CLEAR", "RAIN", "DROUGHT"});
        weatherOverrideSelector.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 9));
        weatherOverrideSelector.setBackground(BG_MAIN);
        weatherOverrideSelector.setForeground(TEXT_PRIMARY);
        weatherOverrideSelector.setFocusable(false);
        weatherOverrideSelector.setToolTipText(
                "Choose a steady weather condition, or let the seasons choose it naturally.");
        weatherOverrideSelector.addActionListener(e -> applyWeatherOverride());
        weatherRow.add(weatherLabel, BorderLayout.WEST);
        weatherRow.add(weatherOverrideSelector, BorderLayout.CENTER);
        tuningCard.add(weatherRow);

        CardLayout cardLayout = new CardLayout();
        JPanel cards = new JPanel(cardLayout);
        cards.setOpaque(true);
        cards.setBackground(BG_PANEL);
        cards.add(viewCard, "VIEW");
        cards.add(tuningCard, "TUNING");

        JToggleButton viewButton = createInspectorToggle("VIEW", true);
        JToggleButton tuningButton = createInspectorToggle("TUNING", false);
        viewButton.setToolTipText("Choose which map details are visible.");
        tuningButton.setToolTipText("Adjust plant supply, reproduction, mutation, and weather while the world runs.");
        ButtonGroup group = new ButtonGroup();
        group.add(viewButton);
        group.add(tuningButton);
        viewButton.addActionListener(e -> {
            cardLayout.show(cards, "VIEW");
            styleInspectorToggle(viewButton, true);
            styleInspectorToggle(tuningButton, false);
        });
        tuningButton.addActionListener(e -> {
            cardLayout.show(cards, "TUNING");
            styleInspectorToggle(viewButton, false);
            styleInspectorToggle(tuningButton, true);
        });
        JPanel buttons = new JPanel(new GridLayout(1, 2, 4, 0));
        buttons.setOpaque(true);
        buttons.setBackground(BG_PANEL);
        buttons.add(viewButton);
        buttons.add(tuningButton);

        JPanel tabs = new JPanel(new BorderLayout(0, 4));
        tabs.setOpaque(true);
        tabs.setBackground(BG_PANEL);
        tabs.add(buttons, BorderLayout.NORTH);
        tabs.add(cards, BorderLayout.CENTER);
        tabs.setAlignmentX(Component.LEFT_ALIGNMENT);
        tabs.setPreferredSize(new Dimension(308, 194));
        tabs.setMaximumSize(new Dimension(Integer.MAX_VALUE, 194));
        return tabs;
    }

    private void addViewCheck(JPanel panel, JCheckBox checkBox) {
        checkBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(checkBox);
        panel.add(Box.createVerticalStrut(2));
    }

    private JSlider createCompactSlider(int minimum, int maximum, int value) {
        JSlider slider = new JSlider(minimum, maximum, value);
        slider.setBackground(BG_PANEL);
        slider.setFocusable(false);
        slider.setPreferredSize(new Dimension(245, 19));
        slider.setMaximumSize(new Dimension(Integer.MAX_VALUE, 19));
        return slider;
    }

    private JPanel createSliderRow(String title, JSlider slider, JLabel valueLabel, String tooltip) {
        JPanel row = new JPanel(new BorderLayout(4, 0));
        row.setOpaque(false);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 39));
        JLabel titleLabel = createMonoLabel(title, TEXT_MUTED, 9);
        titleLabel.setToolTipText(tooltip);
        valueLabel.setToolTipText(tooltip);
        row.add(titleLabel, BorderLayout.WEST);
        row.add(valueLabel, BorderLayout.EAST);
        row.add(slider, BorderLayout.SOUTH);
        row.setToolTipText(tooltip);
        return row;
    }

    private void applyWeatherOverride() {
        if (weatherOverrideSelector == null) return;
        String selected = (String) weatherOverrideSelector.getSelectedItem();
        world.setWeatherOverride("AUTO".equals(selected) ? null : WeatherState.valueOf(selected));
        refreshTelemetry(true);
        canvas.repaint();
    }

    private void updateTuningControls() {
        plantsPerTickSlider.setValue(world.getPlantsPerTick());
        reproductionThresholdSlider.setValue((int) Math.round(world.getReproductionThreshold()));
        mutationMultiplierSlider.setValue((int) Math.round(world.getMutationMultiplier() * 100.0));
        plantsPerTickValueLabel.setText(Integer.toString(world.getPlantsPerTick()));
        reproductionThresholdValueLabel.setText(
                Integer.toString((int) Math.round(world.getReproductionThreshold())));
        mutationMultiplierValueLabel.setText(String.format("%.2fx", world.getMutationMultiplier()));
        weatherOverrideSelector.setSelectedItem("AUTO");
    }

    private void updatePresentationStatus(int plants, int herbivores, int carnivores,
                                          com.diogo.world.ClimateSystem climate,
                                          int year, int season, boolean night) {
        if (plants != lastPresentationPlants || herbivores != lastPresentationHerbivores
                || carnivores != lastPresentationCarnivores) {
            presentationPopulationLabel.setText(String.format(
                    "PLANTS %d  H %d  C %d", plants, herbivores, carnivores));
            lastPresentationPlants = plants;
            lastPresentationHerbivores = herbivores;
            lastPresentationCarnivores = carnivores;
        }
        if (year != lastPresentationYear || season != lastPresentationSeason
                || night != lastPresentationNight) {
            presentationClimateLabel.setText(String.format("Y%d %s // %s",
                    year, climate.getCurrentSeason(), night ? "NIGHT" : "DAY"));
            presentationClimateLabel.setForeground(switch (climate.getCurrentSeason()) {
                case SPRING -> ACCENT_GREEN;
                case SUMMER -> CLIMATE_SUMMER;
                case AUTUMN -> CLIMATE_AUTUMN;
                case WINTER -> CLIMATE_WINTER;
            });
            lastPresentationYear = year;
            lastPresentationSeason = season;
            lastPresentationNight = night;
        }
    }

    private void startLoop() {
        simulationTimer = new Timer(16, e -> {
            long now = System.nanoTime();
            double frameSec = (now - lastFrameNanos) / 1_000_000_000.0;
            lastFrameNanos = now;
            if (frameSec > 0) {
                measuredFps = measuredFps * 0.9 + (1.0 / frameSec) * 0.1;
            }

            if (world.getCreatures().isEmpty()) {
                measuredTps = 0.0;
                return;
            }

            long simStart = System.nanoTime();
            int executed = 0;
            for (int i = 0; i < ticksPerFrame; i++) {
                if (world.getCreatures().isEmpty()) break;
                world.tick();
                executed++;
                if (world.getTickCount() % 10 == 0) recordSample();
                if (System.nanoTime() - simStart > 12_000_000L) break;
            }
            long simElapsed = System.nanoTime() - simStart;
            if (executed > 0 && simElapsed > 0) {
                double instantTps = (executed * 1_000_000_000.0) / simElapsed;
                measuredTps = measuredTps == 0 ? instantTps
                        : measuredTps * 0.8 + instantTps * 0.2;
                double instantSimMs = simElapsed / 1_000_000.0;
                simMs = simMs == 0 ? instantSimMs
                        : simMs * (1.0 - METRIC_EMA_ALPHA) + instantSimMs * METRIC_EMA_ALPHA;
            }
            refreshTelemetry();
            canvas.repaint();
            chartPanel.repaint();
        });
        simulationTimer.start();
    }

    private void togglePause() {
        paused = !paused;
        playPauseButton.setText(paused ? "PLAY" : "PAUSE");
        presentationPlayPauseButton.setText(paused ? "PLAY" : "PAUSE");
        if (paused) {
            simulationTimer.stop();
        } else {
            lastFrameNanos = System.nanoTime();
            simulationTimer.start();
        }
        refreshTelemetry(true);
        canvas.repaint();
        chartPanel.repaint();
    }

    private void stepOnce() {
        if (!paused) {
            togglePause();
        }
        if (!world.getCreatures().isEmpty()) {
            long simStart = System.nanoTime();
            world.tick();
            if (world.getTickCount() % 10 == 0) {
                recordSample();
            }
            simMs = (System.nanoTime() - simStart) / 1_000_000.0;
            refreshTelemetry(true);
            canvas.repaint();
            chartPanel.repaint();
        }
    }

    private void resetSimulation() {
        long seed = world.getSeed();
        try {
            seed = Long.parseLong(seedField.getText().trim());
        } catch (NumberFormatException ignored) {
            seedField.setText(Long.toString(world.getSeed()));
        }
        SimulationConfig config = selectedPreset.getConfig();
        this.world = worldFactory.apply(seed, config);
        camouflageCheck.setSelected(config.isCamouflageEnabled());
        seedField.setText(Long.toString(world.getSeed()));
        this.history.clear();
        recordSample();
        canvas.setWorld(world);
        updateTuningControls();
        simMs = 0.0;
        refreshTelemetry(true);
        canvas.repaint();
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
        refreshTelemetry(false);
    }

    private void refreshTelemetry(boolean force) {
        long refreshStart = System.nanoTime();
        if (!force && refreshStart - lastTelemetryNanos < TELEMETRY_INTERVAL_NANOS) return;
        lastTelemetryNanos = refreshStart;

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

        long tick = world.getTickCount();
        if (tick != lastHeaderTick) {
            headerTickLabel.setText(String.format("TICK: %d", tick));
            lastHeaderTick = tick;
        }
        int tpsDisplay = (int) Math.round(measuredTps);
        if (tpsDisplay != lastTpsDisplay) {
            headerTpsLabel.setText(String.format("SIM: %d TPS", tpsDisplay));
            lastTpsDisplay = tpsDisplay;
        }
        int fpsDisplay = (int) Math.round(measuredFps);
        int paintDisplay = (int) Math.round(canvas.getPaintTotalMs());
        if (fpsDisplay != lastFpsDisplay || paintDisplay != lastPaintDisplay) {
            headerFpsLabel.setText(String.format("UI: %d FPS (P:%dms)", fpsDisplay, paintDisplay));
            lastFpsDisplay = fpsDisplay;
            lastPaintDisplay = paintDisplay;
        }
        var climate = world.getClimate();
        int year = climate.getYear();
        int season = climate.getCurrentSeason().ordinal();
        int weather = climate.getCurrentWeather().ordinal();
        boolean night = climate.isNight();
        updatePresentationStatus(nPlants, nHerb, nCarn, climate, year, season, night);
        if (year != lastClimateYear || season != lastClimateSeason
                || weather != lastClimateWeather || night != lastClimateNight) {
            headerClimateLabel.setText(String.format("Y%d %s %s // %s",
                    year, climate.getCurrentSeason(), night ? "NIGHT" : "DAY",
                    climate.getCurrentWeather()));
            headerClimateLabel.setForeground(switch (climate.getCurrentSeason()) {
                case SPRING -> ACCENT_GREEN;
                case SUMMER -> CLIMATE_SUMMER;
                case AUTUMN -> CLIMATE_AUTUMN;
                case WINTER -> CLIMATE_WINTER;
            });
            lastClimateYear = year;
            lastClimateSeason = season;
            lastClimateWeather = weather;
            lastClimateNight = night;
        }

        if (nPlants != lastPlants) {
            plantsStatLabel.setText(String.format("PLANTS     : %4d", nPlants));
            lastPlants = nPlants;
        }
        long herbSpeed = Math.round((nHerb == 0 ? 0.0 : hSpeedSum / nHerb) * 100.0);
        long herbEnergy = Math.round(nHerb == 0 ? 0.0 : hEnergySum / nHerb);
        if (nHerb != lastHerbCount || herbSpeed != lastHerbSpeed || herbEnergy != lastHerbEnergy) {
            herbivoresStatLabel.setText(String.format("HERBIVORES : %4d (v=%.2f | E=%.0f)",
                    nHerb, herbSpeed / 100.0, (double) herbEnergy));
            lastHerbCount = nHerb;
            lastHerbSpeed = herbSpeed;
            lastHerbEnergy = herbEnergy;
        }
        long carnSpeed = Math.round((nCarn == 0 ? 0.0 : cSpeedSum / nCarn) * 100.0);
        long carnEnergy = Math.round(nCarn == 0 ? 0.0 : cEnergySum / nCarn);
        if (nCarn != lastCarnCount || carnSpeed != lastCarnSpeed || carnEnergy != lastCarnEnergy) {
            carnivoresStatLabel.setText(String.format("CARNIVORES : %4d (v=%.2f | E=%.0f)",
                    nCarn, carnSpeed / 100.0, (double) carnEnergy));
            lastCarnCount = nCarn;
            lastCarnSpeed = carnSpeed;
            lastCarnEnergy = carnEnergy;
        }
        long energyDisplay = Math.round(totalEnergy);
        if (energyDisplay != lastTotalEnergy) {
            totalEnergyLabel.setText(String.format("SYS ENERGY : %.0f", (double) energyDisplay));
            lastTotalEnergy = energyDisplay;
        }
        BalanceTelemetry balance = world.getBalanceTelemetry();
        long herbGen = balance.getMaxHerbivoreGeneration();
        long carnGen = balance.getMaxCarnivoreGeneration();
        if (herbGen != lastHerbGeneration || carnGen != lastCarnGeneration) {
            maxGenerationLabel.setText(String.format("MAX GEN   : H=%d | C=%d", herbGen, carnGen));
            lastHerbGeneration = herbGen;
            lastCarnGeneration = carnGen;
        }
        long herbPred = balance.getHerbDeathsPredation();
        long herbStarve = balance.getHerbDeathsStarvation();
        long herbDehyd = balance.getHerbDeathsDehydration();
        long herbOld = balance.getHerbDeathsOldAge();
        if (herbPred != lastHerbPredation || herbStarve != lastHerbStarvation
                || herbDehyd != lastHerbDehydration || herbOld != lastHerbOldAge) {
            herbDeathsLabel.setText(String.format("DEATHS H  : P=%d S=%d D=%d O=%d",
                    herbPred, herbStarve, herbDehyd, herbOld));
            lastHerbPredation = herbPred;
            lastHerbStarvation = herbStarve;
            lastHerbDehydration = herbDehyd;
            lastHerbOldAge = herbOld;
        }
        long carnStarve = balance.getCarnDeathsStarvation();
        long carnDehyd = balance.getCarnDeathsDehydration();
        long carnOld = balance.getCarnDeathsOldAge();
        if (carnStarve != lastCarnStarvation || carnDehyd != lastCarnDehydration
                || carnOld != lastCarnOldAge) {
            carnDeathsLabel.setText(String.format("DEATHS C  : S=%d D=%d O=%d",
                    carnStarve, carnDehyd, carnOld));
            lastCarnStarvation = carnStarve;
            lastCarnDehydration = carnDehyd;
            lastCarnOldAge = carnOld;
        }

        if (lastInspectorTick != tick || lastInspectorCreature != canvas.getSelectedCreature()) {
            updateInspector(canvas.getSelectedCreature());
        }
        long refreshEnd = System.nanoTime();
        double elapsedMs = (refreshEnd - refreshStart) / 1_000_000.0;
        telemetryMs = telemetryMs == 0 ? elapsedMs
                : telemetryMs * (1.0 - METRIC_EMA_ALPHA) + elapsedMs * METRIC_EMA_ALPHA;
        headerFpsLabel.setToolTipText(canvas.getPaintBreakdown(telemetryMs, simMs));
    }

    private void updateInspector(Creature c) {
        neuralNetworkPanel.setCreature(c);
        if (expandedNeuralNetworkPanel != null) {
            expandedNeuralNetworkPanel.setCreature(c);
        }
        if (c == null) {
            if (lastInspectorCreature != null || lastInspectorTick == Long.MIN_VALUE) {
                inspectorLabel.setText("<html><span style='color:#8B949E'>Click any creature on the map<br>to inspect vision & metrics.</span></html>");
            }
            lastInspectorCreature = null;
            lastInspectorTick = world.getTickCount();
            return;
        }
        if (lastInspectorCreature == c && lastInspectorTick == world.getTickCount()) return;
        String status = c.isAlive()
                ? "<span style='color:#4ADE80'>ALIVE</span>"
                : "<span style='color:#F87171'>DECEASED (" + c.getDeathCause() + ")</span>";
        String waterStatus = world.getTerrain().isNearWater(c.getX(), c.getY()) ? "NEAR" : "FAR";
        String stealthStatus = c.isHidden() ? "HIDDEN" : "VISIBLE";
        double displayEnergy = Math.max(0.0, c.getEnergy());
        inspectorLabel.setText(String.format(
                "<html>ID #%d [%s] %s<br>Stage   : %s<br>Energy  : %.1f<br>Stomach : %.1f / %.0f (%.0f%%)<br>Hydration: %.1f / %.0f (%.0f%%)<br>Stamina : %.0f%%<br>Biome   : %s<br>Coat    : %.3f<br>Water   : %s<br>Stealth : %s<br>Speed   : %.2f<br>Age     : %d / %d<br>Gen     : %d (Parent #%d)<br>Vision  : %.0fpx / %.0f°<br>Pos     : (%.0f, %.0f)</html>",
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
                c.getCoatTone(),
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
        lastInspectorCreature = c;
        lastInspectorTick = world.getTickCount();
    }

    private void openLargeNeuralNetwork() {
        if (neuralNetworkDialog != null && neuralNetworkDialog.isDisplayable()) {
            expandedNeuralNetworkPanel.setCreature(canvas.getSelectedCreature());
            neuralNetworkDialog.setVisible(true);
            neuralNetworkDialog.toFront();
            return;
        }

        JDialog dialog = new JDialog(this, "Neural Network // Agent Inspector",
                Dialog.ModalityType.MODELESS);
        NeuralNetworkPanel panel = new NeuralNetworkPanel(true);
        panel.setCreature(canvas.getSelectedCreature());
        expandedNeuralNetworkPanel = panel;
        neuralNetworkDialog = dialog;
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dialog.setContentPane(panel);
        dialog.getContentPane().setBackground(BG_MAIN);
        dialog.setMinimumSize(new Dimension(760, 460));
        dialog.setSize(900, 560);
        dialog.setLocationRelativeTo(this);
        dialog.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                if (neuralNetworkDialog == dialog) {
                    neuralNetworkDialog = null;
                    expandedNeuralNetworkPanel = null;
                }
            }
        });
        dialog.setVisible(true);
    }

    private JToggleButton createInspectorToggle(String text, boolean selected) {
        JToggleButton button = new JToggleButton(text, selected);
        button.setUI(new BasicToggleButtonUI());
        button.setFont(new Font(Font.MONOSPACED, Font.BOLD, 10));
        button.setFocusPainted(false);
        button.setOpaque(true);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        styleInspectorToggle(button, selected);
        return button;
    }

    private void styleInspectorToggle(JToggleButton button, boolean selected) {
        button.setBackground(selected ? CHART_BUTTON_ACTIVE : BG_MAIN);
        button.setForeground(selected ? TEXT_PRIMARY : TEXT_MUTED);
        button.setBorder(BorderFactory.createLineBorder(selected ? ACCENT_BLUE : BORDER_COLOR));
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
                modeButtons[i].setBackground(i == mode ? CHART_BUTTON_ACTIVE : CHART_BUTTON_IDLE);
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
            private int cachedPopulationMin = Integer.MIN_VALUE;
            private int cachedPopulationMax = Integer.MIN_VALUE;
            private String populationRangeLabel;
            private long cachedMetricMin = Long.MIN_VALUE;
            private long cachedMetricMax = Long.MIN_VALUE;
            private String metricRangeLabel;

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

                g2.setColor(CHART_GUIDE);
                g2.drawLine(pad, h / 2, w - pad, h / 2);
                drawPopulationSeries(g2, n, w, h, pad, maxVal, 0, ACCENT_GREEN);
                drawPopulationSeries(g2, n, w, h, pad, maxVal, 1, ACCENT_BLUE);
                drawPopulationSeries(g2, n, w, h, pad, maxVal, 2, ACCENT_RED);

                g2.setColor(TEXT_MUTED);
                if (minVal != cachedPopulationMin || dataMaxVal != cachedPopulationMax) {
                    populationRangeLabel = String.format("MIN: %d  MAX: %d", minVal, dataMaxVal);
                    cachedPopulationMin = minVal;
                    cachedPopulationMax = dataMaxVal;
                }
                g2.setFont(CHART_LABEL_FONT);
                g2.drawString(populationRangeLabel, pad + 2, pad + 9);
            }

            private void drawPopulationSeries(Graphics2D g2, int n, int w, int h, int pad,
                                              int maxVal, int series, Color color) {
                g2.setColor(color);
                g2.setStroke(CHART_STROKES[series]);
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

                g2.setColor(CHART_GUIDE);
                g2.drawLine(pad, h / 2, w - pad, h / 2);
                drawMetricSeries(g2, n, w, h, pad, scaleMin, scaleRange, true, ACCENT_BLUE);
                drawMetricSeries(g2, n, w, h, pad, scaleMin, scaleRange, false, ACCENT_RED);

                g2.setColor(TEXT_MUTED);
                long metricMin = Math.round(min * 100.0);
                long metricMax = Math.round(max * 100.0);
                if (metricMin != cachedMetricMin || metricMax != cachedMetricMax) {
                    metricRangeLabel = String.format("MIN: %.2f  MAX: %.2f",
                            metricMin / 100.0, metricMax / 100.0);
                    cachedMetricMin = metricMin;
                    cachedMetricMax = metricMax;
                }
                g2.setFont(CHART_LABEL_FONT);
                g2.drawString(metricRangeLabel, pad + 2, pad + 9);
            }

            private void drawMetricSeries(Graphics2D g2, int n, int w, int h, int pad,
                                          double scaleMin, double scaleRange, boolean herb, Color color) {
                g2.setColor(color);
                g2.setStroke(CHART_STROKES[0]);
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