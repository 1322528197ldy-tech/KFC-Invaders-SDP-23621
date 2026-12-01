import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.*;
import java.util.*;
import javax.imageio.ImageIO;
import java.io.File;
import engine.*;
import entity.*;
import screen.*;
import sun.misc.Unsafe;
public class KfcProgressionChecks {
 public static class Offscreen extends engine.Frame {
  public Offscreen(){super(448,520);}
  public Graphics getGraphics(){return new BufferedImage(448,520,1).getGraphics();}
  public Insets getInsets(){return new Insets(0,0,0,0);}
 }
 static int checks;
 static Field f(Class<?> c,String n)throws Exception{Field x=c.getDeclaredField(n);x.setAccessible(true);return x;}
 static Object get(Object o,String n)throws Exception{return f(o.getClass(),n).get(o);}
 static void call(Object o,String n)throws Exception{Method m=o.getClass().getDeclaredMethod(n);m.setAccessible(true);m.invoke(o);}
 static void ok(boolean v,String n){if(!v)throw new AssertionError(n);checks++;System.out.println("PASS "+n);}
 static void finishDelay(Object o)throws Exception{f(Cooldown.class,"time").set(f(Screen.class,"inputDelay").get(o),0L);}
 static boolean unlocked(String id){for(Achievement a:Core.getAchievementManager().getAchievements())if(a.getId().equals(id))return a.isUnlocked();throw new AssertionError(id);}
 static void image(String name)throws Exception{ImageIO.write((BufferedImage)f(DrawManager.class,"backBuffer").get(null),"png",new File(argsDir,name));}
 static String argsDir;
 public static void main(String[] args)throws Exception{
 argsDir=args[0];new File(argsDir).mkdirs();
 Unsafe u=(Unsafe)f(Unsafe.class,"theUnsafe").get(null);Core.getDrawManager().setFrame((engine.Frame)u.allocateInstance(Offscreen.class));
 ok(((Font)f(DrawManager.class,"fontRegular").get(null)).canDisplayUpTo("Stage 10")==-1,"UI font displays stage labels");
 for(Ship.ShipType type:Ship.ShipType.values()){Core.getDrawManager().initDrawing(new Screen(448,520,60));Ship ship=new Ship(100,100,type);Core.getDrawManager().drawEntity(ship,100,100);ok(ship.getWidth()==26,"new ship sprite renders: "+type);}
 Core.getInputManager();
 for(int level=1;level<=10;level++){
 GameSettings settings=(GameSettings)f(Core.class,"SETTINGS_LEVEL_"+level).get(null);GameScreen g=new GameScreen(new GameState(level,0,3,0,0,0),settings,false,448,520,60);g.initialize();call(g,"update");ok(!((boolean)get(g,"levelFinished")),"Stage "+level+" initializes and renders");
 EnemyShipFormation formation = (EnemyShipFormation) get(g, "enemyShipFormation");
 if (level == 5 || level == 10) {
  Class<? extends Boss> expectedBoss = level == 5 ? MidBoss.class : FinalBoss.class;
  ok(formation == null && expectedBoss.isInstance(get(g, "midBoss")),
    "Stage " + level + " initializes its boss encounter");
 } else {
  CampaignWaves waves = (CampaignWaves) get(g, "campaignWaves");
  finishDelay(g);
  for (int wave = 1; wave <= waves.waveCount(); wave++) {
   int frames = 0;
   while (waves.isEntering() && frames++ < 90) call(g, "update");
   ok(!waves.isEntering(), "Stage " + level + " wave " + wave + " completes its entry");
   formation = (EnemyShipFormation) get(g, "enemyShipFormation");
   int count = 0;
   for (EnemyShip enemy : formation) if (!enemy.isDestroyed()) count++;
   ok(count == waves.plannedEnemyCount(wave), "Stage " + level + " wave " + wave + " actual enemy count");
   if (wave == waves.waveCount()) {
    ok(count == settings.getEnemyCount(), "Stage " + level + " main wave matches occupied layout slots");
   } else {
    Set<Bullet> shots = (Set<Bullet>) get(g, "bullets");
    shots.clear();
    for (EnemyShip enemy : formation)
     for (int hit = 0; hit < enemy.getHealth(); hit++) shots.add(new Bullet(enemy.getPositionX(), enemy.getPositionY(), -4));
    call(g, "manageCollisions");
    call(g, "update");
    ok(!((boolean) get(g, "levelFinished")), "Stage " + level + " scout clear does not finish the stage");
    frames = 0;
    while (waves.currentWave() == wave && frames++ < 60) call(g, "update");
    ok(waves.currentWave() == wave + 1, "Stage " + level + " advances to wave " + (wave + 1));
   }
  }
 }
 if (level == 9) image("stage9.png");
 }
 ok(Core.getNumLevels()==10,"ten-level completion boundary");System.out.println("TOTAL "+checks+" checks passed");
 }
}
