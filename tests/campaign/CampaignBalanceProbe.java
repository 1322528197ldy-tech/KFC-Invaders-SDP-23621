import engine.*;
import engine.soundEngine.SoundManager;
import entity.*;
import item.ItemAPI;
import item.ItemSystem;
import probe.SimClock;
import screen.GameScreen;
import java.awt.event.KeyEvent;
import java.lang.reflect.*;
import java.util.*;

/** Automated player, not a human playtest or a difficulty acceptance test. */
public final class CampaignBalanceProbe {
    private static final int WIDTH = 432, HEIGHT = 497;
    private static final Map<String, Field> FIELDS = new HashMap<>();
    private static Field field(Class<?> type, String name) throws Exception {
        String key = type.getName() + "." + name;
        if (!FIELDS.containsKey(key)) {
            Class<?> owner = type;
            while (owner != null) {
                try {
                    Field f = owner.getDeclaredField(name);
                    f.setAccessible(true); FIELDS.put(key, f); break;
                } catch (NoSuchFieldException ignored) { owner = owner.getSuperclass(); }
            }
            if (!FIELDS.containsKey(key)) throw new NoSuchFieldException(key);
        }
        return FIELDS.get(key);
    }
    private static Object get(Object object, String name) throws Exception {
        return field(object.getClass(), name).get(object);
    }
    private static int number(Object object, String name) throws Exception {
        return ((Number) get(object, name)).intValue();
    }

    private static int direction(Ship ship, EnemyShipFormation formation,
                                 Set<Bullet> bullets, ItemSystem items,
                                 Map<EnemyShip, Integer> previousX) {
        double desired = WIDTH / 2.0, nearest = Double.POSITIVE_INFINITY;
        for (EnemyShip enemy : formation) {
            if (enemy.isDestroyed() || enemy.getPositionY() < 50
                    || enemy.getPositionX() < 0 || enemy.getPositionX() >= WIDTH) continue;
            double vx = enemy.getPositionX() - previousX.getOrDefault(enemy, enemy.getPositionX());
            double flight = Math.max(0, ship.getPositionY() - enemy.getPositionY())
                    / (6.0 + items.bulletSpeedBonus());
            double predicted = Math.max(14, Math.min(WIDTH - 14,
                    enemy.getPositionX() + enemy.getWidth() / 2.0 + vx * Math.min(flight, 35)));
            double distance = Math.abs(predicted - ship.getPositionX() - ship.getWidth() / 2.0)
                    + (ship.getPositionY() - enemy.getPositionY()) * 0.12;
            if (distance < nearest) { nearest = distance; desired = predicted; }
        }
        // Same pickup policy in both modes; only manual-slot activation differs.
        for (ItemAPI.DropView drop : items.api().getView().drops) {
            if (drop.bounds.y > ship.getPositionY() - 70) {
                desired = drop.bounds.x + drop.bounds.width / 2;
                break;
            }
        }
        int bestDirection = 0;
        double bestCost = Double.POSITIVE_INFINITY;
        for (int move : new int[]{0, -1, 1}) {
            double x = Math.max(1, Math.min(WIDTH - ship.getWidth() - 1,
                    ship.getPositionX() + move * ship.getSpeed() * 15));
            double cost = Math.abs(x + ship.getWidth() / 2.0 - desired) + Math.abs(move) * 0.15;
            for (Bullet bullet : bullets) {
                if (bullet.getSpeed() <= 0 || bullet.getPositionY() > ship.getPositionY() + ship.getHeight()) continue;
                for (int t = 1; t <= 35; t++) {
                    double bulletY = bullet.getPositionY() + bullet.getSpeed() * t;
                    if (bulletY + bullet.getHeight() < ship.getPositionY() - 3
                            || bulletY > ship.getPositionY() + ship.getHeight() + 3) continue;
                    double candidate = Math.max(1, Math.min(WIDTH - ship.getWidth() - 1,
                            ship.getPositionX() + move * ship.getSpeed() * Math.min(t, 15)));
                    double bulletX = bullet.getPositionX() + bullet.getSpeedX() * t;
                    double gap = Math.abs(candidate + ship.getWidth() / 2.0 - bulletX - bullet.getWidth() / 2.0);
                    double safe = (ship.getWidth() + bullet.getWidth()) / 2.0 + 5;
                    if (gap < safe) cost += (safe - gap) * (40 - t) * 15;
                }
            }
            if (cost < bestCost) { bestCost = cost; bestDirection = move; }
        }
        return bestDirection;
    }

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        int stage = Integer.parseInt(args[0]);
        long seed = Long.parseLong(args[1]);
        boolean useItems = Boolean.parseBoolean(args[2]);
        int limit = Integer.parseInt(args[3]) * 60;
        SimClock.reset(seed);
        Core.getLogger().setLevel(java.util.logging.Level.WARNING);
        SoundManager.getInstance().setMuted(true);
        Core.setSelectedShipType(Ship.ShipType.STANDARD);
        if (Core.getSelectedShipType() != Ship.ShipType.STANDARD
                || ItemSystem.equippedItem() != null) throw new AssertionError("Probe requires standard ship and no equipment");
        ItemSystem.forLevel(1);
        GameSettings settings = (GameSettings) field(Core.class, "SETTINGS_LEVEL_" + stage).get(null);
        GameScreen game = new GameScreen(new GameState(stage, 0, 3, 0, 0, 0),
                settings, false, WIDTH, HEIGHT, 60);
        game.initialize();
        Method update = GameScreen.class.getDeclaredMethod("update"); update.setAccessible(true);
        boolean[] keys = (boolean[]) field(InputManager.class, "keys").get(null);
        ItemSystem items = (ItemSystem) get(game, "items");
        Map<EnemyShip, Integer> previousX = new IdentityHashMap<>();
        int frame = 0, lostLives = 0, gainedLives = 0, uses = 0, peakHostileBullets = 0;
        int lastWave = 0;
        List<String> transitions = new ArrayList<>();
        Map<String, Integer> used = new TreeMap<>();
        boolean hasWaves;
        try { field(GameScreen.class, "campaignWaves"); hasWaves = true; }
        catch (NoSuchFieldException ignored) { hasWaves = false; }
        int planned = settings.getEnemyCount();
        if (hasWaves) {
            Object waves = get(game, "campaignWaves");
            planned += (Integer) waves.getClass().getMethod("scoutEnemyCount").invoke(waves);
        }
        int initialHealth = 0;
        for (EnemyShipFormation.SpawnSlot slot : EnemyShipFormation.createSpawnPlan(settings)) initialHealth += slot.health();
        initialHealth += planned - settings.getEnemyCount();
        while (frame < limit && !(Boolean) get(game, "levelFinished")) {
            Ship ship = (Ship) get(game, "ship");
            EnemyShipFormation formation = (EnemyShipFormation) get(game, "enemyShipFormation");
            Set<Bullet> bullets = (Set<Bullet>) get(game, "bullets");
            int wave = hasWaves ? (Integer) get(game, "campaignWaves").getClass()
                    .getMethod("currentWave").invoke(get(game, "campaignWaves")) : 1;
            if (wave != lastWave) {
                transitions.add(String.format(java.util.Locale.ROOT, "{\"wave\":%d,\"seconds\":%.3f}", wave, frame / 60.0));
                lastWave = wave;
            }
            int move = direction(ship, formation, bullets, items, previousX);
            previousX.clear();
            for (EnemyShip enemy : formation) previousX.put(enemy, enemy.getPositionX());
            Arrays.fill(keys, false);
            keys[KeyEvent.VK_SPACE] = true;
            keys[KeyEvent.VK_LEFT] = move < 0;
            keys[KeyEvent.VK_RIGHT] = move > 0;
            if (useItems && !ship.isDestroyed()) {
                List<ItemAPI.ItemInfo> slots = items.api().getView().slots;
                for (int slot = 0; slot < slots.size(); slot++) {
                    ItemAPI.ItemInfo item = slots.get(slot);
                    if (item != null && items.useSlot(slot) == ItemAPI.UseResult.USED) {
                        uses++; used.merge(item.itemId, 1, Integer::sum);
                    }
                }
            }
            int beforeLives = number(game, "lives");
            StringBuilder nearby = new StringBuilder();
            for (Bullet bullet : bullets) if (bullet.getSpeed() > 0 && bullet.getPositionY() > HEIGHT - 90)
                nearby.append(' ').append(bullet.getPositionX()).append(',').append(bullet.getPositionY());
            SimClock.step();
            update.invoke(game);
            int afterLives = number(game, "lives");
            lostLives += Math.max(0, beforeLives - afterLives);
            gainedLives += Math.max(0, afterLives - beforeLives);
            if (afterLives < beforeLives) System.err.println("HIT frame=" + frame + " x=" + ship.getPositionX()
                    + " move=" + move + " bullets=" + nearby);
            int hostile = 0;
            for (Bullet bullet : (Set<Bullet>) get(game, "bullets")) if (bullet.getSpeed() > 0) hostile++;
            peakHostileBullets = Math.max(peakHostileBullets, hostile);
            frame++;
        }
        String outcome = number(game, "lives") == 0 ? "game_over"
                : (Boolean) get(game, "levelFinished") ? "clear" : "timeout";
        StringBuilder usedJson = new StringBuilder("{");
        for (Map.Entry<String, Integer> entry : used.entrySet()) {
            if (usedJson.length() > 1) usedJson.append(',');
            usedJson.append('"').append(entry.getKey()).append("\":").append(entry.getValue());
        }
        usedJson.append('}');
        System.out.printf(java.util.Locale.ROOT,
                "RESULT {\"stage\":%d,\"seed\":%d,\"use_slots\":%b,\"outcome\":\"%s\","
                + "\"seconds\":%.3f,\"planned_enemies\":%d,\"initial_health\":%d,\"kills\":%d,"
                + "\"lives_lost\":%d,\"life_pickups\":%d,\"lives_remaining\":%d,\"items_used\":%d,"
                + "\"coins\":%d,\"shots\":%d,\"peak_hostile_bullets\":%d,\"waves\":[%s],\"used\":%s}%n",
                stage, seed, useItems, outcome, frame / 60.0, planned, initialHealth,
                number(game, "shipsDestroyed"), lostLives, gainedLives, number(game, "lives"), uses,
                number(game, "coinsCollectedThisLevel"), number(game, "bulletsShot"), peakHostileBullets,
                String.join(",", transitions), usedJson);
    }
}
