package net.exylia.exyliaLobby.module.movement;

import net.exylia.lib.config.Comment;

import java.util.List;

/** {@code lang/<language>/modules/movement/messages.yml}. */
public record MovementMessages(
        @Comment("Pad editor: chat lines. %pad% is the pad id.")
        String padAdded,
        String padRemoved,
        String padChanged,
        String samePlace,
        @Comment("Prompts of the pad editor.")
        String promptPower,
        String promptVertical,
        String confirmRemove,
        @Comment("The Launch pads card of the Movement screen.")
        String padsName,
        List<String> padsText,
        String padsCount,
        @Comment("The list of pads: its title, what a row is, and the stat labels.")
        String listTitle,
        String listKind,
        String rowSubtitle,
        String labelPower,
        String labelVertical,
        String labelDirection,
        String labelBlocks,
        String labelGlide,
        String labelState,
        String directionLook,
        @Comment("The direction of a fixed pad. %yaw% is the angle in degrees.")
        String directionFixed,
        String addPadTitle,
        List<String> addPadText,
        String addPadClick,
        @Comment("One pad's screen. %pad% is its id.")
        String detailTitle,
        String settingKind,
        List<String> headerText,
        List<String> powerText,
        List<String> verticalText,
        List<String> directionText,
        String directionClickLook,
        String directionClickFixed,
        String aimName,
        List<String> aimText,
        String aimClick,
        List<String> glideText,
        List<String> blocksText,
        String blocksClick,
        List<String> deleteText,
        @Comment("What the setup wizards name on screen (plain text, no colours).")
        String wizardPad,
        String wizardAim,
        String wizardBlocks,
        @Comment("While picking blocks: one short line per click. %count% is how many the pad has now.")
        String blockAdded,
        String blockRemoved) {

    public MovementMessages() {
        this("[sound:ENTITY_EXPERIENCE_ORB_PICKUP|0.6|1.2]%prefix% {letters}Launch pad {highlight}%pad%{letters} added.",
                "[sound:ENTITY_EXPERIENCE_ORB_PICKUP|0.6|1.2]%prefix% {letters}Launch pad {highlight}%pad%{letters} removed.",
                "[sound:ENTITY_EXPERIENCE_ORB_PICKUP|0.6|1.2]%prefix% {letters}Launch pad {highlight}%pad%{letters} updated.",
                "[sound:ENTITY_VILLAGER_NO|0.7|1.0]%prefix% {error}That block already belongs to another pad.",
                "{letters}Forward speed of this pad (0.1 to 8).",
                "{letters}Upward speed of this pad (0.1 to 4).",
                "Remove launch pad {highlight}%pad%{letters}?",
                "Launch pads",
                List.of("Blocks that throw whoever", "steps on them."),
                "Pads",
                "Launch pads",
                "Launch pad",
                "Launch pad",
                "Power",
                "Height",
                "Direction",
                "Blocks",
                "Glide",
                "State",
                "{info}Where they look",
                "{info}Fixed at %yaw%°",
                "Launch pad",
                List.of("Click a block to turn it", "into a new pad."),
                "Click to create",
                "{primary}&lPAD {letters_black}» {highlight}%pad%",
                "Pad setting",
                List.of("Throws whoever steps on", "one of its blocks."),
                List.of("How far forward it", "throws the player."),
                List.of("How high it throws", "the player."),
                List.of("Throw the way the player", "looks, or always one way."),
                "Click to follow the look",
                "Click to fix a direction",
                "Aim",
                List.of("Stand on the pad, face where", "it throws and {highlight}sneak-click{letters}."),
                "Click to aim",
                List.of("Players glide, as with an", "elytra, until they land."),
                List.of("Every block that throws", "with these settings."),
                "Click to add or remove",
                List.of("Removes the pad and", "every one of its blocks."),
                "Launch pad",
                "Pad direction",
                "Pad blocks",
                "[sound:BLOCK_NOTE_BLOCK_PLING|0.6|1.6]%prefix% {success}+ {letters}Block added {letters_black}({info}%count%{letters_black})",
                "[sound:BLOCK_NOTE_BLOCK_BASS|0.6|1.0]%prefix% {error}- {letters}Block removed {letters_black}({info}%count%{letters_black})");
    }
}
