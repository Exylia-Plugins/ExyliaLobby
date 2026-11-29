package net.exylia.exyliaLobby.module.movement;

import net.exylia.exyliaLobby.module.Busy;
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
import net.exylia.lib.task.Tasks;
import net.exylia.lib.config.ConfigFile;
import net.exylia.lib.movement.DoubleJump;
import net.exylia.lib.movement.JumpPad;
import net.exylia.lib.movement.JumpPads;
import net.exylia.lib.movement.PadTrigger;
import net.exylia.lib.text.PluginMessages;
import net.exylia.lib.text.Values;
import net.exylia.lib.ui.UiEntry;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * Double jump and launch pads inside the lobby. Players held by another module ({@link Busy}: a parkour run, a PvP
 * fight) are left alone. Pads are edited in game from the module's admin screen and stored in its settings.
 */
public final class MovementModule extends LobbyModule {

    public static final String ID = "movement";

    private ConfigFile<MovementSettings> settings;
    private ConfigFile<MovementMessages> messages;
    private DoubleJump doubleJump;
    private JumpPads pads;
    private AdminScreens screens;

    public MovementModule(@NotNull LobbyContext context) {
        super(ID, context);
    }

    @Override
    public @NotNull Material icon() {
        return Material.SLIME_BLOCK;
    }

    @Override
    protected void registerConfigs() {
        settings = settings(MovementSettings.class, b -> b.version(2).migration(1, MovementSettings::oneBlockPerPad));
        messages = messages(MovementMessages.class);
    }

    @Override
    protected void start() {
        screens = new AdminScreens(context, ID, this::click);
        screens.register();
        build();
        settings.onReload(reloaded -> {
            if (isEnabled()) build();
        });
    }

    @Override
    protected void stop() {
        if (doubleJump != null) doubleJump.stop();
        if (pads != null) pads.stop();
        doubleJump = null;
        pads = null;
        screens.clear();
    }

    /** Whether the player may be moved by us now: in the lobby and not held by a run or a fight. */
    private boolean free(Player player) {
        return context.areas().contains(player) && !Busy.any(context, player);
    }

    private void build() {
        if (doubleJump != null) doubleJump.stop();
        if (pads != null) pads.stop();
        MovementSettings.DoubleJump jump = settings.get().doubleJump();
        doubleJump = null;
        if (jump.enabled()) {
            DoubleJump.Builder builder = DoubleJump.of(plugin())
                    .forward(jump.forward()).vertical(jump.vertical())
                    .cooldown(jump.cooldown()).effect(jump.effect())
                    .when(this::free);
            if (!jump.permission().isBlank()) builder.permission(jump.permission());
            doubleJump = builder.start();
        }
        MovementSettings.Pads config = settings.get().pads();
        pads = null;
        if (config.enabled()) {
            pads = JumpPads.of(plugin()).cooldown(config.cooldown()).when(this::free).pads(padList()).start();
        }
    }

    private List<JumpPad> padList() {
        MovementSettings.Pads config = settings.get().pads();
        List<JumpPad> list = new ArrayList<>();
        for (Map.Entry<String, MovementSettings.Pad> entry : config.list().entrySet()) {
            MovementSettings.Pad pad = entry.getValue();
            if (pad.disabled()) continue;
            for (int i = 0; i < pad.blocks().size(); i++) {
                String[] at = pad.blocks().get(i).trim().split("\\s+");
                if (at.length != 4) {
                    plugin().getLogger().warning("Launch pad " + entry.getKey() + ": '" + pad.blocks().get(i) + "' is not 'world x y z', skipped.");
                    continue;
                }
                JumpPad built;
                try {
                    built = JumpPad.of(entry.getKey() + "#" + i, new PadTrigger.At(at[0], Integer.parseInt(at[1]),
                            Integer.parseInt(at[2]), Integer.parseInt(at[3])), pad.power(), pad.vertical()).withEffect(config.effect());
                } catch (NumberFormatException e) {
                    plugin().getLogger().warning("Launch pad " + entry.getKey() + ": '" + pad.blocks().get(i) + "' is not 'world x y z', skipped.");
                    continue;
                }
                list.add((pad.fixed() ? built.towards((float) pad.yaw()) : built).withGlide(pad.glide()));
            }
        }
        return list;
    }

    /** Saves the pads and hands them to the library. */
    private void savePads(UnaryOperator<Map<String, MovementSettings.Pad>> change) {
        settings.update(current -> {
            Map<String, MovementSettings.Pad> list = change.apply(new LinkedHashMap<>(current.pads().list()));
            MovementSettings.Pads old = current.pads();
            return new MovementSettings(current.doubleJump(), new MovementSettings.Pads(old.enabled(), old.cooldown(), old.effect(), list));
        });
        if (pads != null) pads.set(padList());
    }

    // ======================== admin ========================

    @Override
    public boolean hasAdmin() {
        return true;
    }

    @Override
    public @NotNull List<Panel.Card> hubCards(@NotNull Player viewer, @NotNull Runnable hub) {
        MovementMessages text = messages.get();
        LobbyMessages.Admin shared = context.messages().get().admin();
        Lore lore = Lore.of(Lore.Tone.PRIMARY).subtitle(text.listKind()).section(shared.information());
        text.padsText().forEach(lore::text);
        lore.section("✦", shared.status()).stat("map", "info", text.padsCount(), String.valueOf(settings.get().pads().list().size()))
                .action(shared.open());
        return List.of(Panel.Card.of("SLIME_BLOCK", Lore.name(Lore.Tone.PRIMARY, names().name(), text.padsName()), lore.lines(),
                (who, click) -> openAdmin(who, hub)));
    }

    private net.exylia.exyliaLobby.config.ModuleNames.Info names() {
        return context.hub().names().of(ID);
    }

    @Override
    public void openAdmin(@NotNull Player viewer, @NotNull Runnable back) {
        this.back = back;
        MovementMessages text = messages.get();
        screens.open(viewer, back, names().name(), text.listTitle(), text.listKind(), List.of(
                new AdminScreens.Add("SLIME_BLOCK", text.addPadTitle(), text.addPadText(), text.addPadClick(), "", this::add)),
                this::rows);
    }

    private volatile Runnable back = () -> {
    };

    private List<UiEntry> rows() {
        MovementMessages text = messages.get();
        List<UiEntry> rows = new ArrayList<>();
        for (Map.Entry<String, MovementSettings.Pad> entry : settings.get().pads().list().entrySet()) {
            MovementSettings.Pad pad = entry.getValue();
            rows.add(AdminScreens.row(entry.getKey(), "SLIME_BLOCK", entry.getKey(), text.rowSubtitle(), List.of(
                    AdminScreens.stat("on", text.labelState(), state(!pad.disabled())),
                    AdminScreens.stat("map", text.labelBlocks(), "{info}" + pad.blocks().size()),
                    AdminScreens.stat("blaze", text.labelPower(), "{info}" + pad.power()),
                    AdminScreens.stat("arrow", text.labelVertical(), "{info}" + pad.vertical()),
                    AdminScreens.stat("compass", text.labelDirection(), direction(pad))),
                    List.of(screens.openLine()), !pad.disabled()));
        }
        return rows;
    }

    private String direction(MovementSettings.Pad pad) {
        MovementMessages text = messages.get();
        return pad.fixed() ? Values.of("yaw", Math.round(pad.yaw())).apply(text.directionFixed()) : text.directionLook();
    }

    private String state(boolean on) {
        LobbyMessages.Modules states = context.messages().get().modules();
        return on ? states.on() : states.off();
    }

    private void click(Player viewer, String click, String id) {
        if (settings.get().pads().list().containsKey(id)) openPad(viewer, id);
    }

    /** One pad's screen: its switch, how it throws, its blocks, a way to it and a way to delete it. */
    private void openPad(Player viewer, String id) {
        Panel.open(plugin(), viewer, () -> padSpec(viewer, id));
    }

    private Panel.Spec padSpec(Player viewer, String id) {
        MovementMessages text = messages.get();
        LobbyMessages.Admin shared = context.messages().get().admin();
        MovementSettings.Pad pad = settings.get().pads().list().getOrDefault(id, new MovementSettings.Pad());
        Runnable reopen = () -> openPad(viewer, id);
        Runnable list = () -> openAdmin(viewer, back);

        boolean on = !pad.disabled();
        Lore head = Lore.of(on ? Lore.Tone.SUCCESS : Lore.Tone.PRIMARY).subtitle(text.listKind()).section(shared.information());
        text.headerText().forEach(head::text);
        head.section("✦", shared.status()).stat("redstone", "info", text.labelState(), state(on))
                .action(on ? shared.turnOff() : shared.turnOn());
        Panel.Card header = new Panel.Card("SLIME_BLOCK", Lore.name(on ? Lore.Tone.SUCCESS : Lore.Tone.PRIMARY, text.listKind(), id),
                head.lines(), on, (who, click) -> {
                    change(who, id, current -> current.withDisabled(!current.disabled()));
                    Panel.refresh(plugin(), who);
                });

        List<Panel.Card> cards = new ArrayList<>();
        cards.add(Cards.setting(shared, "BLAZE_POWDER", text.listKind(), text.labelPower(), text.settingKind(), text.powerText(),
                "blaze", text.labelPower(), "info", String.valueOf(pad.power()), shared.change(),
                (who, click) -> ask(who, text.promptPower(), pad.power(), 0.1, 8,
                        value -> change(who, id, current -> current.withPower(value)), reopen)));
        cards.add(Cards.setting(shared, "FEATHER", text.listKind(), text.labelVertical(), text.settingKind(), text.verticalText(),
                "arrow", text.labelVertical(), "info", String.valueOf(pad.vertical()), shared.change(),
                (who, click) -> ask(who, text.promptVertical(), pad.vertical(), 0.1, 4,
                        value -> change(who, id, current -> current.withVertical(value)), reopen)));
        cards.add(Cards.setting(shared, "COMPASS", text.listKind(), text.labelDirection(), text.settingKind(), text.directionText(),
                "compass", text.labelDirection(), "info", direction(pad),
                pad.fixed() ? text.directionClickLook() : text.directionClickFixed(),
                (who, click) -> {
                    if (pad.fixed()) {
                        change(who, id, current -> current.aimed(false, current.yaw()));
                        Panel.refresh(plugin(), who);
                    } else {
                        aim(who, id, reopen);
                    }
                }));
        if (pad.fixed()) {
            cards.add(Cards.setting(shared, "SPYGLASS", text.listKind(), text.aimName(), text.settingKind(), text.aimText(),
                    "compass", text.labelDirection(), "info", direction(pad), text.aimClick(),
                    (who, click) -> aim(who, id, reopen)));
        }
        cards.add(Cards.setting(shared, "ELYTRA", text.listKind(), text.labelGlide(), text.settingKind(), text.glideText(),
                "feather", text.labelGlide(), "info", state(pad.glide()), shared.change(),
                (who, click) -> {
                    change(who, id, current -> current.withGlide(!current.glide()));
                    Panel.refresh(plugin(), who);
                }));
        cards.add(Cards.setting(shared, "GRASS_BLOCK", text.listKind(), text.labelBlocks(), text.settingKind(), text.blocksText(),
                "map", text.labelBlocks(), "info", String.valueOf(pad.blocks().size()), text.blocksClick(),
                (who, click) -> {
                    who.closeInventory();
                    editBlocks(who, id, reopen);
                }));

        Panel.Card teleport = pad.blocks().isEmpty() ? null : Cards.teleport(shared, text.listKind(), who -> teleport(who, pad));
        Panel.Card delete = Cards.delete(shared, text.listKind(), text.deleteText(),
                who -> screens.confirm(who, Values.of("pad", id).apply(text.confirmRemove()), () -> {
                    savePads(pads -> {
                        pads.remove(id);
                        return pads;
                    });
                    send(who, text.padRemoved(), Values.of("pad", id));
                    list.run();
                }, reopen));
        return new Panel.Spec(Values.of("pad", id).apply(text.detailTitle()), header, cards, teleport,
                Cards.back(shared, text.listTitle(), who -> list.run()), delete);
    }

    /** Stand on the pad looking where it throws and sneak-click: the aim is a facing, asked the way a spawn is. */
    private void aim(Player viewer, String id, Runnable reopen) {
        viewer.closeInventory();
        setup(viewer, reopen).spawn(messages.get().wizardAim(), id, where -> {
            change(viewer, id, current -> current.aimed(true, where.getYaw()));
            reopen.run();
        });
    }

    private void teleport(Player viewer, MovementSettings.Pad pad) {
        String[] at = pad.blocks().get(0).trim().split("\\s+");
        World world = at.length == 4 ? Bukkit.getWorld(at[0]) : null;
        if (world == null) return;
        try {
            Location target = new Location(world, Integer.parseInt(at[1]) + 0.5, Integer.parseInt(at[2]) + 1, Integer.parseInt(at[3]) + 0.5,
                    viewer.getLocation().getYaw(), viewer.getLocation().getPitch());
            viewer.closeInventory();
            Teleports.of(plugin()).to(viewer, target).warmup(0).start();
        } catch (NumberFormatException ignored) {
            // A hand-edited block that is not "world x y z": nothing to go to.
        }
    }

    /**
     * Click blocks to add them to the pad or take them off, all in one go; a sneak-click (or the cancel word) brings
     * the admin back to the pad's screen.
     */
    private void editBlocks(Player viewer, String id, Runnable reopen) {
        MovementMessages text = messages.get();
        setup(viewer, reopen).blocks(text.wizardBlocks(), id, at -> {
            MovementSettings.Pad pad = settings.get().pads().list().get(id);
            if (pad == null) return;
            String block = MovementSettings.block(at.getWorld().getName(), at.getBlockX(), at.getBlockY(), at.getBlockZ());
            String other = owner(block);
            if (other != null && !other.equals(id)) {
                send(viewer, text.samePlace(), Values.of());
                return;
            }
            List<String> blocks = new ArrayList<>(pad.blocks());
            boolean added = !blocks.remove(block);
            if (added) blocks.add(block);
            savePads(list -> {
                list.computeIfPresent(id, (key, old) -> old.withBlocks(blocks));
                return list;
            });
            send(viewer, added ? text.blockAdded() : text.blockRemoved(), Values.of("pad", id).put("count", blocks.size()));
        });
    }

    /** The pad that throws from a block, or {@code null}. */
    private String owner(String block) {
        for (Map.Entry<String, MovementSettings.Pad> entry : settings.get().pads().list().entrySet()) {
            if (entry.getValue().blocks().contains(block)) return entry.getKey();
        }
        return null;
    }

    private void ask(Player viewer, String prompt, double current, double min, double max,
                     java.util.function.DoubleConsumer apply, Runnable reopen) {
        viewer.closeInventory();
        screens.inputs().answered(viewer, screens.inputs().decimal(viewer, prompt)
                        .range(BigDecimal.valueOf(min), BigDecimal.valueOf(max)).defaultValue(BigDecimal.valueOf(current)).transports(AdminScreens.NO_SCREEN).open(),
                value -> {
                    apply.accept(value.doubleValue());
                    reopen.run();
                }, reopen);
    }

    private void change(Player viewer, String id, UnaryOperator<MovementSettings.Pad> edit) {
        savePads(list -> {
            MovementSettings.Pad old = list.get(id);
            if (old != null) list.put(id, edit.apply(old));
            return list;
        });
    }

    /** A new pad on a clicked block, throwing the way the runner looks; its screen opens next. */
    private void add(Player admin) {
        MovementMessages text = messages.get();
        Runnable reopen = () -> openAdmin(admin, back);
        admin.closeInventory();
        setup(admin, reopen).block(text.wizardPad(), at -> {
            Block block = at.getBlock();
            String place = MovementSettings.block(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
            if (owner(place) != null) {
                send(admin, text.samePlace(), Values.of());
                reopen.run();
                return;
            }
            int number = settings.get().pads().list().size() + 1;
            while (settings.get().pads().list().containsKey("pad-" + number)) number++;
            String id = "pad-" + number;
            savePads(list -> {
                list.put(id, new MovementSettings.Pad().withBlocks(new ArrayList<>(List.of(place))));
                return list;
            });
            send(admin, text.padAdded(), Values.of("pad", id));
            openPad(admin, id);
        });
    }

    // ======================== shared ========================

    /** The launch pad on a block, if any. */
    public java.util.Optional<String> padAt(@NotNull Location location) {
        return pads == null ? java.util.Optional.empty() : pads.padAt(location).map(pad -> pad.id().replaceFirst("#\\d+$", ""));
    }

    private void send(Player to, String line, Values values) {
        PluginMessages.of(plugin()).send(to, line, values);
    }
}
