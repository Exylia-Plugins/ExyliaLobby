package net.exylia.exyliaLobby.module.shared;

import net.exylia.exyliaLobby.Permissions;
import net.exylia.lib.action.ActionResult;
import net.exylia.lib.action.Actions;
import net.exylia.lib.ui.Menus;
import net.exylia.lib.ui.PluginMenus;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * The one hub and detail screen (27 slots) of the admin side: a header at slot 4, up to seven cards in row 1 placed by
 * the centring rule, a secondary action at 18, Back at 22 and the destructive action at 26 (Hub and Detail layouts).
 *
 * <p>A screen is a {@link Spec} built by a supplier, so after a click the same supplier redraws it in place with the
 * values it has now. Every card has one click; a card that reacts to another click says so on its own lore.
 */
public final class Panel {

    public static final String MENU = "admin/panel";

    /** Row 1 slots for 1 to 7 cards: odd counts sit together, even counts split around the free centre. */
    private static final int[][] ROW = {
            {},
            {13},
            {12, 14},
            {12, 13, 14},
            {11, 12, 14, 15},
            {11, 12, 13, 14, 15},
            {10, 11, 12, 14, 15, 16},
            {10, 11, 12, 13, 14, 15, 16}};
    private static final int[] SLOTS = {4, 10, 11, 12, 13, 14, 15, 16, 18, 22, 26};

    /**
     * One card. {@code click} hears the click kind ({@code left}, {@code right}, {@code shift_left},
     * {@code shift_right}, {@code drop}); {@code null} for a card that only shows something.
     */
    public record Card(@NotNull String icon, @NotNull String name, @NotNull List<String> lore, boolean glow,
                       @Nullable BiConsumer<Player, String> click) {

        public static @NotNull Card of(@NotNull String icon, @NotNull String name, @NotNull List<String> lore,
                                       @Nullable BiConsumer<Player, String> click) {
            return new Card(icon, name, lore, false, click);
        }

        public @NotNull Card glowing(boolean glow) {
            return new Card(icon, name, lore, glow, click);
        }
    }

    /** What one screen shows. */
    public record Spec(@NotNull String title, @NotNull Card header, @NotNull List<Card> cards,
                       @Nullable Card secondary, @NotNull Card back, @Nullable Card destructive) {

        public Spec {
            if (cards.size() > 7) throw new IllegalArgumentException("A panel holds at most 7 cards, got " + cards.size());
        }
    }

    private static final Map<UUID, View> VIEWS = new ConcurrentHashMap<>();

    private record View(Supplier<Spec> spec, Map<Integer, Card> bySlot) {
    }

    private Panel() {
    }

    /** Registers the panel's click action and loads its menu; once per plugin life. */
    public static void register(@NotNull Plugin plugin) {
        Actions.of(plugin).registerSync("panel", Permissions.ADMIN, (action, args) -> {
            Player viewer = action.player();
            View view = VIEWS.get(viewer.getUniqueId());
            Card card = view == null ? null : view.bySlot().get(args.integer(0, -1));
            if (card != null && card.click() != null) card.click().accept(viewer, args.string(1, "left"));
            return ActionResult.success();
        });
    }

    /** Opens a screen; {@code spec} is asked again on every {@link #refresh}. */
    public static void open(@NotNull Plugin plugin, @NotNull Player viewer, @NotNull Supplier<Spec> spec) {
        Map<String, Object> context = render(viewer, spec);
        Menus.of(plugin).open(viewer, MENU, context);
    }

    /** Redraws the open screen in place with what its supplier answers now. */
    public static void refresh(@NotNull Plugin plugin, @NotNull Player viewer) {
        View view = VIEWS.get(viewer.getUniqueId());
        if (view == null) return;
        PluginMenus menus = Menus.of(plugin);
        menus.update(viewer, MENU, render(viewer, view.spec()));
    }

    /** Forgets a viewer, on quit. */
    public static void forget(@NotNull UUID viewer) {
        VIEWS.remove(viewer);
    }

    private static Map<String, Object> render(Player viewer, Supplier<Spec> supplier) {
        Spec spec = Objects.requireNonNull(supplier.get(), "spec");
        Map<Integer, Card> bySlot = new HashMap<>();
        bySlot.put(4, spec.header());
        int[] row = ROW[spec.cards().size()];
        for (int i = 0; i < row.length; i++) bySlot.put(row[i], spec.cards().get(i));
        if (spec.secondary() != null) bySlot.put(18, spec.secondary());
        bySlot.put(22, spec.back());
        if (spec.destructive() != null) bySlot.put(26, spec.destructive());
        VIEWS.put(viewer.getUniqueId(), new View(supplier, bySlot));

        Map<String, Object> context = new HashMap<>();
        context.put("panel_title", spec.title());
        for (int slot : SLOTS) {
            Card card = bySlot.get(slot);
            String key = "s" + slot + "_";
            context.put(key + "shown", String.valueOf(card != null));
            context.put(key + "icon", card == null ? "STONE" : card.icon());
            context.put(key + "name", card == null ? " " : card.name());
            context.put(key + "lore", card == null ? "" : String.join("<nl>", card.lore()));
            context.put(key + "glow", String.valueOf(card != null && card.glow()));
        }
        return context;
    }

    /** The lore lines of a card, for callers that build them in parts. */
    public static @NotNull List<String> lines(@NotNull List<String> first, @NotNull List<String> more) {
        List<String> all = new ArrayList<>(first);
        all.addAll(more);
        return all;
    }
}
