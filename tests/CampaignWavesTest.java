import engine.CampaignWaves;
import engine.Cooldown;
import engine.Core;
import engine.GameSettings;
import engine.GameState;
import engine.soundEngine.SoundManager;
import entity.Bullet;
import entity.EnemyShip;
import entity.EnemyShipFormation;
import item.ItemAPI.*;
import item.ItemManager;
import item.ItemSystem;
import screen.GameScreen;
import screen.Screen;
import sun.misc.Unsafe;
import java.awt.Canvas;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.*;

/** Independent-wave entry, geometry and real-screen progression checks. */
public final class CampaignWavesTest {
    private static int checks;
    private record Position(int x, int y) {}
    private static Field field(Class<?> owner, String name) throws Exception {
        Field value = owner.getDeclaredField(name); value.setAccessible(true); return value;
    }
    private static Object get(Object owner, String name) throws Exception { return field(owner.getClass(), name).get(owner); }
    private static void call(GameScreen screen, String name) throws Exception {
        Method method = GameScreen.class.getDeclaredMethod(name); method.setAccessible(true); method.invoke(screen);
    }
    private static void check(boolean condition, String message) {
        checks++; if (!condition) throw new AssertionError(message);
    }
    private static GameSettings settings(int stage) throws Exception {
        return (GameSettings) field(Core.class, "SETTINGS_LEVEL_" + stage).get(null);
    }
    private static Map<EnemyShip, Position> positions(EnemyShipFormation formation) {
        Map<EnemyShip, Position> result = new HashMap<>();
        for (EnemyShip enemy : formation) result.put(enemy, new Position(enemy.getPositionX(), enemy.getPositionY()));
        return result;
    }
    private static Set<Position> silhouette(EnemyShipFormation formation) { return new HashSet<>(positions(formation).values()); }
    private static void destroy(EnemyShipFormation formation) {
        for (EnemyShip enemy : formation) if (!enemy.isDestroyed()) formation.destroy(enemy);
    }
    private static final Set<String> scoutPairs = new HashSet<>();
    private static Set<Position> normalized(EnemyShipFormation formation) {
        int left=Integer.MAX_VALUE, top=Integer.MAX_VALUE;
        for(EnemyShip enemy:formation) {left=Math.min(left,enemy.getPositionX());top=Math.min(top,enemy.getPositionY());}
        Set<Position> result=new HashSet<>();
        for(EnemyShip enemy:formation) result.add(new Position(enemy.getPositionX()-left,enemy.getPositionY()-top));
        return result;
    }
    private static void geometry(int stage, int width, int height) throws Exception {
        CampaignWaves waves = new CampaignWaves(stage, settings(stage), new Screen(width,height,60),60);
        Set<EnemyShip> past=Collections.newSetFromMap(new IdentityHashMap<>());
        Set<Position> firstShape=null;
        CampaignWaves.EntrySide firstEntry=null;
        for(int wave=1;wave<=3;wave++) {
            EnemyShipFormation current=waves.formation(); Map<EnemyShip,Position> initial=positions(current);
            int count=initial.size();
            check(wave==3 ? count==settings(stage).getEnemyCount() : count>=3 && count<=6,"Small scout waves precede the intact main formation");
            for(EnemyShip enemy:current) {
                check(!past.contains(enemy),"Previous waves never mix into the current one");
                check(waves.entrySide()==CampaignWaves.EntrySide.TOP ? enemy.getPositionY()+enemy.getHeight()<0
                        : enemy.getPositionX()+enemy.getWidth()<0 || enemy.getPositionX()>width,"Every wave starts fully beyond its own entry edge");
            }
            if(wave==1) firstEntry=waves.entrySide();
            if(wave==2) check(waves.entrySide()!=firstEntry,"The first two waves use different entry edges");
            for(int frame=1;frame<=72;frame++) {
                waves.update(); Position delta=null;
                for(EnemyShip enemy:current) {
                    Position before=initial.get(enemy);
                    Position step=new Position(enemy.getPositionX()-before.x(),enemy.getPositionY()-before.y());
                    check(delta==null || delta.equals(step),"Both entry axes translate the entire formation rigidly");delta=step;
                }
                check(waves.isEntering()==(frame<72),"Entry lasts 1.2 active seconds");
                if(frame<72) check(!waves.canFight(),"Enemies cannot fire before arrival");
            }
            int left=Integer.MAX_VALUE,right=Integer.MIN_VALUE,top=Integer.MAX_VALUE,bottom=Integer.MIN_VALUE;
            for(EnemyShip enemy:current) {
                left=Math.min(left,enemy.getPositionX());right=Math.max(right,enemy.getPositionX()+enemy.getWidth());
                top=Math.min(top,enemy.getPositionY());bottom=Math.max(bottom,enemy.getPositionY()+enemy.getHeight());
            }
            check(Math.abs(left+right-width)<=1 && height-73<=top+bottom && top+bottom<height,
                    "The formation stays horizontally centered and lands slightly above the old vertical center");
            check((Integer)get(current,"patrolFrame")==0,"Entry never consumes the patrol phase");
            Set<Position> shape=normalized(current);
            if(wave==1) firstShape=shape;
            if(wave==2) {
                check(!shape.equals(firstShape),"The first two waves have different complete silhouettes");
                if(width==432) scoutPairs.add(firstShape.toString()+shape.toString());
            }
            if(wave==3) {
                EnemyShipFormation baseline=new EnemyShipFormation(settings(stage));
                check(shape.equals(normalized(baseline)),"Main-wave relative silhouette matches PR46");
                check(initial.keySet().stream().filter(enemy->enemy.getHealth()==2).count()==settings(stage).getTwoHitEnemyCount(),"Original main-wave elite count is preserved");
                Map<engine.DrawManager.SpriteType,Long> types=new HashMap<>(),expected=new HashMap<>();
                for(EnemyShip enemy:current)types.merge(enemy.getSpriteType(),1L,Long::sum);
                for(EnemyShip enemy:baseline)expected.merge(enemy.getSpriteType(),1L,Long::sum);
                check(types.equals(expected),"Main-wave machine type budget remains original");
            }
            Map<EnemyShip,Position> previous=positions(current);
            for(int frame=0;frame<720;frame++) {
                waves.update();
                for(EnemyShip enemy:current) {
                    check(Math.abs(enemy.getPositionX()-previous.get(enemy).x())<=4 && Math.abs(enemy.getPositionY()-previous.get(enemy).y())<=4,"Centered patrol never jumps back to the old left origin");
                    check(enemy.getPositionX()>=19 && enemy.getPositionX()+enemy.getWidth()<=width-19
                            && enemy.getPositionY()>=79 && enemy.getPositionY()+enemy.getHeight()<=height-79,"Centered patrol remains inside the combat area");
                }
                previous=positions(current);
            }
            check(waves.currentWave()==wave && waves.formation()==current,"Time cannot reinforce or replace a surviving wave");
            past.addAll(initial.keySet());destroy(current);
            if(wave<3) {
                check(!waves.isComplete() && waves.isWaiting(),"Scout clears never finish the level");
                for(int frame=1;frame<45;frame++){waves.update();check(waves.currentWave()==wave,"Break lasts 0.75 active seconds");}
                waves.update();check(waves.currentWave()==wave+1 && waves.formation()!=current,"Next wave is a fresh independent formation");
            } else {check(waves.isComplete(),"Final clear completes the stage");waves.update();check(waves.currentWave()==3,"No extra wave after completion");}
        }
    }
    private static void centeredWallTurn(int stage, int width, int turn) throws Exception {
        CampaignWaves waves=new CampaignWaves(stage,settings(stage),new Screen(width,497,60),60);
        while(waves.currentWave()<3) {
            while(waves.isEntering())waves.update();destroy(waves.formation());
            int previous=waves.currentWave();while(waves.currentWave()==previous)waves.update();
        }
        while(waves.isEntering())waves.update();
        for(int frame=0;frame<turn-30;frame++)waves.update();
        EnemyShipFormation formation=waves.formation();
        int left=Integer.MAX_VALUE,right=Integer.MIN_VALUE;
        for(EnemyShip enemy:formation){left=Math.min(left,enemy.getPositionX());right=Math.max(right,enemy.getPositionX());}
        for(EnemyShip enemy:formation)if(enemy.getPositionX()==left||enemy.getPositionX()==right)formation.destroy(enemy);
        Map<EnemyShip,Position> before=positions(formation);
        for(int frame=0;frame<360;frame++) {
            waves.update(); boolean wall=false;
            for(EnemyShip enemy:formation)if(!enemy.isDestroyed()) {
                check(Math.abs(enemy.getPositionX()-before.get(enemy).x())<=4,"Centered patrol cannot jump after outer-column losses");
                wall|=enemy.getPositionX()+enemy.getWidth()==width-20;
            }
            if(wall)return;
            before=positions(formation);
        }
        throw new AssertionError("Centered main formation must still reach the wall after losing outer columns: "+stage);
    }
    private static EnemyShipFormation centeredMain(int stage) throws Exception {
        EnemyShipFormation formation=new EnemyShipFormation(settings(stage));
        formation.attach(new Screen(432,497,60));formation.centerForEntry();return formation;
    }
    private static void removeRightColumn(EnemyShipFormation formation) {
        int right=Integer.MIN_VALUE;for(EnemyShip enemy:formation)right=Math.max(right,enemy.getPositionX());
        for(EnemyShip enemy:formation)if(enemy.getPositionX()==right)formation.destroy(enemy);
    }
    private static void verticalColumnClear(int stage) throws Exception {
        EnemyShipFormation formation=centeredMain(stage);
        for(int frame=0;frame<210;frame++)formation.update();
        removeRightColumn(formation);
        int before=(Integer)get(formation,"patrolFrame");
        for(int frame=0;frame<5;frame++)formation.update();
        check((Integer)get(formation,"patrolFrame")!=before,"Clearing a side column during a vertical leg cannot freeze the patrol: stage "+stage);
        for(int frame=0;frame<1440;frame++) {
            Map<EnemyShip,Position> previous=positions(formation);formation.update();
            for(EnemyShip enemy:formation)if(!enemy.isDestroyed())
                check(Math.abs(enemy.getPositionX()-previous.get(enemy).x())<=4 && Math.abs(enemy.getPositionY()-previous.get(enemy).y())<=4,
                        "Patrol remains continuous after a vertical-leg column clear");
        }
    }
    private static void columnClearPacing(int stage) throws Exception {
        EnemyShipFormation full=centeredMain(stage),trimmed=centeredMain(stage);
        removeRightColumn(trimmed);
        for(int frame=0;frame<1800;frame++){full.update();trimmed.update();}
        EnemyShip fullAnchor=full.iterator().next(),trimmedAnchor=null;
        for(EnemyShip enemy:trimmed)if(!enemy.isDestroyed()){trimmedAnchor=enemy;break;}
        int fullDistance=0,trimmedDistance=0;
        for(int frame=0;frame<3600;frame++) {
            int fullX=fullAnchor.getPositionX(),trimmedX=trimmedAnchor.getPositionX();
            full.update();trimmed.update();
            fullDistance+=Math.abs(fullAnchor.getPositionX()-fullX);
            int step=Math.abs(trimmedAnchor.getPositionX()-trimmedX);trimmedDistance+=step;
            check(step<=4,"Column-clear spatial speedup remains bounded");
        }
        check(trimmedDistance>fullDistance,"Clearing a side column increases patrol travel per fixed time: stage "+stage);
        System.out.println("PACING stage "+stage+": full="+fullDistance+", cleared="+trimmedDistance+" horizontal px / 3600 active updates");
    }
    private static void togglePause(GameScreen game) throws Exception {
        field(Cooldown.class, "time").setLong(get(game,"pauseKeyCooldown"),0);
        Canvas source = new Canvas();
        Core.getInputManager().keyPressed(new KeyEvent(source,KeyEvent.KEY_PRESSED,0,0,KeyEvent.VK_P,'p'));
        call(game,"update");
        Core.getInputManager().keyReleased(new KeyEvent(source,KeyEvent.KEY_RELEASED,0,0,KeyEvent.VK_P,'p'));
    }
    @SuppressWarnings("unchecked")
    private static void clearWithBullets(GameScreen game) throws Exception {
        Set<Bullet> bullets = (Set<Bullet>) get(game,"bullets"); bullets.clear();
        EnemyShipFormation formation = (EnemyShipFormation) get(game,"enemyShipFormation");
        for (EnemyShip enemy : formation) if (!enemy.isDestroyed())
            for (int hit=0; hit<enemy.getHealth(); hit++) bullets.add(new Bullet(enemy.getPositionX(),enemy.getPositionY(),-4));
        call(game,"manageCollisions"); check(formation.isEmpty(),"Real player collisions clear the active wave");
    }
    private static void lifecycle() throws Exception {
        ItemSystem.forLevel(1); Core.getInputManager().resetInput();
        GameScreen game = new GameScreen(new GameState(7,0,3,0,0,0),settings(7),false,432,497,60);
        game.initialize(); CampaignWaves waves = (CampaignWaves) get(game,"campaignWaves");
        field(Cooldown.class,"time").setLong(field(Screen.class,"inputDelay").get(game),System.currentTimeMillis()+60000);
        Map<EnemyShip,Position> stopped = positions(waves.formation());
        for (int frame=0;frame<10;frame++) call(game,"update");
        check(stopped.equals(positions(waves.formation())),"Opening countdown holds offscreen entry");
        field(Cooldown.class,"time").setLong(field(Screen.class,"inputDelay").get(game),0);
        for (int frame=0;frame<3;frame++) call(game,"update");
        check(!stopped.equals(positions(waves.formation())),"Entry starts after countdown");
        togglePause(game); stopped=positions(waves.formation());
        for (int frame=0;frame<10;frame++) call(game,"update");
        check(stopped.equals(positions(waves.formation())),"Pause holds entry positions");
        togglePause(game);
        ItemSystem items=(ItemSystem)get(game,"items");
        check(items.api().tryGrant(new GrantRequest("entry-freeze","freeze",GrantSource.REWARD,GrantTiming.NOW)).isSuccess()
                && items.useSlot(0)==UseResult.USED && items.enemiesFrozen(),"Freeze is active during entry");
        stopped=positions(waves.formation());
        for(int frame=0;frame<10;frame++) {
            field(ItemSystem.class,"lastUpdateNanos").setLong(items,System.nanoTime()); call(game,"update");
        }
        check(stopped.equals(positions(waves.formation())),"Freeze holds entry positions");
        ((ItemManager)get(items,"manager")).update(items.api().getItemInfo("freeze").durationMillis+1,
                new PlayerSnapshot(new Bounds(200,467,24,16),false,false));
        int kills=0;
        for(int wave=1;wave<=3;wave++) {
            while(waves.isEntering()) call(game,"update");
            kills += positions(waves.formation()).size();
            clearWithBullets(game); call(game,"update");
            if(wave<3) {
                check(!(Boolean)get(game,"levelFinished") && game.getGameState().getPendingDiamonds()==0,
                        "Intermediate clears grant no level reward or transition");
                int gap=(Integer)get(waves,"gapFrame");
                togglePause(game); for(int frame=0;frame<5;frame++) call(game,"update");
                check((Integer)get(waves,"gapFrame")==gap,"Pause holds the inter-wave gap"); togglePause(game);
                for(int frame=0;frame<60 && waves.currentWave()==wave;frame++) call(game,"update");
                check(waves.currentWave()==wave+1,"Real GameScreen installs the next independent wave");
            }
        }
        check((Boolean)get(game,"levelFinished") && game.getGameState().getPendingDiamonds()==7,
                "Final main-wave clear awards the stage reward once");
        check(game.getGameState().getShipsDestroyed()==kills && kills==settings(7).getEnemyCount()+waves.scoutEnemyCount(),
                "All configured scouts and original main-wave kills count exactly once");
        call(game,"update"); check(game.getGameState().getPendingDiamonds()==7,"Repeated updates cannot repeat the reward");
        call(game,"restartLevel"); CampaignWaves restarted=(CampaignWaves)get(game,"campaignWaves");
        check(restarted!=waves && restarted.currentWave()==1 && restarted.isEntering(),"Restart starts the first configured offscreen wave");
        field(Cooldown.class,"time").setLong(field(Screen.class,"inputDelay").get(game),0);
        field(GameScreen.class,"lives").setInt(game,0); stopped=positions(restarted.formation());
        call(game,"update"); check(stopped.equals(positions(restarted.formation())),"Ending the run stops entry");
    }
    @SuppressWarnings("unchecked")
    private static void spriteFillChecks() throws Exception {
        Map<engine.DrawManager.SpriteType,boolean[][]> sprites=(Map<engine.DrawManager.SpriteType,boolean[][]>)field(engine.DrawManager.class,"spriteMap").get(null);
        var key=engine.DrawManager.SpriteType.EnemyShipA1;
        boolean[][] original=sprites.get(key),solid=new boolean[12][8];
        for(boolean[] column:solid)Arrays.fill(column,true);
        Object previous=field(engine.DrawManager.class,"backBufferGraphics").get(null);
        try {
            sprites.put(key,solid);
            for(double scale:new double[]{1,1.25,1.5,2}) {
                BufferedImage image=new BufferedImage(120,100,BufferedImage.TYPE_INT_RGB);
                var graphics=image.createGraphics();graphics.scale(scale,scale);
                field(engine.DrawManager.class,"backBufferGraphics").set(null,graphics);
                Core.getDrawManager().drawSprite(key,13,17,java.awt.Color.WHITE);
                for(int x=(int)Math.ceil(13*scale)+1;x<(int)Math.floor(37*scale)-1;x++)
                    for(int y=(int)Math.ceil(17*scale)+1;y<(int)Math.floor(33*scale)-1;y++)
                        check((image.getRGB(x,y)&0xffffff)==0xffffff,"Solid sprite pixels have no internal grid gaps at fractional zoom");
                graphics.dispose();
            }
            BufferedImage clippedImage=new BufferedImage(432,497,BufferedImage.TYPE_INT_RGB);
            var canvas=clippedImage.createGraphics();
            canvas.setColor(java.awt.Color.BLUE);canvas.fillRect(0,0,432,80);
            field(engine.DrawManager.class,"backBufferGraphics").set(null,canvas);
            EnemyShipFormation crossing=new EnemyShipFormation(new GameSettings(1,1,20,2000),
                    List.of(new EnemyShipFormation.SpawnSlot(0,0,key,1)));
            for(EnemyShip enemy:crossing){enemy.setPositionX(24);enemy.setPositionY(70);}
            Core.getDrawManager().drawCampaignFormation(new Screen(432,497,60),crossing);
            for(int y=70;y<80;y++)for(int x=24;x<48;x++)
                check(clippedImage.getRGB(x,y)==java.awt.Color.BLUE.getRGB(),"Top-entry enemies never overwrite the HUD");
            check((clippedImage.getRGB(30,82)&0xffffff)==0xffffff,"The entering sprite is visible below the HUD");
            Core.getDrawManager().drawRegularString("HUD",12,22,java.awt.Color.WHITE);
            check(field(engine.DrawManager.class,"backBufferGraphics").get(null)==canvas,"Formation clipping restores the HUD drawing context");
            canvas.dispose();
        } finally {sprites.put(key,original);field(engine.DrawManager.class,"backBufferGraphics").set(null,previous);}
    }
    private static void previews(Path directory) throws Exception {
        java.nio.file.Files.createDirectories(directory);
        BufferedImage sheet=new BufferedImage(432*3,(497+24)*2,BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D graphics=sheet.createGraphics();
        ItemSystem.forLevel(1);
        GameScreen game=new GameScreen(new GameState(7,0,3,0,0,0),settings(7),false,432,497,60); game.initialize();
        field(Cooldown.class,"time").setLong(field(Screen.class,"inputDelay").get(game),0);
        CampaignWaves waves=(CampaignWaves)get(game,"campaignWaves");
        for(int wave=1;wave<=3;wave++) {
            while(waves.isEntering()) waves.update();
            field(GameScreen.class,"enemyShipFormation").set(game,waves.formation()); call(game,"draw");
            BufferedImage image=(BufferedImage)field(engine.DrawManager.class,"backBuffer").get(null);
            graphics.drawImage(image,(wave-1)*432,0,432,497,null); graphics.setColor(java.awt.Color.WHITE);
            graphics.drawString("WAVE "+wave,(wave-1)*432+12,515);
            destroy(waves.formation()); int previous=waves.currentWave();
            for(int frame=0;frame<60 && waves.currentWave()==previous;frame++) waves.update();
        }
        call(game,"restartLevel");
        field(Cooldown.class,"time").setLong(field(Screen.class,"inputDelay").get(game),0);
        waves=(CampaignWaves)get(game,"campaignWaves");
        while(waves.currentWave()<2) {
            while(waves.isEntering()) waves.update();
            destroy(waves.formation()); int previous=waves.currentWave();
            while(waves.currentWave()==previous) waves.update();
        }
        for(int part=0;part<3;part++) {
            if(part>0) for(int frame=0;frame<36;frame++) waves.update();
            field(GameScreen.class,"enemyShipFormation").set(game,waves.formation()); call(game,"draw");
            BufferedImage image=(BufferedImage)field(engine.DrawManager.class,"backBuffer").get(null);
            graphics.drawImage(image,part*432,521,432,497,null); graphics.setColor(java.awt.Color.WHITE);
            graphics.drawString("TOP ENTRY "+(part*50)+"%",part*432+12,1036);
        }
        graphics.dispose(); javax.imageio.ImageIO.write(sheet,"png",directory.resolve("independent-waves.png").toFile());
    }
    public static void main(String[] args) throws Exception {
        Core.getLogger().setUseParentHandlers(false); SoundManager.getInstance().setMuted(true);
        Unsafe unsafe=(Unsafe)field(Unsafe.class,"theUnsafe").get(null);
        Core.getDrawManager().setFrame((engine.Frame)unsafe.allocateInstance(CampaignMovementTest.Offscreen.class));
        for(int stage:List.of(1,2,3,4,6,7,8,9)) for(int width:List.of(432,448)) geometry(stage,width,width==432?497:520);
        check(scoutPairs.size()==8,"All eight ordinary stages use different scout-wave pairs");
        for(int width:List.of(432,448)) { centeredWallTurn(2,width,360); centeredWallTurn(6,width,180); centeredWallTurn(7,width,300); centeredWallTurn(8,width,180); centeredWallTurn(9,width,240); }
        verticalColumnClear(4);verticalColumnClear(8);
        for(int stage:List.of(2,4,6,7,8,9))columnClearPacing(stage);
        EnemyShipFormation classic=new EnemyShipFormation(new GameSettings(5,3,60,2000));
        classic.attach(new Screen(432,497,60));classic.update();
        int originalInterval=(Integer)get(classic,"movementSpeed");removeRightColumn(classic);classic.update();
        check((Integer)get(classic,"movementSpeed")<originalInterval,"Classic movement retains its fewer-enemy interval acceleration");
        spriteFillChecks();
        lifecycle(); if(args.length>0) previews(Path.of(args[0]));
        System.out.println("PASS: "+checks+" independent campaign wave checks");
    }
}
