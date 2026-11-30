package net.exylia.exyliaLobby.module.parkour;

import net.exylia.exyliaLobby.module.parkour.endless.Profiles;
import net.exylia.exyliaLobby.module.parkour.endless.Tuning;
import net.exylia.lib.text.Values;

import java.util.Locale;
import java.util.Optional;

/** The endless modes: each draws its own kind of path and has its own board, named as the mode. */
enum EndlessMode {
    /** Starts easy and gets harder the further you go. */
    ENDLESS("SLIME_BLOCK"),
    /** A fast, flat path against the clock; rest platforms give time back. */
    SPRINT("SUGAR"),
    /** The same path for every player today, about one kind of jump. */
    DAILY("CLOCK"),
    /** A path that only goes up. */
    CLIMB("LADDER"),
    /** Every block crumbles, hard from the start, no rests. */
    HARDCORE("MAGMA_BLOCK");

    private final String icon;

    EndlessMode(String icon) {
        this.icon = icon;
    }

    /** The command argument and board name: {@code endless}, {@code sprint}, {@code daily}... */
    String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    String icon() {
        return icon;
    }

    static Optional<EndlessMode> parse(String typed) {
        for (EndlessMode mode : values()) {
            if (mode.id().equalsIgnoreCase(typed.trim())) return Optional.of(mode);
        }
        return Optional.empty();
    }

    boolean enabled(ParkourSettings.Modes modes) {
        return switch (this) {
            case ENDLESS -> modes.endless();
            case SPRINT -> modes.sprint();
            case DAILY -> modes.daily();
            case CLIMB -> modes.climb();
            case HARDCORE -> modes.hardcore();
        };
    }

    String name(ParkourMessages text) {
        return switch (this) {
            case ENDLESS -> text.endlessName();
            case SPRINT -> text.sprintName();
            case DAILY -> text.dailyName();
            case CLIMB -> text.modes().climbName();
            case HARDCORE -> text.modes().hardcoreName();
        };
    }

    /** How this mode draws its path from the owner's tuning; {@code twist} only matters to the daily mode. */
    Tuning tuning(Tuning base, Profiles.Twist twist) {
        return switch (this) {
            case ENDLESS -> base;
            case SPRINT -> Profiles.sprint(base);
            case DAILY -> Profiles.daily(base, twist);
            case CLIMB -> Profiles.climb(base);
            case HARDCORE -> Profiles.hardcore(base);
        };
    }

    /** How hard the mode is, coloured. */
    String difficulty(ParkourMessages.ModeTexts text, Profiles.Twist twist) {
        return switch (this) {
            case ENDLESS -> text.levelRising();
            case SPRINT, CLIMB -> text.levelNormal();
            case DAILY -> switch (twist.level()) {
                case 0 -> text.levelEasy();
                case 1 -> text.levelNormal();
                default -> text.levelHard();
            };
            case HARDCORE -> text.levelExtreme();
        };
    }

    /** One short line saying what makes this mode different, for the start title. */
    String tagline(ParkourMessages.ModeTexts text) {
        return switch (this) {
            case ENDLESS -> text.taglineEndless();
            case SPRINT -> text.taglineSprint();
            case DAILY -> text.taglineDaily();
            case CLIMB -> text.taglineClimb();
            case HARDCORE -> text.taglineHardcore();
        };
    }

    /** {@code %seconds%}, {@code %bonus%}, {@code %twist%} and {@code %level%}, for any mode's texts. */
    static Values details(ParkourMessages text, ParkourSettings.Modes modes, Profiles.Twist twist) {
        ParkourMessages.ModeTexts t = text.modes();
        String featured = twist.featured().key();
        return Values.of("seconds", modes.sprintSeconds()).put("bonus", modes.sprintBonusSeconds())
                .put("twist", t.twists().getOrDefault(featured, featured))
                .put("level", DAILY.difficulty(t, twist));
    }
}
