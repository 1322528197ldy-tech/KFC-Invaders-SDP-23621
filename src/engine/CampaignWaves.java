package engine;

import entity.EnemyShip;
import entity.EnemyShipFormation;
import entity.EnemyShipFormation.SpawnSlot;
import java.util.IdentityHashMap;
import java.util.Map;
import screen.Screen;

/** Independent campaign encounters: varied scouts, then the preserved main silhouette. */
public final class CampaignWaves {
    private static final int WAVE_COUNT = 3;
    private final GameSettings mainSettings;
    private final Screen screen;
    private final int level;
    private final int entryFrames;
    private final int gapFrames;
    private final Map<EnemyShip, Position> destinations = new IdentityHashMap<>();
    private EnemyShipFormation formation;
    private int waveIndex;
    private int entryFrame;
    private int gapFrame;
    private int entryOffsetX;
    private int entryOffsetY;
    private EntrySide entrySide;

    public enum EntrySide { TOP, LEFT, RIGHT }
    private enum ScoutShape {
        V(0,0, 1,1, 2,0), DIAMOND(1,0, 0,1, 2,1, 1,2),
        DIAGONAL(0,0, 1,1, 2,2), ZIGZAG(0,0, 1,1, 2,0, 3,1),
        LINE(0,0, 1,0, 2,0, 3,0), ARROW(1,0, 0,1, 1,1, 2,1, 1,2),
        ECHELON(0,0, 1,1, 2,2, 3,3), SPLIT_WINGS(0,0, 1,0, 3,0, 4,0, 2,1),
        STAIRCASE(0,0, 1,0, 1,1, 2,1), WIDE_V(0,0, 1,1, 2,2, 3,1, 4,0),
        TWIN_COLUMNS(0,0, 3,0, 0,1, 3,1, 0,2, 3,2),
        TRIDENT(0,0, 2,0, 4,0, 1,1, 3,1),
        CHEVRON(0,0, 1,1, 2,0, 0,2, 1,3, 2,2),
        BROKEN_LINE(0,0, 1,0, 2,1, 3,2, 4,2),
        DOUBLE_V(0,0, 1,1, 2,0, 3,0, 4,1, 5,0);
        final int[] cells;
        ScoutShape(int... cells) { this.cells = cells; }
    }
    private record Plan(ScoutShape first, ScoutShape second, EntrySide firstSide, EntrySide secondSide) {}
    private Plan plan() {
        return switch (this.level) {
            case 1 -> new Plan(ScoutShape.V, ScoutShape.DIAMOND, EntrySide.TOP, EntrySide.LEFT);
            case 2 -> new Plan(ScoutShape.DIAGONAL, ScoutShape.ZIGZAG, EntrySide.RIGHT, EntrySide.TOP);
            case 3 -> new Plan(ScoutShape.LINE, ScoutShape.ARROW, EntrySide.TOP, EntrySide.RIGHT);
            case 4 -> new Plan(ScoutShape.ECHELON, ScoutShape.SPLIT_WINGS, EntrySide.LEFT, EntrySide.TOP);
            case 6 -> new Plan(ScoutShape.STAIRCASE, ScoutShape.ARROW, EntrySide.TOP, EntrySide.LEFT);
            case 7 -> new Plan(ScoutShape.WIDE_V, ScoutShape.TWIN_COLUMNS, EntrySide.RIGHT, EntrySide.TOP);
            case 8 -> new Plan(ScoutShape.TRIDENT, ScoutShape.CHEVRON, EntrySide.TOP, EntrySide.LEFT);
            default -> new Plan(ScoutShape.BROKEN_LINE, ScoutShape.DOUBLE_V, EntrySide.LEFT, EntrySide.RIGHT);
        };
    }

    private record Position(int x, int y) {}

    public CampaignWaves(int level, GameSettings mainSettings, Screen screen, int fps) {
        if (fps < 1) throw new IllegalArgumentException("FPS must be positive");
        this.level = level;
        this.mainSettings = mainSettings;
        this.screen = screen;
        this.entryFrames = Math.max(1, fps * 6 / 5);
        this.gapFrames = Math.max(1, fps * 3 / 4);
        beginWave();
    }

    public EnemyShipFormation formation() { return this.formation; }
    public int currentWave() { return this.waveIndex + 1; }
    public int waveCount() { return WAVE_COUNT; }
    public EntrySide entrySide() { return this.entrySide; }
    public int plannedEnemyCount(int wave) {
        return switch (wave) {
            case 1 -> plan().first.cells.length / 2;
            case 2 -> plan().second.cells.length / 2;
            case 3 -> this.mainSettings.getEnemyCount();
            default -> throw new IllegalArgumentException("Expected campaign wave 1-3");
        };
    }
    public int scoutEnemyCount() { return plannedEnemyCount(1) + plannedEnemyCount(2); }
    public boolean hasNextWave() { return currentWave() < WAVE_COUNT; }
    public boolean isEntering() { return this.entryFrame < this.entryFrames; }
    public boolean isWaiting() { return !isEntering() && this.formation.isEmpty() && hasNextWave(); }
    public boolean canFight() { return !isEntering() && !this.formation.isEmpty(); }
    public boolean isComplete() { return !isEntering() && !hasNextWave() && this.formation.isEmpty(); }

    /** The screen calls this only during active play, holding entry/gaps for pause, death and Freeze. */
    public void update() {
        if (isEntering()) {
            double progress = (double) ++this.entryFrame / this.entryFrames;
            double remaining = 1 - progress * progress * (3 - 2 * progress);
            placeAtOffset((int) Math.round(this.entryOffsetX * remaining), (int) Math.round(this.entryOffsetY * remaining));
            return;
        }
        if (this.formation.isEmpty()) {
            if (hasNextWave() && ++this.gapFrame >= this.gapFrames) {
                this.waveIndex++;
                beginWave();
            }
            return;
        }
        this.formation.update();
    }

    private void beginWave() {
        if (this.waveIndex == 2) {
            // Keep PR46's main silhouette, count, health, machine types and firing settings.
            this.formation = new EnemyShipFormation(this.mainSettings);
        } else {
            ScoutShape shape = this.waveIndex == 0 ? plan().first : plan().second;
            int columns = 0, rows = 0;
            for (int i = 0; i < shape.cells.length; i += 2) {
                columns = Math.max(columns, shape.cells[i] + 1);
                rows = Math.max(rows, shape.cells[i + 1] + 1);
            }
            GameSettings.MovementPattern[] routes = { GameSettings.MovementPattern.DIAGONAL_PATROL,
                    GameSettings.MovementPattern.ELLIPSE_PATROL, GameSettings.MovementPattern.RECTANGLE_PATROL,
                    GameSettings.MovementPattern.DIAMOND_PATROL };
            GameSettings scouts = new GameSettings(columns, rows,
                    this.mainSettings.getBaseSpeed(), Math.max(1600, this.mainSettings.getShootingFrecuency() + 600),
                    routes[Math.floorMod(this.level + this.waveIndex, routes.length)],
                    0, GameSettings.FormationLayout.GRID, GameSettings.FiringPattern.ALTERNATING_SIDES);
            DrawManager.SpriteType type = this.waveIndex == 0 ? DrawManager.SpriteType.EnemyShipA1 : DrawManager.SpriteType.EnemyShipB1;
            java.util.ArrayList<SpawnSlot> slots = new java.util.ArrayList<>();
            for (int i = 0; i < shape.cells.length; i += 2)
                slots.add(new SpawnSlot(shape.cells[i], shape.cells[i + 1], type, 1));
            this.formation = new EnemyShipFormation(scouts, slots);
        }
        this.formation.attach(this.screen);
        this.formation.centerForEntry();
        this.destinations.clear();
        int left = Integer.MAX_VALUE, right = Integer.MIN_VALUE, bottom = Integer.MIN_VALUE;
        for (EnemyShip enemy : this.formation) {
            this.destinations.put(enemy, new Position(enemy.getPositionX(), enemy.getPositionY()));
            left = Math.min(left, enemy.getPositionX());
            right = Math.max(right, enemy.getPositionX() + enemy.getWidth());
            bottom = Math.max(bottom, enemy.getPositionY() + enemy.getHeight());
        }
        this.entrySide = this.waveIndex == 0 ? plan().firstSide : this.waveIndex == 1 ? plan().secondSide
                : java.util.Arrays.stream(EntrySide.values()).filter(side -> side != plan().firstSide && side != plan().secondSide).findFirst().orElseThrow();
        this.entryOffsetX = this.entrySide == EntrySide.LEFT ? -right - 16
                : this.entrySide == EntrySide.RIGHT ? this.screen.getWidth() - left + 16 : 0;
        this.entryOffsetY = this.entrySide == EntrySide.TOP ? -bottom - 16 : 0;
        this.entryFrame = 0;
        this.gapFrame = 0;
        placeAtOffset(this.entryOffsetX, this.entryOffsetY);
    }

    private void placeAtOffset(int offsetX, int offsetY) {
        for (var destination : this.destinations.entrySet()) {
            EnemyShip enemy = destination.getKey();
            enemy.setPositionX(destination.getValue().x() + offsetX);
            enemy.setPositionY(destination.getValue().y() + offsetY);
        }
    }
}
