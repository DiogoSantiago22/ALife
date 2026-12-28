package com.diogo.ui;

import com.diogo.entity.Bush;
import com.diogo.entity.Carcass;
import com.diogo.entity.Creature;
import com.diogo.entity.Diet;
import com.diogo.entity.Plant;
import com.diogo.world.BiomeType;
import com.diogo.world.ClimateSystem;
import com.diogo.world.Season;
import com.diogo.world.TerrainMap;
import com.diogo.world.WeatherState;
import com.diogo.world.World;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.awt.Transparency;
import java.util.List;
import java.util.function.Consumer;

public class WorldCanvas extends JPanel {
    private static final int TERRAIN_PIXELS = 250;
    private static final int MAX_PARTICLES = 180;
    private static final int DUST = 0;
    private static final int POLLEN = 1;
    private static final int LEAF = 2;
    private static final int SNOW = 3;
    private static final int PHASE_TERRAIN = 0;
    private static final int PHASE_PLANTS = 1;
    private static final int PHASE_CARCASSES = 2;
    private static final int PHASE_CREATURES = 3;
    private static final int PHASE_BUSHES = 4;
    private static final int PHASE_OVERLAYS = 5;
    private static final double EMA_ALPHA = 0.15;

    private static final Color BG_COLOR = new Color(17, 19, 23);
    private static final Color GRID_LINE_COLOR = new Color(34, 39, 48);
    private static final Color SELECTION_RING = new Color(250, 204, 21);
    private static final Color DIGESTION_RING = new Color(251, 191, 36, 175);
    private static final Color HYDRATION_RING = new Color(56, 189, 248, 190);
    private static final Color SHADOW = new Color(7, 12, 12, 115);
    private static final Color OUTLINE = new Color(20, 28, 31, 220);
    private static final Color HERB_EAR = new Color(225, 225, 202);
    private static final Color CARN_NOSE = new Color(45, 32, 34);
    private static final Color BUSH_HIGHLIGHT = new Color(116, 145, 83, 125);
    private static final Color BUSH_HIDDEN_HIGHLIGHT = new Color(116, 145, 83, 90);
    private static final Color BUSH_OUTLINE = new Color(20, 28, 31, 52);
    private static final Color BORDER_COLOR = new Color(55, 65, 81);
    private static final Color DROUGHT_TINT = new Color(235, 157, 48, 16);
    private static final Color RAIN_TINT = new Color(180, 210, 235, 48);
    private static final Color ZOOM_BACKGROUND = new Color(12, 15, 19, 205);
    private static final Color ZOOM_TEXT_COLOR = new Color(226, 232, 240, 235);
    private static final Color TOOL_CURSOR_COLOR = new Color(226, 232, 240, 210);
    private static final Color WATER_CURSOR_COLOR = new Color(56, 189, 248, 215);
    private static final Color PLANT_CURSOR_COLOR = new Color(74, 222, 128, 215);
    private static final Font ZOOM_FONT = new Font(Font.MONOSPACED, Font.PLAIN, 11);
    private static final Color VISION_HERB_FILL = new Color(82, 183, 212, 10);
    private static final Color VISION_CARN_FILL = new Color(216, 92, 75, 10);
    private static final Color VISION_HERB_SELECTED = new Color(82, 183, 212, 34);
    private static final Color VISION_CARN_SELECTED = new Color(216, 92, 75, 34);
    private static final Color VISION_HERB_LINE = new Color(82, 183, 212, 130);
    private static final Color VISION_CARN_LINE = new Color(216, 92, 75, 130);
    private static final AlphaComposite SEASON_OVERLAY = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.045f);
    private static final AlphaComposite WINTER_OVERLAY = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.08f);
    private static final AlphaComposite ZOOM_BACKGROUND_COMPOSITE =
            AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.82f);
    private static final Color[] TERRAIN_COLORS = {
            new Color(14, 43, 62), new Color(23, 65, 81), new Color(34, 89, 99),
            new Color(35, 83, 53), new Color(48, 101, 57), new Color(57, 112, 63),
            new Color(91, 94, 55), new Color(105, 101, 58), new Color(121, 106, 64),
            new Color(168, 126, 76), new Color(184, 142, 87), new Color(198, 155, 99)
    };
    private static final Color[] HERB_COAT_COLORS = {
            new Color(61, 93, 49), new Color(67, 100, 51), new Color(73, 107, 53),
            new Color(80, 114, 55), new Color(88, 121, 57), new Color(96, 128, 59),
            new Color(105, 134, 60), new Color(114, 139, 61), new Color(124, 143, 62),
            new Color(135, 145, 63), new Color(146, 146, 64), new Color(158, 148, 67),
            new Color(171, 152, 73), new Color(185, 160, 85), new Color(201, 173, 106),
            new Color(223, 198, 143)
    };
    private static final Color[] CARN_COAT_COLORS = {
            new Color(67, 58, 39), new Color(76, 61, 39), new Color(85, 64, 39),
            new Color(95, 66, 39), new Color(106, 67, 39), new Color(118, 68, 39),
            new Color(130, 68, 39), new Color(142, 69, 40), new Color(154, 71, 41),
            new Color(165, 74, 42), new Color(175, 79, 43), new Color(183, 87, 44),
            new Color(190, 97, 46), new Color(197, 112, 50), new Color(205, 132, 59),
            new Color(214, 158, 77)
    };
    private static final Color[] PLANT_SPRING = {
            new Color(107, 218, 105), new Color(76, 195, 91), new Color(142, 222, 113)
    };
    private static final Color[] PLANT_SUMMER = {
            new Color(75, 190, 77), new Color(94, 211, 76), new Color(165, 201, 72)
    };
    private static final Color[] PLANT_AUTUMN = {
            new Color(187, 153, 70), new Color(150, 143, 59), new Color(199, 123, 53)
    };
    private static final Color[] PLANT_WINTER = {
            new Color(119, 161, 133), new Color(133, 171, 153), new Color(98, 144, 131)
    };
    private static final Color[] BUSH_GREENS = {
            new Color(21, 54, 35, 205), new Color(27, 68, 42, 205),
            new Color(35, 79, 47, 205), new Color(49, 91, 54, 205)
    };
    private static final Color[] BUSH_HIDDEN_GREENS = {
            new Color(21, 54, 35, 148), new Color(27, 68, 42, 148),
            new Color(35, 79, 47, 148), new Color(49, 91, 54, 148)
    };
    private static final Color[] NIGHT_TINTS = new Color[25];
    private static final Color[] CARCASS_COLORS = new Color[32];
    private static final Color[] EXHAUSTION_COLORS = new Color[8];
    private static final Color[] PARTICLE_COLORS = {
            new Color(180, 156, 112, 155), new Color(238, 231, 173, 145),
            new Color(190, 118, 60, 155), new Color(220, 235, 244, 175)
    };
    private static final Color PLANT_FLOWER = Color.WHITE;
    private static final AlphaComposite HIDDEN_COMPOSITE =
            AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.78f);
    private static final BasicStroke FINE_STROKE = new BasicStroke(0.65f);
    private static final BasicStroke BODY_STROKE = new BasicStroke(0.72f,
            BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    private static final BasicStroke PLANT_STROKE = new BasicStroke(0.8f,
            BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    private static final BasicStroke SELECTED_STROKE = new BasicStroke(1.7f);
    private static final BasicStroke TOOL_CURSOR_STROKE = new BasicStroke(1.15f);
    private static final BasicStroke DASHED_STROKE = new BasicStroke(1.0f,
            BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10.0f, new float[]{4.0f, 4.0f}, 0.0f);
    private final double[] phaseEmaMs = new double[6];
    private double paintTotalMs;
    private boolean hasPaintMeasurement;

    static {
        for (int i = 0; i < NIGHT_TINTS.length; i++) {
            NIGHT_TINTS[i] = new Color(12, 21, 43, i);
        }
        for (int i = 0; i < CARCASS_COLORS.length; i++) {
            int alpha = 45 + (i * 5);
            CARCASS_COLORS[i] = new Color(132, 116, 94, Math.min(205, alpha));
        }
        for (int i = 0; i < EXHAUSTION_COLORS.length; i++) {
            EXHAUSTION_COLORS[i] = new Color(219, 171, 106, 65 + i * 18);
        }
    }

    private World world;
    private TerrainMap terrainSource;
    private BufferedImage terrainImage;
    private Creature selectedCreature;
    private MapTool mapTool = MapTool.INSPECT;
    private boolean showGrid = true;
    private boolean showTerrain = true;
    private boolean showBushes = true;
    private boolean showClimateOverlay = true;
    private boolean showAllVisionCones;
    private Consumer<Creature> onSelectionChanged;
    private long lastRenderedTick = -1;
    private long bushCacheTick = Long.MIN_VALUE;
    private boolean[] bushHasHidden = new boolean[0];
    private double viewLeft;
    private double viewTop;
    private double viewRight;
    private double viewBottom;
    private boolean lowDetail;
    private double screenWorldX;
    private double screenWorldY;
    private String zoomLabel = "ZOOM 1.0x | Right-drag pan | R reset";

    private double zoom = 1.0;
    private double camX;
    private double camY;
    private int dragX;
    private int dragY;
    private boolean panning;
    private boolean leftPainting;
    private boolean cursorInside;
    private int cursorScreenX;
    private int cursorScreenY;
    private long lastToolActionNanos;
    private Runnable onMapEdited;

    private static final long TOOL_DRAG_INTERVAL_NANOS = 90_000_000L;

    private final double[] px = new double[MAX_PARTICLES];
    private final double[] py = new double[MAX_PARTICLES];
    private final double[] pvx = new double[MAX_PARTICLES];
    private final double[] pvy = new double[MAX_PARTICLES];
    private final double[] pLife = new double[MAX_PARTICLES];
    private final double[] pMaxLife = new double[MAX_PARTICLES];
    private final int[] pType = new int[MAX_PARTICLES];
    private final int[] pSize = new int[MAX_PARTICLES];
    private long rngState = 0xD1B54A32D192ED03L;
    private long lastParticleTick = Long.MIN_VALUE;
    private int nextParticle;
    private int liveParticleCount;

    private final Ellipse2D.Double reusableEllipse = new Ellipse2D.Double();
    private final Ellipse2D.Double reusableShadow = new Ellipse2D.Double();
    private final Arc2D.Double reusableArc = new Arc2D.Double();
    private final Path2D.Double bodyPath = new Path2D.Double();

    public WorldCanvas(World world) {
        this.world = world;
        this.terrainSource = world.getTerrain();
        this.bushHasHidden = new boolean[Math.max(1, world.getBushes().size())];
        setBackground(BG_COLOR);
        setDoubleBuffered(true);
        installInputBindings();

        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (isPanButton(e)) {
                    panning = true;
                    dragX = e.getX();
                    dragY = e.getY();
                } else if (e.getButton() == MouseEvent.BUTTON1) {
                    cursorInside = true;
                    cursorScreenX = e.getX();
                    cursorScreenY = e.getY();
                    if (mapTool == MapTool.INSPECT) {
                        leftPainting = false;
                        selectCreatureAt(e.getX(), e.getY());
                        if (e.getClickCount() >= 2 && selectedCreature == null) resetCamera();
                    } else {
                        leftPainting = true;
                        applyMapToolAtScreen(e.getX(), e.getY(), true);
                    }
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (isPanButton(e)) panning = false;
                if (e.getButton() == MouseEvent.BUTTON1) leftPainting = false;
            }

            @Override
            public void mouseEntered(MouseEvent e) {
                cursorInside = true;
                cursorScreenX = e.getX();
                cursorScreenY = e.getY();
                if (mapTool != MapTool.INSPECT) repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                cursorInside = false;
                repaint();
            }
        });

        addMouseMotionListener(new MouseAdapter() {
            @Override
            public void mouseDragged(MouseEvent e) {
                cursorInside = true;
                cursorScreenX = e.getX();
                cursorScreenY = e.getY();
                if (!panning) {
                    if (leftPainting && mapTool != MapTool.INSPECT
                            && (e.getModifiersEx() & MouseEvent.BUTTON1_DOWN_MASK) != 0) {
                        applyMapToolAtScreen(e.getX(), e.getY(), false);
                    } else if (mapTool != MapTool.INSPECT) {
                        repaint();
                    }
                    return;
                }
                double scale = getScale() * zoom;
                if (scale <= 0.0) return;
                camX -= (e.getX() - dragX) / scale;
                camY -= (e.getY() - dragY) / scale;
                dragX = e.getX();
                dragY = e.getY();
                clampCamera();
                repaint();
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                cursorInside = true;
                cursorScreenX = e.getX();
                cursorScreenY = e.getY();
                if (mapTool != MapTool.INSPECT) repaint();
            }
        });

        addMouseWheelListener(e -> zoomAt(e.getX(), e.getY(), e.getPreciseWheelRotation()));
    }

    private void installInputBindings() {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke('R'), "reset-camera");
        getActionMap().put("reset-camera", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                resetCamera();
            }
        });
    }

    private static boolean isPanButton(MouseEvent e) {
        return e.getButton() == MouseEvent.BUTTON2 || e.getButton() == MouseEvent.BUTTON3;
    }

    public void setWorld(World world) {
        this.world = world;
        this.terrainSource = null;
        this.terrainImage = null;
        this.lastRenderedTick = -1;
        this.bushCacheTick = Long.MIN_VALUE;
        this.bushHasHidden = new boolean[Math.max(1, world.getBushes().size())];
        this.selectedCreature = null;
        this.zoom = 1.0;
        this.camX = 0.0;
        this.camY = 0.0;
        clearParticles();
        if (onSelectionChanged != null) onSelectionChanged.accept(null);
        repaint();
    }

    public void setShowGrid(boolean showGrid) {
        this.showGrid = showGrid;
        repaint();
    }

    public void setShowTerrain(boolean showTerrain) {
        this.showTerrain = showTerrain;
        repaint();
    }

    public void setShowBushes(boolean showBushes) {
        this.showBushes = showBushes;
        bushCacheTick = Long.MIN_VALUE;
        repaint();
    }

    public void setShowClimateOverlay(boolean showClimateOverlay) {
        this.showClimateOverlay = showClimateOverlay;
        repaint();
    }

    public void setShowAllVisionCones(boolean showAllVisionCones) {
        this.showAllVisionCones = showAllVisionCones;
        repaint();
    }

    public void setOnSelectionChanged(Consumer<Creature> listener) {
        this.onSelectionChanged = listener;
    }

    public void setOnMapEdited(Runnable listener) {
        this.onMapEdited = listener;
    }

    public void setMapTool(MapTool mapTool) {
        if (mapTool == null) throw new IllegalArgumentException("A ferramenta do mapa é obrigatória");
        this.mapTool = mapTool;
        leftPainting = false;
        repaint();
    }

    public MapTool getMapTool() {
        return mapTool;
    }

    public Creature getSelectedCreature() {
        return selectedCreature;
    }

    public double getPaintTotalMs() { return paintTotalMs; }

    public String getPaintBreakdown(double telemetryMs, double simMs) {
        return String.format(java.util.Locale.US,
                "paint=%.2fms (terr=%.2f plant=%.2f carc=%.2f creat=%.2f bush=%.2f ovl=%.2f) | tel=%.2fms | sim=%.2fms",
                paintTotalMs, phaseEmaMs[PHASE_TERRAIN], phaseEmaMs[PHASE_PLANTS],
                phaseEmaMs[PHASE_CARCASSES], phaseEmaMs[PHASE_CREATURES],
                phaseEmaMs[PHASE_BUSHES],
                phaseEmaMs[PHASE_OVERLAYS], telemetryMs, simMs);
    }

    private void selectCreatureAt(int mouseX, int mouseY) {
        if (!screenToWorld(mouseX, mouseY)) return;
        double worldX = screenWorldX;
        double worldY = screenWorldY;
        Creature closest = null;
        double bestDistSq = 25.0 * 25.0;
        List<Creature> creatures = world.getCreatures();
        for (int i = 0; i < creatures.size(); i++) {
            Creature c = creatures.get(i);
            if (!c.isAlive()) continue;
            double dx = toroidalDelta(c.getX() - worldX, world.getWidth());
            double dy = toroidalDelta(c.getY() - worldY, world.getHeight());
            double distSq = dx * dx + dy * dy;
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                closest = c;
            }
        }
        selectedCreature = closest;
        if (onSelectionChanged != null) onSelectionChanged.accept(closest);
        repaint();
    }

    private void applyMapToolAtScreen(int mouseX, int mouseY, boolean immediate) {
        long now = System.nanoTime();
        if (!immediate && now - lastToolActionNanos < TOOL_DRAG_INTERVAL_NANOS) {
            repaint();
            return;
        }
        lastToolActionNanos = now;
        if (!screenToWorld(mouseX, mouseY)) {
            repaint();
            return;
        }
        boolean changed = switch (mapTool) {
            case INSPECT -> false;
            case PLANT -> world.addPlantAt(screenWorldX, screenWorldY);
            case HERBIVORE -> world.addHerbivoreAt(screenWorldX, screenWorldY);
            case CARNIVORE -> world.addCarnivoreAt(screenWorldX, screenWorldY);
            case BUSH -> world.addBushAt(screenWorldX, screenWorldY);
            case WATER -> world.paintWaterAt(screenWorldX, screenWorldY,
                    world.getTerrain().getCellSize() * 1.5);
        };
        if (changed) {
            if (mapTool == MapTool.WATER) {
                terrainImage = null;
            } else if (mapTool == MapTool.BUSH) {
                bushCacheTick = Long.MIN_VALUE;
                if (bushHasHidden.length < world.getBushes().size()) {
                    bushHasHidden = new boolean[world.getBushes().size()];
                }
            }
            if (onMapEdited != null) onMapEdited.run();
        }
        repaint();
    }

    private static double toroidalDelta(double delta, double size) {
        if (delta > size * 0.5) return delta - size;
        if (delta < -size * 0.5) return delta + size;
        return delta;
    }

    private double getScale() {
        if (world == null || world.getWidth() <= 0.0 || world.getHeight() <= 0.0) return 1.0;
        double sx = (getWidth() - 2.0) / world.getWidth();
        double sy = (getHeight() - 2.0) / world.getHeight();
        return Math.max(0.0001, Math.min(sx, sy));
    }

    private double getOffsetX(double scale) {
        return (getWidth() - world.getWidth() * scale) * 0.5;
    }

    private double getOffsetY(double scale) {
        return (getHeight() - world.getHeight() * scale) * 0.5;
    }

    private boolean screenToWorld(int screenX, int screenY) {
        double fitScale = getScale();
        double scaled = fitScale * zoom;
        double offsetX = getOffsetX(fitScale);
        double offsetY = getOffsetY(fitScale);
        double x = camX + (screenX - offsetX) / scaled;
        double y = camY + (screenY - offsetY) / scaled;
        double viewW = (getWidth() - 2.0 * offsetX) / scaled;
        double viewH = (getHeight() - 2.0 * offsetY) / scaled;
        if (screenX < offsetX || screenY < offsetY
                || screenX > offsetX + viewW * scaled
                || screenY > offsetY + viewH * scaled) return false;
        screenWorldX = wrap(x, world.getWidth());
        screenWorldY = wrap(y, world.getHeight());
        return true;
    }

    private void zoomAt(int screenX, int screenY, double wheelRotation) {
        if (world == null) return;
        double fitScale = getScale();
        double offsetX = getOffsetX(fitScale);
        double offsetY = getOffsetY(fitScale);
        double oldScale = fitScale * zoom;
        double anchorX = camX + (screenX - offsetX) / oldScale;
        double anchorY = camY + (screenY - offsetY) / oldScale;
        double nextZoom = Math.clamp(zoom * Math.pow(1.12, -wheelRotation), 1.0, 4.5);
        if (nextZoom == zoom) return;
        zoom = nextZoom;
        zoomLabel = String.format("ZOOM %.1fx | Right-drag pan | R reset", zoom);
        double newScale = fitScale * zoom;
        camX = anchorX - (screenX - offsetX) / newScale;
        camY = anchorY - (screenY - offsetY) / newScale;
        clampCamera();
        repaint();
    }

    private void resetCamera() {
        zoom = 1.0;
        zoomLabel = "ZOOM 1.0x | Right-drag pan | R reset";
        camX = 0.0;
        camY = 0.0;
        repaint();
    }

    private void clampCamera() {
        if (world == null) return;
        double fitScale = getScale();
        double offsetX = getOffsetX(fitScale);
        double offsetY = getOffsetY(fitScale);
        double viewW = (getWidth() - 2.0 * offsetX) / (fitScale * zoom);
        double viewH = (getHeight() - 2.0 * offsetY) / (fitScale * zoom);
        camX = Math.clamp(camX, 0.0, Math.max(0.0, world.getWidth() - viewW));
        camY = Math.clamp(camY, 0.0, Math.max(0.0, world.getHeight() - viewH));
    }

    private static double wrap(double value, double size) {
        double wrapped = value % size;
        return wrapped < 0.0 ? wrapped + size : wrapped;
    }

    @Override
    protected void paintComponent(Graphics g) {
        long paintStart = System.nanoTime();
        super.paintComponent(g);
        if (world == null) return;
        long tick = world.getTickCount();
        long phaseStart = System.nanoTime();
        if (tick < lastRenderedTick || terrainSource != world.getTerrain() || terrainImage == null) {
            terrainSource = world.getTerrain();
            terrainImage = createTerrainImage(terrainSource, world.getWidth(), world.getHeight());
            lastParticleTick = Long.MIN_VALUE;
            bushCacheTick = Long.MIN_VALUE;
            clearParticles();
        }

        Graphics2D g2 = (Graphics2D) g.create();
        List<Creature> creatures = world.getCreatures();
        lowDetail = zoom < 1.35 && creatures.size() > 400;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                lowDetail ? RenderingHints.VALUE_ANTIALIAS_OFF : RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        double fitScale = getScale();
        double offsetX = getOffsetX(fitScale);
        double offsetY = getOffsetY(fitScale);
        double w = world.getWidth();
        double h = world.getHeight();
        double viewW = w / zoom;
        double viewH = h / zoom;
        viewLeft = camX;
        viewTop = camY;
        viewRight = camX + viewW;
        viewBottom = camY + viewH;
        g2.setColor(BG_COLOR);
        g2.fillRect(0, 0, getWidth(), getHeight());
        g2.clipRect((int) Math.floor(offsetX), (int) Math.floor(offsetY),
                (int) Math.ceil(w * fitScale), (int) Math.ceil(h * fitScale));
        g2.translate(offsetX, offsetY);
        g2.scale(fitScale * zoom, fitScale * zoom);
        g2.translate(-camX, -camY);
        g2.clipRect((int) viewLeft, (int) viewTop,
                (int) Math.ceil(viewW), (int) Math.ceil(viewH));

        g2.setColor(TERRAIN_COLORS[0]);
        g2.fillRect(0, 0, (int) w, (int) h);
        if (showTerrain && terrainImage != null) {
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g2.drawImage(terrainImage, 0, 0, (int) w, (int) h, null);
            drawWaterGlints(g2, w, h, tick);
        }
        updatePaintPhase(PHASE_TERRAIN, phaseStart);

        long overlayStart = System.nanoTime();
        updateParticles(tick);
        if (showClimateOverlay) drawClimateOverlay(g2, w, h);
        if (showGrid) drawSpatialGrid(g2, w, h, world.getGridCellSize());

        if (showAllVisionCones) {
            for (int i = 0; i < creatures.size(); i++) {
                Creature c = creatures.get(i);
                if (c.isAlive() && isVisibleToroidal(c.getX(), c.getY(),
                        c.getFrontRadius() * world.getClimate().getVisionRangeMultiplier()
                                * world.getClimate().getDayNightVisionMultiplier(),
                        w, h)) drawVisionField(g2, c, false);
            }
        }
        if (selectedCreature != null && selectedCreature.isAlive()
                && isVisibleToroidal(selectedCreature.getX(), selectedCreature.getY(),
                selectedCreature.getFrontRadius() * world.getClimate().getVisionRangeMultiplier()
                        * world.getClimate().getDayNightVisionMultiplier(), w, h)) {
            drawVisionField(g2, selectedCreature, true);
        }
        long overlayNanos = System.nanoTime() - overlayStart;

        phaseStart = System.nanoTime();
        drawPlants(g2);
        updatePaintPhase(PHASE_PLANTS, phaseStart);
        phaseStart = System.nanoTime();
        drawCarcasses(g2, w, h);
        updatePaintPhase(PHASE_CARCASSES, phaseStart);
        phaseStart = System.nanoTime();
        drawParticles(g2, w, h);
        long particleNanos = System.nanoTime() - phaseStart;
        phaseStart = System.nanoTime();
        drawCreatureShadows(g2, creatures, w, h);
        drawCreatureBodies(g2, creatures, w, h, tick);
        updatePaintPhase(PHASE_CREATURES, phaseStart);
        phaseStart = System.nanoTime();
        if (showBushes) {
            ensureBushCache();
            Shape previousClip = g2.getClip();
            g2.clipRect(0, 0, (int) w, (int) h);
            drawBushes(g2, w, h);
            g2.setClip(previousClip);
        }
        updatePaintPhase(PHASE_BUSHES, phaseStart);

        phaseStart = System.nanoTime();
        drawWorldBorder(g2, w, h);
        long borderNanos = System.nanoTime() - phaseStart;

        lastRenderedTick = tick;
        g2.dispose();
        long hintNanos = 0L;
        if (zoom > 1.01) {
            phaseStart = System.nanoTime();
            drawZoomHint((Graphics2D) g);
            hintNanos = System.nanoTime() - phaseStart;
        }
        long cursorNanos = 0L;
        if (mapTool != MapTool.INSPECT && cursorInside) {
            phaseStart = System.nanoTime();
            drawToolCursor((Graphics2D) g);
            cursorNanos = System.nanoTime() - phaseStart;
        }
        updatePaintPhaseElapsed(PHASE_OVERLAYS,
                overlayNanos + particleNanos + borderNanos + hintNanos + cursorNanos);

        long paintEnd = System.nanoTime();
        double elapsedMs = (paintEnd - paintStart) / 1_000_000.0;
        paintTotalMs = hasPaintMeasurement
                ? paintTotalMs * (1.0 - EMA_ALPHA) + elapsedMs * EMA_ALPHA : elapsedMs;
        hasPaintMeasurement = true;
    }

    private void updatePaintPhase(int phase, long startNanos) {
        updatePaintPhaseElapsed(phase, System.nanoTime() - startNanos);
    }

    private void updatePaintPhaseElapsed(int phase, long elapsedNanos) {
        double elapsedMs = elapsedNanos / 1_000_000.0;
        phaseEmaMs[phase] = phaseEmaMs[phase] == 0.0 ? elapsedMs
                : phaseEmaMs[phase] * (1.0 - EMA_ALPHA) + elapsedMs * EMA_ALPHA;
    }

    private boolean isVisibleToroidal(double x, double y, double margin, double width, double height) {
        if (zoom <= 1.01) return true;
        for (int wy = -1; wy <= 1; wy++) {
            double cy = y + wy * height;
            if (cy + margin < viewTop || cy - margin > viewBottom) continue;
            for (int wx = -1; wx <= 1; wx++) {
                double cx = x + wx * width;
                if (cx + margin >= viewLeft && cx - margin <= viewRight) return true;
            }
        }
        return false;
    }

    private BufferedImage createTerrainImage(TerrainMap terrain, double width, double height) {
        GraphicsConfiguration configuration = getGraphicsConfiguration();
        BufferedImage image = configuration == null
                ? new BufferedImage(TERRAIN_PIXELS, TERRAIN_PIXELS, BufferedImage.TYPE_INT_RGB)
                : configuration.createCompatibleImage(TERRAIN_PIXELS, TERRAIN_PIXELS, Transparency.OPAQUE);
        double blockW = width / TERRAIN_PIXELS;
        double blockH = height / TERRAIN_PIXELS;
        for (int py = 0; py < TERRAIN_PIXELS; py++) {
            double wy = (py + 0.5) * blockH;
            for (int px = 0; px < TERRAIN_PIXELS; px++) {
                double wx = (px + 0.5) * blockW;
                BiomeType biome = terrain.getBiomeAt(wx, wy);
                boolean shore = biome == BiomeType.WATER && hasLandNeighbor(terrain, wx, wy, blockW, blockH, width, height);
                long hash = hash(px, py);
                int colorIndex;
                switch (biome) {
                    case WATER -> colorIndex = shore ? 1 + (int) (hash & 1L) : (int) (hash & 1L);
                    case FERTILE -> colorIndex = 3 + (int) ((hash >>> 2) % 3);
                    case PLAINS -> colorIndex = 6 + (int) ((hash >>> 3) % 3);
                    case DESERT -> colorIndex = 9 + (int) ((hash >>> 4) % 3);
                    default -> colorIndex = 0;
                }
                if (shore && (hash & 7L) == 0L) colorIndex = 8;
                if (biome == BiomeType.FERTILE && (hash & 15L) == 0L) colorIndex = 5;
                if (biome == BiomeType.DESERT && (hash & 15L) == 0L) colorIndex = 11;
                image.setRGB(px, py, TERRAIN_COLORS[colorIndex].getRGB());
            }
        }
        return image;
    }

    private static boolean hasLandNeighbor(TerrainMap terrain, double x, double y,
                                           double blockW, double blockH, double width, double height) {
        return terrain.getBiomeAt(wrap(x - blockW, width), y) != BiomeType.WATER
                || terrain.getBiomeAt(wrap(x + blockW, width), y) != BiomeType.WATER
                || terrain.getBiomeAt(x, wrap(y - blockH, height)) != BiomeType.WATER
                || terrain.getBiomeAt(x, wrap(y + blockH, height)) != BiomeType.WATER;
    }

    private static long hash(int x, int y) {
        long value = ((long) x * 0x9E3779B97F4A7C15L) ^ ((long) y * 0xC2B2AE3D27D4EB4FL);
        value ^= value >>> 30;
        value *= 0xBF58476D1CE4E5B9L;
        value ^= value >>> 27;
        value *= 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }

    private void drawWaterGlints(Graphics2D g2, double width, double height, long tick) {
        g2.setColor(TERRAIN_COLORS[2]);
        long phase = tick / 9;
        for (int i = 0; i < 95; i++) {
            int x = (int) Math.floorMod(hash(i * 31, i * 17) + phase * 7, (long) width);
            int y = (int) Math.floorMod(hash(i * 13, i * 43) + phase * 3, (long) height);
            if (isVisibleToroidal(x, y, 2.0, width, height)
                    && terrainSource.getBiomeAt(x, y) == BiomeType.WATER) g2.fillRect(x, y, 2, 1);
        }
    }

    private void drawClimateOverlay(Graphics2D g2, double width, double height) {
        ClimateSystem climate = world.getClimate();
        Season season = climate.getCurrentSeason();
        Color tint = switch (season) {
            case SPRING -> TERRAIN_COLORS[3];
            case SUMMER -> TERRAIN_COLORS[10];
            case AUTUMN -> TERRAIN_COLORS[8];
            case WINTER -> TERRAIN_COLORS[2];
        };
        if (season != Season.SPRING) {
            g2.setColor(tint);
            g2.setComposite(season == Season.WINTER ? WINTER_OVERLAY : SEASON_OVERLAY);
            g2.fillRect(0, 0, (int) width, (int) height);
            g2.setComposite(AlphaComposite.SrcOver);
        }
        if (climate.getCurrentWeather() == WeatherState.DROUGHT) {
            g2.setColor(DROUGHT_TINT);
            g2.fillRect(0, 0, (int) width, (int) height);
        } else if (climate.getCurrentWeather() == WeatherState.RAIN) {
            g2.setColor(RAIN_TINT);
            int tickX = (int) (world.getTickCount() % 53);
            int tickY = (int) (world.getTickCount() % 47);
            int visibleWidth = Math.max(1, (int) Math.ceil(viewRight - viewLeft) + 24);
            int visibleHeight = Math.max(1, (int) Math.ceil(viewBottom - viewTop) + 24);
            int baseX = (int) Math.floor(viewLeft) - 12;
            int baseY = (int) Math.floor(viewTop) - 12;
            for (int i = 0; i < 160; i++) {
                int x = baseX + Math.floorMod((i * 67) + (tickX * 3), visibleWidth);
                int y = baseY + Math.floorMod((i * 43) + (tickY * 2), visibleHeight);
                g2.drawLine(x, y, x - 5, y + 12);
            }
        }
        int nightIndex = Math.clamp((int) Math.round((1.0 - climate.getLightLevel()) * 24.0), 0, 24);
        if (nightIndex > 0) {
            g2.setColor(NIGHT_TINTS[nightIndex]);
            g2.fillRect(0, 0, (int) width, (int) height);
        }
    }

    private void drawPlants(Graphics2D g2) {
        Season season = world.getClimate().getCurrentSeason();
        Color[] palette = switch (season) {
            case SPRING -> PLANT_SPRING;
            case SUMMER -> PLANT_SUMMER;
            case AUTUMN -> PLANT_AUTUMN;
            case WINTER -> PLANT_WINTER;
        };
        List<Plant> plants = world.getPlants();
        g2.setStroke(PLANT_STROKE);
        double width = world.getWidth();
        double height = world.getHeight();
        g2.setColor(SHADOW);
        for (int i = 0; i < plants.size(); i++) {
            Plant plant = plants.get(i);
            if (!plant.isAlive() || !isVisibleToroidal(plant.getX(), plant.getY(),
                    plant.getRadius() * 1.5, width, height)) continue;
            double r = Math.max(1.3, plant.getRadius() * 0.78);
            boolean left = plant.getX() < r;
            boolean right = plant.getX() + r > width;
            boolean top = plant.getY() < r;
            boolean bottom = plant.getY() + r > height;
            for (int wy = -1; wy <= 1; wy++) {
                if ((wy < 0 && !bottom) || (wy > 0 && !top)) continue;
                for (int wx = -1; wx <= 1; wx++) {
                    if ((wx < 0 && !right) || (wx > 0 && !left)) continue;
                    drawPlantShadow(g2, plant.getX() + wx * width, plant.getY() + wy * height, r);
                }
            }
        }

        for (int i = 0; i < plants.size(); i++) {
            Plant plant = plants.get(i);
            if (!plant.isAlive() || !isVisibleToroidal(plant.getX(), plant.getY(),
                    plant.getRadius() * 1.5, width, height)) continue;
            double r = Math.max(1.3, plant.getRadius() * 0.78);
            long seed = plantHash(plant);
            boolean left = plant.getX() < r;
            boolean right = plant.getX() + r > width;
            boolean top = plant.getY() < r;
            boolean bottom = plant.getY() + r > height;
            for (int wy = -1; wy <= 1; wy++) {
                if ((wy < 0 && !bottom) || (wy > 0 && !top)) continue;
                for (int wx = -1; wx <= 1; wx++) {
                    if ((wx < 0 && !right) || (wx > 0 && !left)) continue;
                    drawPlantBody(g2, plant.getX() + wx * width, plant.getY() + wy * height,
                            r, seed, palette, season);
                }
            }
        }
    }

    private void drawPlantShadow(Graphics2D g2, double x, double y, double radius) {
        reusableShadow.setFrame(x - radius, y + radius * 0.2, radius * 2.0, radius * 0.65);
        g2.fill(reusableShadow);
    }

    private void drawPlantBody(Graphics2D g2, double x, double y, double radius,
                               long seed, Color[] palette, Season season) {
        g2.setColor(palette[(int) Math.floorMod(seed, (long) palette.length)]);
        reusableEllipse.setFrame(x - radius * 0.8, y - radius * 0.45, radius * 1.25, radius * 1.15);
        g2.fill(reusableEllipse);
        reusableEllipse.setFrame(x - radius * 0.12, y - radius * 0.95, radius, radius * 1.25);
        g2.fill(reusableEllipse);
        if (!lowDetail) {
            reusableEllipse.setFrame(x + radius * 0.38, y - radius * 0.28, radius * 0.8, radius * 0.9);
            g2.fill(reusableEllipse);
            g2.setColor(OUTLINE);
            g2.drawLine((int) x, (int) y + 1, (int) (x + radius * 0.05),
                    (int) (y - radius * 0.75));
        }
        if (!lowDetail && (seed & 15L) == 0L && season == Season.SPRING) {
            g2.setColor(PLANT_FLOWER);
            g2.fillRect((int) (x + radius * 0.45), (int) (y - radius * 0.72), 2, 2);
        } else if (!lowDetail && (seed & 15L) == 0L && season == Season.SUMMER) {
            g2.setColor(PLANT_SUMMER[2]);
            g2.fillRect((int) (x + radius * 0.42), (int) (y - radius * 0.65), 2, 2);
        }
    }

    private static long plantHash(Plant plant) {
        return hash((int) Math.floor(plant.getX() * 13.0), (int) Math.floor(plant.getY() * 17.0));
    }

    private void drawCarcasses(Graphics2D g2, double width, double height) {
        Shape previousClip = g2.getClip();
        g2.clipRect(0, 0, (int) width, (int) height);
        List<Carcass> carcasses = world.getCarcasses();
        for (int i = 0; i < carcasses.size(); i++) {
            Carcass carcass = carcasses.get(i);
            if (carcass.isExpired() || !isVisibleToroidal(carcass.getX(), carcass.getY(),
                    4.0, width, height)) continue;
            double ratio = carcass.getDecayTicksRemaining() / (double) carcass.getMaxDecayTicks();
            int colorIndex = Math.clamp((int) (ratio * (CARCASS_COLORS.length - 1)), 0,
                    CARCASS_COLORS.length - 1);
            g2.setColor(CARCASS_COLORS[colorIndex]);
            boolean left = carcass.getX() < 4.0;
            boolean right = carcass.getX() + 4.0 > width;
            boolean top = carcass.getY() < 4.0;
            boolean bottom = carcass.getY() + 4.0 > height;
            for (int wy = -1; wy <= 1; wy++) {
                if ((wy < 0 && !bottom) || (wy > 0 && !top)) continue;
                for (int wx = -1; wx <= 1; wx++) {
                    if ((wx < 0 && !right) || (wx > 0 && !left)) continue;
                    drawCarcassMark(g2, carcass.getX() + wx * width,
                            carcass.getY() + wy * height);
                }
            }
        }
        g2.setClip(previousClip);
    }

    private void drawCarcassMark(Graphics2D g2, double x, double y) {
        g2.drawLine((int) x - 3, (int) y, (int) x + 3, (int) y);
        g2.drawLine((int) x - 2, (int) y - 2, (int) x + 2, (int) y + 2);
        g2.drawLine((int) x - 2, (int) y + 2, (int) x + 2, (int) y - 2);
    }

    private void drawBushes(Graphics2D g2, double width, double height) {
        List<Bush> bushes = world.getBushes();
        g2.setStroke(FINE_STROKE);
        for (int i = 0; i < bushes.size(); i++) {
            Bush bush = bushes.get(i);
            double radius = bush.getRadius();
            if (!isVisibleToroidal(bush.getX(), bush.getY(), radius * 2.0, width, height)) continue;
            boolean crossesLeft = bush.getX() - radius < 0.0;
            boolean crossesRight = bush.getX() + radius > width;
            boolean crossesTop = bush.getY() - radius < 0.0;
            boolean crossesBottom = bush.getY() + radius > height;
            boolean hidesCreature = bushHasHidden[i];
            Color[] greens = hidesCreature ? BUSH_HIDDEN_GREENS : BUSH_GREENS;
            for (int wrapY = -1; wrapY <= 1; wrapY++) {
                if ((wrapY < 0 && !crossesBottom) || (wrapY > 0 && !crossesTop)) continue;
                double cy = bush.getY() + wrapY * height;
                for (int wrapX = -1; wrapX <= 1; wrapX++) {
                    if ((wrapX < 0 && !crossesRight) || (wrapX > 0 && !crossesLeft)) continue;
                    double cx = bush.getX() + wrapX * width;
                    g2.setColor(SHADOW);
                    reusableShadow.setFrame(cx - radius * 0.82, cy + radius * 0.35,
                            radius * 1.75, radius * 0.62);
                    g2.fill(reusableShadow);
                    g2.setColor(BUSH_OUTLINE);
                    reusableEllipse.setFrame(cx - radius, cy - radius, radius * 2.0, radius * 2.0);
                    g2.draw(reusableEllipse);
                    for (int lobe = 0; lobe < 5; lobe++) {
                        double angle = (Math.PI * 2.0 * lobe) / 5.0;
                        double offsetX = Math.cos(angle) * radius * 0.34;
                        double offsetY = Math.sin(angle) * radius * 0.29;
                        double lobeRadius = radius * (lobe == 0 ? 0.57 : 0.49);
                        g2.setColor(greens[lobe % greens.length]);
                        reusableEllipse.setFrame(cx + offsetX - lobeRadius,
                                cy + offsetY - lobeRadius * 0.82,
                                lobeRadius * 2.0, lobeRadius * 1.72);
                        g2.fill(reusableEllipse);
                    }
                    g2.setColor(hidesCreature ? BUSH_HIDDEN_HIGHLIGHT : BUSH_HIGHLIGHT);
                    reusableEllipse.setFrame(cx - radius * 0.42, cy - radius * 0.47,
                            radius * 0.54, radius * 0.18);
                    g2.fill(reusableEllipse);
                }
            }
        }
    }

    private void ensureBushCache() {
        if (bushCacheTick == world.getTickCount()) return;
        List<Bush> bushes = world.getBushes();
        List<Creature> creatures = world.getCreatures();
        if (bushHasHidden.length < bushes.size()) bushHasHidden = new boolean[bushes.size()];
        for (int i = 0; i < bushes.size(); i++) bushHasHidden[i] = false;
        for (int i = 0; i < creatures.size(); i++) {
            Creature c = creatures.get(i);
            if (!c.isAlive() || !c.isHidden()) continue;
            for (int j = 0; j < bushes.size(); j++) {
                if (bushHasHidden[j]) continue;
                Bush bush = bushes.get(j);
                double dx = toroidalDelta(c.getX() - bush.getX(), world.getWidth());
                double dy = toroidalDelta(c.getY() - bush.getY(), world.getHeight());
                if (dx * dx + dy * dy <= bush.getRadius() * bush.getRadius()) {
                    bushHasHidden[j] = true;
                }
            }
        }
        bushCacheTick = world.getTickCount();
    }

    private void drawSpatialGrid(Graphics2D g2, double width, double height, double cellSize) {
        g2.setColor(GRID_LINE_COLOR);
        g2.setStroke(FINE_STROKE);
        int cols = (int) Math.ceil(width / cellSize);
        int rows = (int) Math.ceil(height / cellSize);
        for (int col = 1; col < cols; col++) {
            int x = (int) (col * cellSize);
            g2.drawLine(x, 0, x, (int) height);
        }
        for (int row = 1; row < rows; row++) {
            int y = (int) (row * cellSize);
            g2.drawLine(0, y, (int) width, y);
        }
    }

    private void drawVisionField(Graphics2D g2, Creature c, boolean highlighted) {
        boolean herbivore = c.getDiet() == Diet.HERBIVORE;
        double visionMultiplier = world.getClimate().getVisionRangeMultiplier()
                * world.getClimate().getDayNightVisionMultiplier();
        double radius = c.getFrontRadius() * visionMultiplier;
        double proximity = c.getProximityRadius() * visionMultiplier;
        reusableArc.setArc(c.getX() - radius, c.getY() - radius, radius * 2.0, radius * 2.0,
                -Math.toDegrees(c.getAngle() + c.getFrontHalfAngle()),
                Math.toDegrees(c.getFrontHalfAngle() * 2.0), Arc2D.PIE);
        g2.setColor(herbivore
                ? (highlighted ? VISION_HERB_SELECTED : VISION_HERB_FILL)
                : (highlighted ? VISION_CARN_SELECTED : VISION_CARN_FILL));
        g2.fill(reusableArc);
        if (highlighted) {
            g2.setColor(herbivore ? VISION_HERB_LINE : VISION_CARN_LINE);
            g2.setStroke(FINE_STROKE);
            g2.draw(reusableArc);
            reusableEllipse.setFrame(c.getX() - proximity, c.getY() - proximity,
                    proximity * 2.0, proximity * 2.0);
            g2.setStroke(DASHED_STROKE);
            g2.draw(reusableEllipse);
        }
    }

    private void drawCreatureShadows(Graphics2D g2, List<Creature> creatures,
                                     double width, double height) {
        g2.setColor(SHADOW);
        for (int i = 0; i < creatures.size(); i++) {
            Creature c = creatures.get(i);
            if (!c.isAlive() || !isVisibleToroidal(c.getX(), c.getY(),
                    c.getEffectiveRadius() * 2.0, width, height)) continue;
            double radius = c.getEffectiveRadius();
            double margin = radius * 1.8;
            boolean left = c.getX() < margin;
            boolean right = c.getX() + margin > width;
            boolean top = c.getY() < margin;
            boolean bottom = c.getY() + margin > height;
            for (int wy = -1; wy <= 1; wy++) {
                if ((wy < 0 && !bottom) || (wy > 0 && !top)) continue;
                for (int wx = -1; wx <= 1; wx++) {
                    if ((wx < 0 && !right) || (wx > 0 && !left)) continue;
                    double x = c.getX() + wx * width;
                    double y = c.getY() + wy * height;
                    reusableShadow.setFrame(x - radius * 0.82 + 2.0,
                            y - radius * 0.35 + 3.0, radius * 1.75, radius * 0.9);
                    g2.fill(reusableShadow);
                }
            }
        }
    }

    private void drawCreatureBodies(Graphics2D g2, List<Creature> creatures,
                                    double width, double height, long tick) {
        g2.setComposite(AlphaComposite.SrcOver);
        drawCreatureBodiesPass(g2, creatures, width, height, tick, false);
        g2.setComposite(HIDDEN_COMPOSITE);
        drawCreatureBodiesPass(g2, creatures, width, height, tick, true);
        g2.setComposite(AlphaComposite.SrcOver);
    }

    private void drawCreatureBodiesPass(Graphics2D g2, List<Creature> creatures,
                                        double width, double height, long tick, boolean hidden) {
        for (int i = 0; i < creatures.size(); i++) {
            Creature c = creatures.get(i);
            if (!c.isAlive() || c.isHidden() != hidden
                    || !isVisibleToroidal(c.getX(), c.getY(),
                    c.getEffectiveRadius() * 2.0, width, height)) continue;
            drawCreatureToroidal(g2, c, c == selectedCreature, width, height, tick);
        }
    }

    private void drawCreatureToroidal(Graphics2D g2, Creature c, boolean selected,
                                      double width, double height, long tick) {
        double radius = c.getEffectiveRadius() * 1.8;
        boolean left = c.getX() < radius;
        boolean right = c.getX() + radius > width;
        boolean top = c.getY() < radius;
        boolean bottom = c.getY() + radius > height;
        for (int wy = -1; wy <= 1; wy++) {
            if ((wy < 0 && !bottom) || (wy > 0 && !top)) continue;
            for (int wx = -1; wx <= 1; wx++) {
                if ((wx < 0 && !right) || (wx > 0 && !left)) continue;
                drawCreature(g2, c, selected, c.getX() + wx * width, c.getY() + wy * height, tick);
            }
        }
    }

    private void drawCreature(Graphics2D g2, Creature c, boolean selected,
                              double x, double y, long tick) {
        double radius = c.getEffectiveRadius();
        double throttle = c.getThrottle();
        double phase = throttle <= 0.02 ? 0.0 : Math.sin(tick * (0.18 + throttle * 0.34)
                + c.getId() * 1.618);
        double stride = phase * throttle * radius * (c.getDiet() == Diet.HERBIVORE ? 0.22 : 0.34);
        boolean herbivore = c.getDiet() == Diet.HERBIVORE;
        Color[] palette = herbivore ? HERB_COAT_COLORS : CARN_COAT_COLORS;
        int colorIndex = (int) Math.round(c.getCoatTone() * (palette.length - 1));
        Color bodyColor = palette[colorIndex];
        double angle = c.getAngle();
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);

        bodyPath.reset();
        if (herbivore) {
            bodyMoveTo(x, y, cos, sin, radius * 1.20, 0.0);
            bodyCurveTo(x, y, cos, sin, radius * 1.12, -radius * 0.78,
                    -radius * 0.42, -radius * 0.88, -radius * 0.86, -radius * 0.30);
            bodyCurveTo(x, y, cos, sin, -radius * 1.04, 0.0,
                    -radius * 0.86, radius * 0.30, -radius * 0.52, radius * 0.48);
            bodyCurveTo(x, y, cos, sin, radius * 0.18, radius * 0.83,
                    radius * 1.00, radius * 0.45, radius * 1.20, 0.0);
            bodyPath.closePath();
        } else {
            bodyMoveTo(x, y, cos, sin, radius * 1.45, 0.0);
            bodyLineTo(x, y, cos, sin, radius * 0.65, -radius * 0.50);
            bodyLineTo(x, y, cos, sin, -radius * 0.52, -radius * 0.43);
            bodyLineTo(x, y, cos, sin, -radius * 1.05, 0.0);
            bodyLineTo(x, y, cos, sin, -radius * 0.52, radius * 0.43);
            bodyLineTo(x, y, cos, sin, radius * 0.65, radius * 0.50);
            bodyPath.closePath();
        }

        g2.setColor(bodyColor);
        g2.fill(bodyPath);
        g2.setColor(OUTLINE);
        g2.setStroke(BODY_STROKE);
        g2.draw(bodyPath);

        double legSwing = stride;
        if (!lowDetail) {
            g2.setColor(OUTLINE);
            g2.drawLine((int) (x - cos * radius * 0.35 - sin * legSwing),
                    (int) (y - sin * radius * 0.35 + cos * legSwing),
                    (int) (x - cos * radius * 0.35 - sin * (legSwing + radius * 0.35)),
                    (int) (y - sin * radius * 0.35 + cos * (legSwing + radius * 0.35)));
            g2.drawLine((int) (x + cos * radius * 0.45 + sin * legSwing),
                    (int) (y + sin * radius * 0.45 - cos * legSwing),
                    (int) (x + cos * radius * 0.45 + sin * (legSwing + radius * 0.35)),
                    (int) (y + sin * radius * 0.45 - cos * (legSwing + radius * 0.35)));
        }

        if (herbivore && !lowDetail) {
            g2.drawLine((int) (x - cos * radius * 0.86), (int) (y - sin * radius * 0.86),
                    (int) (x - cos * radius * 1.30 - sin * radius * 0.13),
                    (int) (y - sin * radius * 1.30 + cos * radius * 0.13));
            reusableEllipse.setFrame(x + cos * radius * 0.55 - sin * radius * 0.10 - radius * 0.18,
                    y + sin * radius * 0.55 + cos * radius * 0.10 - radius * 0.18,
                    radius * 0.36, radius * 0.36);
            g2.setColor(HERB_EAR);
            g2.fill(reusableEllipse);
            reusableEllipse.setFrame(x - cos * radius * 0.55 - sin * radius * 0.10 - radius * 0.15,
                    y - sin * radius * 0.55 + cos * radius * 0.10 - radius * 0.15,
                    radius * 0.30, radius * 0.30);
            g2.fill(reusableEllipse);
        } else if (!herbivore && !lowDetail) {
            double noseX = x + cos * radius * 1.35;
            double noseY = y + sin * radius * 1.35;
            g2.setColor(CARN_NOSE);
            reusableEllipse.setFrame(noseX - 1.2, noseY - 1.2, 2.4, 2.4);
            g2.fill(reusableEllipse);
        }

        if (!c.isHidden() && !lowDetail && world.getClimate().getLightLevel() < 0.35) {
            double eyeX = x + cos * radius * 0.58 - sin * radius * 0.20;
            double eyeY = y + sin * radius * 0.58 + cos * radius * 0.20;
            g2.setColor(PLANT_FLOWER);
            g2.fillRect((int) eyeX, (int) eyeY, 2, 2);
        }
        if (c.getHydrationRatio() < 0.35) {
            g2.setColor(HYDRATION_RING);
            reusableArc.setArc(x - radius - 3.0, y - radius - 3.0, (radius + 3.0) * 2.0,
                    (radius + 3.0) * 2.0, 35.0, 290.0 * c.getHydrationRatio() / 0.35, Arc2D.OPEN);
            g2.setStroke(SELECTED_STROKE);
            g2.draw(reusableArc);
        }
        if (c.isDigesting()) {
            g2.setColor(DIGESTION_RING);
            reusableArc.setArc(x - radius - 1.6, y - radius - 1.6, (radius + 1.6) * 2.0,
                    (radius + 1.6) * 2.0, 90.0, -300.0 * Math.clamp(c.getStomachRatio(), 0.0, 1.0),
                    Arc2D.OPEN);
            g2.setStroke(FINE_STROKE);
            g2.draw(reusableArc);
        }
        if (c.getStamina() <= 5.0) {
            int pulse = (int) ((tick / 3 + c.getId()) & 7L);
            g2.setColor(EXHAUSTION_COLORS[pulse]);
            g2.drawLine((int) (x - 2), (int) (y - radius - 2),
                    (int) (x + 2), (int) (y - radius - 2));
        }
        if (selected) {
            g2.setColor(SELECTION_RING);
            g2.setStroke(SELECTED_STROKE);
            reusableEllipse.setFrame(x - radius - 5.0, y - radius - 5.0,
                    (radius + 5.0) * 2.0, (radius + 5.0) * 2.0);
            g2.draw(reusableEllipse);
        }
    }

    private void bodyMoveTo(double x, double y, double cos, double sin, double localX, double localY) {
        bodyPath.moveTo(x + localX * cos - localY * sin,
                y + localX * sin + localY * cos);
    }

    private void bodyLineTo(double x, double y, double cos, double sin, double localX, double localY) {
        bodyPath.lineTo(x + localX * cos - localY * sin,
                y + localX * sin + localY * cos);
    }

    private void bodyCurveTo(double x, double y, double cos, double sin,
                             double control1X, double control1Y,
                             double control2X, double control2Y,
                             double endX, double endY) {
        bodyPath.curveTo(
                x + control1X * cos - control1Y * sin,
                y + control1X * sin + control1Y * cos,
                x + control2X * cos - control2Y * sin,
                y + control2X * sin + control2Y * cos,
                x + endX * cos - endY * sin,
                y + endX * sin + endY * cos);
    }

    private void drawParticles(Graphics2D g2, double width, double height) {
        for (int i = 0; i < MAX_PARTICLES; i++) {
            if (pLife[i] <= 0.0 || !isVisibleToroidal(px[i], py[i], pSize[i], width, height)) continue;
            int type = pType[i];
            g2.setColor(PARTICLE_COLORS[type]);
            int size = pSize[i];
            boolean left = px[i] < size;
            boolean right = px[i] + size > width;
            boolean top = py[i] < size;
            boolean bottom = py[i] + size > height;
            for (int wy = -1; wy <= 1; wy++) {
                if ((wy < 0 && !bottom) || (wy > 0 && !top)) continue;
                for (int wx = -1; wx <= 1; wx++) {
                    if ((wx < 0 && !right) || (wx > 0 && !left)) continue;
                    g2.fillRect((int) (px[i] + wx * width),
                            (int) (py[i] + wy * height), size, size);
                }
            }
        }
    }

    private void drawWorldBorder(Graphics2D g2, double width, double height) {
        g2.setColor(BORDER_COLOR);
        g2.setStroke(FINE_STROKE);
        g2.drawRect(0, 0, (int) width, (int) height);
    }

    private void drawZoomHint(Graphics2D g2) {
        Color previousColor = g2.getColor();
        Font previousFont = g2.getFont();
        Composite previousComposite = g2.getComposite();
        FontMetrics metrics = g2.getFontMetrics(ZOOM_FONT);
        int x = 10;
        int baseline = getHeight() - 10;
        int boxHeight = metrics.getHeight() + 8;
        int boxY = baseline - metrics.getAscent() - 4;

        g2.setComposite(ZOOM_BACKGROUND_COMPOSITE);
        g2.setColor(ZOOM_BACKGROUND);
        g2.fillRoundRect(x, boxY, metrics.stringWidth(zoomLabel) + 12, boxHeight, 8, 8);
        g2.setComposite(AlphaComposite.SrcOver);
        g2.setColor(ZOOM_TEXT_COLOR);
        g2.setFont(ZOOM_FONT);
        g2.drawString(zoomLabel, x + 6, baseline);
        g2.setComposite(previousComposite);
        g2.setFont(previousFont);
        g2.setColor(previousColor);
    }

    private void drawToolCursor(Graphics2D g2) {
        Color previousColor = g2.getColor();
        Stroke previousStroke = g2.getStroke();
        double radius = switch (mapTool) {
            case PLANT -> 8.0;
            case HERBIVORE, CARNIVORE -> 16.0;
            case BUSH -> 30.0;
            case WATER -> world.getTerrain().getCellSize() * 1.5;
            case INSPECT -> 0.0;
        };
        int pixelRadius = Math.max(7, (int) Math.round(radius * getScale() * zoom));
        Color cursorColor = switch (mapTool) {
            case PLANT -> PLANT_CURSOR_COLOR;
            case WATER -> WATER_CURSOR_COLOR;
            default -> TOOL_CURSOR_COLOR;
        };
        g2.setColor(cursorColor);
        g2.setStroke(TOOL_CURSOR_STROKE);
        g2.drawOval(cursorScreenX - pixelRadius, cursorScreenY - pixelRadius,
                pixelRadius * 2, pixelRadius * 2);
        g2.drawLine(cursorScreenX - 3, cursorScreenY, cursorScreenX + 3, cursorScreenY);
        g2.drawLine(cursorScreenX, cursorScreenY - 3, cursorScreenX, cursorScreenY + 3);
        g2.setStroke(previousStroke);
        g2.setColor(previousColor);
    }

    private void updateParticles(long tick) {
        if (lastParticleTick == Long.MIN_VALUE) {
            lastParticleTick = tick;
            return;
        }
        if (tick <= lastParticleTick) return;
        long steps = Math.min(24L, tick - lastParticleTick);
        for (long step = 0; step < steps; step++) {
            advanceParticles();
            spawnAmbientParticle(tick - steps + step + 1);
            spawnDustParticles(tick - steps + step + 1);
        }
        lastParticleTick = tick;
    }

    private void advanceParticles() {
        liveParticleCount = 0;
        for (int i = 0; i < MAX_PARTICLES; i++) {
            if (pLife[i] <= 0.0) continue;
            pLife[i] -= 1.0;
            if (pLife[i] <= 0.0) continue;
            px[i] = wrap(px[i] + pvx[i], world.getWidth());
            py[i] = wrap(py[i] + pvy[i], world.getHeight());
            if (pType[i] == POLLEN || pType[i] == SNOW) {
                pvx[i] += (nextRandom() - 0.5) * 0.012;
                pvx[i] = Math.clamp(pvx[i], -0.12, 0.12);
            }
            liveParticleCount++;
        }
    }

    private void spawnAmbientParticle(long tick) {
        Season season = world.getClimate().getCurrentSeason();
        if (season == Season.SUMMER || nextRandom() > 0.16) return;
        int type = season == Season.SPRING ? POLLEN : season == Season.AUTUMN ? LEAF : SNOW;
        double x = nextRandom() * world.getWidth();
        double y = nextRandom() * world.getHeight();
        double vx = (nextRandom() - 0.5) * 0.08;
        double vy = type == SNOW ? 0.025 + nextRandom() * 0.08 : 0.035 + nextRandom() * 0.10;
        addParticle(x, y, vx, vy, type, 45 + (int) (nextRandom() * 90.0), 1 + (int) (nextRandom() * 2.0));
    }

    private void spawnDustParticles(long tick) {
        List<Creature> creatures = world.getCreatures();
        for (int i = 0; i < creatures.size(); i++) {
            Creature creature = creatures.get(i);
            if (!creature.isAlive() || creature.getThrottle() <= 0.75 || nextRandom() > 0.018) continue;
            double behind = creature.getEffectiveRadius() * 1.4;
            double x = creature.getX() - Math.cos(creature.getAngle()) * behind;
            double y = creature.getY() - Math.sin(creature.getAngle()) * behind;
            addParticle(wrap(x, world.getWidth()), wrap(y, world.getHeight()),
                    -Math.cos(creature.getAngle()) * 0.18,
                    -Math.sin(creature.getAngle()) * 0.18,
                    DUST, 12 + (int) (nextRandom() * 12.0), 1 + (int) (nextRandom() * 2.0));
        }
    }

    private void addParticle(double x, double y, double vx, double vy, int type, int life, int size) {
        int slot = nextParticle;
        nextParticle = (nextParticle + 1) % MAX_PARTICLES;
        if (pLife[slot] <= 0.0) liveParticleCount++;
        px[slot] = x;
        py[slot] = y;
        pvx[slot] = vx;
        pvy[slot] = vy;
        pLife[slot] = life;
        pMaxLife[slot] = life;
        pType[slot] = type;
        pSize[slot] = size;
    }

    private double nextRandom() {
        rngState = rngState * 6364136223846793005L + 1442695040888963407L;
        return (rngState >>> 11) * 0x1.0p-53;
    }

    private void clearParticles() {
        for (int i = 0; i < MAX_PARTICLES; i++) pLife[i] = 0.0;
        nextParticle = 0;
        liveParticleCount = 0;
    }
}
