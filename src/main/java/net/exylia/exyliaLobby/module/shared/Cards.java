package net.exylia.exyliaLobby.module.shared;

import net.exylia.exyliaLobby.config.LobbyMessages;
import net.exylia.lib.text.Lore;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** The cards every admin panel repeats, in the shared words of {@link LobbyMessages.Admin}. */
public final class Cards {

    public static final String BACK_HEAD = "basehead-eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMjIzZmI2NzQyOTcxNmIyMWJjNmU4ZTdkNjY5Y2VkZGY2NWIxM2UwNzkwYTVjZTU1YjJlMDc3YjgyZDE5ZTEyNCJ9fX0=";
    public static final String DELETE_HEAD = "basehead-eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYmUwZmQxMDE5OWU4ZTRmY2RhYmNhZTRmODVjODU5MTgxMjdhN2M1NTUzYWQyMzVmMDFjNTZkMThiYjk0NzBkMyJ9fX0=";

    private Cards() {
    }

    /** Back to {@code parent}, named after it. */
    public static @NotNull Panel.Card back(@NotNull LobbyMessages.Admin text, @NotNull String parent, @NotNull Consumer<Player> run) {
        return Panel.Card.of(BACK_HEAD, Lore.name(Lore.Tone.ERROR, "Back", parent),
                Lore.of(Lore.Tone.ERROR).action(text.back()).lines(), (viewer, click) -> run.accept(viewer));
    }

    /** The destructive card: what it removes, then the confirm note. */
    public static @NotNull Panel.Card delete(@NotNull LobbyMessages.Admin text, @NotNull String context,
                                             @NotNull List<String> removes, @NotNull Consumer<Player> run) {
        Lore lore = Lore.of(Lore.Tone.ERROR).subtitle(text.deleteKind()).section(text.information());
        removes.forEach(lore::text);
        return Panel.Card.of(DELETE_HEAD, Lore.name(Lore.Tone.ERROR, context, text.deleteName()),
                lore.action(text.deleteClick()).note(text.confirmNote()).lines(), (viewer, click) -> run.accept(viewer));
    }

    /** The secondary card that takes the admin to what this screen is about. */
    public static @NotNull Panel.Card teleport(@NotNull LobbyMessages.Admin text, @NotNull String context,
                                               @NotNull Consumer<Player> run) {
        return Panel.Card.of("ENDER_PEARL", Lore.name(Lore.Tone.INFO, context, text.teleportName()),
                Lore.of(Lore.Tone.INFO).subtitle(text.teleportKind()).action(text.teleportClick()).lines(),
                (viewer, click) -> run.accept(viewer));
    }

    /**
     * A setting: what it does, its value, one click. {@code valueColour} is the value's palette token without braces
     * ({@code info}, {@code success}...), or {@code letters} for a value that brings its own colours.
     */
    public static @NotNull Panel.Card setting(@NotNull LobbyMessages.Admin text, @NotNull String icon, @NotNull String context,
                                              @NotNull String subject, @NotNull String kind, @NotNull List<String> info,
                                              @NotNull String statIcon, @NotNull String label, @NotNull String valueColour,
                                              @NotNull String value, @NotNull String action,
                                              @NotNull BiConsumer<Player, String> click) {
        Lore lore = Lore.of(Lore.Tone.PRIMARY).subtitle(kind).section(text.information());
        info.forEach(lore::text);
        lore.section("✦", text.status()).stat(statIcon, valueColour, label, value).action(action);
        return Panel.Card.of(icon, Lore.name(Lore.Tone.PRIMARY, context, subject), lore.lines(), click);
    }
}
