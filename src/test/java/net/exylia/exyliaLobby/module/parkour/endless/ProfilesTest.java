package net.exylia.exyliaLobby.module.parkour.endless;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

class ProfilesTest {

    private static final Bounds BOX = new Bounds(-30, 60, -30, 30, 100, 30);
    private static final Bounds SKY = new Bounds(-12, 60, -12, 12, 317, 12);
    private static final Cell START = new Cell(0, 75, 0);
    private static final Tuning BASE = Tuning.defaults();

    private static List<Jump> draw(long seed, Bounds box, Tuning tuning, int jumps) {
        PathGenerator generator = new PathGenerator(seed, box, START, (int) (seed & 3), tuning);
        List<Jump> path = new ArrayList<>(List.of(generator.start()));
        int score = 0;
        while (path.size() <= jumps) {
            List<Jump> segment = generator.next(score);
            if (segment.isEmpty()) fail("seed " + seed + " walled itself in after " + path.size() + " jumps");
            for (Jump jump : segment) score += jump.points();
            path.addAll(segment);
        }
        return path;
    }

    /** Every jump chains, is reachable and stays in the box and the band. */
    private static void playable(List<Jump> path, Bounds box) {
        for (int i = 1; i < path.size(); i++) {
            Jump jump = path.get(i);
            assertEquals(path.get(i - 1).exit(), jump.takeoff(), "jumps must chain");
            for (Jump.Piece piece : jump.pieces()) assertTrue(box.contains(piece.at()), "left the box: " + jump);
            for (Cell cell : jump.standable()) assertTrue(box.inBand(cell), "left the band: " + jump);
            if (jump.shape() == Jump.Shape.NEO || jump.shape() == Jump.Shape.CLIMB) continue;
            Role to = jump.shape() == Jump.Shape.REST ? Role.REST : jump.surface();
            assertTrue(JumpPhysics.reachable(jump.from(), jump.fallOntoFrom(), jump.ceiling(),
                    jump.landing().x() - jump.takeoff().x(), jump.landing().z() - jump.takeoff().z(),
                    jump.landing().y() - jump.takeoff().y(), to), "not reachable: " + jump);
        }
    }

    @Test
    void everyModeDrawsAPlayablePath() {
        for (long seed = 0; seed < 40; seed++) {
            playable(draw(seed, BOX, Profiles.sprint(BASE), 300), BOX);
            playable(draw(seed, BOX, Profiles.hardcore(BASE), 300), BOX);
            playable(draw(seed, SKY, Profiles.climb(BASE), 300), SKY);
            playable(draw(seed, BOX, Profiles.daily(BASE, Profiles.Twist.of(seed)), 300), BOX);
        }
    }

    @Test
    void theClimbGoesUp() {
        for (long seed = 0; seed < 20; seed++) {
            List<Jump> path = draw(seed, SKY, Profiles.climb(BASE), 150);
            int risen = path.get(path.size() - 1).landing().y() - START.y();
            assertTrue(risen >= 60, "seed " + seed + " rose only " + risen + " blocks in 150 jumps");
        }
    }

    @Test
    void hardcoreCrumblesAndNeverRests() {
        for (long seed = 0; seed < 20; seed++) {
            List<Jump> path = draw(seed, BOX, Profiles.hardcore(BASE), 200);
            long crumbling = path.stream().filter(jump -> jump.surface() == Role.CRUMBLE).count();
            assertTrue(crumbling > path.size() / 2, "seed " + seed + ": only " + crumbling + " crumbling jumps");
            assertTrue(path.stream().noneMatch(jump -> jump.shape() == Jump.Shape.REST), "hardcore has no rests");
        }
    }

    @Test
    void sprintIsFlatAndRestsOften() {
        for (long seed = 0; seed < 20; seed++) {
            int since = 0;
            for (Jump jump : draw(seed, BOX, Profiles.sprint(BASE), 200)) {
                assertFalse(jump.shape() == Jump.Shape.CLIMB || jump.shape() == Jump.Shape.NEO, "no slow jumps in a sprint");
                assertFalse(jump.surface() == Role.SOUL_SAND || jump.surface() == Role.HONEY || jump.ceiling());
                since = jump.shape() == Jump.Shape.REST || jump.shape() == Jump.Shape.START ? 0 : since + 1;
                assertTrue(since < 12 + 12, "no rest for " + since + " jumps");
            }
        }
    }

    @Test
    void aDayIsAboutItsTwistFromTheStart() {
        for (SegmentType featured : Profiles.TWISTS) {
            for (int level = 0; level < 3; level++) {
                Tuning tuning = Profiles.daily(BASE, new Profiles.Twist(featured, level));
                int seen = 0;
                for (long seed = 0; seed < 5; seed++) {
                    for (Jump jump : draw(seed * 31L + level, BOX, tuning, 40)) {
                        if (shows(featured, jump)) seen++;
                    }
                }
                assertTrue(seen >= 10, featured + " at level " + level + " showed " + seen + " times in five 40-jump starts");
            }
        }
    }

    @Test
    void daysChangeTheirTwist() {
        assertEquals(Profiles.Twist.of(99), Profiles.Twist.of(99));
        Set<SegmentType> twists = EnumSet.noneOf(SegmentType.class);
        Set<Integer> levels = new HashSet<>();
        for (long day = 0; day < 60; day++) {
            Profiles.Twist twist = Profiles.Twist.of(day * 7919);
            twists.add(twist.featured());
            levels.add(twist.level());
        }
        assertTrue(twists.size() >= 6, twists.toString());
        assertEquals(3, levels.size());
    }

    private static boolean shows(SegmentType featured, Jump jump) {
        return switch (featured) {
            case ICE -> jump.surface() == Role.ICE;
            case SLIME -> jump.surface() == Role.SLIME;
            case POSTS -> jump.surface() == Role.POST;
            case CLIMB -> jump.shape() == Jump.Shape.CLIMB;
            case CRUMBLE -> jump.surface() == Role.CRUMBLE;
            case NEO -> jump.shape() == Jump.Shape.NEO;
            case HEAD_HITTER -> jump.ceilingOverExit();
            case PILLARS -> jump.shape() == Jump.Shape.PILLAR;
            case MOMENTUM -> Math.abs(jump.landing().x() - jump.takeoff().x()) + Math.abs(jump.landing().z() - jump.takeoff().z()) >= 4;
            default -> false;
        };
    }
}
