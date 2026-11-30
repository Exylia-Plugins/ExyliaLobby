package net.exylia.exyliaLobby.module.parkour.endless;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;

/**
 * How each endless mode draws its path, from the owner's tuning: the classic mode uses it as written, the others
 * reshape it so every mode plays differently.
 */
public final class Profiles {

    /** The segments a day can be about. */
    static final List<SegmentType> TWISTS = List.of(SegmentType.ICE, SegmentType.SLIME, SegmentType.POSTS,
            SegmentType.CLIMB, SegmentType.CRUMBLE, SegmentType.NEO, SegmentType.HEAD_HITTER, SegmentType.PILLARS,
            SegmentType.MOMENTUM);

    private Profiles() {
    }

    /**
     * Today's daily path: one segment it is about and how hard it is.
     *
     * @param level 0 easy, 1 normal, 2 hard
     */
    public record Twist(SegmentType featured, int level) {

        /** The twist a day's seed picks. */
        public static Twist of(long seed) {
            long mixed = seed * 0x9E3779B97F4A7C15L;
            return new Twist(TWISTS.get((int) Math.floorMod(mixed >>> 17, (long) TWISTS.size())),
                    (int) Math.floorMod(mixed >>> 43, 3L));
        }
    }

    /** A fast, flat path of long runs and straight lines; a rest platform comes often, and gives time back. */
    public static Tuning sprint(Tuning base) {
        return new Tuning(weights(Map.of(SegmentType.STRAIGHT, 10, SegmentType.DIAGONAL, 8, SegmentType.STEPS, 5,
                SegmentType.CORNER, 4, SegmentType.ICE, 5, SegmentType.MOMENTUM, 5, SegmentType.CRUMBLE, 4,
                SegmentType.PILLARS, 3)), unlocks(Map.of(SegmentType.ICE, 10, SegmentType.CRUMBLE, 15,
                SegmentType.MOMENTUM, 25)), curve(0, 2, 20, 3, 50, 4), 12, 0.05, 20, base.bonusPoints(), 0.15,
                0, false, Set.of());
    }

    /** The owner's path with one segment drawn far more often, from the first jump, at the day's difficulty. */
    public static Tuning daily(Tuning base, Twist twist) {
        Map<SegmentType, Integer> weights = new EnumMap<>(base.weights());
        weights.put(twist.featured(), Math.max(24, 4 * base.weight(twist.featured())));
        NavigableMap<Integer, Integer> curve = switch (twist.level()) {
            case 0 -> curve(0, 1, 20, 2, 50, 3);
            case 1 -> curve(0, 2, 30, 3, 70, 4);
            default -> curve(0, 3, 30, 4, 70, 5);
        };
        return new Tuning(weights, base.unlocks(), curve, base.restEvery(), base.bonusChance(), base.bonusFrom(),
                base.bonusPoints(), base.turnChance(), 0, false, Set.of(twist.featured()));
    }

    /** A path that only goes up: steps, ladders and pillars, turning often so it spirals. */
    public static Tuning climb(Tuning base) {
        return new Tuning(weights(Map.of(SegmentType.STEPS, 10, SegmentType.CLIMB, 7, SegmentType.PILLARS, 5,
                SegmentType.DIAGONAL, 3, SegmentType.CORNER, 3, SegmentType.POSTS, 2, SegmentType.NEO, 2,
                SegmentType.STRAIGHT, 2)), unlocks(Map.of(SegmentType.POSTS, 15, SegmentType.NEO, 25)),
                curve(0, 2, 30, 3, 70, 4), 25, 0.05, 30, base.bonusPoints(), 0.5, 1.0, false, Set.of());
    }

    /** Hard from the first jump, every block falls away under the runner and there is nowhere to rest. */
    public static Tuning hardcore(Tuning base) {
        return new Tuning(base.weights(), unlocks(Map.of()), curve(0, 3, 25, 4, 60, 5), 0, 0, 0,
                base.bonusPoints(), base.turnChance(), 0, true, Set.of());
    }

    /** These weights, every other segment never drawn. */
    private static Map<SegmentType, Integer> weights(Map<SegmentType, Integer> drawn) {
        Map<SegmentType, Integer> weights = new EnumMap<>(SegmentType.class);
        for (SegmentType type : SegmentType.values()) weights.put(type, drawn.getOrDefault(type, 0));
        return weights;
    }

    /** These unlocks, every other segment from the first jump. */
    private static Map<SegmentType, Integer> unlocks(Map<SegmentType, Integer> late) {
        Map<SegmentType, Integer> unlocks = new EnumMap<>(SegmentType.class);
        for (SegmentType type : SegmentType.values()) unlocks.put(type, late.getOrDefault(type, 0));
        return unlocks;
    }

    private static NavigableMap<Integer, Integer> curve(int... steps) {
        NavigableMap<Integer, Integer> curve = new TreeMap<>();
        for (int i = 0; i + 1 < steps.length; i += 2) curve.put(steps[i], steps[i + 1]);
        return curve;
    }
}
