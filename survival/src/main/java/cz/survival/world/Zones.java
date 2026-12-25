package cz.survival.world;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

import java.util.concurrent.ConcurrentHashMap;

/** Plynulé mapy světa: kde je starý les, mokřad, louka a kudy teče potok. Závisí jen na semínku světa. */
public final class Zones {
    private static final ConcurrentHashMap<Long, Zones> CACHE = new ConcurrentHashMap<>();
    private final SimplexNoise old, wet, meadow, dense, stream, width, detail, cave, wild;

    private Zones(long seed) {
        RandomSource r = RandomSource.create(seed ^ 39595L);
        old = new SimplexNoise(r);
        wet = new SimplexNoise(r);
        meadow = new SimplexNoise(r);
        dense = new SimplexNoise(r);
        stream = new SimplexNoise(r);
        width = new SimplexNoise(r);
        detail = new SimplexNoise(r);
        cave = new SimplexNoise(r);
        wild = new SimplexNoise(r);
    }

    public static Zones of(long seed) {
        return CACHE.computeIfAbsent(seed, Zones::new);
    }

    public boolean old(double x, double z) {
        return old.getValue(x / 420, z / 420) > 0.58;
    }

    public boolean wet(double x, double z) {
        return wet.getValue(x / 300, z / 300) > 0.56;
    }

    /** Kde je les z modu; ve zbylé asi třetině lesů zůstane obyčejný les z Minecraftu. */
    public boolean wild(double x, double z) {
        return wild.getValue(x / 340, z / 340) > -0.27;
    }

    public boolean meadow(double x, double z) {
        return meadow.getValue(x / 180, z / 180) > 0.25;
    }

    /** -1 až 1, čím víc, tím hustší les. */
    public double dense(double x, double z) {
        return dense.getValue(x / 160, z / 160);
    }

    public double detail(double x, double z, double scale) {
        return detail.getValue(x / scale, z / scale);
    }

    public double cave(double x, double z) {
        return cave.getValue(x / 90, z / 90);
    }

    private double line(double x, double z) {
        return stream.getValue(x / 260, z / 260) + 0.22 * stream.getValue(x / 60 + 90, z / 60);
    }

    /** O kolik bloků je místo uvnitř koryta potoka; záporné = mimo. */
    public double stream(double x, double z) {
        double n = line(x, z);
        if (Math.abs(n) > 0.12) return -9;
        double gx = line(x + 1, z) - n, gz = line(x, z + 1) - n;
        double away = Math.abs(n) / Math.max(0.0015, Math.sqrt(gx * gx + gz * gz));
        return 1.3 + 1.1 * (1 + width.getValue(x / 130, z / 130)) - away;
    }
}
