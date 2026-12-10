package net.exylia.exyliaLobby.ui;

import net.exylia.lib.screen.ScreenLint;
import net.exylia.lib.screen.ScreenMarkup;
import net.exylia.lib.ui.UiEntry;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * The gadgets and parkour screens drawn with long sample words, as translations have them: everything clickable sits inside
 * the safe area of the 480x270 canvas, no clickable box overlaps another, no button is cut, and the screen stays inside the
 * display budget.
 */
class LobbyScreenLayoutTest {

    private static final Path FOLDER = Path.of("src/main/resources/screens");

    private static Map<String, Object> values(String... pairs) {
        Map<String, Object> v = new HashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) v.put(pairs[i], pairs[i + 1]);
        return v;
    }

    private static List<UiEntry> gadgets(int count, String... states) {
        List<UiEntry> rows = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            rows.add(UiEntry.of("g" + i).with("row_id", "g" + i).with("row_icon", "FISHING_ROD")
                    .with("row_title", "Grappling Hook Of The Deep " + i)
                    .with("row_text", "Pulls you towards the block you aim at, as far as the hook reaches and a bit more.")
                    .with("row_cooldown", "1m 30s").with("row_state", states[i % states.length]).build());
        }
        return rows;
    }

    private static List<UiEntry> routes(int count, boolean done) {
        List<UiEntry> rows = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            boolean mode = i % 3 == 2;
            rows.add(UiEntry.of("r" + i).with("row_id", "r" + i).with("row_icon", mode ? "FEATHER" : "LEATHER_BOOTS")
                    .with("row_kind", mode ? "mode" : "course").with("row_title", "The Long Way Around " + i)
                    .with("row_desc", "A winding run across the rooftops of the lobby, with a sprint at the end and a few wide gaps.")
                    .with("row_detail", mode ? "Gets harder every 10 jumps" : "").with("row_best", done ? "1m 02.345s" : "")
                    .with("row_medal", done && !mode ? "{highlight}Gold" : "").with("row_runs", "128")
                    .with("row_state", done ? "done" : "new").build());
        }
        return rows;
    }

    private static void check(String name, String screen, Map<String, Object> values, List<UiEntry> rows) throws Exception {
        List<ScreenLint.Lang> langs = ScreenLint.languages(Path.of("src/main/resources"), screen);
        assertFalse(langs.isEmpty());
        for (ScreenLint.Lang lang : langs) {
            String label = lang.code() + " " + name;
            ScreenMarkup markup = ScreenMarkup.loadWithWords(FOLDER.resolve(screen + ".html"), lang.words(), FOLDER.resolve("theme.css"), FOLDER.resolve(screen + ".css"));
            markup.rows("main", s -> rows);
            for (String action : List.of("exylialobby:gadgets_equip", "exylialobby:gadgets_off", "exylialobby:parkour_play", "exylialobby:parkour_details")) {
                markup.action(action, (event, args) -> { });
            }
            assertEquals(List.of(), markup.problems(), label);
            assertEquals(List.of(), ScreenLint.check(label, markup, values, ScreenLint.Options.defaults()));
        }
    }

    @Test
    void gadgets() throws Exception {
        Map<String, Object> v = values("equipped_name", "Grappling Hook Of The Deep");
        check("gadgets", "gadgets", v, gadgets(8, "owned", "equipped", "locked"));
        check("gadgets one", "gadgets", v, gadgets(1, "locked"));
        check("gadgets equipped", "gadgets", values("equipped_name", "x", "pick_gadgets", "g1"), gadgets(8, "owned", "equipped", "locked"));
        check("gadgets locked", "gadgets", values("equipped_name", "x", "pick_gadgets", "g2"), gadgets(8, "owned", "equipped", "locked"));
        check("gadgets empty", "gadgets", v, List.of());
    }

    @Test
    void parkour() throws Exception {
        Map<String, Object> v = values("done", "12", "total", "20", "medals", "9");
        check("parkour new", "parkour", v, routes(8, false));
        check("parkour done", "parkour", v, routes(8, true));
        check("parkour mode", "parkour", values("done", "12", "total", "20", "medals", "9", "pick_parkour", "r2"), routes(8, true));
        check("parkour one", "parkour", v, routes(1, false));
        check("parkour empty", "parkour", v, List.of());
    }
}
