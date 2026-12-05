package probe;

import java.util.Random;

/** Clock/random instrumentation for the disposable balance build only. */
public final class SimClock {
    private static long nanos = 1_800_000_000_000_000_000L;
    private static Random random = new Random(1);
    public static boolean skipRendering = true;

    private SimClock() {}
    public static void reset(long seed) { random = new Random(seed); }
    public static long currentTimeMillis() { return nanos / 1_000_000; }
    public static long nanoTime() { return nanos; }
    public static double random() { return random.nextDouble(); }
    public static Random newRandom() { return new Random(random.nextLong()); }
    public static void step() { nanos += 16_666_667; }
}
