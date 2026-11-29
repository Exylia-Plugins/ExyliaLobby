package net.exylia.exyliaLobby.module.triggers;

import net.exylia.exyliaLobby.module.LobbyContext;
import net.exylia.exyliaLobby.module.LobbyModule;
import net.exylia.exyliaLobby.config.LobbyMessages;
import net.exylia.exyliaLobby.module.shared.AdminScreens;
import net.exylia.exyliaLobby.module.shared.Cards;
import net.exylia.exyliaLobby.module.shared.Panel;
import net.exylia.lib.text.Lore;
import net.exylia.lib.util.teleport.Teleports;
import org.bukkit.Bukkit;
import org.bukkit.World;
import net.exylia.lib.config.ConfigFile;
import net.exylia.lib.interaction.Click;
import net.exylia.lib.interaction.Interaction;
import net.exylia.lib.interaction.Interactions;
import net.exylia.lib.text.PluginMessages;
import net.exylia.lib.util.TimeFormats;
import net.exylia.lib.text.Values;
import net.exylia.lib.ui.UiEntry;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * Blocks and areas that run actions: a button, lever, pressure plate or any block clicked or stepped on, or an
 * area walked into or out of. Placed in game with the wizards; the actions are ExyliaLib interaction lines.
 */
public final class TriggersModule extends LobbyModule implements Listener {

    public static final String ID = "triggers";

    private ConfigFile<TriggersSettings> settings;
    private ConfigFile<TriggersMessages> messages;
    private AdminScreens screens;
    private volatile List<Compiled> compiled = List.of();
    private volatile Runnable back = () -> {
    };

    /** A trigger ready to run: its box and its compiled lines. */
    private record Compiled(String id, TriggersSettings.Trigger trigger, int[] min, int[] max,
                            Interaction actions, Interaction leave) {

        boolean contains(Location at) {
            return at.getWorld() != null && at.getWorld().getName().equals(trigger.world())
                    && at.getBlockX() >= min[0] && at.getBlockX() <= max[0]
                    && at.getBlockY() >= min[1] && at.getBlockY() <= max[1]
                    && at.getBlockZ() >= min[2] && at.getBlockZ() <= max[2];
        }
    }

    public TriggersModule(@NotNull LobbyContext context) {
        super(ID, context);
    }

    @Override
    public @NotNull Material icon() {
        return Material.STONE_BUTTON;
    }

    @Override
    protected void registerConfigs() {
        settings = settings(TriggersSettings.class);
        messages = messages(TriggersMessages.class);
    }

    @Override
    protected void start() {
        screens = new AdminScreens(context, ID, this::click);
        screens.register();
        build();
        settings.onReload(reloaded -> {
            if (isEnabled()) build();
        });
        listen(this);
    }

    @Override
    protected void stop() {
        compiled = List.of();
        screens.clear();
    }

    private void build() {
        List<Compiled> list = new ArrayList<>();
        settings.get().list().forEach((id, trigger) -> {
            int[] a = coordinates(trigger.min());
            int[] b = coordinates(trigger.max());
            if (a == null || b == null) {
                context.debug().warn("Trigger " + id + " is skipped: its corners are not 'x y z'");
                return;
            }
            int[] min = {Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.min(a[2], b[2])};
            int[] max = {Math.max(a[0], b[0]), Math.max(a[1], b[1]), Math.max(a[2], b[2])};
            list.add(new Compiled(id, trigger, min, max,
                    Interactions.compile(plugin(), trigger.actions(), "trigger \"" + id + "\""),
                    Interactions.compile(plugin(), trigger.leaveActions(), "trigger \"" + id + "\" leave-actions")));
        });
        compiled = List.copyOf(list);
    }

    private static int[] coordinates(String text) {
        String[] parts = text == null ? new String[0] : text.trim().split("[ ,]+");
        if (parts.length != 3) return null;
        try {
            return new int[]{Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2])};
        } catch (NumberFormatException wrong) {
            return null;
        }
    }

    // ======================== running ========================

    /** Runs on cancelled events too: lobby protection cancels block use, and a trigger is meant to work there. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getClickedBlock() == null) return;
        Click click = switch (event.getAction()) {
            case PHYSICAL -> Click.RIGHT;
            case RIGHT_CLICK_BLOCK -> event.getHand() == EquipmentSlot.HAND ? Click.of(false, event.getPlayer().isSneaking()) : null;
            case LEFT_CLICK_BLOCK -> Click.of(true, event.getPlayer().isSneaking());
            default -> null;
        };
        if (click == null) return;
        Location at = event.getClickedBlock().getLocation();
        for (Compiled trigger : compiled) {
            if (!trigger.trigger().area() && trigger.contains(at)) fire(event.getPlayer(), trigger, click);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (event.hasChangedBlock()) crossed(event.getPlayer(), event.getFrom(), event.getTo());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        crossed(event.getPlayer(), event.getFrom(), event.getTo());
    }

    // ponytail: every area is checked on each block a player crosses; a spatial index if servers keep hundreds
    private void crossed(Player player, Location from, Location to) {
        for (Compiled trigger : compiled) {
            if (!trigger.trigger().area()) continue;
            boolean was = trigger.contains(from);
            boolean now = trigger.contains(to);
            if (now && !was) fire(player, trigger, Click.RIGHT);
            else if (was && !now && allowed(player, trigger)) trigger.leave().run(player, Click.RIGHT, data(trigger));
        }
    }

    private void fire(Player player, Compiled trigger, Click click) {
        if (trigger.actions().isEmpty() || !trigger.actions().handles(click) || !allowed(player, trigger)) return;
        Duration cooldown = trigger.trigger().cooldown();
        // Quiet on purpose: a plate fires on every step while it is stood on, so a refusal would flood the chat.
        if (cooldown != null && !cooldown.isZero() && !cooldowns().tryStart(player, ID + "_" + trigger.id(), cooldown)) return;
        trigger.actions().run(player, click, data(trigger));
    }

    private static boolean allowed(Player player, Compiled trigger) {
        String permission = trigger.trigger().permission();
        return permission == null || permission.isBlank() || player.hasPermission(permission);
    }

    private static Map<String, Object> data(Compiled trigger) {
        return Map.of("trigger", trigger.id());
    }

    // ======================== admin ========================

    @Override
    public boolean hasAdmin() {
        return true;
    }

    private net.exylia.exyliaLobby.config.ModuleNames.Info names() {
        return context.hub().names().of(ID);
    }

    @Override
    public @NotNull List<Panel.Card> hubCards(@NotNull Player viewer, @NotNull Runnable hub) {
        TriggersMessages text = messages.get();
        LobbyMessages.Admin shared = context.messages().get().admin();
        Lore lore = Lore.of(Lore.Tone.PRIMARY).subtitle(text.listKind()).section(shared.information());
        text.triggersText().forEach(lore::text);
        lore.section("✦", shared.status()).stat("map", "info", text.triggersCount(), String.valueOf(settings.get().list().size()))
                .action(shared.open());
        return List.of(Panel.Card.of("STONE_BUTTON", Lore.name(Lore.Tone.PRIMARY, names().name(), text.triggersName()), lore.lines(),
                (who, click) -> openAdmin(who, hub)));
    }

    @Override
    public void openAdmin(@NotNull Player viewer, @NotNull Runnable back) {
        this.back = back;
        TriggersMessages text = messages.get();
        screens.open(viewer, back, names().name(), text.listTitle(), text.listKind(), List.of(
                new AdminScreens.Add("STONE_BUTTON", text.addBlockTitle(), text.addBlockText(), text.addBlockClick(), "",
                        admin -> add(admin, false)),
                new AdminScreens.Add("GLASS", text.addAreaTitle(), text.addAreaText(), text.addAreaClick(), "",
                        admin -> add(admin, true))),
                this::rows);
    }

    private String place(TriggersSettings.Trigger trigger) {
        return trigger.world() + " " + trigger.min() + (trigger.area() ? " → " + trigger.max() : "");
    }

    private String actionCount(TriggersSettings.Trigger trigger) {
        int count = trigger.actions().size() + trigger.leaveActions().size();
        return count == 0 ? messages.get().noActions() : "{info}" + count;
    }

    private String cooldownText(TriggersSettings.Trigger trigger) {
        return "{info}" + TimeFormats.render(trigger.cooldown() == null ? 0 : trigger.cooldown().toMillis() / 1000.0, TimeFormats.Style.PRECISE);
    }

    private String permissionText(TriggersSettings.Trigger trigger) {
        return trigger.permission().isBlank() ? messages.get().everyone() : "{info}" + trigger.permission();
    }

    private List<UiEntry> rows() {
        TriggersMessages text = messages.get();
        List<UiEntry> rows = new ArrayList<>();
        settings.get().list().forEach((id, trigger) ->
                rows.add(AdminScreens.row(id, trigger.area() ? "GLASS" : "STONE_BUTTON", id,
                        trigger.area() ? text.areaSubtitle() : text.blockSubtitle(), List.of(
                                AdminScreens.stat("map", text.labelPlace(), "{info}" + place(trigger)),
                                AdminScreens.stat("book", text.labelActions(), actionCount(trigger)),
                                AdminScreens.stat("clock", text.labelCooldown(), cooldownText(trigger)),
                                AdminScreens.stat("locked", text.labelPermission(), permissionText(trigger))),
                        List.of(screens.openLine()), false)));
        return rows;
    }

    private void click(Player viewer, String click, String id) {
        if (settings.get().list().containsKey(id)) openTrigger(viewer, id);
    }

    /** One trigger's screen: its actions, cooldown, permission, place, a way to it and a way to delete it. */
    private void openTrigger(Player viewer, String id) {
        Panel.open(plugin(), viewer, () -> triggerSpec(viewer, id));
    }

    private Panel.Spec triggerSpec(Player viewer, String id) {
        TriggersMessages text = messages.get();
        LobbyMessages.Admin shared = context.messages().get().admin();
        TriggersSettings.Trigger trigger = settings.get().list().getOrDefault(id, new TriggersSettings.Trigger());
        Runnable reopen = () -> openTrigger(viewer, id);
        Runnable list = () -> openAdmin(viewer, back);
        String kind = trigger.area() ? text.areaSubtitle() : text.blockSubtitle();

        Lore head = Lore.of(Lore.Tone.PRIMARY).subtitle(kind).section(shared.information());
        (trigger.area() ? text.headerAreaText() : text.headerBlockText()).forEach(head::text);
        head.section("✦", shared.status()).stat("map", "info", text.labelPlace(), place(trigger));
        Panel.Card header = Panel.Card.of(trigger.area() ? "GLASS" : "STONE_BUTTON",
                Lore.name(Lore.Tone.PRIMARY, text.listKind(), id), head.lines(), null);

        List<Panel.Card> cards = new ArrayList<>();
        cards.add(Cards.setting(shared, "WRITABLE_BOOK", text.listKind(), text.actionsName(), text.settingKind(),
                trigger.area() ? text.actionsAreaText() : text.actionsText(),
                "book", text.labelActions(), "info", String.valueOf(trigger.actions().size()), text.actionsClick(),
                (who, click) -> askLine(who, text.promptAction(), line -> change(who, id, current -> {
                    List<String> lines = new ArrayList<>(current.actions());
                    lines.add(line);
                    return current.withActions(lines);
                }), reopen)));
        if (!trigger.actions().isEmpty()) {
            cards.add(undoCard(shared, text, text.undoName(), trigger.actions(), who -> {
                change(who, id, current -> current.withActions(current.actions().subList(0, current.actions().size() - 1)));
                Panel.refresh(plugin(), who);
            }));
        }
        if (trigger.area()) {
            cards.add(Cards.setting(shared, "OAK_DOOR", text.listKind(), text.leaveName(), text.settingKind(), text.leaveText(),
                    "book", text.labelActions(), "info", String.valueOf(trigger.leaveActions().size()), text.actionsClick(),
                    (who, click) -> askLine(who, text.promptAction(), line -> change(who, id, current -> {
                        List<String> lines = new ArrayList<>(current.leaveActions());
                        lines.add(line);
                        return current.withLeaveActions(lines);
                    }), reopen)));
            if (!trigger.leaveActions().isEmpty()) {
                cards.add(undoCard(shared, text, text.undoLeaveName(), trigger.leaveActions(), who -> {
                    change(who, id, current -> current.withLeaveActions(current.leaveActions().subList(0, current.leaveActions().size() - 1)));
                    Panel.refresh(plugin(), who);
                }));
            }
        }
        cards.add(Cards.setting(shared, "CLOCK", text.listKind(), text.labelCooldown(), text.settingKind(), text.cooldownText(),
                "clock", text.labelCooldown(), "letters", cooldownText(trigger), shared.change(),
                (who, click) -> {
                    who.closeInventory();
                    screens.inputs().answered(who, screens.inputs().duration(who, text.promptCooldown())
                                    .atLeast(Duration.ZERO).defaultValue(trigger.cooldown()).transports(AdminScreens.NO_SCREEN).open(),
                            time -> {
                                change(who, id, current -> current.withCooldown(time));
                                reopen.run();
                            }, reopen);
                }));
        cards.add(Cards.setting(shared, "NAME_TAG", text.listKind(), text.labelPermission(), text.settingKind(), text.permissionText(),
                "locked", text.labelPermission(), "letters", permissionText(trigger), shared.change(),
                (who, click) -> {
                    who.closeInventory();
                    screens.inputs().answered(who, screens.inputs().text(who, text.promptPermission()).maxLength(128)
                                    .transports(AdminScreens.NO_SCREEN).open(),
                            line -> {
                                // "none" or "-" clears it; anything else is the permission node.
                                String node = line.trim();
                                change(who, id, current -> current.withPermission(node.equals("-") || node.equalsIgnoreCase("none") ? "" : node));
                                reopen.run();
                            }, reopen);
                }));
        if (cards.size() < 7) {
            cards.add(Cards.setting(shared, "GOLDEN_AXE", text.listKind(), text.labelPlace(), text.settingKind(),
                    trigger.area() ? text.placeAreaText() : text.placeBlockText(),
                    "map", text.labelPlace(), "info", place(trigger), text.placeClick(),
                    (who, click) -> replace(who, id, trigger.area(), reopen)));
        }

        World world = Bukkit.getWorld(trigger.world());
        int[] min = coordinates(trigger.min());
        int[] max = coordinates(trigger.max());
        Panel.Card teleport = world == null || min == null || max == null ? null : Cards.teleport(shared, text.listKind(), who -> {
            who.closeInventory();
            Location target = new Location(world, (min[0] + max[0]) / 2.0 + 0.5, Math.max(min[1], max[1]) + 1,
                    (min[2] + max[2]) / 2.0 + 0.5, who.getLocation().getYaw(), who.getLocation().getPitch());
            Teleports.of(plugin()).to(who, target).warmup(0).start();
        });
        Panel.Card delete = Cards.delete(shared, text.listKind(), text.deleteText(),
                who -> screens.confirm(who, Values.of("trigger", id).apply(text.confirmRemove()), () -> {
                    save(map -> {
                        map.remove(id);
                        return map;
                    });
                    send(who, text.removed(), Values.of("trigger", id));
                    list.run();
                }, reopen));
        return new Panel.Spec(Values.of("trigger", id).apply(text.detailTitle()), header, cards, teleport,
                Cards.back(shared, text.listTitle(), who -> list.run()), delete);
    }

    /** The card that drops the last line of a list, showing which line that is. */
    private Panel.Card undoCard(LobbyMessages.Admin shared, TriggersMessages text, String name, List<String> lines,
                                java.util.function.Consumer<Player> run) {
        Lore lore = Lore.of(Lore.Tone.WARNING).subtitle(text.settingKind()).section(shared.information());
        text.undoText().forEach(lore::text);
        lore.section("✦", shared.status()).stat("book", "letters", text.undoLast(), "{highlight}" + net.exylia.lib.text.Text.escape(shorten(lines.get(lines.size() - 1))))
                .action(text.undoClick());
        return Panel.Card.of("BARRIER", Lore.name(Lore.Tone.WARNING, text.listKind(), name), lore.lines(), (who, click) -> run.accept(who));
    }

    /** A long action line cut to fit a lore line. */
    private static String shorten(String line) {
        return line.length() <= 24 ? line : line.substring(0, 23) + "…";
    }

    /** Asks one line of text; blank adds nothing. */
    private void askLine(Player viewer, String prompt, java.util.function.Consumer<String> line, Runnable reopen) {
        viewer.closeInventory();
        screens.inputs().answered(viewer, screens.inputs().text(viewer, prompt).maxLength(256).transports(AdminScreens.NO_SCREEN).open(),
                answer -> {
                    if (!answer.isBlank()) line.accept(answer.trim());
                    reopen.run();
                }, reopen);
    }

    /** Moves a trigger to a new block or area; its actions stay. */
    private void replace(Player admin, String id, boolean area, Runnable reopen) {
        TriggersMessages text = messages.get();
        admin.closeInventory();
        if (area) {
            setup(admin, reopen).area(text.wizardArea(), result -> {
                var a = result.first();
                var b = result.second();
                move(admin, id, result.world().fallbackName(), a.x() + " " + a.y() + " " + a.z(), b.x() + " " + b.y() + " " + b.z());
                reopen.run();
            });
        } else {
            setup(admin, reopen).block(text.wizardBlock(), at -> {
                String corner = at.getBlockX() + " " + at.getBlockY() + " " + at.getBlockZ();
                move(admin, id, at.getWorld().getName(), corner, corner);
                reopen.run();
            });
        }
    }

    private void move(Player admin, String id, String world, String min, String max) {
        save(map -> {
            map.computeIfPresent(id, (key, old) -> old.withPlace(world, min, max));
            return map;
        });
        send(admin, messages.get().changed(), Values.of("trigger", id));
    }

    private void add(Player admin, boolean area) {
        TriggersMessages text = messages.get();
        Runnable reopen = () -> openAdmin(admin, back);
        admin.closeInventory();
        if (area) {
            setup(admin, reopen).area(text.wizardArea(), result -> {
                var a = result.first();
                var b = result.second();
                create(admin, result.world().fallbackName(), a.x() + " " + a.y() + " " + a.z(), b.x() + " " + b.y() + " " + b.z(),
                        true, reopen);
            });
        } else {
            setup(admin, reopen).block(text.wizardBlock(), at -> {
                String corner = at.getBlockX() + " " + at.getBlockY() + " " + at.getBlockZ();
                create(admin, at.getWorld().getName(), corner, corner, false, reopen);
            });
        }
    }

    private void create(Player admin, String world, String min, String max, boolean area, Runnable reopen) {
        Map<String, TriggersSettings.Trigger> list = settings.get().list();
        if (!area && list.values().stream().anyMatch(t -> !t.area() && t.world().equals(world) && t.min().equals(min))) {
            send(admin, messages.get().samePlace(), Values.of());
            reopen.run();
            return;
        }
        int number = list.size() + 1;
        while (list.containsKey("trigger-" + number)) number++;
        String id = "trigger-" + number;
        TriggersSettings.Trigger fresh = new TriggersSettings.Trigger();
        save(map -> {
            map.put(id, new TriggersSettings.Trigger(world, min, max, area, "", fresh.cooldown(), List.of(), List.of()));
            return map;
        });
        send(admin, messages.get().added(), Values.of("trigger", id));
        openTrigger(admin, id);
    }

    private void change(Player viewer, String id, UnaryOperator<TriggersSettings.Trigger> edit) {
        save(list -> {
            TriggersSettings.Trigger old = list.get(id);
            if (old != null) list.put(id, edit.apply(old));
            return list;
        });
        send(viewer, messages.get().changed(), Values.of("trigger", id));
    }

    private void save(UnaryOperator<Map<String, TriggersSettings.Trigger>> change) {
        settings.update(current -> new TriggersSettings(change.apply(new LinkedHashMap<>(current.list()))));
        build();
    }

    private void send(Player to, String line, Values values) {
        PluginMessages.of(plugin()).send(to, line, values);
    }
}
