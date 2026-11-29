package net.exylia.exyliaLobby.module.parkour;

import net.exylia.exyliaLobby.Permissions;
import net.exylia.exyliaLobby.config.LobbyMessages;
import net.exylia.exyliaLobby.module.shared.AdminScreens;
import net.exylia.exyliaLobby.module.shared.Cards;
import net.exylia.exyliaLobby.module.shared.Panel;
import net.exylia.lib.action.ActionResult;
import net.exylia.lib.action.PluginActions;
import net.exylia.lib.input.Inputs;
import net.exylia.lib.web.WebEditor;
import net.exylia.lib.util.teleport.Teleports;
import net.exylia.lib.text.Lore;
import net.exylia.lib.text.Values;
import net.exylia.lib.ui.Menus;
import net.exylia.lib.ui.UiEntry;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The staff screens: the module screen's three cards, the course list and editor, and the endless area and theme lists
 * with a screen each. A click on a row opens its screen, where every setting is one card. Every edit goes through the
 * same {@link ParkourModule} methods the {@code /lobbyadmin parkour} commands use.
 */
final class ParkourAdminScreens {

    static final String EDITOR = "admin/parkour/editor";

    private final ParkourModule module;
    private AdminScreens courses;
    private AdminScreens areas;
    private AdminScreens themes;

    ParkourAdminScreens(ParkourModule module) {
        this.module = module;
    }

    void register() {
        module.ctx().hub().menu(EDITOR);
        courses = new AdminScreens(module.ctx(), "parkour", this::courseClick);
        courses.register();
        areas = new AdminScreens(module.ctx(), "parkour-areas", this::areaClick);
        areas.register();
        themes = new AdminScreens(module.ctx(), "parkour-themes", this::themeClick);
        themes.register();
    }

    void clear() {
        for (AdminScreens screen : new AdminScreens[]{courses, areas, themes}) {
            if (screen != null) screen.clear();
        }
    }

    void registerActions(PluginActions actions) {
        actions.registerSync("parkour_edit", Permissions.ADMIN, (action, args) -> {
            edit(action.player(), args.string(0, ""), args.string(1, ""));
            return ActionResult.success();
        });
    }

    // ======================== module screen ========================

    /** The cards of the module's screen: courses, endless areas and themes, each with how many there are. */
    List<Panel.Card> hubCards(Player viewer) {
        ParkourMessages.Staff t = module.text().staff();
        LobbyMessages.Admin shared = module.ctx().messages().get().admin();
        return List.of(
                hubCard(shared, "FILLED_MAP", t.titleCourses(), t.hubCoursesText(), "check", module.catalogue().courses().size(),
                        this::openCourses),
                hubCard(shared, "GRASS_BLOCK", t.titleAreas(), t.hubAreasText(), "map", module.rules().endless().areas().size(),
                        this::openAreas),
                hubCard(shared, "PAINTING", t.titleThemes(), t.hubThemesText(), "pickaxe", module.themeSet().themes().size(),
                        this::openThemes));
    }

    private Panel.Card hubCard(LobbyMessages.Admin shared, String icon, String title, List<String> text, String statIcon, int count,
                               java.util.function.Consumer<Player> open) {
        Lore lore = Lore.of(Lore.Tone.PRIMARY).subtitle(module.text().staff().hubKind()).section(shared.information());
        text.forEach(lore::text);
        lore.section("✦", shared.status()).stat(statIcon, "info", title, String.valueOf(count)).action(shared.open());
        return Panel.Card.of(icon, Lore.name(Lore.Tone.PRIMARY, moduleName(), title), lore.lines(), (who, click) -> open.accept(who));
    }

    private String moduleName() {
        return module.ctx().hub().names().of(ParkourModule.ID).name();
    }

    /** Back to the module's own screen. */
    private void openModule(Player admin) {
        module.ctx().hub().openModule(admin, ParkourModule.ID);
    }

    // ======================== courses ========================

    void openCourses(Player admin) {
        ParkourMessages.Staff t = module.text().staff();
        courses.open(admin, () -> openModule(admin), moduleName(), t.titleCourses(), t.kindCourse(), List.of(
                button("WRITABLE_BOOK", t.createCourse(), this::create)), () -> courseRows());
    }

    private List<UiEntry> courseRows() {
        ParkourMessages.Screens t = module.text().screens();
        ParkourMessages.Staff staff = module.text().staff();
        List<UiEntry> rows = new ArrayList<>();
        module.catalogue().courses().forEach((id, course) -> rows.add(AdminScreens.row(id, icon(course.icon(), "FEATHER"), course.name(),
                course.ready() ? staff.subtitleCourseReady() : staff.subtitleCourseSetup(),
                List.of(AdminScreens.stat("star", staff.labelDifficulty(), "{info}" + course.difficulty()),
                        AdminScreens.stat("check", staff.labelCheckpoints(), "{info}" + course.checkpoints().size()),
                        AdminScreens.stat("redstone", staff.labelState(), course.enabled() ? t.on() : t.off())),
                List.of(courses.openLine()), course.enabled())));
        return rows;
    }

    private void courseClick(Player admin, String click, String id) {
        if (module.catalogue().courses().containsKey(id)) openEditor(admin, id);
    }

    private void create(Player admin) {
        admin.closeInventory();
        var inputs = Inputs.of(module.ctx().plugin());
        Runnable reopen = () -> openCourses(admin);
        inputs.answered(admin, inputs.slug(admin, module.text().screens().promptCourse())
                .validate(name -> !module.catalogue().courses().containsKey(ParkourCourses.id(name)),
                        Values.of("course", "").apply(module.text().courseExists()))
                .transports(AdminScreens.NO_SCREEN).open(), name -> module.create(admin, name, reopen), reopen);
    }

    // ======================== editor ========================

    void openEditor(Player admin, String id) {
        ParkourMessages.Screens t = module.text().screens();
        Supplier<ParkourCourses.Course> course = () -> {
            ParkourCourses.Course found = module.catalogue().courses().get(id);
            return found == null ? new ParkourCourses.Course() : found;
        };
        Menus.of(module.ctx().plugin()).open(admin, EDITOR, Map.ofEntries(
                Map.entry("course_id", id),
                Map.entry("course_name", (Supplier<String>) () -> course.get().name()),
                Map.entry("course_state", (Supplier<String>) () -> course.get().ready() ? t.ready() : t.notReady()),
                Map.entry("start_state", (Supplier<String>) () -> course.get().start().placed() ? t.placed() : t.notPlaced()),
                Map.entry("finish_state", (Supplier<String>) () -> course.get().finish().placed() ? t.placed() : t.notPlaced()),
                Map.entry("checkpoints", (Supplier<String>) () -> String.valueOf(course.get().checkpoints().size())),
                Map.entry("kills", (Supplier<String>) () -> String.valueOf(course.get().killBlocks().size())),
                Map.entry("medals", (Supplier<String>) () -> {
                    ParkourCourses.Medals medals = course.get().medals();
                    return trim(medals.gold()) + "{letters_black}/{info}" + trim(medals.silver()) + "{letters_black}/{info}" + trim(medals.bronze());
                }),
                Map.entry("difficulty", (Supplier<String>) () -> course.get().difficulty()),
                Map.entry("enabled", (Supplier<String>) () -> course.get().enabled() ? t.on() : t.off())));
    }

    private static String trim(double seconds) {
        return seconds == Math.floor(seconds) ? String.valueOf((long) seconds) : String.valueOf(seconds);
    }

    private void edit(Player admin, String op, String id) {
        if (!module.catalogue().courses().containsKey(id)) {
            openCourses(admin);
            return;
        }
        Runnable reopen = () -> openEditor(admin, id);
        switch (op) {
            case "start" -> {
                module.setStart(admin, id, reopen);
                return;
            }
            case "checkpoint" -> {
                module.addCheckpoint(admin, id, reopen);
                return;
            }
            case "finish" -> {
                module.setFinish(admin, id, reopen);
                return;
            }
            case "kill" -> {
                module.addKill(admin, id, reopen);
                return;
            }
            case "board" -> {
                module.board(admin, id, reopen);
                return;
            }
            case "enabled" -> module.toggleCourse(admin, id);
            case "back" -> {
                openCourses(admin);
                return;
            }
            case "rewards" -> {
                admin.closeInventory();
                WebEditor.open(admin, module.ctx().plugin());
                return;
            }
            case "difficulty" -> {
                difficulty(admin, id, reopen);
                return;
            }
            case "medals" -> {
                medals(admin, id, reopen);
                return;
            }
            case "delete" -> {
                admin.closeInventory();
                module.delete(admin, id, deleted -> {
                    if (deleted) openCourses(admin);
                    else reopen.run();
                });
                return;
            }
            default -> {
                return;
            }
        }
        Menus.of(module.ctx().plugin()).update(admin, EDITOR, Map.of());
    }

    private void difficulty(Player admin, String id, Runnable reopen) {
        admin.closeInventory();
        var inputs = Inputs.of(module.ctx().plugin());
        inputs.answered(admin, inputs.text(admin, module.text().screens().promptDifficulty()).maxLength(16)
                .defaultValue(module.catalogue().courses().get(id).difficulty()).transports(AdminScreens.NO_SCREEN).open(), value -> {
            module.setDifficulty(admin, id, value.trim());
            reopen.run();
        }, reopen);
    }

    private void medals(Player admin, String id, Runnable reopen) {
        ParkourMessages.Screens t = module.text().screens();
        ParkourCourses.Medals now = module.catalogue().courses().get(id).medals();
        admin.closeInventory();
        number(admin, t.promptGold(), now.gold(), reopen, gold ->
                number(admin, t.promptSilver(), now.silver(), reopen, silver ->
                        number(admin, t.promptBronze(), now.bronze(), reopen, bronze -> {
                            module.setMedals(admin, id, gold, silver, bronze);
                            reopen.run();
                        })));
    }

    private void number(Player admin, String prompt, double current, Runnable cancel, java.util.function.DoubleConsumer next) {
        var inputs = Inputs.of(module.ctx().plugin());
        inputs.answered(admin, inputs.decimal(admin, prompt).range(BigDecimal.ZERO, BigDecimal.valueOf(36000))
                .defaultValue(BigDecimal.valueOf(current)).transports(AdminScreens.NO_SCREEN).open(), value -> next.accept(value.doubleValue()), cancel);
    }

    // ======================== endless areas ========================

    void openAreas(Player admin) {
        ParkourMessages.Staff t = module.text().staff();
        areas.open(admin, () -> openModule(admin), moduleName(), t.titleAreas(), t.kindArea(), List.of(
                button("GRASS_BLOCK", t.addArea(), this::addArea)), () -> areaRows());
    }

    private List<UiEntry> areaRows() {
        ParkourMessages.Staff t = module.text().staff();
        List<UiEntry> rows = new ArrayList<>();
        module.rules().endless().areas().forEach((id, area) -> rows.add(AdminScreens.row(id, "GRASS_BLOCK", id, t.subtitleArea(),
                List.of(AdminScreens.stat("map", t.labelWorld(), "{info}" + area.world()), AdminScreens.stat("compass", t.labelStart(), "{info}" + area.start())),
                List.of(areas.openLine()), false)));
        return rows;
    }

    private void areaClick(Player admin, String click, String id) {
        if (module.rules().endless().areas().containsKey(id)) openArea(admin, id);
    }

    private void addArea(Player admin) {
        admin.closeInventory();
        var inputs = Inputs.of(module.ctx().plugin());
        inputs.answered(admin, inputs.slug(admin, module.text().screens().promptArea()).transports(AdminScreens.NO_SCREEN).open(), name -> {
            String id = ParkourCourses.id(name);
            // Its screen opens when the wizard saved it; the list when it was cancelled.
            module.endlessArea(admin, name, () -> {
                if (module.rules().endless().areas().containsKey(id)) openArea(admin, id);
                else openAreas(admin);
            });
        }, () -> openAreas(admin));
    }

    /** One area's screen: where it is and where runs start, a way to it and a way to delete it. */
    private void openArea(Player admin, String id) {
        Panel.open(module.ctx().plugin(), admin, () -> areaSpec(admin, id));
    }

    private Panel.Spec areaSpec(Player admin, String id) {
        ParkourMessages.Staff t = module.text().staff();
        LobbyMessages.Admin shared = module.ctx().messages().get().admin();
        ParkourSettings.Area area = module.rules().endless().areas().getOrDefault(id, new ParkourSettings.Area());
        Runnable reopen = () -> openArea(admin, id);
        String heading = t.headings().get(Math.floorMod(area.heading(), t.headings().size()));

        Lore head = Lore.of(Lore.Tone.PRIMARY).subtitle(t.subtitleArea()).section(shared.information());
        t.areaHeaderText().forEach(head::text);
        head.section("✦", shared.status()).stat("map", "info", t.labelWorld(), area.world());
        Panel.Card header = Panel.Card.of("GRASS_BLOCK", Lore.name(Lore.Tone.PRIMARY, t.kindArea(), id), head.lines(), null);

        Lore start = Lore.of(Lore.Tone.PRIMARY).subtitle(t.settingKindArea()).section(shared.information());
        t.areaStartText().forEach(start::text);
        start.section("✦", shared.status()).stat("compass", "info", t.labelStart(), area.start())
                .stat("arrow", "info", t.labelHeading(), heading).action(t.areaStartClick());
        List<Panel.Card> cards = List.of(
                Cards.setting(shared, "SPYGLASS", t.kindArea(), t.areaBoxName(), t.settingKindArea(), t.areaBoxText(),
                        "map", t.labelWorld(), "info", area.world(), t.areaBoxClick(),
                        (who, click) -> {
                            who.closeInventory();
                            module.endlessArea(who, id, reopen);
                        }),
                Panel.Card.of("LIME_BED", Lore.name(Lore.Tone.PRIMARY, t.kindArea(), t.areaStartName()), start.lines(),
                        (who, click) -> module.setAreaStart(who, id, reopen)));

        Panel.Card teleport = Cards.teleport(shared, t.kindArea(), who -> teleport(who, area));
        Panel.Card delete = Cards.delete(shared, t.kindArea(), t.areaDeleteText(), who -> {
            who.closeInventory();
            module.deleteArea(who, id, deleted -> {
                if (deleted) openAreas(who);
                else reopen.run();
            });
        });
        return new Panel.Spec(Values.of("area", id).apply(t.titleArea()), header, cards, teleport,
                Cards.back(shared, t.titleAreas(), who -> openAreas(who)), delete);
    }

    private void teleport(Player admin, ParkourSettings.Area area) {
        String[] at = area.start().trim().split("\\s+");
        World world = Bukkit.getWorld(area.world());
        if (world == null || at.length != 3) return;
        try {
            Location target = new Location(world, Integer.parseInt(at[0]) + 0.5, Integer.parseInt(at[1]) + 1, Integer.parseInt(at[2]) + 0.5,
                    admin.getLocation().getYaw(), admin.getLocation().getPitch());
            admin.closeInventory();
            Teleports.of(module.ctx().plugin()).to(admin, target).warmup(0).start();
        } catch (NumberFormatException ignored) {
            // A hand-edited start that is not "x y z": nothing to go to.
        }
    }

    // ======================== themes ========================

    void openThemes(Player admin) {
        ParkourMessages.Staff t = module.text().staff();
        themes.open(admin, () -> openModule(admin), moduleName(), t.titleThemes(), t.kindTheme(), List.of(
                button("PAINTING", t.editThemes(), player -> {
                    player.closeInventory();
                    WebEditor.open(player, module.ctx().plugin());
                }),
                button("LIME_DYE", t.enableThemes(), player -> {
                    module.enableAllThemes();
                    themes.update(player);
                })),
                () -> themeRows());
    }

    private List<UiEntry> themeRows() {
        ParkourMessages.Screens t = module.text().screens();
        ParkourMessages.Staff staff = module.text().staff();
        List<UiEntry> rows = new ArrayList<>();
        module.themeSet().themes().forEach((id, theme) -> rows.add(AdminScreens.row(id, icon(theme.floor(), "STONE"), id, staff.subtitleTheme(),
                List.of(AdminScreens.stat("redstone", staff.labelState(), theme.enabled() ? t.on() : t.off()),
                        AdminScreens.stat("pickaxe", staff.labelFloor(), "{info}" + theme.floor())),
                List.of(themes.openLine()), theme.enabled())));
        return rows;
    }

    private void themeClick(Player admin, String click, String id) {
        if (module.themeSet().themes().containsKey(id)) openTheme(admin, id);
    }

    /** One theme's screen: its switch and the way to its blocks. */
    private void openTheme(Player admin, String id) {
        Panel.open(module.ctx().plugin(), admin, () -> themeSpec(id));
    }

    private Panel.Spec themeSpec(String id) {
        ParkourMessages.Staff t = module.text().staff();
        LobbyMessages.Admin shared = module.ctx().messages().get().admin();
        LobbyMessages.Modules states = module.ctx().messages().get().modules();
        ParkourThemes.Theme theme = module.themeSet().themes().getOrDefault(id, new ParkourThemes.Theme());
        boolean on = theme.enabled();
        Lore.Tone tone = on ? Lore.Tone.SUCCESS : Lore.Tone.PRIMARY;

        Lore head = Lore.of(tone).subtitle(t.subtitleTheme()).section(shared.information());
        t.themeHeaderText().forEach(head::text);
        head.section("✦", shared.status()).stat("redstone", "info", t.labelState(), on ? states.on() : states.off())
                .action(on ? shared.turnOff() : shared.turnOn());
        Panel.Card header = new Panel.Card(icon(theme.floor(), "STONE"), Lore.name(tone, t.kindTheme(), id), head.lines(), on,
                (who, click) -> {
                    module.toggleTheme(who, id);
                    Panel.refresh(module.ctx().plugin(), who);
                });
        Panel.Card blocks = Cards.setting(shared, "BRICKS", t.kindTheme(), t.themeBlocksName(), t.settingKindTheme(), t.themeBlocksText(),
                "pickaxe", t.labelFloor(), "info", theme.floor(), t.themeBlocksClick(), (who, click) -> {
                    who.closeInventory();
                    WebEditor.open(who, module.ctx().plugin());
                });
        return new Panel.Spec(Values.of("theme", id).apply(t.titleTheme()), header, List.of(blocks), null,
                Cards.back(shared, t.titleThemes(), who -> openThemes(who)), null);
    }

    private static AdminScreens.Add button(String icon, ParkourMessages.Button text, java.util.function.Consumer<Player> run) {
        return new AdminScreens.Add(icon, text.title(), text.text(), text.click(), "", run);
    }

    /** A block or item name as a material, with block data after {@code [} dropped; the fallback when it is not one. */
    private static String icon(String written, String fallback) {
        String name = written == null ? "" : written.split("\\[")[0];
        Material material = Material.matchMaterial(name);
        return material == null || !material.isItem() ? fallback : material.name();
    }
}
