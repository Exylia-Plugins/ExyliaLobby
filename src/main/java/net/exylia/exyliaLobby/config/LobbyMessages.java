package net.exylia.exyliaLobby.config;

import java.util.List;

import net.exylia.lib.config.Comment;

/**
 * {@code lang/<language>/messages.yml}: what the core says. Each module has its own messages file.
 *
 * <p>Colours are palette tokens, so the server recolours every Exylia plugin from {@code colors.yml}.
 */
public record LobbyMessages(
        @Comment("Prefixed onto this plugin's chat lines as %prefix%")
        String prefix,

        @Comment("A command or button of a module that is switched off. %module% is its name.")
        String moduleOff,

        Modules modules,

        Areas areas,

        @Comment("Words every admin screen shares: module screens, detail screens, Back and Delete.")
        Admin admin) {

    public LobbyMessages() {
        this("{primary}&lLOBBY {letters_black}•<reset>",
                "[sound:ENTITY_VILLAGER_NO|0.7|1.0]%prefix% {letters}The {highlight}%module%{letters} module is switched off.",
                new Modules(), new Areas(), new Admin());
    }

    public LobbyMessages(String prefix, String moduleOff, Modules modules, Areas areas) {
        this(prefix, moduleOff, modules, areas, new Admin());
    }

    /**
     * The shared card words. {@code moduleTitle} is a module screen's title, with {@code %module%}; {@code fileOnly}
     * says where a module without in-game settings is set up, with {@code %file%}.
     */
    public record Admin(
            String moduleTitle,
            String moduleKind,
            String information,
            String status,
            String state,
            String turnOn,
            String turnOff,
            List<String> offText,
            List<String> fileOnly,
            String open,
            String configure,
            String change,
            String settingsName,
            String settingsKind,
            List<String> settingsText,
            String back,
            String modulesName,
            String deleteName,
            String deleteKind,
            String deleteClick,
            String confirmNote,
            String teleportName,
            String teleportKind,
            String teleportClick) {

        public Admin() {
            this("{primary}&lLOBBY {letters_black}» {highlight}%module%",
                    "Lobby module", "Information", "Status", "State",
                    "Click to turn on", "Click to turn off",
                    List.of("Turn the module on to", "set it up."),
                    List.of("Set up in its file:", "{highlight}%file%"),
                    "Click to open", "Click to configure", "Click to change",
                    "Settings", "Module settings",
                    List.of("The values you tune while", "the server runs."),
                    "Click to go back", "Modules",
                    "Delete", "Danger zone", "Click to delete", "You will be asked to confirm.",
                    "Teleport", "Test", "Click to teleport");
        }
    }

    public record Modules(
            @Comment("The state shown on a module card")
            String on,
            String off,
            @Comment("The module waits for another one that is off. %required% names it.")
            String blocked,
            @Comment("Sent after a module was switched from the Modules screen")
            String switchedOn,
            String switchedOff,
            @Comment("Sent when a module cannot start because %required% is off or missing")
            String blockedBy,
            @Comment("The module could not start; the console says why")
            String failed,
            @Comment("Turning this one off also turns these off. %modules% lists them.")
            String dependants,
            @Comment("/lobbyadmin module with a state that is not on or off")
            String usage,
            @Comment("/lobbyadmin module with an id no module has. %id% is what was typed, %modules% the ids.")
            String unknown) {

        public Modules() {
            this("{success}{icon:on} On", "{error}{icon:off} Off", "{warning}{icon:warning} Needs %required%",
                    "[sound:ENTITY_EXPERIENCE_ORB_PICKUP|0.6|1.2]%prefix% {letters}Module {highlight}%module%{letters} is now {success}on{letters}.",
                    "[sound:ENTITY_EXPERIENCE_ORB_PICKUP|0.6|1.2]%prefix% {letters}Module {highlight}%module%{letters} is now {error}off{letters}.",
                    "[sound:ENTITY_VILLAGER_NO|0.7|1.0]%prefix% {letters}Module {highlight}%module%{letters} needs {warning}%required%{letters} first.",
                    "[sound:ENTITY_VILLAGER_NO|0.7|1.0]%prefix% {error}Module {highlight}%module%{error} could not start. See the console.",
                    "{letters_black}Also turns off: %modules%",
                    "[sound:ENTITY_VILLAGER_NO|0.7|1.0]%prefix% {letters}Use {highlight}/lobbyadmin module {letters_black}id{highlight} on{letters} or {highlight}off{letters}.",
                    "[sound:ENTITY_VILLAGER_NO|0.7|1.0]%prefix% {error}No module is called {highlight}%id%{error}. {letters}Ids: {letters_black}%modules%");
        }
    }

    public record Areas(
            @Comment("Shown when an admin saves a lobby box from their selection")
            String boxSaved,
            String boxRemoved,
            String noSelection,
            String worldAdded,
            String worldRemoved) {

        public Areas() {
            this("[sound:ENTITY_EXPERIENCE_ORB_PICKUP|0.6|1.2]%prefix% {letters}Lobby area {highlight}%area%{letters} saved.",
                    "[sound:ENTITY_EXPERIENCE_ORB_PICKUP|0.6|1.2]%prefix% {letters}Lobby area {highlight}%area%{letters} removed.",
                    "[sound:ENTITY_VILLAGER_NO|0.7|1.0]%prefix% {error}Select two corners first.",
                    "[sound:ENTITY_EXPERIENCE_ORB_PICKUP|0.6|1.2]%prefix% {letters}World {highlight}%world%{letters} is now lobby.",
                    "[sound:ENTITY_EXPERIENCE_ORB_PICKUP|0.6|1.2]%prefix% {letters}World {highlight}%world%{letters} is no longer lobby.");
        }
    }
}
