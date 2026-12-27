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
import java.util.List;
import java.util.function.Consumer;

public class WorldCanvas extends JPanel {
    private static final Color BG_COLOR = new Color(17, 19, 23);
    private static final Color GRID_LINE_COLOR = new Color(34, 39, 48);
    private static final Color GRID_TEXT_COLOR = new Color(75, 85, 99);
    private static final Color PLANT_COLOR = new Color(74, 222, 128);
    private static final Color HERBIVORE_COLOR = new Color(56, 189, 248);
    private static final Color CARNIVORE_COLOR = new Color(248, 113, 113);
    private static final Color SELECTION_RING = new Color(250, 204, 21);
    private static final Color DIGESTION_RING = new Color(251, 191, 36, 175);
    private static final Color HYDRATION_RING = new Color(56, 189, 248, 190);
    private static final Color BUSH_FILL = new Color(25, 62, 39, 110);
    private static final Color BUSH_OUTLINE = new Color(58, 105, 68, 165);
    private static final Color CARCASS_FRESH = new Color(133, 111, 82, 205);
    private static final Color CARCASS_MID = new Color(112, 104, 91, 165);
    private static final Color CARCASS_FADED = new Color(91, 93, 92, 120);

    private World world;
    private BufferedImage terrainImage;
    private Creature selectedCreature;
    private boolean showGrid = true;
    private boolean showTerrain = true;
    private boolean showBushes = true;
    private boolean showClimateOverlay = true;
    private boolean showAllVisionCones = false;
    private Consumer<Creature> onSelectionChanged;

    public WorldCanvas(World world) {
        this.world = world;
        this.terrainImage = createTerrainImage(world.getTerrain());
        setBackground(BG_COLOR);
        setDoubleBuffered(true);

        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                selectCreatureAt(e.getX(), e.getY());
            }
        });
    }

    public void setWorld(World world) {
        this.world = world;
        this.terrainImage = createTerrainImage(world.getTerrain());
        this.selectedCreature = null;
        if (onSelectionChanged != null) {
            onSelectionChanged.accept(null);
        }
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

    public Creature getSelectedCreature() {
        return selectedCreature;
    }

    private void selectCreatureAt(int mouseX, int mouseY) {
        double scale = getScale();
        double offsetX = getOffsetX(scale);
        double offsetY = getOffsetY(scale);

        double worldX = (mouseX - offsetX) / scale;
        double worldY = (mouseY - offsetY) / scale;

        Creature closest = null;
        double bestDistSq = 25.0 * 25.0; // Raio de clique tolerante

        List<Creature> creatures = world.getCreatures();
        for (int i = 0; i < creatures.size(); i++) {
            Creature c = creatures.get(i);
            if (!c.isAlive()) continue;
            double dx = c.getX() - worldX;
            double dy = c.getY() - worldY;
            double distSq = dx * dx + dy * dy;
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                closest = c;
            }
        }

        this.selectedCreature = closest;
        if (onSelectionChanged != null) {
            onSelectionChanged.accept(closest);
        }
        repaint();
    }

    private double getScale() {
        double scaleX = (getWidth() - 2.0) / world.getWidth();
        double scaleY = (getHeight() - 2.0) / world.getHeight();
        return Math.min(scaleX, scaleY);
    }

    private double getOffsetX(double scale) {
        return (getWidth() - (world.getWidth() * scale)) * 0.5;
    }

    private double getOffsetY(double scale) {
        return (getHeight() - (world.getHeight() * scale)) * 0.5;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (world == null) return;

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

        double scale = getScale();
        double offsetX = getOffsetX(scale);
        double offsetY = getOffsetY(scale);

        g2.translate(offsetX, offsetY);
        g2.scale(scale, scale);

        double w = world.getWidth();
        double h = world.getHeight();

        // Fundo do mundo e borda 1px
        g2.setColor(new Color(21, 24, 30));
        g2.fillRect(0, 0, (int) w, (int) h);

        if (showTerrain && terrainImage != null) {
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2.drawImage(terrainImage, 0, 0, (int) w, (int) h, null);
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        }

        if (showClimateOverlay) {
            drawClimateOverlay(g2, w, h);
        }

        if (showGrid) {
            drawSpatialGrid(g2, w, h, world.getGridCellSize());
        }

        // Cones de visão (todos se ativado, ou apenas da criatura selecionada)
        List<Creature> creatures = world.getCreatures();
        if (showAllVisionCones) {
            for (int i = 0; i < creatures.size(); i++) {
                Creature c = creatures.get(i);
                if (c.isAlive()) {
                    drawVisionField(g2, c, false);
                }
            }
        }
        if (selectedCreature != null && selectedCreature.isAlive()) {
            drawVisionField(g2, selectedCreature, true);
        }

        // Plantas
        g2.setColor(PLANT_COLOR);
        List<Plant> plants = world.getPlants();
        Ellipse2D.Double plantDot = new Ellipse2D.Double();
        for (int i = 0; i < plants.size(); i++) {
            Plant p = plants.get(i);
            if (!p.isAlive()) continue;
            double r = p.getRadius();
            plantDot.setFrame(p.getX() - r, p.getY() - r, r * 2.0, r * 2.0);
            g2.fill(plantDot);
        }

        drawCarcasses(g2, w, h);

        // Criaturas (setas direcionais + arco de digestão)
        for (int i = 0; i < creatures.size(); i++) {
            Creature c = creatures.get(i);
            if (!c.isAlive()) continue;
            drawCreature(g2, c, c == selectedCreature);
        }

        if (showBushes) {
            Shape previousClip = g2.getClip();
            g2.clipRect(0, 0, (int) w, (int) h);
            drawBushes(g2, w, h);
            g2.setClip(previousClip);
        }

        // Moldura limite do mundo toroidal
        g2.setColor(new Color(55, 65, 81));
        g2.setStroke(new BasicStroke((float) (1.2 / scale)));
        g2.drawRect(0, 0, (int) w, (int) h);

        g2.dispose();
    }

    private BufferedImage createTerrainImage(TerrainMap terrain) {
        if (terrain == null) return null;
        int cols = terrain.getCols();
        int rows = terrain.getRows();
        BufferedImage image = new BufferedImage(cols, rows, BufferedImage.TYPE_INT_RGB);
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                image.setRGB(col, row, getBiomeColor(terrain.getBiomeAtCell(row * cols + col)).getRGB());
            }
        }
        return image;
    }

    private Color getBiomeColor(BiomeType biome) {
        return switch (biome) {
            case WATER -> new Color(24, 51, 72);
            case FERTILE -> new Color(37, 67, 48);
            case PLAINS -> new Color(55, 59, 43);
            case DESERT -> new Color(78, 60, 42);
        };
    }

    private void drawClimateOverlay(Graphics2D g2, double width, double height) {
        ClimateSystem climate = world.getClimate();
        Season season = climate.getCurrentSeason();
        Color seasonalTint = switch (season) {
            case SPRING -> new Color(220, 228, 205, 4);
            case SUMMER -> new Color(255, 190, 75, 14);
            case AUTUMN -> new Color(193, 128, 55, 12);
            case WINTER -> new Color(115, 177, 235, 22);
        };
        g2.setColor(seasonalTint);
        g2.fillRect(0, 0, (int) width, (int) height);

        if (climate.getCurrentWeather() == WeatherState.DROUGHT) {
            g2.setColor(new Color(235, 157, 48, 16));
            g2.fillRect(0, 0, (int) width, (int) height);
        } else if (climate.getCurrentWeather() == WeatherState.RAIN) {
            Shape previousClip = g2.getClip();
            g2.clipRect(0, 0, (int) width, (int) height);
            g2.setColor(new Color(180, 210, 235, 48));
            int tickX = (int) (world.getTickCount() % 53);
            int tickY = (int) (world.getTickCount() % 47);
            int worldWidth = (int) width;
            int worldHeight = (int) height;
            for (int i = 0; i < 160; i++) {
                int x = ((i * 67) + (tickX * 3)) % (worldWidth + 24) - 12;
                int y = ((i * 43) + (tickY * 2)) % (worldHeight + 24) - 12;
                g2.drawLine(x, y, x - 5, y + 12);
            }
            g2.setClip(previousClip);
        }

        int nightAlpha = (int) Math.round(24.0 * (1.0 - climate.getLightLevel()));
        if (nightAlpha > 0) {
            Shape previousClip = g2.getClip();
            g2.clipRect(0, 0, (int) width, (int) height);
            g2.setColor(new Color(12, 21, 43, nightAlpha));
            g2.fillRect(0, 0, (int) width, (int) height);
            g2.setClip(previousClip);
        }
    }

    private void drawCarcasses(Graphics2D g2, double width, double height) {
        Shape previousClip = g2.getClip();
        g2.clipRect(0, 0, (int) width, (int) height);
        List<Carcass> carcasses = world.getCarcasses();
        for (int i = 0; i < carcasses.size(); i++) {
            Carcass carcass = carcasses.get(i);
            if (carcass.isExpired()) continue;
            double decayRatio = carcass.getDecayTicksRemaining()
                    / (double) carcass.getMaxDecayTicks();
            g2.setColor(decayRatio > 0.66 ? CARCASS_FRESH
                    : decayRatio > 0.33 ? CARCASS_MID : CARCASS_FADED);
            boolean crossesLeft = carcass.getX() < 3.0;
            boolean crossesRight = carcass.getX() + 3.0 > width;
            boolean crossesTop = carcass.getY() < 3.0;
            boolean crossesBottom = carcass.getY() + 3.0 > height;
            for (int wrapY = -1; wrapY <= 1; wrapY++) {
                if ((wrapY < 0 && !crossesBottom) || (wrapY > 0 && !crossesTop)) continue;
                double y = carcass.getY() + wrapY * height;
                for (int wrapX = -1; wrapX <= 1; wrapX++) {
                    if ((wrapX < 0 && !crossesRight) || (wrapX > 0 && !crossesLeft)) continue;
                    double x = carcass.getX() + wrapX * width;
                    g2.drawLine((int) x - 3, (int) y - 3, (int) x + 3, (int) y + 3);
                    g2.drawLine((int) x - 3, (int) y + 3, (int) x + 3, (int) y - 3);
                }
            }
        }
        g2.setClip(previousClip);
    }

    private void drawBushes(Graphics2D g2, double width, double height) {
        Ellipse2D.Double shape = new Ellipse2D.Double();
        g2.setStroke(new BasicStroke(1.2f));
        List<Bush> bushes = world.getBushes();
        for (int i = 0; i < bushes.size(); i++) {
            Bush bush = bushes.get(i);
            double radius = bush.getRadius();
            boolean crossesLeft = bush.getX() - radius < 0.0;
            boolean crossesRight = bush.getX() + radius > width;
            boolean crossesTop = bush.getY() - radius < 0.0;
            boolean crossesBottom = bush.getY() + radius > height;
            for (int wrapY = -1; wrapY <= 1; wrapY++) {
                if ((wrapY < 0 && !crossesBottom) || (wrapY > 0 && !crossesTop)) continue;
                double centerY = bush.getY() + (wrapY * height);
                for (int wrapX = -1; wrapX <= 1; wrapX++) {
                    if ((wrapX < 0 && !crossesRight) || (wrapX > 0 && !crossesLeft)) continue;
                    double centerX = bush.getX() + (wrapX * width);
                    shape.setFrame(centerX - radius, centerY - radius, radius * 2.0, radius * 2.0);
                    g2.setColor(BUSH_FILL);
                    g2.fill(shape);
                    g2.setColor(BUSH_OUTLINE);
                    g2.draw(shape);
                }
            }
        }
    }

    private void drawSpatialGrid(Graphics2D g2, double w, double h, double cellSize) {
        g2.setColor(GRID_LINE_COLOR);
        g2.setStroke(new BasicStroke(1.0f));
        g2.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));

        int cols = (int) Math.ceil(w / cellSize);
        int rows = (int) Math.ceil(h / cellSize);

        for (int c = 1; c < cols; c++) {
            int x = (int) (c * cellSize);
            g2.drawLine(x, 0, x, (int) h);
        }
        for (int r = 1; r < rows; r++) {
            int y = (int) (r * cellSize);
            g2.drawLine(0, y, (int) w, y);
        }

        g2.setColor(GRID_TEXT_COLOR);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                g2.drawString(c + "," + r, (int) (c * cellSize) + 6, (int) (r * cellSize) + 15);
            }
        }
    }

    private void drawVisionField(Graphics2D g2, Creature c, boolean highlighted) {
        Color base = (c.getDiet() == Diet.HERBIVORE) ? HERBIVORE_COLOR : CARNIVORE_COLOR;
        int fillAlpha = highlighted ? 34 : 10;
        int strokeAlpha = highlighted ? 130 : 30;

        double visionMultiplier = world.getClimate().getVisionRangeMultiplier()
                * world.getClimate().getDayNightVisionMultiplier();
        double fr = c.getFrontRadius() * visionMultiplier;
        double pr = c.getProximityRadius() * visionMultiplier;

        // Java2D Arc2D mede ângulos no sentido anti-horário, oposto ao eixo Y invertido do ecrã
        double startDeg = -Math.toDegrees(c.getAngle() + c.getFrontHalfAngle());
        double extentDeg = Math.toDegrees(c.getFrontHalfAngle() * 2.0);

        Arc2D.Double cone = new Arc2D.Double(
                c.getX() - fr, c.getY() - fr, fr * 2.0, fr * 2.0,
                startDeg, extentDeg, Arc2D.PIE
        );

        g2.setColor(new Color(base.getRed(), base.getGreen(), base.getBlue(), fillAlpha));
        g2.fill(cone);

        if (highlighted) {
            g2.setColor(new Color(base.getRed(), base.getGreen(), base.getBlue(), strokeAlpha));
            g2.setStroke(new BasicStroke(1.2f));
            g2.draw(cone);

            Ellipse2D.Double proxCircle = new Ellipse2D.Double(
                    c.getX() - pr, c.getY() - pr, pr * 2.0, pr * 2.0
            );
            g2.setStroke(new BasicStroke(1.0f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                    10.0f, new float[]{4.0f, 4.0f}, 0.0f));
            g2.draw(proxCircle);
        }
    }

    private void drawCreature(Graphics2D g2, Creature c, boolean isSelected) {
        Color baseColor = Color.getHSBColor((float) c.getGenome().getHue(),
                c.isHidden() ? 0.62f : 0.80f, c.isHidden() ? 0.80f : 0.95f);
        Color color = c.isHidden()
                ? new Color(baseColor.getRed(), baseColor.getGreen(), baseColor.getBlue(), 210)
                : baseColor;
        double r = c.getRadius();

        Graphics2D cg = (Graphics2D) g2.create();
        cg.translate(c.getX(), c.getY());

        if (c.isDigesting()) {
            double ratio = Math.clamp(c.getStomachRatio(), 0.0, 1.0);
            double digestR = r + 2.6;
            cg.setColor(DIGESTION_RING);
            cg.setStroke(new BasicStroke(1.2f));
            cg.draw(new Arc2D.Double(-digestR, -digestR, digestR * 2.0, digestR * 2.0,
                    90.0, -360.0 * ratio, Arc2D.OPEN));
        }

        if (c.getHydrationRatio() < 0.35) {
            double hydrationR = r + 4.0;
            cg.setColor(HYDRATION_RING);
            cg.setStroke(new BasicStroke(1.5f));
            cg.draw(new Arc2D.Double(-hydrationR, -hydrationR, hydrationR * 2.0, hydrationR * 2.0,
                    35.0, 290.0, Arc2D.OPEN));
        }

        if (isSelected) {
            cg.setColor(SELECTION_RING);
            cg.setStroke(new BasicStroke(1.8f));
            double ringR = r + 5.0;
            cg.draw(new Ellipse2D.Double(-ringR, -ringR, ringR * 2.0, ringR * 2.0));
        }

        cg.rotate(c.getAngle());

        Path2D.Double chevron = new Path2D.Double();
        chevron.moveTo(r * 1.45, 0.0);
        chevron.lineTo(-r * 1.05, -r * 0.85);
        chevron.lineTo(-r * 0.55, 0.0);
        chevron.lineTo(-r * 1.05, r * 0.85);
        chevron.closePath();

        cg.setColor(color);
        cg.fill(chevron);
        cg.dispose();
    }
}