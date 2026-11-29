package net.exylia.exyliaLobby.admin;

import net.exylia.exyliaLobby.ExyliaLobby;
import net.exylia.exyliaLobby.Permissions;
import net.exylia.exyliaLobby.config.LobbyMessages;
import net.exylia.exyliaLobby.config.ModuleNames;
import net.exylia.exyliaLobby.module.LobbyModule;
import net.exylia.exyliaLobby.module.shared.Cards;
import net.exylia.exyliaLobby.module.shared.Panel;
import net.exylia.lib.text.Lore;
import net.exylia.exyliaLobby.module.spawn.SpawnModule;
import net.exylia.lib.action.ActionResult;
import net.exylia.lib.action.Actions;
import net.exylia.lib.action.PluginActions;
import net.exylia.lib.config.Languages;
import net.exylia.lib.text.Text;
import net.exylia.lib.screen.ScreenSet;
import net.exylia.lib.screen.Screens;
import net.exylia.lib.ui.Menus;
import net.exylia.lib.ui.PluginMenus;
import net.exylia.lib.ui.UiEntry;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * {@code /lobbyadmin}: the hub, and the Modules screen where every module is switched live and opened.
 *
 * <p>Admin menus live under {@code lang/<language>/menus/admin/} and are regenerated from the jar on start.
 */
public final class AdminHub {

    public static final String HUB = "admin/hub";
    public static final String MODULES = "admin/modules";
    private static final String DIRECTORY = "menus/admin";
    private static final List<String> MENUS = List.of(HUB, MODULES, Panel.MENU);

    private final ExyliaLobby lobby;
    private final PluginMenus menus;
    private final SettingsMenus settings;
    private final List<String> extra = new ArrayList<>();

    public AdminHub(@NotNull ExyliaLobby lobby) {
        this.lobby = lobby;
        this.menus = Menus.of(lobby.getPlugin());
        this.settings = new SettingsMenus(lobby, menus, this);
        registerActions();
    }

    private volatile boolean ready;

    /**
     * A menu a module ships ({@code menus/<id>.yml} of the server's language), loaded with the core's on start and
     * reload. Menus compile their action lines when loaded, so this waits until every module's actions exist: until
     * the core's first {@link #load()} at start, and one tick when a module is switched on live (its actions are
     * registered after its start).
     */
    public void menu(@NotNull String id) {
        if (!extra.contains(id)) extra.add(id);
        if (ready) lobby.getTasks().run(() -> load(id));
    }

    public void load() {
        Languages.replace(lobby.getPlugin(), AdminHub.class, DIRECTORY);
        for (String id : MENUS) load(id);
        for (String id : SettingsMenus.menuIds()) load(id);
        for (String id : extra) load(id);
        loadScreens();
        ready = true;
    }

    /** Players' screens shipped in the jar (screens/*.html): each routes its menu id, so opening the menu opens it. */
    private static final List<String> SCREENS = List.of("gadgets", "parkour");

    /** Writes the packaged screens out and compiles them; a file the owner broke keeps its chest menu, and says why. */
    private void loadScreens() {
        ScreenSet screens = Screens.of(lobby.getPlugin()).files(AdminHub.class, "screens");
        screens.reload();
        for (String id : SCREENS) {
            try {
                screens.markup(id).problems().forEach(problem -> lobby.getDebug().warn("Screen " + problem));
            } catch (IllegalArgumentException broken) {
                lobby.getDebug().warn("Screen " + id + " could not be read, its chest menu opens instead: " + broken.getMessage());
            }
        }
    }

    private void load(String id) {
        File file = Languages.file(lobby.getPlugin(), "menus/" + id + ".yml");
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
            menus.load(id, yaml);
        } catch (IOException | InvalidConfigurationException failure) {
            lobby.getDebug().error("The " + id + " menu could not be read. Fix " + file.getPath() + " and reload.", failure);
        }
    }

    public void open(@NotNull Player viewer) {
        menus.open(viewer, HUB, Map.of(
                "modules_on", (java.util.function.Supplier<String>) () -> String.valueOf(lobby.getRegistered().stream().filter(LobbyModule::isEnabled).count()),
                "modules_total", String.valueOf(lobby.getRegistered().size())));
    }

    /** How each module is named and described. */
    public @NotNull ModuleNames names() {
        return lobby.getNames().get();
    }

    public void openModules(@NotNull Player viewer) {
        menus.open(viewer, MODULES, Map.of(), this::moduleRows);
    }

    private List<UiEntry> moduleRows() {
        LobbyMessages.Modules text = lobby.getMessages().get().modules();
        ModuleNames names = lobby.getNames().get();
        List<UiEntry> rows = new ArrayList<>();
        for (LobbyModule module : lobby.getRegistered()) {
            ModuleNames.Info info = names.of(module.getId());
            String id = module.getId();
            rows.add(UiEntry.of(id)
                    .with("module_id", id)
                    .with("module_icon", module.icon().name())
                    .withFormatted("module_name", info.name())
                    .withFormatted("module_description", String.join("<nl>", info.description().stream().map(line -> " {letters}" + line).toList()))
                    .withFormatted("module_state", () -> module.isEnabled() ? text.on() : text.off())
                    .with("module_glow", () -> String.valueOf(module.isEnabled()))
                    .withFormatted("module_click", lobby.getMessages().get().admin().configure())
                    .build());
        }
        return rows;
    }

    private void registerActions() {
        PluginActions actions = Actions.of(lobby.getPlugin());
        actions.registerSync("admin_hub", Permissions.ADMIN, (action, args) -> {
            open(action.player());
            return ActionResult.success();
        });
        actions.registerSync("admin_modules", Permissions.ADMIN, (action, args) -> {
            openModules(action.player());
            return ActionResult.success();
        });
        actions.registerSync("admin_areas", Permissions.ADMIN, (action, args) -> {
            openAreas(action.player());
            return ActionResult.success();
        });
        settings.register(actions, Permissions.ADMIN);
        actions.registerSync("admin_reload", Permissions.ADMIN, (action, args) -> {
            reload(action.player());
            return ActionResult.success();
        });
        Panel.register(lobby.getPlugin());
        actions.registerSync("module_toggle", Permissions.ADMIN, (action, args) -> {
            toggle(action.player(), args.string(0, ""));
            return ActionResult.success();
        });
        actions.registerSync("module_open", Permissions.ADMIN, (action, args) -> {
            openModule(action.player(), args.string(0, ""));
            return ActionResult.success();
        });
    }

    /** The lobby areas editor, which lives in the spawn module. */
    private void openAreas(Player viewer) {
        Optional<SpawnModule> spawn = lobby.getRegistered().stream()
                .filter(module -> module instanceof SpawnModule && module.isEnabled())
                .map(SpawnModule.class::cast).findFirst();
        if (spawn.isPresent()) {
            spawn.get().openAreas(viewer, "Admin", () -> open(viewer));
            return;
        }
        net.exylia.lib.text.PluginMessages.of(lobby.getPlugin()).send(viewer, lobby.getMessages().get().moduleOff(),
                net.exylia.lib.text.Values.of("module", lobby.getNames().get().of(SpawnModule.ID).name()));
    }

    public void reload(@NotNull Player viewer) {
        lobby.getReloads().run(viewer);
    }

    private Optional<LobbyModule> module(String id) {
        return lobby.getRegistered().stream().filter(module -> module.getId().equals(id)).findFirst();
    }

    /**
     * A module's screen, the one click of its card in the Modules list. A module that only has settings opens its
     * settings page (its header is the switch); one with content of its own, or one that is off, opens the shared
     * panel: the switch, its content cards, then Settings.
     */
    public void openModule(@NotNull Player viewer, @NotNull String id) {
        module(id).ifPresent(module -> {
            if (module.isEnabled() && !module.hasAdmin() && SettingsMenus.hasPage(id)) {
                settings.openPage(viewer, id);
                return;
            }
            Panel.open(lobby.getPlugin(), viewer, () -> moduleSpec(viewer, module));
        });
    }

    private Panel.Spec moduleSpec(Player viewer, LobbyModule module) {
        LobbyMessages.Admin text = lobby.getMessages().get().admin();
        ModuleNames.Info info = lobby.getNames().get().of(module.getId());
        boolean on = module.isEnabled();
        Runnable hub = () -> openModule(viewer, module.getId());

        List<Panel.Card> cards = new ArrayList<>();
        Panel.Card secondary = null;
        if (on) {
            cards.addAll(module.hubCards(viewer, hub));
            secondary = module.hubSecondary(viewer, hub);
            if (SettingsMenus.hasPage(module.getId())) {
                Lore lore = Lore.of(Lore.Tone.PRIMARY).subtitle(text.settingsKind()).section(text.information());
                text.settingsText().forEach(lore::text);
                cards.add(Panel.Card.of("COMPARATOR", Lore.name(Lore.Tone.PRIMARY, info.name(), text.settingsName()),
                        lore.action(text.open()).lines(), (who, click) -> settings.openPage(who, module.getId())));
            } else if (cards.isEmpty()) {
                Lore lore = Lore.of(Lore.Tone.INFO).subtitle(text.settingsKind()).section(text.information());
                text.fileOnly().forEach(line -> lore.text(line.replace("%file%", "modules/" + module.getId() + "/config.yml")));
                cards.add(Panel.Card.of("PAPER", Lore.name(Lore.Tone.INFO, info.name(), text.settingsName()), lore.lines(), null));
            }
        }
        return new Panel.Spec(text.moduleTitle().replace("%module%", info.name()), header(module, info, text), cards,
                secondary, Cards.back(text, text.modulesName(), this::openModules), null);
    }

    /** A module's header: what it does, whether it runs, and the click that switches it. */
    private Panel.Card header(LobbyModule module, ModuleNames.Info info, LobbyMessages.Admin text) {
        boolean on = module.isEnabled();
        LobbyMessages.Modules states = lobby.getMessages().get().modules();
        Lore lore = Lore.of(on ? Lore.Tone.SUCCESS : Lore.Tone.PRIMARY).subtitle(text.moduleKind()).section(text.information());
        info.description().forEach(lore::text);
        if (!on) text.offText().forEach(line -> lore.text("{highlight}" + line));
        lore.section("✦", text.status()).stat("redstone", "info", text.state(), on ? states.on() : states.off())
                .action(on ? text.turnOff() : text.turnOn());
        return new Panel.Card(module.icon().name(), Lore.name(on ? Lore.Tone.SUCCESS : Lore.Tone.PRIMARY, info.name()),
                lore.lines(), on, (viewer, click) -> toggle(viewer, module.getId()));
    }

    /** The settings page's way back: the module's screen when it has one, else the Modules list. */
    void settingsBack(@NotNull Player viewer, @NotNull String id) {
        if (module(id).map(LobbyModule::hasAdmin).orElse(false)) openModule(viewer, id);
        else openModules(viewer);
    }

    /** Opens a module's settings page. */
    public void openSettings(@NotNull Player viewer, @NotNull String moduleId) {
        settings.openPage(viewer, moduleId);
    }

    /** Switches a module and shows its screen as it is now. */
    void toggle(Player viewer, String id) {
        module(id).ifPresent(module -> ModuleSwitches.toggle(lobby, viewer, module, null,
                () -> lobby.getTasks().runAtEntity(viewer, () -> openModule(viewer, id))));
    }
}
