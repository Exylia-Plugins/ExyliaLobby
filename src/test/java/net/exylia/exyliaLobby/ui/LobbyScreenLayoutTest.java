package net.exylia.exyliaLobby.ui;

import net.exylia.lib.screen.Node;
import net.exylia.lib.screen.Screen;
import net.exylia.lib.screen.ScreenMarkup;
import net.exylia.lib.screen.ScreenSession;
import net.exylia.lib.screen.internal.Layout;
import net.exylia.lib.ui.UiEntry;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
        ScreenMarkup markup = ScreenMarkup.load(FOLDER.resolve(screen + ".html"), FOLDER.resolve("theme.css"), FOLDER.resolve(screen + ".css"));
        markup.rows("main", s -> rows);
        for (String action : List.of("exylialobby:gadgets_equip", "exylialobby:gadgets_off", "exylialobby:parkour_play", "exylialobby:parkour_details")) {
            markup.action(action, (event, args) -> { });
        }
        assertEquals(List.of(), markup.problems(), name);
        Session session = new Session(markup.screen());
        session.state.putAll(values);
        List<String> problems = new ArrayList<>();
        List<Layout.Placed> placed = Layout.lay(markup.screen().render().apply(session), 480, 270);
        assertFalse(placed.isEmpty(), name);
        // The flat budget of the library: 400 displays; one text or one background is one.
        long displays = placed.stream().filter(b -> b.node().text() != null || b.node().background() != null || b.node().outline() != null).count();
        assertTrue(displays <= 400, name + " draws " + displays + " boxes");
        List<Layout.Placed> clickable = new ArrayList<>();
        for (Layout.Placed box : placed) {
            Node node = box.node();
            if (node.text() != null && node.wrap() <= 0 && (node.background() != null || node.outline() != null)) {
                double wanted = Math.max(node.height(), Layout.LINE * node.scale() + node.padTop() + node.padBottom());
                if (box.h() + 0.01 < wanted) problems.add(name + " cut " + box.key() + " " + box.h() + "/" + wanted);
            }
            if (box.x() >= 36 && box.y() >= 28 && node.text() != null && (box.y() + box.h() > 268 || box.x() + box.w() > 476)) {
                problems.add(name + " text past the canvas " + box.key() + " " + box.x() + "," + box.y() + " " + box.w() + "x" + box.h());
            }
            if (!node.pointable() || box.x() < 36) continue;
            clickable.add(box);
            if (box.x() < 4 || box.y() < 4 || box.x() + box.w() > 476 || box.y() + box.h() > 266) {
                problems.add(name + " outside " + box.key() + " " + box.x() + "," + box.y() + " " + box.w() + "x" + box.h());
            }
        }
        for (int i = 0; i < clickable.size(); i++) {
            for (int j = i + 1; j < clickable.size(); j++) {
                Layout.Placed a = clickable.get(i), b = clickable.get(j);
                boolean apart = a.x() + a.w() <= b.x() + 0.01 || b.x() + b.w() <= a.x() + 0.01
                        || a.y() + a.h() <= b.y() + 0.01 || b.y() + b.h() <= a.y() + 0.01;
                boolean nested = (a.x() <= b.x() && a.y() <= b.y() && a.x() + a.w() >= b.x() + b.w() && a.y() + a.h() >= b.y() + b.h())
                        || (b.x() <= a.x() && b.y() <= a.y() && b.x() + b.w() >= a.x() + a.w() && b.y() + b.h() >= a.y() + a.h());
                if (!apart && !nested) problems.add(name + " overlap " + a.key() + " / " + b.key());
            }
        }
        assertEquals(List.of(), problems.stream().distinct().toList());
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

    static final class Session implements ScreenSession {
        final Map<String, Object> state = new HashMap<>();
        final Screen screen;

        Session(Screen screen) {
            this.screen = screen;
            state.putAll(screen.state());
        }

        @Override public Player viewer() { throw new UnsupportedOperationException(); }
        @Override public Screen screen() { return screen; }
        @Override @SuppressWarnings("unchecked") public <T> T state(String key, T fallback) {
            Object value = state.get(key);
            return value == null ? fallback : (T) value;
        }
        @Override public void set(String key, Object value) { if (value == null) state.remove(key); else state.put(key, value); }
        @Override public void redraw() { }
        @Override public boolean open() { return true; }
        @Override public void close() { }
    }
}
